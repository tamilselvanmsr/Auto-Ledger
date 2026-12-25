package com.example.viewmodel

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Application
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.computeWalletBalances
import com.example.data.*
import com.example.utils.ExcelExporter
import com.example.utils.DemoData
import com.example.utils.PdfExporter
import com.example.utils.SecurityUtils
import com.example.utils.defaultBackupFolder
import com.example.utils.moveBackupsFromOldDefaultFolder
import com.example.utils.inferSmsBankCode
import com.example.utils.isSmsTrackingBlocked
import com.example.utils.matchesSmsBlocklist
import com.example.utils.accountFromBackupJson
import com.example.utils.accountToBackupJson
import com.example.utils.isAppBackupFile
import com.example.utils.isCsvBackup
import com.example.utils.smsBankMatchesAccount
import com.example.utils.smsDisplayBankName
import com.example.utils.SmsCardKind
import com.example.utils.inferSmsCardKind
import com.example.utils.accountTypeAndLabelFor
import com.example.utils.BillAutomation
import com.example.utils.IncomingSms
import com.example.utils.SkippedSms
import com.example.utils.SkippedSmsEntry
import com.example.utils.SmsParser
import com.example.utils.isDuplicateImportedTransaction
import com.example.utils.MerchantCategoryRule
import com.example.utils.parseMerchantCategoryRules
import com.example.utils.merchantCategoryRulesToJson
import com.example.utils.UpcomingDoneEntry
import com.example.utils.UpcomingReminderScheduler
import com.example.utils.UpcomingReminders
import com.example.utils.UpcomingSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.atomic.AtomicLong

/** In-app notification surfaced in the bell-icon popup. */
data class AppNotification(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    // Set only for "Balance Sync" notifications — the exact account/timestamp/delta of the
    // underlying Balance Sync transaction, so the "Create missing entry" action can target it
    // precisely instead of fuzzy-matching by parsing the displayed amount back out of
    // [message] (which broke when several syncs for the same account landed close together).
    val refAccountName: String? = null,
    val refSyncTimestamp: Long? = null,
    val refDeltaAmount: Double? = null
)

/**
 * Generates a strictly increasing, collision-free id for [AppNotification].
 * Plain `System.currentTimeMillis()` was used before — several notifications created within
 * the same millisecond (e.g. a batch SMS scan firing multiple alerts back-to-back) could get
 * the EXACT same id, which crashed the notification list's LazyColumn (`items(..., key =
 * { it.id })` requires unique keys and throws `IllegalArgumentException` on a duplicate).
 * Seeding from the current time keeps ids sortable/roughly chronological; the counter
 * guarantees no two calls ever produce the same value even when called back-to-back.
 */
private val notificationIdSeq = AtomicLong(System.currentTimeMillis() * 1000)
private fun nextNotificationId(): Long = notificationIdSeq.incrementAndGet()

/** Represents a backup file available for restore. */
data class BackupItem(
    val file: java.io.File? = null,
    val contentUri: android.net.Uri? = null,
    val name: String = file?.name ?: "",
    val timestamp: Long,
    val sizeBytes: Long,
    val isGoogleStorage: Boolean = false
)

/** Holds a parsed transaction before it is committed, so we can match transfer pairs first. */
private data class PendingTxItem(
    val tx: com.example.data.TransactionEntry,
    val refNo: String?,
    val walletName: String,
    val parsedAvailableLimit: Double?,
    val parsedAccountRef: String?,
    val parsedAvailableBalance: Double? = null
)

/** An inline Balance Sync (from an expense/income SMS that also carries an "Avl bal") deferred
 *  until after ALL of Pass 1's regular transactions are inserted, then replayed oldest-first —
 *  Pass 1 itself iterates SMS in inbox order (newest first), so creating each sync immediately
 *  compared the reported balance against an incomplete picture whenever an older SMS for the
 *  same account hadn't been processed yet, producing a wildly wrong "unexplained" delta. */
private data class PendingInlineSync(
    val account: Account,
    val reportedBalance: Double,
    val timestamp: Long,
    val smsBody: String,
    val sender: String
)

private class TransactionDuplicateIndex(initialTransactions: List<TransactionEntry>) {
    private companion object {
        val incomeReferencePattern = Regex("\\[IncRef: ([^\\]]+)]")
    }

    private val byAmountAndType = mutableMapOf<Pair<Double, String>, MutableList<TransactionEntry>>()
    private val bySmsBody = mutableMapOf<String, MutableList<TransactionEntry>>()
    private val byReference = mutableMapOf<String, MutableList<TransactionEntry>>()

    init {
        initialTransactions.forEach(::add)
    }

    fun add(transaction: TransactionEntry) {
        byAmountAndType.getOrPut(transaction.amount to transaction.type) { mutableListOf() }.add(transaction)
        transaction.smsBody?.let { body ->
            bySmsBody.getOrPut(body) { mutableListOf() }.add(transaction)
            com.example.utils.SmsParser.getReferenceNumber(body)?.let { reference ->
                byReference.getOrPut(reference) { mutableListOf() }.add(transaction)
            }
        }
        incomeReferencePattern.find(transaction.note.orEmpty())
            ?.groupValues?.getOrNull(1)
            ?.let { reference -> byReference.getOrPut(reference) { mutableListOf() }.add(transaction) }
    }

    fun isDuplicate(
        incomingSmsBody: String,
        incomingTitle: String,
        incomingAmount: Double,
        incomingType: String,
        incomingTimestamp: Long,
        incomingReference: String?,
        incomingAccountName: String
    ): Boolean {
        val candidates = linkedSetOf<TransactionEntry>()
        candidates.addAll(bySmsBody[incomingSmsBody].orEmpty())
        candidates.addAll(byAmountAndType[incomingAmount to incomingType].orEmpty())
        candidates.addAll(byAmountAndType[incomingAmount to "TRANSFER"].orEmpty())
        incomingReference?.let { candidates.addAll(byReference[it].orEmpty()) }
        return candidates.any { existing ->
            isDuplicateImportedTransaction(
                existing = existing,
                incomingSmsBody = incomingSmsBody,
                incomingTitle = incomingTitle,
                incomingAmount = incomingAmount,
                incomingType = incomingType,
                incomingTimestamp = incomingTimestamp,
                incomingReference = incomingReference,
                incomingAccountName = incomingAccountName
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "FinanceViewModel"
    private val BACKUP_KEY = "AutoLedger_Local_Backup_AES256"
    private val budgetAlertChannelId = "budget_alerts_v2"
    private val proStatusChannelId   = "pro_status"
    private val backupChannelId      = "backup_status_v2"
    // Single floor for budget alerts — no separate 75/90/100% bands, just "past 75% or not".
    private val BUDGET_ALERT_FLOOR = 0.75
    private fun budgetAlertActiveKey(monthYear: String, category: String) = "budget_alert_${monthYear}_${category.uppercase(Locale.getDefault())}_active"
    private fun budgetAlertLastSpentKey(monthYear: String, category: String) = "budget_alert_${monthYear}_${category.uppercase(Locale.getDefault())}_last_spent"

    /** Plays a short bundled WAV chime on STREAM_MUSIC (media volume) rather than
     *  STREAM_NOTIFICATION, since plenty of users mute their notification sound/volume
     *  entirely while keeping media volume up — the same stream real payment apps
     *  (PhonePe/Paytm/Google Pay) use for their confirmation sounds. Wrapped in
     *  try/catch since a missing audio route must never crash the calling action. */
    private fun playChime(resId: Int) {
        try {
            val player = android.media.MediaPlayer()
            player.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            val afd = getApplication<Application>().resources.openRawResourceFd(resId)
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            player.setOnCompletionListener { it.release() }
            player.setOnErrorListener { mp, _, _ -> mp.release(); true }
            player.prepare()
            player.start()
        } catch (_: Throwable) { }
    }

    /** Soft descending "removed" cue played after a delete action. */
    private fun playDeleteSound() = playChime(com.example.R.raw.tx_delete)

    /** Upbeat ascending bell chime used for "scan inbox complete" and transaction saves. */
    private fun playScanCompleteSound() = playChime(com.example.R.raw.tx_success)

    /** "Ding-dong, ding-dong" attention chime played when the overdue Upcoming window comes up. */
    fun playOverdueReminderSound() = playChime(com.example.R.raw.upcoming_reminder)
    private val db = FinanceDatabase.getDatabase(application)
    private val repository = FinanceRepository(db.financeDao())
    private val createdAccountsCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    // State for filtering
    private val _selectedMonthYear = MutableStateFlow("")
    val selectedMonthYear: StateFlow<String> = _selectedMonthYear.asStateFlow()

    private val _displayMode = MutableStateFlow(DisplayMode.MONTHLY)
    val displayMode: StateFlow<DisplayMode> = _displayMode.asStateFlow()

    private val _anchorDate = MutableStateFlow(System.currentTimeMillis())
    val anchorDate: StateFlow<Long> = _anchorDate.asStateFlow()

    fun setDisplayMode(mode: DisplayMode) {
        _displayMode.value = mode
    }

    fun setAnchorDate(time: Long) {
        _anchorDate.value = time
        _selectedMonthYear.value = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(time))
    }

    // Selected "My Wallets" filter on the Records/Dashboard screen — kept here (rather than
    // a plain remember{} in the composable) so it survives switching between bottom nav tabs,
    // which disposes and later recomposes the Dashboard screen from scratch.
    private val _selectedWalletFilter = MutableStateFlow("All")
    val selectedWalletFilter: StateFlow<String> = _selectedWalletFilter.asStateFlow()

    fun setSelectedWalletFilter(name: String) {
        _selectedWalletFilter.value = name
    }

    // Configurable options backed by persistent SharedPreferences
    private val prefs = application.getSharedPreferences("finance_settings", android.content.Context.MODE_PRIVATE)

    private val _carryOverPreviousAmount = MutableStateFlow(prefs.getBoolean("carry_over_previous_amount", true))
    val carryOverPreviousAmount: StateFlow<Boolean> = _carryOverPreviousAmount.asStateFlow()

    private val _showTotal = MutableStateFlow(prefs.getBoolean("show_total", true))
    val showTotal: StateFlow<Boolean> = _showTotal.asStateFlow()

    private val _consolidateAccounts = MutableStateFlow(prefs.getBoolean("consolidate_accounts", false))
    val consolidateAccounts: StateFlow<Boolean> = _consolidateAccounts.asStateFlow()
    private val _blockedSmsAccountIds = MutableStateFlow(prefs.getStringSet("blocked_sms_account_ids", emptySet())?.toSet() ?: emptySet())
    val blockedSmsAccountIds: StateFlow<Set<String>> = _blockedSmsAccountIds.asStateFlow()
    // Account NAMES stored separately so they survive after the account is deleted
    private val _blockedAccountNames = MutableStateFlow(prefs.getStringSet("blocked_account_names", emptySet())?.toSet() ?: emptySet())
    val blockedAccountNames: StateFlow<Set<String>> = _blockedAccountNames.asStateFlow()

    fun setAccountSmsTrackingBlocked(account: Account, blocked: Boolean) {
        val updatedIds   = _blockedSmsAccountIds.value.toMutableSet()
        val updatedNames = _blockedAccountNames.value.toMutableSet()
        if (blocked) { updatedIds.add(account.id); updatedNames.add(account.name) }
        else         { updatedIds.remove(account.id); updatedNames.remove(account.name) }
        _blockedSmsAccountIds.value = updatedIds
        _blockedAccountNames.value  = updatedNames
        createdAccountsCache.clear() // or an account name cached before the block would still be imported to
        prefs.edit()
            .putStringSet("blocked_sms_account_ids", updatedIds)
            .putStringSet("blocked_account_names", updatedNames)
            .apply()
    }

    fun unblockAccountByName(name: String) {
        val updated = _blockedAccountNames.value.toMutableSet().also { it.remove(name) }
        _blockedAccountNames.value = updated
        prefs.edit().putStringSet("blocked_account_names", updated).apply()
    }

    fun setCarryOverPreviousAmount(value: Boolean) {
        _carryOverPreviousAmount.value = value
        prefs.edit().putBoolean("carry_over_previous_amount", value).apply()
    }

    fun setShowTotal(value: Boolean) {
        _showTotal.value = value
        prefs.edit().putBoolean("show_total", value).apply()
    }

    fun setConsolidateAccounts(value: Boolean) {
        _consolidateAccounts.value = value
        prefs.edit().putBoolean("consolidate_accounts", value).apply()
    }

    // ── Account amount decimal places (Accounts tab + visibility list) — 0/1/2 ────
    private val _accountAmountDecimals = MutableStateFlow(prefs.getInt("account_amount_decimals", 0))
    val accountAmountDecimals: StateFlow<Int> = _accountAmountDecimals.asStateFlow()
    fun setAccountAmountDecimals(v: Int) {
        _accountAmountDecimals.value = v
        prefs.edit().putInt("account_amount_decimals", v).apply()
    }

    // ── Number grouping style — Indian (1,00,000) vs. Global (100,000) ────────────
    // Defaults to Global (false) to match the app's existing unchanged display behavior.
    private val _useIndianNumberFormat = MutableStateFlow(prefs.getBoolean("use_indian_number_format", true))
    val useIndianNumberFormat: StateFlow<Boolean> = _useIndianNumberFormat.asStateFlow()
    fun setUseIndianNumberFormat(v: Boolean) {
        _useIndianNumberFormat.value = v
        prefs.edit().putBoolean("use_indian_number_format", v).apply()
    }

    // ── Credit Cards section view mode — true = "Available", false = "Outstanding" ──
    // Persisted so the choice survives navigating away/back and app restarts; Outstanding by default.
    private val _ccAvailableViewMode = MutableStateFlow(prefs.getBoolean("cc_available_view_mode", false))
    val ccAvailableViewMode: StateFlow<Boolean> = _ccAvailableViewMode.asStateFlow()
    fun setCcAvailableViewMode(v: Boolean) {
        _ccAvailableViewMode.value = v
        prefs.edit().putBoolean("cc_available_view_mode", v).apply()
    }

    // ── Balance sync scan toggle ───────────────────────────────────────────────
    // Previously user-toggleable from the Auto-Scan Hub screen; now always on by default
    // with no UI opt-out (kept as a StateFlow, rather than replacing every `enableBalanceSync
    // .value` call site with a literal `true`, so nothing else needs to change).
    val enableBalanceSync: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()

    // ── App Lock (biometric) ────────────────────────────────────────────────────
    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean("app_lock_enabled", false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()
    fun setAppLockEnabled(v: Boolean) {
        _appLockEnabled.value = v
        prefs.edit().putBoolean("app_lock_enabled", v).apply()
    }

    // ── Running balance overlay on transaction records ─────────────────────────
    private val _showRunningBalance = MutableStateFlow(prefs.getBoolean("show_running_balance", false))
    val showRunningBalance: StateFlow<Boolean> = _showRunningBalance.asStateFlow()
    fun setShowRunningBalance(v: Boolean) {
        _showRunningBalance.value = v
        prefs.edit().putBoolean("show_running_balance", v).apply()
    }

    // ── Recently imported fingerprints (from scan / receiver) — session highlight ─────
    // SmsReceiver writes fingerprints to SharedPrefs under "receiver_new_fingerprints".
    // mergeReceiverFingerprints() is called by MainActivity.onResume to pick them up.
    private val _recentlyImportedFingerprints = MutableStateFlow<Set<String>>(emptySet())
    val recentlyImportedFingerprints: StateFlow<Set<String>> = _recentlyImportedFingerprints.asStateFlow()

    // ── Deep-link navigation from a tapped system notification ────────────────────
    sealed class PendingDeepLink {
        object Backup : PendingDeepLink()
        data class Budget(val categoryKey: String?) : PendingDeepLink()
        object Upcoming : PendingDeepLink()
    }
    private val _pendingDeepLink = MutableStateFlow<PendingDeepLink?>(null)
    val pendingDeepLink: StateFlow<PendingDeepLink?> = _pendingDeepLink.asStateFlow()

    /** Called by MainActivity when launched/resumed via a notification tap. */
    fun setPendingDeepLink(target: String?, categoryKey: String?) {
        _pendingDeepLink.value = when (target) {
            "backup" -> PendingDeepLink.Backup
            "budget" -> PendingDeepLink.Budget(categoryKey)
            "upcoming" -> PendingDeepLink.Upcoming
            else -> null
        }
    }

    /** Called once the UI has navigated to the deep-linked section, so it doesn't re-fire. */
    fun clearPendingDeepLink() {
        _pendingDeepLink.value = null
    }

    /** Called from MainActivity.onResume — merges fingerprints stored by SmsReceiver. */
    fun mergeReceiverFingerprints() {
        val stored = prefs.getStringSet("receiver_new_fingerprints", null) ?: return
        if (stored.isEmpty()) return
        _recentlyImportedFingerprints.update { it + stored }
        prefs.edit().remove("receiver_new_fingerprints").apply()
    }

    // ── Analytics screen — persist selected mode across tab switches ──────────
    private val _selectedAnalyticsModeIdx = MutableStateFlow(0)
    val selectedAnalyticsModeIdx: StateFlow<Int> = _selectedAnalyticsModeIdx.asStateFlow()
    fun setSelectedAnalyticsModeIdx(idx: Int) { _selectedAnalyticsModeIdx.value = idx }

    // ── Budgets screen ─────────────────────────────────────────────────────────
    // Tab (Expense/Income): memory-only — survives tab navigation but resets on app restart
    private val _budgetCategoryTab = MutableStateFlow("EXPENSE")
    val budgetCategoryTab: StateFlow<String> = _budgetCategoryTab.asStateFlow()
    fun setBudgetCategoryTab(tab: String) { _budgetCategoryTab.value = tab }

    // ── First-run guided tour ──────────────────────────────────────────────────
    // A fresh install's tour runs once (see MainActivity's TourStep): it's marked pending when the
    // first-run consent is agreed, starts after the SMS permission request, and stays pending until
    // it's finished or skipped, so an interrupted tour starts again on the next app open.
    private val _tourStep = MutableStateFlow<Int?>(null)
    /** Index of the tour step being shown (MainActivity's TourStep entries), or null. */
    val tourStep: StateFlow<Int?> = _tourStep.asStateFlow()
    private val _tourSettledPage = MutableStateFlow<Int?>(null)
    /** The pager page that's settled on screen (null while it's moving); a tip shows only on its own page. */
    val tourSettledPage: StateFlow<Int?> = _tourSettledPage.asStateFlow()
    fun setTourSettledPage(page: Int?) { _tourSettledPage.value = page }

    fun markTourPending() { prefs.edit().putBoolean("tour_pending", true).apply() }
    fun startTourIfPending() {
        if (prefs.getBoolean("tour_pending", false) && _tourStep.value == null) _tourStep.value = 0
    }
    /** Moves the tour on by [steps] (more than one to skip steps that have nothing to show), ending it after the last. */
    fun advanceTour(stepCount: Int, steps: Int = 1) {
        val next = (_tourStep.value ?: return) + steps
        if (next >= stepCount) endTour() else _tourStep.value = next
    }
    fun endTour() {
        _tourStep.value = null
        prefs.edit().putBoolean("tour_pending", false).apply()
    }

    /** "Take the tour" from the app menu: runs it again from the start. */
    fun restartTour() {
        markTourPending()
        _tourStep.value = 0
    }

    /** Whether the tour can mention the sample data, which is gone after the first SMS import. */
    fun isSampleDataActive(): Boolean = DemoData.isActive(getApplication())

    /** Whether the first-day Pro unlock is what's running now (a trial ending within a day). */
    fun isFirstDayProRunning(): Boolean {
        val left = _proExpiresAt.value - System.currentTimeMillis()
        return prefs.getBoolean("first_day_pro_granted", false) && _isPaidFeaturesEnabled.value && left in 1..86_400_000L
    }

    /** Pro is free for the first day after install, counted from agreeing to the first-run consent. */
    fun grantFirstDayPro() {
        if (prefs.getBoolean("first_day_pro_granted", false)) return
        prefs.edit().putBoolean("first_day_pro_granted", true).apply()
        if (!_isPaidFeaturesEnabled.value) activateProWithExpiry(1)
    }

    // Budgeted-only toggle: persisted to SharedPreferences (survives app restart)
    private val _budgetShowBudgetedOnly = MutableStateFlow(prefs.getBoolean("budget_show_budgeted_only", false))
    val budgetShowBudgetedOnly: StateFlow<Boolean> = _budgetShowBudgetedOnly.asStateFlow()
    fun setBudgetShowBudgetedOnly(value: Boolean) {
        _budgetShowBudgetedOnly.value = value
        prefs.edit().putBoolean("budget_show_budgeted_only", value).apply()
        viewModelScope.launch {
            _toastMessage.emit(
                if (value) "Switched to budgeted categories only"
                else "Switched to all categories"
            )
        }
    }

    /** Persist user-defined category order for the budget screen (survives restart). */
    fun saveCategoryOrder(type: String, order: List<String>) {
        prefs.edit().putString("category_order_$type", order.joinToString(",")).apply()
    }
    /** Load the previously saved category order. Returns empty list if none saved. */
    fun getCategoryOrder(type: String): List<String> =
        prefs.getString("category_order_$type", null)
            ?.split(",")?.filter { it.isNotBlank() } ?: emptyList()

    // SMS Scan range (months back) — persisted across app restarts
    private val _smsScanMonthsBack = MutableStateFlow(prefs.getInt("sms_scan_months_back", 1))
    val smsScanMonthsBack: StateFlow<Int> = _smsScanMonthsBack.asStateFlow()
    fun setSmsScanMonthsBack(months: Int) {
        _smsScanMonthsBack.value = months
        prefs.edit().putInt("sms_scan_months_back", months).apply()
    }

    // How SMS Scan's active Merchant → Category rules are listed: CATEGORY (grouped), MERCHANT (A–Z) or NEWEST.
    private val _merchantRulesSort = MutableStateFlow(prefs.getString("merchant_rules_sort", "CATEGORY") ?: "CATEGORY")
    val merchantRulesSort: StateFlow<String> = _merchantRulesSort.asStateFlow()
    fun setMerchantRulesSort(sort: String) {
        _merchantRulesSort.value = sort
        prefs.edit().putString("merchant_rules_sort", sort).apply()
    }

    // ── Last-used account & category (AddTransaction defaults) ────────────────
    fun getLastUsedAccount(): String = prefs.getString("last_used_account", "") ?: ""
    fun saveLastUsedAccount(name: String) { prefs.edit().putString("last_used_account", name).apply() }
    fun getLastUsedCategory(type: String): String = prefs.getString("last_used_category_$type", "") ?: ""
    fun saveLastUsedCategory(type: String, name: String) { prefs.edit().putString("last_used_category_$type", name).apply() }

    // ── Paid features unlock (persisted) ──────────────────────────────────────
    private val _isPaidFeaturesEnabled = MutableStateFlow(prefs.getBoolean("paid_features_enabled", false))
    val isPaidFeaturesEnabled: StateFlow<Boolean> = _isPaidFeaturesEnabled.asStateFlow()

    private val _proExpiresAt = MutableStateFlow(prefs.getLong("pro_expires_at", 0L))
    val proExpiresAt: StateFlow<Long> = _proExpiresAt.asStateFlow()

    // Which Pro is on (null while it's off). Installs from before the plan was saved count an end
    // date as the trial and none as the lifetime licence.
    private val _proPlan = MutableStateFlow(
        prefs.getString("pro_plan", null).let { saved ->
            when {
                saved != null -> ProPlan.entries.firstOrNull { it.name == saved }
                !_isPaidFeaturesEnabled.value -> null
                _proExpiresAt.value > 0L -> ProPlan.TRIAL
                else -> ProPlan.LIFETIME
            }
        }
    )
    val proPlan: StateFlow<ProPlan?> = _proPlan.asStateFlow()

    fun setPaidFeaturesEnabled(v: Boolean) {
        _isPaidFeaturesEnabled.value = v
        // Turning Pro on is the lifetime licence (its UPI payment or a lifetime code), which never ends,
        // so the end date of a trial or pass that was running mustn't carry over and switch it off later;
        // turning it off clears the end date too.
        val plan = if (v) ProPlan.LIFETIME else null
        prefs.edit()
            .putBoolean("paid_features_enabled", v)
            .putLong("pro_expires_at", 0L)
            .putString("pro_plan", plan?.name ?: "")
            .apply()
        _proExpiresAt.value = 0L
        _proPlan.value = plan
        // Automatic backup is a Pro feature, so it goes off with Pro.
        if (!v && _backupFrequency.value != "MANUAL") setBackupFrequency("MANUAL")
    }

    /**
     * Turns Pro on for [durationDays] days as [plan] (the free trial unless said otherwise); it's
     * switched off again when they're up. Time left on a trial or pass that's still running is kept,
     * with the new days added after it, and so is the better of the two plans. Does nothing (and
     * returns false) while the lifetime licence is on.
     */
    fun activateProWithExpiry(durationDays: Int, plan: ProPlan = ProPlan.TRIAL): Boolean {
        val running = _proPlan.value.takeIf { _isPaidFeaturesEnabled.value }
        if (running == ProPlan.LIFETIME) return false
        val now = System.currentTimeMillis()
        val startsAt = if (running != null) maxOf(now, _proExpiresAt.value) else now
        val expiresAt = startsAt + durationDays * 24L * 60L * 60L * 1000L
        val newPlan = if (running != null && running.ordinal > plan.ordinal) running else plan
        _isPaidFeaturesEnabled.value = true
        _proExpiresAt.value = expiresAt
        _proPlan.value = newPlan
        prefs.edit()
            .putBoolean("paid_features_enabled", true)
            .putLong("pro_expires_at", expiresAt)
            .putString("pro_plan", newPlan.name)
            .apply()
        return true
    }

    /** Returns true if this activation code has already been used on this device. */
    fun isCodeAlreadyUsed(code: String): Boolean {
        val used = prefs.getStringSet("used_activation_codes", emptySet()) ?: emptySet()
        return code.uppercase() in used
    }

    /** Persists a code as used so it cannot be reactivated. */
    fun markCodeUsed(code: String) {
        val used = (prefs.getStringSet("used_activation_codes", emptySet()) ?: emptySet()).toMutableSet()
        used.add(code.uppercase())
        prefs.edit().putStringSet("used_activation_codes", used).apply()
    }

    /** Called on init and periodically: switches Pro off once a trial or paid pass has run out. */
    fun checkAndRevokeExpiredPro() {
        val expiresAt = prefs.getLong("pro_expires_at", 0L)
        if (expiresAt > 0L && System.currentTimeMillis() > expiresAt) {
            val ended = _proPlan.value
            val backupNote = if (_backupFrequency.value != "MANUAL") " Automatic backup has been turned off." else ""
            setPaidFeaturesEnabled(false)
            if (ended != null && ended.isPurchased) {
                addNotification(
                    "${ended.label} Ended",
                    "Your AutoLedger Pro ${ended.label} has ended. Open the Pro page to renew it or get the Lifetime License.$backupNote"
                )
            } else {
                addNotification(
                    "Pro Trial Expired",
                    "Your AutoLedger Pro trial has expired. Open the upgrade screen to reactivate.$backupNote"
                )
            }
        }
    }

    // ── Parser section visibility (developer unlock via security icon taps) ────
    private val _parserKeyRulesVisible = MutableStateFlow(prefs.getBoolean("parser_key_rules_visible", false))
    val parserKeyRulesVisible: StateFlow<Boolean> = _parserKeyRulesVisible.asStateFlow()
    fun setParserKeyRulesVisible(v: Boolean) {
        _parserKeyRulesVisible.value = v
        prefs.edit().putBoolean("parser_key_rules_visible", v).apply()
    }
    private val _parserExclusionVisible = MutableStateFlow(prefs.getBoolean("parser_exclusion_visible", false))
    val parserExclusionVisible: StateFlow<Boolean> = _parserExclusionVisible.asStateFlow()
    fun setParserExclusionVisible(v: Boolean) {
        _parserExclusionVisible.value = v
        prefs.edit().putBoolean("parser_exclusion_visible", v).apply()
    }

    // ── First-launch flag ──────────────────────────────────────────────────────
    fun isFirstLaunch(): Boolean = !prefs.getBoolean("app_launched_before", false)
    fun markAppLaunched() { prefs.edit().putBoolean("app_launched_before", true).apply() }

    // ── Analytics category filter — separate per overview mode ─────────────────
    private val _analyticsExpenseCatFilter = MutableStateFlow<Set<String>>(emptySet())
    val analyticsExpenseCatFilter: StateFlow<Set<String>> = _analyticsExpenseCatFilter.asStateFlow()
    fun setAnalyticsExpenseCatFilter(f: Set<String>) { _analyticsExpenseCatFilter.value = f }

    private val _analyticsIncomeCatFilter = MutableStateFlow<Set<String>>(emptySet())
    val analyticsIncomeCatFilter: StateFlow<Set<String>> = _analyticsIncomeCatFilter.asStateFlow()
    fun setAnalyticsIncomeCatFilter(f: Set<String>) { _analyticsIncomeCatFilter.value = f }

    private val _analyticsShowBudgetedOnly = MutableStateFlow(false)
    val analyticsShowBudgetedOnly: StateFlow<Boolean> = _analyticsShowBudgetedOnly.asStateFlow()
    fun setAnalyticsShowBudgetedOnly(v: Boolean) { _analyticsShowBudgetedOnly.value = v }

    // Legacy single-filter kept for other modes (flow, account analysis)
    private val _analyticsCategoryFilter = MutableStateFlow<Set<String>>(emptySet())
    val analyticsCategoryFilter: StateFlow<Set<String>> = _analyticsCategoryFilter.asStateFlow()
    fun setAnalyticsCategoryFilter(filter: Set<String>) { _analyticsCategoryFilter.value = filter }

    // ── Light / Dark theme preference ─────────────────────────────────────────
    // themeMode: "system" (follow device) | "light" | "dark" | "forest" | "sunset" | "ocean" | "lavender" | "rose" | "carbon"
    private val _themeMode = MutableStateFlow(prefs.getString("theme_mode", "system") ?: "system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()
    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        prefs.edit().putString("theme_mode", mode).apply()
    }
    // Legacy isDarkTheme kept for backward compat
    private val _isDarkTheme = MutableStateFlow(prefs.getBoolean("is_dark_theme", false))
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()
    fun setDarkTheme(dark: Boolean) {
        _isDarkTheme.value = dark
        prefs.edit().putBoolean("is_dark_theme", dark).apply()
    }
    // Flat/borderless style toggle
    private val _isFlatStyle = MutableStateFlow(prefs.getBoolean("flat_style", false))
    val isFlatStyle: StateFlow<Boolean> = _isFlatStyle.asStateFlow()
    fun setFlatStyle(v: Boolean) {
        _isFlatStyle.value = v
        prefs.edit().putBoolean("flat_style", v).apply()
    }

    // ── Hidden wallets (display only) ─────────────────────────────────────────
    private val _hiddenAccountIds = MutableStateFlow(prefs.getStringSet("hidden_account_ids", emptySet())?.toSet() ?: emptySet())
    val hiddenAccountIds: StateFlow<Set<String>> = _hiddenAccountIds.asStateFlow()
    fun setAccountHidden(accountId: String, hidden: Boolean) {
        val updated = _hiddenAccountIds.value.toMutableSet()
        if (hidden) updated.add(accountId) else updated.remove(accountId)
        _hiddenAccountIds.value = updated
        prefs.edit().putStringSet("hidden_account_ids", updated).apply()
    }

    // ── SMS import blocklist patterns (bank name / last-4 wildcards) ──────────
    private val _smsBlocklistPatterns = MutableStateFlow(prefs.getStringSet("sms_blocklist_patterns", emptySet())?.toSet() ?: emptySet())
    val smsBlocklistPatterns: StateFlow<Set<String>> = _smsBlocklistPatterns.asStateFlow()
    fun addSmsBlocklistPattern(pattern: String) {
        val updated = _smsBlocklistPatterns.value.toMutableSet().also { it.add(pattern.trim()) }
        _smsBlocklistPatterns.value = updated
        createdAccountsCache.clear()
        prefs.edit().putStringSet("sms_blocklist_patterns", updated).apply()
    }
    fun removeSmsBlocklistPattern(pattern: String) {
        val updated = _smsBlocklistPatterns.value.toMutableSet().also { it.remove(pattern) }
        _smsBlocklistPatterns.value = updated
        prefs.edit().putStringSet("sms_blocklist_patterns", updated).apply()
    }
    fun matchesSmsBlocklistPattern(ref: String): Boolean {
        return matchesSmsBlocklist(ref, _smsBlocklistPatterns.value)
    }

    /** Whether the user has turned off SMS imports for [account], by account or with the SMS blocklist. */
    private fun isSmsImportBlocked(account: Account, sender: String): Boolean =
        isSmsTrackingBlocked(account, blockedSmsAccountIds.value) ||
            matchesSmsBlocklistPattern(account.name) || matchesSmsBlocklistPattern(sender)

    fun deleteTransactionsMatchingBlocklist() {
        viewModelScope.launch {
            var n = 0
            allTransactions.value.forEach { tx ->
                val ref = tx.note?.substringAfter("[Acc: ")?.substringBefore("]") ?: tx.smsSender ?: ""
                if (matchesSmsBlocklistPattern(ref) || matchesSmsBlocklistPattern(tx.title)) {
                    repository.deleteTransaction(tx.id); n++
                }
            }
            if (n > 0) playDeleteSound()
            _toastMessage.emit(if (n > 0) "Deleted $n transaction(s) matching blocklist." else "No matching transactions found.")
        }
    }

    // ── Merchant → Category Rules ──────────────────────────────────────────────
    private fun loadMerchantCategoryRules(): List<MerchantCategoryRule> =
        parseMerchantCategoryRules(prefs.getString("merchant_category_rules", "[]"))

    private fun saveMerchantCategoryRules(rules: List<MerchantCategoryRule>) {
        prefs.edit().putString("merchant_category_rules", merchantCategoryRulesToJson(rules)).apply()
    }

    private val _merchantCategoryRules = MutableStateFlow(loadMerchantCategoryRules())
    val merchantCategoryRules: StateFlow<List<MerchantCategoryRule>> = _merchantCategoryRules.asStateFlow()

    /** Adds a rule; a pattern can have one expense rule and one income rule at the same time, so
     *  re-adding replaces only the existing rule of the same [type]. */
    fun addMerchantCategoryRule(pattern: String, category: String, type: String = "EXPENSE") {
        val trimmedPattern = pattern.trim()
        val trimmedCategory = category.trim()
        val ruleType = if (type.equals("INCOME", ignoreCase = true)) "INCOME" else "EXPENSE"
        fun sameSlot(r: MerchantCategoryRule) = r.pattern.equals(trimmedPattern, ignoreCase = true) && r.type == ruleType
        val existing = _merchantCategoryRules.value.firstOrNull { sameSlot(it) }
        val updated = _merchantCategoryRules.value.toMutableList()
        updated.removeAll { sameSlot(it) }
        updated.add(0, MerchantCategoryRule(trimmedPattern, trimmedCategory, ruleType))
        _merchantCategoryRules.value = updated
        saveMerchantCategoryRules(updated)

        viewModelScope.launch {
            if (existing != null && existing.category.equals(trimmedCategory, ignoreCase = true)) {
                _toastMessage.emit("Rule already exists: '$trimmedPattern' → $trimmedCategory")
                addNotification("Duplicate Rule", "'$trimmedPattern' → $trimmedCategory already exists.")
            } else {
                _toastMessage.emit("Rule added: '$trimmedPattern' → $trimmedCategory")
                addNotification("Merchant Rule Added", "'$trimmedPattern' → $trimmedCategory")
            }
        }
    }

    fun removeMerchantCategoryRule(pattern: String, type: String) {
        val updated = _merchantCategoryRules.value.filter { !(it.pattern.equals(pattern.trim(), ignoreCase = true) && it.type == type) }
        _merchantCategoryRules.value = updated
        saveMerchantCategoryRules(updated)
    }

    /** Returns the overriding category name if any rule matches, else null — see the shared
     *  [com.example.utils.applyMerchantRulesToCategory] for how [txType] picks income/expense rules. */
    fun applyMerchantRulesToCategory(title: String, txType: String): String? =
        com.example.utils.applyMerchantRulesToCategory(title, txType, _merchantCategoryRules.value)

    /** Re-categorizes existing records with the current merchant rules: those from the last
     *  [monthsBack] months, or all of them when it's null. */
    fun reapplyMerchantRulesToExisting(monthsBack: Int?) {
        viewModelScope.launch {
            val since = monthsBack?.let { Calendar.getInstance().apply { add(Calendar.MONTH, -it) }.timeInMillis } ?: Long.MIN_VALUE
            val period = when (monthsBack) {
                null -> ""
                1 -> " from the last month"
                else -> " from the last $monthsBack months"
            }
            var updatedCount = 0
            val changeDetails = mutableListOf<String>()
            allTransactions.value.filter { it.timestamp >= since }.forEach { tx ->
                val override = applyMerchantRulesToCategory(tx.title, tx.type)
                if (override != null && !override.equals(tx.category, ignoreCase = true)) {
                    repository.updateTransaction(tx.copy(category = override))
                    updatedCount++
                    changeDetails.add("• ${tx.title}: ${tx.category} → $override")
                }
            }
            if (updatedCount > 0) {
                val records = if (updatedCount == 1) "1 record" else "$updatedCount records"
                _toastMessage.emit("Re-categorized $records$period using merchant rules.")
                val detail = changeDetails.take(15).joinToString("\n") +
                    if (changeDetails.size > 15) "\n…and ${changeDetails.size - 15} more" else ""
                addNotification("Rules Applied", "Re-categorized $records$period:\n$detail")
            } else {
                _toastMessage.emit("No records$period needed re-categorization.")
                addNotification("Rules Applied", "No records$period updated. They already match the current merchant rules.")
            }
        }
    }

    // Custom Categories
    val allCustomCategories: StateFlow<List<CustomCategory>> = repository.allCustomCategories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Recurring Transactions
    val allRecurringTransactions: StateFlow<List<RecurringTransaction>> = repository.allRecurringTransactions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Accounts
    val allAccounts: StateFlow<List<Account>> = repository.allAccounts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        // Initialize with current month e.g., "2026-06"
        val current = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
        _selectedMonthYear.value = current
        createBudgetAlertChannel()
        checkAndLogRecurringTransactions()
        seedDefaultAccountsIfNeeded()
        // Created up front (like the other channels) so "Upcoming Reminders" is listed in the
        // app's notification settings before the first reminder is ever posted.
        UpcomingReminders.ensureChannel(application)
        viewModelScope.launch(Dispatchers.IO) {
            UpcomingReminderScheduler.ensureScheduled(application)   // daily 9 AM Upcoming reminders
        }
    }

    private fun seedDefaultAccountsIfNeeded() {
        viewModelScope.launch(Dispatchers.IO) {
            // A fresh install starts with sample accounts, budgets and records (see DemoData).
            if (DemoData.seedIfFreshInstall(getApplication(), db.financeDao())) return@launch
            if (repository.allAccounts.first().isEmpty()) {
                listOf(
                    Account(name = "Cash Wallet",    type = "CASH",        balance = 0.0),
                    Account(name = "Savings Account", type = "BANK",        balance = 0.0),
                    Account(name = "Credit Card",     type = "CREDIT_CARD", balance = 0.0),
                    Account(name = "Digital Wallet",  type = "WALLET",      balance = 0.0)
                ).forEach { repository.insertAccount(it) }
            }
        }
    }

    private fun createBudgetAlertChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getApplication<Application>().getSystemService(NotificationManager::class.java)
            // Delete any stale pre-v2 channel left over from earlier app versions — Android
            // caches a channel's importance/vibration after first creation, so just changing
            // the NotificationChannel() call below has no effect for existing installs unless
            // the old channel is gone. budgetAlertChannelId was bumped to "budget_alerts_v2" so
            // every device gets a guaranteed-fresh HIGH importance channel exactly once.
            manager.deleteNotificationChannel("budget_alerts")
            if (manager.getNotificationChannel(budgetAlertChannelId) == null) {
                manager.createNotificationChannel(NotificationChannel(
                    budgetAlertChannelId, "Budget Alerts", NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when monthly category budgets near or exceed limits"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 250, 250)
                    enableLights(true)
                })
            }
            manager.createNotificationChannel(NotificationChannel(
                proStatusChannelId, "Pro Status", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "AutoLedger Pro activation and deactivation alerts" })
            // Bumped to HIGH (was LOW pre-v2) so completed/failed backups pop up as a heads-up
            // banner the same way budget alerts do, instead of sitting silently in the shade.
            manager.deleteNotificationChannel("backup_status")
            if (manager.getNotificationChannel(backupChannelId) == null) {
                manager.createNotificationChannel(NotificationChannel(
                    backupChannelId, "Backup Status", NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Automatic backup completion and failure alerts"
                    enableVibration(true)
                })
            }
        }
    }

    /** Adds an in-app bell notification when Pro is activated or deactivated. */
    fun addProStatusInAppNotification(enabled: Boolean) {
        val (title, text) = if (enabled)
            "✦ AutoLedger Pro Activated" to "All Pro features are now unlocked. Enjoy!"
        else
            "AutoLedger Pro Deactivated" to "Pro features have been turned off."
        addNotification(title, text)
    }

    /** Builds a PendingIntent that opens MainActivity and routes it to a specific in-app
     * section — used so tapping a system notification jumps straight to the relevant screen
     * instead of just opening the app to wherever it last was. */
    private fun deepLinkPendingIntent(target: String, categoryKey: String? = null): android.app.PendingIntent {
        val application = getApplication<Application>()
        val intent = android.content.Intent(application, com.example.MainActivity::class.java).apply {
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(com.example.MainActivity.EXTRA_DEEPLINK_TARGET, target)
            categoryKey?.let { putExtra(com.example.MainActivity.EXTRA_DEEPLINK_CATEGORY, it) }
        }
        // Distinct request code per target+category so Android doesn't collapse a budget-alert
        // PendingIntent and a backup one (or two different categories') into the same instance.
        val requestCode = (target + (categoryKey ?: "")).hashCode()
        return android.app.PendingIntent.getActivity(
            application, requestCode, intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Posts an OS-level heads-up notification for backup completion/failure — mirrors
     * postBudgetAlert so backup status is as visible as budget alerts, not just the bell. */
    fun postBackupNotification(success: Boolean, detail: String) {
        val application = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(application, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val title = if (success) "Backup Completed" else "Backup Failed"
        val notification = NotificationCompat.Builder(application, backupChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle(title)
            .setContentText(detail)
            .setPriority(if (success) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(deepLinkPendingIntent("backup"))
            .build()
        NotificationManagerCompat.from(application).notify(title.hashCode(), notification)
    }

    private suspend fun maybeNotifyBudgetAlert(transaction: TransactionEntry, projectedTransactions: List<TransactionEntry>) {
        if (transaction.type != "EXPENSE") return

        val monthYear = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(transaction.timestamp))
        val monthBudgets = repository.getBudgetsForMonth(monthYear).first()
        val budget = monthBudgets.firstOrNull { it.category.equals(transaction.category, ignoreCase = true) } ?: return
        if (budget.amountLimit <= 0.0) return

        val spent = projectedTransactions.filter {
            it.type == "EXPENSE" &&
                it.category.equals(transaction.category, ignoreCase = true) &&
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp)) == monthYear
        }.sumOf { it.amount }

        val ratio = spent / budget.amountLimit
        val displayCategoryName = CategoryResolver.resolve(transaction.category, allCustomCategories.value).displayName

        // Single floor at 75% — no separate 75/90/100% bands. Once spend is at or past 75% of
        // budget, alert with the ACTUAL percentage (e.g. "82%", "117%"), and keep re-alerting on
        // every further increase (94%, 130%, 165%, ...) instead of firing three near-identical
        // pings back to back or going silent after the first one.
        if (ratio >= BUDGET_ALERT_FLOOR) {
            val activeKey = budgetAlertActiveKey(monthYear, budget.category)
            val lastSpentKey = budgetAlertLastSpentKey(monthYear, budget.category)
            val wasActive = prefs.getBoolean(activeKey, false)
            val lastAlertedSpent = prefs.getFloat(lastSpentKey, 0f).toDouble()
            if (!wasActive || spent > lastAlertedSpent + 0.01) {
                prefs.edit().putBoolean(activeKey, true).putFloat(lastSpentKey, spent.toFloat()).apply()
                postBudgetAlert(displayCategoryName, budget.category, spent, budget.amountLimit, ratio)
            }
        }
    }

    private fun postBudgetAlert(categoryName: String, categoryKey: String, spent: Double, limit: Double, ratio: Double) {
        val application = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(application, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        // Always show the ACTUAL percentage reached (e.g. "117%"), not a fixed 75/90/100% band —
        // a single large expense can jump straight past the 75% floor, and the user should see
        // exactly how far over/under they are.
        val pct = Math.round(ratio * 100).toInt()
        val title = if (ratio >= 1.0) "Budget Exceeded" else "Budget Alert"
        val body = if (ratio >= 1.0)
            "$categoryName exceeded budget: $pct% used. Spent ₹${"%.2f".format(Locale.getDefault(), spent)} of ₹${"%.2f".format(Locale.getDefault(), limit)}."
        else
            "$categoryName reached $pct% of budget. Spent ₹${"%.2f".format(Locale.getDefault(), spent)} of ₹${"%.2f".format(Locale.getDefault(), limit)}."

        val notification = NotificationCompat.Builder(application, budgetAlertChannelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(deepLinkPendingIntent("budget", categoryKey))
            .build()

        NotificationManagerCompat.from(application).notify(categoryName.hashCode() + pct, notification)
        addNotification("Budget Alert: $categoryName", body)
    }

    /** Re-checks a category's budget status after a transaction affecting it was deleted or
     * edited (amount lowered / recategorized away) — clears the "past 75%" alert state once
     * spend drops back below the floor (so it can fire again if spend climbs back up later this
     * month), and lets the user know they're back under budget after having gone over it. */
    private suspend fun checkBudgetAfterReduction(category: String, timestampMs: Long, projectedTransactions: List<TransactionEntry>) {
        if (category.isBlank()) return
        val monthYear = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(timestampMs))
        val monthBudgets = repository.getBudgetsForMonth(monthYear).first()
        val budget = monthBudgets.firstOrNull { it.category.equals(category, ignoreCase = true) } ?: return
        if (budget.amountLimit <= 0.0) return

        val spent = projectedTransactions.filter {
            it.type == "EXPENSE" &&
                it.category.equals(category, ignoreCase = true) &&
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp)) == monthYear
        }.sumOf { it.amount }

        val ratio = spent / budget.amountLimit
        val displayCategoryName = CategoryResolver.resolve(category, allCustomCategories.value).displayName
        val activeKey = budgetAlertActiveKey(monthYear, category)
        val lastSpentKey = budgetAlertLastSpentKey(monthYear, category)

        if (ratio < BUDGET_ALERT_FLOOR && prefs.getBoolean(activeKey, false)) {
            prefs.edit().remove(activeKey).remove(lastSpentKey).apply()
            addNotification(
                "Budget Reduced: $displayCategoryName",
                "$displayCategoryName is back under ${(BUDGET_ALERT_FLOOR * 100).toInt()}% of budget — spent ₹${"%.2f".format(Locale.getDefault(), spent)} of ₹${"%.2f".format(Locale.getDefault(), budget.amountLimit)}."
            )
        }
    }

    private fun getNextOccurenceDate(time: Long, frequency: String): Long {
        val calendar = Calendar.getInstance().apply { timeInMillis = time }
        when (frequency.uppercase()) {
            "DAILY" -> calendar.add(Calendar.DAY_OF_YEAR, 1)
            "WEEKLY" -> calendar.add(Calendar.WEEK_OF_YEAR, 1)
            "MONTHLY" -> calendar.add(Calendar.MONTH, 1)
            "YEARLY" -> calendar.add(Calendar.YEAR, 1)
            else -> calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        return calendar.timeInMillis
    }

    fun checkAndLogRecurringTransactions() {
        viewModelScope.launch(Dispatchers.IO) {
            val currentTime = System.currentTimeMillis()
            val activeRecurring = repository.getAllRecurringTransactionsSync()
            for (rec in activeRecurring) {
                if (!rec.autoLog) continue

                // Determine starting point for check
                var nextCheckTime = if (rec.lastExecutedDate > 0L) {
                    getNextOccurenceDate(rec.lastExecutedDate, rec.frequency)
                } else {
                    rec.startDate
                }

                var lastExecuted = rec.lastExecutedDate
                var logsCount = 0

                while (nextCheckTime <= currentTime && nextCheckTime <= rec.endDate) {
                    val tx = TransactionEntry(
                        title = rec.title + " (Recurring)",
                        amount = rec.amount,
                        category = rec.category,
                        type = rec.type,
                        timestamp = nextCheckTime,
                        note = rec.note ?: "Automatically logged recurring transaction."
                    )
                    repository.insertTransaction(tx)

                    lastExecuted = nextCheckTime
                    logsCount++

                    nextCheckTime = getNextOccurenceDate(nextCheckTime, rec.frequency)
                }

                if (logsCount > 0) {
                    val updatedRec = rec.copy(lastExecutedDate = lastExecuted)
                    repository.updateRecurringTransaction(updatedRec)
                    Log.d(TAG, "Automatically logged $logsCount occurrences for recurring transaction: ${rec.title}")
                }
            }
        }
    }

    fun addCustomCategory(name: String, iconName: String, colorHex: String, type: String = "EXPENSE", onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            if (name.isBlank()) {
                _toastMessage.emit("Enter a category name")
                return@launch
            }
            val trimmed = name.trim()
            val iconNameWithType = "$iconName:$type"
            // Reuse existing ID to avoid duplicate rows
            val existing = repository.getCustomCategoryByName(trimmed)
            val cat = CustomCategory(id = existing?.id ?: 0, name = trimmed, iconName = iconNameWithType, colorHex = colorHex)
            repository.insertCustomCategory(cat)
            _toastMessage.emit("Category '$trimmed' added successfully!")
            addNotification("Category Added", "New category '$trimmed' ($type) created.")
            // Fired only after the write is committed — callers use this to switch the
            // picker's selection to the new category instead of doing it synchronously
            // (which used to race the async DB write / Room Flow emission and could
            // briefly show "nothing selected", or occasionally miss the update entirely).
            onComplete()
        }
    }

    /**
     * @param previousDisplayName The name as it was actually SHOWN to the user before this
     *   edit (i.e. what the name field was pre-filled with). For a standard-category override
     *   this is the display name (e.g. "Debt / Loan"), which is deliberately different from
     *   [oldName] (always the stable canonical DB key, e.g. "DEBT"). Comparing the new name
     *   against [oldName] alone was wrong: since a standard category's canonical key and its
     *   display name are NEVER spelled the same, every icon/color-only edit (where the user
     *   never touches the name field, so [newName] == [previousDisplayName] == old display
     *   name) was being misdetected as a rename to the full display name — which corrupted the
     *   stored key (it no longer matched the enum, so the category silently duplicated/detached
     *   from its budget) and produced a bogus "renamed X → Y" notification.
     */
    fun updateCustomCategory(id: Int, oldName: String, newName: String, iconName: String, colorHex: String, type: String = "EXPENSE", previousDisplayName: String = oldName) {
        viewModelScope.launch {
            if (newName.isBlank()) return@launch
            val resolvedName = newName.trim()
            val iconNameWithType = "$iconName:$type"
            val isActualRename = !resolvedName.equals(previousDisplayName, ignoreCase = true)
            // If the user didn't actually change the name, keep the DB row's name EXACTLY as
            // it was (oldName) — never let an icon/color-only save drift the stored key.
            val storedName = if (isActualRename) resolvedName else oldName
            val cat = CustomCategory(id = id, name = storedName, iconName = iconNameWithType, colorHex = colorHex)
            repository.insertCustomCategory(cat)
            if (isActualRename) {
                repository.updateCategoryReferences(oldName, resolvedName)
                renameCategoryInSettings(oldName, resolvedName)
                _toastMessage.emit("Category renamed to '$resolvedName' and updated.")
                addNotification("Category Updated", "Category renamed: '$oldName' → '$resolvedName'. Color: $colorHex")
            } else {
                _toastMessage.emit("Category '$resolvedName' updated successfully!")
                addNotification("Category Updated", "Category '$resolvedName' color/icon updated. Color: $colorHex")
            }
        }
    }

    fun deleteCustomCategory(id: Int) {
        viewModelScope.launch {
            val catName = allCustomCategories.value.firstOrNull { it.id == id }?.name ?: "category"
            repository.deleteCustomCategory(id)
            _toastMessage.emit("Custom category deleted.")
            addNotification("Category Deleted", "Category '$catName' removed.")
        }
    }

    fun customizeStandardCategory(oldName: String, newName: String, iconName: String, colorHex: String, type: String) {
        viewModelScope.launch {
            if (newName.isBlank()) return@launch
            val trimmedNew = newName.trim()
            val iconNameWithType = "$iconName:$type"
            val standardDisplayName = ExpenseCategory.fromString(oldName).displayName
            val isRename = !oldName.equals(trimmedNew, ignoreCase = true) && !standardDisplayName.equals(trimmedNew, ignoreCase = true)
            
            if (isRename) {
                // 1. Hide the old standard category — reuse existing ID to avoid duplicates
                val existingOld = repository.getCustomCategoryByName(oldName)
                val hideCat = CustomCategory(id = existingOld?.id ?: 0, name = oldName, iconName = "hidden:$type", colorHex = "#000000")
                repository.insertCustomCategory(hideCat)
                
                // 2. Add the new custom category — reuse existing ID if name already exists
                val existingNew = repository.getCustomCategoryByName(trimmedNew)
                val newCat = CustomCategory(id = existingNew?.id ?: 0, name = trimmedNew, iconName = iconNameWithType, colorHex = colorHex)
                repository.insertCustomCategory(newCat)
                
                // 3. Update all existing transaction category references
                repository.updateCategoryReferences(oldName, trimmedNew)
                renameCategoryInSettings(oldName, trimmedNew)
                _toastMessage.emit("Category renamed to '$trimmedNew' and updated.")
                addNotification("Category Updated", "Category renamed: '$oldName' → '$trimmedNew'. Color: $colorHex")
            } else {
                // Just overriding the icon/color — reuse existing ID to avoid duplicate rows
                val existingCustom = repository.getCustomCategoryByName(oldName)
                val overrideCat = CustomCategory(id = existingCustom?.id ?: 0, name = oldName, iconName = iconNameWithType, colorHex = colorHex)
                repository.insertCustomCategory(overrideCat)
                _toastMessage.emit("Category '$standardDisplayName' icon/color updated.")
                addNotification("Category Updated", "Category '$standardDisplayName' color/icon updated. Color: $colorHex")
            }
        }
    }

    /** Re-points the category keys kept outside the database (Merchant → Category rules,
     *  Upcoming's Completed history and the last-used categories) after a rename. Records, budgets
     *  and Upcoming items themselves are updated by [FinanceRepository.updateCategoryReferences]. */
    private fun renameCategoryInSettings(oldName: String, newName: String) {
        val renamed = { key: String -> if (key.equals(oldName, ignoreCase = true)) newName else key }
        val rules = _merchantCategoryRules.value
        if (rules.any { it.category.equals(oldName, ignoreCase = true) }) {
            val updated = rules.map { it.copy(category = renamed(it.category)) }
            _merchantCategoryRules.value = updated
            saveMerchantCategoryRules(updated)
        }
        val history = _upcomingDoneHistory.value
        if (history.any { it.category.equals(oldName, ignoreCase = true) }) {
            saveUpcomingHistory(history.map { it.copy(category = renamed(it.category)) })
        }
        listOf("EXPENSE", "INCOME").forEach { type ->
            if (getLastUsedCategory(type).equals(oldName, ignoreCase = true)) saveLastUsedCategory(type, newName)
        }
    }

    fun hideStandardCategory(name: String, type: String) {
        viewModelScope.launch {
            // Reuse existing ID to avoid duplicate hidden entries
            val existing = repository.getCustomCategoryByName(name)
            val hideCat = CustomCategory(id = existing?.id ?: 0, name = name, iconName = "hidden:$type", colorHex = "#000000")
            repository.insertCustomCategory(hideCat)
            _toastMessage.emit("Category '$name' removed.")
        }
    }

    fun addAccount(
        name: String,
        balance: Double,
        type: String,
        lastFour: String? = null,
        openingBalanceTimestamp: Long = System.currentTimeMillis(),
        iconName: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (name.isBlank()) return@launch
            val cleanName = name.trim()
            val existing = repository.allAccounts.first().any { it.name.lowercase() == cleanName.lowercase() }
            if (existing) {
                _toastMessage.emit("Wallet named '$cleanName' already exists!")
                return@launch
            }
            val acc = Account(name = cleanName, balance = 0.0, type = type.uppercase(), lastFour = lastFour?.trim(), iconName = iconName)
            repository.insertAccount(acc)
            if (balance != 0.0) {
                repository.insertTransaction(
                    TransactionEntry(
                        title = "Opening Balance",
                        amount = kotlin.math.abs(balance),
                        category = if (balance >= 0.0) "SALARY" else "OTHERS",
                        type = if (balance >= 0.0) "INCOME" else "EXPENSE",
                        timestamp = openingBalanceTimestamp,
                        note = "Opening balance [Acc: $cleanName]"
                    )
                )
            }
            _toastMessage.emit("Successfully configured account: $cleanName ($type)")
            addNotification("Account Added", "New account created: $cleanName ($type)")
        }
    }

    fun updateAccount(account: Account, previousAccount: Account? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAccount(account)
            createdAccountsCache.clear() // it may hold the old name
            _toastMessage.emit("Account configurations updated.")
            val changes = if (previousAccount != null) {
                buildList {
                    if (previousAccount.name != account.name)
                        add("Name: '${previousAccount.name}' → '${account.name}'")
                    if (previousAccount.type != account.type)
                        add("${account.name} Type: ${previousAccount.type} → ${account.type}")
                    if (previousAccount.lastFour != account.lastFour)
                        add("${account.name} Last 4 digits: ${previousAccount.lastFour ?: "—"} → ${account.lastFour ?: "—"}")
                    if (Math.abs(previousAccount.creditLimit - account.creditLimit) > 0.01)
                        add("${account.name} Credit Limit: ₹${String.format("%.2f", previousAccount.creditLimit)} → ₹${String.format("%.2f", account.creditLimit)}")
                    if (previousAccount.iconName != account.iconName)
                        add("${account.name} Icon: ${previousAccount.iconName ?: "default"} → ${account.iconName ?: "default"}")
                }
            } else emptyList()
            val message = if (changes.isNotEmpty()) changes.joinToString("\n") else "Configuration for '${account.name}' (${account.type}) saved."
            addNotification("Account Updated", message)
        }
    }

    fun renameAccountTransactions(oldName: String, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val list = repository.allTransactions.first()
                for (tx in list) {
                    val noteStr = tx.note ?: ""
                    // Update both source [Acc:] and transfer-destination [To:] references
                    val updatedNote = noteStr
                        .replace("[Acc: $oldName]", "[Acc: $newName]")
                        .replace("[To: $oldName]", "[To: $newName]")
                    if (updatedNote != noteStr) {
                        repository.updateTransaction(tx.copy(note = updatedNote))
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed renaming account transaction notes: ${e.message}", e)
            }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            createdAccountsCache.clear() // prevent stale cache from blocking account recreation
            val acc = repository.getAccountById(accountId)
            val accName = acc?.name ?: accountId
            // Mirrors the cascade-delete note pattern used in FinanceRepository.deleteAccount.
            val recordCount = if (acc != null) allTransactions.value.count { it.note?.contains("[Acc: ${acc.name}]") == true } else 0
            repository.deleteAccount(accountId)
            val recordsText = if (recordCount == 1) "1 record" else "$recordCount records"
            _toastMessage.emit("Account deleted, $recordsText also removed.")
            addNotification("Account Deleted", "Account '$accName' deleted along with $recordsText.")
        }
    }

    fun adjustAccountBalance(accountId: String, targetTotalBalance: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val account = repository.getAccountById(accountId) ?: return@launch
            val updated = account.copy(balance = targetTotalBalance)
            repository.updateAccount(updated)
            _toastMessage.emit("Balance adjusted successfully!")
            addNotification("Balance Updated", "${account.name}: balance set to ₹${String.format("%.2f", targetTotalBalance)}")
        }
    }

    suspend fun ensureAccountExists(accountRef: String?, senderHeader: String?, smsBody: String): String? {
        val last4Ref = accountRef ?: return "Cash Wallet"
        
        // Check in-memory cache first to avoid race conditions during batch scan
        createdAccountsCache[last4Ref]?.let { return it }

        // Special wallet markers — no last-4 digits required. Covers APAY_WALLET,
        // NEUCOINS_WALLET, and every INDIA_WALLETS entry (Paytm, PhonePe, MobiKwik, Zomato
        // Money, etc.) via one shared lookup — previously only Apay/NeuCoins had this
        // special-case block, so every OTHER wallet ref silently fell through to the
        // generic bank-account path below, which treated the ref string itself (e.g.
        // "PAYTM_WALLET") as if it were a last-4-digits account number and produced a
        // garbage account name/type instead of a clean wallet account.
        val walletDisplayName = com.example.utils.SmsParser.walletDisplayNameForRef(last4Ref)
        if (walletDisplayName != null) {
            if (matchesSmsBlocklistPattern(walletDisplayName) || matchesSmsBlocklistPattern(senderHeader ?: "")) {
                Log.d(TAG, "ensureAccountExists: blocked $walletDisplayName by blocklist")
                return null
            }
            val existing = repository.allAccounts.first().find { it.name.equals(walletDisplayName, ignoreCase = true) }
            if (existing != null && (isSmsTrackingBlocked(existing, blockedSmsAccountIds.value) || matchesSmsBlocklistPattern(existing.name))) {
                Log.d(TAG, "ensureAccountExists: import blocked for existing $walletDisplayName")
                return null   // not cached: a cached name would let this account's next SMS through
            }
            val name = existing?.name ?: run {
                repository.insertAccount(Account(name = walletDisplayName, balance = 0.0, type = "WALLET", lastFour = null))
                walletDisplayName
            }
            createdAccountsCache[last4Ref] = name; return name
        }
        
        val hyphenIndex = last4Ref.indexOf('-')
        val actualLast4 = if (hyphenIndex != -1) last4Ref.substring(hyphenIndex + 1) else last4Ref
        var extractedBank = if (hyphenIndex != -1) last4Ref.substring(0, hyphenIndex) else ""
        
        if (extractedBank.isBlank()) {
            extractedBank = inferSmsBankCode(senderHeader, smsBody, accountRef)
        }
        if (extractedBank.isBlank() || extractedBank.length <= 1) {
            extractedBank = "Bank"
        }

        val list = repository.allAccounts.first()
        val candidates = list.filter {
            (it.lastFour == actualLast4) || (actualLast4.isNotEmpty() && it.name.contains(actualLast4))
        }
        val match = candidates.firstOrNull { smsBankMatchesAccount(extractedBank, it.name) }
            ?: candidates.singleOrNull()
        if (match != null) {
            if (isSmsTrackingBlocked(match, blockedSmsAccountIds.value) ||
                matchesSmsBlocklistPattern(match.name) ||
                matchesSmsBlocklistPattern(senderHeader ?: "")) {
                Log.d(TAG, "ensureAccountExists: import blocked for existing account — ${match.name}")
                return null   // not cached: a cached name would let this account's next SMS through
            }
            createdAccountsCache[last4Ref] = match.name
            return match.name
        }

        val bodyLower = smsBody.lowercase()
        // Guard: never create a new account from a due-notice / reminder SMS
        val isDueOrReminder = bodyLower.contains("is due") || bodyLower.contains("due on") ||
            bodyLower.contains("due by") || bodyLower.contains("emi due") ||
            (bodyLower.contains("emi") && !bodyLower.contains("credited") && !bodyLower.contains("debited")) ||
            (bodyLower.contains("due") && (bodyLower.contains("bill") || bodyLower.contains("loan")))
        if (isDueOrReminder) {
            Log.d(TAG, "ensureAccountExists: skipping account creation for due/reminder SMS.")
            return null
        }
         // Card-kind classification is the single source of truth for both the account
         // `type` and its display name — see accountTypeAndLabelFor()/SmsCardKind doc for
         // why a bare "card" mention (kind unknown) is treated as BANK rather than guessed
         // as CREDIT_CARD, and why "debit card" must never be tracked as CREDIT_CARD.
         val cardKind = inferSmsCardKind(smsBody, senderHeader)
         val displayName = smsDisplayBankName(extractedBank)
         val (acType, nameLabel) = accountTypeAndLabelFor(cardKind, displayName, actualLast4)

         val startBal = 0.0

         // Safety rule: account name must NEVER start with a digit.
         // Try to extract a meaningful word prefix from the body near the masked account ref.
         val validatedNameLabel = if (nameLabel.firstOrNull()?.isDigit() == true) {
             // Look for pattern: letters immediately before asterisks/X's and the digits (e.g. "BGBNG*****4090" → "BGBNG")
             val bodyPrefixPat = java.util.regex.Pattern.compile(
                 "([A-Za-z]{2,})[xX*\\s]+${java.util.regex.Pattern.quote(actualLast4)}\\b",
                 java.util.regex.Pattern.CASE_INSENSITIVE)
             val prefixMatcher = bodyPrefixPat.matcher(smsBody)
             if (prefixMatcher.find()) {
                 val prefix = (prefixMatcher.group(1) ?: "").uppercase().filter { it.isLetter() }
                 if (prefix.isNotBlank()) {
                     val prefixDisplay = smsDisplayBankName(prefix)
                     accountTypeAndLabelFor(cardKind, prefixDisplay, actualLast4).second
                 } else nameLabel
             } else nameLabel
         } else nameLabel

         // Guard: do NOT create account if name or sender is in the SMS Import Blocklist
         if (matchesSmsBlocklistPattern(validatedNameLabel) || matchesSmsBlocklistPattern(senderHeader ?: "")) {
             Log.d(TAG, "ensureAccountExists: blocked account creation by blocklist — $validatedNameLabel")
             return null
         }
         val newAcObj = Account(name = validatedNameLabel, balance = startBal, type = acType, lastFour = actualLast4)
         repository.insertAccount(newAcObj)
         Log.d(TAG, "Created account dynamically from parsed SMS: $validatedNameLabel")
         createdAccountsCache[last4Ref] = validatedNameLabel
         addNotification("Account Auto-Created", "New $acType account detected: $validatedNameLabel (last 4: $actualLast4)")
         return validatedNameLabel
     }

    fun addRecurringTransaction(
        title: String,
        amount: Double,
        category: String,
        type: String,
        frequency: String,
        startDate: Long,
        endDate: Long,
        autoLog: Boolean,
        note: String? = null
    ) {
        viewModelScope.launch {
            if (title.isBlank() || amount <= 0.0) return@launch
            val rec = RecurringTransaction(
                title = title.trim(),
                amount = amount,
                category = category,
                type = type,
                frequency = frequency,
                startDate = startDate,
                endDate = endDate,
                lastExecutedDate = 0L,
                autoLog = autoLog,
                note = note
            )
            repository.insertRecurringTransaction(rec)
            _toastMessage.emit("Recurring transaction '$title' scheduled ($frequency)!")
            checkAndLogRecurringTransactions()
        }
    }

    fun deleteRecurringTransaction(id: Int) {
        viewModelScope.launch {
            repository.deleteRecurringTransaction(id)
            _toastMessage.emit("Recurring schedule removed.")
        }
    }

    // ── Upcoming (planned) income & expenses ───────────────────────────────────
    // Kept as recurring_transactions rows with autoLog = false (see UpcomingSchedule), which
    // checkAndLogRecurringTransactions skips — so they never become transactions and never touch
    // balances, Records, Analytics or Budgets. Marking one done only advances its schedule and
    // logs a Completed entry; it deliberately creates no transaction, because the SMS import
    // already records the real payment.
    private val _upcomingDoneHistory = MutableStateFlow(
        UpcomingSchedule.parseHistory(prefs.getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]"))
    )
    val upcomingDoneHistory: StateFlow<List<UpcomingDoneEntry>> = _upcomingDoneHistory.asStateFlow()

    /** Rows that an SMS added, changed or marked paid since the Upcoming screen was last closed. */
    private val _newUpcomingRows = MutableStateFlow(BillAutomation.newRows(getApplication()))
    val newUpcomingRows: StateFlow<Set<String>> = _newUpcomingRows.asStateFlow()

    fun clearNewUpcomingRows() = BillAutomation.clearNewRows(getApplication())

    private fun saveUpcomingHistory(entries: List<UpcomingDoneEntry>) {
        val capped = entries.sortedByDescending { it.doneAt }.take(UpcomingSchedule.HISTORY_LIMIT)
        _upcomingDoneHistory.value = capped
        prefs.edit().putString(UpcomingSchedule.HISTORY_PREF_KEY, UpcomingSchedule.historyToJson(capped)).apply()
    }

    // Settings that can also change outside this ViewModel: clearing the sample data (on the first SMS
    // import, possibly in SmsReceiver) drops the sample items' Completed entries, and BackupWorker turns
    // automatic backup off once Pro has ended.
    private val storedSettingsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { stored, key ->
        when (key) {
            UpcomingSchedule.HISTORY_PREF_KEY -> _upcomingDoneHistory.value = UpcomingSchedule.parseHistory(stored.getString(key, "[]"))
            BillAutomation.NEW_ROWS_PREF_KEY -> _newUpcomingRows.value = BillAutomation.newRows(getApplication())
            "backup_frequency" -> _backupFrequency.value = stored.getString(key, "MANUAL") ?: "MANUAL"
        }
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(storedSettingsListener)
        super.onCleared()
    }

    // Its own init block, placed after everything the repair uses, so the background job can't
    // run before those properties are set.
    init {
        prefs.registerOnSharedPreferenceChangeListener(storedSettingsListener)
        viewModelScope.launch(Dispatchers.IO) { repairRenamedCategoryReferencesOnce() }
    }

    /**
     * One-time repair for categories renamed before renames reached Merchant → Category rules and
     * Upcoming: references to a name that no longer exists move to the name it was renamed to, as
     * recorded by the "Category renamed" entries in the in-app notification history.
     */
    private suspend fun repairRenamedCategoryReferencesOnce() {
        if (prefs.getBoolean("category_rename_repair_done", false)) return
        prefs.edit().putBoolean("category_rename_repair_done", true).apply()
        val renamePattern = Regex("^Category renamed: '(.+)' → '(.+)'\\. Color: ")
        val messages = try {
            val stored = org.json.JSONArray(prefs.getString("app_notifications_json", null) ?: "[]")
            (0 until stored.length()).map { stored.optJSONObject(it)?.optString("message").orEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
        // Stored newest first; replayed oldest first so a chain (A → B, then B → C) ends at C.
        val renames = messages.reversed().mapNotNull { message ->
            renamePattern.find(message)?.destructured?.let { (from, to) -> from to to }
        }
        if (renames.isEmpty()) return
        val latestName = LinkedHashMap<String, String>()
        renames.forEach { (from, to) ->
            latestName.keys.toList().forEach { key -> if (latestName[key].equals(from, ignoreCase = true)) latestName[key] = to }
            latestName[from] = to
        }
        val existing = CategoryResolver.getAll(repository.getAllCustomCategoriesOnce()).mapTo(mutableSetOf()) { it.name.lowercase() }
        latestName.forEach { (from, to) ->
            if (from.lowercase() in existing || to.lowercase() !in existing) return@forEach
            repository.updateCategoryReferences(from, to)
            renameCategoryInSettings(from, to)
        }
    }

    /** Adds ([existing] == null) or updates an upcoming item. [dueDate] is the NEXT due date, so
     *  the schedule (re)starts from it; already-completed entries stay in the Completed history. */
    fun saveUpcomingItem(
        existing: RecurringTransaction?,
        title: String,
        amount: Double,
        category: String,
        type: String,
        frequency: String,
        dueDate: Long,
        note: String?
    ) {
        viewModelScope.launch {
            if (title.isBlank() || amount <= 0.0) return@launch
            val freq = if (frequency in UpcomingSchedule.FREQUENCIES) frequency else UpcomingSchedule.ONCE
            val start = UpcomingSchedule.startOfDay(dueDate)
            val item = RecurringTransaction(
                id = existing?.id ?: 0,
                title = title.trim(),
                amount = amount,
                category = category,
                type = if (type == "INCOME") "INCOME" else "EXPENSE",
                frequency = freq,
                startDate = start,
                endDate = if (freq == UpcomingSchedule.ONCE) start else Long.MAX_VALUE,
                lastExecutedDate = 0L,
                autoLog = false,
                note = note?.trim()?.ifBlank { null }
            )
            if (existing == null) repository.insertRecurringTransaction(item) else repository.updateRecurringTransaction(item)
            // An edit can move the due date, so drop any reminder already showing for it.
            if (existing != null) UpcomingReminders.cancel(getApplication(), existing.id)
            _toastMessage.emit(if (existing == null) "Added to Upcoming: ${item.title}" else "Updated: ${item.title}")
        }
    }

    fun markUpcomingDone(item: RecurringTransaction) {
        viewModelScope.launch {
            val due = UpcomingSchedule.nextDue(item) ?: return@launch
            repository.updateRecurringTransaction(item.copy(lastExecutedDate = due))
            UpcomingReminders.cancel(getApplication(), item.id)
            val history = _upcomingDoneHistory.value
            var entryId = System.currentTimeMillis()
            while (history.any { it.id == entryId }) entryId++
            val entry = UpcomingDoneEntry(
                id = entryId, itemId = item.id, title = item.title, amount = item.amount, type = item.type,
                category = item.category, frequency = item.frequency, dueDate = due, doneAt = System.currentTimeMillis()
            )
            saveUpcomingHistory(listOf(entry) + history)
            playScanCompleteSound()
            _toastMessage.emit(if (item.type == "INCOME") "Marked as received: ${item.title}" else "Marked as paid: ${item.title}")
        }
    }

    /** Rolls the item back one occurrence (so it's due again) and drops the Completed entry. */
    fun undoUpcomingDone(entry: UpcomingDoneEntry) {
        viewModelScope.launch {
            entry.paidBy?.let { BillAutomation.undone(getApplication(), entry.title, entry.dueDate, it) }   // stays back until the next Scan Inbox
            val item = UpcomingSchedule.undoableItem(entry, repository.getAllRecurringTransactionsSync())
            if (item != null) {
                repository.updateRecurringTransaction(item.copy(lastExecutedDate = UpcomingSchedule.previousDue(item, entry.dueDate)))
            }
            saveUpcomingHistory(_upcomingDoneHistory.value.filter { it.id != entry.id })
            _toastMessage.emit(if (item != null) "Moved back to Upcoming: ${entry.title}" else "Removed from Completed: ${entry.title}")
        }
    }

    fun removeUpcomingDoneEntry(entry: UpcomingDoneEntry) {
        saveUpcomingHistory(_upcomingDoneHistory.value.filter { it.id != entry.id })
        playDeleteSound()
    }

    /** Deletes [item]. One that came from an SMS is added again by the next Scan Inbox, unless [neverAgain]. */
    fun deleteUpcomingItem(item: RecurringTransaction, neverAgain: Boolean = false) {
        viewModelScope.launch {
            if (neverAgain) com.example.utils.SmsBillKeys.neverAgain(getApplication(), item)
            repository.deleteRecurringTransaction(item.id)
            UpcomingReminders.cancel(getApplication(), item.id)
            playDeleteSound()
            _toastMessage.emit("Removed from Upcoming: ${item.title}")
        }
    }

    // In-app reminder for overdue Upcoming items, shown each time the app is opened fresh (see
    // MainActivity.onCreate); coming back to it from the background, e.g. after switching apps,
    // doesn't show it again.
    private val _overduePrompt = MutableStateFlow<List<RecurringTransaction>>(emptyList())
    val overduePrompt: StateFlow<List<RecurringTransaction>> = _overduePrompt.asStateFlow()

    /** Set once the current overdue window has come up (after its 2 second delay and chime), so
     *  returning to the app while it's still open, e.g. through the lock screen, doesn't delay or
     *  chime it again. */
    var overduePromptAnnounced = false

    fun showOverduePromptOnLaunch() {
        viewModelScope.launch {
            val todayStart = UpcomingSchedule.startOfDay(System.currentTimeMillis())
            val overdue = repository.getAllRecurringTransactionsSync()
                .mapNotNull { item -> UpcomingSchedule.nextDue(item)?.takeIf { !item.autoLog && it < todayStart }?.let { item to it } }
                .sortedBy { it.second }
                .map { it.first }
            if (overdue.isNotEmpty()) {
                overduePromptAnnounced = false
                _overduePrompt.value = overdue
            }
        }
    }

    fun dismissOverduePrompt() {
        _overduePrompt.value = emptyList()
    }

    // The Accounts tab's "set a credit limit" nudge is shown at most once per app launch.
    var creditLimitPromptShown = false


    // Expose all transactions
    val allTransactions: StateFlow<List<TransactionEntry>> = repository.allTransactions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Filtered transactions for selected month
    val monthlyTransactions: StateFlow<List<TransactionEntry>> = combine(
        allTransactions,
        selectedMonthYear
    ) { txs, monthYear ->
        val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        txs.filter { tx ->
            val txMonthYear = sdf.format(Date(tx.timestamp))
            txMonthYear == monthYear
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Budgets for selected month
    val monthlyBudgets: StateFlow<List<BudgetEntry>> = _selectedMonthYear
        .flatMapLatest { monthYear ->
            repository.getBudgetsForMonth(monthYear)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // UI Feedback States
    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    /** Lets UI code surface a one-off toast without needing its own coroutine scope. */
    fun showToast(message: String) {
        viewModelScope.launch { _toastMessage.emit(message) }
    }

    // Fires only when [updateTransaction] actually changed a field — the root composable
    // collects this to show the same fullscreen tick + chime used for a new transaction,
    // instead of a toast that fired even when nothing was edited.
    private val _transactionUpdatedEvent = MutableSharedFlow<Unit>()
    val transactionUpdatedEvent = _transactionUpdatedEvent.asSharedFlow()

    // ── In-app notification centre ─────────────────────────────────────────────
    private fun loadPersistedNotifications(): List<AppNotification> = try {
        val json = prefs.getString("app_notifications_json", null) ?: return emptyList()
        val arr = org.json.JSONArray(json)
        val loaded = (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            AppNotification(
                id        = o.getLong("id"),
                title     = o.getString("title"),
                message   = o.getString("message"),
                timestamp = o.getLong("timestamp"),
                isRead    = o.optBoolean("isRead", false),
                refAccountName  = if (o.isNull("refAccountName")) null else o.optString("refAccountName").ifBlank { null },
                refSyncTimestamp = if (o.has("refSyncTimestamp") && !o.isNull("refSyncTimestamp")) o.optLong("refSyncTimestamp") else null,
                refDeltaAmount  = if (o.has("refDeltaAmount") && !o.isNull("refDeltaAmount")) o.optDouble("refDeltaAmount") else null
            )
        }
        // Repair any duplicate ids already on disk from before ids were made
        // collision-free (see nextNotificationId()) — a duplicate key would otherwise still
        // crash the notification list's LazyColumn even after the generator itself is fixed,
        // since this only prevents NEW collisions, not ones already persisted.
        val seenIds = HashSet<Long>()
        var hadDuplicates = false
        val deduped = loaded.map { n ->
            if (!seenIds.add(n.id)) {
                hadDuplicates = true
                n.copy(id = nextNotificationId())
            } else n
        }
        if (hadDuplicates) persistNotifications(deduped)
        deduped
    } catch (_: Exception) { emptyList() }


    private fun persistNotifications(list: List<AppNotification>) {
        try {
            val arr = org.json.JSONArray()
            list.take(200).forEach { n ->
                arr.put(org.json.JSONObject().apply {
                    put("id", n.id); put("title", n.title); put("message", n.message)
                    put("timestamp", n.timestamp); put("isRead", n.isRead)
                    put("refAccountName", n.refAccountName ?: org.json.JSONObject.NULL)
                    put("refSyncTimestamp", n.refSyncTimestamp ?: org.json.JSONObject.NULL)
                    put("refDeltaAmount", n.refDeltaAmount ?: org.json.JSONObject.NULL)
                })
            }
            prefs.edit().putString("app_notifications_json", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    private val _notifications = MutableStateFlow<List<AppNotification>>(loadPersistedNotifications())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    fun addNotification(title: String, message: String, refAccountName: String? = null, refSyncTimestamp: Long? = null, refDeltaAmount: Double? = null) {
        try {
            _notifications.update { prev ->
                val updated = listOf(AppNotification(id = nextNotificationId(), title = title, message = message, refAccountName = refAccountName, refSyncTimestamp = refSyncTimestamp, refDeltaAmount = refDeltaAmount)) + prev
                val capped = updated.take(200)
                persistNotifications(capped)
                capped
            }
        } catch (_: Exception) {}
    }
    fun markAllNotificationsRead() {
        _notifications.update { list -> list.map { it.copy(isRead = true) }.also { persistNotifications(it) } }
    }
    fun deleteAllNotifications() {
        _notifications.value = emptyList()
        prefs.edit().remove("app_notifications_json").apply()
        playDeleteSound()
    }
    /** Called from MainActivity.onResume (alongside mergeReceiverFingerprints) — SmsReceiver
     *  writes new notifications straight to SharedPreferences since it runs outside this
     *  ViewModel's lifecycle, so they were otherwise invisible in the bell panel (and the
     *  "create missing entry" prompt) until the app's whole process was restarted. */
    fun refreshNotificationsFromPrefs() {
        val onDisk = loadPersistedNotifications()
        val knownIds = _notifications.value.mapTo(mutableSetOf()) { it.id }
        val newOnes = onDisk.filter { it.id !in knownIds }
        if (newOnes.isEmpty()) return
        _notifications.update { prev -> (newOnes + prev).sortedByDescending { it.timestamp } }
    }
    fun deleteNotification(id: Long) {
        _notifications.update { list -> list.filter { it.id != id }.also { persistNotifications(it) } }
        playDeleteSound()
    }

    private val _backupString = MutableStateFlow<String?>(null)
    val backupString: StateFlow<String?> = _backupString.asStateFlow()

    // ── Backup center state ────────────────────────────────────────────────────
    private val _backupFrequency = MutableStateFlow(prefs.getString("backup_frequency", "MANUAL") ?: "MANUAL")
    val backupFrequency: StateFlow<String> = _backupFrequency.asStateFlow()

    private val _customBackupPath = MutableStateFlow(prefs.getString("custom_backup_path", "") ?: "")
    val customBackupPath: StateFlow<String> = _customBackupPath.asStateFlow()

    private val _lastBackupTime = MutableStateFlow(prefs.getLong("last_backup_time", 0L))
    val lastBackupTime: StateFlow<Long> = _lastBackupTime.asStateFlow()

    private val _availableBackups = MutableStateFlow<List<BackupItem>>(emptyList())
    val availableBackups: StateFlow<List<BackupItem>> = _availableBackups.asStateFlow()

    fun setBackupFrequency(freq: String) {
        _backupFrequency.value = freq
        prefs.edit().putString("backup_frequency", freq).apply()
        com.example.utils.BackupScheduler.schedule(getApplication(), freq)
    }

    // Its own init block, after the notification list and the backup settings it uses: switches Pro off
    // on startup if a trial or pass ran out while the app was closed.
    init {
        checkAndRevokeExpiredPro()
    }

    /**
     * Checks whether an automatic backup is due (based on the saved frequency and last backup time)
     * and silently runs one if so. Call this when the app comes to foreground.
     *
     * Schedule semantics:
     *   DAILY   → triggers whenever the app is opened after ≥24 h since the last backup
     *   WEEKLY  → triggers after ≥7 days
     *   MONTHLY → triggers after ≥30 days
     */
    fun checkAndTriggerAutoBackup() {
        val freq = _backupFrequency.value
        if (freq == "MANUAL") return
        val last = _lastBackupTime.value
        val now = System.currentTimeMillis()
        val intervalMs: Long = when (freq.uppercase()) {
            "DAILY"   -> 24L * 60 * 60 * 1000
            "WEEKLY"  -> 7L * 24 * 60 * 60 * 1000
            "MONTHLY" -> 30L * 24 * 60 * 60 * 1000
            else -> return
        }
        if (now - last >= intervalMs) {
            executeBackupNow(mode = "Auto ($freq)") { success, _ ->
                if (success) {
                    viewModelScope.launch { _toastMessage.emit("Auto-backup complete ($freq)") }
                }
            }
        }
    }

    fun setCustomBackupPath(path: String) {
        _customBackupPath.value = path
        prefs.edit().putString("custom_backup_path", path).apply()
    }

    fun getBackupFolder(isGoogleStorage: Boolean, suffix: String): java.io.File {
        val customPath = _customBackupPath.value
        return if (customPath.isNotEmpty()) {
            java.io.File(customPath)
        } else {
            defaultBackupFolder(getApplication())
        }
    }

    fun refreshAvailableBackups() {
        viewModelScope.launch(Dispatchers.IO) {
            moveBackupsFromOldDefaultFolder(getApplication())
            val customPath = _customBackupPath.value
            val items = mutableListOf<BackupItem>()
            val isCloudPath = customPath.contains("com.google.android.apps.docs") ||
                customPath.contains("onedrive") || customPath.contains("dropbox")
            if (customPath.startsWith("content://")) {
                // Folder was chosen via document picker — use DocumentFile API
                try {
                    val treeUri = android.net.Uri.parse(customPath)
                    val docFolder = DocumentFile.fromTreeUri(getApplication(), treeUri)
                    if (docFolder != null && docFolder.exists()) {
                        docFolder.listFiles()
                            .filter { it.name?.endsWith(".csv") == true || it.name?.endsWith(".json") == true }
                            .sortedByDescending { it.lastModified() }
                            .forEach { docFile ->
                                items.add(BackupItem(
                                    contentUri = docFile.uri,
                                    name = docFile.name ?: "",
                                    timestamp = docFile.lastModified(),
                                    sizeBytes = docFile.length(),
                                    isGoogleStorage = isCloudPath
                                ))
                            }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "refreshAvailableBackups (content URI) failed: ${e.message}", e)
                }
            } else {
                val folder = getBackupFolder(false, "")
                if (folder.exists() && folder.isDirectory) {
                    folder.listFiles { f -> f.extension == "csv" || f.extension == "json" }
                        ?.sortedByDescending { it.lastModified() }
                        ?.forEach { f ->
                            items.add(BackupItem(
                                file = f,
                                name = f.name,
                                timestamp = f.lastModified(),
                                sizeBytes = f.length(),
                                isGoogleStorage = false
                            ))
                        }
                }
            }
            _availableBackups.value = items
        }
    }

    fun executeBackupNow(mode: String = "Manual", onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val customPath = _customBackupPath.value
                val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
                val fileName = "backup_${sdf.format(Date())}.json"

                // Build JSON payload
                val accArray = JSONArray()
                // Read from the database: the screens' flows are still empty right after the app starts.
                for (acc in repository.getAllAccountsOnce()) accArray.put(accountToBackupJson(acc))
                val txArray = JSONArray()
                for (tx in repository.getAllTransactionsOnce()) {
                    txArray.put(JSONObject().apply {
                        put("title", tx.title)
                        put("amount", tx.amount)
                        put("category", tx.category)
                        put("type", tx.type)
                        put("timestamp", tx.timestamp)
                        put("note",      tx.note      ?: JSONObject.NULL)
                        put("smsBody",   tx.smsBody   ?: JSONObject.NULL)
                        put("smsSender", tx.smsSender ?: JSONObject.NULL)
                    })
                }
                val budgetArray = JSONArray()
                val budgets = repository.getAllBudgetsOnce()
                for (b in budgets) {
                    budgetArray.put(JSONObject().apply {
                        put("category", b.category)
                        put("amountLimit", b.amountLimit)
                        put("monthYear", b.monthYear)
                    })
                }
                val ccArray = JSONArray()
                for (cc in repository.getAllCustomCategoriesOnce()) {
                    ccArray.put(JSONObject().apply {
                        put("name", cc.name)
                        put("iconName", cc.iconName)
                        put("colorHex", cc.colorHex)
                    })
                }
                val upcomingRows = repository.getAllRecurringTransactionsSync()
                val payload = JSONObject().apply {
                    put("accounts", accArray)
                    put("transactions", txArray)
                    put("budgets", budgetArray)
                    put("customCategories", ccArray)
                    // Merchant → category rules (stored in SharedPreferences)
                    put("merchantRules", JSONArray(prefs.getString("merchant_category_rules", "[]") ?: "[]"))
                    // Upcoming items + their Completed history (never part of balances, but user data)
                    put("upcoming", UpcomingSchedule.recurringToJson(upcomingRows))
                    put("upcomingHistory", JSONArray(prefs.getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]") ?: "[]"))
                }
                val encrypted = SecurityUtils.encrypt(payload.toString(), BACKUP_KEY)
                val wrapper = JSONObject().apply {
                    put("v", 1)
                    put("ts", System.currentTimeMillis())
                    put("encrypted", encrypted)
                }
                val content = wrapper.toString()

                if (customPath.startsWith("content://")) {
                    val treeUri = android.net.Uri.parse(customPath)
                    val docFolder = DocumentFile.fromTreeUri(getApplication(), treeUri)
                        ?: throw Exception("Cannot access backup folder. Please re-select it.")
                    val docFile = docFolder.createFile("application/json", fileName)
                        ?: throw Exception("Cannot create backup file in the selected folder.")
                    getApplication<Application>().contentResolver.openOutputStream(docFile.uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: throw Exception("Cannot write to backup file.")
                    val folderName = docFolder.name ?: "Cloud folder"
                    val isCloud = customPath.contains("com.google.android.apps.docs") ||
                        customPath.contains("onedrive") || customPath.contains("dropbox")
                    val dest = when {
                        customPath.contains("com.google.android.apps.docs") -> "Google Drive"
                        customPath.contains("onedrive") || customPath.contains("microsoft") -> "OneDrive"
                        customPath.contains("dropbox") -> "Dropbox"
                        else -> null
                    }
                    // The system notification's title says "Backup Completed", so its text is just the
                    // file name; the bell entry ("<mode> Backup") keeps the details.
                    if (dest != null) {
                        addNotification("$mode Backup", "Saved: $fileName\nCloud: $dest")
                    } else {
                        addNotification("$mode Backup", "Saved: $fileName\nFolder: $folderName")
                    }
                    postBackupNotification(true, fileName)
                } else {
                    moveBackupsFromOldDefaultFolder(getApplication())
                    val folder = getBackupFolder(false, "")
                    folder.mkdirs()
                    java.io.File(folder, fileName).writeText(content, Charsets.UTF_8)
                    addNotification("$mode Backup", "Saved: $fileName\nPath: ${folder.absolutePath}")
                    postBackupNotification(true, fileName)
                }

                val now = System.currentTimeMillis()
                _lastBackupTime.value = now
                prefs.edit().putLong("last_backup_time", now).apply()
                pruneOldBackups(5)
                refreshAvailableBackups()
                withContext(Dispatchers.Main) { onComplete(true, null) }
            } catch (e: Exception) {
                Log.e(TAG, "executeBackupNow failed: ${e.message}", e)
                postBackupNotification(false, e.message ?: "Unknown error")
                withContext(Dispatchers.Main) { onComplete(false, e.message) }
            }
        }
    }

    fun deleteBackup(item: BackupItem) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (item.contentUri != null) {
                    DocumentFile.fromSingleUri(getApplication(), item.contentUri)?.delete()
                } else {
                    item.file?.delete()
                }
            } catch (_: Exception) {}
            refreshAvailableBackups()
        }
    }

    private suspend fun pruneOldBackups(maxKeep: Int = 5) {
        val customPath = _customBackupPath.value
        if (customPath.startsWith("content://")) {
            try {
                val treeUri = android.net.Uri.parse(customPath)
                val docFolder = DocumentFile.fromTreeUri(getApplication(), treeUri) ?: return
                val toDelete = docFolder.listFiles()
                    .filter { isAppBackupFile(it.name) }
                    .sortedByDescending { it.lastModified() }
                    .drop(maxKeep)
                toDelete.forEach { it.delete() }
            } catch (e: Exception) {
                Log.e(TAG, "pruneOldBackups failed: ${e.message}", e)
            }
        } else {
            val folder = getBackupFolder(false, "")
            if (!folder.exists()) return
            folder.listFiles { f -> isAppBackupFile(f.name) }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(maxKeep)
                ?.forEach { it.delete() }
        }
    }

    fun executeRestore(item: BackupItem, cleanRestore: Boolean = false, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val content: String = if (item.contentUri != null) {
                    getApplication<Application>().contentResolver.openInputStream(item.contentUri)
                        ?.use { it.bufferedReader().readText() } ?: ""
                } else {
                    item.file?.readText() ?: ""
                }
                // A clean restore wipes the current data only once the backup has been read in full.
                if (content.trimStart().startsWith("{")) {
                    restoreFromJsonContent(content, cleanRestore, onComplete)
                } else {
                    restoreFromCsvLines(content.lineSequence(), cleanRestore, onComplete)
                }
            } catch (e: Exception) {
                Log.e(TAG, "executeRestore failed: ${e.message}", e)
                withContext(Dispatchers.Main) { onComplete(false, e.message) }
            }
        }
    }

    /** The settings kept outside the database that a clean restore replaces too: Merchant → Category
     *  rules and Upcoming's Completed history. */
    private fun clearSettingsForCleanRestore() {
        createdAccountsCache.clear()
        _merchantCategoryRules.value = emptyList()
        saveMerchantCategoryRules(emptyList())
        saveUpcomingHistory(emptyList())
        BillAutomation.reset(getApplication())
    }

    /** Reads a backup from a URI with completion callback (SAF-based restore). Auto-detects JSON vs CSV. */
    fun restoreFromBackupUri(context: android.content.Context, uri: android.net.Uri, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                    ?: run { withContext(Dispatchers.Main) { onComplete(false, "Could not open file") }; return@launch }
                if (content.trimStart().startsWith("{")) {
                    restoreFromJsonContent(content, cleanRestore = false, onComplete = onComplete)
                } else {
                    restoreFromCsvLines(content.lineSequence(), cleanRestore = false, onComplete = onComplete)
                }
            } catch (e: Exception) {
                Log.e(TAG, "restoreFromBackupUri(cb) failed: ${e.message}", e)
                withContext(Dispatchers.Main) { onComplete(false, e.message) }
            }
        }
    }

    fun setMonthYear(monthYear: String) {
        _selectedMonthYear.value = monthYear
        // Records/Analytics derive their date range from anchorDate, not selectedMonthYear
        // (see getAnalyticsRange), so without also moving the anchor here, navigating the
        // month from the Budgets screen left those two screens stuck on the old period.
        try {
            val parsed = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(monthYear) ?: return
            val currentDay = Calendar.getInstance().apply { timeInMillis = _anchorDate.value }.get(Calendar.DAY_OF_MONTH)
            val cal = Calendar.getInstance().apply { time = parsed }
            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cal.set(Calendar.DAY_OF_MONTH, currentDay.coerceAtMost(maxDay))
            _anchorDate.value = cal.timeInMillis
        } catch (e: Exception) {
            // Keep the previous anchor if the month string can't be parsed.
        }
    }

    // Transaction CRUD
    fun addTransaction(title: String, amount: Double, categoryName: String, type: String, note: String? = null, timestamp: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            // No payee/merchant typed — fall back to "<Category> Log" (e.g. "Food Log") instead
            // of leaving the record with a blank title.
            val resolvedTitle = title.ifBlank { "${CategoryResolver.resolve(categoryName, allCustomCategories.value).displayName} Log" }
            val tx = TransactionEntry(
                title = resolvedTitle,
                amount = amount,
                category = categoryName,
                type = type,
                note = note,
                timestamp = timestamp
            )
            repository.insertTransaction(tx)
            maybeNotifyBudgetAlert(tx, allTransactions.value + tx)
            // Mark as newly-added so the Records list shows the same "NEW" badge used for
            // freshly-imported SMS transactions — manual entries deserve the same cue.
            _recentlyImportedFingerprints.value = setOf("${tx.title}|${tx.amount}|${tx.type}|${tx.timestamp}")
            // No toast here — the fullscreen success overlay shown right after save already
            // confirms it, so a toast would be a redundant second "it worked" signal.
        }
    }

    /** Adjusts availableLimit on a CREDIT_CARD account when a transaction is added or removed.
     *  EXPENSE reduces available credit; INCOME (payment) restores it.
     *  Set [reverse] = true when undoing (e.g., on delete or before update).
     *  Reads the account fresh from the DB to avoid stale StateFlow values in batch imports. */
    private suspend fun adjustCcAvailableLimit(note: String?, amount: Double, type: String, reverse: Boolean, txTimestamp: Long? = null) {
        if (note == null) return
        // Extract account name from note "[Acc: NAME]"
        val accStart = note.indexOf("[Acc: ")
        if (accStart < 0) return
        val nameStart = accStart + 6
        val nameEnd = note.indexOf("]", nameStart)
        if (nameEnd <= nameStart) return
        val accName = note.substring(nameStart, nameEnd)
        // Read fresh from DB — avoids stale StateFlow values during batch scan imports
        val acc = repository.getAccountByName(accName) ?: return
        if (acc.type != "CREDIT_CARD" || acc.creditLimit <= 0) return
        if (type != "EXPENSE" && type != "INCOME") return  // skip BALANCE_UPDATE, DUPLICATE, etc.
        // Pre-CC-Summary transactions are already baked into the CC Summary's availableLimit.
        // Skip the delta for any transaction whose timestamp ≤ the latest Balance Sync anchor.
        if (txTimestamp != null) {
            val latestSyncTs = repository.getLatestBalanceSyncTimestamp(accName)
            if (latestSyncTs != null && txTimestamp <= latestSyncTs) return
        }
        // EXPENSE → less available; INCOME → more available (reversed when undoing)
        val baseChange = if (type == "EXPENSE") -amount else amount
        val delta = if (reverse) -baseChange else baseChange
        repository.updateAccountAvailableLimit(acc.id, acc.availableLimit + delta)
    }

    /** Sets a balance snapshot for [accountName] at [targetBalance], effective at [timestamp]. */
    fun adjustAccountBalance(accountName: String, currentBalance: Double, targetBalance: Double, timestamp: Long = System.currentTimeMillis()) {
        if (Math.abs(targetBalance - currentBalance) < 0.01) return
        viewModelScope.launch {
            val tx = TransactionEntry(
                title = "Balance Adjustment",
                amount = targetBalance,
                category = "",
                type = "BALANCE_UPDATE",
                note = "Snapshot \u20b9${String.format("%.2f", targetBalance)} [Acc: $accountName]",
                timestamp = timestamp
            )
            repository.insertTransaction(tx)
            _toastMessage.emit("Balance set to \u20b9${String.format("%.2f", targetBalance)} for $accountName")
            addNotification("Balance Updated", "$accountName: \u20b9${String.format("%.2f", currentBalance)} \u2192 \u20b9${String.format("%.2f", targetBalance)}")
        }
    }

    fun updateTransaction(tx: TransactionEntry, applyToSameMerchant: Boolean = false) {
        viewModelScope.launch {
            val oldTx = allTransactions.value.find { it.id == tx.id }
            // Marking a transaction as DUPLICATE (or any other field edit) only changes how
            // computeWalletBalances treats it — CC Available/Outstanding is derived entirely
            // from that computed balance (see AccountScreen's ccUsedAmt), not a separately
            // tracked field, so there is nothing to reverse/reapply here either way.
            val markingAsDuplicate = tx.type == "DUPLICATE" && oldTx?.type != "DUPLICATE"
            repository.updateTransaction(tx)
            if (markingAsDuplicate) {
                _toastMessage.emit("Marked as Duplicate")
                addNotification("Marked as Duplicate", "${tx.title}: ₹${String.format("%.2f", tx.amount)} excluded from totals")
            }
            // Auto-categorize all transactions with the same payee title (only when user opts in)
            if (applyToSameMerchant && tx.category.isNotBlank() && tx.title.isNotBlank()) {
                repository.recategorizeByTitle(tx.title, tx.category, tx.id)
            }
            val projectedAfterEdit = allTransactions.value.map { if (it.id == tx.id) tx else it }
            maybeNotifyBudgetAlert(tx, projectedAfterEdit)
            if (oldTx != null) checkBudgetAfterReduction(oldTx.category, oldTx.timestamp, projectedAfterEdit)

            // Build a human-readable diff of what actually changed — also used to decide
            // whether to surface any "updated" feedback at all, instead of always firing a
            // toast even when the user saved without editing a single field.
            if (oldTx != null && !markingAsDuplicate) {
                val sdf = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
                val changes = buildList<String> {
                    if (!oldTx.title.equals(tx.title, ignoreCase = true))
                        add("Payee: '${oldTx.title}' \u2192 '${tx.title}'")
                    if (oldTx.type != tx.type)
                        add("Type: ${oldTx.type} \u2192 ${tx.type}")
                    if (!oldTx.category.equals(tx.category, ignoreCase = true))
                        add("Category: ${oldTx.category} \u2192 ${tx.category}")
                    if (oldTx.amount != tx.amount)
                        add("Amount: \u20b9${String.format("%.2f", oldTx.amount)} \u2192 \u20b9${String.format("%.2f", tx.amount)}")
                    if (oldTx.timestamp != tx.timestamp)
                        add("Date: ${sdf.format(Date(oldTx.timestamp))} \u2192 ${sdf.format(Date(tx.timestamp))}")
                    if (oldTx.getAccountName() != tx.getAccountName())
                        add("Account: '${oldTx.getAccountName()}' \u2192 '${tx.getAccountName()}'")
                }
                if (changes.isNotEmpty()) {
                    addNotification("Transaction Updated", "${tx.title}: ${changes.joinToString("; ")}")
                    // Same fullscreen tick + chime as a new transaction save, instead of a toast
                    // — and only when a field actually changed, not on every "Save" tap.
                    _transactionUpdatedEvent.emit(Unit)
                }
            }
        }
    }

    /** Inserts a new transaction copying everything from [tx] except its id and timestamp
     * (set to now) — used by the "Duplicate" action on a transaction's detail popup. */
    fun duplicateTransaction(tx: TransactionEntry) {
        viewModelScope.launch {
            val copy = tx.copy(id = 0, timestamp = tx.timestamp + 60_000L)
            repository.insertTransaction(copy)
            maybeNotifyBudgetAlert(copy, allTransactions.value + copy)
            _toastMessage.emit("Duplicated: ${copy.title}")
            addNotification("Transaction Duplicated", "${copy.title}: \u20b9${String.format("%.2f", copy.amount)}")
        }
    }

    fun deleteTransaction(txId: Int) {
        viewModelScope.launch {
            val tx = allTransactions.value.find { it.id == txId }

            // A CC Summary's "Balance Sync" snapshot carries the account's creditLimit/
            // availableLimit as note tags (see ccSnapshotTags) because those fields live on
            // the Account row, not derived from transaction history — deleting the snapshot
            // alone previously left them stuck at the just-deleted values with no way back.
            // Restore them from whichever CC-tagged snapshot is now the latest remaining one.
            val ccTags = if (tx != null && tx.type == "BALANCE_UPDATE" && tx.title == "Balance Sync") {
                com.example.utils.parseCcSnapshotTags(tx.note)
            } else null
            repository.deleteTransaction(txId)
            playDeleteSound()
            if (tx != null && tx.type == "EXPENSE") {
                checkBudgetAfterReduction(tx.category, tx.timestamp, allTransactions.value.filter { it.id != txId })
            }
            if (ccTags != null && tx != null) {
                val accountName = tx.getAccountName()
                val acc = repository.getAccountByName(accountName)
                val remaining = allTransactions.value
                    .filter { it.id != txId && it.type == "BALANCE_UPDATE" && it.title == "Balance Sync" && it.getAccountName() == accountName }
                    .maxByOrNull { it.timestamp }
                val prevTags = remaining?.let { com.example.utils.parseCcSnapshotTags(it.note) }
                if (acc != null && prevTags != null) {
                    repository.updateAccountCreditLimit(acc.id, prevTags.first)
                    repository.updateAccountAvailableLimit(acc.id, prevTags.second)
                    _toastMessage.emit("Deleted — CC limits reverted to the previous statement for ${acc.name}")
                    addNotification("CC Limits Reverted", "${acc.name}: Credit Limit → ₹${String.format("%.2f", prevTags.first)}, Available → ₹${String.format("%.2f", prevTags.second)} (after deleting a newer statement)")
                    return@launch
                }
            }
            _toastMessage.emit("Deleted transaction")
        }
    }

    fun deleteTransactionsInRange(startTime: Long, endTime: Long, label: String) {
        viewModelScope.launch {
            repository.deleteTransactionsInRange(startTime, endTime)
            playDeleteSound()
            _toastMessage.emit("Deleted all transactions for $label")
            addNotification("Records Deleted", "All transactions for $label were deleted.")
        }
    }

    fun deleteTransactionsByCategoryInRange(category: String, startTime: Long, endTime: Long) {
        viewModelScope.launch {
            repository.deleteTransactionsByCategoryInRange(category, startTime, endTime)
            playDeleteSound()
            _toastMessage.emit("Deleted '$category' transactions for this period")
            addNotification("Records Deleted", "All '$category' transactions for this period were deleted.")
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearTransactions()
            repository.clearBudgets()
            repository.clearAccounts()
            createdAccountsCache.clear()
            seedDefaultAccountsIfNeeded()
            playDeleteSound()
            _toastMessage.emit("All data cleared successfully")
            addNotification("All Data Cleared", "All transactions, budgets, and accounts have been wiped.")
        }
    }

    // Budget Operations
    fun saveBudget(categoryName: String, categoryDisplayName: String, amount: Double, previousCategoryName: String? = null) {
        viewModelScope.launch {
            val existingBudget = monthlyBudgets.value.firstOrNull {
                it.category.equals(categoryName, ignoreCase = true) ||
                    (!previousCategoryName.isNullOrBlank() && it.category.equals(previousCategoryName, ignoreCase = true))
            }
            val budget = BudgetEntry(
                id = existingBudget?.id ?: 0,
                category = categoryName,
                amountLimit = amount,
                monthYear = _selectedMonthYear.value
            )
            repository.insertBudget(budget)
            val prevAmount = existingBudget?.amountLimit
            val action = if (existingBudget != null) "updated" else "set"
            _toastMessage.emit("Budget $action for $categoryDisplayName: ₹$amount")
            val notifMsg = if (prevAmount != null)
                "$categoryDisplayName budget updated: ₹${String.format("%.2f", prevAmount)} → ₹${String.format("%.2f", amount)} for ${_selectedMonthYear.value}."
            else
                "$categoryDisplayName budget set to ₹${String.format("%.2f", amount)} for ${_selectedMonthYear.value}."
            addNotification("Budget ${action.replaceFirstChar { it.uppercase() }}", notifMsg)
        }
    }

    fun deleteBudget(budgetId: Int) {
        viewModelScope.launch {
            val budget = monthlyBudgets.value.firstOrNull { it.id == budgetId }
            repository.deleteBudget(budgetId)
            val catName = budget?.category ?: "category"
            _toastMessage.emit("Budget removed for $catName")
            addNotification("Budget Removed", "Budget for '$catName' (${_selectedMonthYear.value}) was removed.")
        }
    }

    /** Copies all budgets from the previous month into the current month.
     *  Skips categories that already have a budget for the current month. */
    fun copyBudgetsFromPreviousMonth() {
        viewModelScope.launch {
            val currentMonth = _selectedMonthYear.value
            val sdf = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault())
            val cal = java.util.Calendar.getInstance().apply {
                try { time = sdf.parse(currentMonth) ?: java.util.Date() } catch (_: Exception) { time = java.util.Date() }
                add(java.util.Calendar.MONTH, -1)
            }
            val prevMonth = sdf.format(cal.time)
            val prevBudgets = repository.getAllBudgetsOnce().filter { it.monthYear == prevMonth }
            val currentBudgets = monthlyBudgets.value
            val currentCategories = currentBudgets.map { it.category.lowercase() }.toSet()
            var copied = 0
            for (prev in prevBudgets) {
                if (!currentCategories.contains(prev.category.lowercase())) {
                    repository.insertBudget(
                        BudgetEntry(id = 0, category = prev.category, amountLimit = prev.amountLimit, monthYear = currentMonth)
                    )
                    copied++
                }
            }
            if (copied > 0) {
                _toastMessage.emit("Copied $copied budget(s) from $prevMonth")
                addNotification("Budgets Copied", "Copied $copied budget(s) from $prevMonth to $currentMonth.")
            } else {
                _toastMessage.emit("No new budgets to copy from $prevMonth")
            }
        }
    }

    // Excel / PDF export. Upcoming items come from the flow the top bar's Upcoming badge keeps collected.
    // Heavy rendering and byte generation run on Dispatchers.IO.
    suspend fun getExcelData(): ByteArray = withContext(Dispatchers.IO) {
        ExcelExporter.exportToExcelBytes(
            allTransactions.value, allAccounts.value, allCustomCategories.value,
            decimals = accountAmountDecimals.value, indianFormat = useIndianNumberFormat.value,
            upcoming = allRecurringTransactions.value, upcomingDone = _upcomingDoneHistory.value
        )
    }

    suspend fun getPdfData(): ByteArray = withContext(Dispatchers.IO) {
        PdfExporter.exportToPdfBytes(
            allTransactions.value, allAccounts.value, allCustomCategories.value,
            decimals = accountAmountDecimals.value, indianFormat = useIndianNumberFormat.value,
            upcoming = allRecurringTransactions.value, upcomingDone = _upcomingDoneHistory.value
        )
    }

    suspend fun writeExcelToUri(context: android.content.Context, uri: android.net.Uri) = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: throw java.io.IOException("Could not open Excel destination")
        output.use {
            ExcelExporter.exportToExcel(
                it, allTransactions.value, allAccounts.value, allCustomCategories.value,
                decimals = accountAmountDecimals.value, indianFormat = useIndianNumberFormat.value,
                upcoming = allRecurringTransactions.value, upcomingDone = _upcomingDoneHistory.value
            )
        }
    }

    suspend fun writePdfToUri(context: android.content.Context, uri: android.net.Uri) = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: throw java.io.IOException("Could not open PDF destination")
        output.use {
            PdfExporter.exportToPdf(
                it, allTransactions.value, allAccounts.value, allCustomCategories.value,
                decimals = accountAmountDecimals.value, indianFormat = useIndianNumberFormat.value,
                upcoming = allRecurringTransactions.value, upcomingDone = _upcomingDoneHistory.value
            )
        }
    }

    // Cloud Synchronization Simulation (Simulates encrypted backup to cloud storage)
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncedStr = MutableStateFlow("Never")
    val lastSyncedStr: StateFlow<String> = _lastSyncedStr.asStateFlow()

    fun triggerCloudSync(emailStr: String) {
        if (emailStr.isEmpty() || !emailStr.contains("@")) {
            viewModelScope.launch {
                _toastMessage.emit("Please enter a valid account email")
            }
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            // Simulate cryptographic verification, sync connection, payload creation
            kotlinx.coroutines.delay(2000)
            _isSyncing.value = false
            _lastSyncedStr.value = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            _toastMessage.emit("Cloud Sync successful for $emailStr!")
        }
    }

    /** Returns true for any recognized wallet result (curated INDIA_WALLETS entry OR the
     * generic "GENERIC_WALLET:" fallback for an unlisted wallet) and EPFO passbook results —
     * excluded from the regular scan. Delegates entirely to SmsParser's single source of
     * truth instead of maintaining a parallel hardcoded ref list here that had to be kept
     * in sync by hand every time a wallet was added (and inevitably fell out of sync). */
    private fun isWalletOrPfResult(parsed: com.example.utils.SmsParsingResult): Boolean {
        val ref = parsed.accountRef ?: ""
        return com.example.utils.SmsParser.walletDisplayNameForRef(ref) != null || parsed.title == "PF Contribution"
    }

    /**
     * SMS scanning is a Pro feature: true while Pro is on; otherwise (a trial or pass that has just
     * run out is switched off first) a note says so and the scan doesn't start.
     */
    private fun proAllowsSmsScan(): Boolean {
        checkAndRevokeExpiredPro()
        if (_isPaidFeaturesEnabled.value) return true
        viewModelScope.launch { _toastMessage.emit("SMS scanning is a Pro feature. Upgrade to AutoLedger Pro to scan your inbox.") }
        return false
    }

    /** Tells the user what BillAutomation changed: one entry each, or a single list after a big scan. */
    private suspend fun reportUpcomingChanges(result: com.example.utils.BillAutomationResult) {
        val messages = result.messages
        if (messages.isEmpty()) return
        if (messages.size <= 3) {
            messages.forEach { (title, message) -> addNotification(title, message) }
        } else {
            val more = if (messages.size > 15) "\n…and ${messages.size - 15} more" else ""
            addNotification("Bills updated from SMS", messages.take(15).joinToString("\n") { (title, message) -> "$title: $message" } + more)
        }
        _toastMessage.emit(if (messages.size == 1) "${messages[0].first}: ${messages[0].second}" else "${messages.size} bill updates. See Notifications.")
    }

    // ── Skipped SMS (payment-like messages the import left out) ───────────────
    val skippedSms: StateFlow<List<SkippedSmsEntry>> = SkippedSms.entries

    fun loadSkippedSms() {
        viewModelScope.launch(Dispatchers.IO) { SkippedSms.load(getApplication()) }
    }

    fun ignoreSkippedSms(entry: SkippedSmsEntry) {
        viewModelScope.launch(Dispatchers.IO) { SkippedSms.dismiss(getApplication(), entry) }
    }

    /** What importing [entry] would record, to show before the user confirms it. */
    fun previewSkippedSms(entry: SkippedSmsEntry) = SmsParser.parseSkipped(entry.body, entry.sender, entry.timestamp)

    fun importSkippedSms(entry: SkippedSmsEntry, accountName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = previewSkippedSms(entry)
            if (parsed == null) {
                _toastMessage.emit("No amount found in this SMS")
                return@launch
            }
            if (db.financeDao().countTransactionsWithSmsBody(entry.body) == 0) {
                DemoData.clearIfActive(getApplication(), db.financeDao())
                val tx = TransactionEntry(
                    title = parsed.title,
                    amount = parsed.amount,
                    category = applyMerchantRulesToCategory(parsed.title, parsed.type) ?: parsed.category.name,
                    type = parsed.type,
                    smsSender = entry.sender,
                    smsBody = entry.body,
                    timestamp = parsed.parsedTimestamp ?: entry.timestamp,
                    note = "[Acc: $accountName]"
                )
                repository.insertTransaction(tx)
                adjustCcAvailableLimit(tx.note, tx.amount, tx.type, reverse = false, txTimestamp = tx.timestamp)
                _toastMessage.emit("Imported: ${tx.title}")
                reportUpcomingChanges(BillAutomation.process(getApplication(), db.financeDao(), emptyList(), since = tx.timestamp - 4 * 24 * 60 * 60 * 1000L))
            }
            SkippedSms.dismiss(getApplication(), entry)
        }
    }

    fun scanDeviceSmsInbox(context: android.content.Context, monthsBack: Int = 3) {
        if (!proAllowsSmsScan()) return
        viewModelScope.launch(Dispatchers.IO) {
            _isSmsParsing.value = true
            try {
                // Real data is arriving: the first import replaces the sample data.
                DemoData.clearIfActive(getApplication(), db.financeDao())
                val contentResolver = context.contentResolver
                val cursor = contentResolver.query(
                    android.net.Uri.parse("content://sms/inbox"),
                    arrayOf("address", "body", "date"),
                    null,
                    null,
                    "date DESC"
                )

                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                    add(java.util.Calendar.MONTH, -(monthsBack - 1))
                }
                val cutoffTime = cal.timeInMillis
                var matchedCount = 0
                val newImportedFingerprints = mutableSetOf<String>()
                // From the database, not the screens' flow, which may be empty (just opened) or still hold the samples cleared above.
                val projectedTransactions = repository.getAllTransactionsOnce().toMutableList()
                val duplicateIndex = TransactionDuplicateIndex(projectedTransactions)
                val billSms = mutableListOf<IncomingSms>()   // for BillAutomation, once the transactions are in
                // Bug 2: clear stale cache so deleted accounts can be recreated
                createdAccountsCache.clear()
                if (cursor != null) {
                    val bodyIndex = cursor.getColumnIndex("body")
                    val addressIndex = cursor.getColumnIndex("address")
                    val dateIndex = cursor.getColumnIndex("date")

                    // Collect all SMS into memory first (enables two-pass processing)
                    // Bug 3: SMS are ordered DATE DESC, so balance-update SMS arrive before the
                    // account-creating regular-transaction SMS. Collect all, then:
                    //   Pass 1 → regular txns (creates accounts)
                    //   Pass 2 → balance updates (accounts now exist in DB)
                    val allRawSms = mutableListOf<Triple<String, String, Long>>() // body, sender, smsDate
                    while (cursor.moveToNext()) {
                        val smsDate = if (dateIndex != -1) cursor.getLong(dateIndex) else System.currentTimeMillis()
                        if (smsDate < cutoffTime) break
                        val body = cursor.getString(bodyIndex) ?: ""
                        val sender = cursor.getString(addressIndex) ?: "Unknown"
                        allRawSms.add(Triple(body, sender, smsDate))
                    }
                    cursor.close()

                    // ── PASS 1: regular income/expense (creates accounts) ─────────────────
                    val deferredBalanceSms = mutableListOf<Triple<String, String, Long>>()
                    val pendingPass1 = mutableListOf<PendingTxItem>()

                    for ((body, sender, smsDate) in allRawSms) {
                        val parsed = SmsParser.parseOffline(body, sender, smsDate)
                        billSms.add(IncomingSms(body, sender, smsDate, parsed = parsed != null))
                        if (parsed != null) {
                            val targetTime = parsed.parsedTimestamp ?: smsDate

                            if (parsed.isBalanceUpdate) {
                                // Defer ALL balance/CC-summary SMS to Pass 2
                                // (CC Summary has availableBalance=null — only updates credit limits)
                                deferredBalanceSms.add(Triple(body, sender, smsDate))
                                continue
                            }

                            // Wallet / PF entries are handled exclusively by scanWalletsPfInbox
                            if (isWalletOrPfResult(parsed)) continue

                            // Guard: skip account creation + transaction if sender is blocklisted
                            if (matchesSmsBlocklistPattern(sender)) continue

                            val walletName = ensureAccountExists(parsed.accountRef, sender, body) ?: continue
                            val incomingRef = com.example.utils.SmsParser.getReferenceNumber(body)
                            val duplicate = duplicateIndex.isDuplicate(
                                body, parsed.title, parsed.amount, parsed.type, targetTime, incomingRef, walletName
                            )
                            if (!duplicate && !matchesSmsBlocklistPattern(walletName) && !matchesSmsBlocklistPattern(sender)) {
                                val finalCategory = applyMerchantRulesToCategory(parsed.title, parsed.type) ?: parsed.category.name
                                // EPFO passbook → store as BALANCE_UPDATE so it doesn't inflate income totals
                                val txType = if (parsed.title == "PF Contribution") "BALANCE_UPDATE" else parsed.type
                                val tx = TransactionEntry(
                                    title = parsed.title,
                                    amount = parsed.amount,
                                    category = finalCategory,
                                    type = txType,
                                    smsSender = sender,
                                    smsBody = body,
                                    timestamp = targetTime,
                                    note = "[Acc: $walletName]"
                                )
                                pendingPass1.add(PendingTxItem(tx, incomingRef, walletName, parsed.availableLimit, parsed.accountRef, parsed.availableBalance))
                                duplicateIndex.add(tx)
                            }
                        }
                    }

                    // ── PASS 1 post: pair EXPENSE↔INCOME as TRANSFER ────────────────────────
                    // Priority 1 — same reference number (UPI, IMPS): most reliable.
                    // Priority 2 — cross-bank NEFT/RTGS: refs differ between banks, so match
                    //   by same amount + timestamps within 4 hours + different accounts +
                    //   the expense SMS explicitly mentions the income account's last 4 digits
                    //   (e.g. "to the credit of A/c XXXXX9553") AND a bank-channel keyword.
                    val usedInPass1 = mutableSetOf<Int>()
                    val pendingInlineSyncs = mutableListOf<PendingInlineSync>()
                    val pendingDatabaseInserts = mutableListOf<TransactionEntry>()
                    val refIndex = mutableMapOf<Pair<String, Double>, MutableList<Int>>()
                    val amountIndex = mutableMapOf<Double, MutableList<Int>>()
                    pendingPass1.forEachIndexed { index, item ->
                        item.refNo?.let { ref ->
                            refIndex.getOrPut(ref to item.tx.amount) { mutableListOf() }.add(index)
                        }
                        amountIndex.getOrPut(item.tx.amount) { mutableListOf() }.add(index)
                    }
                    for (i in pendingPass1.indices) {
                        if (i in usedInPass1) continue
                        val item = pendingPass1[i]

                        val matchIdx: Int? = if (item.tx.type !in listOf("EXPENSE", "INCOME")) {
                            null
                        } else {
                            // Priority 1: same ref number
                            val refMatch = if (item.refNo != null) {
                                refIndex[item.refNo to item.tx.amount]?.firstOrNull { j ->
                                    j != i && j !in usedInPass1 &&
                                    pendingPass1[j].tx.type != item.tx.type &&
                                    pendingPass1[j].tx.type in listOf("EXPENSE", "INCOME")
                                }
                            } else null

                            // Priority 2: cross-bank NEFT/RTGS — no shared ref number
                            val crossBankMatch = if (refMatch == null) {
                                amountIndex[item.tx.amount]?.firstOrNull { j ->
                                    j != i && j !in usedInPass1 &&
                                    pendingPass1[j].tx.type != item.tx.type &&
                                    pendingPass1[j].tx.type in listOf("EXPENSE", "INCOME") &&
                                    pendingPass1[j].walletName != item.walletName &&
                                    kotlin.math.abs(pendingPass1[j].tx.timestamp - item.tx.timestamp) < 4 * 60 * 60 * 1000L &&
                                    run {
                                        // Safety: expense SMS must explicitly name the destination
                                        // account digits AND contain a bank-transfer channel keyword.
                                        // This prevents accidental pairing of coincidental equal-amount
                                        // income+expense transactions.
                                        val expItem = if (item.tx.type == "EXPENSE") item else pendingPass1[j]
                                        val incItem = if (item.tx.type == "INCOME") item else pendingPass1[j]
                                        val expBody = expItem.tx.smsBody?.lowercase() ?: ""
                                        val incRef  = incItem.parsedAccountRef ?: ""
                                        val hasChannel = expBody.contains("neft") || expBody.contains("imps") ||
                                            expBody.contains("rtgs") || expBody.contains("mobile bank") ||
                                            expBody.contains("net bank")
                                        incRef.length >= 3 && expBody.contains(incRef) && hasChannel
                                    }
                                }
                            } else null

                            refMatch ?: crossBankMatch
                        }

                        if (matchIdx != null) {
                            usedInPass1 += i
                            usedInPass1 += matchIdx
                            val expItem = if (item.tx.type == "EXPENSE") item else pendingPass1[matchIdx]
                            val incItem = if (item.tx.type == "INCOME") item else pendingPass1[matchIdx]
                            val transferTx = expItem.tx.copy(
                                category = "TRANSFER",
                                type = "TRANSFER",
                                // [T:A]    = auto-SMS-detected (survives CSV restore, separates from manual transfers)
                                // [IncRef:] = income SMS reference number (survives all restores, enables ref-based dedup)
                                // SMS body is stored in smsBody field (JSON-backed), NOT prepended to note,
                                // so the note field remains clean and user-readable.
                                note = run {
                                    val incomeRef = SmsParser.getReferenceNumber(incItem.tx.smsBody ?: "")
                                    val incRefTag = if (incomeRef != null) "[IncRef: $incomeRef]" else ""
                                    "[Acc: ${expItem.walletName}][To: ${incItem.walletName}][T:A]$incRefTag"
                                }
                            )
                            pendingDatabaseInserts.add(transferTx)
                            projectedTransactions.add(transferTx)
                            newImportedFingerprints.add("${transferTx.title}|${transferTx.amount}|TRANSFER|${transferTx.timestamp}")
                            matchedCount++
                        } else {
                            usedInPass1 += i
                            pendingDatabaseInserts.add(item.tx)
                            adjustCcAvailableLimit(item.tx.note, item.tx.amount, item.tx.type, reverse = false, txTimestamp = item.tx.timestamp)
                            projectedTransactions.add(item.tx)
                            newImportedFingerprints.add("${item.tx.title}|${item.tx.amount}|${item.tx.type}|${item.tx.timestamp}")
                            maybeNotifyBudgetAlert(item.tx, projectedTransactions)
                            if (item.parsedAvailableLimit != null && item.parsedAccountRef != null) {
                                val linkedAccount = repository.getAccountByLastFour(item.parsedAccountRef)
                                if (linkedAccount != null) {
                                    repository.updateAccountAvailableLimit(linkedAccount.id, item.parsedAvailableLimit)
                                }
                            }
                            // If the SMS also reported an available balance (e.g. "Avl bal INR 30,210.12")
                            // for ANY transaction type (income or expense), create a Balance Sync snapshot.
                            // Deferred (see PendingInlineSync) so it's replayed oldest-first after Pass 1,
                            // not in SMS-inbox (newest-first) order.
                            if (item.parsedAvailableBalance != null && item.parsedAccountRef != null) {
                                val txAcct = repository.getAccountByLastFour(item.parsedAccountRef)
                                if (txAcct != null && txAcct.type != "CREDIT_CARD") {
                                    pendingInlineSyncs.add(
                                        PendingInlineSync(txAcct, item.parsedAvailableBalance, item.tx.timestamp + 1L, item.tx.smsBody ?: "", item.tx.smsSender ?: "")
                                    )
                                }
                            }
                            matchedCount++
                        }
                    }

                    repository.insertTransactions(pendingDatabaseInserts)

                    // Replay deferred inline Balance Syncs oldest-first so each one's "unexplained
                    // delta" is computed against every earlier same-account transaction from this
                    // scan, regardless of the order their source SMS appeared in the inbox.
                    for (sync in pendingInlineSyncs.sortedBy { it.timestamp }) {
                        if (createBalanceAdjustIfNeeded(
                            sync.account, sync.reportedBalance, sync.timestamp, sync.smsBody, sync.sender
                        )) {
                            newImportedFingerprints.add("Balance Sync|${sync.reportedBalance}|BALANCE_UPDATE|${sync.timestamp}")
                        }
                    }

                    // ── PASS 2: balance updates (all accounts now in DB) ───────────────────
                    // Sorted oldest-first — `allRawSms`/`deferredBalanceSms` are in SMS-inbox
                    // order (DATE DESC), so without this a later sync's delta would be computed
                    // BEFORE an earlier same-account sync was even applied, comparing against a
                    // stale anchor and showing the same wrong "unexplained" delta on every one.
                    for ((body, sender, smsDate) in deferredBalanceSms.sortedBy { it.third }) {
                        val parsed = SmsParser.parseOffline(body, sender, smsDate) ?: continue
                        val targetTime = parsed.parsedTimestamp ?: smsDate
                        val isCcSummary = parsed.totalCreditLimit != null

                        if (isCcSummary) {
                            // CC Summary: update creditLimit + availableLimit, and create a
                            // BALANCE_UPDATE snapshot so computeWalletBalances is properly anchored.
                            if (parsed.accountRef != null) {
                                var linkedAcc = repository.getAccountByRef(parsed.accountRef)
                                if (linkedAcc == null) {
                                    ensureAccountExists(parsed.accountRef, sender, body)
                                    linkedAcc = repository.getAccountByRef(parsed.accountRef)
                                }
                                if (linkedAcc != null && !isSmsImportBlocked(linkedAcc, sender)) {
                                    val prevCreditLimit = linkedAcc.creditLimit
                                    val prevAvailableLimit = linkedAcc.availableLimit
                                    parsed.availableLimit?.let { repository.updateAccountAvailableLimit(linkedAcc.id, it) }
                                    parsed.totalCreditLimit?.let { repository.updateAccountCreditLimit(linkedAcc.id, it) }
                                    // Write a negative-outstanding snapshot so computeWalletBalances
                                    // seeds the CC wallet balance correctly (same pattern as bank Balance Sync)
                                    val availLimit = parsed.availableLimit ?: linkedAcc.availableLimit
                                    val creditLimit = parsed.totalCreditLimit ?: linkedAcc.creditLimit
                                    if (creditLimit > 0) {
                                        val snapshot = availLimit - creditLimit  // negative = outstanding debt
                                        // Only delete+recreate when the snapshot amount changed.
                                        val existingAmount = repository.getLatestBalanceSyncAmount(linkedAcc.name)
                                        if (existingAmount == null || Math.abs(existingAmount - snapshot) >= 0.01) {
                                            // Use actual SMS received date, NOT the parsed statement date from the body.
                                            // createBalanceAdjustIfNeeded only replaces a snapshot at this EXACT
                                            // timestamp — it no longer wipes the account's entire snapshot history
                                            // (previously via deleteAllBalanceSyncForAccount), which was corrupting
                                            // every past period's running balance the next time it was viewed.
                                            if (createBalanceAdjustIfNeeded(
                                                linkedAcc, snapshot, smsDate, body, sender,
                                                extraNoteTags = com.example.utils.ccSnapshotTags(creditLimit, availLimit),
                                                notificationOverride = "CC Limits Updated" to
                                                    "${linkedAcc.name}: Credit Limit \u20b9${"%.2f".format(prevCreditLimit)} \u2192 \u20b9${"%.2f".format(creditLimit)}, " +
                                                        "Available \u20b9${"%.2f".format(prevAvailableLimit)} \u2192 \u20b9${"%.2f".format(availLimit)}"
                                            )) {
                                                newImportedFingerprints.add("Balance Sync|${snapshot}|BALANCE_UPDATE|$smsDate")
                                                matchedCount++
                                            }
                                        }
                                        // Re-apply post-CC-Summary deltas from Pass 1 transactions.
                                        // Pass 2 overwrote acc.availableLimit with the CC Summary value, which
                                        // loses adjustments for expenses/income that arrived AFTER the CC Summary.
                                        if (parsed.availableLimit != null) {
                                            var adjustedAvail = parsed.availableLimit
                                            for (tx in repository.getTransactionsForAccountAfter(linkedAcc.name, smsDate)) {
                                                if ((tx.type == "EXPENSE" || tx.type == "INCOME")
                                                    && tx.getAccountName() == linkedAcc.name) {
                                                    adjustedAvail += if (tx.type == "EXPENSE") -tx.amount else tx.amount
                                                }
                                            }
                                            if (Math.abs(adjustedAvail - parsed.availableLimit) > 0.01) {
                                                repository.updateAccountAvailableLimit(linkedAcc.id, adjustedAvail)
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (enableBalanceSync.value && parsed.availableBalance != null) {
                            // Regular bank balance SMS: create Balance Sync when Bal Sync is ON
                            val pairs = if (parsed.allBalancePairs.isNotEmpty()) parsed.allBalancePairs
                                        else if (parsed.accountRef != null) listOf(parsed.accountRef to parsed.availableBalance)
                                        else emptyList()
                            for ((ref, bal) in pairs) {
                                var linkedAcc = repository.getAccountByRef(ref)
                                if (linkedAcc != null && !isSmsImportBlocked(linkedAcc, sender)) {
                                    // CC accounts report available credit; convert to snapshot format (avail - limit)
                                    // so that the display formula (creditLimit + bal) gives the correct available credit.
                                    val snapshotBal = if (linkedAcc.type == "CREDIT_CARD" && linkedAcc.creditLimit > 0)
                                        bal - linkedAcc.creditLimit else bal
                                    if (createBalanceAdjustIfNeeded(linkedAcc, snapshotBal, targetTime, body, sender)) {
                                        newImportedFingerprints.add("Balance Sync|${snapshotBal}|BALANCE_UPDATE|$targetTime")
                                        matchedCount++
                                    }
                                }
                                parsed.availableLimit?.let {
                                    val acc = linkedAcc ?: repository.getAccountByRef(ref)
                                    acc?.takeIf { a -> !isSmsImportBlocked(a, sender) }?.let { a -> repository.updateAccountAvailableLimit(a.id, it) }
                                }
                            }
                        }
                    }
                }

                val upcoming = BillAutomation.process(getApplication(), db.financeDao(), billSms, since = cutoffTime, manualScan = true)

                if (newImportedFingerprints.isNotEmpty()) {
                    _recentlyImportedFingerprints.value = newImportedFingerprints
                }
                if (matchedCount > 0) {
                    _toastMessage.emit("Successfully imported $matchedCount transactions from your Inbox!")
                    addNotification("SMS Import", "Imported $matchedCount new transaction(s) from your Inbox.")
                } else if (upcoming.messages.isEmpty()) {
                    _toastMessage.emit("Scan complete. No new transaction messages found.")
                }
                reportUpcomingChanges(upcoming)
                cleanupEmptyDefaultAccounts()
            } catch (e: Exception) {
                Log.e(TAG, "SMS scan failed: ${e.message}", e)
                _toastMessage.emit("SMS Scan failed. Ensure SMS read permission is granted.")
            } finally {
                _isSmsParsing.value = false
                playScanCompleteSound()
            }
        }
    }

    // SMS Simulation Engine
    private val _isSmsParsing = MutableStateFlow(false)
    val isSmsParsing: StateFlow<Boolean> = _isSmsParsing.asStateFlow()

    private val _isWalletPfScanning = MutableStateFlow(false)
    val isWalletPfScanning: StateFlow<Boolean> = _isWalletPfScanning.asStateFlow()

    /** Scans inbox for Wallet (Apay, NeuCoins) and EPFO PF Contribution SMS only. */
    fun scanWalletsPfInbox(context: android.content.Context, monthsBack: Int = 3) {
        if (_isWalletPfScanning.value) return  // prevent concurrent scans / race conditions
        if (!proAllowsSmsScan()) return
        viewModelScope.launch(Dispatchers.IO) {
            _isWalletPfScanning.value = true
            try {
                DemoData.clearIfActive(getApplication(), db.financeDao())   // first import replaces the samples
                val contentResolver = context.contentResolver
                val cursor = contentResolver.query(
                    android.net.Uri.parse("content://sms/inbox"),
                    arrayOf("address", "body", "date"),
                    null, null, "date DESC"
                )
                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                    add(java.util.Calendar.MONTH, -(monthsBack - 1))
                }
                val cutoffTime = cal.timeInMillis
                var matchedCount = 0
                val newImportedFingerprints = mutableSetOf<String>()
                val duplicateIndex = TransactionDuplicateIndex(repository.getAllTransactionsOnce())
                val pendingDatabaseInserts = mutableListOf<TransactionEntry>()
                createdAccountsCache.clear()

                if (cursor != null) {
                    val bodyIndex = cursor.getColumnIndex("body")
                    val addressIndex = cursor.getColumnIndex("address")
                    val dateIndex = cursor.getColumnIndex("date")
                    while (cursor.moveToNext()) {
                        val smsDate = if (dateIndex != -1) cursor.getLong(dateIndex) else System.currentTimeMillis()
                        if (smsDate < cutoffTime) break
                        val body = cursor.getString(bodyIndex) ?: ""
                        val sender = cursor.getString(addressIndex) ?: "Unknown"

                        val parsed = SmsParser.parseOffline(body, sender, smsDate) ?: continue
                        if (!isWalletOrPfResult(parsed)) continue   // only wallet/PF
                        if (matchesSmsBlocklistPattern(sender)) continue

                        val targetTime = parsed.parsedTimestamp ?: smsDate
                        val walletName = ensureAccountExists(parsed.accountRef, sender, body) ?: continue
                        val incomingRef = com.example.utils.SmsParser.getReferenceNumber(body)
                        val duplicate = duplicateIndex.isDuplicate(
                            body, parsed.title, parsed.amount, parsed.type, targetTime, incomingRef, walletName
                        )
                        // Skip PF Contribution INCOME when Bal Sync is ON — balance tracked by the Balance Sync snapshot
                        val skipPfIncome = false // parsed.title == "PF Contribution" && enableBalanceSync.value
                        if (!duplicate && !skipPfIncome && !matchesSmsBlocklistPattern(walletName)) {
                            val finalCategory = applyMerchantRulesToCategory(parsed.title, parsed.type) ?: parsed.category.name
                            val txType = parsed.type
                            val tx = TransactionEntry(
                                title = parsed.title,
                                amount = parsed.amount,
                                category = finalCategory,
                                type = txType,
                                smsSender = sender,
                                smsBody = body,
                                timestamp = targetTime,
                                note = "[Acc: $walletName]"
                            )
                            pendingDatabaseInserts.add(tx)
                            duplicateIndex.add(tx)
                            adjustCcAvailableLimit(tx.note, tx.amount, tx.type, reverse = false, txTimestamp = tx.timestamp)
                            newImportedFingerprints.add("${tx.title}|${tx.amount}|${tx.type}|${tx.timestamp}")
                            matchedCount++
                        }
                        // Wallet/PF balance sync — creates a Balance Sync snapshot whenever the
                        // SMS reported the resulting balance (e.g. wallet "Updated balance: Rs.X"
                        // on a payment, or the PF passbook running total). Previously this only
                        // covered "PF Contribution" and was disabled entirely, so ordinary wallet
                        // transactions (Zomato Money, Paytm, etc.) that mention their post-transaction
                        // balance never synced the wallet's tracked balance at all.
                        if (parsed.availableBalance != null && enableBalanceSync.value && !matchesSmsBlocklistPattern(walletName)) {
                            val walAcc = repository.getAccountByRef(parsed.accountRef ?: "")
                                ?: allAccounts.value.find { it.name == walletName }
                            if (walAcc != null) {
                                repository.insertTransactions(pendingDatabaseInserts)
                                pendingDatabaseInserts.clear()
                                val inserted = createBalanceAdjustIfNeeded(walAcc, parsed.availableBalance!!, targetTime + 1, body, sender)
                                if (inserted) {
                                    newImportedFingerprints.add("Balance Sync|${parsed.availableBalance!!}|BALANCE_UPDATE|${targetTime + 1}")
                                    matchedCount++
                                }
                            }
                        }
                    }
                    cursor.close()
                    repository.insertTransactions(pendingDatabaseInserts)
                }

                if (newImportedFingerprints.isNotEmpty()) {
                    _recentlyImportedFingerprints.value = newImportedFingerprints
                }
                if (matchedCount > 0) {
                    _toastMessage.emit("Imported $matchedCount wallet transaction(s)!")
                } else {
                    _toastMessage.emit("Wallets scan complete. No new entries found.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Wallets scan failed: ${e.message}", e)
                _toastMessage.emit("Wallets scan failed. Check SMS permission.")
            } finally {
                _isWalletPfScanning.value = false
                playScanCompleteSound()
            }
        }
    }

    /**
     * Creates an ADJUST income/expense transaction if the reported balance differs from current computed balance.
     * Returns true if a transaction was created.
     */
    private suspend fun createBalanceAdjustIfNeeded(
        account: Account,
        reportedBalance: Double,
        timestamp: Long,
        smsBody: String,
        sender: String,
        extraNoteTags: String = "",
        notificationOverride: Pair<String, String>? = null
    ): Boolean {
        // Check + replace/insert run inside one Room transaction (see
        // FinanceDao.upsertBalanceSync) so a concurrent import path racing to write the same
        // snapshot can't slip past this check and create a duplicate Balance Sync row.
        // The delta shown in the notification is the UNEXPLAINED portion of the change —
        // reportedBalance minus the balance computeWalletBalances would already predict for
        // this account right before this sync (prior snapshot + every income/expense/transfer
        // since). Comparing straight against the previous snapshot's raw amount (the old way)
        // double-counted every transaction that happened in between, so routine spending showed
        // up as a huge "delta" even though it was already tracked.
        val prevSnap = repository.getLatestBalanceAnchorAmount(account.name)
        val expectedBalance = if (prevSnap != null) {
            val accountTransactions = repository.getTransactionsForAccountBefore(account.name, timestamp)
            computeWalletBalances(
                accountTransactions,
                listOf(account), true, false
            )[account.name] ?: prevSnap
        } else null
        val tx = TransactionEntry(
            title = "Balance Sync",
            amount = reportedBalance,
            category = "",
            type = "BALANCE_UPDATE",
            smsSender = sender,
            smsBody = smsBody,
            timestamp = timestamp,
            note = "[Acc: ${account.name}]$extraNoteTags"
        )
        val inserted = repository.upsertBalanceSync(account.name, timestamp, tx)
        if (!inserted) return false

        val delta = if (expectedBalance != null) reportedBalance - expectedBalance else null
        val deltaTxt = if (delta != null) {
            val sign = if (delta >= 0) "+" else "-"
            " (${sign}\u20b9${String.format("%.2f", kotlin.math.abs(delta))})"
        } else ""
        addNotification(
            "Balance Sync", "${account.name}: \u20b9${String.format("%.2f", reportedBalance)}$deltaTxt",
            refAccountName = account.name, refSyncTimestamp = timestamp, refDeltaAmount = delta
        )
        // notificationOverride (e.g. "CC Limits Updated") is additional context, not a
        // replacement — CC accounts still get the Balance Sync delta notification above.
        if (notificationOverride != null) {
            addNotification(notificationOverride.first, notificationOverride.second)
        }
        return true
    }

    /** Creates an adjustment transaction for the "unexplained" delta shown in a Balance Sync
     *  notification — used when the user taps the notification's "Create missing entry" action
     *  to reconcile a gap the app couldn't otherwise account for (e.g. a transaction SMS that
     *  was never received/parsed). Positive delta = unexplained extra money → INCOME;
     *  negative = unexplained shortfall → EXPENSE. Dated just BEFORE [syncTimestamp] (the actual
     *  Balance Sync this delta came from) — where the real-world mismatch occurred — not today. */
    fun createBalanceSyncAdjustmentTransaction(accountName: String, delta: Double, syncTimestamp: Long) {
        viewModelScope.launch {
            if (kotlin.math.abs(delta) < 0.01) return@launch
            val adjTimestamp = syncTimestamp - 1000L
            // Same (account, timestamp, type) is always produced for the same sync mismatch —
            // re-clicking "Create missing entry" on a notification that was already actioned
            // must not insert a second copy.
            val alreadyExists = allTransactions.value.any {
                it.title == "Balance Sync Adjustment" && it.timestamp == adjTimestamp && it.getAccountName() == accountName
            }
            if (alreadyExists) {
                _toastMessage.emit("Already recorded for $accountName — no duplicate created.")
                return@launch
            }
            val isIncome = delta > 0
            val tx = TransactionEntry(
                title = "Balance Sync Adjustment",
                amount = kotlin.math.abs(delta),
                category = if (isIncome) ExpenseCategory.INCOME_OTHERS.name else ExpenseCategory.OTHERS.name,
                type = if (isIncome) "INCOME" else "EXPENSE",
                timestamp = adjTimestamp,
                note = "[Acc: $accountName]"
            )
            repository.insertTransaction(tx)
            playScanCompleteSound()
            _toastMessage.emit(
                "Created \u20b9${String.format("%.2f", kotlin.math.abs(delta))} ${if (isIncome) "income" else "expense"} adjustment for $accountName."
            )
        }
    }

    fun analyzePastedSms(
        smsBody: String,
        sender: String,
        forcedKeys: List<String>,
        customPatterns: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val cleanBody = smsBody.trim()
            val cleanSender = sender.trim().ifBlank { "Manual-Paste" }
            val selectedKeys = forcedKeys.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
            val customPatternList = customPatterns.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val extractedSenderKey = cleanSender
                .split(Regex("[^A-Za-z]+"))
                .firstOrNull { it.length >= 4 }
                ?.take(4)
                ?.lowercase()

            if (cleanBody.isBlank()) {
                _toastMessage.emit("Paste an SMS body before analyzing.")
                return@launch
            }

            val assistedBody = buildString {
                append(cleanBody)
                val helperTerms = buildList {
                    addAll(selectedKeys)
                    if (!extractedSenderKey.isNullOrBlank()) add(extractedSenderKey)
                    customPatternList.forEach { pattern ->
                        val regexMatched = runCatching { Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(cleanBody) }
                            .getOrDefault(false)
                        if (!regexMatched) {
                            addAll(
                                pattern.split(Regex("[^A-Za-z0-9@._-]+"))
                                    .map { it.trim() }
                                    .filter { it.length > 1 }
                            )
                        } else {
                            add(pattern)
                        }
                    }
                }.distinct()

                if (helperTerms.isNotEmpty()) {
                    append(' ')
                    append(helperTerms.joinToString(" "))
                }
            }

            processManualSmsImport(
                smsBody = cleanBody,
                parserBody = cleanBody,  // use original body — force keys must NOT pollute type detection
                sender = cleanSender,
                bypassExclusionFilter = true,  // user explicitly chose to import this SMS
                progressMessage = if (customPatternList.isEmpty()) {
                    "Analyzing pasted SMS..."
                } else {
                    "Analyzing pasted SMS with custom patterns..."
                }
            )
        }
    }

    fun simulateSmsReceived(smsBody: String, sender: String) {
        analyzePastedSms(smsBody, sender, forcedKeys = listOf("txn"), customPatterns = emptyList())
    }

    /**
     * Scans the device SMS inbox applying custom force-patterns and custom regex patterns in addition
     * to the default SmsParser rules.  For each message that fails the default parse, this function
     * retries with bypassExclusionFilter=true if the body contains at least one of the user-supplied
     * patterns — making the rules "global" for the full inbox run.
     */
    fun scanInboxWithCustomRules(
        context: android.content.Context,
        forcePatterns: List<String>,
        customPatterns: List<String>,
        monthsBack: Int = 3
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                DemoData.clearIfActive(getApplication(), db.financeDao())   // first import replaces the samples
                val contentResolver = context.contentResolver
                val cursor = contentResolver.query(
                    android.net.Uri.parse("content://sms/inbox"),
                    arrayOf("address", "body", "date"),
                    null, null, "date DESC"
                )

                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                    add(java.util.Calendar.MONTH, -(monthsBack - 1))
                }
                val cutoffTime = cal.timeInMillis
                var matchedCount = 0
                val newImportedFingerprints = mutableSetOf<String>()
                val duplicateIndex = TransactionDuplicateIndex(repository.getAllTransactionsOnce())
                // Bug 2: clear stale cache so deleted accounts can be recreated on rescan
                createdAccountsCache.clear()
                // Separate inclusion patterns from exclusion patterns (prefix '!')
                val positiveCustom = customPatterns.filter { !it.trimStart().startsWith("!") }
                val negativePatterns = customPatterns
                    .filter { it.trimStart().startsWith("!") }
                    .map { it.trimStart().removePrefix("!").trim().removeSurrounding("(", ")").trim().lowercase() }
                    .filter { it.isNotBlank() }
                val allPatterns = (forcePatterns + positiveCustom).map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
                val compiledNegativePatterns = negativePatterns.map { pattern ->
                    pattern to runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull()
                }
                val compiledAllPatterns = allPatterns.map { pattern ->
                    pattern to runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull()
                }
                val helperTokens = allPatterns.flatMap { pattern ->
                    pattern.split(Regex("[^A-Za-z0-9@._-]+"))
                        .map { it.trim() }
                        .filter { it.length > 1 }
                }.distinct()
                val importDetails = mutableListOf<String>() // tracks per-tx detail for notification
                val pendingDatabaseInserts = mutableListOf<TransactionEntry>()

                if (cursor != null) {
                    val bodyIndex = cursor.getColumnIndex("body")
                    val addressIndex = cursor.getColumnIndex("address")
                    val dateIndex = cursor.getColumnIndex("date")

                    while (cursor.moveToNext()) {
                        val smsDate = if (dateIndex != -1) cursor.getLong(dateIndex) else System.currentTimeMillis()
                        if (smsDate < cutoffTime) break

                        val body = cursor.getString(bodyIndex) ?: ""
                        val sender = cursor.getString(addressIndex) ?: "Unknown"

                        // Skip if body matches any exclusion pattern (custom pattern starting with !)
                        if (negativePatterns.isNotEmpty()) {
                            val lb = body.lowercase()
                            val isExcluded = compiledNegativePatterns.any { (pattern, regex) ->
                                regex?.containsMatchIn(body) ?: lb.contains(pattern)
                            }
                            if (isExcluded) continue
                        }

                        // Check if body matches any selected/custom pattern FIRST
                        // When force patterns are configured, ONLY include SMS that match a selected key —
                        // global INCLUSION_KEYWORDS from SmsFilterUtility are intentionally bypassed here.
                        val lowerBodyForMatch = body.lowercase()
                        val customPatternMatchesBody = allPatterns.isNotEmpty() && compiledAllPatterns.any { (pattern, regex) ->
                            regex?.containsMatchIn(body) ?: lowerBodyForMatch.contains(pattern)
                        }
                        if (allPatterns.isNotEmpty() && !customPatternMatchesBody) continue

                        // 1. Parse with bypass since we already applied our own inclusion check above
                        var parsed = com.example.utils.SmsParser.parseOffline(body, sender, smsDate, allPatterns.isNotEmpty())

                        // Wallet/PF entries: only import when a custom pattern explicitly matches the body
                        if (parsed != null && isWalletOrPfResult(parsed) && !customPatternMatchesBody) continue

                        // 2. Retry with assisted body if default parse failed and body matches a pattern
                        if (parsed == null && customPatternMatchesBody) {
                            val assistedBody = buildString {
                                append(body)
                                if (helperTokens.isNotEmpty()) { append(' '); append(helperTokens.joinToString(" ")) }
                            }
                            parsed = com.example.utils.SmsParser.parseOffline(assistedBody, sender, smsDate, true)
                        }

                        if (parsed != null) {
                            val targetTime = parsed.parsedTimestamp ?: smsDate

                            // Handle bank available balance notification SMS (before ensureAccountExists to avoid creating phantom accounts)
                            if (parsed.isBalanceUpdate) {
                                // Balance snapshot: only when Bal Sync ON and actual balance was parsed
                                if (enableBalanceSync.value && parsed.availableBalance != null) {
                                    val pairs = if (parsed.allBalancePairs.isNotEmpty()) parsed.allBalancePairs
                                                else if (parsed.accountRef != null) listOf(parsed.accountRef to parsed.availableBalance)
                                                else emptyList()
                                    for ((ref, bal) in pairs) {
                                        var linkedAcc = repository.getAccountByRef(ref)
                                        if (linkedAcc == null && parsed.totalCreditLimit != null) {
                                            ensureAccountExists(ref, sender, body)
                                            linkedAcc = repository.getAccountByRef(ref)
                                        }
                                        if (linkedAcc != null && !isSmsImportBlocked(linkedAcc, sender)) {
                                            repository.insertTransactions(pendingDatabaseInserts)
                                            pendingDatabaseInserts.clear()
                                            if (createBalanceAdjustIfNeeded(linkedAcc, bal, targetTime, body, sender)) {
                                                newImportedFingerprints.add("Balance Sync|$bal|BALANCE_UPDATE|$targetTime")
                                                matchedCount++
                                            }
                                        }
                                    }
                                }
                                // Always update CC credit limits (regardless of Bal Sync setting)
                                if (parsed.accountRef != null) {
                                    var limitAcc = repository.getAccountByRef(parsed.accountRef)
                                    if (limitAcc == null && parsed.totalCreditLimit != null) {
                                        ensureAccountExists(parsed.accountRef, sender, body)
                                        limitAcc = repository.getAccountByRef(parsed.accountRef)
                                    }
                                    if (limitAcc != null && !isSmsImportBlocked(limitAcc, sender)) {
                                        parsed.availableLimit?.let { repository.updateAccountAvailableLimit(limitAcc.id, it) }
                                        parsed.totalCreditLimit?.let { repository.updateAccountCreditLimit(limitAcc.id, it) }
                                    }
                                }
                                continue
                            }

                            // Guard: skip account creation + transaction if sender is blocklisted
                            if (matchesSmsBlocklistPattern(sender)) continue

                            val walletName = ensureAccountExists(parsed.accountRef, sender, body) ?: continue
                            val incomingRef = com.example.utils.SmsParser.getReferenceNumber(body)
                            val duplicate = duplicateIndex.isDuplicate(
                                body, parsed.title, parsed.amount, parsed.type, targetTime, incomingRef, walletName
                            )
                            // Skip PF Contribution INCOME when Bal Sync is ON
                            val skipPfIncome = parsed.title == "PF Contribution" && enableBalanceSync.value
                            if (!duplicate && !skipPfIncome && !matchesSmsBlocklistPattern(walletName) && !matchesSmsBlocklistPattern(sender)) {
                                val finalCategory = applyMerchantRulesToCategory(parsed.title, parsed.type) ?: parsed.category.name
                                val txType = parsed.type
                                val tx = TransactionEntry(
                                    title = parsed.title,
                                    amount = parsed.amount,
                                    category = finalCategory,
                                    type = txType,
                                    smsSender = sender,
                                    smsBody = body,
                                    timestamp = targetTime,
                                    note = "[Acc: $walletName]"
                                )
                                pendingDatabaseInserts.add(tx)
                                duplicateIndex.add(tx)
                                adjustCcAvailableLimit(tx.note, tx.amount, tx.type, reverse = false, txTimestamp = tx.timestamp)
                                // A CC Payment SMS (e.g. "PAYMENT OF Rs.X RECEIVED...") reports the exact
                                // resulting available limit — apply it directly instead of relying solely on
                                // the delta above, which can drift from the bank's own authoritative figure.
                                if (parsed.availableLimit != null) {
                                    val ccAcct = repository.getAccountByName(walletName)
                                    if (ccAcct != null && ccAcct.type == "CREDIT_CARD") {
                                        repository.updateAccountAvailableLimit(ccAcct.id, parsed.availableLimit)
                                    }
                                }
                                newImportedFingerprints.add("${tx.title}|${tx.amount}|${tx.type}|${tx.timestamp}")
                                // Track import details for notification
                                val matchedKey = compiledAllPatterns.firstOrNull { (pattern, regex) ->
                                    regex?.containsMatchIn(body) ?: body.lowercase().contains(pattern)
                                }?.first
                                importDetails.add("[${matchedKey ?: "?"}] ${parsed.title} ₹${String.format("%.2f", parsed.amount)}")
                                matchedCount++
                            }
                            // Sync passbook total to PF account balance (only when Bal Sync is enabled)
                            if (parsed.title == "PF Contribution" && parsed.availableBalance != null &&
                                enableBalanceSync.value && !matchesSmsBlocklistPattern(walletName) && !matchesSmsBlocklistPattern(sender)) {
                                val pfAcc = repository.getAccountByRef(parsed.accountRef ?: "")
                                    ?: allAccounts.value.find { it.name == walletName }
                                if (pfAcc != null) {
                                    repository.insertTransactions(pendingDatabaseInserts)
                                    pendingDatabaseInserts.clear()
                                    if (createBalanceAdjustIfNeeded(pfAcc, parsed.availableBalance!!, targetTime + 1, body, sender)) {
                                        newImportedFingerprints.add("Balance Sync|${parsed.availableBalance!!}|BALANCE_UPDATE|${targetTime + 1}")
                                    }
                                }
                            }
                        }
                    }
                    cursor.close()
                    repository.insertTransactions(pendingDatabaseInserts)
                }

                if (newImportedFingerprints.isNotEmpty()) {
                    _recentlyImportedFingerprints.value = newImportedFingerprints
                }

                val rulesDesc = if (allPatterns.isNotEmpty()) " (with ${allPatterns.size} custom rule${if (allPatterns.size > 1) "s" else ""})" else ""
                if (matchedCount > 0) {
                    _toastMessage.emit("Imported $matchedCount transaction(s) from inbox$rulesDesc!")
                    val detail = importDetails.take(15).joinToString("\n") +
                        if (importDetails.size > 15) "\n…and ${importDetails.size - 15} more" else ""
                    addNotification("Custom Scan Imported", "Imported $matchedCount transaction(s)$rulesDesc:\n$detail")
                } else {
                    _toastMessage.emit("Scan complete$rulesDesc. No new transactions matched.")
                }
                cleanupEmptyDefaultAccounts()
            } catch (e: Exception) {
                Log.e(TAG, "Custom rule inbox scan failed: ${e.message}", e)
                _toastMessage.emit("SMS scan failed. Ensure SMS read permission is granted.")
            }
        }
    }

    private suspend fun cleanupEmptyDefaultAccounts() {
        val defaultNames = setOf("Cash Wallet", "Savings Account", "Credit Card", "Digital Wallet")
        val accounts = repository.allAccounts.first().filter { it.name in defaultNames }
        for (acc in accounts) {
            if (repository.countTransactionsForAccount(acc.name) == 0) {
                repository.deleteAccount(acc.id)
            }
        }
    }

    private suspend fun processManualSmsImport(
        smsBody: String,
        parserBody: String,
        sender: String,
        progressMessage: String,
        bypassExclusionFilter: Boolean = false
    ) {
        _isSmsParsing.value = true

        // Use offline parser exclusively — this app is fully offline.
        _toastMessage.emit(progressMessage)
        val parsed = withContext(Dispatchers.Default) {
            SmsParser.parseOffline(parserBody, sender, System.currentTimeMillis(), bypassExclusionFilter)
        }

        _isSmsParsing.value = false

        if (parsed == null) {
            _toastMessage.emit("Could not parse this SMS. Check the Sender ID and SMS body format.")
            return
        }

        val targetTime = parsed.parsedTimestamp ?: System.currentTimeMillis()
        // Accumulated across this whole SMS's creations (main tx + any Balance Sync snapshots
        // it also triggers) so all of them get the "NEW" badge, not just the main transaction.
        val newFingerprints = mutableSetOf<String>()

        // CC Summary / balance-notification SMS: update limits only, no Balance Sync entry
        if (parsed.isBalanceUpdate) {
            if (parsed.accountRef != null) {
                // Create CC account if not yet in DB
                var limitAcc = repository.getAccountByRef(parsed.accountRef)
                if (limitAcc == null && parsed.totalCreditLimit != null) {
                    ensureAccountExists(parsed.accountRef, sender, smsBody)
                    limitAcc = repository.getAccountByRef(parsed.accountRef)
                }
                if (limitAcc != null) {
                    val isCcSummary = parsed.totalCreditLimit != null
                    if (isCcSummary) {
                        // CC Summary: update stored limits AND create a negative-outstanding
                        // BALANCE_UPDATE snapshot so computeWalletBalances stays anchored.
                        parsed.availableLimit?.let { repository.updateAccountAvailableLimit(limitAcc.id, it) }
                        parsed.totalCreditLimit?.let { repository.updateAccountCreditLimit(limitAcc.id, it) }
                        val availLimit = parsed.availableLimit ?: limitAcc.availableLimit
                        val creditLimit = parsed.totalCreditLimit ?: limitAcc.creditLimit
                        if (creditLimit > 0) {
                            val snapshot = availLimit - creditLimit  // negative = outstanding debt
                            // `limitAcc` was fetched before the updates above, so it still holds
                            // the PREVIOUS values — used for the before/after notification below.
                            val prevCreditLimit = limitAcc.creditLimit
                            val prevAvailableLimit = limitAcc.availableLimit
                            // Use current time for manual imports — NOT the parsed statement date from the
                            // body. createBalanceAdjustIfNeeded only replaces a snapshot at this EXACT
                            // timestamp — it no longer wipes the account's entire snapshot history
                            // (previously via deleteAllBalanceSyncForAccount), which was corrupting every
                            // past period's running balance the next time it was viewed.
                            val syncTs = System.currentTimeMillis()
                            if (createBalanceAdjustIfNeeded(
                                limitAcc, snapshot, syncTs, smsBody, sender,
                                extraNoteTags = com.example.utils.ccSnapshotTags(creditLimit, availLimit),
                                notificationOverride = "CC Limits Updated" to
                                    "${limitAcc.name}: Credit Limit \u20b9${"%.2f".format(prevCreditLimit)} \u2192 \u20b9${"%.2f".format(creditLimit)}, " +
                                        "Available \u20b9${"%.2f".format(prevAvailableLimit)} \u2192 \u20b9${"%.2f".format(availLimit)}"
                            )) {
                                newFingerprints += "Balance Sync|$snapshot|BALANCE_UPDATE|$syncTs"
                            }
                        }
                        _toastMessage.emit("CC limits updated for ${limitAcc.name}: Available ₹${String.format("%.2f", availLimit)}")
                    } else if (enableBalanceSync.value && parsed.availableBalance != null) {
                        // Regular bank balance SMS: create Balance Sync when Bal Sync is ON
                        // CC accounts report available credit; convert to snapshot format (avail - limit)
                        val snapshotBal = if (limitAcc.type == "CREDIT_CARD" && limitAcc.creditLimit > 0)
                            parsed.availableBalance - limitAcc.creditLimit else parsed.availableBalance
                        if (createBalanceAdjustIfNeeded(limitAcc, snapshotBal, targetTime, smsBody, sender)) {
                            newFingerprints += "Balance Sync|$snapshotBal|BALANCE_UPDATE|$targetTime"
                        }
                        parsed.availableLimit?.let { repository.updateAccountAvailableLimit(limitAcc.id, it) }
                        _toastMessage.emit("Balance updated for ${limitAcc.name}.")
                    } else {
                        _toastMessage.emit("Balance Sync is off — limits noted for ${limitAcc.name}.")
                    }
                } else {
                    _toastMessage.emit("Account not found for ref ${parsed.accountRef}.")
                }
            }
            if (newFingerprints.isNotEmpty()) _recentlyImportedFingerprints.value = newFingerprints
            return
        }

            val walletName = ensureAccountExists(parsed.accountRef, sender, smsBody)
            if (walletName == null) {
                _toastMessage.emit("SMS import skipped because this wallet is blocked from tracking.")
                addNotification("SMS Import Skipped",
                    "Wallet blocked — ₹${parsed.amount} at ${parsed.title} not imported.\nAccount ref: ${parsed.accountRef ?: "—"}")
                return
            }
            val potentialDuplicates = repository.getPotentialDuplicates(parsed.amount, parsed.type, targetTime)
            val incomingRef = com.example.utils.SmsParser.getReferenceNumber(smsBody)
            val duplicate = allTransactions.value.any { existing ->
                isDuplicateImportedTransaction(
                    existing = existing,
                    incomingSmsBody = smsBody,
                    incomingTitle = parsed.title,
                    incomingAmount = parsed.amount,
                    incomingType = parsed.type,
                    incomingTimestamp = targetTime,
                    incomingReference = incomingRef,
                    incomingAccountName = walletName
                )
            } || potentialDuplicates.any { existing ->
                isDuplicateImportedTransaction(
                    existing = existing,
                    incomingSmsBody = smsBody,
                    incomingTitle = parsed.title,
                    incomingAmount = parsed.amount,
                    incomingType = parsed.type,
                    incomingTimestamp = targetTime,
                    incomingReference = incomingRef,
                    incomingAccountName = walletName
                )
            }
            if (duplicate) {
                // For EPFO with Bal Sync ON: still sync passbook balance even if contribution record is a duplicate
                if (parsed.title == "PF Contribution" && parsed.availableBalance != null && enableBalanceSync.value) {
                    val pfAcc = repository.getAccountByRef(parsed.accountRef ?: "")
                        ?: allAccounts.value.find { it.name == walletName }
                    if (pfAcc != null) {
                        if (createBalanceAdjustIfNeeded(pfAcc, parsed.availableBalance!!, targetTime + 1, smsBody, sender)) {
                            newFingerprints += "Balance Sync|${parsed.availableBalance!!}|BALANCE_UPDATE|${targetTime + 1}"
                        }
                    }
                }
                if (newFingerprints.isNotEmpty()) _recentlyImportedFingerprints.value = newFingerprints
                _toastMessage.emit("Detected potential duplicate transaction of ₹${parsed.amount} at ${parsed.title}. Skipped.")
                addNotification("SMS Import Skipped",
                    "Duplicate detected — ₹${parsed.amount} at ${parsed.title} already exists.\nBody: ${smsBody.take(80)}${if (smsBody.length > 80) "…" else ""}")
                return
            }

            val learnedCategory = if (parsed.title.isNotBlank()) repository.getLearnedCategoryForTitle(parsed.title) else null
            // PF Contribution is always INCOME
            val txType = parsed.type
            // Skip PF Contribution INCOME when Bal Sync is ON — balance tracked by Balance Sync snapshot
            val skipPfIncome = parsed.title == "PF Contribution" && enableBalanceSync.value
            if (!skipPfIncome) {
                val tx = TransactionEntry(
                    title = parsed.title,
                    amount = parsed.amount,
                    category = learnedCategory ?: parsed.category.name,
                    type = txType,
                    smsSender = sender,
                    smsBody = smsBody,
                    timestamp = targetTime,
                    note = "[Acc: $walletName]"
                )
                repository.insertTransaction(tx)
                adjustCcAvailableLimit(tx.note, tx.amount, tx.type, reverse = false, txTimestamp = tx.timestamp)
                newFingerprints += "${tx.title}|${tx.amount}|${tx.type}|${tx.timestamp}"
                maybeNotifyBudgetAlert(tx, allTransactions.value + tx)
            }
            // Sync passbook total to PF account balance (only when Bal Sync is enabled)
            if (parsed.title == "PF Contribution" && parsed.availableBalance != null && enableBalanceSync.value) {
                val pfAcc = repository.getAccountByRef(parsed.accountRef ?: "")
                    ?: allAccounts.value.find { it.name == walletName }
                if (pfAcc != null) {
                    if (createBalanceAdjustIfNeeded(pfAcc, parsed.availableBalance!!, targetTime + 1, smsBody, sender)) {
                        newFingerprints += "Balance Sync|${parsed.availableBalance!!}|BALANCE_UPDATE|${targetTime + 1}"
                    }
                }
            }

            // Balance Sync: if the SMS also reported an available balance (e.g. "Avl Bal Rs.X")
            // create a balance snapshot for ANY transaction type (income OR expense).
            if (enableBalanceSync.value && parsed.availableBalance != null && parsed.accountRef != null) {
                val balAcc = repository.getAccountByLastFour(parsed.accountRef)
                    ?: repository.getAccountByRef(parsed.accountRef)
                    ?: allAccounts.value.find { it.name == walletName }
                if (balAcc != null && balAcc.type != "CREDIT_CARD") {
                    val bsTs = targetTime + 1L
                    if (createBalanceAdjustIfNeeded(balAcc, parsed.availableBalance!!, bsTs, smsBody, sender)) {
                        newFingerprints += "Balance Sync|${parsed.availableBalance!!}|BALANCE_UPDATE|$bsTs"
                    }
                }
            }

            // Update available + total credit limits for CC accounts
            if (parsed.accountRef != null) {
                val limitAcc = repository.getAccountByRef(parsed.accountRef)
                if (limitAcc != null) {
                    parsed.availableLimit?.let { repository.updateAccountAvailableLimit(limitAcc.id, it) }
                    parsed.totalCreditLimit?.let { repository.updateAccountCreditLimit(limitAcc.id, it) }
                }
            }

            if (newFingerprints.isNotEmpty()) _recentlyImportedFingerprints.value = newFingerprints
            _toastMessage.emit("Auto-Tracked ${if (txType == "INCOME") "Income" else "Expense"}: ₹${parsed.amount} at ${parsed.title}")
    }

    // ── CSV Backup / Restore ──────────────────────────────────────────────────

    /** Writes accounts + transactions as a plain CSV to the URI chosen by the user (SAF CreateDocument). */
    fun exportBackupToUri(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                val budgets = repository.getAllBudgetsOnce()
                val accounts = repository.getAllAccountsOnce()
                val transactions = repository.getAllTransactionsOnce().sortedByDescending { it.timestamp }
                val customCategories = repository.getAllCustomCategoriesOnce()
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw java.io.IOException("Could not open backup destination")
                output.bufferedWriter(Charsets.UTF_8).use { writer ->
                    fun line(value: String) {
                        writer.append(value).append('\n')
                    }

                    line("## ACCOUNTS")
                    line("Name,Type,LastFour,CreditLimit,Balance")
                    for (account in accounts) {
                        val name = account.name.replace(",", ";")
                        line("${name},${account.type},${account.lastFour ?: ""},${account.creditLimit},${account.balance}")
                    }
                    line("")

                    line("## TRANSACTIONS")
                    line("Date,Title,Amount,Category,Type,Account,Note")
                    for (transaction in transactions) {
                        val date = dateFormat.format(Date(transaction.timestamp))
                        val title = transaction.title.replace(",", ";").replace("\"", "").replace("\n", " ")
                        val category = transaction.category.replace(",", ";")
                        val accountName = transaction.getAccountName().replace(",", ";")
                        val note = (transaction.note ?: "").replace(",", ";").replace("\"", "").replace("\n", " | ")
                        line("$date,$title,${transaction.amount},$category,${transaction.type},$accountName,$note")
                    }
                    line("")

                    line("## BUDGETS")
                    line("Category,AmountLimit,MonthYear")
                    for (budget in budgets) {
                        val category = budget.category.replace(",", ";")
                        line("$category,${budget.amountLimit},${budget.monthYear}")
                    }
                    line("")

                    line("## CUSTOM_CATEGORIES")
                    line("Name,IconName,ColorHex")
                    for (category in customCategories) {
                        val name = category.name.replace(",", ";")
                        val icon = category.iconName.replace(",", ";")
                        line("$name,$icon,${category.colorHex}")
                    }
                }
                val txCount = transactions.size
                val budgetCount = budgets.size
                val customCatCount = customCategories.size
                _toastMessage.emit("Backup saved — ${accounts.size} accounts, $txCount transactions, $budgetCount budgets, $customCatCount custom categories.")
                val fileName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "backup.csv"
                addNotification("Manual Backup (CSV)", "Exported: $fileName\n${accounts.size} accounts, $txCount transactions, $budgetCount budgets.")
            } catch (e: Exception) {
                Log.e(TAG, "Export backup failed: ${e.message}", e)
                _toastMessage.emit("Export failed: ${e.message}")
            }
        }
    }

    /** Reads a backup (created by exportBackupToUri) and fully restores accounts + transactions. Auto-detects JSON vs CSV. */
    fun restoreFromBackupUri(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                    ?: run { _toastMessage.emit("Could not open backup file."); return@launch }
                if (content.trimStart().startsWith("{")) {
                    restoreFromJsonContent(content, cleanRestore = false) { _, _ -> }
                } else {
                    restoreFromCsvLines(content.lineSequence(), cleanRestore = false) { _, _ -> }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Restore backup failed: ${e.message}", e)
                _toastMessage.emit("Restore failed: ${e.message}")
            }
        }
    }

    private suspend fun restoreFromJsonContent(content: String, cleanRestore: Boolean, onComplete: (Boolean, String?) -> Unit) {
        try {
            val wrapper = JSONObject(content)
            val encrypted = wrapper.optString("encrypted", "")
            if (encrypted.isEmpty()) throw Exception("Invalid backup format: missing encrypted data")
            val plainJson = SecurityUtils.decrypt(encrypted, BACKUP_KEY)
            val payload = JSONObject(plainJson)
            // A valid backup replaces the sample data instead of merging with it.
            DemoData.clearIfActive(getApplication(), db.financeDao())

            // Load existing fingerprints for dedup (a clean restore replaces everything, so nothing counts as existing)
            val existingTxFingerprints = (if (cleanRestore) emptyList() else repository.getAllTransactionsOnce())
                .mapTo(mutableSetOf()) { "${it.title}|${it.amount}|${it.type}|${it.timestamp}" }
            val existingAccountNames = (if (cleanRestore) emptyList() else repository.getAllAccountsOnce()).mapTo(mutableSetOf()) { it.name }
            val existingBudgetKeys = (if (cleanRestore) emptyList() else repository.getAllBudgetsOnce())
                .mapTo(mutableSetOf()) { "${it.category}|${it.monthYear}" }
            val existingCatNames = (if (cleanRestore) emptyList() else repository.getAllCustomCategoriesOnce()).mapTo(mutableSetOf()) { it.name }

            var accountsRestored = 0
            var txRestored = 0
            var budgetsRestored = 0
            var customCatsRestored = 0
            val accountsToRestore = mutableListOf<Account>()
            val transactionsToRestore = mutableListOf<TransactionEntry>()
            val budgetsToRestore = mutableListOf<BudgetEntry>()
            val categoriesToRestore = mutableListOf<CustomCategory>()

            val accArray = payload.optJSONArray("accounts") ?: JSONArray()
            for (i in 0 until accArray.length()) {
                val obj = accArray.getJSONObject(i)
                val name = obj.getString("name")
                if (existingAccountNames.add(name)) {
                    accountsToRestore.add(accountFromBackupJson(obj))
                    accountsRestored++
                }
            }

            val txArray = payload.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until txArray.length()) {
                val obj = txArray.getJSONObject(i)
                val title = obj.getString("title")
                val amount = obj.getDouble("amount")
                val type = obj.getString("type")
                val ts = obj.getLong("timestamp")
                val fp = "$title|$amount|$type|$ts"
                if (existingTxFingerprints.add(fp)) {
                    transactionsToRestore.add(TransactionEntry(
                        title = title, amount = amount, category = obj.getString("category"),
                        type = type, timestamp = ts,
                        note     = if (obj.isNull("note"))      null else obj.optString("note").ifBlank { null },
                        smsBody  = if (obj.isNull("smsBody"))   null else obj.optString("smsBody").ifBlank { null },
                        smsSender= if (obj.isNull("smsSender")) null else obj.optString("smsSender").ifBlank { null }
                    ))
                    txRestored++
                }
            }

            val budgetArray = payload.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until budgetArray.length()) {
                val obj = budgetArray.getJSONObject(i)
                val key = "${obj.getString("category")}|${obj.getString("monthYear")}"
                if (existingBudgetKeys.add(key)) {
                    budgetsToRestore.add(BudgetEntry(id = 0,
                        category = obj.getString("category"),
                        amountLimit = obj.getDouble("amountLimit"),
                        monthYear = obj.getString("monthYear")
                    ))
                    budgetsRestored++
                }
            }

            val ccArray = payload.optJSONArray("customCategories") ?: JSONArray()
            for (i in 0 until ccArray.length()) {
                val obj = ccArray.getJSONObject(i)
                val name = obj.getString("name")
                if (existingCatNames.add(name)) {
                    categoriesToRestore.add(CustomCategory(id = 0,
                        name = name, iconName = obj.getString("iconName"), colorHex = obj.getString("colorHex")
                    ))
                    customCatsRestored++
                }
            }

            repository.insertRestoreBatch(
                accountsToRestore,
                transactionsToRestore,
                budgetsToRestore,
                categoriesToRestore,
                replaceExisting = cleanRestore
            )
            if (cleanRestore) clearSettingsForCleanRestore()

            // Restore merchant → category rules (merge: add rules not already present — one per
            // pattern AND type, since a pattern may have both an expense and an income rule)
            val merchantRulesArray = payload.optJSONArray("merchantRules")
            if (merchantRulesArray != null && merchantRulesArray.length() > 0) {
                fun ruleKey(r: MerchantCategoryRule) = "${r.pattern.lowercase()}|${r.type}"
                val currentRules = _merchantCategoryRules.value.mapTo(mutableSetOf()) { ruleKey(it) }
                val toAdd = parseMerchantCategoryRules(merchantRulesArray.toString())
                    .map { it.copy(pattern = it.pattern.trim(), category = it.category.trim()) }
                    .filter { it.pattern.isNotBlank() && it.category.isNotBlank() && ruleKey(it) !in currentRules }
                if (toAdd.isNotEmpty()) {
                    val merged = (toAdd + _merchantCategoryRules.value).distinctBy { ruleKey(it) }
                    _merchantCategoryRules.value = merged
                    saveMerchantCategoryRules(merged)
                }
            }

            // Restore Upcoming items + their Completed history (merge: skip ones already present)
            val upcomingArray = payload.optJSONArray("upcoming")
            if (upcomingArray != null && upcomingArray.length() > 0) {
                fun upcomingKey(r: RecurringTransaction) = "${r.title}|${r.amount}|${r.type}|${r.frequency}|${r.startDate}"
                val existingUpcomingKeys = repository.getAllRecurringTransactionsSync().mapTo(mutableSetOf()) { upcomingKey(it) }
                for (i in 0 until upcomingArray.length()) {
                    val rec = UpcomingSchedule.recurringFromJson(upcomingArray.optJSONObject(i)) ?: continue
                    if (existingUpcomingKeys.add(upcomingKey(rec))) repository.insertRecurringTransaction(rec)
                }
            }
            val upcomingHistoryArray = payload.optJSONArray("upcomingHistory")
            if (upcomingHistoryArray != null && upcomingHistoryArray.length() > 0) {
                fun historyKey(e: UpcomingDoneEntry) = "${e.title}|${e.type}|${e.amount}|${e.dueDate}"
                // Read from storage rather than the in-memory copy, which may not have caught up yet
                // with the sample entries removed when the samples were cleared above.
                val currentHistory = UpcomingSchedule.parseHistory(prefs.getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]"))
                val knownKeys = currentHistory.mapTo(mutableSetOf()) { historyKey(it) }
                val incoming = UpcomingSchedule.parseHistory(upcomingHistoryArray.toString()).filter { knownKeys.add(historyKey(it)) }
                if (incoming.isNotEmpty()) saveUpcomingHistory(currentHistory + incoming)
            }

            _toastMessage.emit(
                "${if (cleanRestore) "Restored" else "Merged"} from backup: +$txRestored transactions, +$accountsRestored accounts, " +
                    "+$budgetsRestored budgets, +$customCatsRestored categories.${if (cleanRestore) "" else " Existing records kept."}"
            )
            addNotification("Backup Restored", "${if (cleanRestore) "Restored" else "Merged"} +$txRestored transactions, +$accountsRestored accounts, +$budgetsRestored budgets.")
            playScanCompleteSound()
            withContext(Dispatchers.Main) { onComplete(true, null) }
        } catch (e: Exception) {
            Log.e(TAG, "restoreFromJsonContent failed: ${e.message}", e)
            withContext(Dispatchers.Main) { onComplete(false, e.message) }
        }
    }

    private suspend fun restoreFromCsvLines(lines: Sequence<String>, cleanRestore: Boolean, onComplete: (Boolean, String?) -> Unit) {
        try {
            if (!isCsvBackup(lines)) throw Exception("This isn't an AutoLedger backup file")
            DemoData.clearIfActive(getApplication(), db.financeDao())   // restored data replaces the samples
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            var section = ""
            var accountsRestored = 0
            var txRestored = 0
            var budgetsRestored = 0
            var customCatsRestored = 0
            val accountsToRestore = mutableListOf<Account>()
            val transactionsToRestore = mutableListOf<TransactionEntry>()
            val budgetsToRestore = mutableListOf<BudgetEntry>()
            val categoriesToRestore = mutableListOf<CustomCategory>()

            // Load existing fingerprints for dedup (a clean restore replaces everything, so nothing counts as existing)
            val existingTxFingerprints = (if (cleanRestore) emptyList() else repository.getAllTransactionsOnce())
                .mapTo(mutableSetOf()) { "${it.title}|${it.amount}|${it.type}|${it.timestamp}" }
            val existingAccountNames = (if (cleanRestore) emptyList() else repository.getAllAccountsOnce()).mapTo(mutableSetOf()) { it.name }
            val existingBudgetKeys = (if (cleanRestore) emptyList() else repository.getAllBudgetsOnce())
                .mapTo(mutableSetOf()) { "${it.category}|${it.monthYear}" }
            val existingCatNames = (if (cleanRestore) emptyList() else repository.getAllCustomCategoriesOnce()).mapTo(mutableSetOf()) { it.name }

            for (line in lines) {
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("## ") -> section = trimmed.removePrefix("## ")
                    trimmed.isBlank() || trimmed.startsWith("Name,") ||
                    trimmed.startsWith("Date,") || trimmed.startsWith("Category,") -> { /* skip */ }
                    section == "ACCOUNTS" -> {
                        val cols = trimmed.split(",")
                        if (cols.size >= 5) {
                            val name = cols[0].trim()
                            if (existingAccountNames.add(name)) {
                                accountsToRestore.add(Account(
                                    name = name, type = cols[1].trim(),
                                    lastFour = cols[2].trim().ifBlank { null },
                                    creditLimit = cols[3].trim().toDoubleOrNull() ?: 0.0,
                                    balance = cols[4].trim().toDoubleOrNull() ?: 0.0
                                ))
                                accountsRestored++
                            }
                        }
                    }
                    section == "TRANSACTIONS" -> {
                        val parts = trimmed.split(",", limit = 7)
                        if (parts.size >= 6) {
                            val ts = try { dateFormat.parse(parts[0].trim())?.time ?: System.currentTimeMillis() } catch (_: Exception) { System.currentTimeMillis() }
                            val title = parts[1].trim()
                            val amount = parts[2].trim().toDoubleOrNull() ?: 0.0
                            val type = parts[4].trim()
                            val fp = "$title|$amount|$type|$ts"
                            if (existingTxFingerprints.add(fp)) {
                                val note = if (parts.size >= 7 && parts[6].trim().isNotBlank()) parts[6].trim() else "[Acc: ${parts[5].trim()}]"
                                transactionsToRestore.add(TransactionEntry(
                                    title = title, amount = amount,
                                    category = parts[3].trim(), type = type, timestamp = ts, note = note
                                ))
                                txRestored++
                            }
                        }
                    }
                    section == "BUDGETS" -> {
                        val parts = trimmed.split(",", limit = 3)
                        if (parts.size == 3) {
                            val key = "${parts[0].trim()}|${parts[2].trim()}"
                            if (existingBudgetKeys.add(key)) {
                                budgetsToRestore.add(BudgetEntry(id = 0, category = parts[0].trim(),
                                    amountLimit = parts[1].trim().toDoubleOrNull() ?: 0.0, monthYear = parts[2].trim()))
                                budgetsRestored++
                            }
                        }
                    }
                    section == "CUSTOM_CATEGORIES" -> {
                        val parts = trimmed.split(",", limit = 3)
                        if (parts.size == 3) {
                            val name = parts[0].trim()
                            if (existingCatNames.add(name)) {
                                categoriesToRestore.add(CustomCategory(id = 0, name = name,
                                    iconName = parts[1].trim(), colorHex = parts[2].trim()))
                                customCatsRestored++
                            }
                        }
                    }
                }
            }
            repository.insertRestoreBatch(
                accountsToRestore,
                transactionsToRestore,
                budgetsToRestore,
                categoriesToRestore,
                replaceExisting = cleanRestore
            )
            if (cleanRestore) clearSettingsForCleanRestore()
            _toastMessage.emit(
                "${if (cleanRestore) "Restored" else "Merged"} from backup: +$txRestored transactions, +$accountsRestored accounts, " +
                    "+$budgetsRestored budgets, +$customCatsRestored categories.${if (cleanRestore) "" else " Existing records kept."}"
            )
            addNotification("Backup Restored", "${if (cleanRestore) "Restored" else "Merged"} +$txRestored transactions, +$accountsRestored accounts, +$budgetsRestored budgets.")
            playScanCompleteSound()
            withContext(Dispatchers.Main) { onComplete(true, null) }
        } catch (e: Exception) {
            Log.e(TAG, "restoreFromCsvLines failed: ${e.message}", e)
            withContext(Dispatchers.Main) { onComplete(false, e.message) }
        }
    }

    // Cryptographic Secure Local Backup (legacy — retained for reference)
    fun createSecureBackup(password: String): String? {
        if (password.length < 4) {
            viewModelScope.launch { _toastMessage.emit("Password must be at least 4 characters") }
            return null
        }
        try {
            val backupJson = JSONObject()
            
            // Array of transactions
            val txArray = JSONArray()
            for (tx in allTransactions.value) {
                val txObj = JSONObject().apply {
                    put("title", tx.title)
                    put("amount", tx.amount)
                    put("category", tx.category)
                    put("timestamp", tx.timestamp)
                    put("type", tx.type)
                    put("smsSender", tx.smsSender ?: JSONObject.NULL)
                    put("smsBody", tx.smsBody ?: JSONObject.NULL)
                    put("note", tx.note ?: JSONObject.NULL)
                }
                txArray.put(txObj)
            }
            backupJson.put("transactions", txArray)

            // Array of budgets (fetch all from db synchronously or using a combined state)
            // For simple offline restore, we can backup active monthly budgets
            val budgetArray = JSONArray()
            for (b in monthlyBudgets.value) {
                val bObj = JSONObject().apply {
                    put("category", b.category)
                    put("amountLimit", b.amountLimit)
                    put("monthYear", b.monthYear)
                }
                budgetArray.put(bObj)
            }
            backupJson.put("budgets", budgetArray)

            val plainJsonStr = backupJson.toString()
            val encrypted = SecurityUtils.encrypt(plainJsonStr, password)
            _backupString.value = encrypted
            viewModelScope.launch { _toastMessage.emit("Secure encrypted backup metadata generated!") }
            return encrypted
        } catch (e: Exception) {
            Log.e(TAG, "Backup failed: ${e.message}", e)
            viewModelScope.launch { _toastMessage.emit("Backup failed: ${e.message}") }
        }
        return null
    }

    fun restoreFromSecureBackup(encryptedB64: String, password: String): Boolean {
        if (encryptedB64.isEmpty() || password.isEmpty()) {
            viewModelScope.launch { _toastMessage.emit("Please enter both backup string and passphrase") }
            return false
        }
        return try {
            val decryptedPlainStr = SecurityUtils.decrypt(encryptedB64, password)
            val backupJson = JSONObject(decryptedPlainStr)
            
            val txArray = backupJson.optJSONArray("transactions") ?: JSONArray()
            val budgetArray = backupJson.optJSONArray("budgets") ?: JSONArray()

            viewModelScope.launch {
                DemoData.clearIfActive(getApplication(), db.financeDao())   // restored data replaces the samples
                // Clear existing
                repository.clearTransactions()
                repository.clearBudgets()

                // Restore Transactions
                for (i in 0 until txArray.length()) {
                    val item = txArray.getJSONObject(i)
                    val tx = TransactionEntry(
                        title = item.getString("title"),
                        amount = item.getDouble("amount"),
                        category = item.getString("category"),
                        timestamp = item.getLong("timestamp"),
                        type = item.optString("type", "EXPENSE"),
                        smsSender = if (item.isNull("smsSender")) null else item.getString("smsSender"),
                        smsBody = if (item.isNull("smsBody")) null else item.getString("smsBody"),
                        note = if (item.isNull("note")) null else item.getString("note")
                    )
                    repository.insertTransaction(tx)
                }

                // Restore Budgets
                for (i in 0 until budgetArray.length()) {
                    val item = budgetArray.getJSONObject(i)
                    val b = BudgetEntry(
                        category = item.getString("category"),
                        amountLimit = item.getDouble("amountLimit"),
                        monthYear = item.getString("monthYear")
                    )
                    repository.insertBudget(b)
                }

                _toastMessage.emit("Cryptography restored: ${txArray.length()} transactions & ${budgetArray.length()} budgets successfully!")
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Decryption/Restore failed due to incorrect password or corrupted checksums", e)
            viewModelScope.launch { _toastMessage.emit("Error: Decryption failed. Please check passphrase.") }
            false
        }
    }
}

enum class DisplayMode {
    DAILY, WEEKLY, MONTHLY, THREE_MONTHS, SIX_MONTHS, ONE_YEAR
}

/** The Pro that's on: the free trial, a paid pass that runs out, or the lifetime licence (worst to best). */
enum class ProPlan(val label: String) {
    TRIAL("Free trial"),
    SACHET("Sachet Pass"),
    ANNUAL("Annual Pass"),
    LIFETIME("Lifetime License");

    /** Paid for, unlike the free trial. */
    val isPurchased: Boolean get() = this != TRIAL
}
