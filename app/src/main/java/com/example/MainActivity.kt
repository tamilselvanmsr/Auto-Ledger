package com.example

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.utils.BillAutomation
import com.example.utils.UpcomingDoneEntry
import com.example.utils.UpcomingReminders
import com.example.utils.UpcomingSchedule
import com.example.utils.budgetPace
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.AppColors
import com.example.ui.theme.darkAppColors
import com.example.ui.theme.lightAppColors
import com.example.ui.theme.forestAppColors
import com.example.ui.theme.goldAppColors
import com.example.ui.theme.jadeAppColors
import com.example.ui.theme.sandAppColors
import com.example.ui.theme.midnightAppColors
import com.example.ui.theme.oceanAppColors
import com.example.viewmodel.FinanceViewModel
import com.example.viewmodel.DisplayMode
import com.example.viewmodel.ProPlan
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.text.DecimalFormat
import android.text.format.DateFormat as SystemDateFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.math.sqrt
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb

// Enum representing the five core tabs mimicking MyMoney
enum class AppTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    DASHBOARD("Records", Icons.AutoMirrored.Filled.ReceiptLong),
    ANALYTICS("Analysis", Icons.Default.DonutLarge),
    BUDGETS("Budgets", Icons.Default.Calculate),
    ACCOUNT("Accounts", Icons.Default.AccountBalanceWallet),
    AUTO_SCAN("SMS Scan", Icons.Default.Security)
}

/**
 * The first-run guided tour (FinanceViewModel.tourStep), in order: screen by screen from left to
 * right. Each step's tip (TourTip) sits inside the control it explains; steps whose control is in
 * a menu, a settings window or a details window open it while they're showing.
 */
enum class TourStep(val tab: AppTab, val title: String, val text: String) {
    WELCOME(AppTab.DASHBOARD, "Welcome to AutoLedger", "Here's a quick tour of the main features, screen by screen."),
    UPCOMING(
        AppTab.DASHBOARD, "Upcoming bills & income",
        "Note bills, subscriptions and expected income here. You get a 9 AM reminder before each one is due, " +
            "and they never change your balances."
    ),
    PERIOD(
        AppTab.DASHBOARD, "Period",
        "Use the arrows to move to the previous or next period. The options menu next to it switches between " +
            "daily, weekly, monthly and longer views."
    ),
    DELETE_RECORDS(AppTab.DASHBOARD, "Delete records", "Remove records in bulk from here, for a whole period or a single category."),
    APP_SETTINGS(AppTab.DASHBOARD, "Theme, style & app lock", "Pick a theme, switch to the flat style, or lock the app with your fingerprint."),
    BACKUP_RESTORE(
        AppTab.DASHBOARD, "Backup & restore",
        "Back up your data to a file and restore it on this or a new phone. Export saves your records as Excel or PDF."
    ),
    ANALYSIS_BUDGETED(AppTab.ANALYTICS, "Budgeted only", "Show only the categories you've set a budget for in the breakdown."),
    ANALYSIS_FLOW(
        AppTab.ANALYTICS, "Expense flow",
        "Your spending day by day. Drag across the chart to check any day, or tap a date in the calendar to see its records."
    ),
    BUDGETS_BUDGETED(
        AppTab.BUDGETS, "Budgeted only",
        "Tap this to count only the categories you've budgeted in your monthly total. Tap it again to include all spending."
    ),
    BUDGET_CATEGORY(
        AppTab.BUDGETS, "Budgeted categories",
        "Each one shows this month's spending against its budget. Tap a category to open its details."
    ),
    BUDGET_DETAILS(
        AppTab.BUDGETS, "Category details",
        "The daily breakdown shows your average spend per day so far, the daily target from your budget, and how much " +
            "you can still spend each day this month."
    ),
    ACCOUNT_SETTINGS(AppTab.ACCOUNT, "Account settings", "Amount display, number format and the SMS blocklist live here."),
    SMS_BLOCKLIST(AppTab.ACCOUNT, "SMS blocklist", "Stop importing SMS from senders or accounts you don't want tracked."),
    MERCHANT_RULES(
        AppTab.AUTO_SCAN, "Merchant → Category rules",
        "File every SMS from a merchant under the category you pick, for expenses or income. Scan Inbox above " +
            "imports your messages."
    )
}

/** A tour step's text, plus the sentences that apply only while the sample data or the first-day Pro is there. */
private fun tourText(step: TourStep, samplesActive: Boolean, firstDayPro: Boolean): String = when (step) {
    TourStep.WELCOME -> listOfNotNull(
        "These are sample records so you can look around; your own data replaces them on your first SMS import."
            .takeIf { samplesActive },
        "Pro features are unlocked free for your first day.".takeIf { firstDayPro },
        step.text
    ).joinToString(" ")
    TourStep.MERCHANT_RULES -> if (samplesActive) "${step.text} Your first import replaces the sample data." else step.text
    else -> step.text
}

// Pseudo accounts parsing extension helpers
fun TransactionEntry.getRawAccountName(): String {
    val noteStr = this.note ?: ""
    if (noteStr.contains("[Acc: ")) {
        val start = noteStr.indexOf("[Acc: ") + 6
        val end = noteStr.indexOf("]", start)
        if (end > start) {
            return noteStr.substring(start, end)
        }
    }
    // Try to infer from details
    val body = (this.smsBody ?: "").lowercase()
    val tLower = this.title.lowercase()
    if (body.contains("credit card") || tLower.contains("credit card") || tLower.contains("visa") || tLower.contains("sbi card") || tLower.contains("hdfc card")) {
        return "Credit Card"
    } else if (body.contains("hdfc") || body.contains("sbi") || body.contains("icici") || body.contains("bank") || body.contains("salary") || tLower.contains("salary")) {
        return "Bank Account"
    }
    return "Cash Wallet"
}

fun TransactionEntry.getTransferDestName(): String? {
    val noteStr = this.note ?: return null
    if (noteStr.contains("[To: ")) {
        val start = noteStr.indexOf("[To: ") + 5
        val end = noteStr.indexOf("]", start)
        if (end > start) return noteStr.substring(start, end)
    }
    return null
}

fun TransactionEntry.getAccountName(consolidate: Boolean = false): String {
    val rawName = getRawAccountName()
    if (!consolidate) return rawName
    val lower = rawName.lowercase()
    return when {
        lower.contains("card") || lower.contains("credit") -> "Credit Card"
        lower.contains("bank") || lower.contains("sbi") || lower.contains("hdfc") || lower.contains("icici") || lower.contains("axis") || lower.contains("pnb") -> "Bank Account"
        lower.contains("cash") -> "Cash Wallet"
        lower.contains("wallet") -> "Digital Wallet"
        else -> "Bank Account"
    }
}

/** Appends [Acc: accountName] tag to a note, removing any pre-existing account tag. */
fun makeNoteWithAccount(plainNote: String?, accountName: String): String {
    // Strip any pre-existing [Acc: ...] tag to avoid double-tagging on re-save
    val clean = (plainNote ?: "").replace("\\s*\\[Acc:[^]]*]".toRegex(), "").trim()
    return if (clean.isEmpty()) "[Acc: $accountName]" else "$clean [Acc: $accountName]"
}

/** Strips ALL internal metadata tags, returning only the user-written portion of a note. */
/** Strips all internal metadata tags ([Acc:], [To:], [T:A], [IncRef:]) from a note,
 * returning only the user-visible portion. */
fun userNoteFrom(note: String?): String = (note ?: "")
    .replace(Regex("\\s*\\[Acc:[^]]*]"), "")
    .replace(Regex("\\s*\\[To:[^]]*]"), "")
    .replace(Regex("\\s*\\[T:A]"), "")
    .replace(Regex("\\s*\\[IncRef:[^]]*]"), "")
    .trim()

/** Rebuilds the full note for saving: account tag + preserved transfer metadata + user text. */
/** Reconstructs the full note string: user text + account tag + preserved transfer metadata. */
fun rebuildNote(userNote: String?, accountName: String, originalNote: String?): String {
    val withAccount = makeNoteWithAccount(userNote, accountName)
    val transferTags = buildString {
        Regex("\\[To:[^]]*]").find(originalNote ?: "")?.value?.let { append(it) }
        if ((originalNote ?: "").contains("[T:A]")) append("[T:A]")
        Regex("\\[IncRef:[^]]*]").find(originalNote ?: "")?.value?.let { append(it) }
    }
    return if (transferTags.isNotEmpty()) "$withAccount$transferTags" else withAccount
}

/** Applies the same consolidation rules as getAccountName(consolidate=true) to a raw name string. */
fun consolidateAccountName(raw: String): String {
    val lower = raw.lowercase()
    return when {
        lower.contains("card") || lower.contains("credit") -> "Credit Card"
        lower.contains("bank") || lower.contains("sbi") || lower.contains("hdfc") || lower.contains("icici") || lower.contains("axis") || lower.contains("pnb") -> "Bank Account"
        lower.contains("cash") -> "Cash Wallet"
        lower.contains("wallet") -> "Digital Wallet"
        else -> "Bank Account"
    }
}

// Base balances helper
/** Builds the shared amount DecimalFormat used across every screen, honoring the user's
 * chosen decimal-place count and number-grouping style (Indian "1,00,000" vs Global
 * "100,000"). Indian grouping comes from a two-gap pattern ("#,##,##0") — Java's
 * DecimalFormat natively supports a distinct secondary grouping size when the pattern
 * itself encodes two different comma gaps, no locale juggling required. */
fun amountDecimalFormat(decimals: Int, indianFormat: Boolean): DecimalFormat {
    val integerPart = if (indianFormat) "#,##,##0" else "#,##0"
    return DecimalFormat(if (decimals <= 0) "₹$integerPart" else "₹$integerPart." + "0".repeat(decimals))
}

/** Same grouping rule and decimal places as [amountDecimalFormat] but without the ₹ prefix, for
 * call sites that prepend their own currency symbol/sign. */
fun plainAmountFormat(indianFormat: Boolean, decimals: Int): DecimalFormat {
    val integerPart = if (indianFormat) "#,##,##0" else "#,##0"
    return DecimalFormat(if (decimals <= 0) integerPart else "$integerPart." + "0".repeat(decimals))
}

/** Shrinks a headline amount's font size as the formatted string gets longer, so large
 * balances degrade gracefully instead of truncating into "...". */
fun headlineAmountFontSize(formatted: String): TextUnit = when {
    formatted.length > 15 -> 14.sp
    formatted.length > 12 -> 17.sp
    formatted.length > 9 -> 20.sp
    else -> 22.sp
}

/** The decimal portion of a formatted amount — the LAST "." + digits run — unless it belongs
 * to a compact unit-suffixed figure like "₹1.8K", "₹2.5L" or "₹1.0Cr" (or a percentage), where
 * the lookahead rejects the match so the whole figure keeps one uniform size. */
private val AMOUNT_DECIMAL_REGEX = Regex("""\.\d+(?![\d\p{L}%])""")

/** Renders a formatted amount (e.g. "-₹1,00,000.00 extra") with its decimal portion at 0.6x
 * the surrounding size and in [decimalColor], so "1,00,000" reads as the prominent figure and
 * ".00" sits smaller and quieter beside it, like most finance apps. Any sign/currency prefix
 * and trailing suffix text keep the full size untouched, and compact values ("₹1.8K") are
 * left as-is — see [AMOUNT_DECIMAL_REGEX]. */
fun amountAnnotatedString(formatted: String, decimalScale: Float = 0.6f, decimalColor: Color = Color.Unspecified): AnnotatedString {
    val match = AMOUNT_DECIMAL_REGEX.findAll(formatted).lastOrNull() ?: return AnnotatedString(formatted)
    return buildAnnotatedString {
        append(formatted.substring(0, match.range.first))
        withStyle(SpanStyle(fontSize = decimalScale.em, color = decimalColor)) {
            append(formatted.substring(match.range.first, match.range.last + 1))
        }
        append(formatted.substring(match.range.last + 1))
    }
}

/** Drop-in replacement for `Text(formattedAmount, ...)` that shrinks the decimal portion and
 * draws it in the theme's light grey (the same tertiary color as the Records timestamps) — see
 * [amountAnnotatedString]. Accepts the same common styling params used across the app's amount
 * displays; pass [decimalColor] for an amount drawn on a colored background (e.g. a chart
 * tooltip), where that grey wouldn't read well. */
@Composable
fun AmountText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    decimalColor: Color = Color.Unspecified
) {
    val themeDecimalColor = LocalAppColors.current.textTertiary
    val resolvedDecimalColor = if (decimalColor != Color.Unspecified) decimalColor else themeDecimalColor
    val annotated = remember(text, resolvedDecimalColor) { amountAnnotatedString(text, decimalColor = resolvedDecimalColor) }
    Text(
        text = annotated,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        lineHeight = lineHeight,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign
    )
}

/**
 * Computes the current balance for every wallet by replaying all transactions
 * from the account's base balance (or the most recent BALANCE_UPDATE snapshot).
 * Handles TRANSFER entries, optional account consolidation, and carry-over toggle.
 */
fun computeWalletBalances(
    transactions: List<TransactionEntry>,
    accountsList: List<Account> = emptyList(),
    carryOverPreviousAmount: Boolean = true,
    consolidate: Boolean = false
): Map<String, Double> {
    val balances = mutableMapOf<String, Double>()

    // Step 1 — find the latest BALANCE_UPDATE snapshot per actual account name.
    // Always use consolidate=false so we key by real account name, not generic type.
    val latestSnap = mutableMapOf<String, Pair<Long, Double>>()  // actualName -> (timestamp, absoluteBalance)
    for (tx in transactions) {
        if (tx.type != "BALANCE_UPDATE") continue
        val actualName = tx.getAccountName(consolidate = false)
        val prev = latestSnap[actualName]
        if (prev == null || tx.timestamp > prev.first) {
            latestSnap[actualName] = Pair(tx.timestamp, tx.amount)
        }
    }

    // Step 2 — initialise each balance bucket from snapshot (if present) else account.balance.
    if (accountsList.isEmpty()) {
        balances["Cash Wallet"] = 0.0
        balances["Bank Account"] = 0.0
        balances["Credit Card"] = 0.0
        balances["Digital Wallet"] = 0.0
    } else {
        if (consolidate) {
            balances["Cash Wallet"] = 0.0
            balances["Bank Account"] = 0.0
            balances["Credit Card"] = 0.0
            balances["Digital Wallet"] = 0.0
            for (acc in accountsList) {
                val genericName = when (acc.type) {
                    "CASH" -> "Cash Wallet"
                    "BANK" -> "Bank Account"
                    "CREDIT_CARD" -> "Credit Card"
                    "WALLET" -> "Digital Wallet"
                    else -> "Bank Account"
                }
                val snap = latestSnap[acc.name]
                val startBal = snap?.second ?: (if (carryOverPreviousAmount) acc.balance else 0.0)
                balances[genericName] = (balances[genericName] ?: 0.0) + startBal
            }
        } else {
            for (acc in accountsList) {
                val snap = latestSnap[acc.name]
                balances[acc.name] = snap?.second ?: (if (carryOverPreviousAmount) acc.balance else 0.0)
            }
        }
    }

    // Step 3 — apply regular transactions that occurred AFTER the snapshot.
    // Pre-snapshot transactions are already baked into the snapshot amount.
    for (tx in transactions) {
        if (tx.type == "DUPLICATE" || tx.type == "BALANCE_UPDATE") continue
        val actualName = tx.getAccountName(consolidate = false)
        val snap = latestSnap[actualName]
        // For TRANSFER we skip the outer source-account guard: the TRANSFER branch below checks
        // each side (source AND destination) independently against its own snapshot.
        // Without this exception, a BALANCE_UPDATE on the source account (e.g. HDFC Balance Sync)
        // would silently discard the entire transfer — including the destination credit — even when
        // the destination account (e.g. Indian Bank) has no snapshot that covers this transfer.
        if (tx.type != "TRANSFER" && snap != null && tx.timestamp <= snap.first) continue  // pre-snapshot

        if (tx.type == "TRANSFER") {
            // Deduct from source, credit destination — but only when the transfer falls
            // AFTER that account's own snapshot (checked independently for each side).
            val srcActual = tx.getAccountName(consolidate = false)
            val srcKey    = tx.getAccountName(consolidate)
            val destRaw   = tx.getTransferDestName() ?: continue
            val destKey = if (consolidate) {
                val destAcc = accountsList.find { it.name == destRaw }
                if (destAcc != null) when (destAcc.type) {
                    "CASH" -> "Cash Wallet"
                    "BANK" -> "Bank Account"
                    "CREDIT_CARD" -> "Credit Card"
                    "WALLET" -> "Digital Wallet"
                    else -> "Bank Account"
                } else destRaw
            } else destRaw
            val srcSnap  = latestSnap[srcActual]
            val destSnap = latestSnap[destRaw]  // snapshots are keyed by real account name, also when consolidating
            if (srcSnap  == null || tx.timestamp > srcSnap.first)  balances[srcKey]  = (balances[srcKey]  ?: 0.0) - tx.amount
            if (destSnap == null || tx.timestamp > destSnap.first) balances[destKey] = (balances[destKey] ?: 0.0) + tx.amount
            continue
        }

        val accountKey = tx.getAccountName(consolidate)
        val change = if (tx.type == "INCOME") tx.amount else -tx.amount
        balances[accountKey] = (balances[accountKey] ?: 0.0) + change
    }
    return balances
}


// ═══════════════════════════════════════════════════════════════════════════
// AutoLedger — Personal Finance Tracker  (single-file Compose UI)
//
// Architecture Flow:
//   SMS inbox / Manual entry
//       ↓
//   SmsReceiver / AddTransactionDialog
//       ↓
//   FinanceViewModel  ←→  Room Database
//   (transactions, budgets, accounts, categories, SMS rules)
//       ↓  StateFlow / collectAsStateWithLifecycle
//   MainAppScreen  →  HorizontalPager (5 tabs)
//       ├─ DashboardScreen   (Records)   – wallet cards, grouped tx list
//       ├─ AnalyticsScreen   (Analysis)  – donut/flow/account charts
//       ├─ BudgetsScreen     (Budgets)   – limits, category drag-sort
//       ├─ AccountScreen     (Accounts)  – wallet management, transfers
//       └─ AutoScanHubScreen (SMS Scan)  – on-device SMS parser
//
// Theming:
//   AppColors data class  →  LocalAppColors  →  `val c = LocalAppColors.current`
//   `c.isBorderless` drives the flat/bordered style toggle.
//
// Conventions:
//   `c`          – current AppColors (theme palette)
//   `isPaid`     – Pro features unlocked
//   `rawMonthYear` – period key "yyyy-MM"
//   `txs`        – all transactions from DB (unfiltered)
// ═══════════════════════════════════════════════════════════════════════════

class MainActivity : FragmentActivity() {
    companion object {
        const val EXTRA_DEEPLINK_TARGET = "deeplink_target"
        const val EXTRA_DEEPLINK_CATEGORY = "deeplink_category"
    }

    // Plain ViewModelProvider (not the activity-ktx `by viewModels()` delegate, which isn't
    // pulled in transitively here) — still the same singleton instance Compose's viewModel()
    // resolves to below, since both are backed by this Activity's ViewModelStore.
    private val financeViewModel: FinanceViewModel by lazy {
        androidx.lifecycle.ViewModelProvider(
            this, androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[FinanceViewModel::class.java]
    }

    /** Tapping a system notification (backup / budget alert) should jump straight to that
     * section instead of just opening the app wherever it last was. */
    private fun handleDeepLinkIntent(intent: android.content.Intent?) {
        val target = intent?.getStringExtra(EXTRA_DEEPLINK_TARGET) ?: return
        val categoryKey = intent.getStringExtra(EXTRA_DEEPLINK_CATEGORY)
        financeViewModel.setPendingDeepLink(target, categoryKey)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleDeepLinkIntent(intent)
        // Only a fresh start shows the overdue reminder: no saved state means the app wasn't just
        // recreated (rotation) or restored after Android reclaimed it in the background.
        if (savedInstanceState == null) financeViewModel.showOverduePromptOnLaunch()
        enableEdgeToEdge()
        setContent {
            val vm: FinanceViewModel = financeViewModel
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val isDarkPref by vm.isDarkTheme.collectAsStateWithLifecycle()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val isDark = when (themeMode) {
                "dark", "midnight" -> true
                else   -> systemDark.takeIf { themeMode == "system" } ?: false
            }
            val isFlatStyle by vm.isFlatStyle.collectAsStateWithLifecycle()
            val appColors = when (themeMode) {
                "dark"     -> darkAppColors(flat = isFlatStyle)
                "forest"   -> forestAppColors()
                "gold"     -> goldAppColors()
                "jade"     -> jadeAppColors()
                "sand"     -> sandAppColors()
                "midnight" -> midnightAppColors()
                "ocean"    -> oceanAppColors()
                "light"    -> lightAppColors()
                else       -> if (systemDark) darkAppColors(flat = isFlatStyle) else lightAppColors()
            }.let { if (isFlatStyle) it.copy(isBorderless = true) else it }
            MyApplicationTheme(darkTheme = isDark) {
                androidx.compose.runtime.CompositionLocalProvider(LocalAppColors provides appColors) {
                    AppLockGate(viewModel = vm) {
                        MainAppScreen(vm)
                    }
                }
            }
        }
    }
}

/**
 * Biometric app-lock gate. When [FinanceViewModel.appLockEnabled] is on, this shows a
 * full-screen lock overlay in front of [content] until the user authenticates with the
 * device's fingerprint or face unlock, and re-locks every time the app is backgrounded
 * (ON_STOP) so it can't stay unlocked forever just because it was unlocked once after a
 * cold start. Every biometric API call is wrapped in try/catch so a device/hardware quirk
 * can never crash the app — worst case it shows a Toast and leaves the lock screen up,
 * which itself has a "Disable App Lock" escape hatch so the user is never permanently
 * locked out of their own data (e.g. if they later remove all fingerprints from the device).
 */
@Composable
private fun AppLockGate(viewModel: FinanceViewModel, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    var unlockedThisSession by rememberSaveable { mutableStateOf(false) }
    // Tracks the last-seen value so we can react to a genuine TOGGLE (flip the switch while
    // the app is already open) without also firing on the initial composition/config change
    // (e.g. screen rotation) — that would wrongly force a re-lock every time the activity is
    // recreated while app lock happens to already be on.
    var previousAppLockEnabled by rememberSaveable { mutableStateOf(appLockEnabled) }
    LaunchedEffect(appLockEnabled) {
        if (appLockEnabled != previousAppLockEnabled) {
            // Enabling it -> lock immediately, as visible proof it's now active.
            // Disabling it -> unlock immediately, no reason to keep the lock screen up.
            unlockedThisSession = !appLockEnabled
            previousAppLockEnabled = appLockEnabled
        }
    }

    // Re-lock whenever the app goes to the background.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && appLockEnabled) {
                unlockedThisSession = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launchBiometricPrompt() {
        try {
            val activity = context as? FragmentActivity
            if (activity == null) {
                Toast.makeText(context, "Unable to start App Lock — please restart the app.", Toast.LENGTH_LONG).show()
                return
            }
            // The unified BiometricPrompt API has no cross-device way to force "try face
            // before fingerprint" at the OS level — the system itself decides sensor order
            // (in practice face usually wins anyway since it's passive/no-touch, while
            // fingerprint waits for a deliberate touch). What we CAN control is which one our
            // own prompt text leads with, so default to Face-first wording whenever the
            // device actually has face hardware.
            val hasFaceUnlock = try { context.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE) } catch (_: Exception) { false }
            val allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            when (BiometricManager.from(context).canAuthenticate(allowedAuthenticators)) {
                BiometricManager.BIOMETRIC_SUCCESS -> {
                    val executor = ContextCompat.getMainExecutor(context)
                    val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            try {
                                unlockedThisSession = true
                            } catch (e: Throwable) {
                                Toast.makeText(context, "Unlock error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            try {
                                // User-cancelled / tapped the negative button — not a real error, no toast needed.
                                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                                    errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                                    errorCode != BiometricPrompt.ERROR_CANCELED
                                ) {
                                    Toast.makeText(context, "Authentication error: $errString", Toast.LENGTH_SHORT).show()
                                }
                            } catch (_: Throwable) {}
                        }
                        // Called when a biometric was read but didn't match — the system prompt
                        // already tells the user to try again, nothing else to do here.
                        override fun onAuthenticationFailed() {}
                    })
                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock AutoLedger")
                        .setSubtitle(if (hasFaceUnlock) "Look at your phone to unlock, or use your fingerprint" else "Use your fingerprint to continue")
                        // No manual confirmation step after a face match — matches how most
                        // banking/finance apps feel, since face unlock is already a deliberate
                        // user action (looking at the phone to unlock it).
                        .setConfirmationRequired(false)
                        .setAllowedAuthenticators(allowedAuthenticators)
                        .setNegativeButtonText("Cancel")
                        .build()
                    prompt.authenticate(promptInfo)
                }
                else -> {
                    Toast.makeText(
                        context,
                        "No fingerprint or face lock is set up on this device. Disable App Lock below, or set one up in your device settings first.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } catch (e: Throwable) {
            // Broadened from Exception to Throwable — a library/Fragment-lifecycle
            // incompatibility (e.g. androidx.biometric internals) can surface as an Error
            // subtype (NoSuchMethodError, LinkageError, etc.), which `catch (e: Exception)`
            // does NOT catch, letting it crash the whole app instead of just this feature.
            Toast.makeText(context, "App Lock error: ${e.message ?: "unknown error"}", Toast.LENGTH_SHORT).show()
        }
    }

    if (!appLockEnabled || unlockedThisSession) {
        content()
    } else {
        // Wait for the window to actually have focus before auto-launching the biometric
        // prompt. Without this, returning from ANY other system Activity (a permission
        // dialog, the SAF folder picker, etc.) re-enters this locked branch immediately —
        // since that transition already re-locks the app via the ON_STOP observer above —
        // and firing a brand-new BiometricPrompt the instant this branch (re-)composes,
        // before the window has regained focus, was crashing the app on that return trip.
        // This affected ANY feature that briefly hands focus to another Activity while App
        // Lock is enabled (folder picker, SMS permission request, etc.), not just app startup.
        val view = LocalView.current
        var hasWindowFocus by remember { mutableStateOf(view.hasWindowFocus()) }
        DisposableEffect(view) {
            val listener = android.view.ViewTreeObserver.OnWindowFocusChangeListener { focused ->
                hasWindowFocus = focused
            }
            view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
            onDispose { view.viewTreeObserver.removeOnWindowFocusChangeListener(listener) }
        }
        LaunchedEffect(hasWindowFocus) {
            if (hasWindowFocus) {
                launchBiometricPrompt()
            }
        }
        val c = LocalAppColors.current
        val hasFaceUnlockUi = remember {
            try { context.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE) } catch (_: Exception) { false }
        }
        val lockIcon = if (hasFaceUnlockUi) Icons.Default.Face else Icons.Default.Fingerprint
        Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(shape = CircleShape, color = c.accent.copy(alpha = 0.15f), modifier = Modifier.size(80.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(lockIcon, contentDescription = null, tint = c.accent, modifier = Modifier.size(40.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("AutoLedger Locked", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.text)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (hasFaceUnlockUi) "Use Face Unlock or your fingerprint to continue" else "Use your fingerprint to unlock",
                    color = c.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = { launchBiometricPrompt() },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(0.7f).height(48.dp)
                ) {
                    Icon(lockIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(16.dp))
                // Escape hatch — the user is never permanently locked out of their own data.
                TextButton(onClick = {
                    viewModel.setAppLockEnabled(false)
                    unlockedThisSession = true
                }) {
                    Text("Can't authenticate? Disable App Lock", color = c.textSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * Full-screen, non-dismissible consent screen shown exactly once on the very first launch
 * (gated by [FinanceViewModel.isFirstLaunch]/markAppLaunched), before the user ever reaches
 * the SMS Scan tab. Explains on-device processing + what SMS permission is used for; the
 * user must tap "I Agree & Continue" to proceed — no back-press or tap-outside dismissal,
 * so it can never be skipped by accident.
 */
@Composable
private fun FirstRunConsentDialog(onAgree: () -> Unit) {
    val c = LocalAppColors.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp))
                Surface(shape = CircleShape, color = c.accent.copy(alpha = 0.15f), modifier = Modifier.size(72.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = c.accent, modifier = Modifier.size(36.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("Welcome to AutoLedger", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Before you get started, please read how AutoLedger handles your data.",
                    fontSize = 13.sp, color = c.textSecondary, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
                    ConsentBullet(
                        Icons.Default.PhoneAndroid,
                        "100% On-Device Processing",
                        "Every SMS is parsed entirely on your phone using offline pattern matching. Nothing is uploaded, and no internet connection is ever used to read your messages."
                    )
                    ConsentBullet(
                        Icons.Default.Sms,
                        "SMS Permission",
                        "AutoLedger asks for SMS permission solely to detect bank/wallet transaction messages and auto-track your spending. It is never used for anything else."
                    )
                    ConsentBullet(
                        Icons.Default.Lock,
                        "Your Data Stays Yours",
                        "All records are stored locally in this app's private database. You can revoke SMS access anytime from your device Settings without losing any existing data."
                    )
                }
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = onAgree,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("I Agree & Continue", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ConsentBullet(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Surface(shape = CircleShape, color = c.accent.copy(alpha = 0.12f), modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
            Spacer(Modifier.height(2.dp))
            Text(desc, fontSize = 12.sp, color = c.textSecondary, lineHeight = 16.sp)
        }
    }
}

/**
 * Root app shell — owns the Scaffold (top bar, bottom navigation bar, FAB)
 * and the HorizontalPager that drives tab navigation between the 5 main screens.
 * Also owns app-level overlays: Add Transaction, CSV Export, Backup, Restore, Pro Upgrade.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(viewModel: FinanceViewModel = viewModel()) {
    val context = LocalContext.current
    val c = LocalAppColors.current
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val smsScanMonthsBack by viewModel.smsScanMonthsBack.collectAsStateWithLifecycle()
    val isPaidMain by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
    val isFlatStyleMain by viewModel.isFlatStyle.collectAsStateWithLifecycle()
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val proExpiresAt by viewModel.proExpiresAt.collectAsStateWithLifecycle()
    val proPlan by viewModel.proPlan.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showFirstRunConsent by remember { mutableStateOf(false) }
    var triggerAutoSmsPermissionRequest by remember { mutableStateOf(false) }
    var highlightBudgetCategory by remember { mutableStateOf<String?>(null) }
    // Show a one-time full-screen consent dialog on the very first install. Only after the
    // user taps "I Agree & Continue" do we mark the app as launched and jump to SMS Scan.
    // Later opens resume a first-run tour that was interrupted before it finished.
    LaunchedEffect(Unit) {
        if (viewModel.isFirstLaunch()) {
            showFirstRunConsent = true
        } else {
            viewModel.startTourIfPending()
        }
    }
    // Gesture drawing: disabled by default; double-tap title to toggle.
    // Gesture drawing is disabled; title taps control Pro features
    val gestureEnabled = false
    var titleTapCount by remember { mutableStateOf(0) }
    val titleTapScope = rememberCoroutineScope()
    var titleTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val dashboardListState = rememberLazyListState()
    // Persistent list states for all tabs — created here so they survive tab switches
    val analyticsListState  = rememberLazyListState()
    val budgetsListState    = rememberLazyListState()
    val accountsListState   = rememberLazyListState()
    val smsScanListState    = rememberLazyListState()
    // First-run tour: each step moves to its screen and brings its control into view (the top of
    // that screen, or the Merchant rules card on SMS Scan, kept low enough for its tip to fit above
    // it); see TourStep. Skipping or finishing it lands on SMS Scan's Scan Inbox card.
    val tourStepIndex by viewModel.tourStep.collectAsStateWithLifecycle()
    val tourStep = tourStepIndex?.let { TourStep.entries.getOrNull(it) }
    val tourDensity = LocalDensity.current
    var tourWasRunning by remember { mutableStateOf(false) }
    // Set right before the tour moves to another tab, so the pager slides there (see the pager's
    // currentTab effect) instead of jumping like a bottom-bar tap.
    var slideToNextTab by remember { mutableStateOf(false) }
    // Waits (up to 3 seconds) for [tab]'s screen to settle after sliding in, before scrolling it.
    suspend fun awaitTourScreen(tab: AppTab) {
        kotlinx.coroutines.withTimeoutOrNull(3_000) { viewModel.tourSettledPage.first { it == tab.ordinal } }
    }
    LaunchedEffect(tourStep) {
        val step = tourStep
        if (step == null) {
            if (tourWasRunning) {
                tourWasRunning = false
                slideToNextTab = currentTab != AppTab.AUTO_SCAN
                currentTab = AppTab.AUTO_SCAN
                awaitTourScreen(AppTab.AUTO_SCAN)
                smsScanListState.animateScrollToItem(SMS_SCAN_SCANNER_ITEM)
            }
            return@LaunchedEffect
        }
        tourWasRunning = true
        // On the same screen its list scrolls smoothly to the top; a screen that's about to slide
        // in is set at the top straight away, before it comes into view.
        val sameScreen = currentTab == step.tab
        slideToNextTab = !sameScreen
        currentTab = step.tab
        val listState = when (step.tab) {
            AppTab.DASHBOARD -> dashboardListState
            AppTab.ANALYTICS -> analyticsListState
            AppTab.BUDGETS -> budgetsListState
            AppTab.ACCOUNT -> accountsListState
            AppTab.AUTO_SCAN -> null
        }
        when {
            listState == null -> {
                awaitTourScreen(AppTab.AUTO_SCAN)
                smsScanListState.animateScrollToItem(SMS_SCAN_MERCHANT_RULES_ITEM, -with(tourDensity) { 240.dp.roundToPx() })
            }
            sameScreen -> listState.animateScrollToItem(0)
            else -> listState.scrollToItem(0)
        }
    }
    // The add button hides while the Records list is scrolled somewhere in the middle (so it
    // doesn't cover rows) and fades back in once the list has rested there for 5 seconds.
    var fabRested by remember { mutableStateOf(true) }
    LaunchedEffect(dashboardListState) {
        snapshotFlow { dashboardListState.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) {
                fabRested = false
            } else {
                delay(5_000)
                fabRested = true
            }
        }
    }
    val fabAlpha by animateFloatAsState(
        targetValue = if (currentTab == AppTab.DASHBOARD && !fabRested &&
            dashboardListState.canScrollBackward && dashboardListState.canScrollForward) 0f else 1f,
        animationSpec = tween(durationMillis = 250),
        label = "FabAlpha"
    )

    // Bottom Sheet & Dialog control states
    var showAddDialog by remember { mutableStateOf(false) }
    var showTransactionSavedOverlay by remember { mutableStateOf(false) }
    var showCsvDialog by remember { mutableStateOf(false) }
    var showAppMenu by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showProUpgradeDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showNotificationsPanel by remember { mutableStateOf(false) }
    var showUpcomingScreen by remember { mutableStateOf(false) }
    // Upcoming items that are overdue or due within the next 7 days — the top-bar badge count.
    val recurringForBadge by viewModel.allRecurringTransactions.collectAsStateWithLifecycle()
    val badgeTodayStart = UpcomingSchedule.startOfDay(System.currentTimeMillis())
    val upcomingDueSoonCount = remember(recurringForBadge, badgeTodayStart) {
        val horizon = Calendar.getInstance().apply { timeInMillis = badgeTodayStart; add(Calendar.DAY_OF_YEAR, 8) }.timeInMillis
        recurringForBadge.count { rec -> !rec.autoLog && (UpcomingSchedule.nextDue(rec)?.let { it < horizon } ?: false) }
    }
    var expandedNotificationIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    // Set when the user taps "Create missing entry" on a Balance Sync notification whose
    // reported balance didn't match what the app's own transaction history predicted —
    // (accountName, signed delta, notification timestamp) — triggers the confirm dialog below.
    var pendingSyncAdjustment by remember { mutableStateOf<Triple<String, Double, Long>?>(null) }

    // Tapping a "Backup Completed/Failed" or "Budget Alert" system notification routes here —
    // jump to the relevant tab (and, for a budget, flag which category card to blink) instead
    // of just opening the app to wherever it last was.
    val pendingDeepLink by viewModel.pendingDeepLink.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDeepLink) {
        when (val link = pendingDeepLink) {
            is com.example.viewmodel.FinanceViewModel.PendingDeepLink.Backup -> {
                showBackupDialog = true
                viewModel.clearPendingDeepLink()
            }
            is com.example.viewmodel.FinanceViewModel.PendingDeepLink.Budget -> {
                currentTab = AppTab.BUDGETS
                highlightBudgetCategory = link.categoryKey
                viewModel.clearPendingDeepLink()
            }
            is com.example.viewmodel.FinanceViewModel.PendingDeepLink.Upcoming -> {
                showUpcomingScreen = true
                viewModel.clearPendingDeepLink()
            }
            null -> {}
        }
    }

    val toastMessage = viewModel.toastMessage
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val requestNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    // Asked here on later launches; on a fresh install it's asked once the first-run consent is
    // agreed instead, together with SMS access (see AutoScanHubScreen).
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            !viewModel.isFirstLaunch() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Collect Toast notifications
    LaunchedEffect(key1 = true) {
        toastMessage.collectLatest { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    // A real edit to an existing transaction gets the same fullscreen tick + chime as a
    // new transaction save, instead of a toast — fired only when a field actually changed.
    LaunchedEffect(Unit) {
        viewModel.transactionUpdatedEvent.collect {
            showTransactionSavedOverlay = true
        }
    }

    // Periodically revoke Pro if a trial key has elapsed
    LaunchedEffect(Unit) {
        while (true) {
            viewModel.checkAndRevokeExpiredPro()
            kotlinx.coroutines.delay(60_000L)
        }
    }

    // Merge fingerprints written by SmsReceiver while app was in background
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.mergeReceiverFingerprints()
                viewModel.refreshNotificationsFromPrefs()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Theme-aware palette constants (switch with dark/light mode)
    val darkBg = c.bg
    val cardSurface = c.surface

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("main_scaffold"),
        topBar = {
            Surface(
                shadowElevation = 0.dp,
                color = c.effectiveBg
            ) {
                Column {
                    // Status bar inset — pushes content below the system status bar
                    Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                    // Actual bar content: 10dp top padding (title visually lower) + 2dp bottom
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 9.dp, bottom = 0.dp, start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // ── Logo + Title ──────────────────────────────────────
                        // The tile is placed by padding (not an offset, which only moved its drawing and left
                        // the title crowding it), 10dp from the edge like the page content.
                        Row(
                            modifier = Modifier.weight(1f).padding(start = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = c.accentDim,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalanceWallet,
                                        contentDescription = "Wallet Logo",
                                        tint = c.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            // A bought Pro (a pass or the lifetime licence, not the free trial) adds "PRO" right after the
                            // title, raised like an exponent until the tops of its capitals are level with the title's.
                            // The title with its PRO is nudged 1.5dp toward the tile and 3dp down (placement only, so the
                            // tile and the icons on the right stay where they are).
                            val proPurchased = isPaidMain && proPlan?.isPurchased == true
                            Row(modifier = Modifier.weight(1f, fill = false).offset(x = (-1.5).dp, y = 3.dp)) {
                                Text(
                                    text = "AutoLedger",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    letterSpacing = 0.5.sp,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .alignByBaseline()
                                )
                                if (proPurchased) {
                                    Text(
                                        text = "PRO",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.sp,
                                        letterSpacing = 1.sp,
                                        color = c.accent,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .alignByBaseline()
                                            .padding(start = 2.dp)
                                            // Baselines aligned first, then raised by the difference in cap heights
                                            // (about 0.71 of the font size: 0.71 × (20 − 9) sp). Drawing only, so it
                                            // doesn't move anything else.
                                            .graphicsLayer { translationY = -7.8.sp.toPx() }
                                    )
                                }
                            }
                        }
                        // ── Upcoming (planned bills & income) ──────────────────
                        BadgedBox(
                            badge = {
                                // Vivid orange with a white number, like the bell's red badge but in a
                                // "due soon" colour of its own, so the two counts aren't confused.
                                if (upcomingDueSoonCount > 0) Badge(
                                    containerColor = Color(0xFFFF6D00),
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        if (upcomingDueSoonCount > 99) "99+" else upcomingDueSoonCount.toString(),
                                        fontSize = 9.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        ) {
                            IconButton(onClick = { showUpcomingScreen = true }) {
                                Icon(
                                    imageVector = Icons.Default.Event,
                                    contentDescription = "Upcoming",
                                    tint = if (upcomingDueSoonCount > 0) c.accent else c.textSecondary
                                )
                                TourTip(viewModel, TourStep.UPCOMING)
                            }
                        }
                        // ── Notification bell ─────────────────────────────────
                        val unreadCount = notifications.count { !it.isRead }
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) Badge(
                                    containerColor = Color(0xFFE53935),
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        if (unreadCount > 99) "99+" else unreadCount.toString(),
                                        fontSize = 9.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            IconButton(onClick = {
                                showNotificationsPanel = true
                                viewModel.markAllNotificationsRead()
                            }) {
                                Icon(
                                    imageVector = if (unreadCount > 0) Icons.Default.Notifications else Icons.Default.NotificationsNone,
                                    contentDescription = "Notifications",
                                    tint = if (unreadCount > 0) c.accent else c.textSecondary
                                )
                            }
                        }
                        // ── Hamburger / overflow menu ─────────────────────────
                        // The tour opens this menu for its theme and backup steps, a moment after the
                        // Records screen has settled (and keeps it open while they show, since taps on
                        // a tip count as outside it), then closes it.
                        val appMenuTourStep = tourStep == TourStep.APP_SETTINGS || tourStep == TourStep.BACKUP_RESTORE
                        val appMenuTourOpen = rememberTourWindowOpen(viewModel, TourStep.APP_SETTINGS, TourStep.BACKUP_RESTORE)
                        var appMenuOpenedByTour by remember { mutableStateOf(false) }
                        LaunchedEffect(appMenuTourOpen) {
                            if (appMenuTourOpen) showAppMenu = true else if (appMenuOpenedByTour) showAppMenu = false
                            appMenuOpenedByTour = appMenuTourOpen
                        }
                        Box {
                            IconButton(
                                onClick = { showAppMenu = !showAppMenu },
                                modifier = Modifier.testTag("app_overflow_button")
                            ) {
                                Icon(
                                    imageVector = if (showAppMenu) Icons.Default.Close else Icons.Default.Menu,
                                    contentDescription = "App menu",
                                    tint = c.accent
                                )
                            }
                            DropdownMenu(
                                expanded = showAppMenu,
                                onDismissRequest = { if (!appMenuTourStep) showAppMenu = false },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = c.surface,
                                shadowElevation = 10.dp,
                                modifier = Modifier.widthIn(max = 240.dp)
                            ) {
                                // ── Pro Status entry ──────────────────────────
                                val proLabel = when {
                                    isPaidMain && proExpiresAt > 0L -> {
                                        // Hours (or minutes) on the last day, so a one-day trial doesn't read "0d left".
                                        val leftMs = (proExpiresAt - System.currentTimeMillis()).coerceAtLeast(0L)
                                        val left = when {
                                            leftMs >= 86_400_000L -> "${leftMs / 86_400_000L}d"
                                            leftMs >= 3_600_000L -> "${leftMs / 3_600_000L}h"
                                            else -> "${leftMs / 60_000L}m"
                                        }
                                        // A paid pass shows its name; the free trial reads "Pro Trial".
                                        val plan = proPlan
                                        if (plan != null && plan.isPurchased) "${plan.label} · $left left" else "Pro Trial $left left"
                                    }
                                    isPaidMain -> "AutoLedger Pro"
                                    else -> "Upgrade to Pro"
                                }
                                val proColor = if (isPaidMain) Color(0xFFFFA000) else c.accent
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                if (isPaidMain) Icons.Default.AutoAwesome else Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = proColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(proLabel, color = proColor, fontWeight = FontWeight.Bold)
                                        }
                                    },
                                    onClick = { showAppMenu = false; showProUpgradeDialog = true }
                                )
                                HorizontalDivider(color = c.divider)
                                // ── Theme toggle ─────────────────────────────
                                DropdownMenuItem(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    text = {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                "Theme",
                                                fontSize = 11.sp,
                                                color = c.textSecondary,
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )
                                            // Row 1: Device / Dark
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(
                                                    Triple("Device", Icons.Default.SettingsBrightness, "system"),
                                                    Triple("Dark",   Icons.Default.DarkMode,            "dark")
                                                ).forEach { (label, icon, mode) ->
                                                    val selected = themeMode == mode
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (selected) c.accent else c.surface,
                                                        border = BorderStroke(1.dp, if (selected) c.accent else c.divider),
                                                        modifier = Modifier.weight(1f).clickable { viewModel.setThemeMode(mode); viewModel.setDarkTheme(mode == "dark") }
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                                            Icon(icon, null, tint = if (selected) c.bg else c.textSecondary, modifier = Modifier.size(15.dp))
                                                            Spacer(Modifier.height(3.dp))
                                                            Text(label, fontSize = 9.sp, color = if (selected) c.bg else c.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text("Light themes", fontSize = 9.sp, color = c.textSecondary, modifier = Modifier.padding(bottom = 4.dp))
                                            // Row 2: Light / Gold / Jade / Sand
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                listOf(Triple("Light", Icons.Default.LightMode, "light"), Triple("Gold", Icons.Default.Star, "gold"), Triple("Jade", Icons.Default.Spa, "jade"), Triple("Sand", Icons.Default.WbCloudy, "sand")).forEach { (label, icon, mode) ->
                                                    val selected = themeMode == mode
                                                    Surface(shape = RoundedCornerShape(8.dp), color = if (selected) c.accent else c.surface, border = BorderStroke(1.dp, if (selected) c.accent else c.divider), modifier = Modifier.weight(1f).clickable { viewModel.setThemeMode(mode); viewModel.setDarkTheme(false) }) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Icon(icon, null, tint = if (selected) c.bg else c.textSecondary, modifier = Modifier.size(12.dp)); Spacer(Modifier.height(2.dp)); Text(label, fontSize = 7.5.sp, color = if (selected) c.bg else c.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onClick = {}
                                )
                                // Flat Style + App Lock toggles — Material3's DropdownMenuItem
                                // always enforces its own ~48dp minimum touch-target height
                                // internally (applied AFTER any externally-supplied
                                // heightIn/contentPadding), which is why shrinking those alone
                                // didn't remove the gap between these two rows. Overriding
                                // LocalMinimumInteractiveComponentSize to 0.dp here (same fix
                                // already used elsewhere in this file) actually lets them
                                // shrink to their real content height.
                                androidx.compose.runtime.CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                                // Flat style toggle
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Default.ViewStream, contentDescription = null, tint = if (isFlatStyleMain) c.accent else c.textSecondary, modifier = Modifier.size(16.dp))
                                                Text("Flat Style", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            Switch(
                                                checked = isFlatStyleMain,
                                                onCheckedChange = { viewModel.setFlatStyle(it) },
                                                colors = SwitchDefaults.colors(checkedThumbColor = c.accent, checkedTrackColor = c.accent.copy(0.4f)),
                                                modifier = Modifier.scale(0.8f)
                                            )
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    onClick = { viewModel.setFlatStyle(!isFlatStyleMain) }
                                )
                                // App Lock (biometric) toggle
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Default.Fingerprint, contentDescription = null, tint = if (appLockEnabled) c.accent else c.textSecondary, modifier = Modifier.size(16.dp))
                                                Text("App Lock", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            Switch(
                                                checked = appLockEnabled,
                                                onCheckedChange = { enable ->
                                                    if (!enable) {
                                                        viewModel.setAppLockEnabled(false)
                                                    } else {
                                                        // Only turn it on if the device actually has a usable
                                                        // fingerprint/face lock enrolled — otherwise the user
                                                        // would enable it and then never be able to get back in.
                                                        try {
                                                            val allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
                                                            if (BiometricManager.from(context).canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS) {
                                                                viewModel.setAppLockEnabled(true)
                                                            } else {
                                                                Toast.makeText(context, "Set up a fingerprint or face lock in your device settings first.", Toast.LENGTH_LONG).show()
                                                            }
                                                        } catch (e: Exception) {
                                                            Toast.makeText(context, "Couldn't check biometric availability: ${e.message ?: "unknown error"}", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                },
                                                colors = SwitchDefaults.colors(checkedThumbColor = c.accent, checkedTrackColor = c.accent.copy(0.4f)),
                                                modifier = Modifier.scale(0.8f)
                                            )
                                        }
                                        // Outside the Row: a tip's anchor node would otherwise take a slot in its SpaceBetween.
                                        TourTip(viewModel, TourStep.APP_SETTINGS)
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    onClick = {}
                                )
                                } // end CompositionLocalProvider(LocalMinimumInteractiveComponentSize)
                                HorizontalDivider(color = c.divider)
                                DropdownMenuItem(
                                    text = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Share, contentDescription = "Export", tint = c.accent)
                                            Text("Export", color = c.text)
                                        }
                                    },
                                    onClick = { showAppMenu = false; showCsvDialog = true }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Backup, contentDescription = "Backup", tint = c.income)
                                            Text("Backup", color = c.text)
                                        }
                                    },
                                    onClick = { showAppMenu = false; showBackupDialog = true }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Restore, contentDescription = "Restore", tint = Color(0xFFFFC107))
                                            Text("Restore", color = c.text)
                                        }
                                        TourTip(viewModel, TourStep.BACKUP_RESTORE)
                                    },
                                    onClick = { showAppMenu = false; showRestoreDialog = true }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Explore, contentDescription = null, tint = c.accent)
                                            Text("Take the tour", color = c.text)
                                        }
                                    },
                                    onClick = { showAppMenu = false; viewModel.restartTour() }
                                )
                                HorizontalDivider(color = c.divider)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Ver: ${BuildConfig.VERSION_NAME}",
                                            fontSize = 11.sp,
                                            color = c.textSecondary,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    },
                                    onClick = {},
                                    enabled = false,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                                )
                            }
                    }
                    } // end Row
                } // end Column
            } // end Surface
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = c.border, thickness = 1.dp)
                NavigationBar(
                    containerColor = c.effectiveBg,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets.navigationBars,
                    modifier = Modifier.height(68.dp + with(androidx.compose.ui.platform.LocalDensity.current) {
                        WindowInsets.navigationBars.getBottom(this).toDp()
                    })
                ) {
                    AppTab.values().forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            label = { Text(tab.label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = c.accent,
                                selectedTextColor = c.accent,
                                unselectedIconColor = c.textSecondary,
                                unselectedTextColor = c.textSecondary,
                                indicatorColor = c.accentDim
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentTab == AppTab.DASHBOARD) {
                BoxWithConstraints {
                    val fabSize = if (maxWidth < 360.dp) 48.dp else 56.dp
                    val iconSize = if (maxWidth < 360.dp) 22.dp else 28.dp
                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = c.accent,
                        contentColor = c.bg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .size(fabSize)
                            .testTag("add_transaction_fab")
                            .padding(bottom = 0.dp)
                            .alpha(fabAlpha)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Transaction",
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val appTabValues = AppTab.values()
        val pagerState = rememberPagerState(pageCount = { appTabValues.size })
        // Gesture state — lives here so the pointerInput is on the PARENT Box,
        // never on a sibling composable placed on top (which would intercept all touches).
        var gestureStroke by remember { mutableStateOf<List<androidx.compose.ui.geometry.Offset>>(emptyList()) }
        var gestureLabel by remember { mutableStateOf<String?>(null) }
        var showGestureRestoreConfirm by remember { mutableStateOf(false) }
        val gestureScope = rememberCoroutineScope()
        val availableBackupsForGesture by viewModel.availableBackups.collectAsStateWithLifecycle()

        LaunchedEffect(currentTab) {
            val idx = appTabValues.indexOf(currentTab)
            val slide = slideToNextTab
            slideToNextTab = false
            if (pagerState.currentPage != idx) {
                // The tour slides from screen to screen so each move is easy to follow; bottom-bar
                // taps still switch at once.
                if (slide) {
                    pagerState.animateScrollToPage(idx, animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing))
                } else {
                    pagerState.scrollToPage(idx)
                }
            }
        }
        LaunchedEffect(pagerState.settledPage) {
            val tab = appTabValues[pagerState.settledPage]
            if (tab != currentTab) currentTab = tab
        }
        // Tour tips show only once their screen has settled (not while the pager is moving).
        LaunchedEffect(pagerState) {
            snapshotFlow { if (pagerState.isScrollInProgress) null else pagerState.settledPage }
                .collect { viewModel.setTourSettledPage(it) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(c.effectiveBg)
                // ── Passive gesture observer on the PARENT Box ──────────────
                // PointerEventPass.Final = we see events AFTER the pager processes them.
                // We never call consume() so scrolling/tapping/swipe navigation are unaffected.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pts = mutableListOf(down.position)
                        gestureStroke = listOf(down.position)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            event.changes.firstOrNull { it.id == down.id }?.let {
                                pts.add(it.position)
                                if (pts.size % 4 == 0) gestureStroke = pts.toList()
                            }
                        } while (event.changes.any { it.pressed })
                        gestureStroke = pts.toList()

                        val gesture = if (gestureEnabled) detectDrawnGesture(pts) else null
                        if (gesture != null) {
                            gestureLabel = when (gesture) {
                                "SCAN"    -> "✦ Scanning Inbox…"
                                "BACKUP"  -> "✦ Backing Up…"
                                "RESTORE" -> "✦ Restore Latest Backup?"
                                else      -> null
                            }
                            gestureScope.launch {
                                kotlinx.coroutines.delay(150)
                                when (gesture) {
                                    "SCAN"    -> {
                                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) viewModel.scanDeviceSmsInbox(context, smsScanMonthsBack)
                                    }
                                    "BACKUP"  -> viewModel.executeBackupNow("Gesture") { _, _ -> }
                                    "RESTORE" -> {
                                        viewModel.refreshAvailableBackups()
                                        showGestureRestoreConfirm = true
                                    }
                                }
                                kotlinx.coroutines.delay(1500)
                                gestureLabel = null
                                gestureStroke = emptyList()
                            }
                        } else {
                            gestureScope.launch {
                                kotlinx.coroutines.delay(250)
                                gestureStroke = emptyList()
                            }
                        }
                    }
                }
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                key = { appTabValues[it].name }
            ) { page ->
                when (appTabValues[page]) {
                    AppTab.DASHBOARD -> DashboardScreen(viewModel, dashboardListState)
                    AppTab.BUDGETS   -> BudgetsScreen(
                        viewModel, budgetsListState,
                        highlightCategoryKey = highlightBudgetCategory,
                        onHighlightConsumed = { highlightBudgetCategory = null }
                    )
                    AppTab.ANALYTICS -> AnalyticsScreen(viewModel, analyticsListState)
                    AppTab.ACCOUNT   -> AccountScreen(viewModel, accountsListState, isCurrentTab = currentTab == AppTab.ACCOUNT)
                    AppTab.AUTO_SCAN -> AutoScanHubScreen(
                        viewModel, smsScanListState,
                        autoRequestSmsPermission = triggerAutoSmsPermissionRequest,
                        onAutoRequestConsumed = { triggerAutoSmsPermissionRequest = false }
                    )
                }
            }

            // Stroke trail — only visible when gesture mode is enabled
            val strokeSnap = if (gestureEnabled) gestureStroke else emptyList()
            if (strokeSnap.size > 1) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = Path()
                    path.moveTo(strokeSnap.first().x, strokeSnap.first().y)
                    strokeSnap.drop(1).forEach { path.lineTo(it.x, it.y) }
                    drawPath(path, color = c.accent.copy(alpha = 0.6f),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))
                }
            }

            // Gesture action badge
            gestureLabel?.let { lbl ->
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                    color = c.accent.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 12.dp
                ) {
                    Text(lbl, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp))
                }
            }
        }

        // Gesture-triggered restore: show the latest backup with a confirm prompt
        if (showGestureRestoreConfirm) {
            val latestBackup = availableBackupsForGesture.firstOrNull()
            AlertDialog(
                onDismissRequest = { showGestureRestoreConfirm = false },
                modifier = Modifier.dialogOutline(c),
                containerColor = c.dialogBg,
                title = { Text("Restore Latest Backup", fontWeight = FontWeight.Bold, color = c.text) },
                text = {
                    if (latestBackup == null) {
                        Text("No backups found.", color = c.textSecondary)
                    } else {
                        val sizeStr = when {
                            latestBackup.sizeBytes >= 1_000_000 -> "${String.format("%.1f", latestBackup.sizeBytes / 1_000_000.0)} MB"
                            latestBackup.sizeBytes >= 1_000     -> "${String.format("%.1f", latestBackup.sizeBytes / 1_000.0)} KB"
                            else                                -> "${latestBackup.sizeBytes} B"
                        }
                        Text("Restore \"${latestBackup.name}\" ($sizeStr)?\n\nThis will merge backup data into your current records.",
                            color = c.text.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                },
                confirmButton = {
                    if (latestBackup != null) {
                        Button(
                            onClick = {
                                viewModel.executeRestore(latestBackup, false) { _, _ -> }
                                showGestureRestoreConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg)
                        ) { Text("Restore", fontWeight = FontWeight.Bold) }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showGestureRestoreConfirm = false }) { Text("Cancel", color = c.text) }
                }
            )
        }
    }

    // Modal Dialog: Manual Add Transaction
    if (showAddDialog) {
        AddTransactionDialog(
            viewModel = viewModel,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, amount, categoryName, type, note, timestamp ->
                viewModel.addTransaction(title, amount, categoryName, type, note, timestamp)
                showAddDialog = false
                showTransactionSavedOverlay = true
            }
        )
    }

    // Fullscreen success animation (green checkmark + confirmation tone) shown right after
    // a manual transaction is saved — mirrors the "payment successful" screen UPI apps show.
    if (showTransactionSavedOverlay) {
        TransactionSavedOverlay(onDone = { showTransactionSavedOverlay = false })
    }

    // Modal Dialog: Export CSV Data
    if (showCsvDialog) {
        ExportCsvDialog(
            viewModel = viewModel,
            onDismiss = { showCsvDialog = false }
        )
    }

    if (showBackupDialog) {
        BackupDialog(
            viewModel = viewModel,
            onDismiss = { showBackupDialog = false }
        )
    }

    if (showRestoreDialog) {
        RestoreBackupDialog(
            viewModel = viewModel,
            onDismiss = { showRestoreDialog = false }
        )
    }

    if (showProUpgradeDialog) {
        val allTxs by viewModel.allTransactions.collectAsStateWithLifecycle()
        val sdf = remember { SimpleDateFormat("yyyy-MM", Locale.getDefault()) }
        val thisMonth = sdf.format(java.util.Date())
        val autoTracked = remember(allTxs) {
            allTxs.count { tx -> !tx.smsSender.isNullOrBlank() && sdf.format(java.util.Date(tx.timestamp)) == thisMonth }
        }
        ProUpgradeDialog(
            autoTrackedThisMonth = autoTracked,
            viewModel = viewModel,
            onDismiss = { showProUpgradeDialog = false }
        )
    }

    // ── Notification panel ──────────────────────────────────────────────────
    if (showNotificationsPanel) {
        Dialog(
            onDismissRequest = { showNotificationsPanel = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Dimmed scrim — tap outside panel dismisses
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                            showNotificationsPanel = false
                        }
                )
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.75f)
                    .align(Alignment.Center),
                shape = RoundedCornerShape(16.dp),
                color = c.bg,
                tonalElevation = 4.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header — explicitly uses c.bg, same as the body below, so there's one
                    // consistent color for the whole panel on every theme (including dark,
                    // where c.surface reads as a washed-out/lighter shade against c.bg).
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.bg)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Notifications", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text, modifier = Modifier.weight(1f))
                        if (notifications.isNotEmpty()) {
                            IconButton(onClick = { viewModel.markAllNotificationsRead() }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.DoneAll, contentDescription = "Mark all read", tint = c.income, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.deleteAllNotifications() }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Delete all", tint = Color(0xFFE53935), modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { showNotificationsPanel = false }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = c.divider)
                    if (notifications.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.NotificationsNone, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No notifications", color = c.textSecondary, fontSize = 14.sp)
                            }
                        }
                    } else {
                        // Explicit lineHeight (not the theme default, which is disproportionately
                        // tall for a 12sp label) + trim removes both the leading/trailing font
                        // padding AND the oversized gap between wrapped lines within the message.
                        val notifMessageStyle = LocalTextStyle.current.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both)
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(notifications, key = { _, item -> item.id }) { index, notif ->
                                val isExpanded = notif.id in expandedNotificationIds
                                val (notifIcon, notifIconColor) = notificationIconFor(notif.title)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            // Expand the message IN PLACE instead of opening a
                                            // second popup on top of this panel — the panel stays
                                            // open the whole time.
                                            .clickable {
                                                expandedNotificationIds = if (isExpanded) expandedNotificationIds - notif.id else expandedNotificationIds + notif.id
                                            }
                                            .background(if (!notif.isRead) c.accent.copy(alpha = 0.07f) else Color.Transparent)
                                            .padding(horizontal = 4.dp)
                                            .padding(top = 3.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Surface(shape = CircleShape, color = notifIconColor.copy(alpha = 0.15f), modifier = Modifier.padding(top = 5.dp).size(32.dp)) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(notifIcon, contentDescription = null, tint = notifIconColor, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    notif.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = c.text,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (!notif.isRead) {
                                                    Spacer(Modifier.width(5.dp))
                                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(c.accent))
                                                }
                                                Spacer(Modifier.width(6.dp))
                                                Text(relativeTimeText(notif.timestamp), fontSize = 10.sp, color = c.textSecondary)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                notif.message,
                                                style = notifMessageStyle,
                                                color = c.textSecondary,
                                                maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(notif.timestamp)),
                                                fontSize = 10.sp, color = c.textTertiary
                                            )
                                            // "Balance Sync" notifications carry the exact
                                            // account/timestamp/delta of their underlying sync
                                            // transaction — offer to log the unexplained delta as
                                            // a real entry, dated right BEFORE that sync (where
                                            // the mismatch actually occurred), instead of "today".
                                            val syncAdjustment: Triple<String, Double, Long>? = remember(notif.id) {
                                                val acc = notif.refAccountName
                                                val syncTs = notif.refSyncTimestamp
                                                val delta = notif.refDeltaAmount
                                                if (notif.title == "Balance Sync" && acc != null && syncTs != null &&
                                                    delta != null && kotlin.math.abs(delta) > 0.009
                                                ) Triple(acc, delta, syncTs) else null
                                            }
                                            if (syncAdjustment != null) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    "Create missing \u20b9${"%.2f".format(kotlin.math.abs(syncAdjustment.second))} entry?",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = c.accent,
                                                    modifier = Modifier.clickable {
                                                        pendingSyncAdjustment = syncAdjustment
                                                    }
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteNotification(notif.id) }, modifier = Modifier.padding(start = 4.dp).size(28.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Delete", tint = c.textTertiary, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                    if (index < notifications.lastIndex) {
                                        HorizontalDivider(color = c.divider, thickness = 0.5.dp, modifier = Modifier.padding(start = 42.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } // close outer Box
        }
    }

    // Confirm dialog for "Create missing entry" tapped on a Balance Sync notification.
    pendingSyncAdjustment?.let { (accName, delta, ts) ->
        val isIncome = delta > 0
        AlertDialog(
            onDismissRequest = { pendingSyncAdjustment = null },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg,
            title = { Text(if (isIncome) "Create missing income?" else "Create missing expense?") },
            text = {
                Text(
                    "Create a \u20b9${"%.2f".format(kotlin.math.abs(delta))} ${if (isIncome) "income" else "expense"} " +
                        "entry for $accName, dated just before this sync, to account for this unexplained difference?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createBalanceSyncAdjustmentTransaction(accName, delta, ts)
                    pendingSyncAdjustment = null
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { pendingSyncAdjustment = null }) { Text("Cancel") }
            }
        )
    }

    if (showUpcomingScreen) {
        UpcomingScreen(viewModel = viewModel, onDismiss = { showUpcomingScreen = false; viewModel.clearNewUpcomingRows() })
    }

    // Overdue reminder shown on each fresh app start (see FinanceViewModel.showOverduePromptOnLaunch);
    // opening Upcoming by any route already shows those items, so it dismisses the reminder too (keyed on
    // both, in case the reminder loads after a notification tap already opened Upcoming).
    val overduePrompt by viewModel.overduePrompt.collectAsStateWithLifecycle()
    LaunchedEffect(showUpcomingScreen, overduePrompt) {
        if (showUpcomingScreen && overduePrompt.isNotEmpty()) viewModel.dismissOverduePrompt()
    }
    // It comes up 3 seconds after the app opens (rather than the moment it appears), with a reminder
    // chime. This runs once MainAppScreen is composed, i.e. after any app-lock unlock.
    var overduePromptVisible by remember { mutableStateOf(viewModel.overduePromptAnnounced) }
    LaunchedEffect(overduePrompt.isNotEmpty()) {
        if (overduePrompt.isEmpty()) {
            overduePromptVisible = false
        } else if (!viewModel.overduePromptAnnounced) {
            delay(3_000)
            withFrameNanos { }   // frames pause in the background, so this waits until the app is on screen
            if (!showUpcomingScreen) {
                viewModel.overduePromptAnnounced = true
                viewModel.playOverdueReminderSound()
                overduePromptVisible = true
            }
        } else {
            overduePromptVisible = true
        }
    }
    if (overduePromptVisible && overduePrompt.isNotEmpty() && !showUpcomingScreen) {
        OverdueReminderDialog(
            viewModel = viewModel,
            items = overduePrompt,
            onView = {
                viewModel.dismissOverduePrompt()
                showUpcomingScreen = true
            },
            onLater = { viewModel.dismissOverduePrompt() }
        )
    }

    // ── First-run consent dialog ─────────────────────────────────────────────
    // The tour's first step: a welcome card over Records rather than a tip on a control, coming up
    // a moment after Records has settled.
    val welcomeTourOpen = rememberTourWindowOpen(viewModel, TourStep.WELCOME, delayMs = 400)
    if (welcomeTourOpen) {
        ModernDialogFrame(
            title = TourStep.WELCOME.title,
            icon = Icons.Default.AutoAwesome,
            iconColor = c.accent,
            onDismiss = { viewModel.endTour() },
            actions = {
                TextButton(onClick = { viewModel.endTour() }) { Text("Skip tour", color = c.textSecondary) }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { viewModel.advanceTour(TourStep.entries.size) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Start tour", fontWeight = FontWeight.Bold)
                }
            }
        ) {
            Text(
                tourText(TourStep.WELCOME, viewModel.isSampleDataActive(), viewModel.isFirstDayProRunning()),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = c.textSecondary
            )
        }
    }
    if (showFirstRunConsent) {
        FirstRunConsentDialog(
            onAgree = {
                viewModel.markAppLaunched()
                // A fresh install gets Pro free for its first day, and the guided tour once the
                // SMS permission request that follows has been answered (see AutoScanHubScreen).
                viewModel.grantFirstDayPro()
                viewModel.markTourPending()
                showFirstRunConsent = false
                currentTab = AppTab.AUTO_SCAN
                triggerAutoSmsPermissionRequest = true
            }
        )
    }

}

/** Fullscreen "payment successful" style overlay (green checkmark + success chime),
 * shown briefly right after a manual transaction is saved — mirrors the success screen
 * UPI apps show right after a payment completes. Auto-dismisses itself after a short delay. */
@Composable
private fun TransactionSavedOverlay(onDone: () -> Unit) {
    val successGreen = Color(0xFF00C853)
    val scaleAnim = remember { Animatable(0f) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        // Bundled bell-chime WAV (soft attack + decay, not a raw telephony beep) played on
        // STREAM_MUSIC/USAGE_MEDIA — plenty of users mute their notification sound entirely
        // while keeping media volume up, which left a notification-tone approach silent for
        // them. This is also the stream real payment apps (PhonePe/Paytm/Google Pay) use for
        // their confirmation sounds, since it's audible regardless of ringer settings.
        try {
            val player = android.media.MediaPlayer()
            player.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            val afd = context.resources.openRawResourceFd(com.example.R.raw.tx_success)
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            player.setOnCompletionListener { it.release() }
            player.setOnErrorListener { mp, _, _ -> mp.release(); true }
            player.prepare()
            player.start()
        } catch (_: Throwable) { /* no audio route / silent mode — animation still plays */ }
    }
    LaunchedEffect(Unit) {
        scaleAnim.animateTo(1f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        delay(1100)
        onDone()
    }
    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B3D21)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = successGreen,
                        modifier = Modifier.size(110.dp).scale(scaleAnim.value)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(60.dp))
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("Transaction Saved", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// SCREEN 1 — RECORDS / DASHBOARD
// ═══════════════════════════════════════════════════════════════════════════

/** Records tab — period-aware transaction list grouped by date.
 * Features:
 *  - Multi-wallet balance cards + "All" aggregate
 *  - Daily / Weekly / Monthly / 3M / 6M / 1Y period selector
 *  - Full-text + type / category / account filters
 *  - Running balance column (optional)
 *  - Delete by all / period / category
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: FinanceViewModel, listState: LazyListState) {
    val txs by viewModel.allTransactions.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val isPaid by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val activeMode by viewModel.displayMode.collectAsStateWithLifecycle()
    val anchorTime by viewModel.anchorDate.collectAsStateWithLifecycle()
    val carryOverPreviousAmount by viewModel.carryOverPreviousAmount.collectAsStateWithLifecycle()
    val showTotal by viewModel.showTotal.collectAsStateWithLifecycle()
    val consolidateAccounts by viewModel.consolidateAccounts.collectAsStateWithLifecycle()
    val customCats by viewModel.allCustomCategories.collectAsStateWithLifecycle(emptyList())
    val recentlyImportedFingerprints by viewModel.recentlyImportedFingerprints.collectAsStateWithLifecycle()
    val showRunningBalance by viewModel.showRunningBalance.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accountAmountDecimals by viewModel.accountAmountDecimals.collectAsStateWithLifecycle()
    val useIndianNumberFormat by viewModel.useIndianNumberFormat.collectAsStateWithLifecycle()
    val decFormat = remember(accountAmountDecimals, useIndianNumberFormat) {
        amountDecimalFormat(accountAmountDecimals, useIndianNumberFormat)
    }

    // Backed by the ViewModel (not a plain remember{}) so the selection survives switching
    // away from and back to this tab, which disposes/recomposes this screen from scratch.
    val selectedWallet by viewModel.selectedWalletFilter.collectAsStateWithLifecycle()
    var selectedTxForEdit by remember { mutableStateOf<TransactionEntry?>(null) }
    var allRecordsNotesExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchFilter by remember { mutableStateOf("All") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    // Advanced filter state — multi-select sets
    var filterTypes     by remember { mutableStateOf(setOf<String>()) }
    var filterCategories by remember { mutableStateOf(setOf<String>()) }
    var filterAccounts  by remember { mutableStateOf(setOf<String>()) }
    var showAdvancedFilter by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker  by remember { mutableStateOf(false) }
    val hasActiveFilters = filterTypes.isNotEmpty() || filterCategories.isNotEmpty() || filterAccounts.isNotEmpty()
    val isFilterPanelOpen = isSearchExpanded || showAdvancedFilter
    var showDeleteOptionsSheet by remember { mutableStateOf(false) }

    fun clearAllFilters() {
        searchQuery = ""; searchFilter = "All"
        filterTypes = emptySet(); filterCategories = emptySet(); filterAccounts = emptySet()
        isSearchExpanded = false; showAdvancedFilter = false
        showCategoryPicker = false; showAccountPicker = false
    }

    // Close search/filter on back press
    BackHandler(enabled = isFilterPanelOpen || hasActiveFilters) {
        clearAllFilters()
    }
    var deleteConfirmMode by remember { mutableStateOf("") }
    var selectedDeleteCategory by remember { mutableStateOf("") }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showNetAssetInfo by remember { mutableStateOf(false) }

    val (periodStart, periodEnd) = getPeriodRange(activeMode, anchorTime)

    val periodTransactions = remember(txs, periodStart, periodEnd) {
        txs.filter { tx -> tx.timestamp in periodStart..periodEnd }
    }

    val historicalTransactions = remember(txs, periodEnd, carryOverPreviousAmount) {
        if (carryOverPreviousAmount) txs.filter { it.timestamp <= periodEnd } else emptyList()
    }
    val walletsBalances = remember(
        carryOverPreviousAmount,
        historicalTransactions,
        periodTransactions,
        accounts,
        consolidateAccounts
    ) {
        if (carryOverPreviousAmount) {
            computeWalletBalances(historicalTransactions, accounts, carryOverPreviousAmount = true, consolidate = consolidateAccounts)
        } else {
            computeWalletBalances(periodTransactions, accounts, carryOverPreviousAmount = false, consolidate = consolidateAccounts)
        }
    }

    // Accounts actually shown in Records: hides an account whose balance is effectively
    // zero (within ±0.99 — floating-point residue / sub-rupee noise), regardless of the
    // Account Center's hide setting — UNLESS it had at least one transaction in the
    // currently selected period, in which case it's still shown (e.g. a wallet spent down
    // to ~₹0 this period shouldn't vanish from the period's own transaction list).
    val periodAccountNames = remember(periodTransactions) { periodTransactions.map { it.getAccountName() }.toSet() }
    val visibleRecordsAccounts = accounts.filter { acc ->
        kotlin.math.abs(walletsBalances[acc.name] ?: 0.0) > 0.99 || acc.name in periodAccountNames
    }

    // Running balance per transaction — walks the full transaction history in chronological order
    // and records the account balance (or total across all accounts) at each tx's point in time.
    // Only computed when the toggle is on to avoid unnecessary work.
    val runningBalances: Map<Int, Double> = remember(txs, accounts, selectedWallet, carryOverPreviousAmount, consolidateAccounts, showRunningBalance) {
        if (!showRunningBalance) {
            emptyMap()
        } else {
            val result = mutableMapOf<Int, Double>()
            val balMap = mutableMapOf<String, Double>()
            for (acc in accounts) {
                balMap[acc.name] = if (carryOverPreviousAmount) acc.balance else 0.0
            }
            // Secondary sort: BALANCE_UPDATE must come after INCOME/EXPENSE at the same timestamp,
            // because the balance update reflects the final state after the income/expense is applied.
            // Without this, a same-timestamp pair can double-count the amount.
            for (tx in txs.sortedWith(compareBy({ it.timestamp }, { if (it.type == "BALANCE_UPDATE") 1 else 0 }))) {
                val accName = tx.getAccountName(false)
                when (tx.type) {
                    "BALANCE_UPDATE" -> balMap[accName] = tx.amount
                    "DUPLICATE"      -> { /* skip — no real money movement */ }
                    "TRANSFER" -> {
                        balMap[accName] = (balMap[accName] ?: 0.0) - tx.amount
                        val dest = tx.getTransferDestName()
                        if (dest != null) balMap[dest] = (balMap[dest] ?: 0.0) + tx.amount
                    }
                    else -> {
                        val delta = if (tx.type == "INCOME") tx.amount else -tx.amount
                        balMap[accName] = (balMap[accName] ?: 0.0) + delta
                    }
                }
                // Only record for txs matching the current wallet filter
                val txAccDisplay = tx.getAccountName(consolidateAccounts)
                val destRawForBal = tx.getTransferDestName()
                val isInboundTransfer = tx.type == "TRANSFER" && destRawForBal != null && run {
                    val destDisplay = if (consolidateAccounts) consolidateAccountName(destRawForBal) else destRawForBal
                    destDisplay == selectedWallet
                }
                if (selectedWallet != "All" && txAccDisplay != selectedWallet && !isInboundTransfer) continue
                val displayBal = when {
                    selectedWallet == "All" -> accounts.sumOf { acc -> balMap[acc.name] ?: 0.0 }
                    isInboundTransfer      -> balMap[destRawForBal!!] ?: 0.0
                    else                   -> balMap[tx.getAccountName(false)] ?: 0.0
                }
                result[tx.id] = displayBal
            }
            result
        }
    }

    // Filter Transactions by selected period AND selected wallet
    val monthTransactions = remember(periodTransactions, selectedWallet, consolidateAccounts) {
        periodTransactions.filter { tx ->
            selectedWallet == "All" ||
            tx.getAccountName(consolidateAccounts) == selectedWallet ||
            (tx.type == "TRANSFER" && run {
                val destRaw = tx.getTransferDestName() ?: return@run false
                val destDisplay = if (consolidateAccounts) consolidateAccountName(destRaw) else destRaw
                destDisplay == selectedWallet
            })
        }
    }
    // Always scope to the current period — search/filters do NOT expand across all time.
    val searchableTransactions = monthTransactions
    val visibleTransactions = remember(
        searchableTransactions,
        searchQuery,
        searchFilter,
        filterTypes,
        filterCategories,
        filterAccounts,
        customCats,
        consolidateAccounts
    ) {
        val query = searchQuery.trim()
        searchableTransactions.filter { tx ->
            val textMatch = if (query.isBlank()) true else {
                val displayCategory = CategoryResolver.resolve(tx.category, customCats).displayName
                when (searchFilter) {
                    "Title"    -> tx.title.contains(query, ignoreCase = true)
                    "Category" -> tx.category.contains(query, ignoreCase = true) || displayCategory.contains(query, ignoreCase = true)
                    "Account"  -> tx.getAccountName(consolidateAccounts).contains(query, ignoreCase = true)
                    "Type"     -> tx.type.contains(query, ignoreCase = true)
                    else       -> {
                        val noteText = tx.note?.substringBefore(" [Acc:")?.trim().orEmpty()
                        tx.title.contains(query, ignoreCase = true) ||
                            tx.category.contains(query, ignoreCase = true) ||
                            displayCategory.contains(query, ignoreCase = true) ||
                            noteText.contains(query, ignoreCase = true) ||
                            tx.getAccountName(consolidateAccounts).contains(query, ignoreCase = true)
                    }
                }
            }
            val typeMatch = filterTypes.isEmpty() || filterTypes.any { it.equals(tx.type, ignoreCase = true) }
            val catMatch = filterCategories.isEmpty() || run {
                val displayCat = CategoryResolver.resolve(tx.category, customCats).displayName
                filterCategories.any { tx.category.equals(it, ignoreCase = true) || displayCat.equals(it, ignoreCase = true) }
            }
            val accMatch = filterAccounts.isEmpty() ||
                filterAccounts.any { it.equals(tx.getAccountName(consolidateAccounts), ignoreCase = true) }
            textMatch && typeMatch && catMatch && accMatch
        }
    }

    // Monthly aggregates (specific to selected wallet)
    val (totalIncome, totalExpense) = remember(monthTransactions) {
        monthTransactions.fold(0.0 to 0.0) { totals, transaction ->
            when (transaction.type) {
                "INCOME" -> totals.first + transaction.amount to totals.second
                "EXPENSE" -> totals.first to totals.second + transaction.amount
                else -> totals
            }
        }
    }
    val netBalance = totalIncome - totalExpense
    val totalWealth = visibleRecordsAccounts.sumOf { walletsBalances[it.name] ?: 0.0 }

    // Pro savings banner: remember must be outside LazyColumn (LazyListScope is not @Composable)
    val sdfBanner = remember { SimpleDateFormat("yyyy-MM", Locale.getDefault()) }
    val thisMonthBanner = remember(Unit) { sdfBanner.format(java.util.Date()) }
    val autoTrackedCount = remember(txs) {
        txs.count { tx -> !tx.smsSender.isNullOrBlank() && sdfBanner.format(java.util.Date(tx.timestamp)) == thisMonthBanner
        }
    }
    val todayGroupingCalendar = Calendar.getInstance()
    val todayGroupingKey = todayGroupingCalendar.get(Calendar.YEAR) * 1000 +
        todayGroupingCalendar.get(Calendar.DAY_OF_YEAR)
    val groupedTransactions = remember(visibleTransactions, todayGroupingKey) {
        visibleTransactions.sortedByDescending { it.timestamp }.groupBy {
            val cal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            val today = todayGroupingCalendar
            val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

            if (cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) {
                "Today"
            } else if (cal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)) {
                "Yesterday"
            } else {
                SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(cal.time)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_scroll_column"),
        contentPadding = if (c.isBorderless) PaddingValues(horizontal = 6.dp, vertical = 4.dp) else PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Active Month/Period Navigation Selector Header
        item {
            var showFilterMenu by remember { mutableStateOf(false) }
            // The tour opens this menu for its Delete records step, a moment after the previous tip
            // has gone (keeping it open while the tip shows, since taps on a tip count as outside
            // it), and closes it again afterwards.
            val tourStepIndex by viewModel.tourStep.collectAsStateWithLifecycle()
            val deleteTourStep = tourStepIndex == TourStep.DELETE_RECORDS.ordinal
            val deleteMenuTourOpen = rememberTourWindowOpen(viewModel, TourStep.DELETE_RECORDS)
            var filterMenuOpenedByTour by remember { mutableStateOf(false) }
            LaunchedEffect(deleteMenuTourOpen) {
                if (deleteMenuTourOpen) showFilterMenu = true else if (filterMenuOpenedByTour) showFilterMenu = false
                filterMenuOpenedByTour = deleteMenuTourOpen
            }
            var showDashboardProUpgrade by remember { mutableStateOf(false) }
            if (showDashboardProUpgrade) {
                ProUpgradeDialog(
                    viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
                    onDismiss = { showDashboardProUpgrade = false }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // Bottom only, so the period box and its buttons sit as high as on Analysis and Budgets.
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = c.cardBg,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, c.subtleBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { shiftPeriod(viewModel, activeMode, anchorTime, -1) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Period", tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            text = formatPeriodLabel(activeMode, anchorTime),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = c.text,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { shiftPeriod(viewModel, activeMode, anchorTime, 1) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Period", tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    TourTip(viewModel, TourStep.PERIOD)
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Search + Filter toggle — one button opens the combined panel
                    Box {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        FilledTonalIconButton(
                            onClick = {
                                if (isFilterPanelOpen) clearAllFilters()
                                else isSearchExpanded = true
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isFilterPanelOpen || hasActiveFilters) c.accent.copy(alpha = 0.18f) else if (c.isBorderless) Color.Transparent else c.divider,
                                contentColor   = if (isFilterPanelOpen || hasActiveFilters) c.accent else c.text
                            ),
                            modifier = Modifier.size(36.dp).let { if (c.isBorderless) it.border(1.dp, c.flatBorder, CircleShape) else it }
                        ) {
                            Icon(
                                if (isFilterPanelOpen) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Toggle search/filter",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        }
                        // Dot badge when filters are active but panel is closed
                        if (hasActiveFilters && !isFilterPanelOpen) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .clip(CircleShape)
                                    .background(c.accent)
                            )
                        }
                    }

                    Box {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        FilledTonalIconButton(
                            onClick = { showFilterMenu = !showFilterMenu },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isSearchExpanded || searchQuery.isNotBlank()) c.accent.copy(alpha = 0.18f) else if (c.isBorderless) Color.Transparent else c.divider,
                                contentColor = if (isSearchExpanded || searchQuery.isNotBlank()) c.accent else c.text
                            ),
                            modifier = Modifier.size(40.dp).let { if (c.isBorderless) it.border(1.dp, c.flatBorder, CircleShape) else it }.testTag("three_bar_filter_button")
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = "Options and Filtering", modifier = Modifier.size(22.dp))
                        }
                        }

                        DropdownMenu(
                            expanded = showFilterMenu,
                            onDismissRequest = { if (!deleteTourStep) showFilterMenu = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = c.surfaceVariant,
                            shadowElevation = 10.dp,
                            modifier = Modifier.width(220.dp)
                        ) {
                        val periodMenuCtx = LocalContext.current
                        // Stays open after a period is picked, so the highlight can be seen moving to it.
                        PeriodPickerList(
                            selected = activeMode,
                            isPaid = isPaid,
                            onSelect = { mode -> viewModel.setDisplayMode(mode) },
                            onLockedTap = {
                                showFilterMenu = false
                                Toast.makeText(periodMenuCtx, "Pro feature — unlock in AutoLedger Pro", Toast.LENGTH_SHORT).show()
                            }
                        )

                        HorizontalDivider(color = c.divider, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            "DISPLAY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = c.textSecondary,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp)
                        )

                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Carry Over Balance", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.text)
                                        Text("Include prior balance in totals", fontSize = 9.sp, color = c.textSecondary, maxLines = 1)
                                    }
                                    Switch(
                                        checked = carryOverPreviousAmount,
                                        onCheckedChange = { viewModel.setCarryOverPreviousAmount(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = c.bg,
                                            checkedTrackColor = c.accent
                                        ),
                                        modifier = Modifier.scale(0.8f).testTag("menu_carry_over_switch")
                                    )
                                }
                            },
                            onClick = {
                                viewModel.setCarryOverPreviousAmount(!carryOverPreviousAmount)
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Running Balance", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.text)
                                        Text("Total after each record", fontSize = 9.sp, color = c.textSecondary, maxLines = 1)
                                    }
                                    Switch(
                                        checked = showRunningBalance,
                                        onCheckedChange = { viewModel.setShowRunningBalance(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = c.bg,
                                            checkedTrackColor = c.accent
                                        ),
                                        modifier = Modifier.scale(0.8f)
                                    )
                                }
                            },
                            onClick = {
                                viewModel.setShowRunningBalance(!showRunningBalance)
                            }
                        )

                        HorizontalDivider(color = c.divider, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
                        DropdownMenuItem(
                            text = {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = "Delete", tint = c.expense, modifier = Modifier.size(18.dp))
                                    Text("Delete Records", fontSize = 13.sp, color = c.expense)
                                }
                                TourTip(viewModel, TourStep.DELETE_RECORDS)
                            },
                            onClick = {
                                showDeleteOptionsSheet = true
                                showFilterMenu = false
                            }
                        )
                    }
                }
            }
        }
        }

        if (!isFilterPanelOpen) {
            // Net Balance Glow Card
            item {
                Surface(
                    color = c.cardBg,
                    shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(24.dp),
                    border = if (c.isBorderless) null else BorderStroke(1.2.dp, c.accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("net_wealth_glowing_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedWallet == "All") "NET WALLET ASSETS" else "${selectedWallet.uppercase()}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                letterSpacing = 1.sp,
                                color = c.textSecondary
                            )
                            if (selectedWallet == "All") {
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "What is Net Wallet Assets?",
                                    tint = c.textSecondary.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clickable { showNetAssetInfo = true }
                                )
                            }
                        }
                        if (showNetAssetInfo) {
                            AlertDialog(
                                onDismissRequest = { showNetAssetInfo = false },
                                title = { Text("Net Wallet Assets", fontWeight = FontWeight.Bold, color = c.text) },
                                text = {
                                    Text(
                                        "This is the actual running balance across all your wallets — the real money present in each account right now.\n\n" +
                                        "It is computed from your recorded income and expense transactions, anchored by any manual balance adjustments you've set. " +
                                        "It reflects how much money you truly have, regardless of how much flowed in or out during this period.\n\n" +
                                        "If you select a specific wallet instead of 'All', this shows that wallet's individual balance.",
                                        color = c.text, fontSize = 13.sp
                                    )
                                },
                                confirmButton = {
                                    TextButton(onClick = { showNetAssetInfo = false }) {
                                        Text("Got it", color = c.accent, fontWeight = FontWeight.Bold)
                                    }
                                },
                                modifier = Modifier.dialogOutline(c),
                                containerColor = c.dialogBg
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        AmountText(
                            text = if (showTotal) {
                                decFormat.format(if (selectedWallet == "All") totalWealth else (walletsBalances[selectedWallet] ?: 0.0))
                            } else {
                                "₹ ••••"
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 32.sp,
                            color = c.accent
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(c.divider)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Monthly Income Tracker
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = CircleShape,
                                    color = c.income.copy(alpha = 0.15f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowUpward,
                                            contentDescription = "Income Flow",
                                            tint = c.income,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Inflow", fontSize = 11.sp, color = c.textSecondary)
                                    AmountText(
                                        decFormat.format(totalIncome),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = c.income
                                    )
                                }
                            }

                            // Monthly Expense Tracker
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = CircleShape,
                                    color = c.expense.copy(alpha = 0.15f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDownward,
                                            contentDescription = "Expense Outflow",
                                            tint = c.expense,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Outflow", fontSize = 11.sp, color = c.textSecondary)
                                    AmountText(
                                        decFormat.format(totalExpense),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = c.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Horizontal Wallet microcards mimicking AutoLedger custom wallets selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MY WALLETS",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            color = c.textSecondary
                        )
                        val recordsHasNotes = remember(visibleTransactions) { visibleTransactions.any { userNoteFrom(it.note).isNotBlank() } }
                        if (recordsHasNotes) {
                            IconButton(
                                onClick = {
                                    allRecordsNotesExpanded = !allRecordsNotesExpanded
                                    Toast.makeText(context, if (allRecordsNotesExpanded) "Showing notes" else "Notes hidden", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    if (allRecordsNotesExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                                    contentDescription = if (allRecordsNotesExpanded) "Hide all notes" else "Show all notes",
                                    tint = if (allRecordsNotesExpanded) c.accent else c.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Same visibility rule used for the "ALL" total above, so the chip
                        // row and the aggregate never disagree about which accounts count.
                        val walletList = listOf("All") + visibleRecordsAccounts.map { it.name }
                        items(walletList) { name ->
                            val isSelected = selectedWallet == name

                            val balance = if (name == "All") {
                                totalWealth
                            } else {
                                walletsBalances[name] ?: 0.0
                            }

                            val cardBorderColor = if (isSelected) c.accent else c.border
                            val cardBg = if (isSelected) c.accentDim else if (c.isBorderless) c.surfaceVariant else c.cardBg
                            val walletAccType = if (name == "All") "ALL" else accounts.find { it.name == name }?.type ?: ""
                            val walletTypeColor = when (walletAccType) {
                                "CASH"        -> c.income
                                "BANK"        -> Color(0xFF3B82F6)
                                "CREDIT_CARD" -> c.expense
                                "WALLET"      -> Color(0xFFFF9800)
                                else          -> c.accent
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardBg,
                                border = BorderStroke(1.2.dp, cardBorderColor),
                                modifier = Modifier
                                    .width(140.dp)
                                    .clickable { viewModel.setSelectedWalletFilter(name) }
                                    .testTag("wallet_selector_$name")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (name == "All") {
                                        Icon(imageVector = Icons.Default.AllInclusive, contentDescription = name, tint = walletTypeColor, modifier = Modifier.size(22.dp))
                                    } else {
                                        WalletIconGlyph(
                                            iconKey = accounts.find { it.name == name }?.iconName,
                                            fallback = walletIconFor(name, walletAccType.ifEmpty { null }, accounts.find { it.name == name }?.iconName),
                                            tint = walletTypeColor,
                                            size = 22.dp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    AmountText(
                                        text = decFormat.format(balance),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (balance >= 0) c.income else c.expense,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            } // end if (!isFilterPanelOpen)

            // ── Pro savings banner (free users, when SMS transactions exist this month) ─
            // Shown while Pro isn't active (never bought, or expired); tapping it opens the Pro page.
            if (!isPaid && autoTrackedCount > 0) {
                item {
                    var showBannerProUpgrade by remember { mutableStateOf(false) }
                    if (showBannerProUpgrade) {
                        ProUpgradeDialog(
                            autoTrackedThisMonth = autoTrackedCount,
                            viewModel = viewModel,
                            onDismiss = { showBannerProUpgrade = false }
                        )
                    }
                    Surface(
                        onClick = { showBannerProUpgrade = true },
                        color = c.accent.copy(0.07f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, c.accent.copy(0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("$autoTrackedCount transactions auto-tracked this month",
                                    fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = c.text)
                                Text("Upgrade to Pro to keep automation running",
                                    fontSize = 11.sp, color = c.accent)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = "Open AutoLedger Pro", tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
        }

        // ── Combined Search + Filter panel ──────────────────────────────────
        if (isFilterPanelOpen) {
            item {
                val accountsInUse = remember(monthTransactions, accounts, consolidateAccounts) {
                    val usedNames = monthTransactions.map { tx -> tx.getAccountName(consolidateAccounts) }.toSet()
                    accounts.map { if (consolidateAccounts) consolidateAccountName(it.name) else it.name }
                        .distinct().filter { it in usedNames }
                }
                val catsInUse = remember(monthTransactions, customCats) {
                    monthTransactions.map { CategoryResolver.resolve(it.category, customCats) }
                        .distinctBy { it.name }
                        .filter { it.displayName.isNotBlank() }
                        .sortedBy { it.displayName }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Text search
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = c.textSecondary) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = c.textSecondary)
                            }
                        },
                        label = { Text("Search", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.text, unfocusedTextColor = c.text,
                            focusedBorderColor = c.accent, unfocusedBorderColor = c.textTertiary,
                            focusedLabelColor = c.accent, unfocusedLabelColor = c.textSecondary
                        )
                    )
                    // Type chips — multi-select
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val types = listOf(
                            Triple("EXPENSE",  Icons.Default.ArrowUpward,   c.expense),
                            Triple("INCOME",   Icons.Default.ArrowDownward, c.income),
                            Triple("TRANSFER", Icons.Default.SyncAlt,       c.accent)
                        )
                        items(types.size) { i ->
                            val (t, icon, color) = types[i]
                            val sel = t in filterTypes
                            FilterChip(
                                selected = sel,
                                onClick = { filterTypes = if (sel) filterTypes - t else filterTypes + t },
                                label = {
                                    // Bold like the "Add category filter…" button below; a selected chip shows
                                    // through its color, outline and icon.
                                    Text(
                                        t.lowercase().replaceFirstChar { it.uppercase() },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                // Explicit tint — otherwise an unselected chip's icon falls back to the
                                // Material primary color and the chip reads as already selected.
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (sel) color else c.textTertiary)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = color.copy(alpha = 0.18f), selectedLabelColor = color,
                                    containerColor = Color.Transparent, labelColor = c.textSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true, selected = sel,
                                    selectedBorderColor = color, borderColor = c.text.copy(alpha = 0.15f)
                                )
                            )
                        }
                    }
                    // Category picker
                    ProGate(isPaid = isPaid, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth().height(20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("Category", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                            if (filterCategories.isNotEmpty()) CompositionLocalProvider(
                                LocalMinimumInteractiveComponentSize provides androidx.compose.ui.unit.Dp.Unspecified
                            ) {
                                TextButton(
                                    onClick = { filterCategories = emptySet() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) { Text("Clear", fontSize = 11.sp, color = c.expense) }
                            }
                        }
                        if (filterCategories.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(filterCategories.toList()) { catKey ->
                                    val resolved = CategoryResolver.resolve(catKey, customCats)
                                    InputChip(
                                        selected = true,
                                        onClick = { filterCategories = filterCategories - catKey },
                                        label = { Text(resolved.displayName, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        leadingIcon = { Icon(resolved.icon, contentDescription = null, modifier = Modifier.size(13.dp), tint = resolved.color) },
                                        trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp)) },
                                        colors = InputChipDefaults.inputChipColors(selectedContainerColor = resolved.color.copy(0.15f), selectedLabelColor = resolved.color)
                                    )
                                }
                            }
                        }
                        Box {
                            OutlinedButton(
                                onClick = { showCategoryPicker = !showCategoryPicker; showAccountPicker = false },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                border = if (c.isBorderless) null else BorderStroke(1.dp, if (showCategoryPicker) c.accent else c.divider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(15.dp), tint = c.textSecondary)
                                Spacer(Modifier.width(6.dp))
                                Text(if (filterCategories.isEmpty()) "Add category filter…" else "+ Add more categories",
                                    fontSize = 12.sp, color = c.textSecondary, modifier = Modifier.weight(1f))
                                Icon(if (showCategoryPicker) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textSecondary)
                            }
                            DropdownMenu(
                                expanded = showCategoryPicker,
                                onDismissRequest = { showCategoryPicker = false },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = c.surfaceVariant,
                                shadowElevation = 10.dp,
                                modifier = Modifier.widthIn(min = 220.dp, max = 300.dp).heightIn(max = 320.dp)
                            ) {
                                catsInUse.forEach { resolved ->
                                    val selected = resolved.name in filterCategories
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Icon(resolved.icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = resolved.color)
                                                Text(resolved.displayName, fontSize = 13.sp,
                                                    color = if (selected) resolved.color else c.text,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                                Spacer(Modifier.weight(1f))
                                                if (selected) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = resolved.color)
                                            }
                                        },
                                        onClick = { filterCategories = if (selected) filterCategories - resolved.name else filterCategories + resolved.name }
                                    )
                                }
                                if (catsInUse.isEmpty()) DropdownMenuItem(
                                    text = { Text("No categories in this period", fontSize = 12.sp, color = c.textSecondary) }, onClick = {}
                                )
                            }
                        }
                    }
                    } // end ProGate (category)
                    // Account picker
                    ProGate(isPaid = isPaid, modifier = Modifier.fillMaxWidth()) {
                    if (accountsInUse.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth().height(20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("Account", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                                if (filterAccounts.isNotEmpty()) CompositionLocalProvider(
                                    LocalMinimumInteractiveComponentSize provides androidx.compose.ui.unit.Dp.Unspecified
                                ) {
                                    TextButton(
                                        onClick = { filterAccounts = emptySet() },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) { Text("Clear", fontSize = 11.sp, color = c.expense) }
                                }
                            }
                            if (filterAccounts.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    items(filterAccounts.toList()) { acc ->
                                        InputChip(
                                            selected = true,
                                            onClick = { filterAccounts = filterAccounts - acc },
                                            label = { Text(acc, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp)) },
                                            modifier = Modifier.widthIn(max = 180.dp).fillMaxWidth(0.92f),
                                            colors = InputChipDefaults.inputChipColors(selectedContainerColor = c.accent.copy(0.15f), selectedLabelColor = c.accent)
                                        )
                                    }
                                }
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { showAccountPicker = !showAccountPicker; showCategoryPicker = false },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    border = if (c.isBorderless) null else BorderStroke(1.dp, if (showAccountPicker) c.accent else c.divider),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(15.dp), tint = c.textSecondary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (filterAccounts.isEmpty()) "Add account filter…" else "+ Add more accounts",
                                        fontSize = 12.sp, color = c.textSecondary, modifier = Modifier.weight(1f))
                                    Icon(if (showAccountPicker) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textSecondary)
                                }
                                DropdownMenu(
                                    expanded = showAccountPicker,
                                    onDismissRequest = { showAccountPicker = false },
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = c.surfaceVariant,
                                    shadowElevation = 10.dp,
                                    modifier = Modifier.widthIn(min = 220.dp, max = 300.dp).fillMaxWidth(0.92f).heightIn(max = 260.dp)
                                ) {
                                    accountsInUse.forEach { name ->
                                        val selected = name in filterAccounts
                                        val acctObj = accounts.find { a ->
                                            if (consolidateAccounts) consolidateAccountName(a.name) == name else a.name == name
                                        }
                                        val acctType = acctObj?.type ?: ""
                                        val acctColor = when (acctType) {
                                            "CASH"        -> c.income
                                            "BANK"        -> Color(0xFF3B82F6)
                                            "CREDIT_CARD" -> c.expense
                                            "WALLET"      -> Color(0xFFFF9800)
                                            else          -> c.textSecondary
                                        }
                                        val acctIcon = walletIconFor(name, acctType.takeIf { it.isNotEmpty() }, acctObj?.iconName)
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    WalletIconGlyph(iconKey = acctObj?.iconName, fallback = acctIcon, tint = acctColor, size = 16.dp)
                                                    Text(name, fontSize = 13.sp,
                                                        color = if (selected) acctColor else c.text,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                    if (selected) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = acctColor)
                                                }
                                            },
                                            onClick = { filterAccounts = if (selected) filterAccounts - name else filterAccounts + name }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    } // end ProGate (account)
                    // Filter summary
                    if (hasActiveFilters) {
                        val count = filterTypes.size + filterCategories.size + filterAccounts.size
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("$count filter${if (count > 1) "s" else ""} active · ${visibleTransactions.size} result${if (visibleTransactions.size != 1) "s" else ""}",
                                fontSize = 11.sp, color = c.accent, fontWeight = FontWeight.Medium)
                            TextButton(
                                onClick = { filterTypes = emptySet(); filterCategories = emptySet(); filterAccounts = emptySet() },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text("Clear all", fontSize = 11.sp, color = c.expense) }
                        }
                    }
                }
            }
        }

        // Active filter badge row (shown when panel is closed)
        if (hasActiveFilters && !isFilterPanelOpen) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                    items((filterTypes + filterCategories + filterAccounts).toList()) { key ->
                        val label = when {
                            key in filterTypes -> key.lowercase().replaceFirstChar { it.uppercase() }
                            else -> ExpenseCategory.entries.firstOrNull { it.name == key }?.displayName ?: key
                        }
                        InputChip(
                            selected = true,
                            onClick = { filterTypes = filterTypes - key; filterCategories = filterCategories - key; filterAccounts = filterAccounts - key },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp)) },
                            modifier = Modifier.widthIn(max = 180.dp),
                            colors = InputChipDefaults.inputChipColors(selectedContainerColor = c.accent.copy(0.15f), selectedLabelColor = c.accent)
                        )
                    }
                }
            }
        }



        // Chronological transaction lists grouped by Dates
        if (visibleTransactions.isEmpty()) {
            item {
                Surface(
                    color = c.panelBg,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, c.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = "No trans",
                            tint = c.textTertiary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            if (searchQuery.isBlank()) "No transactions recorded for this period." else "No transactions match your search.",
                            color = c.textSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Tap the '+' FAB below to log a cashflow.",
                            color = c.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        } else {
            // Group transactions by date
            groupedTransactions.forEach { (dateStr, txList) ->
                stickyHeader {
                    Column(modifier = Modifier.fillMaxWidth().background(c.effectiveBg)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateStr.uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            color = c.textSecondary
                        )

                        val dateNet = txList.sumOf { tx ->
                            when {
                                tx.type == "DUPLICATE" || tx.type == "BALANCE_UPDATE" -> 0.0
                                tx.type == "TRANSFER" -> {
                                    if (selectedWallet != "All") {
                                        val destRaw = tx.getTransferDestName()
                                        val destDisplay = if (consolidateAccounts) consolidateAccountName(destRaw ?: "") else (destRaw ?: "")
                                        if (destDisplay == selectedWallet) tx.amount else -tx.amount
                                    } else 0.0
                                }
                                tx.type == "INCOME" -> tx.amount
                                else -> -tx.amount
                            }
                        }
                        AmountText(
                            text = (if (dateNet >= 0) "+" else "") + decFormat.format(dateNet),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (dateNet >= 0) c.income else c.expense
                        )
                    }
                    if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
                    } // end Column
                }

                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        txList.forEachIndexed { txIdx, tx ->
                            val resolvedCat = CategoryResolver.resolve(tx.category, customCats)
                            val isAdjust = tx.category.equals("ADJUST", ignoreCase = true)
                            val isBalanceSync = tx.type == "BALANCE_UPDATE"
                            val isTransfer = tx.type == "TRANSFER"
                            val transferColor = Color(0xFF3B82F6)
                            val catColor = when {
                                isBalanceSync -> c.textTertiary
                                isTransfer -> transferColor
                                else -> resolvedCat.color
                            }
                            val catIcon  = when {
                                isBalanceSync -> Icons.Default.Autorenew
                                isTransfer -> Icons.Default.SwapHoriz
                                else -> resolvedCat.icon
                            }
                            val acctForRow = accounts.find { it.name == tx.getAccountName() }
                            val acctIcon = walletIconFor(tx.getAccountName(), acctForRow?.type, acctForRow?.iconName)
                            val acctType = acctForRow?.type ?: ""
                            val acctColor = when (acctType) {
                                "CASH"        -> c.income
                                "BANK"        -> Color(0xFF3B82F6)
                                "CREDIT_CARD" -> c.expense
                                "DEBIT_CARD"  -> Color(0xFF0EA5E9)
                                "WALLET"      -> Color(0xFFFF9800)
                                else          -> c.textSecondary
                            }
                            val txFingerprint = "${tx.title}|${tx.amount}|${tx.type}|${tx.timestamp}"
                            val isNewlyImported = recentlyImportedFingerprints.contains(txFingerprint)
                            val recordUserNote = userNoteFrom(tx.note)
                            val recordHasNote = recordUserNote.isNotBlank()
                            Surface(
                                shape = if (c.isBorderless) RoundedCornerShape(4.dp) else RoundedCornerShape(14.dp),
                                color = c.cardBg,
                                border = if (c.isBorderless) null else if (isNewlyImported) BorderStroke(2.dp, c.income) else BorderStroke(1.dp, c.divider),
                                modifier = Modifier
                                    .fillMaxWidth()
                        .padding(vertical = if (c.isBorderless) 0.dp else 2.dp)
                                    .clickable { selectedTxForEdit = tx }
                                    .testTag("transaction_item_${tx.id}")
                            ) {
                            Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = if (c.isBorderless) 4.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = catColor.copy(alpha = 0.15f),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = resolvedCat.displayName,
                                            tint = catColor,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                if (isTransfer) {
                                    // Transfer: right side is a Column so title+amount sits above the full-width chip
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = tx.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = c.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            AmountText(
                                                text = "⇄ " + decFormat.format(tx.amount),
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 15.sp,
                                                color = Color(0xFF3B82F6)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        val dest = tx.getTransferDestName()
                                        val chipText = if (dest != null) "${tx.getAccountName()} → $dest" else tx.getAccountName()
                                        val chipFontSizeState = remember(chipText) { mutableStateOf(9.sp) }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Chip fills remaining space (fill=true), pushing time to the right
                                            Surface(
                                                color = acctColor.copy(alpha = 0.10f),
                                                shape = RoundedCornerShape(20.dp),
                                                modifier = Modifier.weight(1f, fill = true)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    WalletIconGlyph(iconKey = acctForRow?.iconName, fallback = acctIcon, tint = acctColor, size = 9.dp)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = chipText,
                                                        fontSize = chipFontSizeState.value,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = acctColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Clip,
                                                        softWrap = false,
                                                        onTextLayout = { result ->
                                                            if (result.hasVisualOverflow && chipFontSizeState.value.value > 5f) {
                                                                chipFontSizeState.value = (chipFontSizeState.value.value * 0.85f).sp
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            // Time group: NO weight — non-weighted items are measured first,
                                            // guaranteeing balance + time are always fully visible.
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (showRunningBalance) {
                                                    val runBal = runningBalances[tx.id]
                                                    if (runBal != null) {
                                                        AmountText(text = decFormat.format(runBal), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                    }
                                                }
                                                Text(
                                                    text = SystemDateFormat.getTimeFormat(context).format(Date(tx.timestamp)),
                                                    fontSize = 10.sp,
                                                    color = c.textTertiary,
                                                    maxLines = 1
                                                )
                                                if (isNewlyImported) {
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Surface(color = c.income.copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                                                        Text("NEW", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = c.income, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = c.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = acctColor.copy(alpha = 0.10f),
                                                shape = RoundedCornerShape(20.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    WalletIconGlyph(
                                                        iconKey = acctForRow?.iconName,
                                                        fallback = acctIcon,
                                                        tint = acctColor,
                                                        size = 9.dp
                                                    )
                                                    Text(
                                                        text = tx.getAccountName(),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = acctColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        AmountText(
                                            text = when (tx.type) {
                                                "INCOME" -> "+" + decFormat.format(tx.amount)
                                                "DUPLICATE" -> "DUP"
                                                "BALANCE_UPDATE" -> {
                                                    val a = tx.amount
                                                    when {
                                                        a >= 1_000_000 -> "\u20b9${String.format("%.1f", a / 1_000_000)}M"
                                                        a >= 1_000 -> "\u20b9${String.format("%.1f", a / 1_000)}K"
                                                        else -> "\u20b9${a.toInt()}"
                                                    }
                                                }
                                                else -> "-" + decFormat.format(tx.amount)
                                            },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp,
                                            color = when (tx.type) {
                                                "INCOME" -> c.income
                                                "DUPLICATE" -> c.textTertiary
                                                "BALANCE_UPDATE" -> c.textTertiary
                                                else -> c.expense
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            if (showRunningBalance) {
                                                val runBal = runningBalances[tx.id]
                                                if (runBal != null && tx.type != "DUPLICATE") {
                                                    AmountText(
                                                        text = decFormat.format(runBal),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = c.textSecondary
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                            }
                                            Text(
                                                text = SystemDateFormat.getTimeFormat(context).format(Date(tx.timestamp)),
                                                fontSize = 10.sp,
                                                color = c.textTertiary
                                            )
                                        }
                                        if (isNewlyImported) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Surface(
                                                color = c.income.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    "NEW",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = c.income,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (allRecordsNotesExpanded && recordHasNote) {
                                HorizontalDivider(color = c.divider)
                                Text(
                                    recordUserNote,
                                    fontSize = 11.sp,
                                    color = c.text.copy(alpha = 0.85f),
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            } // end Column wrapping Row + note
                            } // end Surface card
                            if (c.isBorderless && txIdx < txList.size - 1) {
                                HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Delete options bottom sheet ──────────────────────────────────────
    if (showDeleteOptionsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val periodCategories = remember(monthTransactions, customCats) {
            monthTransactions
                .filter { it.type != "BALANCE_UPDATE" }
                .map { CategoryResolver.resolve(it.category, customCats).displayName }
                .distinct()
                .sorted()
        }
        var showCategoryPicker by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { showDeleteOptionsSheet = false },
            sheetState = sheetState,
            // Same pop-up color as the dialogs; its outline (if any) follows the sheet's top corners.
            modifier = c.dialogOutline?.let { Modifier.border(1.dp, it, BottomSheetDefaults.ExpandedShape) } ?: Modifier,
            containerColor = c.dialogBg,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    "Delete Records",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = c.text,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Option 1: Delete All Records
                Surface(
                    onClick = { deleteConfirmMode = "all"; showDeleteConfirmDialog = true },
                    color = c.expense.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = c.expense)
                        Column {
                            Text("Delete All Records", color = c.text, fontWeight = FontWeight.SemiBold)
                            Text("Permanently removes every transaction", color = c.textSecondary, fontSize = 12.sp)
                        }
                    }
                }

                // Option 2: Delete This Period's Records
                Surface(
                    onClick = { deleteConfirmMode = "period"; showDeleteConfirmDialog = true },
                    color = Color(0xFFFFC107).copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFFFFC107))
                        Column {
                            Text(
                                "Delete ${formatPeriodLabel(activeMode, anchorTime)}",
                                color = c.text,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("Remove all transactions in the current period", color = c.textSecondary, fontSize = 12.sp)
                        }
                    }
                }

                // Option 3: Delete by Category
                Surface(
                    onClick = { showCategoryPicker = true },
                    color = c.accent.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = null, tint = c.accent)
                        Column {
                            Text("Delete by Category", color = c.text, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (periodCategories.isEmpty()) "No categories in this period"
                                else "Choose a category from the current period",
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Category picker dialog
            if (showCategoryPicker) {
                AlertDialog(
                    onDismissRequest = { showCategoryPicker = false },
                    title = { Text("Choose Category", color = c.text) },
                    text = {
                        if (periodCategories.isEmpty()) {
                            Text("No categories found in this period.", color = c.textSecondary)
                        } else {
                            LazyColumn {
                                items(periodCategories.size) { i ->
                                    val cat = periodCategories[i]
                                    TextButton(
                                        onClick = {
                                            selectedDeleteCategory = cat
                                            showCategoryPicker = false
                                            deleteConfirmMode = "category"
                                            showDeleteConfirmDialog = true
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            cat,
                                            color = c.accent,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showCategoryPicker = false }) {
                            Text("Cancel", color = c.text)
                        }
                    },
                    modifier = Modifier.dialogOutline(c),
                    containerColor = c.dialogBg
                )
            }
        }
    }

    // ── Delete confirmation dialog ────────────────────────────────────────
    if (showDeleteConfirmDialog) {
        val confirmText = when (deleteConfirmMode) {
            "all"      -> "Delete ALL transactions, budgets and accounts permanently? This cannot be undone."
            "period"   -> "Delete every transaction in ${formatPeriodLabel(activeMode, anchorTime)}? This cannot be undone."
            "category" -> "Delete all '$selectedDeleteCategory' transactions in ${formatPeriodLabel(activeMode, anchorTime)}? This cannot be undone."
            else       -> ""
        }
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Confirm Delete", color = c.text) },
            text = { Text(confirmText, color = c.text.copy(alpha = 0.75f)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (deleteConfirmMode) {
                            "all"      -> viewModel.clearAllData()
                            "period"   -> viewModel.deleteTransactionsInRange(periodStart, periodEnd, formatPeriodLabel(activeMode, anchorTime))
                            "category" -> {
                                val rawCat = monthTransactions
                                    .firstOrNull { CategoryResolver.resolve(it.category, customCats).displayName == selectedDeleteCategory }
                                    ?.category ?: selectedDeleteCategory
                                viewModel.deleteTransactionsByCategoryInRange(rawCat, periodStart, periodEnd)
                            }
                        }
                        showDeleteConfirmDialog = false
                        showDeleteOptionsSheet = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel", color = c.text)
                }
            },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg
        )
    }

    // Modal dialog for editing/deleting any selected transaction
    selectedTxForEdit?.let { editTx ->
        var showDeleteConfirm by remember { mutableStateOf(false) }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete Transaction", color = c.text) },
                text = { Text("Are you absolutely sure you want to delete this recorded transaction?", color = c.text.copy(alpha = 0.7f)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deleteTransaction(editTx.id)
                            selectedTxForEdit = null
                            showDeleteConfirm = false
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                    ) {
                        Text("Delete", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel", color = c.text)
                    }
                },
                modifier = Modifier.dialogOutline(c),
                containerColor = c.dialogBg
            )
        } else {
            EditTransactionDialog(
                tx = editTx,
                viewModel = viewModel,
                onDismiss = { selectedTxForEdit = null },
                onDelete = { showDeleteConfirm = true },
                onConfirm = { updated, applyToAll ->
                    viewModel.updateTransaction(updated, applyToAll)
                    selectedTxForEdit = null
                }
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// SCREEN 2 — ANALYSIS
// ═══════════════════════════════════════════════════════════════════════════

/** Analysis tab — visual spending/income analytics over the selected period.
 * Modes: Expense Overview | Income Overview | Expense Flow | Income Flow | Account Analysis
 * Category filter persists via ViewModel; "Budgeted Only" toggle filters all modes.
 * Tapping a category opens a full-screen detail popup with pie chart + transaction list.
 */
@Composable
fun AnalyticsScreen(viewModel: FinanceViewModel, listState: LazyListState = rememberLazyListState()) {
    val c = LocalAppColors.current
    val isPaid by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
    val txs by viewModel.allTransactions.collectAsStateWithLifecycle()
    val rawMonthYear by viewModel.selectedMonthYear.collectAsStateWithLifecycle()
    val anchorTime by viewModel.anchorDate.collectAsStateWithLifecycle()
    val customCats by viewModel.allCustomCategories.collectAsStateWithLifecycle(emptyList())
    val accountAmountDecimals by viewModel.accountAmountDecimals.collectAsStateWithLifecycle()
    val useIndianNumberFormat by viewModel.useIndianNumberFormat.collectAsStateWithLifecycle()

    var timeFilter by remember { mutableStateOf("MONTHLY") }
    val selectedModeIdx by viewModel.selectedAnalyticsModeIdx.collectAsStateWithLifecycle()
    val selectedMode = AnalyticsMode.entries.getOrElse(selectedModeIdx) { AnalyticsMode.EXPENSE_OVERVIEW }
    var showModeMenu by remember { mutableStateOf(false) }
    var showPeriodMenu by remember { mutableStateOf(false) }
    var showAnalyticsProUpgrade by remember { mutableStateOf(false) }
    if (showAnalyticsProUpgrade) {
        ProUpgradeDialog(
            viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
            onDismiss = { showAnalyticsProUpgrade = false }
        )
    }
    // Only the identity is stored (not a frozen transaction list) so the detail dialog's
    // transaction list stays live — duplicating/editing/deleting a transaction while the
    // dialog is open now reflects immediately instead of requiring a close + reopen.
    var categoryDetailItem by remember { mutableStateOf<DisplayCategorySpend?>(null) }
    var expandedNotesTxId by remember { mutableStateOf<Int?>(null) }  // null = none, -1 = all
    var accountDetailItem by remember { mutableStateOf<AccountAnalyticsSummary?>(null) }
    var flowDayItem by remember { mutableStateOf<Pair<AnalyticsFlowPoint, List<TransactionEntry>>?>(null) }
    val allAccountsForAnalytics by viewModel.allAccounts.collectAsStateWithLifecycle()
    // Per-mode category filters — each overview keeps its own independent selection
    val analyticsExpenseCatFilter by viewModel.analyticsExpenseCatFilter.collectAsStateWithLifecycle()
    val analyticsIncomeCatFilter  by viewModel.analyticsIncomeCatFilter.collectAsStateWithLifecycle()
    val activeBudgetsForAnalytics by viewModel.monthlyBudgets.collectAsStateWithLifecycle()
    val analyticsShowBudgetedOnly by viewModel.analyticsShowBudgetedOnly.collectAsStateWithLifecycle()
    val analyticsCategoryFilter = when (selectedMode) {
        AnalyticsMode.EXPENSE_OVERVIEW, AnalyticsMode.EXPENSE_FLOW -> analyticsExpenseCatFilter
        AnalyticsMode.INCOME_OVERVIEW,  AnalyticsMode.INCOME_FLOW  -> analyticsIncomeCatFilter
        else -> emptySet()
    }
    var showAnalyticsCatFilterMenu by remember { mutableStateOf(false) }
    // The tour opens this menu for its Budgeted only step once this screen has slid in and settled
    // (switching to a mode that has it, if needed), keeps it open while the tip shows, and closes
    // it again afterwards.
    val tourStepIndex by viewModel.tourStep.collectAsStateWithLifecycle()
    val budgetedTourStep = tourStepIndex == TourStep.ANALYSIS_BUDGETED.ordinal
    val budgetedMenuTourOpen = rememberTourWindowOpen(viewModel, TourStep.ANALYSIS_BUDGETED)
    var catFilterMenuOpenedByTour by remember { mutableStateOf(false) }
    LaunchedEffect(budgetedMenuTourOpen) {
        if (budgetedMenuTourOpen) {
            if (selectedMode == AnalyticsMode.ACCOUNT_ANALYSIS) viewModel.setSelectedAnalyticsModeIdx(AnalyticsMode.EXPENSE_OVERVIEW.ordinal)
            showAnalyticsCatFilterMenu = true
        } else if (catFilterMenuOpenedByTour) {
            showAnalyticsCatFilterMenu = false
        }
        catFilterMenuOpenedByTour = budgetedMenuTourOpen
    }
    // The tour's Expense flow step switches to that mode a moment after the previous tip has gone,
    // and switches back to the mode shown before once the tour has slid on to the next screen.
    val flowTourStep = tourStepIndex == TourStep.ANALYSIS_FLOW.ordinal
    val flowTourShowing = rememberTourWindowOpen(viewModel, TourStep.ANALYSIS_FLOW)
    var modeBeforeFlowTour by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(flowTourShowing, flowTourStep) {
        if (flowTourShowing) {
            if (modeBeforeFlowTour == null) modeBeforeFlowTour = selectedModeIdx
            viewModel.setSelectedAnalyticsModeIdx(AnalyticsMode.EXPENSE_FLOW.ordinal)
        } else if (!flowTourStep) {
            val previous = modeBeforeFlowTour ?: return@LaunchedEffect
            if (tourStepIndex != null) delay(700)
            viewModel.setSelectedAnalyticsModeIdx(previous)
            modeBeforeFlowTour = null
        }
    }

    // Records↔Analytics bidirectional period sync
    val activeMode by viewModel.displayMode.collectAsStateWithLifecycle()
    LaunchedEffect(activeMode) {
        timeFilter = when (activeMode) {
            DisplayMode.DAILY        -> "DAILY"
            DisplayMode.WEEKLY       -> "WEEKLY"
            DisplayMode.MONTHLY      -> "MONTHLY"
            DisplayMode.THREE_MONTHS -> "3M"
            DisplayMode.SIX_MONTHS   -> "6M"
            DisplayMode.ONE_YEAR     -> "1Y"
            else                     -> "MONTHLY"
        }
    }
    LaunchedEffect(timeFilter) {
        val mode = when (timeFilter) {
            "DAILY"   -> DisplayMode.DAILY
            "WEEKLY"  -> DisplayMode.WEEKLY
            "MONTHLY" -> DisplayMode.MONTHLY
            "3M"      -> DisplayMode.THREE_MONTHS
            "6M"      -> DisplayMode.SIX_MONTHS
            "1Y"      -> DisplayMode.ONE_YEAR
            else      -> DisplayMode.MONTHLY
        }
        if (activeMode != mode) viewModel.setDisplayMode(mode)
    }
    val (analysisStart, analysisEnd) = getAnalyticsRange(rawMonthYear, timeFilter, anchorTime)

    val filteredTransactions = remember(txs, analysisStart, analysisEnd) {
        txs.filter { tx -> tx.timestamp in analysisStart..analysisEnd }
    }

    val expenses = remember(filteredTransactions) { filteredTransactions.filter { it.type == "EXPENSE" } }
    val incomes = remember(filteredTransactions) { filteredTransactions.filter { it.type == "INCOME" } }
    val overviewTransactions = when (selectedMode) {
        AnalyticsMode.INCOME_OVERVIEW, AnalyticsMode.INCOME_FLOW -> incomes
        else -> expenses
    }
    val totalOverviewSum = remember(overviewTransactions) { overviewTransactions.sumOf { it.amount } }
    val categoryTotals = remember(overviewTransactions, customCats, totalOverviewSum) {
        overviewTransactions.groupBy { it.category }.map { (catName, list) ->
            val sumObj = list.sumOf { it.amount }
            val resolved = CategoryResolver.resolve(catName, customCats)
            DisplayCategorySpend(
                category = resolved,
                total = sumObj,
                percentage = if (totalOverviewSum > 0.0) sumObj / totalOverviewSum else 0.0
            )
        }.sortedByDescending { it.total }
    }
    // Apply analytics category filter
    val filteredCategoryTotals = remember(categoryTotals, analyticsCategoryFilter) {
        if (analyticsCategoryFilter.isEmpty()) categoryTotals
        else categoryTotals.filter { it.category.name in analyticsCategoryFilter }
    }
    // Recalculate percentages relative to the filtered subset so the donut fills 100%
    val filteredOverviewTotal = remember(filteredCategoryTotals) { filteredCategoryTotals.sumOf { it.total } }
    val recalcCategoryTotals = remember(filteredCategoryTotals, analyticsCategoryFilter, filteredOverviewTotal) {
        if (analyticsCategoryFilter.isEmpty()) filteredCategoryTotals
        else filteredCategoryTotals.map {
            it.copy(percentage = if (filteredOverviewTotal > 0) it.total / filteredOverviewTotal else 0.0)
        }
    }
    // Budgeted-only filter: recalculate percentages relative to budgeted subset.
    // IMPORTANT: `monthlyBudgets` is backed by a Room Flow keyed on the selected month
    // (flatMapLatest), so right after navigating to a different period it can briefly
    // still hold the PREVIOUS month's budget rows until the new query emits. Without
    // the monthYear guard below, that stale list would leak through and make category
    // totals (income in particular, since income rarely has a matching budget every
    // month) flash correct-then-empty — the "shown and immediately hidden" glitch.
    // Filtering to rows whose monthYear actually matches the period being displayed
    // makes the stale frame resolve to "no match" (safe/empty) instead of a wrong match.
    val budgetedCatNamesForFilter = activeBudgetsForAnalytics
        .filter { it.monthYear == rawMonthYear }
        .map { it.category.lowercase() }
        .toSet()
    val displayCategoryTotals = if (analyticsShowBudgetedOnly) {
        val subset = recalcCategoryTotals.filter { it.category.name.lowercase() in budgetedCatNamesForFilter }
        val subsetTotal = subset.sumOf { it.total }
        if (subsetTotal > 0) subset.map { it.copy(percentage = it.total / subsetTotal) } else subset
    } else recalcCategoryTotals
    val displayOverviewTotal = if (analyticsShowBudgetedOnly) displayCategoryTotals.sumOf { it.total }
        else if (analyticsCategoryFilter.isEmpty()) totalOverviewSum else filteredOverviewTotal
    // "Budgeted Only" can hide every category of a period whose spending sits entirely in
    // unbudgeted categories — say so instead of the misleading "No data" message.
    val budgetedOnlyHidesAll = analyticsShowBudgetedOnly && displayCategoryTotals.isEmpty() && recalcCategoryTotals.isNotEmpty()
    // Category-filtered transactions for flow & account analysis.
    // "Budgeted Only" has no UI toggle in Account Analysis (the category-filter icon is
    // only shown for the Overview/Flow modes), so it must never silently apply there —
    // otherwise Account Analysis inherits whatever budgeted-only state was last left on
    // in Expense/Income Overview, wiping out income (and sometimes expense) entries for
    // periods that don't happen to share the same budgeted categories.
    val categoryFilteredTxns = remember(
        filteredTransactions,
        analyticsShowBudgetedOnly,
        selectedMode,
        analyticsCategoryFilter,
        budgetedCatNamesForFilter
    ) {
        when {
            analyticsShowBudgetedOnly && selectedMode != AnalyticsMode.ACCOUNT_ANALYSIS ->
                filteredTransactions.filter { it.category.lowercase() in budgetedCatNamesForFilter }
            analyticsCategoryFilter.isEmpty() -> filteredTransactions
            else -> filteredTransactions.filter { it.category in analyticsCategoryFilter }
        }
    }
    val flowPoints = remember(categoryFilteredTxns, analysisStart, analysisEnd) {
        buildDailyFlowPoints(categoryFilteredTxns, analysisStart, analysisEnd)
    }
    val accountStats = remember(categoryFilteredTxns) {
        buildAccountAnalytics(categoryFilteredTxns, c)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("analytics_scroll_column"),
        contentPadding = if (c.isBorderless) PaddingValues(horizontal = 6.dp, vertical = 4.dp) else PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Period navigation row (mirrors Records section)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = c.cardBg,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, c.subtleBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { shiftAnalyticsPeriod(viewModel, rawMonthYear, timeFilter, -1, anchorTime) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Period", tint = c.accent, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = formatAnalyticsPeriodLabel(rawMonthYear, timeFilter, anchorTime),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = c.text,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { shiftAnalyticsPeriod(viewModel, rawMonthYear, timeFilter, 1, anchorTime) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next Period", tint = c.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Box {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        FilledTonalIconButton(
                            onClick = { showPeriodMenu = true },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (c.isBorderless) Color.Transparent else c.divider,
                                contentColor = c.text
                            ),
                            modifier = Modifier.size(36.dp).let { if (c.isBorderless) it.border(1.dp, c.flatBorder, CircleShape) else it }
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = "Select time period", modifier = Modifier.size(20.dp))
                        }
                        }
                        DropdownMenu(
                            expanded = showPeriodMenu,
                            onDismissRequest = { showPeriodMenu = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = c.surfaceVariant,
                            shadowElevation = 10.dp,
                            modifier = Modifier.width(220.dp)
                        ) {
                            // Picking a period goes through the shared display mode, which the
                            // Records↔Analytics sync above turns into this screen's timeFilter. The
                            // menu stays open, so the highlight can be seen moving to the new period.
                            val periodMenuCtx = LocalContext.current
                            PeriodPickerList(
                                selected = activeMode,
                                isPaid = isPaid,
                                onSelect = { mode -> viewModel.setDisplayMode(mode) },
                                onLockedTap = {
                                    showPeriodMenu = false
                                    Toast.makeText(periodMenuCtx, "Pro feature — unlock in AutoLedger Pro", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }

                    // Category filter icon (overview + flow modes)
                    if (selectedMode == AnalyticsMode.EXPENSE_OVERVIEW || selectedMode == AnalyticsMode.INCOME_OVERVIEW ||
                        selectedMode == AnalyticsMode.EXPENSE_FLOW || selectedMode == AnalyticsMode.INCOME_FLOW) {
                        val analyticsCatCtx = LocalContext.current
                        var showAnalyticsProUpgrade by remember { mutableStateOf(false) }
                        if (showAnalyticsProUpgrade) {
                            ProUpgradeDialog(
                                viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
                                onDismiss = { showAnalyticsProUpgrade = false }
                            )
                        }
                        Box {
                            // Lit up while any filter applies: picked categories or Budgeted Only (which
                            // clears the picked ones).
                            val catFilterActive = analyticsCategoryFilter.isNotEmpty() || analyticsShowBudgetedOnly
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                            FilledTonalIconButton(
                                onClick = {
                                    showAnalyticsCatFilterMenu = true  // always open; free users get first 3
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (catFilterActive) c.accent.copy(alpha = 0.18f)
                                        else if (c.isBorderless) Color.Transparent else c.divider,
                                    contentColor = if (catFilterActive) c.accent else c.text
                                ),
                                modifier = Modifier.size(36.dp).let { if (c.isBorderless) it.border(1.dp, c.flatBorder, CircleShape) else it }
                            ) {
                                Icon(Icons.Default.Category, contentDescription = "Filter categories", modifier = Modifier.size(18.dp))
                            }
                            }
                            DropdownMenu(
                                expanded = showAnalyticsCatFilterMenu,
                                onDismissRequest = { if (!budgetedTourStep) showAnalyticsCatFilterMenu = false },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = c.surfaceVariant,
                                shadowElevation = 10.dp,
                                modifier = Modifier.widthIn(max = 240.dp).heightIn(max = 350.dp)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                            Text("All Categories", fontSize = 13.sp, color = if (analyticsCategoryFilter.isEmpty() && !analyticsShowBudgetedOnly) c.accent else c.text,
                                                fontWeight = if (analyticsCategoryFilter.isEmpty() && !analyticsShowBudgetedOnly) FontWeight.Bold else FontWeight.Normal)
                                            if (analyticsCategoryFilter.isEmpty() && !analyticsShowBudgetedOnly) Icon(Icons.Default.Check, null, tint = c.accent, modifier = Modifier.size(14.dp))
                                        }
                                    },
                                    onClick = {
                                        viewModel.setAnalyticsShowBudgetedOnly(false)
                                        when (selectedMode) {
                                            AnalyticsMode.EXPENSE_OVERVIEW, AnalyticsMode.EXPENSE_FLOW -> viewModel.setAnalyticsExpenseCatFilter(emptySet())
                                            AnalyticsMode.INCOME_OVERVIEW,  AnalyticsMode.INCOME_FLOW  -> viewModel.setAnalyticsIncomeCatFilter(emptySet())
                                            else -> {}
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Default.Calculate, null, tint = if (analyticsShowBudgetedOnly) c.accent else c.textSecondary, modifier = Modifier.size(15.dp))
                                                Text("Budgeted Only", fontSize = 13.sp, color = if (analyticsShowBudgetedOnly) c.accent else c.text, fontWeight = if (analyticsShowBudgetedOnly) FontWeight.Bold else FontWeight.Normal)
                                            }
                                            if (analyticsShowBudgetedOnly) Icon(Icons.Default.Check, null, tint = c.accent, modifier = Modifier.size(14.dp))
                                        }
                                        TourTip(viewModel, TourStep.ANALYSIS_BUDGETED)
                                    },
                                    onClick = {
                                        viewModel.setAnalyticsShowBudgetedOnly(!analyticsShowBudgetedOnly)
                                        // Clear individual cat filter when switching to budgeted-only
                                        if (!analyticsShowBudgetedOnly) when (selectedMode) {
                                            AnalyticsMode.EXPENSE_OVERVIEW, AnalyticsMode.EXPENSE_FLOW -> viewModel.setAnalyticsExpenseCatFilter(emptySet())
                                            AnalyticsMode.INCOME_OVERVIEW,  AnalyticsMode.INCOME_FLOW  -> viewModel.setAnalyticsIncomeCatFilter(emptySet())
                                            else -> {}
                                        }
                                    }
                                )
                                HorizontalDivider(color = c.divider)
                                categoryTotals.forEachIndexed { catIdx, cat ->
                                    val selected = cat.category.name in analyticsCategoryFilter
                                    val isFreeTier = catIdx < 3 || isPaid
                                    DropdownMenuItem(
                                        text = {
                                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                                                Icon(cat.category.icon, null, tint = if (isFreeTier) cat.category.color else cat.category.color.copy(alpha = 0.4f), modifier = Modifier.size(15.dp))
                                                Text(cat.category.displayName, fontSize = 13.sp, modifier = Modifier.weight(1f),
                                                    color = when { selected -> cat.category.color; !isFreeTier -> c.textTertiary; else -> c.text },
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                                if (!isFreeTier) Surface(color = Color(0xFFFFA000), shape = RoundedCornerShape(4.dp)) {
                                                    Text("PRO", fontSize = 7.sp, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                                                } else if (selected) Icon(Icons.Default.Check, null, tint = cat.category.color, modifier = Modifier.size(13.dp))
                                            }
                                        },
                                        onClick = {
                                            if (!isFreeTier) { showAnalyticsCatFilterMenu = false; showAnalyticsProUpgrade = true }
                                            else {
                                                val newFilter = if (selected) analyticsCategoryFilter - cat.category.name
                                                                else analyticsCategoryFilter + cat.category.name
                                                when (selectedMode) {
                                                    AnalyticsMode.EXPENSE_OVERVIEW, AnalyticsMode.EXPENSE_FLOW -> viewModel.setAnalyticsExpenseCatFilter(newFilter)
                                                    AnalyticsMode.INCOME_OVERVIEW,  AnalyticsMode.INCOME_FLOW  -> viewModel.setAnalyticsIncomeCatFilter(newFilter)
                                                    else -> {}
                                                }
                                            }
                                        }
                                    )
                                }
                            } // closes DropdownMenu
                        } // closes Box (analytics category filter)
                    }
                } // closes period-nav Row

                // Analysis mode — compact dropdown button
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showModeMenu = !showModeMenu },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                        border = BorderStroke(1.dp, if (showModeMenu) c.accent else c.divider),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selectedMode.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = c.text)
                            Icon(
                                imageVector = if (showModeMenu) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showModeMenu,
                        onDismissRequest = { showModeMenu = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = c.surface,
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnalyticsMode.entries.forEachIndexed { i, mode ->
                            val isSelected = mode == selectedMode
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(mode.label,
                                            color = if (isSelected) c.accent else c.text,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 14.sp)
                                        if (isSelected) Icon(Icons.Default.Check, contentDescription = null,
                                            tint = c.accent, modifier = Modifier.size(16.dp))
                                    }
                                },
                                onClick = { viewModel.setSelectedAnalyticsModeIdx(i); showModeMenu = false }
                            )
                        }
                    }
                }
            }
        }

        when (selectedMode) {
            AnalyticsMode.EXPENSE_OVERVIEW -> {
                item {
                    AnalyticsOverviewSection(
                        categoryTotals = displayCategoryTotals,
                        totalAmount = displayOverviewTotal,
                        totalLabel = "Total Spent",
                        breakdownLabel = "CATEGORY WISE BREAKDOWN",
                        percentSuffix = "of expenses",
                        emptyMessage = if (budgetedOnlyHidesAll) {
                            "No spending in budgeted categories for this period. Pick \"All Categories\" in the category filter to see everything."
                        } else "No expense data available for this period.",
                        decimalPlaces = accountAmountDecimals,
                        indianFormat = useIndianNumberFormat,
                        budgetedCategoryNames = budgetedCatNamesForFilter,
                        onCategoryTap = { cat ->
                            categoryDetailItem = cat
                        }
                    )
                }
            }

            AnalyticsMode.INCOME_OVERVIEW -> {
                item {
                    AnalyticsOverviewSection(
                        categoryTotals = displayCategoryTotals,
                        totalAmount = displayOverviewTotal,
                        totalLabel = "Total Received",
                        breakdownLabel = "INCOME BREAKDOWN",
                        percentSuffix = "of income",
                        emptyMessage = if (budgetedOnlyHidesAll) {
                            "No income in budgeted categories for this period. Pick \"All Categories\" in the category filter to see everything."
                        } else "No income data available for this period.",
                        decimalPlaces = accountAmountDecimals,
                        indianFormat = useIndianNumberFormat,
                        budgetedCategoryNames = budgetedCatNamesForFilter,
                        onCategoryTap = { cat ->
                            categoryDetailItem = cat
                        }
                    )
                }
            }

            AnalyticsMode.EXPENSE_FLOW -> {
                item {
                    val flowCtxExpense = LocalContext.current
                    Box {
                        AnalyticsFlowSection(
                            title = "Expense Flow",
                            points = flowPoints,
                            showIncome = false,
                            accent = c.expense,
                            emptyMessage = "No expense flow available for this period.",
                            decimalPlaces = accountAmountDecimals,
                            indianFormat = useIndianNumberFormat,
                            onDayClick = { point ->
                                val cal = java.util.Calendar.getInstance().apply { timeInMillis = point.dateMillis }
                                val dayTxns = categoryFilteredTxns.filter { tx ->
                                    val tc = java.util.Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                                    tc.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR) &&
                                    tc.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR) &&
                                    tx.type == "EXPENSE"
                                }
                                if (dayTxns.isEmpty()) Toast.makeText(flowCtxExpense, "No expenses on ${point.fullLabel}", Toast.LENGTH_SHORT).show()
                                else flowDayItem = point to dayTxns
                            }
                        )
                        // Above the card, so the chart itself stays in view.
                        TourTip(viewModel, TourStep.ANALYSIS_FLOW, preferAbove = true)
                    }
                }
            }

            AnalyticsMode.INCOME_FLOW -> {
                item {
                    val flowCtxIncome = LocalContext.current
                    AnalyticsFlowSection(
                        title = "Income Flow",
                        points = flowPoints,
                        showIncome = true,
                        accent = c.income,
                        emptyMessage = "No income flow available for this period.",
                        decimalPlaces = accountAmountDecimals,
                        indianFormat = useIndianNumberFormat,
                        onDayClick = { point ->
                            val cal = java.util.Calendar.getInstance().apply { timeInMillis = point.dateMillis }
                            val dayTxns = categoryFilteredTxns.filter { tx ->
                                val tc = java.util.Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                                tc.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR) &&
                                tc.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR) &&
                                tx.type == "INCOME"
                            }
                            if (dayTxns.isEmpty()) Toast.makeText(flowCtxIncome, "No income on ${point.fullLabel}", Toast.LENGTH_SHORT).show()
                            else flowDayItem = point to dayTxns
                        }
                    )
                }
            }

            AnalyticsMode.ACCOUNT_ANALYSIS -> {
                item {
                    AnalyticsAccountSection(
                        accountStats = accountStats,
                        decimalPlaces = accountAmountDecimals,
                        indianFormat = useIndianNumberFormat,
                        onAccountTap = { stats ->
                            accountDetailItem = stats
                        }
                    )
                }
            }
        }
    }

    // Account breakdown detail dialog
    accountDetailItem?.let { stats ->
        // Recomputed live (not a frozen snapshot) so duplicating/editing/deleting a
        // transaction while this dialog is open updates the list immediately. Includes
        // inbound transfers too (destination == this account), not just ones where this
        // account was the source ([Acc: ...] tag).
        val txList = categoryFilteredTxns.filter { tx ->
            tx.getAccountName() == stats.accountName ||
                (tx.type == "TRANSFER" && tx.getTransferDestName() == stats.accountName)
        }
        val decFormat = remember(accountAmountDecimals, useIndianNumberFormat) {
            amountDecimalFormat(accountAmountDecimals, useIndianNumberFormat)
        }
        val amtFormatter = remember(useIndianNumberFormat, accountAmountDecimals) { plainAmountFormat(useIndianNumberFormat, accountAmountDecimals) }
        val dateFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
        var expandedAccountNoteIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
        var allAccountNotesExpanded by remember { mutableStateOf(false) }
        var acctTxOptionsFor by remember { mutableStateOf<TransactionEntry?>(null) }
        var acctTxForEdit by remember { mutableStateOf<TransactionEntry?>(null) }
        var acctTxForDeleteConfirm by remember { mutableStateOf<TransactionEntry?>(null) }
        val txsWithNotes = txList.filter { userNoteFrom(it.note).isNotBlank() }
        val periodLabelAcc = formatAnalyticsPeriodLabel(rawMonthYear, timeFilter, anchorTime)

        // Starting/ending balance of the account for the selected period — replays the full
        // transaction history up to (but not including) the period start, and separately up
        // to the period end, so both figures are anchored by any balance snapshots too.
        // A Balance Adjustment (BALANCE_UPDATE) made within a short grace window right at the
        // very start of the period (00:00–01:00) is treated as defining that period's opening
        // balance — this narrow buffer only guards against picker/clock precision (a
        // deliberately-picked "12:00 AM" landing a moment after midnight), it does NOT extend
        // across the whole first day. A LATER same-day adjustment (e.g. 8 PM) must NOT be
        // treated this way — computeWalletBalances anchors to the LATEST snapshot and discards
        // everything before it, so treating an 8 PM adjustment as "period start" would silently
        // erase the true carry-forward balance and any earlier same-day transactions.
        val startingBalance = remember(txs, allAccountsForAnalytics, analysisStart, stats.accountName) {
            val graceWindowEnd = analysisStart + 60L * 60 * 1000  // +1 hour
            computeWalletBalances(
                txs.filter { it.timestamp < analysisStart || (it.type == "BALANCE_UPDATE" && it.timestamp < graceWindowEnd) },
                allAccountsForAnalytics, carryOverPreviousAmount = true
            )[stats.accountName] ?: 0.0
        }
        val endingBalance = remember(txs, allAccountsForAnalytics, analysisEnd, stats.accountName) {
            computeWalletBalances(txs.filter { it.timestamp <= analysisEnd }, allAccountsForAnalytics, carryOverPreviousAmount = true)[stats.accountName] ?: 0.0
        }
        val transferIn = remember(txList, stats.accountName) {
            txList.filter { it.type == "TRANSFER" && it.getTransferDestName() == stats.accountName }.sumOf { it.amount }
        }
        val transferOut = remember(txList, stats.accountName) {
            txList.filter { it.type == "TRANSFER" && it.getAccountName() == stats.accountName }.sumOf { it.amount }
        }
        // Percentage this account's expense/income represents of the TOTAL expense/income
        // across all accounts for the selected period (not just this account's own split).
        val totalExpenseAllAccounts = remember(categoryFilteredTxns) { categoryFilteredTxns.filter { it.type == "EXPENSE" }.sumOf { it.amount } }
        val totalIncomeAllAccounts = remember(categoryFilteredTxns) { categoryFilteredTxns.filter { it.type == "INCOME" }.sumOf { it.amount } }
        val expensePct = if (totalExpenseAllAccounts > 0) (stats.expense / totalExpenseAllAccounts * 100) else 0.0
        val incomePct = if (totalIncomeAllAccounts > 0) (stats.income / totalIncomeAllAccounts * 100) else 0.0
        val acctType = allAccountsForAnalytics.find { it.name == stats.accountName }?.type ?: ""
        val acctIconKey = allAccountsForAnalytics.find { it.name == stats.accountName }?.iconName
        val acctIcon = walletIconFor(stats.accountName, acctType.ifEmpty { null }, acctIconKey)
        val acctColor = when (acctType) {
            "CASH" -> c.income; "BANK" -> Color(0xFF3B82F6); "CREDIT_CARD" -> c.expense
            "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> stats.color
        }
        val transferColor = Color(0xFF3B82F6)

        // Group transactions by date — Today / Yesterday / full date — matching the Records
        // (Dashboard) section's grouping style instead of showing a raw timestamp per row.
        val grouped = remember(txList) {
            txList.sortedByDescending { it.timestamp }.groupBy { tx ->
                val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                val today = Calendar.getInstance()
                val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                when {
                    cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
                    cal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
                    else -> SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(cal.time)
                }
            }
        }

        Dialog(
            onDismissRequest = { accountDetailItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
            Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
                Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    Surface(shadowElevation = 6.dp, color = c.bg) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                Text("Account Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text)
                                Spacer(Modifier.height(1.dp))
                                Text("Period: $periodLabelAcc", fontSize = 11.sp, color = c.textSecondary)
                            }
                            IconButton(onClick = { accountDetailItem = null }, modifier = Modifier.padding(end = 5.dp).size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.text.copy(alpha = 0.07f))) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = c.text.copy(alpha = 0.15f), thickness = 1.dp)
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // ── Header: icon + name + income/expense/net ─────────
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Surface(shape = CircleShape, color = acctColor.copy(alpha = 0.15f), modifier = Modifier.size(56.dp)) {
                                Box(contentAlignment = Alignment.Center) { WalletIconGlyph(iconKey = acctIconKey, fallback = acctIcon, tint = acctColor, size = 28.dp) }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stats.accountName, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("↑ ${compactCurrency(stats.income)}", fontSize = 12.sp, color = c.income, fontWeight = FontWeight.SemiBold)
                                    Text("↓ ${compactCurrency(stats.expense)}", fontSize = 12.sp, color = c.expense, fontWeight = FontWeight.SemiBold)
                                    Text("= ${compactCurrency(stats.net)}", fontSize = 12.sp, color = if (stats.net >= 0) c.accent else Color(0xFFFF7043), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (c.isBorderless) HorizontalDivider(color = c.flatDivider)

                        // ── Period summary card ────────────────────────────────
                        Surface(color = if (c.isBorderless) Color.Transparent else c.cardBg, shape = RoundedCornerShape(14.dp), border = if (!c.isBorderless) BorderStroke(1.dp, c.border) else null, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("PERIOD SUMMARY", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, color = c.textSecondary)
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Starting Balance", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.Medium)
                                        Spacer(Modifier.height(2.dp))
                                        AmountText(decFormat.format(startingBalance), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Default.ArrowForward, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(16.dp).padding(horizontal = 6.dp))
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text("Ending Balance", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                                        Spacer(Modifier.height(2.dp))
                                        AmountText(decFormat.format(endingBalance), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (endingBalance >= 0) c.accent else Color(0xFFFF7043), textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                // Net change pill — rounded to the nearest paisa to avoid a
                                // stray "-₹0.00" from floating point residue when balances
                                // are effectively unchanged.
                                val balanceChange = Math.round((endingBalance - startingBalance) * 100.0) / 100.0
                                val balanceChangeColor = if (balanceChange >= 0) c.income else c.expense
                                Surface(
                                    color = balanceChangeColor.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            if (balanceChange >= 0) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                            contentDescription = null,
                                            tint = balanceChangeColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        AmountText(
                                            "${if (balanceChange >= 0) "+" else ""}${decFormat.format(balanceChange)}",
                                            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = balanceChangeColor
                                        )
                                    }
                                }
                                HorizontalDivider(color = c.divider)
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Expense", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.Medium)
                                        Spacer(Modifier.height(2.dp))
                                        AmountText("-${decFormat.format(stats.expense)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.expense, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text("Income", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                                        Spacer(Modifier.height(2.dp))
                                        AmountText(decFormat.format(stats.income), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.income, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                // Split bar — this account's own expense-vs-income mix for the period.
                                val activityTotal = stats.expense + stats.income
                                val expenseFraction = if (activityTotal > 0) (stats.expense / activityTotal).toFloat() else 0.5f
                                Row(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
                                    if (expenseFraction > 0f) Box(modifier = Modifier.weight(expenseFraction.coerceAtLeast(0.02f)).fillMaxHeight().background(c.expense))
                                    if (expenseFraction < 1f) Box(modifier = Modifier.weight((1f - expenseFraction).coerceAtLeast(0.02f)).fillMaxHeight().background(c.income))
                                }
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(String.format(Locale.getDefault(), "%.1f%%", expensePct), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = c.expense)
                                        Text("of total expense", fontSize = 10.sp, color = c.textSecondary)
                                    }
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text(String.format(Locale.getDefault(), "%.1f%%", incomePct), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = c.income, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                                        Text("of total income", fontSize = 10.sp, color = c.textSecondary, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                                HorizontalDivider(color = c.divider)
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = transferColor, modifier = Modifier.size(11.dp))
                                            Text("Transfer In", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.Medium)
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        AmountText(decFormat.format(transferIn), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = transferColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("Transfer Out", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
                                            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = transferColor, modifier = Modifier.size(11.dp))
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        AmountText(decFormat.format(transferOut), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = transferColor, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (c.isBorderless) HorizontalDivider(color = c.flatDivider)

                        // ── Transactions ──────────────────────────────────────
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${txList.size} transactions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.text)
                            if (txsWithNotes.isNotEmpty()) {
                                IconButton(
                                    onClick = { allAccountNotesExpanded = !allAccountNotesExpanded; if (!allAccountNotesExpanded) expandedAccountNoteIds = emptySet() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        if (allAccountNotesExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                                        contentDescription = if (allAccountNotesExpanded) "Hide all notes" else "Show all notes",
                                        tint = if (allAccountNotesExpanded) c.accent else c.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (txList.isEmpty()) {
                            Text("No transactions in this period.", color = c.textSecondary, fontSize = 13.sp)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                grouped.forEach { (dateLabel, dayTxs) ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                dateLabel.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 1.2.sp, color = c.textSecondary
                                            )
                                            val dayNet = dayTxs.sumOf { tx ->
                                                when {
                                                    tx.type == "INCOME" -> tx.amount
                                                    tx.type == "EXPENSE" -> -tx.amount
                                                    tx.type == "TRANSFER" -> if (tx.getTransferDestName() == stats.accountName) tx.amount else -tx.amount
                                                    else -> 0.0
                                                }
                                            }
                                            AmountText(
                                                (if (dayNet >= 0) "+" else "") + decFormat.format(dayNet),
                                                fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                                color = if (dayNet >= 0) c.income else c.expense
                                            )
                                        }
                                        if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(if (c.isBorderless) 0.dp else 2.dp),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    ) {
                                        dayTxs.forEachIndexed { idx, tx ->
                                            val resolvedCat = CategoryResolver.resolve(tx.category, customCats)
                                            val isTransfer = tx.type == "TRANSFER"
                                            val isOutgoingTransfer = isTransfer && tx.getAccountName() == stats.accountName
                                            val counterpart = if (isTransfer) {
                                                if (isOutgoingTransfer) tx.getTransferDestName() ?: "—" else tx.getAccountName()
                                            } else null
                                            val amountColor = when {
                                                tx.type == "INCOME" -> c.income
                                                tx.type == "EXPENSE" -> c.expense
                                                isTransfer -> transferColor
                                                else -> c.textSecondary
                                            }
                                            val amountSign = when {
                                                tx.type == "INCOME" -> "+"
                                                tx.type == "EXPENSE" -> "-"
                                                isTransfer -> if (isOutgoingTransfer) "-" else "+"
                                                else -> ""
                                            }
                                            val hasNote = userNoteFrom(tx.note).isNotBlank()
                                            val isNoteExpanded = allAccountNotesExpanded || tx.id in expandedAccountNoteIds
                                            if (c.isBorderless && idx > 0) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
                                            Surface(
                                                color = if (c.isBorderless) Color.Transparent else if (isNoteExpanded && hasNote) c.accent.copy(alpha = 0.06f) else c.divider,
                                                shape = RoundedCornerShape(if (c.isBorderless) 0.dp else 10.dp),
                                                border = if (!c.isBorderless && isNoteExpanded && hasNote) BorderStroke(1.dp, c.accent.copy(alpha = 0.3f)) else null,
                                                modifier = Modifier.fillMaxWidth().clickable { acctTxOptionsFor = tx }
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                            Surface(shape = CircleShape, color = (if (isTransfer) transferColor else resolvedCat.color).copy(0.15f), modifier = Modifier.size(42.dp)) {
                                                                Box(contentAlignment = Alignment.Center) {
                                                                    Icon(if (isTransfer) Icons.Default.SwapHoriz else resolvedCat.icon, null, tint = if (isTransfer) transferColor else resolvedCat.color, modifier = Modifier.size(22.dp))
                                                                }
                                                            }
                                                            Spacer(Modifier.width(8.dp))
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                if (tx.type == "BALANCE_UPDATE") {
                                                                    // No meaningful category for a Balance Sync entry — show its
                                                                    // title as the single primary line (vertically centered by
                                                                    // the outer Row) instead of an empty/odd category line above it.
                                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                        Text(tx.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                                        if (hasNote) Icon(
                                                                            Icons.Default.Notes, contentDescription = "Has note",
                                                                            tint = if (isNoteExpanded) c.accent else c.textTertiary,
                                                                            modifier = Modifier.size(12.dp).clickable {
                                                                                expandedAccountNoteIds = if (tx.id in expandedAccountNoteIds) expandedAccountNoteIds - tx.id else expandedAccountNoteIds + tx.id
                                                                            }
                                                                        )
                                                                    }
                                                                } else {
                                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                        Text(
                                                                            if (isTransfer) "Transfer" else resolvedCat.displayName,
                                                                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                                                            color = if (isTransfer) transferColor else resolvedCat.color,
                                                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                                                        )
                                                                        if (counterpart != null) {
                                                                            Text(
                                                                                if (isOutgoingTransfer) "→ $counterpart" else "← $counterpart",
                                                                                fontSize = 11.sp, color = transferColor, fontWeight = FontWeight.SemiBold,
                                                                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                                                                            )
                                                                        }
                                                                    }
                                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                        Text(tx.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                                        if (hasNote) Icon(
                                                                            Icons.Default.Notes, contentDescription = "Has note",
                                                                            tint = if (isNoteExpanded) c.accent else c.textTertiary,
                                                                            modifier = Modifier.size(12.dp).clickable {
                                                                                expandedAccountNoteIds = if (tx.id in expandedAccountNoteIds) expandedAccountNoteIds - tx.id else expandedAccountNoteIds + tx.id
                                                                            }
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        Column(horizontalAlignment = Alignment.End) {
                                                            AmountText("$amountSign${amtFormatter.format(tx.amount)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = amountColor)
                                                            Text(dateFormatter.format(java.util.Date(tx.timestamp)).substringAfter(", "), fontSize = 10.sp, color = c.textSecondary)
                                                        }
                                                    }
                                                    if (isNoteExpanded && hasNote) {
                                                        val userNote = userNoteFrom(tx.note)
                                                        if (userNote.isNotBlank()) {
                                                            Spacer(Modifier.height(6.dp))
                                                            HorizontalDivider(color = c.accent.copy(alpha = 0.2f))
                                                            Spacer(Modifier.height(4.dp))
                                                            Text(userNote, fontSize = 11.sp, color = c.text.copy(alpha = 0.85f),
                                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }

        acctTxOptionsFor?.let { optTx ->
            TransactionOptionsPopup(
                tx = optTx,
                customCategories = customCats,
                amountFormat = amtFormatter,
                onDismiss = { acctTxOptionsFor = null },
                onDuplicate = { viewModel.duplicateTransaction(optTx) },
                onEdit = { acctTxForEdit = optTx },
                onDelete = { acctTxForDeleteConfirm = optTx }
            )
        }
        acctTxForDeleteConfirm?.let { delTx ->
            AlertDialog(
                onDismissRequest = { acctTxForDeleteConfirm = null },
                title = { Text("Delete Transaction", color = c.text) },
                text = { Text("Are you absolutely sure you want to delete this recorded transaction?", color = c.text.copy(alpha = 0.7f)) },
                confirmButton = {
                    TextButton(
                        onClick = { viewModel.deleteTransaction(delTx.id); acctTxForDeleteConfirm = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                    ) { Text("Delete", fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { acctTxForDeleteConfirm = null }) { Text("Cancel", color = c.text) } },
                modifier = Modifier.dialogOutline(c),
                containerColor = c.dialogBg
            )
        }
        acctTxForEdit?.let { editTx ->
            var showAcctEditDeleteConfirm by remember { mutableStateOf(false) }
            if (showAcctEditDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showAcctEditDeleteConfirm = false },
                    title = { Text("Delete Transaction", color = c.text) },
                    text = { Text("Are you absolutely sure you want to delete this recorded transaction?", color = c.text.copy(alpha = 0.7f)) },
                    confirmButton = {
                        TextButton(
                            onClick = { viewModel.deleteTransaction(editTx.id); acctTxForEdit = null; showAcctEditDeleteConfirm = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                        ) { Text("Delete", fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = { TextButton(onClick = { showAcctEditDeleteConfirm = false }) { Text("Cancel", color = c.text) } },
                    modifier = Modifier.dialogOutline(c),
                    containerColor = c.dialogBg
                )
            } else {
                EditTransactionDialog(
                    tx = editTx,
                    viewModel = viewModel,
                    onDismiss = { acctTxForEdit = null },
                    onDelete = { showAcctEditDeleteConfirm = true },
                    onConfirm = { updated, applyToAll -> viewModel.updateTransaction(updated, applyToAll); acctTxForEdit = null }
                )
            }
        }
    }

    // Flow day breakdown dialog — shown when a calendar day is tapped in flow modes
    flowDayItem?.let { (point, txList) ->
        val decFormat = remember(accountAmountDecimals, useIndianNumberFormat) {
            amountDecimalFormat(accountAmountDecimals, useIndianNumberFormat)
        }
        val sdf = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
        val accent = if (txList.firstOrNull()?.type == "INCOME") c.income else c.expense
        var expandedFlowNoteIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
        var allFlowNotesExpanded by remember { mutableStateOf(false) }
        val txsWithNotes = txList.filter { userNoteFrom(it.note).isNotBlank() }
        AlertDialog(
            onDismissRequest = { flowDayItem = null },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(point.fullLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text)
                        AmountText(
                            "${txList.size} transaction${if (txList.size != 1) "s" else ""} · ${decFormat.format(txList.sumOf { it.amount })}",
                            fontSize = 12.sp, color = accent, fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (txsWithNotes.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                allFlowNotesExpanded = !allFlowNotesExpanded
                                if (!allFlowNotesExpanded) expandedFlowNoteIds = emptySet()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                if (allFlowNotesExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                                contentDescription = if (allFlowNotesExpanded) "Hide all notes" else "Show all notes",
                                tint = if (allFlowNotesExpanded) accent else c.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            text = {
                if (txList.isEmpty()) {
                    Text("No transactions on this day.", color = c.textSecondary, fontSize = 13.sp)
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        txList.sortedByDescending { it.timestamp }.forEach { tx ->
                            val resolvedCat = CategoryResolver.resolve(tx.category, customCats)
                            val accountName = tx.getAccountName()
                            val acctType = allAccountsForAnalytics.find { it.name == accountName }?.type ?: ""
                            val acctIconOverride = allAccountsForAnalytics.find { it.name == accountName }?.iconName
                            val acctColor = when (acctType) { "CASH" -> c.income; "BANK" -> Color(0xFF3B82F6); "CREDIT_CARD" -> c.expense; "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> c.textSecondary }
                            val userNote = userNoteFrom(tx.note)
                            val hasNote = userNote.isNotBlank()
                            val isNoteExpanded = allFlowNotesExpanded || tx.id in expandedFlowNoteIds
                            Surface(
                                color = if (isNoteExpanded && hasNote) accent.copy(alpha = 0.06f) else c.divider,
                                shape = RoundedCornerShape(10.dp),
                                border = if (isNoteExpanded && hasNote) BorderStroke(1.dp, accent.copy(alpha = 0.25f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (hasNote) Modifier.clickable {
                                        expandedFlowNoteIds = if (tx.id in expandedFlowNoteIds)
                                            expandedFlowNoteIds - tx.id
                                        else
                                            expandedFlowNoteIds + tx.id
                                    } else Modifier)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Surface(shape = CircleShape, color = resolvedCat.color.copy(0.15f), modifier = Modifier.size(32.dp)) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(resolvedCat.icon, null, tint = resolvedCat.color, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(tx.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                    if (hasNote) Icon(Icons.Default.Notes, contentDescription = "Has note", tint = if (isNoteExpanded) accent else c.textTertiary, modifier = Modifier.size(10.dp))
                                                }
                                                Spacer(Modifier.height(3.dp))
                                                // Account chip — same style as the Overview category-detail popup.
                                                Surface(color = acctColor.copy(0.12f), shape = RoundedCornerShape(4.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                                        WalletIconGlyph(iconKey = acctIconOverride, fallback = walletIconFor(accountName, acctType.ifEmpty { null }, acctIconOverride), tint = acctColor, size = 10.dp)
                                                        Text(accountName, fontSize = 9.sp, color = acctColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }
                                        // Time now sits under the amount, right-aligned — matching the
                                        // Overview category-detail popup's transaction rows.
                                        Column(horizontalAlignment = Alignment.End) {
                                            AmountText(
                                                if (tx.type == "INCOME") "+${decFormat.format(tx.amount)}" else "-${decFormat.format(tx.amount)}",
                                                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                                color = if (tx.type == "INCOME") c.income else c.expense
                                            )
                                            Text(sdf.format(java.util.Date(tx.timestamp)), fontSize = 10.sp, color = c.textSecondary)
                                        }
                                    }
                                    // Expanded notes — shown below the row, separated by a divider
                                    if (isNoteExpanded && hasNote) {
                                        Spacer(Modifier.height(6.dp))
                                        HorizontalDivider(color = accent.copy(alpha = 0.2f))
                                        Spacer(Modifier.height(4.dp))
                                        Text(userNote, fontSize = 11.sp, color = c.text.copy(alpha = 0.85f),
                                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { flowDayItem = null }, colors = ButtonDefaults.buttonColors(containerColor = c.accent.copy(0.12f), contentColor = c.accent), elevation = ButtonDefaults.buttonElevation(0.dp)) { Text("Close", fontWeight = FontWeight.SemiBold) } }
        )
    }

    // Category detail dialog
    categoryDetailItem?.let { cat ->
        // Recomputed live (not a frozen snapshot) so duplicating/editing/deleting a
        // transaction while this dialog is open updates the list immediately.
        val txList = overviewTransactions.filter { it.category.equals(cat.category.name, ignoreCase = true) }
        val amtFormatter = remember(useIndianNumberFormat, accountAmountDecimals) { plainAmountFormat(useIndianNumberFormat, accountAmountDecimals) }
        val dateFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
        val txsWithNotesCat = txList.filter { userNoteFrom(it.note).isNotBlank() }
        val periodLabelA = formatAnalyticsPeriodLabel(rawMonthYear, timeFilter, anchorTime)
        var catTxOptionsFor by remember { mutableStateOf<TransactionEntry?>(null) }
        var catTxForEdit by remember { mutableStateOf<TransactionEntry?>(null) }
        var catTxForDeleteConfirm by remember { mutableStateOf<TransactionEntry?>(null) }
        // Amounts show the income/expense color (not the category's own color) so a
        // transaction's amount always reads as money in/out, matching every other list.
        val catAmtColor = if (cat.category.type == "INCOME") c.income else c.expense
        // Group transactions by date — Today / Yesterday / full date — matching the
        // Records (Dashboard) section's grouping style instead of a flat list.
        val groupedCat = remember(txList) {
            txList.sortedByDescending { it.timestamp }.groupBy { tx ->
                val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                val today = Calendar.getInstance()
                val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                when {
                    cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
                    cal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
                    else -> SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(cal.time)
                }
            }
        }

        Dialog(
            onDismissRequest = { categoryDetailItem = null; expandedNotesTxId = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
            Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
                Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    Surface(shadowElevation = 6.dp, color = c.bg) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                Text("Category Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text)
                                Spacer(Modifier.height(1.dp))
                                Text("Period: $periodLabelA", fontSize = 11.sp, color = c.textSecondary)
                            }
                            IconButton(onClick = { categoryDetailItem = null; expandedNotesTxId = null }, modifier = Modifier.padding(end = 5.dp).size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.text.copy(alpha = 0.07f))) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = c.text.copy(alpha = 0.15f), thickness = 1.dp)
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // ── Header ────────────────────────────────────────────
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Surface(shape = CircleShape, color = cat.category.color.copy(alpha = 0.15f), modifier = Modifier.size(56.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(cat.category.icon, null, tint = cat.category.color, modifier = Modifier.size(30.dp)) }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.category.displayName, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                val catTypeLabel = if (cat.category.type == "INCOME") "Income Category" else "Expense Category"
                                Text(catTypeLabel, fontSize = 13.sp, color = c.textSecondary, fontWeight = FontWeight.Medium)
                            }
                        }
                        if (c.isBorderless) HorizontalDivider(color = c.flatDivider)
                        // ── Fill chart: share of total ────────────────────────
                        Surface(color = if (c.isBorderless) Color.Transparent else c.cardBg, shape = RoundedCornerShape(14.dp), border = if (!c.isBorderless) BorderStroke(1.dp, c.border) else null, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("SHARE OF TOTAL", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, color = c.textSecondary)
                                // Pie (left half) + percentage info (right half), equal halves
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    // Left half: pie centered
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        Box(modifier = Modifier.size(120.dp)) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val d = size.minDimension
                                                val rect = androidx.compose.ui.geometry.Size(d, d)
                                                val tl = androidx.compose.ui.geometry.Offset(0f, 0f)
                                                val catSweep = (cat.percentage * 360.0).toFloat().coerceIn(1f, 359f)
                                                val restSweep = 360f - catSweep
                                                if (restSweep > 0.5f) drawArc(color = cat.category.color.copy(alpha = 0.14f), startAngle = -90f + catSweep, sweepAngle = restSweep, useCenter = true, size = rect, topLeft = tl)
                                                drawArc(color = cat.category.color, startAngle = -90f, sweepAngle = catSweep, useCenter = true, size = rect, topLeft = tl)
                                                drawCircle(color = Color.White.copy(alpha = 0.25f), radius = d / 2f, center = center, style = Stroke(width = 1.5.dp.toPx()))
                                            }
                                        }
                                    }
                                    // Right half: text left-aligned, indented for visual centering
                                    Column(modifier = Modifier.weight(1f).padding(start = 20.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(String.format(Locale.getDefault(), "%.1f%%", cat.percentage * 100), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = cat.category.color)
                                        Text("of total spending", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.height(4.dp))
                                        AmountText("₹${amtFormatter.format(cat.total)}", fontSize = 14.sp, color = cat.category.color, fontWeight = FontWeight.Bold)
                                        AmountText("out of ₹${amtFormatter.format(displayOverviewTotal)}", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        if (c.isBorderless) HorizontalDivider(color = c.flatDivider)
                        // ── Transactions ──────────────────────────────────────
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${txList.size} transactions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.text)
                            if (txsWithNotesCat.isNotEmpty()) {
                                val allExpanded = expandedNotesTxId == -1
                                IconButton(onClick = { expandedNotesTxId = if (allExpanded) null else -1 }, modifier = Modifier.size(32.dp)) {
                                    Icon(if (allExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore, null, tint = if (allExpanded) c.accent else c.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            groupedCat.forEach { (dateLabel, dayTxs) ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                dateLabel.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 1.2.sp, color = c.textSecondary
                                            )
                                            AmountText(
                                                "₹${amtFormatter.format(dayTxs.sumOf { it.amount })}",
                                                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = catAmtColor
                                            )
                                        }
                                        if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(if (c.isBorderless) 0.dp else 2.dp),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    ) {
                                        dayTxs.forEachIndexed { idx, tx ->
                                            val accountName = tx.getAccountName()
                                            val acctType = allAccountsForAnalytics.find { it.name == accountName }?.type ?: ""
                                            val acctIconOverride = allAccountsForAnalytics.find { it.name == accountName }?.iconName
                                            val acctColor = when (acctType) { "CASH" -> c.income; "BANK" -> Color(0xFF3B82F6); "CREDIT_CARD" -> c.expense; "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> c.textSecondary }
                                            val userNote = userNoteFrom(tx.note); val hasNote = userNote.isNotBlank()
                                            val isExpanded = expandedNotesTxId == -1 || expandedNotesTxId == tx.id
                                            if (c.isBorderless && idx > 0) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
                                            Surface(color = if (c.isBorderless) Color.Transparent else if (isExpanded && hasNote) acctColor.copy(0.06f) else c.divider, shape = RoundedCornerShape(if (c.isBorderless) 0.dp else 10.dp), border = if (!c.isBorderless && isExpanded && hasNote) BorderStroke(1.dp, acctColor.copy(0.3f)) else null, modifier = Modifier.fillMaxWidth().clickable { catTxOptionsFor = tx }) {
                                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                Text(tx.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                                if (hasNote) Icon(
                                                                    Icons.Default.Notes, null,
                                                                    tint = if (isExpanded) c.accent else c.textTertiary,
                                                                    modifier = Modifier.size(12.dp).clickable {
                                                                        expandedNotesTxId = if (expandedNotesTxId == -1) null else if (isExpanded) null else tx.id
                                                                    }
                                                                )
                                                            }
                                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                Surface(color = acctColor.copy(0.12f), shape = RoundedCornerShape(4.dp)) {
                                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                                                        WalletIconGlyph(iconKey = acctIconOverride, fallback = walletIconFor(accountName, acctType.ifEmpty { null }, acctIconOverride), tint = acctColor, size = 10.dp)
                                                                        Text(accountName, fontSize = 9.sp, color = acctColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        Column(horizontalAlignment = Alignment.End) {
                                                            AmountText("₹${amtFormatter.format(tx.amount)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = catAmtColor)
                                                            Text(dateFormatter.format(java.util.Date(tx.timestamp)).substringAfter(", "), fontSize = 10.sp, color = c.textSecondary)
                                                        }
                                                    }
                                                    if (isExpanded && hasNote) {
                                                        Spacer(Modifier.height(6.dp)); HorizontalDivider(color = acctColor.copy(0.2f)); Spacer(Modifier.height(4.dp))
                                                        Text(userNote, fontSize = 11.sp, color = c.text.copy(0.85f), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }

        catTxOptionsFor?.let { optTx ->
            TransactionOptionsPopup(
                tx = optTx,
                customCategories = customCats,
                amountFormat = amtFormatter,
                onDismiss = { catTxOptionsFor = null },
                onDuplicate = { viewModel.duplicateTransaction(optTx) },
                onEdit = { catTxForEdit = optTx },
                onDelete = { catTxForDeleteConfirm = optTx }
            )
        }
        catTxForDeleteConfirm?.let { delTx ->
            AlertDialog(
                onDismissRequest = { catTxForDeleteConfirm = null },
                title = { Text("Delete Transaction", color = c.text) },
                text = { Text("Are you absolutely sure you want to delete this recorded transaction?", color = c.text.copy(alpha = 0.7f)) },
                confirmButton = {
                    TextButton(
                        onClick = { viewModel.deleteTransaction(delTx.id); catTxForDeleteConfirm = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                    ) { Text("Delete", fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { catTxForDeleteConfirm = null }) { Text("Cancel", color = c.text) } },
                modifier = Modifier.dialogOutline(c),
                containerColor = c.dialogBg
            )
        }
        catTxForEdit?.let { editTx ->
            var showCatEditDeleteConfirm by remember { mutableStateOf(false) }
            if (showCatEditDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showCatEditDeleteConfirm = false },
                    title = { Text("Delete Transaction", color = c.text) },
                    text = { Text("Are you absolutely sure you want to delete this recorded transaction?", color = c.text.copy(alpha = 0.7f)) },
                    confirmButton = {
                        TextButton(
                            onClick = { viewModel.deleteTransaction(editTx.id); catTxForEdit = null; showCatEditDeleteConfirm = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                        ) { Text("Delete", fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = { TextButton(onClick = { showCatEditDeleteConfirm = false }) { Text("Cancel", color = c.text) } },
                    modifier = Modifier.dialogOutline(c),
                    containerColor = c.dialogBg
                )
            } else {
                EditTransactionDialog(
                    tx = editTx,
                    viewModel = viewModel,
                    onDismiss = { catTxForEdit = null },
                    onDelete = { showCatEditDeleteConfirm = true },
                    onConfirm = { updated, applyToAll -> viewModel.updateTransaction(updated, applyToAll); catTxForEdit = null }
                )
            }
        }
    }
} // closes AnalyticsScreen

data class DisplayCategorySpend(
    val category: DisplayCategory,
    val total: Double,
    val percentage: Double
)

private enum class AnalyticsMode(val label: String) {
    EXPENSE_OVERVIEW("Expense overview"),
    INCOME_OVERVIEW("Income overview"),
    EXPENSE_FLOW("Expense flow"),
    INCOME_FLOW("Income flow"),
    ACCOUNT_ANALYSIS("Account analysis")
}

private data class AnalyticsFlowPoint(
    val dateMillis: Long,
    val shortLabel: String,
    val fullLabel: String,
    val dayOfWeekLabel: String,
    val dayOfMonthLabel: String,
    val income: Double,
    val expense: Double
)

private data class AccountAnalyticsSummary(
    val accountName: String,
    val income: Double,
    val expense: Double,
    val net: Double,
    val color: Color
)

@Composable
private fun AnalyticsOverviewSection(
    categoryTotals: List<DisplayCategorySpend>,
    totalAmount: Double,
    totalLabel: String,
    breakdownLabel: String,
    percentSuffix: String,
    emptyMessage: String,
    decimalPlaces: Int = 2,
    indianFormat: Boolean = false,
    // Lowercase names of categories with a budget for the viewed month — their rows get the
    // same category-color border as their card in Budgets; all other rows keep the normal one.
    budgetedCategoryNames: Set<String> = emptySet(),
    onCategoryTap: ((DisplayCategorySpend) -> Unit)? = null
) {
    val c = LocalAppColors.current
    var activeSectorIndex by remember(categoryTotals, totalLabel) { mutableStateOf(-1) }
    val decFormat = remember(decimalPlaces, indianFormat) { amountDecimalFormat(decimalPlaces, indianFormat) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = c.cardBg,
            shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(24.dp),
            // A little brighter than the other cards' border, so the chart card stands out.
            border = if (c.isBorderless) null else BorderStroke(1.dp, c.borderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (categoryTotals.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emptyMessage, color = c.textSecondary, fontSize = 12.sp)
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        // Full (non-donut) pie with radiating leader-line labels and a
                        // pulled-out "exploded" slice + floating amount callout on tap —
                        // mirrors the classic finance-app pie chart style (label ring around
                        // the outside, tap a slice to see its amount) instead of the previous
                        // donut-ring + side-legend layout.
                        val chartHeight = (maxWidth * 0.9f).coerceIn(240.dp, 320.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chartHeight)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(categoryTotals) {
                                        // Same "respond on press AND drag" pattern as the Income
                                        // vs Expense flow line chart — sliding a finger across the
                                        // pie continuously updates the selection like a cursor,
                                        // instead of only reacting to a discrete tap.
                                        fun selectAt(pos: Offset) {
                                            val dx = pos.x - size.width / 2f
                                            val dy = pos.y - size.height / 2f
                                            val dist = sqrt(dx * dx + dy * dy)
                                            val pieRadiusPx = minOf(size.width, size.height) * 0.26f
                                            if (dist > pieRadiusPx) return
                                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                            if (angle < 0f) angle += 360f
                                            var chartAngle = angle + 90f
                                            if (chartAngle >= 360f) chartAngle -= 360f

                                            // Explicit loop with `break` — a previous
                                            // `forEachIndexed` + `return@forEachIndexed` only
                                            // skipped to the next item (like `continue`), so the
                                            // running angle silently drifted after the first match
                                            // and later slices could steal the touch.
                                            var cumAngle = 0f
                                            for (idx in categoryTotals.indices) {
                                                val sweep = (categoryTotals[idx].percentage * 360f).toFloat()
                                                if (chartAngle >= cumAngle && chartAngle < cumAngle + sweep) {
                                                    activeSectorIndex = idx
                                                    return
                                                }
                                                cumAngle += sweep
                                            }
                                        }
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            // Only claim the gesture when the touch actually starts
                                            // inside the pie itself — otherwise a swipe that merely
                                            // passes through the chart's label margins (the full
                                            // Canvas box is taller/wider than just the pie) got
                                            // consumed here, blocking vertical scroll / page swipes.
                                            val dx0 = down.position.x - size.width / 2f
                                            val dy0 = down.position.y - size.height / 2f
                                            val pieRadiusPx0 = minOf(size.width, size.height) * 0.26f
                                            if (sqrt(dx0 * dx0 + dy0 * dy0) > pieRadiusPx0) return@awaitEachGesture
                                            val startIdx = activeSectorIndex
                                            var totalDrag = 0f
                                            selectAt(down.position)
                                            do {
                                                val event = awaitPointerEvent()
                                                event.changes.firstOrNull { it.id == down.id }?.let {
                                                    val dx = it.position.x - it.previousPosition.x
                                                    val dy = it.position.y - it.previousPosition.y
                                                    totalDrag += sqrt(dx * dx + dy * dy)
                                                    it.consume()
                                                    selectAt(it.position)
                                                }
                                            } while (event.changes.any { it.pressed })
                                            // A plain tap (no real drag) on the slice that was
                                            // already selected toggles it back off, so tapping the
                                            // same portion twice returns to the total-amount view.
                                            if (totalDrag < 8.dp.toPx() && startIdx != -1 && activeSectorIndex == startIdx) {
                                                activeSectorIndex = -1
                                            }
                                        }
                                    }
                            ) {
                                val sizeMin = minOf(size.width, size.height)
                                val pieRadius = sizeMin * 0.26f
                                val explodeOffset = sizeMin * 0.035f
                                val leaderStart = pieRadius + sizeMin * 0.015f
                                val halfWidth = size.width / 2f
                                val halfHeight = size.height / 2f
                                // Leaves real room for the label text itself (not just the
                                // anchor dot) — too large a radius pushed labels at the exact
                                // 3/9 o'clock angle almost to the canvas edge, leaving so little
                                // horizontal space that they got clipped off-canvas.
                                val labelRadiusX = halfWidth - 56.dp.toPx()
                                val labelRadiusY = halfHeight - 18.dp.toPx()
                                val elbowRadius = (pieRadius + sizeMin * 0.09f).coerceAtMost(minOf(labelRadiusX, labelRadiusY) - 14.dp.toPx())
                                val center = Offset(size.width / 2f, size.height / 2f)

                                // Mid-angle (degrees, pie convention: 0° = 12 o'clock, clockwise)
                                // per slice, computed once and reused for drawing, labels and the
                                // selected-slice callout — a single source of truth instead of
                                // three separate running-angle accumulators.
                                val sliceStartAngles = FloatArray(categoryTotals.size)
                                val sliceMidAngles = FloatArray(categoryTotals.size)
                                run {
                                    var a = -90f
                                    categoryTotals.forEachIndexed { idx, item ->
                                        val sweep = (item.percentage * 360f).toFloat()
                                        sliceStartAngles[idx] = a
                                        sliceMidAngles[idx] = a + sweep / 2f
                                        a += sweep
                                    }
                                }

                                categoryTotals.forEachIndexed { idx, item ->
                                    val sweep = (item.percentage * 360f).toFloat()
                                    val midAngleRad = Math.toRadians(sliceMidAngles[idx].toDouble())
                                    val dirX = cos(midAngleRad).toFloat()
                                    val dirY = sin(midAngleRad).toFloat()
                                    val isExploded = activeSectorIndex == idx
                                    val sliceCenter = if (isExploded)
                                        Offset(center.x + dirX * explodeOffset, center.y + dirY * explodeOffset)
                                    else center

                                    drawArc(
                                        color = item.category.color,
                                        startAngle = sliceStartAngles[idx],
                                        sweepAngle = sweep,
                                        useCenter = true,
                                        size = Size(pieRadius * 2, pieRadius * 2),
                                        topLeft = Offset(sliceCenter.x - pieRadius, sliceCenter.y - pieRadius),
                                        alpha = if (activeSectorIndex == -1 || isExploded) 1f else 0.55f
                                    )
                                }
                                // Bent leader-line labels — the pie slices themselves are ALWAYS
                                // drawn in full above regardless of size; only the LABEL is
                                // skipped, and only for a sliver under ~2% once there are already
                                // 10+ categories competing for label space (with fewer than that
                                // there's room to label every one, even tiny slivers). Each label
                                // starts at its own natural position all the way around the
                                // circle (top, sides, bottom) rather than being collapsed into two
                                // flat columns; the angle is only nudged — and the connector only
                                // bends — when it would otherwise overlap its neighbour. The left
                                // and right halves are spread independently (each leaning into its
                                // own ~170° of room) instead of one shared budget, so a crowded
                                // side doesn't get squeezed just because the other side has few
                                // labels.
                                class LabelSlot(val idx: Int, val naturalAngle: Float, var angle: Float, val isRightHalf: Boolean)
                                val eligible = categoryTotals.indices.filter { idx ->
                                    categoryTotals.size < 10 || categoryTotals[idx].percentage >= 0.02
                                }
                                val effectiveRadius = minOf(labelRadiusX, labelRadiusY)
                                val minAngGapDeg = Math.toDegrees((26.dp.toPx() / effectiveRadius).toDouble()).toFloat()
                                // `eligible`/`sliceMidAngles` are already angle-sorted (slices are
                                // laid out sequentially), so splitting preserves each half's order.
                                val allSlots = eligible.map { idx ->
                                    val natural = sliceMidAngles[idx]
                                    LabelSlot(idx, natural, natural, cos(Math.toRadians(natural.toDouble())) >= 0.0)
                                }
                                // A slice bigger than ~15% always gets a straight label at its own
                                // natural angle — it's unlikely to be crowded, and a big slice's
                                // label bending away from it just looks wrong. Only the smaller
                                // slices below that get nudged to avoid collisions, each staying
                                // within its own natural left/right half (never crossing over).
                                val straightSlots = allSlots.filter { categoryTotals[it.idx].percentage > 0.15 }
                                val bendableSlots = allSlots.filterNot { categoryTotals[it.idx].percentage > 0.15 }
                                val rightSlots = bendableSlots.filter { it.isRightHalf }
                                val leftSlots = bendableSlots.filterNot { it.isRightHalf }
                                // Forward pass from each half's first (most "top"/"bottom") entry,
                                // then compress only if the whole half still doesn't fit — keeps
                                // labels close to their own natural angle, only nudging/bending
                                // as much as actually needed to clear a neighbour.
                                fun spreadHalf(half: List<LabelSlot>, capSpanDeg: Float) {
                                    if (half.size < 2) return
                                    for (i in 1 until half.size) {
                                        if (half[i].angle - half[i - 1].angle < minAngGapDeg) {
                                            half[i].angle = half[i - 1].angle + minAngGapDeg
                                        }
                                    }
                                    val span = half.last().angle - half.first().angle
                                    if (span > capSpanDeg) {
                                        val scale = capSpanDeg / span
                                        val base = half.first().angle
                                        for (slot in half) slot.angle = base + (slot.angle - base) * scale
                                    }
                                }
                                spreadHalf(rightSlots, 170f)
                                spreadHalf(leftSlots, 170f)
                                val slots = straightSlots + rightSlots + leftSlots

                                slots.forEach { slot ->
                                    val item = categoryTotals[slot.idx]
                                    val naturalRad = Math.toRadians(slot.naturalAngle.toDouble())
                                    val naturalDirX = cos(naturalRad).toFloat()
                                    val naturalDirY = sin(naturalRad).toFloat()
                                    val adjRad = Math.toRadians(slot.angle.toDouble())
                                    val adjDirX = cos(adjRad).toFloat()
                                    val adjDirY = sin(adjRad).toFloat()
                                    val isRightHalf = slot.isRightHalf

                                    val edgePoint = Offset(center.x + naturalDirX * leaderStart, center.y + naturalDirY * leaderStart)
                                    val elbowPoint = Offset(center.x + naturalDirX * elbowRadius, center.y + naturalDirY * elbowRadius)
                                    val labelPoint = Offset(center.x + adjDirX * labelRadiusX, center.y + adjDirY * labelRadiusY)
                                    drawLine(color = item.category.color, start = edgePoint, end = elbowPoint, strokeWidth = 1.5.dp.toPx())
                                    drawLine(color = item.category.color, start = elbowPoint, end = labelPoint, strokeWidth = 1.5.dp.toPx())

                                    val textX = labelPoint.x + if (isRightHalf) 4.dp.toPx() else -4.dp.toPx()
                                    val namePaint = android.graphics.Paint().apply {
                                        color = c.text.toArgb()
                                        textSize = 10.sp.toPx()
                                        isAntiAlias = true
                                        textAlign = if (isRightHalf) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.RIGHT
                                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                                    }
                                    val pctPaint = android.graphics.Paint().apply {
                                        color = item.category.color.toArgb()
                                        textSize = 10.sp.toPx()
                                        isAntiAlias = true
                                        textAlign = if (isRightHalf) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.RIGHT
                                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                                    }
                                    var displayName = item.category.displayName
                                    val maxLabelWidth = (halfWidth - abs(labelPoint.x - center.x) - 8.dp.toPx()).coerceAtLeast(20.dp.toPx())
                                    while (displayName.isNotEmpty() && namePaint.measureText(displayName) > maxLabelWidth) {
                                        displayName = displayName.dropLast(1)
                                    }
                                    if (displayName.length < item.category.displayName.length) displayName = "$displayName…"
                                    drawIntoCanvas { canvas ->
                                        canvas.nativeCanvas.drawText(displayName, textX, labelPoint.y - 2.dp.toPx(), namePaint)
                                        canvas.nativeCanvas.drawText(
                                            String.format(java.util.Locale.getDefault(), "%.1f%%", item.percentage * 100),
                                            textX, labelPoint.y + 11.dp.toPx(), pctPaint
                                        )
                                    }
                                }

                                // Floating amount callout for the tapped slice — e.g. a
                                // rounded box reading "Food  ₹3,839.00" near the exploded slice.
                                activeSectorIndex.takeIf { it in categoryTotals.indices }?.let { idx ->
                                    val item = categoryTotals[idx]
                                    val midAngleRad = Math.toRadians(sliceMidAngles[idx].toDouble())
                                    val calloutDirX = cos(midAngleRad).toFloat()
                                    val calloutDirY = sin(midAngleRad).toFloat()
                                    val titlePaint = android.graphics.Paint().apply {
                                        color = item.category.color.toArgb()
                                        textSize = 11.sp.toPx()
                                        isAntiAlias = true
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                                    }
                                    val amtPaint2 = android.graphics.Paint().apply {
                                        color = c.text.toArgb()
                                        textSize = 13.sp.toPx()
                                        isAntiAlias = true
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                                    }
                                    val amountText = decFormat.format(item.total)
                                    val boxW = maxOf(titlePaint.measureText(item.category.displayName), amtPaint2.measureText(amountText)) + 24.dp.toPx()
                                    val boxH = 44.dp.toPx()
                                    val calloutCenter = Offset(
                                        (center.x + calloutDirX * (pieRadius * 0.55f)).coerceIn(boxW / 2f, size.width - boxW / 2f),
                                        (center.y + calloutDirY * (pieRadius * 0.55f)).coerceIn(boxH / 2f, size.height - boxH / 2f)
                                    )
                                    drawRoundRect(
                                        // c.surface (never transparent) instead of c.cardBg —
                                        // in flat mode the latter could be transparent, letting
                                        // the pie slice color show straight through and making
                                        // the category-colored name blend into the same-colored
                                        // slice behind it.
                                        color = c.surface,
                                        topLeft = Offset(calloutCenter.x - boxW / 2f, calloutCenter.y - boxH / 2f),
                                        size = Size(boxW, boxH),
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = item.category.color,
                                        topLeft = Offset(calloutCenter.x - boxW / 2f, calloutCenter.y - boxH / 2f),
                                        size = Size(boxW, boxH),
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                        style = Stroke(width = 1.5.dp.toPx())
                                    )
                                    drawIntoCanvas { canvas ->
                                        canvas.nativeCanvas.drawText(item.category.displayName, calloutCenter.x, calloutCenter.y - 3.dp.toPx(), titlePaint)
                                        canvas.nativeCanvas.drawText(amountText, calloutCenter.x, calloutCenter.y + 14.dp.toPx(), amtPaint2)
                                    }
                                }
                            }

                            // Total shown inside the chart itself (centered over the pie) only
                            // while nothing is selected — replaced by the per-slice callout above
                            // once a portion is tapped/scrubbed to.
                            if (activeSectorIndex == -1) {
                                Surface(
                                    // Always a solid surface — unlike c.cardBg this is never
                                    // transparent in flat mode, so the readout stays legible
                                    // sitting on top of the colorful pie instead of letting the
                                    // slice color show straight through.
                                    color = c.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, c.border),
                                    modifier = Modifier.align(Alignment.Center).widthIn(max = 104.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(totalLabel.uppercase(), fontWeight = FontWeight.Bold, fontSize = 8.sp, letterSpacing = 0.5.sp, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 9.sp)
                                        AmountText(
                                            decFormat.format(totalAmount),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = c.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (categoryTotals.isNotEmpty()) {
            Column(verticalArrangement = if (c.isBorderless) Arrangement.spacedBy(0.dp) else Arrangement.spacedBy(4.dp)) {
            Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = breakdownLabel,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                color = c.textSecondary
            )
            if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
            } // end title+underline Column

            categoryTotals.forEachIndexed { idx, stats ->
                val active = activeSectorIndex == idx
                val isBudgeted = stats.category.name.lowercase() in budgetedCategoryNames
                if (c.isBorderless && idx > 0) HorizontalDivider(color = c.flatDivider)
                Surface(
                    color = if (c.isBorderless) Color.Transparent else if (active) stats.category.color.copy(alpha = 0.08f) else c.cardBg,
                    shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp),
                    border = if (c.isBorderless) null else BorderStroke(
                        1.dp,
                        when {
                            active -> stats.category.color
                            isBudgeted -> stats.category.color.copy(alpha = 0.45f)
                            else -> c.border
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            activeSectorIndex = if (activeSectorIndex == idx) -1 else idx
                            onCategoryTap?.invoke(stats)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = if (c.isBorderless) 6.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = stats.category.color.copy(alpha = 0.15f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = stats.category.icon,
                                    contentDescription = stats.category.displayName,
                                    tint = stats.category.color,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stats.category.displayName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = c.text,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AmountText(decFormat.format(stats.total), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = c.textSecondary)
                            }
                            Spacer(modifier = Modifier.height(13.dp))
                            LinearProgressIndicator(
                                progress = { stats.percentage.toFloat() },
                                color = stats.category.color,
                                trackColor = c.divider,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            // Spacer matching the "Remaining" text row height in budget boxes — keeps card height identical
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${String.format(Locale.getDefault(), "%.1f", stats.percentage * 100)}%",
                            fontSize = 14.sp,
                            color = stats.category.color,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.widthIn(min = 40.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
            } // end breakdown Column
        }
    }
}

@Composable
private fun AnalyticsFlowSection(
    title: String,
    points: List<AnalyticsFlowPoint>,
    showIncome: Boolean,
    accent: Color,
    emptyMessage: String,
    decimalPlaces: Int = 2,
    indianFormat: Boolean = false,
    onDayClick: ((AnalyticsFlowPoint) -> Unit)? = null
) {
    val c = LocalAppColors.current
    val decFormat = remember(decimalPlaces, indianFormat) { amountDecimalFormat(decimalPlaces, indianFormat) }
    val pointValues = remember(points, showIncome) {
        points.map { if (showIncome) it.income else it.expense }
    }
    val nonZeroPoints = remember(pointValues) { pointValues.filter { it > 0.0 } }
    val total = pointValues.sum()
    val average = if (nonZeroPoints.isNotEmpty()) total / nonZeroPoints.size else 0.0
    val maxValue = (pointValues.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val yAxisValues = remember(maxValue) {
        listOf(maxValue, maxValue * 0.66, maxValue * 0.33, 0.0)
    }
    val xAxisIndices = remember(points) {
        when {
            points.isEmpty() -> emptyList()
            points.size <= 5 -> points.indices.toList()
            else -> listOf(0, points.lastIndex / 4, points.lastIndex / 2, (points.lastIndex * 3) / 4, points.lastIndex).distinct()
        }
    }
    var activePointIndex by remember(points, showIncome) {
        mutableStateOf(pointValues.indexOfLast { it > 0.0 }.takeIf { it >= 0 } ?: 0)
    }
    val activePoint = points.getOrNull(activePointIndex)
    val activeValue = pointValues.getOrElse(activePointIndex) { 0.0 }
    val calendarCells = remember(points) { buildAnalyticsCalendarCells(points) }
    var showAverageActiveDay by remember { mutableStateOf(false) }
    val averageAllDay = if (points.isNotEmpty()) total / points.size else 0.0
    val displayAverage = if (showAverageActiveDay) average else averageAllDay

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        AmountText(decFormat.format(total), fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = accent)
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.clickable { showAverageActiveDay = !showAverageActiveDay }
                    ) {
                        Text(
                            if (showAverageActiveDay) "Average active day" else "Average day",
                            fontSize = 11.sp, color = c.textSecondary
                        )
                        AmountText(decFormat.format(displayAverage), fontWeight = FontWeight.Bold, color = c.text)
                    }
                }

                if (nonZeroPoints.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Text(emptyMessage, color = c.textSecondary, fontSize = 12.sp)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Chart with overlay tooltip (active point info shown on tap, not fixed above)
                        Box(
                            modifier = Modifier.fillMaxWidth().height(220.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                            Column(
                                modifier = Modifier.fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End
                            ) {
                                yAxisValues.forEach { value ->
                                    Text(
                                        text = compactCurrency(value),
                                        color = c.textSecondary,
                                        fontSize = 10.sp,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }

                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pointerInput(points, pointValues) {
                                        // Respond immediately on press AND during drag
                                        // so every part of the canvas (start/end/middle) is responsive
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            fun selectAt(x: Float) {
                                                if (points.isNotEmpty()) {
                                                    activePointIndex = if (points.size == 1) 0
                                                    else ((x / size.width) * (points.size - 1))
                                                        .toInt().coerceIn(0, points.lastIndex)
                                                }
                                            }
                                            selectAt(down.position.x)
                                            do {
                                                val event = awaitPointerEvent()
                                                event.changes.firstOrNull { it.id == down.id }?.let {
                                                    it.consume()
                                                    selectAt(it.position.x)
                                                }
                                            } while (event.changes.any { it.pressed })
                                        }
                                    }
                            ) {
                                val topPad = 12.dp.toPx()
                                val bottomPad = 16.dp.toPx()
                                val chartHeight = size.height - topPad - bottomPad
                                val chartWidth = size.width

                                yAxisValues.forEachIndexed { index, _ ->
                                    val y = topPad + chartHeight * index / (yAxisValues.lastIndex.coerceAtLeast(1)).toFloat()
                                    drawLine(
                                        color = c.divider,
                                        start = Offset(0f, y),
                                        end = Offset(chartWidth, y),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }

                                var previousOffset: Offset? = null
                                pointValues.forEachIndexed { index, value ->
                                    val x = if (pointValues.size == 1) chartWidth / 2f else chartWidth * index / (pointValues.size - 1).toFloat()
                                    val y = topPad + chartHeight - ((value / maxValue) * chartHeight).toFloat()
                                    val currentOffset = Offset(x, y)

                                    previousOffset?.let {
                                        drawLine(
                                            color = accent,
                                            start = it,
                                            end = currentOffset,
                                            strokeWidth = 3.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }

                                    if (index == activePointIndex) {
                                        drawLine(
                                            color = accent.copy(alpha = 0.22f),
                                            start = Offset(x, topPad),
                                            end = Offset(x, topPad + chartHeight),
                                            strokeWidth = 2.dp.toPx()
                                        )
                                    }

                                    drawCircle(
                                        color = accent,
                                        radius = if (index == activePointIndex) 6.dp.toPx() else 4.dp.toPx(),
                                        center = currentOffset
                                    )
                                    previousOffset = currentOffset
                                }
                            }
                        }
                        // Tooltip overlay: appears on tap, aligned to top of chart
                        activePoint?.let { point ->
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 6.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.92f),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(point.fullLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text("\u00b7", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                    AmountText(
                                        decFormat.format(activeValue),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        decimalColor = Color.White.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                        } // end Box

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 56.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            xAxisIndices.forEach { index ->
                                Text(
                                    text = points[index].dayOfMonthLabel,
                                    color = if (index == activePointIndex) accent else c.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = if (index == activePointIndex) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
        }

        Text(
            text = "CALENDAR DAY SNAPSHOT",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
            color = c.textSecondary
        )

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.divider)
                    .padding(vertical = 6.dp)
            ) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { day ->
                        Text(
                            text = day,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = c.textSecondary
                        )
                    }
                }
                HorizontalDivider(color = c.divider)
                calendarCells.chunked(7).forEachIndexed { weekIdx, week ->
                    if (weekIdx > 0) HorizontalDivider(color = c.divider)
                    Row(modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        week.forEachIndexed { dayIdx, point ->
                            if (dayIdx > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(c.divider)
                                )
                            }
                            val value = point?.let { if (showIncome) it.income else it.expense } ?: 0.0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(
                                        if (point != null && value > 0.0) accent.copy(alpha = 0.09f) else Color.Transparent
                                    )
                                    .then(if (point != null && onDayClick != null) Modifier.clickable { onDayClick(point) } else Modifier)
                            ) {
                                if (point != null) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 2.dp, vertical = 2.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = point.dayOfMonthLabel,
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.textSecondary,
                                            modifier = Modifier.align(Alignment.Start)
                                        )
                                        Text(
                                            text = if (value > 0.0) compactCurrency(value) else "\u00b7",
                                            fontSize = 7.sp,
                                            fontWeight = if (value > 0.0) FontWeight.Bold else FontWeight.Normal,
                                            color = if (value > 0.0) accent else c.text.copy(alpha = 0.18f),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun AnalyticsAccountSection(
    accountStats: List<AccountAnalyticsSummary>,
    decimalPlaces: Int = 2,
    indianFormat: Boolean = false,
    onAccountTap: ((AccountAnalyticsSummary) -> Unit)? = null
) {
    val c = LocalAppColors.current
    val decFormat = remember(decimalPlaces, indianFormat) { amountDecimalFormat(decimalPlaces, indianFormat) }
    val maxActivity = accountStats.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0
    val yAxisValues = remember(maxActivity) {
        listOf(maxActivity, maxActivity * 0.66, maxActivity * 0.33, 0.0)
    }
    var activeAccountIndex by remember(accountStats) { mutableStateOf(-1) }
    val activeAccount = if (activeAccountIndex >= 0) accountStats.getOrNull(activeAccountIndex) else null

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("ACCOUNT ACTIVITY CHART", fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, color = c.textSecondary)

                if (accountStats.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Text("No account activity available for this period.", color = c.textSecondary, fontSize = 12.sp)
                    }
                } else {
                    // Chart with compact tooltip overlay (replaces the large header block)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End
                            ) {
                                yAxisValues.forEach { value ->
                                    Text(
                                        text = compactCurrency(value),
                                        color = c.textSecondary,
                                        fontSize = 10.sp,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }

                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pointerInput(accountStats) {
                                        detectTapGestures { offset ->
                                            if (accountStats.isNotEmpty()) {
                                                val slotWidth = size.width / accountStats.size
                                                val tapped = (offset.x / slotWidth).toInt().coerceIn(0, accountStats.lastIndex)
                                                // Tap same bar again to dismiss tooltip
                                                activeAccountIndex = if (activeAccountIndex == tapped) -1 else tapped
                                            }
                                        }
                                    }
                            ) {
                                val topPad = 12.dp.toPx()
                                val bottomPad = 18.dp.toPx()
                                val chartHeight = size.height - topPad - bottomPad
                                val slotWidth = size.width / accountStats.size

                                yAxisValues.forEachIndexed { index, _ ->
                                    val y = topPad + chartHeight * index / (yAxisValues.lastIndex.coerceAtLeast(1)).toFloat()
                                    drawLine(
                                        color = c.divider,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }

                                accountStats.forEachIndexed { index, stats ->
                                    val centerX = slotWidth * index + slotWidth / 2f
                                    val barWidth = slotWidth * 0.40f
                                    val gap = slotWidth * 0.05f
                                    val incomeCenterX = centerX - barWidth / 2f - gap / 2f
                                    val expenseCenterX = centerX + barWidth / 2f + gap / 2f
                                    val incomeY = topPad + chartHeight - ((stats.income / maxActivity) * chartHeight).toFloat()
                                    val expenseY = topPad + chartHeight - ((stats.expense / maxActivity) * chartHeight).toFloat()
                                    val barBottom = topPad + chartHeight
                                    val barAlpha = if (activeAccountIndex < 0 || index == activeAccountIndex) 1f else 0.65f

                                    if (index == activeAccountIndex) {
                                        drawRoundRect(
                                            color = c.divider,
                                            topLeft = Offset(slotWidth * index + 4.dp.toPx(), topPad),
                                            size = Size(slotWidth - 8.dp.toPx(), chartHeight),
                                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                        )
                                    }

                                    if (stats.income > 0.0) {
                                        val barHeight = (barBottom - incomeY).coerceAtLeast(4.dp.toPx())
                                        val startY = barBottom - barHeight
                                        drawRoundRect(
                                            color = c.income,
                                            topLeft = Offset(incomeCenterX - barWidth / 2f, startY),
                                            size = Size(barWidth, barHeight),
                                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                            alpha = barAlpha
                                        )
                                    }
                                    if (stats.expense > 0.0) {
                                        val barHeight = (barBottom - expenseY).coerceAtLeast(4.dp.toPx())
                                        val startY = barBottom - barHeight
                                        drawRoundRect(
                                            color = c.expense,
                                            topLeft = Offset(expenseCenterX - barWidth / 2f, startY),
                                            size = Size(barWidth, barHeight),
                                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                            alpha = barAlpha
                                        )
                                    }
                                }
                            }
                        }

                        // Compact info tooltip at top-end (appears when a bar is tapped)
                        activeAccount?.let { stats ->
                            Surface(
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = c.surface,
                                border = BorderStroke(1.dp, stats.color.copy(alpha = 0.5f)),
                                shadowElevation = 6.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(stats.accountName, color = stats.color, fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("In  ${compactCurrency(stats.income)}", color = c.income, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Out ${compactCurrency(stats.expense)}", color = c.expense, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Net ${compactCurrency(stats.net)}",
                                            color = if (stats.net >= 0) c.accent else Color(0xFFFF7043),
                                            fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    // Labels row aligned with bars (invisible y-axis placeholder ensures correct offset)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Match y-axis column width using single transparent line (no height bloat)
                        Text(
                            text = compactCurrency(yAxisValues.firstOrNull() ?: 0.0),
                            fontSize = 10.sp,
                            color = Color.Transparent
                        )
                        Row(modifier = Modifier.weight(1f)) {
                            accountStats.forEachIndexed { index, stats ->
                                Text(
                                    text = run {
                                        val n = stats.accountName
                                        val upper = n.uppercase(java.util.Locale.getDefault())
                                        val isCreditCard = upper.contains("CARD") || upper.contains("CREDIT")
                                        val digits = n.filter { it.isDigit() }.takeLast(2)
                                        val prefix = n.split(" ").first().take(4)
                                            .uppercase(java.util.Locale.getDefault())
                                        when {
                                            isCreditCard && digits.isNotEmpty() -> "$prefix $digits"
                                            isCreditCard -> "$prefix CC"
                                            else -> prefix
                                        }
                                    },
                                    color = if (index == activeAccountIndex) stats.color else c.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = if (index == activeAccountIndex) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
        }

        if (accountStats.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "ACCOUNT BREAKDOWN",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                color = c.textSecondary
            )

            accountStats.forEach { stats ->
                Surface(
                    color = c.panelBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, stats.color.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().then(
                        if (onAccountTap != null) Modifier.clickable { onAccountTap(stats) } else Modifier
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stats.accountName,
                            color = c.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("IN", color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
                                Text(compactCurrency(stats.income), color = c.income, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("OUT", color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
                                Text(compactCurrency(stats.expense), color = c.expense, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("NET", color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
                                Text(compactCurrency(stats.net), color = if (stats.net >= 0) c.accent else Color(0xFFFF7043), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            } // end Column(spacedBy(8dp))
        }
    }
}

@Composable
private fun AccountStatChip(
    label: String,
    amount: Double,
    tone: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalAppColors.current
    val decFormat = remember { DecimalFormat("₹#,##0.00") }
    Surface(
        color = tone.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, tone.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            AmountText(decFormat.format(amount), color = tone, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

private fun buildDailyFlowPoints(
    transactions: List<TransactionEntry>,
    start: Long,
    end: Long
): List<AnalyticsFlowPoint> {
    val totalsByDay = mutableMapOf<String, Pair<Double, Double>>()
    val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    for (transaction in transactions) {
        if (transaction.type != "INCOME" && transaction.type != "EXPENSE") continue
        val key = keyFormat.format(Date(transaction.timestamp))
        val totals = totalsByDay[key] ?: (0.0 to 0.0)
        totalsByDay[key] = if (transaction.type == "INCOME") {
            totals.first + transaction.amount to totals.second
        } else {
            totals.first to totals.second + transaction.amount
        }
    }

    val shortFormat = SimpleDateFormat("dd MMM", Locale.getDefault())
    val fullFormat = SimpleDateFormat("EEE, dd MMM", Locale.getDefault())
    val weekdayFormat = SimpleDateFormat("EEE", Locale.getDefault())
    val dayNumberFormat = SimpleDateFormat("d", Locale.getDefault())
    val calendar = Calendar.getInstance().apply {
        timeInMillis = start
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val lastDay = Calendar.getInstance().apply {
        timeInMillis = end
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val points = mutableListOf<AnalyticsFlowPoint>()
    while (!calendar.after(lastDay)) {
        val time = calendar.timeInMillis
        val key = keyFormat.format(Date(time))
        val (income, expense) = totalsByDay[key] ?: (0.0 to 0.0)
        points += AnalyticsFlowPoint(
            dateMillis = time,
            shortLabel = shortFormat.format(Date(time)),
            fullLabel = fullFormat.format(Date(time)),
            dayOfWeekLabel = weekdayFormat.format(Date(time)),
            dayOfMonthLabel = dayNumberFormat.format(Date(time)),
            income = income,
            expense = expense
        )
        calendar.add(Calendar.DAY_OF_MONTH, 1)
    }
    return points
}

/** Formats an amount with ₹ prefix, abbreviating large values: 1.2L, 3.5K, etc. */
private fun compactCurrency(amount: Double): String {
    val absAmount = if (amount < 0) -amount else amount
    return when {
        absAmount >= 10000000 -> "₹${String.format(Locale.getDefault(), "%.1f", amount / 10000000)}Cr"
        absAmount >= 100000 -> "₹${String.format(Locale.getDefault(), "%.1f", amount / 100000)}L"
        absAmount >= 1000 -> "₹${String.format(Locale.getDefault(), "%.1f", amount / 1000)}K"
        else -> "₹${String.format(Locale.getDefault(), "%.0f", amount)}"
    }
}

private fun buildAnalyticsCalendarCells(points: List<AnalyticsFlowPoint>): List<AnalyticsFlowPoint?> {
    if (points.isEmpty()) return emptyList()

    val firstDay = Calendar.getInstance().apply { timeInMillis = points.first().dateMillis }
    val leadingBlanks = (firstDay.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceAtLeast(0)
    val cells = MutableList<AnalyticsFlowPoint?>(leadingBlanks) { null }
    cells.addAll(points)
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    return cells
}

private fun buildAccountAnalytics(transactions: List<TransactionEntry>, appColors: com.example.ui.theme.AppColors): List<AccountAnalyticsSummary> {
    val palette = listOf(
        appColors.accent,
        appColors.income,
        Color(0xFFFF7043),
        Color(0xFFFFC107),
        Color(0xFF7C4DFF),
        Color(0xFF26C6DA)
    )

    val totalsByAccount = mutableMapOf<String, Pair<Double, Double>>()
    transactions.forEach { tx ->
        if (tx.type != "INCOME" && tx.type != "EXPENSE") return@forEach
        val accountName = tx.getAccountName()
        val totals = totalsByAccount[accountName] ?: (0.0 to 0.0)
        totalsByAccount[accountName] = if (tx.type == "INCOME") {
            totals.first + tx.amount to totals.second
        } else {
            totals.first to totals.second + tx.amount
        }
    }

    return totalsByAccount.entries
        .mapIndexed { index, entry ->
            val accountName = entry.key
            val (income, expense) = entry.value
            AccountAnalyticsSummary(
                accountName = accountName,
                income = income,
                expense = expense,
                // Rounded to the nearest paisa — plain "income - expense" can leave a
                // sub-cent floating point residue (e.g. -1E-13) when the two nearly
                // cancel out, which then displays as "-₹0" in red instead of "₹0".
                net = Math.round((income - expense) * 100.0) / 100.0,
                color = palette[index % palette.size]
            )
        }
        .sortedByDescending { it.income + it.expense }
}

// Sorted alphabetically by iconLabel() so the icon picker reads top-to-bottom, left-to-right
// in alphabetical order instead of an arbitrary hand-maintained order.
val suitableIconsList = listOf(
    "adjust" to Icons.Default.SwapVert,
    "awards" to Icons.Default.EmojiEvents,
    "beauty" to Icons.Default.Spa,
    "twowheeler" to Icons.Default.TwoWheeler,
    "bills" to Icons.AutoMirrored.Filled.ReceiptLong,
    "birthday" to Icons.Default.Cake,
    "book" to Icons.Default.MenuBook,
    "borrowed_money" to Icons.Default.CallReceived,
    "bus" to Icons.Default.DirectionsBus,
    "cab" to Icons.Default.LocalTaxi,
    "coffee" to Icons.Default.LocalCafe,
    "campfire" to Icons.Default.Fireplace,
    "car" to Icons.Default.DirectionsCar,
    "creditcard" to Icons.Default.CreditCard,
    "cashback" to Icons.Default.Redeem,
    "checkroom" to Icons.Default.Checkroom,
    "coupons" to Icons.Default.CardGiftcard,
    "restaurant" to Icons.Default.Restaurant,
    "dividend" to Icons.Default.Paid,
    "donation" to Icons.Default.VolunteerActivism,
    "drinks" to Icons.Default.LocalBar,
    "eco" to Icons.Default.Eco,
    "eggs" to Icons.Default.Egg,
    "education" to Icons.Default.School,
    "bolt" to Icons.Default.Bolt,
    "etf" to Icons.Default.BarChart,
    "flight" to Icons.Default.Flight,
    "flowers" to Icons.Default.LocalFlorist,
    "fruits" to Icons.Default.WaterDrop,
    "non_veg" to Icons.Default.SetMeal,
    "localgasstation" to Icons.Default.LocalGasStation,
    "entertainment" to Icons.Default.LocalPlay,
    "mutual_fund" to Icons.Default.AccountBalance,
    "furniture" to Icons.Default.Weekend,
    "gaming" to Icons.Default.SportsEsports,
    "gift" to Icons.Default.CardGiftcard,
    "grants" to Icons.Default.Handshake,
    "groceries" to Icons.Default.ShoppingCart,
    "gym" to Icons.Default.FitnessCenter,
    "healthcare" to Icons.Default.MedicalServices,
    "home" to Icons.Default.Home,
    "hotel" to Icons.Default.Hotel,
    "insurance" to Icons.Default.Security,
    "interest" to Icons.Default.ShowChart,
    "wifi" to Icons.Default.Wifi,
    "investment" to Icons.AutoMirrored.Filled.TrendingUp,
    "children" to Icons.Default.ChildCare,
    "kitchen" to Icons.Default.Kitchen,
    "laundry" to Icons.Default.LocalLaundryService,
    "lend" to Icons.Default.CallMade,
    "loan_emi" to Icons.Default.CreditScore,
    "movie" to Icons.Default.Movie,
    "music" to Icons.Default.MusicNote,
    "online_shopping" to Icons.Default.Laptop,
    "others" to Icons.Default.Category,
    "parking" to Icons.Default.LocalParking,
    "party" to Icons.Default.Celebration,
    "payments" to Icons.Default.Payments,
    "pet" to Icons.Default.Pets,
    "pharmacy" to Icons.Default.LocalPharmacy,
    "recharge" to Icons.Default.Smartphone,
    "refunds" to Icons.Default.Cached,
    "reimbursement" to Icons.Default.CurrencyExchange,
    "rental" to Icons.Default.Domain,
    "maintenance" to Icons.Default.Build,
    "rewards" to Icons.Default.MilitaryTech,
    "salary" to Icons.Default.AttachMoney,
    "sale" to Icons.Default.Storefront,
    "salon" to Icons.Default.ContentCut,
    "coins" to Icons.Default.Savings,
    "shoes" to Icons.AutoMirrored.Filled.DirectionsRun,
    "shopping" to Icons.Default.ShoppingBag,
    "social" to Icons.Default.Group,
    "sport" to Icons.Default.SportsSoccer,
    "outside_food" to Icons.Default.Fastfood,
    "tax" to Icons.Default.Percent,
    "electronics" to Icons.Default.Devices,
    "transportation" to Icons.Default.AirportShuttle,
    "icecream" to Icons.Default.Icecream,
    "upi" to Icons.Default.QrCode,
    "vacation" to Icons.Default.BeachAccess,
    "wallet" to Icons.Default.AccountBalanceWallet,
    "work" to Icons.Default.Work
)

fun iconLabel(key: String): String = when (key) {
    "restaurant" -> "Dining"
    "shopping" -> "Shopping"
    "car" -> "Car"
    "bills" -> "Bills"
    "recharge" -> "Recharge"
    "gym" -> "Gym"
    "sport" -> "Sport"
    "electronics" -> "Tech"
    "insurance" -> "Insurance"
    "social" -> "Social"
    "tax" -> "Tax"
    "transportation" -> "Transit"
    "education" -> "Education"
    "healthcare" -> "Health"
    "entertainment" -> "Fun"
    "awards" -> "Awards"
    "coupons" -> "Coupons"
    "grants" -> "Grants"
    "refunds" -> "Refunds"
    "rental" -> "Rental"
    "salary" -> "Salary"
    "sale" -> "Sale"
    "rewards" -> "Rewards"
    "coins" -> "Savings"
    "upi" -> "UPI"
    "interest" -> "Interest"
    "reimbursement" -> "Reimbursement"
    "dividend" -> "Dividend"
    "localgasstation" -> "Fuel"
    "checkroom" -> "Clothing"
    "payments" -> "Payment"
    "eco" -> "Eco"
    "eggs" -> "Eggs"
    "twowheeler" -> "Bike"
    "bolt" -> "Electric"
    "creditcard" -> "Card"
    "coffee" -> "Café"
    "flight" -> "Flight"
    "home" -> "Home"
    "kitchen" -> "Kitchen"
    "outside_food" -> "Takeout"
    "groceries" -> "Grocery"
    "cashback" -> "Cashback"
    "investment" -> "Invest"
    "mutual_fund" -> "Funds"
    "etf" -> "ETF"
    "adjust" -> "Adjust"
    "hotel" -> "Hotel"
    "movie" -> "Movie"
    "music" -> "Music"
    "gift" -> "Gift"
    "children" -> "Kids"
    "pet" -> "Pet"
    "pharmacy" -> "Pharmacy"
    "work" -> "Work"
    "online_shopping" -> "Online"
    "maintenance" -> "Repair"
    "drinks" -> "Drinks"
    "fruits" -> "Fruits"
    "non_veg" -> "Non Veg"
    "campfire" -> "Camp"
    "shoes" -> "Shoes"
    "party" -> "Party"
    "birthday" -> "Birthday"
    "vacation" -> "Vacation"
    "beauty" -> "Beauty"
    "cab" -> "Cab"
    "loan_emi" -> "Loan/EMI"
    "lend" -> "Lend"
    "borrowed_money" -> "Repayment"
    "others" -> "Others"
    "donation" -> "Donation"
    "parking" -> "Parking"
    "wifi" -> "Internet"
    "laundry" -> "Laundry"
    "salon" -> "Salon"
    "book" -> "Books"
    "bus" -> "Bus"
    "furniture" -> "Furniture"
    "icecream" -> "Treats"
    "flowers" -> "Flowers"
    "gaming" -> "Gaming"
    "wallet" -> "Wallet"
    else -> key.split("_").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }.take(9)
}

/** Default swatch color shown for each icon in the picker BEFORE the user has picked a
 * color — so the grid reads as colorful/informative from the start instead of all-gray,
 * reusing the same color its matching built-in category (if any) already uses. */
fun iconDefaultColor(key: String): Color = when (key) {
    "restaurant", "outside_food" -> Color(0xFFFF9800)
    "shopping" -> Color(0xFFE91E63)
    "car" -> Color(0xFF0288D1)
    "bills" -> Color(0xFF9C27B0)
    "recharge" -> Color(0xFF7986CB)
    "gym" -> Color(0xFF455A64)
    "sport" -> Color(0xFF8BC34A)
    "electronics" -> Color(0xFF7B1FA2)
    "insurance" -> Color(0xFFEC407A)
    "social" -> Color(0xFF26A69A)
    "tax" -> Color(0xFF795548)
    "transportation", "bus", "cab" -> Color(0xFF3949AB)
    "education", "book" -> Color(0xFF009688)
    "healthcare", "pharmacy" -> Color(0xFF00ACC1)
    "entertainment", "movie", "music", "party", "gaming" -> Color(0xFFFF5722)
    "awards", "rewards" -> Color(0xFF76FF03)
    "coupons", "gift" -> Color(0xFFE65100)
    "grants", "donation" -> Color(0xFF00E676)
    "refunds" -> Color(0xFF00B0FF)
    "rental", "furniture" -> Color(0xFF651FFF)
    "salary" -> Color(0xFF2E7D32)
    "sale" -> Color(0xFFFF9100)
    "coins" -> Color(0xFFD500F9)
    "upi", "wallet" -> Color(0xFF0EA5E9)
    "interest" -> Color(0xFF00E5FF)
    "reimbursement" -> Color(0xFFFF1744)
    "dividend" -> Color(0xFF651FFF)
    "localgasstation" -> Color(0xFFF44336)
    "checkroom" -> Color(0xFFC2185B)
    "payments" -> Color(0xFFFFA000)
    "eco", "fruits", "groceries" -> Color(0xFF4CAF50)
    "non_veg" -> Color(0xFFBF360C)
    "eggs" -> Color(0xFFFFD700)
    "twowheeler" -> Color(0xFFFF8F00)
    "bolt" -> Color(0xFFFFC107)
    "creditcard" -> Color(0xFF5D4037)
    "coffee", "drinks" -> Color(0xFF8D6E63)
    "flight", "vacation" -> Color(0xFF3949AB)
    "flowers" -> Color(0xFFE91E63)
    "home", "rent" -> Color(0xFF7E57C2)
    "kitchen", "campfire" -> Color(0xFFFF7043)
    "cashback" -> Color(0xFFFFC400)
    "investment" -> Color(0xFF1565C0)
    "mutual_fund" -> Color(0xFF00897B)
    "etf" -> Color(0xFF1976D2)
    "adjust" -> Color(0xFF64748B)
    "hotel" -> Color(0xFF3949AB)
    "children" -> Color(0xFF26A69A)
    "pet" -> Color(0xFF8D6E63)
    "work" -> Color(0xFF37474F)
    "online_shopping" -> Color(0xFF00ACC1)
    "maintenance" -> Color(0xFF6D4C41)
    "shoes" -> Color(0xFF5C6BC0)
    "birthday", "icecream" -> Color(0xFFEC407A)
    "beauty", "salon" -> Color(0xFFD50000)
    "loan_emi" -> Color(0xFF6D4C41)
    "lend" -> Color(0xFFD84315)
    "borrowed_money" -> Color(0xFF43A047)
    "parking" -> Color(0xFF546E7A)
    "wifi" -> Color(0xFF0EA5E9)
    "laundry" -> Color(0xFF3949AB)
    "others" -> Color(0xFF607D8B)
    else -> Color(0xFF607D8B)
}

val categoryColorsList = listOf(
    // ── Vivid / neon shades (shown first) ────────────────────────────────────
    "#FF1744" to Color(0xFFFF1744),  // Vivid Red
    "#F50057" to Color(0xFFF50057),  // Vivid Pink
    "#AD1457" to Color(0xFFAD1457),  // Vivid Maroon
    "#C51162" to Color(0xFFC51162),  // Vivid Fuchsia
    "#FF4081" to Color(0xFFFF4081),  // Vivid Rose
    "#D500F9" to Color(0xFFD500F9),  // Vivid Magenta
    "#E040FB" to Color(0xFFE040FB),  // Vivid Purple
    "#651FFF" to Color(0xFF651FFF),  // Vivid Indigo
    "#7C4DFF" to Color(0xFF7C4DFF),  // Vivid Violet
    "#3D5AFE" to Color(0xFF3D5AFE),  // Vivid Blue
    "#536DFE" to Color(0xFF536DFE),  // Vivid Periwinkle
    "#00E5FF" to Color(0xFF00E5FF),  // Vivid Cyan
    "#40C4FF" to Color(0xFF40C4FF),  // Vivid Sky Blue
    "#00ACC1" to Color(0xFF00ACC1),  // Vivid Turquoise
    "#1DE9B6" to Color(0xFF1DE9B6),  // Vivid Teal
    "#00E676" to Color(0xFF00E676),  // Vivid Green
    "#76FF03" to Color(0xFF76FF03),  // Vivid Lime
    "#FFD700" to Color(0xFFFFD700),  // Vivid Gold
    "#FFEA00" to Color(0xFFFFEA00),  // Vivid Yellow
    "#FFC400" to Color(0xFFFFC400),  // Vivid Amber
    "#FF9100" to Color(0xFFFF9100),  // Vivid Orange
    "#FF6E40" to Color(0xFFFF6E40),  // Vivid Coral
    "#FF3D00" to Color(0xFFFF3D00),  // Vivid Deep Orange
    "#BF360C" to Color(0xFFBF360C),  // Vivid Rust

    // ── Standard shades ───────────────────────────────────────────────────────
    "#FF9800" to Color(0xFFFF9800),  // Orange
    "#E91E63" to Color(0xFFE91E63),  // Pink
    "#0288D1" to Color(0xFF0288D1),  // Light Blue
    "#9C27B0" to Color(0xFF9C27B0),  // Purple
    "#FF5722" to Color(0xFFFF5722),  // Deep Orange
    "#4CAF50" to Color(0xFF4CAF50),  // Green
    "#009688" to Color(0xFF009688),  // Teal
    "#EC407A" to Color(0xFFEC407A),  // Pink Light
    "#00BCD4" to Color(0xFF00BCD4),  // Cyan
    "#795548" to Color(0xFF795548),  // Brown
    "#F44336" to Color(0xFFF44336),  // Red
    "#673AB7" to Color(0xFF673AB7),  // Deep Purple
    "#3F51B5" to Color(0xFF3F51B5),  // Indigo
    "#2196F3" to Color(0xFF2196F3),  // Blue
    "#00C853" to Color(0xFF00C853),  // Green Accent
    "#FFD600" to Color(0xFFFFD600),  // Yellow
    "#FF6D00" to Color(0xFFFF6D00),  // Deep Orange Accent
    "#AA00FF" to Color(0xFFAA00FF),  // Purple Accent

    // ── Grey / brown / dark shades (kept — no vibrant equivalent exists for these) ──
    "#607D8B" to Color(0xFF607D8B),  // Blue Grey
    "#455A64" to Color(0xFF455A64),  // Dark Blue Grey
    "#546E7A" to Color(0xFF546E7A),  // Slate Grey
    "#5D4037" to Color(0xFF5D4037),  // Dark Brown
    "#6D4C41" to Color(0xFF6D4C41),  // Medium Brown
    "#8D6E63" to Color(0xFF8D6E63),  // Light Brown
    "#D50000" to Color(0xFFD50000),  // Dark Red
)

// ═══════════════════════════════════════════════════════════════════════════
// SCREEN 3 — BUDGETS
// ═══════════════════════════════════════════════════════════════════════════

/**
 * Whether a menu or window the tour opens for [steps] should be open: true once one of them is the
 * current step and its screen has settled, after a short pause, so it opens after the move to that
 * screen instead of during it. It stays true while the tour moves between [steps] and turns false
 * as soon as the tour moves on.
 */
@Composable
private fun rememberTourWindowOpen(viewModel: FinanceViewModel, vararg steps: TourStep, delayMs: Long = 350L): Boolean {
    val current by viewModel.tourStep.collectAsStateWithLifecycle()
    val settledPage by viewModel.tourSettledPage.collectAsStateWithLifecycle()
    val step = current?.let { TourStep.entries.getOrNull(it) }?.takeIf { it in steps }
    val onItsScreen = step != null && settledPage == step.tab.ordinal
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(step != null, onItsScreen) {
        if (step == null) {
            open = false
        } else if (onItsScreen && !open) {
            delay(delayMs)
            open = true
        }
    }
    return open && step != null
}

/**
 * Tip for one tour step: an accent card with a caret pointing at the control it's placed in (call
 * it inside that control's layout), shown while [step] is the tour's current step and its screen
 * has settled in the pager. It sits below the control ([preferAbove]: above it) and flips to the
 * other side when there's no room. It fades and grows in [appearDelayMs] after it's composed (once
 * any menu, window or scroll the step started has finished), and fades out before Next or Skip
 * moves the tour on.
 */
@Composable
private fun TourTip(viewModel: FinanceViewModel, step: TourStep, preferAbove: Boolean = false, appearDelayMs: Long = 300L) {
    val current by viewModel.tourStep.collectAsStateWithLifecycle()
    val settledPage by viewModel.tourSettledPage.collectAsStateWithLifecycle()
    if (current != step.ordinal || settledPage != step.tab.ordinal) return
    var ready by remember { mutableStateOf(false) }
    val appear = remember { Animatable(0f) }
    val tipScope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(appearDelayMs)
        ready = true
        appear.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
    }
    if (!ready) return
    val leaveThen: (() -> Unit) -> Unit = { moveOn ->
        if (!leaving) {
            leaving = true
            tipScope.launch {
                appear.animateTo(0f, tween(durationMillis = 150))
                moveOn()
            }
        }
    }
    val c = LocalAppColors.current
    val density = LocalDensity.current
    val hostView = LocalView.current
    val text = tourText(step, viewModel.isSampleDataActive(), viewModel.isFirstDayProRunning())
    // Set where the card is placed and read while drawing: caret centre (px from the card's left
    // edge) and whether the card ended up above the control.
    var caretX by remember { mutableIntStateOf(0) }
    var above by remember { mutableStateOf(false) }
    val positionProvider = remember(density, hostView, preferAbove) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val margin = with(density) { 12.dp.roundToPx() }
                val gap = with(density) { 2.dp.roundToPx() }
                val anchor = anchorBounds.translate(panelWindowOffset(hostView))
                val anchorCenter = anchor.left + anchor.width / 2
                val x = (anchorCenter - popupContentSize.width / 2)
                    .coerceAtMost(windowSize.width - popupContentSize.width - margin)
                    .coerceAtLeast(margin)
                val fitsBelow = anchor.bottom + gap + popupContentSize.height <= windowSize.height - margin
                val fitsAbove = anchor.top - gap - popupContentSize.height >= margin
                above = if (preferAbove) fitsAbove || !fitsBelow else !fitsBelow && fitsAbove
                caretX = anchorCenter - x
                return IntOffset(x, if (above) anchor.top - gap - popupContentSize.height else anchor.bottom + gap)
            }
        }
    }
    val stepCount = TourStep.entries.size
    Popup(popupPositionProvider = positionProvider, properties = PopupProperties(focusable = false, dismissOnClickOutside = false)) {
        Column(
            modifier = Modifier
                .width(272.dp)
                .graphicsLayer {
                    alpha = appear.value
                    val scale = 0.9f + 0.1f * appear.value
                    scaleX = scale
                    scaleY = scale
                    // Grows out of the caret, toward the control it points at.
                    transformOrigin = TransformOrigin((caretX / size.width).coerceIn(0f, 1f), if (above) 1f else 0f)
                }
        ) {
            TourCaret(color = c.accent, pointsUp = true, visible = { !above }, centerX = { caretX })
            Surface(shape = RoundedCornerShape(14.dp), color = c.accent, contentColor = c.bg, shadowElevation = 8.dp) {
                Column(modifier = Modifier.padding(start = 14.dp, top = 12.dp, end = 8.dp, bottom = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(step.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("${step.ordinal + 1}/$stepCount", fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(text, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(end = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { leaveThen { viewModel.endTour() } }, colors = ButtonDefaults.textButtonColors(contentColor = c.bg)) {
                            Text("Skip tour", fontSize = 12.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { leaveThen { viewModel.advanceTour(stepCount) } },
                            colors = ButtonDefaults.textButtonColors(contentColor = c.bg)
                        ) {
                            Text(if (step.ordinal == stepCount - 1) "Done" else "Next", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            TourCaret(color = c.accent, pointsUp = false, visible = { above }, centerX = { caretX })
        }
    }
}

/** The 8dp strip above or below a tour tip holding its caret; both strips always take their space,
 *  so the card's size doesn't change when it flips, and only the one facing the control is drawn. */
@Composable
private fun TourCaret(color: Color, pointsUp: Boolean, visible: () -> Boolean, centerX: () -> Int) {
    Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
        if (!visible()) return@Canvas
        val half = 8.dp.toPx()
        val x = centerX().toFloat().coerceIn(half + 12.dp.toPx(), size.width - half - 12.dp.toPx())
        val tipY = if (pointsUp) 0f else size.height
        val baseY = if (pointsUp) size.height else 0f
        drawPath(
            Path().apply {
                moveTo(x - half, baseY)
                lineTo(x, tipY)
                lineTo(x + half, baseY)
                close()
            },
            color = color
        )
    }
}

/**
 * Where the popup panel window [view] is in (a dropdown menu's, for instance) sits relative to the
 * app window. Popups are positioned against the app window, but a control inside a menu is measured
 * in the menu's own window, so a tip pointing at it needs this shift. Zero in the app window or a
 * dialog window, which popups opened inside them are already positioned against.
 */
private fun panelWindowOffset(view: android.view.View): IntOffset {
    if (view.windowToken == null || view.windowToken == view.applicationWindowToken) return IntOffset.Zero
    val appWindow = view.context.findActivity()?.window?.decorView ?: return IntOffset.Zero
    val panel = IntArray(2).also { view.rootView.getLocationOnScreen(it) }
    val app = IntArray(2).also { appWindow.getLocationOnScreen(it) }
    return IntOffset(panel[0] - app[0], panel[1] - app[1])
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Budgets tab — manage per-category monthly limits and expected income targets.
 * Features:
 *  - Global spend vs limit progress bar
 *  - Drag-to-reorder category cards (order persisted per type/tab)
 *  - Tap budgeted category → full-screen detail popup
 *  - "Copy from last month" for unbudgeted categories
 *  - Expense / Income category tabs
 */
@Composable
fun BudgetsScreen(
    viewModel: FinanceViewModel,
    listState: LazyListState = rememberLazyListState(),
    highlightCategoryKey: String? = null,
    onHighlightConsumed: () -> Unit = {}
) {
    val c = LocalAppColors.current
    val isPaid by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
    val txs by viewModel.allTransactions.collectAsStateWithLifecycle()
    val rawMonthYear by viewModel.selectedMonthYear.collectAsStateWithLifecycle()
    val activeBudgets by viewModel.monthlyBudgets.collectAsStateWithLifecycle()
    val customCats by viewModel.allCustomCategories.collectAsStateWithLifecycle(emptyList())
    val accountsForBudget by viewModel.allAccounts.collectAsStateWithLifecycle()

    // Blinks the deep-linked budget card a few times so it's obvious which one triggered the
    // notification, then clears itself so it doesn't replay on every recomposition.
    val budgetHighlightAlpha = remember { Animatable(0f) }
    LaunchedEffect(highlightCategoryKey) {
        if (highlightCategoryKey != null) {
            listState.animateScrollToItem(0)
            repeat(3) {
                budgetHighlightAlpha.animateTo(1f, animationSpec = tween(300))
                budgetHighlightAlpha.animateTo(0f, animationSpec = tween(300))
            }
            onHighlightConsumed()
        }
    }

    // Dialog setups
    var showEditCategoryDialog by remember { mutableStateOf<DisplayCategory?>(null) }
    var showBudgetAmountDialog by remember { mutableStateOf<DisplayCategory?>(null) }
    var showCategoryMenuFor by remember { mutableStateOf<String?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showBudgetCategoryDetailFor by remember { mutableStateOf<DisplayCategory?>(null) }
    var showBudgetKebabFor by remember { mutableStateOf<String?>(null) }
    val budgetScreenCtx = LocalContext.current
    val showBudgetedOnly by viewModel.budgetShowBudgetedOnly.collectAsStateWithLifecycle()
    // The toggle is Pro-only (non-Pro users can't switch it), so its filtering must only apply
    // when it's actually usable — the saved preference alone isn't enough.
    val budgetedOnlyActive = showBudgetedOnly && isPaid
    val activeCategoryTypeTab by viewModel.budgetCategoryTab.collectAsStateWithLifecycle()
    var categoryOrderKeys by remember(activeCategoryTypeTab) { mutableStateOf<List<String>>(emptyList()) }
    var draggingItemKey by remember { mutableStateOf<String?>(null) }
    var draggingItemOffsetY by remember { mutableStateOf(0f) }

    val sdfMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val formatDisplay = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val currentMonthDate = try { sdfMonth.parse(rawMonthYear) ?: Date() } catch (e: Exception) { Date() }

    // Filter transaction for the active month
    val monthExpenses = txs.filter {
        val txMonth = sdfMonth.format(Date(it.timestamp))
        txMonth == rawMonthYear && it.type == "EXPENSE"
    }

    val baseCategories = CategoryResolver.getAll(customCats).filter {
        it.type == activeCategoryTypeTab
    }
    val budgetCategoryNames = activeBudgets.map { it.category.lowercase() }.toSet()

    // Initialize / reset order: budget-set categories first (alpha), then others (alpha).
    // Runs synchronously during composition (not a LaunchedEffect) so the very first frame
    // already has the correct order — deferring this to an effect would flash an empty/
    // stale list for one frame every time a category is added/renamed. This is safe now
    // that the underlying spurious-rename bug (which used to make a category's name drift
    // every time its color was edited, repeatedly re-triggering this block) is fixed.
    if (categoryOrderKeys.isEmpty() ||
        categoryOrderKeys.any { key -> baseCategories.none { it.name == key } } ||
        baseCategories.any { cat -> cat.name !in categoryOrderKeys }) {
        // Restore persisted order; merge new categories in alphabetical position among unbudgeted items
        val saved = viewModel.getCategoryOrder(activeCategoryTypeTab)
        val validSaved = saved.filter { key -> baseCategories.any { it.name == key } }
        val missing = baseCategories.map { it.name }.filter { it !in validSaved }
            .sortedBy { name -> baseCategories.find { it.name == name }?.displayName ?: name }
        categoryOrderKeys = if (validSaved.isNotEmpty()) {
            // Keep budgeted categories in their saved order; preserve dragged unbudgeted order too
            val budgetedKeys   = validSaved.filter { k -> budgetCategoryNames.contains(k.lowercase()) }
            val unbudgetedFromSaved = validSaved.filter { k -> !budgetCategoryNames.contains(k.lowercase()) }
            // A "missing" category (present in baseCategories but absent from validSaved —
            // e.g. because customCats emitted a stale/empty list for one frame right after a
            // tab switch) must be re-added to WHICHEVER bucket it now belongs to. Previously,
            // a missing category that already had a budget assigned was excluded from
            // `newMissing` (since it's budgeted) but was ALSO never added to `budgetedKeys`
            // (built purely from validSaved) — landing in neither bucket and disappearing
            // from the screen entirely until its budget was removed and re-added.
            val missingBudgeted = missing.filter { budgetCategoryNames.contains(it.lowercase()) }
            val newMissing = missing.filter { it !in unbudgetedFromSaved && !budgetCategoryNames.contains(it.lowercase()) }
            val unbudgetedKeys = (unbudgetedFromSaved + newMissing).distinctBy { it.lowercase() }
            (budgetedKeys + missingBudgeted).distinctBy { it.lowercase() } + unbudgetedKeys
        } else {
            val withBudget = baseCategories.filter { budgetCategoryNames.contains(it.name.lowercase()) }.sortedBy { it.displayName }
            val withoutBudget = baseCategories.filter { !budgetCategoryNames.contains(it.name.lowercase()) }.sortedBy { it.displayName }
            (withBudget + withoutBudget).map { it.name }
        }
    }

    // Keep the invariant "all budgeted keys form a contiguous block before all unbudgeted
    // keys" in sync with the CURRENT budget assignments. Without this, a category that just
    // got a budget assigned (or lost one) stays wherever it was left in the flat order list
    // — e.g. it could still be sitting deep in the unbudgeted portion from when it was first
    // merged in alphabetically — and only jumps to the Budgeted section visually (since that
    // split is recomputed fresh every time from activeBudgets), landing in a seemingly random
    // position relative to the OTHER already-budgeted categories. This preserves each
    // category's relative order within its own group — only the group boundary moves — and
    // is a no-op once already partitioned correctly, so it's safe to run every recomposition.
    if (categoryOrderKeys.isNotEmpty()) {
        val repartitioned = categoryOrderKeys.filter { budgetCategoryNames.contains(it.lowercase()) } +
            categoryOrderKeys.filter { !budgetCategoryNames.contains(it.lowercase()) }
        if (repartitioned != categoryOrderKeys) {
            categoryOrderKeys = repartitioned
        }
    }

    // Auto-save order whenever it changes
    LaunchedEffect(categoryOrderKeys, activeCategoryTypeTab) {
        if (categoryOrderKeys.isNotEmpty()) viewModel.saveCategoryOrder(activeCategoryTypeTab, categoryOrderKeys)
    }
    val lookup = baseCategories.associateBy { it.name }
    val standardCategoriesList = categoryOrderKeys.mapNotNull { lookup[it] }
    val budgetAmountDecimals by viewModel.accountAmountDecimals.collectAsStateWithLifecycle()
    val useIndianNumberFormat by viewModel.useIndianNumberFormat.collectAsStateWithLifecycle()
    val decFormat = remember(budgetAmountDecimals, useIndianNumberFormat) {
        amountDecimalFormat(budgetAmountDecimals, useIndianNumberFormat)
    }

    // Tour: its "Budgeted categories" step points at the first budgeted expense category with
    // spending this month, and its "Category details" step opens that category's details at the
    // Daily Breakdown. Both are skipped when there's no such category.
    val tourStepIndex by viewModel.tourStep.collectAsStateWithLifecycle()
    val tourBudgetCategory = if (tourStepIndex == TourStep.BUDGET_CATEGORY.ordinal || tourStepIndex == TourStep.BUDGET_DETAILS.ordinal) {
        standardCategoriesList.firstOrNull { cat ->
            cat.type == "EXPENSE" &&
                activeBudgets.any { it.category.equals(cat.name, ignoreCase = true) && it.amountLimit > 0 } &&
                monthExpenses.any { it.category.equals(cat.name, ignoreCase = true) }
        }
    } else null
    val latestTourBudgetCategory by rememberUpdatedState(tourBudgetCategory)
    val tourCategoryInView = remember { BringIntoViewRequester() }
    var detailsOpenedByTour by remember { mutableStateOf(false) }
    LaunchedEffect(tourStepIndex) {
        when (tourStepIndex) {
            TourStep.BUDGET_CATEGORY.ordinal -> {
                viewModel.setBudgetCategoryTab("EXPENSE")
                // Lets the list switch tabs and finish the tour's scroll to the top first.
                delay(400)
                if (latestTourBudgetCategory == null) viewModel.advanceTour(TourStep.entries.size, steps = 2)
                else tourCategoryInView.bringIntoView()
            }
            TourStep.BUDGET_DETAILS.ordinal -> {
                val target = latestTourBudgetCategory
                if (target == null) {
                    viewModel.advanceTour(TourStep.entries.size)
                } else {
                    // Opens a moment after the previous tip has gone (tapping the category has
                    // already opened it).
                    if (showBudgetCategoryDetailFor == null) {
                        delay(350)
                        showBudgetCategoryDetailFor = target
                    }
                    detailsOpenedByTour = true
                }
            }
            else -> if (detailsOpenedByTour) {
                showBudgetCategoryDetailFor = null
                detailsOpenedByTour = false
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("budgets_scroll_column"),
        contentPadding = if (c.isBorderless) PaddingValues(horizontal = 6.dp, vertical = 4.dp) else PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Upper Title HUD
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = c.cardBg,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, c.subtleBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { viewModel.setMonthYear(shiftMonthYear(rawMonthYear, -1)) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month", tint = c.accent, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = formatDisplay.format(currentMonthDate),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = c.text,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { viewModel.setMonthYear(shiftMonthYear(rawMonthYear, 1)) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next month", tint = c.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                    } // end period Surface

                    val budgetCtx2 = LocalContext.current
                    Box {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        FilledTonalIconButton(
                            onClick = {
                                if (isPaid) viewModel.setBudgetShowBudgetedOnly(!showBudgetedOnly)
                                else Toast.makeText(budgetCtx2, "Budgeted categories only — Pro feature", Toast.LENGTH_SHORT).show()
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (showBudgetedOnly && isPaid) c.accent.copy(alpha = 0.18f) else if (c.isBorderless) Color.Transparent else c.divider,
                                contentColor = if (showBudgetedOnly && isPaid) c.accent else c.textSecondary
                            ),
                            modifier = Modifier.size(36.dp).let { if (c.isBorderless) it.border(1.dp, c.flatBorder, CircleShape) else it }
                        ) {
                            Icon(
                                imageVector = if (showBudgetedOnly && isPaid) Icons.Default.FilterList else Icons.Default.GridView,
                                contentDescription = if (showBudgetedOnly && isPaid) "Showing budgeted only" else "Showing all spending",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        }
                        TourTip(viewModel, TourStep.BUDGETS_BUDGETED)
                    } // end Box

                    // Shrink to icon-only when EITHER the current month label itself is
                    // long enough to need the room (e.g. "September 2026", "November 2026")
                    // OR the available width is reduced (small screens) — short labels on
                    // a wide screen keep the full text button as before.
                    val monthLabelIsLong = formatDisplay.format(currentMonthDate).length > 11
                    BoxWithConstraints {
                        if (monthLabelIsLong || maxWidth < 260.dp) {
                            FilledTonalIconButton(
                                onClick = { showAddCategoryDialog = true },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = c.accent.copy(alpha = 0.12f),
                                    contentColor = c.accent
                                ),
                                modifier = Modifier.size(36.dp).testTag("add_custom_category_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Category", modifier = Modifier.size(18.dp))
                            }
                        } else {
                            Button(
                                onClick = { showAddCategoryDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = c.accent
                                ),
                                border = BorderStroke(0.5.dp, c.accent.copy(alpha = 0.55f)),
                                elevation = ButtonDefaults.buttonElevation(0.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp).testTag("add_custom_category_button")
                            ) {
                                Surface(shape = CircleShape, color = c.accent.copy(alpha = 0.18f), modifier = Modifier.size(18.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, contentDescription = "Add Category", tint = c.accent, modifier = Modifier.size(12.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Add Category", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Tab Selector for Expense vs Income Categories — same pill-segment style as the
        // Credit Cards Available/Outstanding toggle in Accounts Center.
        item {
            Surface(
                color = c.panelBg,
                shape = RoundedCornerShape(percent = 50),
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row {
                    val isExp = activeCategoryTypeTab == "EXPENSE"
                    Text(
                        "Expense Categories",
                        color = if (isExp) c.bg else c.textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(if (isExp) c.accent else Color.Transparent)
                            .clickable { viewModel.setBudgetCategoryTab("EXPENSE") }
                            .padding(vertical = 10.dp)
                            .testTag("categories_tab_expense")
                    )
                    Text(
                        "Income Categories",
                        color = if (!isExp) c.bg else c.textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(if (!isExp) c.accent else Color.Transparent)
                            .clickable { viewModel.setBudgetCategoryTab("INCOME") }
                            .padding(vertical = 10.dp)
                            .testTag("categories_tab_income")
                    )
                }
            }
        }

        // Aggregate Overarching Budget Status card
        val allCats = CategoryResolver.getAll(customCats)
        val expenseCatNames = allCats.filter { it.type == "EXPENSE" }.map { it.name.lowercase() }.toSet()
        val incomeCatNames = allCats.filter { it.type == "INCOME" }.map { it.name.lowercase() }.toSet()
        val globalBudgetLimit = activeBudgets
            .filter { expenseCatNames.contains(it.category.lowercase()) }
            .sumOf { it.amountLimit }
        val globalBudgetSpend = if (budgetedOnlyActive) {
            monthExpenses.filter { tx -> budgetCategoryNames.contains(tx.category.lowercase()) }.sumOf { it.amount }
        } else {
            monthExpenses.sumOf { it.amount }
        }

        if (activeCategoryTypeTab == "EXPENSE" && globalBudgetLimit > 0) {
            item {
                val percent = if (globalBudgetLimit > 0) (globalBudgetSpend / globalBudgetLimit * 100) else 0.0
                val progressFraction = if (globalBudgetLimit > 0) (globalBudgetSpend / globalBudgetLimit).toFloat().coerceIn(0f, 1f) else 0f
                val overBudget = globalBudgetLimit > 0 && globalBudgetSpend > globalBudgetLimit
                val accentColor = if (overBudget) c.expense else budgetProgressColor(percent, c)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    accentColor.copy(alpha = 0.18f),
                                    c.panelBg
                                )
                            )
                        )
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "MONTHLY BUDGET",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    color = c.textSecondary
                                )
                                Spacer(Modifier.height(2.dp))
                                AmountText(
                                    text = decFormat.format(globalBudgetSpend),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp,
                                    color = accentColor
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (globalBudgetLimit > 0) {
                                    Text(
                                        // Floored (not rounded) — rounding could show "100%" while
                                        // still under the limit (e.g. ₹999 of ₹1000 rounds to 100%).
                                        text = "${kotlin.math.floor(percent).toInt()}%",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp,
                                        color = accentColor
                                    )
                                }
                                AmountText(
                                    text = "of ${decFormat.format(globalBudgetLimit)}",
                                    fontSize = 12.sp,
                                    color = c.textSecondary
                                )
                            }
                        }
                        if (globalBudgetLimit > 0) {
                            Spacer(Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(c.divider)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressFraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(accentColor.copy(0.7f), accentColor)
                                            )
                                        )
                                )
                            }
                            if (overBudget) {
                                Spacer(Modifier.height(6.dp))
                                AmountText(
                                    text = "Over by ${decFormat.format(globalBudgetSpend - globalBudgetLimit)}",
                                    fontSize = 11.sp,
                                    color = c.expense,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeCategoryTypeTab == "INCOME") {
            val incomeBudgetCatNames = activeBudgets
                .filter { incomeCatNames.contains(it.category.lowercase()) }
                .map { it.category.lowercase() }.toSet()
            val incomeExpectedTotal = incomeBudgetCatNames.sumOf { catLower ->
                activeBudgets.firstOrNull { it.category.lowercase() == catLower }?.amountLimit ?: 0.0
            }
            val incomeReceivedTotal = txs.filter {
                val txMonth = sdfMonth.format(Date(it.timestamp))
                txMonth == rawMonthYear && it.type == "INCOME" &&
                    (!budgetedOnlyActive || incomeBudgetCatNames.contains(it.category.lowercase()))
            }.sumOf { it.amount }
            if (incomeExpectedTotal > 0) {
                item {
                    val incPct = if (incomeExpectedTotal > 0) (incomeReceivedTotal / incomeExpectedTotal * 100) else 0.0
                    val incFraction = if (incomeExpectedTotal > 0) (incomeReceivedTotal / incomeExpectedTotal).toFloat().coerceIn(0f, 1f) else 0f
                    val overTarget = incomeReceivedTotal >= incomeExpectedTotal
                    val incColor = if (overTarget) c.income else c.accent

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(incColor.copy(alpha = 0.18f), c.panelBg)
                                )
                            )
                            .border(1.dp, incColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "MONTHLY INCOME",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                        color = c.textSecondary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    AmountText(
                                        text = decFormat.format(incomeReceivedTotal),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 26.sp,
                                        color = incColor
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        // Floored (not rounded) — see note above.
                                        text = "${kotlin.math.floor(incPct).toInt()}%",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp,
                                        color = incColor
                                    )
                                    AmountText(
                                        text = "of ${decFormat.format(incomeExpectedTotal)}",
                                        fontSize = 12.sp,
                                        color = c.textSecondary
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(c.divider)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(incFraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(incColor.copy(0.7f), incColor)
                                            )
                                        )
                                )
                            }
                            if (overTarget) {
                                Spacer(Modifier.height(6.dp))
                                AmountText(
                                    text = "Target reached! +${decFormat.format(incomeReceivedTotal - incomeExpectedTotal)} extra",
                                    fontSize = 11.sp,
                                    color = c.income,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // List of configured or unconfigured limits
        item {
            Text(
                text = "MANAGE LIMITS",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                color = c.textSecondary
            )
        }
        val budgetedCats = standardCategoriesList.filter { cat ->
            activeBudgets.any { it.category.equals(cat.name, ignoreCase = true) }
        }
        val unbudgetedCats = standardCategoriesList.filter { cat ->
            activeBudgets.none { it.category.equals(cat.name, ignoreCase = true) }
        }
        // Not-budgeted categories aren't drag-reorderable (unlike the budgeted list above),
        // so they're shown alphabetically instead of in whatever order they happen to merge
        // in — split into built-in vs. user-created so each gets its own clearly labeled,
        // alphabetically sorted group.
        val unbudgetedStandardCats = unbudgetedCats.filter { !it.isCustom }.sortedBy { it.displayName }
        val unbudgetedCustomCats = unbudgetedCats.filter { it.isCustom }.sortedBy { it.displayName }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = if (c.isBorderless) Arrangement.spacedBy(0.dp) else Arrangement.spacedBy(8.dp)
            ) {
                if (budgetedCats.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (activeCategoryTypeTab == "EXPENSE") "BUDGETED" else "EXPECTED INCOME",
                            fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
                            color = c.accent, modifier = Modifier.padding(vertical = 4.dp)
                        )
                        if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
                    }
                }
                budgetedCats.forEachIndexed { budgetCatIdx, cat ->
                    // key() tells Compose to track this composable by cat.name (not list position).
                    // Without this, reordering resets the pointerInput coroutine, breaking multi-step drag.
                    key(cat.name) {
                    val isDragging = draggingItemKey == cat.name
                    val thresholdDp = 48.dp   // swap threshold
                    // Clamp visual offset so item never flies off screen during fast drag
                    val dragOffsetDp = with(LocalDensity.current) {
                        draggingItemOffsetY.coerceIn(-thresholdDp.toPx(), thresholdDp.toPx()).toDp()
                    }
                    // Debounce tracker to prevent overbuffering with many categories
                    val lastSwapMs = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
                    val budgetObj = activeBudgets.first { it.category.equals(cat.name, ignoreCase = true) }
                    val catSpend = if (activeCategoryTypeTab == "EXPENSE") {
                        monthExpenses.filter { it.category.equals(cat.name, ignoreCase = true) }.sumOf { it.amount }
                    } else {
                        txs.filter {
                            val txMonth = sdfMonth.format(Date(it.timestamp))
                            txMonth == rawMonthYear && it.type == "INCOME" && it.category.equals(cat.name, ignoreCase = true)
                        }.sumOf { it.amount }
                    }
                    val limit = budgetObj.amountLimit
                    val ratio = if (limit > 0) (catSpend / limit) else 0.0
                    val percent = ratio * 100
                    val progressColor = budgetProgressColor(percent, c)
                    val remaining = limit - catSpend
                    val isHighlighted = cat.name.equals(highlightCategoryKey, ignoreCase = true)
                    val isTourCategory = cat.name == tourBudgetCategory?.name
                    Surface(
                        color = if (c.isBorderless) Color.Transparent else if (isDragging) c.surfaceVariant else c.cardBg,
                        shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp),
                        border = if (isHighlighted) BorderStroke(2.dp, c.accent.copy(alpha = 0.35f + budgetHighlightAlpha.value * 0.65f))
                                 else if (c.isBorderless) null else BorderStroke(1.dp, if (isDragging) cat.color else cat.color.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isTourCategory) Modifier.bringIntoViewRequester(tourCategoryInView) else Modifier)
                            .offset(y = if (isDragging) dragOffsetDp else 0.dp)
                            .scale(if (isDragging) 1.02f else 1f)
                            .clickable {
                                val catTxs = if (activeCategoryTypeTab == "EXPENSE") { monthExpenses.filter { it.category.equals(cat.name, ignoreCase = true) } } else { txs.filter { tx -> sdfMonth.format(Date(tx.timestamp)) == rawMonthYear && tx.type == "INCOME" && tx.category.equals(cat.name, ignoreCase = true) } }
                                if (catTxs.isEmpty()) {
                                    Toast.makeText(budgetScreenCtx, "No transactions for ${cat.displayName} this period.", Toast.LENGTH_SHORT).show()
                                } else {
                                    showBudgetCategoryDetailFor = cat
                                    // Opening the category the tour points at moves the tour on to its details.
                                    if (isTourCategory && tourStepIndex == TourStep.BUDGET_CATEGORY.ordinal) viewModel.advanceTour(TourStep.entries.size)
                                }
                            }
                            .pointerInput(cat.name) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { _ -> draggingItemKey = cat.name; draggingItemOffsetY = 0f },
                                onDragEnd = {
                                    draggingItemKey = null
                                    draggingItemOffsetY = 0f
                                    viewModel.saveCategoryOrder(activeCategoryTypeTab, categoryOrderKeys)
                                },
                                onDragCancel = { draggingItemKey = null; draggingItemOffsetY = 0f },
                                onDrag = { _, dragAmount ->
                                    val currentKey = draggingItemKey ?: return@detectDragGesturesAfterLongPress
                                    draggingItemOffsetY += dragAmount.y
                                    val currentIndex = categoryOrderKeys.indexOf(currentKey)
                                    if (currentIndex == -1) return@detectDragGesturesAfterLongPress
                                    val thresholdPx = thresholdDp.toPx()
                                    // Clamp + 200ms debounce to prevent multi-skip on fast drag or with many categories
                                    draggingItemOffsetY = draggingItemOffsetY.coerceIn(-thresholdPx * 1.4f, thresholdPx * 1.4f)
                                    val now = System.currentTimeMillis()
                                    if (now - lastSwapMs.longValue < 200L) return@detectDragGesturesAfterLongPress
                                    // Swap with next when dragged down
                                    if (draggingItemOffsetY > thresholdPx && currentIndex < categoryOrderKeys.lastIndex) {
                                        val newOrder = categoryOrderKeys.toMutableList()
                                        newOrder.add(currentIndex + 1, newOrder.removeAt(currentIndex))
                                        categoryOrderKeys = newOrder
                                        draggingItemOffsetY -= thresholdPx * 2f
                                        lastSwapMs.longValue = now
                                    }
                                    // Swap with previous when dragged up
                                    else if (draggingItemOffsetY < -thresholdPx && currentIndex > 0) {
                                        val newOrder = categoryOrderKeys.toMutableList()
                                        newOrder.add(currentIndex - 1, newOrder.removeAt(currentIndex))
                                        categoryOrderKeys = newOrder
                                        draggingItemOffsetY += thresholdPx * 2f
                                        lastSwapMs.longValue = now
                                    }
                                }
                            )
                        }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = cat.color.copy(alpha = 0.15f), modifier = Modifier.size(46.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(imageVector = cat.icon, contentDescription = cat.name, tint = cat.color, modifier = Modifier.size(24.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(cat.displayName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text,
                                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("${compactCurrency(catSpend)} / ${compactCurrency(limit)}", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Box {
                                            IconButton(onClick = { showBudgetKebabFor = cat.name }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                                            }
                                            DropdownMenu(expanded = showBudgetKebabFor == cat.name, onDismissRequest = { showBudgetKebabFor = null }, containerColor = c.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                                                DropdownMenuItem(text = { Text("Edit Budget", color = c.text, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Default.Edit, null, tint = c.accent, modifier = Modifier.size(16.dp)) }, onClick = { showBudgetAmountDialog = cat; showBudgetKebabFor = null })
                                                DropdownMenuItem(text = { Text("Edit Category", color = c.text, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Default.Category, null, tint = c.accent, modifier = Modifier.size(16.dp)) }, onClick = { showEditCategoryDialog = cat; showBudgetKebabFor = null })
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (activeCategoryTypeTab != "EXPENSE" && remaining < 0) {
                                                "+${compactCurrency(-remaining)} extra"
                                            } else {
                                                "Remaining: ${compactCurrency(remaining)}"
                                            },
                                            fontSize = 11.sp,
                                            color = when {
                                                activeCategoryTypeTab != "EXPENSE" && remaining < 0 -> c.income
                                                activeCategoryTypeTab != "EXPENSE" -> c.textSecondary
                                                remaining < 0 -> c.expense
                                                else -> c.income
                                            },
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${String.format(Locale.getDefault(), "%.1f", percent)}%",
                                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = progressColor
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio.toFloat().coerceIn(0f, 1f) },
                                        color = progressColor,
                                        trackColor = c.text.copy(alpha = 0.05f),
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                        }
                        // After the list has scrolled the category into view.
                        if (isTourCategory) TourTip(viewModel, TourStep.BUDGET_CATEGORY, appearDelayMs = 600)
                    } // end Surface
                    } // end key(cat.name)
                    if (c.isBorderless && budgetCatIdx < budgetedCats.size - 1) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
                } // end budgetedCats.forEach
                if (unbudgetedStandardCats.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "NOT BUDGETED",
                            fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
                            color = c.textSecondary, modifier = Modifier.padding(vertical = 4.dp)
                        )
                        if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
                    }
                }
                unbudgetedStandardCats.forEachIndexed { budgetCatIdx, cat ->
                    val catIncome = txs.filter {
                        val txMonth = sdfMonth.format(Date(it.timestamp))
                        txMonth == rawMonthYear && it.type == "INCOME" && it.category.equals(cat.name, ignoreCase = true)
                    }.sumOf { it.amount }
                    val catExpense = monthExpenses.filter { it.category.equals(cat.name, ignoreCase = true) }.sumOf { it.amount }
                    Surface(
                        color = c.cardBg,
                        shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp),
                        border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showEditCategoryDialog = cat }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = CircleShape, color = cat.color.copy(alpha = 0.15f), modifier = Modifier.size(46.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(imageVector = cat.icon, contentDescription = cat.name, tint = cat.color, modifier = Modifier.size(24.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            if (activeCategoryTypeTab == "INCOME") {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.displayName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (catIncome > 0) {
                                        Text("${compactCurrency(catIncome)} received", fontSize = 11.sp, color = c.income, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.displayName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (catExpense > 0) {
                                        Text("${compactCurrency(catExpense)} spent", fontSize = 11.sp, color = c.expense, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = { showBudgetAmountDialog = cat },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.accent),
                                border = BorderStroke(1.dp, c.accent.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(if (activeCategoryTypeTab == "INCOME") "Set Expected" else "Set Budget", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (c.isBorderless && budgetCatIdx < unbudgetedStandardCats.size - 1) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
                }  // end unbudgetedStandardCats.forEachIndexed

                if (unbudgetedCustomCats.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "CUSTOM CATEGORIES",
                            fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
                            color = c.textSecondary, modifier = Modifier.padding(vertical = 4.dp)
                        )
                        if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
                    }
                }
                unbudgetedCustomCats.forEachIndexed { budgetCatIdx, cat ->
                    val catIncome = txs.filter {
                        val txMonth = sdfMonth.format(Date(it.timestamp))
                        txMonth == rawMonthYear && it.type == "INCOME" && it.category.equals(cat.name, ignoreCase = true)
                    }.sumOf { it.amount }
                    val catExpense = monthExpenses.filter { it.category.equals(cat.name, ignoreCase = true) }.sumOf { it.amount }
                    Surface(
                        color = c.cardBg,
                        shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp),
                        border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showEditCategoryDialog = cat }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = CircleShape, color = cat.color.copy(alpha = 0.15f), modifier = Modifier.size(46.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(imageVector = cat.icon, contentDescription = cat.name, tint = cat.color, modifier = Modifier.size(24.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            if (activeCategoryTypeTab == "INCOME") {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.displayName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (catIncome > 0) {
                                        Text("${compactCurrency(catIncome)} received", fontSize = 11.sp, color = c.income, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.displayName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (catExpense > 0) {
                                        Text("${compactCurrency(catExpense)} spent", fontSize = 11.sp, color = c.expense, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = { showBudgetAmountDialog = cat },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.accent),
                                border = BorderStroke(1.dp, c.accent.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(if (activeCategoryTypeTab == "INCOME") "Set Expected" else "Set Budget", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (c.isBorderless && budgetCatIdx < unbudgetedCustomCats.size - 1) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
                }  // end unbudgetedCustomCats.forEachIndexed

                // "Copy from last month" — shown below unbudgeted list, only for EXPENSE tab
                if (unbudgetedCats.isNotEmpty() && activeCategoryTypeTab == "EXPENSE") {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { viewModel.copyBudgetsFromPreviousMonth() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textSecondary),
                        border = BorderStroke(1.dp, c.border),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        ShrinkingSingleLineText(
                            text = "Copy last month's budgets",
                            color = c.textSecondary,
                            initialFontSize = 13f,
                            minFontSize = 9f,
                            modifier = Modifier,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Modal Sheet or Alert Dialog for writing categories budgets
    showEditCategoryDialog?.let { cat ->
        var editCatName by remember(cat) { mutableStateOf(cat.displayName) }
        var selectedIconName by remember(cat) { mutableStateOf("others") }
        var selectedColorHex by remember(cat) { mutableStateOf("#607D8B") }
        var selectedColor by remember(cat) { mutableStateOf(cat.color) }
        val checkCurrent = activeBudgets.firstOrNull { it.category.equals(cat.name, ignoreCase = true) }

        LaunchedEffect(cat) {
            editCatName = cat.displayName
            val matchedIcon = suitableIconsList.firstOrNull { it.second == cat.icon }?.first
            if (matchedIcon != null) selectedIconName = matchedIcon
            val matchedColorHex = categoryColorsList.firstOrNull { it.second.value == cat.color.value }?.first
            if (matchedColorHex != null) {
                selectedColorHex = matchedColorHex
            } else {
                selectedColorHex = String.format("#%06X", (0xFFFFFF and cat.color.value.toInt()))
            }
            selectedColor = cat.color
        }

        val editIconVec = suitableIconsList.firstOrNull { it.first == selectedIconName }?.second ?: Icons.Default.Category

        ModernDialogFrame(
            title = "Edit Category",
            icon = editIconVec,
            iconColor = selectedColor,
            onDismiss = { showEditCategoryDialog = null },
            actions = {
                OutlinedButton(
                    onClick = {
                        if (cat.isCustom) viewModel.deleteCustomCategory(cat.customId)
                        else viewModel.hideStandardCategory(cat.name, cat.type)
                        if (checkCurrent != null) viewModel.deleteBudget(checkCurrent.id)
                        showEditCategoryDialog = null
                    },
                    shape = RoundedCornerShape(percent = 50),
                    border = BorderStroke(1.dp, c.expense.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.expense),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("delete_custom_category_button")
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showEditCategoryDialog = null },
                    shape = RoundedCornerShape(percent = 50),
                    border = BorderStroke(1.dp, c.text.copy(alpha = 0.25f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textSecondary),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("cancel_category_changes_button")
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        val cleanName = editCatName.trim()
                        val oldKey = cat.name
                        if (cat.isCustom) {
                            viewModel.updateCustomCategory(
                                id = cat.customId,
                                oldName = cat.name,
                                newName = cleanName,
                                iconName = selectedIconName,
                                colorHex = selectedColorHex,
                                type = cat.type,
                                previousDisplayName = cat.displayName
                            )
                        } else {
                            viewModel.customizeStandardCategory(
                                oldName = cat.name,
                                newName = cleanName,
                                iconName = selectedIconName,
                                colorHex = selectedColorHex,
                                type = cat.type
                            )
                        }
                        // Keep renamed category at its current position in the order list
                        if (cleanName != oldKey && categoryOrderKeys.contains(oldKey)) {
                            categoryOrderKeys = categoryOrderKeys.map { if (it == oldKey) cleanName else it }
                            viewModel.saveCategoryOrder(activeCategoryTypeTab, categoryOrderKeys)
                        }
                        showEditCategoryDialog = null
                    },
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("save_category_changes_button")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            OutlinedTextField(
                value = editCatName,
                onValueChange = { editCatName = it },
                label = { Text("Category Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = c.text,
                    unfocusedTextColor = c.text,
                    focusedBorderColor = c.accent,
                    focusedLabelColor = c.accent,
                    unfocusedBorderColor = c.textTertiary,
                    unfocusedLabelColor = c.textSecondary
                ),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("edit_category_name_field")
            )

            Text("Select Icon", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Bold)
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
            ) {
                items(suitableIconsList) { (iconName, iconVec) ->
                    val isSelected = selectedIconName == iconName
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedIconName = iconName }
                            .padding(vertical = 4.dp)
                            .testTag("edit_icon_$iconName")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) selectedColor.copy(alpha = 0.25f) else iconDefaultColor(iconName).copy(alpha = 0.12f),
                            border = BorderStroke(if (isSelected) 2.dp else 0.dp, if (isSelected) selectedColor else Color.Transparent),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = iconName,
                                    tint = if (isSelected) selectedColor else iconDefaultColor(iconName),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = iconLabel(iconName),
                            fontSize = 7.sp,
                            color = if (isSelected) selectedColor else c.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Text("Select Color", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Bold)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(categoryColorsList) { (hexStr, colorObj) ->
                    val isSelected = selectedColorHex == hexStr
                    Surface(
                        shape = CircleShape,
                        color = colorObj,
                        border = BorderStroke(2.dp, if (isSelected) c.text else Color.Transparent),
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { selectedColorHex = hexStr; selectedColor = colorObj }
                            .testTag("edit_color_$hexStr")
                    ) {
                        if (isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = c.text,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    showBudgetAmountDialog?.let { cat ->
        var budgetValStr by remember(cat) { mutableStateOf("") }
        val checkCurrent = activeBudgets.firstOrNull { it.category.equals(cat.name, ignoreCase = true) }

        LaunchedEffect(cat) {
            checkCurrent?.let { budgetValStr = it.amountLimit.toInt().toString() }
        }

        AlertDialog(
            onDismissRequest = { showBudgetAmountDialog = null },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = CircleShape, color = cat.color.copy(alpha = 0.15f), modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column {
                        Text(
                            cat.displayName,
                            fontWeight = FontWeight.Bold, color = c.text, fontSize = 16.sp
                        )
                        Text(
                            if (cat.type == "INCOME") "Expected monthly income" else "Monthly budget limit",
                            fontSize = 11.sp, color = c.textSecondary
                        )
                    }
                }
            },
            text = {
                OutlinedTextField(
                    value = budgetValStr,
                    onValueChange = { budgetValStr = it },
                    label = { Text("₹ Amount", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                        focusedBorderColor = cat.color,
                        focusedLabelColor = cat.color,
                        unfocusedBorderColor = c.textTertiary,
                        unfocusedLabelColor = c.textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("edit_category_budget_field")
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (checkCurrent != null) {
                        TextButton(
                            onClick = { viewModel.deleteBudget(checkCurrent.id); showBudgetAmountDialog = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                        ) { Text("Remove", fontWeight = FontWeight.Bold) }
                    }
                    Button(
                        onClick = {
                            val limitAmt = budgetValStr.toDoubleOrNull() ?: 0.0
                            val effectiveBudgetCategory = resolveBudgetCategoryName(cat, cat.displayName)
                            if (limitAmt > 0) {
                                viewModel.saveBudget(effectiveBudgetCategory, cat.displayName, limitAmt, cat.name)
                            }
                            showBudgetAmountDialog = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cat.color, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (checkCurrent != null) "Update" else "Set", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetAmountDialog = null }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }

    // ── Budget category detail popup ─────────────────────────────────────────
    showBudgetCategoryDetailFor?.let { cat ->
        val amtFmt = remember(useIndianNumberFormat, budgetAmountDecimals) { plainAmountFormat(useIndianNumberFormat, budgetAmountDecimals) }
        val sdf = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
        val categoryTxs = remember(cat.name, rawMonthYear, activeCategoryTypeTab, txs) {
            if (activeCategoryTypeTab == "EXPENSE") {
                monthExpenses.filter { it.category.equals(cat.name, ignoreCase = true) }.sortedByDescending { it.timestamp }
            } else {
                txs.filter { tx -> sdfMonth.format(Date(tx.timestamp)) == rawMonthYear && tx.type == "INCOME" && tx.category.equals(cat.name, ignoreCase = true) }.sortedByDescending { it.timestamp }
            }
        }
        val budgetObj = activeBudgets.firstOrNull { it.category.equals(cat.name, ignoreCase = true) }
        val catSpendDetail = categoryTxs.sumOf { it.amount }
        val limitDetail = budgetObj?.amountLimit ?: 0.0
        val remaining = limitDetail - catSpendDetail
        // Amounts show the income/expense color (not the category's own color) so a
        // transaction's amount always reads as money in/out, matching every other list.
        val budgetAmtColor = if (activeCategoryTypeTab == "EXPENSE") c.expense else c.income
        // percentUsed uncapped — shows >100% when over budget
        val percentUsed = if (limitDetail > 0) (catSpendDetail / limitDetail * 100) else 0.0
        // fillFraction capped at 1f for visual bar
        val fillFraction = if (limitDetail > 0) (catSpendDetail / limitDetail).toFloat().coerceIn(0f, 1f) else 0f
        val progressColor = budgetProgressColor(percentUsed, c)
        val totalBudgetedSpend = monthExpenses.filter { tx -> activeBudgets.any { it.category.equals(tx.category, ignoreCase = true) } }.sumOf { it.amount }
        val ofTotalPct = if (totalBudgetedSpend > 0) (catSpendDetail / totalBudgetedSpend * 100) else 0.0
        // The Daily Breakdown must reflect the MONTH BEING VIEWED (rawMonthYear), not always
        // today's real date — previously this always used Calendar.getInstance() (now), so
        // viewing a past month's category detail still showed the current month's day-of-month
        // and a progress bar based on today, instead of showing that past month as fully elapsed.
        val calDetail = remember(rawMonthYear) {
            val cal = Calendar.getInstance()
            val target = try { SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(rawMonthYear) } catch (e: Exception) { null }
            if (target != null) {
                val targetCal = Calendar.getInstance().apply { time = target }
                val now = Calendar.getInstance()
                val isCurrentMonth = targetCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    targetCal.get(Calendar.MONTH) == now.get(Calendar.MONTH)
                cal.time = targetCal.time
                when {
                    isCurrentMonth -> cal.set(Calendar.DAY_OF_MONTH, now.get(Calendar.DAY_OF_MONTH))
                    targetCal.before(now) -> cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                    else -> cal.set(Calendar.DAY_OF_MONTH, 1)
                }
            }
            cal
        }
        val daysInMonth = calDetail.getActualMaximum(Calendar.DAY_OF_MONTH)
        val dayOfMonth = calDetail.get(Calendar.DAY_OF_MONTH)
        val daysRemaining = (daysInMonth - dayOfMonth).coerceAtLeast(1)
        val avgDailySpend = if (dayOfMonth > 0) catSpendDetail / dayOfMonth else 0.0
        val expectedDailyBudget = if (daysInMonth > 0) limitDetail / daysInMonth else 0.0
        val dailyAllowanceLeft = if (limitDetail > 0) (limitDetail - catSpendDetail) / daysRemaining else 0.0
        val isIncomeCategoryDetail = activeCategoryTypeTab != "EXPENSE"
        // avg/day color — EXPENSE: red if spending faster than the daily target (bad).
        // INCOME: mirrored — red if earning SLOWER than the daily target (falling behind), since
        // for a target/goal, being ahead of pace is good, not bad.
        val avgDayColor = if (isIncomeCategoryDetail) {
            when {
                avgDailySpend < expectedDailyBudget * 0.95 -> c.expense
                avgDailySpend < expectedDailyBudget * 1.1  -> Color(0xFFFFD500)
                else -> c.income
            }
        } else {
            when {
                avgDailySpend > expectedDailyBudget * 1.05 -> c.expense
                avgDailySpend > expectedDailyBudget * 0.9  -> Color(0xFFFFD500)
                else -> c.income
            }
        }
        val monthLabel = remember(rawMonthYear) {
            try { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(rawMonthYear) ?: Date()) }
            catch (_: Exception) { rawMonthYear }
        }
        // The pace note under the Daily Breakdown: when this budget runs out at the average per day so far
        // (or that it lasts the month), or when an income target is reached.
        val budgetPaceNote = run {
            val currentMonthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            var runningTotal = 0.0
            val crossedOnDay = if (limitDetail > 0) {
                categoryTxs.sortedBy { it.timestamp }
                    .firstOrNull { tx -> runningTotal += tx.amount; runningTotal >= limitDetail }
                    ?.let { tx -> Calendar.getInstance().apply { timeInMillis = tx.timestamp }.get(Calendar.DAY_OF_MONTH) }
            } else null
            val dayFormat = SimpleDateFormat("d MMM", Locale.getDefault())
            budgetPace(
                isIncome = isIncomeCategoryDetail,
                total = catSpendDetail,
                limit = limitDetail,
                day = dayOfMonth,
                daysInMonth = daysInMonth,
                isPastMonth = rawMonthYear < currentMonthKey,
                isFutureMonth = rawMonthYear > currentMonthKey,
                crossedOnDay = crossedOnDay,
                dayLabel = { d -> dayFormat.format((calDetail.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, d) }.time) },
                money = { v -> "₹${amtFmt.format(v)}" }
            )
        }
        var expandedBudgetNoteIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
        var allBudgetNotesExpanded by remember { mutableStateOf(false) }
        var budgetTxOptionsFor by remember { mutableStateOf<TransactionEntry?>(null) }
        var budgetTxForEdit by remember { mutableStateOf<TransactionEntry?>(null) }
        var budgetTxForDeleteConfirm by remember { mutableStateOf<TransactionEntry?>(null) }
        val txsWithNotes = categoryTxs.filter { userNoteFrom(it.note).isNotBlank() }
        // Group transactions by date — Today / Yesterday / full date — matching the
        // Records (Dashboard) section's grouping style instead of a flat list.
        val groupedBudgetTxs = remember(categoryTxs) {
            categoryTxs.groupBy { tx ->
                val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                val today = Calendar.getInstance()
                val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                when {
                    cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
                    cal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) && cal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
                    else -> SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(cal.time)
                }
            }
        }

        // Closing it during the tour's details step moves the tour on, like the tip's Next.
        val closeBudgetCategoryDetail = {
            showBudgetCategoryDetailFor = null
            if (tourStepIndex == TourStep.BUDGET_DETAILS.ordinal) viewModel.advanceTour(TourStep.entries.size)
        }

        Dialog(
            onDismissRequest = closeBudgetCategoryDetail,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
            Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
                Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    // ── Top bar ──────────────────────────────────────────────
                    Surface(shadowElevation = 6.dp, color = c.bg) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                Text("Category Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text)
                                Spacer(Modifier.height(1.dp))
                                Text("Period: $monthLabel", fontSize = 11.sp, color = c.textSecondary)
                            }
                            IconButton(
                                onClick = closeBudgetCategoryDetail,
                                modifier = Modifier
                                    .padding(end = 5.dp)
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.text.copy(alpha = 0.07f))
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = c.text.copy(alpha = 0.15f), thickness = 1.dp)

                    // ── Scrollable body ──────────────────────────────────────
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

                        // ── Header: icon + name + amount ─────────────────────
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Surface(shape = CircleShape, color = cat.color.copy(alpha = 0.15f), modifier = Modifier.size(56.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(cat.icon, null, tint = cat.color, modifier = Modifier.size(30.dp)) }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                                Text(cat.displayName, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                if (limitDetail > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        ShrinkingSingleLineText(
                                            text = "₹${amtFmt.format(catSpendDetail)} of ₹${amtFmt.format(limitDetail)}",
                                            color = progressColor,
                                            initialFontSize = 12f,
                                            minFontSize = 8f,
                                            modifier = Modifier.weight(1f, fill = false),
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        val overBudget = remaining < 0
                                        // For an EXPENSE budget, going over the limit is bad (red, "over").
                                        // For an INCOME target, exceeding it is good — show it as a positive
                                        // "extra" amount instead of a scary negative "Remaining: -₹250".
                                        val isIncomeCategory = activeCategoryTypeTab != "EXPENSE"
                                        val badgeColor = if (isIncomeCategory) { if (overBudget) c.income else c.textSecondary } else { if (overBudget) c.expense else c.income }
                                        Surface(color = badgeColor.copy(alpha = 0.12f), shape = RoundedCornerShape(5.dp)) {
                                            ShrinkingSingleLineText(
                                                text = when {
                                                    isIncomeCategory && overBudget -> "↑ ₹${amtFmt.format(-remaining)} extra"
                                                    isIncomeCategory -> "↓ ₹${amtFmt.format(remaining)} to target"
                                                    overBudget -> "↑ ₹${amtFmt.format(-remaining)} over"
                                                    else -> "↓ ₹${amtFmt.format(remaining)} left"
                                                },
                                                color = badgeColor,
                                                initialFontSize = 10f,
                                                minFontSize = 7f,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else {
                                    AmountText("₹${amtFmt.format(catSpendDetail)} spent", fontSize = 14.sp, color = cat.color, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (c.isBorderless) HorizontalDivider(color = c.flatDivider)

                        // ── Progress ─────────────────────────────────────────
                        if (limitDetail > 0) {
                            Surface(color = if (c.isBorderless) Color.Transparent else c.cardBg, shape = RoundedCornerShape(14.dp), border = if (!c.isBorderless) BorderStroke(1.dp, c.border) else null, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(if (c.isBorderless) PaddingValues(vertical = 8.dp) else PaddingValues(16.dp)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    // Fill bar with text inside
                                    Box(modifier = Modifier.fillMaxWidth().height(44.dp).border(1.5.dp, progressColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp))) {
                                        Box(modifier = Modifier.fillMaxSize().background(progressColor.copy(alpha = 0.07f)))
                                        Box(modifier = Modifier.fillMaxWidth(fillFraction).fillMaxHeight().background(progressColor.copy(alpha = 0.65f)))
                                        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(String.format(Locale.getDefault(), "%.1f%%", percentUsed) + " of budget", fontSize = 13.sp, color = c.text, fontWeight = FontWeight.Bold)
                                            if (totalBudgetedSpend > 0) Text(String.format(Locale.getDefault(), "%.1f%%", ofTotalPct) + " of total", fontSize = 11.sp, color = c.text.copy(alpha = 0.75f))
                                        }
                                    }
                                }
                            }
                        }
                        if (c.isBorderless && limitDetail > 0) HorizontalDivider(color = c.flatDivider)

                        // ── Daily breakdown ──────────────────────────────────
                        if (limitDetail > 0) {
                            Surface(color = if (c.isBorderless) Color.Transparent else c.cardBg, shape = RoundedCornerShape(14.dp), border = if (!c.isBorderless) BorderStroke(1.dp, c.border) else null, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(if (c.isBorderless) PaddingValues(vertical = 8.dp) else PaddingValues(16.dp)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    // Day-of-month progress — how far through the month we
                                    // are (time elapsed), distinct from the spend-vs-budget
                                    // bar above so it can't be confused with it.
                                    val monthProgressFraction = (dayOfMonth.toFloat() / daysInMonth.toFloat()).coerceIn(0f, 1f)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.CalendarToday, null, tint = c.accent, modifier = Modifier.size(14.dp))
                                            Text("Daily Breakdown (Day $dayOfMonth of $daysInMonth)", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Medium)
                                        }
                                        Text(
                                            "${String.format(Locale.getDefault(), "%.0f", monthProgressFraction * 100)}%",
                                            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3B82F6)
                                        )
                                    }
                                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.divider)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(monthProgressFraction)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(Color(0xFF3B82F6))
                                        )
                                    }
                                    HorizontalDivider(color = c.divider)
                                    // 3-column: avg spent / daily target / left per day — equal, centered
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                            AmountText("₹${amtFmt.format(avgDailySpend)}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = avgDayColor, textAlign = TextAlign.Center)
                                            Text("avg/day so far", fontSize = 10.sp, color = c.textSecondary, textAlign = TextAlign.Center)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                            AmountText("₹${amtFmt.format(expectedDailyBudget)}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3B82F6), textAlign = TextAlign.Center)
                                            Text("daily target", fontSize = 10.sp, color = c.textSecondary, textAlign = TextAlign.Center)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                            // EXPENSE: red once nothing is left, amber while what's left is
                                            // below the daily target (cutting it close), green when comfortable.
                                            // INCOME: mirrored — green once the target is already met/exceeded
                                            // (nothing more needed), amber if close, red if far behind pace.
                                            val leftPerDayColor = if (isIncomeCategoryDetail) {
                                                when {
                                                    dailyAllowanceLeft <= 0 -> c.income
                                                    dailyAllowanceLeft > expectedDailyBudget -> c.expense
                                                    else -> Color(0xFFFFA000)
                                                }
                                            } else {
                                                when {
                                                    dailyAllowanceLeft <= 0 -> c.expense
                                                    dailyAllowanceLeft < expectedDailyBudget -> Color(0xFFFFA000)
                                                    else -> c.income
                                                }
                                            }
                                            val leftPerDayValue = if (isIncomeCategoryDetail && dailyAllowanceLeft < 0) -dailyAllowanceLeft else dailyAllowanceLeft.coerceAtLeast(0.0)
                                            AmountText("₹${amtFmt.format(leftPerDayValue)}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = leftPerDayColor, textAlign = TextAlign.Center)
                                            Text(
                                                text = if (isIncomeCategoryDetail) {
                                                    if (dailyAllowanceLeft <= 0) "extra/day" else "needed/day"
                                                } else {
                                                    if (dailyAllowanceLeft < 0) "over budget" else "left/day"
                                                },
                                                fontSize = 10.sp, color = c.textSecondary, textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                TourTip(viewModel, TourStep.BUDGET_DETAILS)
                            }
                        }
                        // ── Pace forecast ─────────────────────────────────────
                        budgetPaceNote?.let { pace ->
                            val paceColor = if (pace.warning) Color(0xFFFFA000) else c.income
                            Surface(
                                color = paceColor.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(14.dp),
                                border = if (c.isBorderless) null else BorderStroke(1.dp, paceColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        if (pace.warning) Icons.Default.Warning else Icons.Default.CheckCircle,
                                        contentDescription = if (pace.warning) "Warning" else null,
                                        tint = paceColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(pace.message, fontSize = 12.sp, color = c.text, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        if (c.isBorderless && limitDetail > 0) HorizontalDivider(color = c.flatDivider)

                        // ── Transactions ─────────────────────────────────────
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${categoryTxs.size} transactions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.text)
                            if (txsWithNotes.isNotEmpty()) {
                                val allExpanded = allBudgetNotesExpanded
                                IconButton(onClick = { allBudgetNotesExpanded = !allBudgetNotesExpanded; if (!allBudgetNotesExpanded) expandedBudgetNoteIds = emptySet() }, modifier = Modifier.size(32.dp)) {
                                    Icon(if (allExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore, contentDescription = if (allExpanded) "Hide notes" else "Show notes", tint = if (allExpanded) c.accent else c.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        groupedBudgetTxs.forEach { (dateLabel, dayTxs) ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            dateLabel.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.2.sp, color = c.textSecondary
                                        )
                                        AmountText(
                                            "₹${amtFmt.format(dayTxs.sumOf { it.amount })}",
                                            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = budgetAmtColor
                                        )
                                    }
                                    if (c.isBorderless) HorizontalDivider(color = c.flatDividerBold, thickness = if (c.isDark) 1.dp else 1.5.dp)
                                }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(if (c.isBorderless) 0.dp else 2.dp),
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                dayTxs.forEachIndexed { idx, tx ->
                            val hasNote = userNoteFrom(tx.note).isNotBlank()
                            val isNoteExpanded = allBudgetNotesExpanded || tx.id in expandedBudgetNoteIds
                            if (c.isBorderless && idx > 0) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
                            Surface(
                                color = if (c.isBorderless) Color.Transparent else if (isNoteExpanded && hasNote) c.accent.copy(alpha = 0.06f) else c.divider,
                                shape = RoundedCornerShape(if (c.isBorderless) 0.dp else 10.dp),
                                border = if (!c.isBorderless && isNoteExpanded && hasNote) BorderStroke(1.dp, c.accent.copy(alpha = 0.3f)) else null,
                                modifier = Modifier.fillMaxWidth().clickable { budgetTxOptionsFor = tx }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(tx.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                if (hasNote) Icon(
                                                    Icons.Default.Notes, contentDescription = "Has note",
                                                    tint = if (isNoteExpanded) c.accent else c.textTertiary,
                                                    modifier = Modifier.size(12.dp).clickable {
                                                        expandedBudgetNoteIds = if (tx.id in expandedBudgetNoteIds) expandedBudgetNoteIds - tx.id else expandedBudgetNoteIds + tx.id
                                                    }
                                                )
                                            }
                                            val bAccName = tx.getAccountName()
                                            val bAccObj = accountsForBudget.find { it.name == bAccName }
                                            val bAccType = bAccObj?.type ?: when {
                                                bAccName.contains("card", ignoreCase = true) || bAccName.contains("credit", ignoreCase = true) -> "CREDIT_CARD"
                                                bAccName.contains("cash", ignoreCase = true) -> "CASH"
                                                bAccName.contains("wallet", ignoreCase = true) -> "WALLET"
                                                else -> "BANK"
                                            }
                                            val bAccColor = when (bAccType) { "CASH" -> c.income; "CREDIT_CARD" -> c.expense; "WALLET" -> Color(0xFFFF9800); else -> Color(0xFF3B82F6) }
                                            Surface(color = bAccColor.copy(0.12f), shape = RoundedCornerShape(4.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                                    WalletIconGlyph(iconKey = bAccObj?.iconName, fallback = walletIconFor(bAccName, bAccType, bAccObj?.iconName), tint = bAccColor, size = 10.dp)
                                                    Text(bAccName, fontSize = 9.sp, color = bAccColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            AmountText("₹${amtFmt.format(tx.amount)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = budgetAmtColor)
                                            Text(sdf.format(Date(tx.timestamp)).substringAfter(", "), fontSize = 10.sp, color = c.textSecondary)
                                        }
                                    }
                                    if (isNoteExpanded && hasNote) {
                                        val userNote = userNoteFrom(tx.note)
                                        Spacer(Modifier.height(6.dp))
                                        HorizontalDivider(color = c.accent.copy(alpha = 0.2f))
                                        Spacer(Modifier.height(4.dp))
                                        Text(userNote, fontSize = 11.sp, color = c.text.copy(alpha = 0.85f), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                    }
                                }
                            }
                        }
                                }
                            }
                        }
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }

        budgetTxOptionsFor?.let { optTx ->
            TransactionOptionsPopup(
                tx = optTx,
                customCategories = customCats,
                amountFormat = amtFmt,
                onDismiss = { budgetTxOptionsFor = null },
                onDuplicate = { viewModel.duplicateTransaction(optTx) },
                onEdit = { budgetTxForEdit = optTx },
                onDelete = { budgetTxForDeleteConfirm = optTx }
            )
        }
        budgetTxForDeleteConfirm?.let { delTx ->
            AlertDialog(
                onDismissRequest = { budgetTxForDeleteConfirm = null },
                title = { Text("Delete Transaction", color = c.text) },
                text = { Text("Are you absolutely sure you want to delete this recorded transaction?", color = c.text.copy(alpha = 0.7f)) },
                confirmButton = {
                    TextButton(
                        onClick = { viewModel.deleteTransaction(delTx.id); budgetTxForDeleteConfirm = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                    ) { Text("Delete", fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { budgetTxForDeleteConfirm = null }) { Text("Cancel", color = c.text) } },
                modifier = Modifier.dialogOutline(c),
                containerColor = c.dialogBg
            )
        }
        budgetTxForEdit?.let { editTx ->
            var showBudgetEditDeleteConfirm by remember { mutableStateOf(false) }
            if (showBudgetEditDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showBudgetEditDeleteConfirm = false },
                    title = { Text("Delete Transaction", color = c.text) },
                    text = { Text("Are you absolutely sure you want to delete this recorded transaction?", color = c.text.copy(alpha = 0.7f)) },
                    confirmButton = {
                        TextButton(
                            onClick = { viewModel.deleteTransaction(editTx.id); budgetTxForEdit = null; showBudgetEditDeleteConfirm = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = c.expense)
                        ) { Text("Delete", fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = { TextButton(onClick = { showBudgetEditDeleteConfirm = false }) { Text("Cancel", color = c.text) } },
                    modifier = Modifier.dialogOutline(c),
                    containerColor = c.dialogBg
                )
            } else {
                EditTransactionDialog(
                    tx = editTx,
                    viewModel = viewModel,
                    onDismiss = { budgetTxForEdit = null },
                    onDelete = { showBudgetEditDeleteConfirm = true },
                    onConfirm = { updated, applyToAll -> viewModel.updateTransaction(updated, applyToAll); budgetTxForEdit = null }
                )
            }
        }
    }

    if (showAddCategoryDialog) {
        var newCatName by remember { mutableStateOf("") }
        var selectedIconName by remember { mutableStateOf("restaurant") }
        var selectedColorHex by remember { mutableStateOf("#FF9800") }
        var selectedColor by remember { mutableStateOf(Color(0xFFFF9800)) }
        var selectedType by remember { mutableStateOf("EXPENSE") }
        var initialBudgetAmt by remember { mutableStateOf("") }
        val addCatIconVec = suitableIconsList.firstOrNull { it.first == selectedIconName }?.second ?: Icons.Default.Category

        ModernDialogFrame(
            title = "Add New Category",
            icon = addCatIconVec,
            iconColor = selectedColor,
            onDismiss = { showAddCategoryDialog = false },
            actions = {
                OutlinedButton(
                    onClick = { showAddCategoryDialog = false },
                    shape = RoundedCornerShape(percent = 50),
                    border = BorderStroke(1.dp, c.text.copy(alpha = 0.2f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("add_category_cancel_button")
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        val cleanName = newCatName.trim()
                        if (cleanName.isNotEmpty()) {
                            viewModel.addCustomCategory(cleanName, selectedIconName, selectedColorHex, selectedType)
                            val budgetLimit = initialBudgetAmt.toDoubleOrNull() ?: 0.0
                            if (selectedType == "EXPENSE" && budgetLimit > 0) {
                                viewModel.saveBudget(cleanName, cleanName, budgetLimit)
                            }
                            showAddCategoryDialog = false
                        } else {
                            viewModel.showToast("Enter a category name")
                        }
                    },
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("add_category_confirm_button")
                ) {
                    Text("Add Category", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            OutlinedTextField(
                value = newCatName,
                onValueChange = { newCatName = it },
                label = { Text("Category Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = c.text,
                    unfocusedTextColor = c.text,
                    focusedBorderColor = c.accent,
                    focusedLabelColor = c.accent,
                    unfocusedBorderColor = c.textTertiary,
                    unfocusedLabelColor = c.textSecondary
                ),
                modifier = Modifier.fillMaxWidth().testTag("add_category_name_field")
            )

            Text("Category Type", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.text.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                    .padding(4.dp)
            ) {
                val isExp = selectedType == "EXPENSE"
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isExp) c.expense else Color.Transparent)
                        .clickable { selectedType = "EXPENSE" }
                        .padding(8.dp)
                        .testTag("type_selector_expense"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Expense", color = if (isExp) c.text else c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (!isExp) c.income else Color.Transparent)
                        .clickable { selectedType = "INCOME" }
                        .padding(8.dp)
                        .testTag("type_selector_income"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Income", color = if (!isExp) c.text else c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (selectedType == "EXPENSE") {
                OutlinedTextField(
                    value = initialBudgetAmt,
                    onValueChange = { initialBudgetAmt = it },
                    label = { Text("Monthly Budget Limit (₹, Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                        focusedBorderColor = c.accent,
                        focusedLabelColor = c.accent,
                        unfocusedBorderColor = c.textTertiary,
                        unfocusedLabelColor = c.textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("add_category_budget_field")
                )
            }

            Text("Select Icon", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Bold)
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
            ) {
                items(suitableIconsList) { (iconName, iconVec) ->
                    val isSelected = selectedIconName == iconName
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selectedIconName = iconName
                                val defColor = iconDefaultColor(iconName)
                                selectedColor = defColor
                                selectedColorHex = String.format("#%06X", defColor.toArgb() and 0xFFFFFF)
                            }
                            .padding(vertical = 4.dp)
                            .testTag("add_icon_$iconName")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) selectedColor.copy(alpha = 0.25f) else iconDefaultColor(iconName).copy(alpha = 0.12f),
                            border = BorderStroke(if (isSelected) 2.dp else 0.dp, if (isSelected) selectedColor else Color.Transparent),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = iconName,
                                    tint = if (isSelected) selectedColor else iconDefaultColor(iconName),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = iconLabel(iconName),
                            fontSize = 7.sp,
                            color = if (isSelected) selectedColor else c.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Text("Select Color", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Bold)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(categoryColorsList) { (hexStr, colorObj) ->
                    val isSelected = selectedColorHex == hexStr
                    Surface(
                        shape = CircleShape,
                        color = colorObj,
                        border = BorderStroke(2.dp, if (isSelected) c.text else Color.Transparent),
                        modifier = Modifier
                            .size(36.dp)
                            .clickable {
                                selectedColorHex = hexStr
                                selectedColor = colorObj
                            }
                            .testTag("add_color_$hexStr")
                    ) {
                        if (isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = c.text,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// SCREEN 4 — ACCOUNTS
// ═══════════════════════════════════════════════════════════════════════════

/** Accounts tab — view and manage named wallets (Bank, Cash, Credit Card, Digital Wallet).
 * Shows combined net-worth balance, per-wallet balances, and optional running balance.
 * Supports inter-wallet fund transfers. Credit card accounts show available limit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(viewModel: FinanceViewModel, listState: LazyListState = rememberLazyListState(), isCurrentTab: Boolean = true) {
    val c = LocalAppColors.current
    val txs by viewModel.allTransactions.collectAsStateWithLifecycle()
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val carryOverPreviousAmount by viewModel.carryOverPreviousAmount.collectAsStateWithLifecycle()
    val showTotal by viewModel.showTotal.collectAsStateWithLifecycle()
    val blockedSmsAccountIds by viewModel.blockedSmsAccountIds.collectAsStateWithLifecycle()
    val blockedAccountNames by viewModel.blockedAccountNames.collectAsStateWithLifecycle()
    val hiddenAccountIds by viewModel.hiddenAccountIds.collectAsStateWithLifecycle()
    val smsBlocklistPatterns by viewModel.smsBlocklistPatterns.collectAsStateWithLifecycle()
    val accountAmountDecimals by viewModel.accountAmountDecimals.collectAsStateWithLifecycle()
    val useIndianNumberFormat by viewModel.useIndianNumberFormat.collectAsStateWithLifecycle()
    val walletsBalances = computeWalletBalances(txs, accounts, carryOverPreviousAmount)

    var showTransferDialog by remember { mutableStateOf(false) }
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var selectedAccountForEdit by remember { mutableStateOf<Account?>(null) }
    var showAccountCenterSettings by remember { mutableStateOf(false) }
    // The tour opens Account Settings for its SMS blocklist step (a moment after this screen has
    // settled, keeping it open while the tip shows) and closes it again afterwards.
    val tourStepIndex by viewModel.tourStep.collectAsStateWithLifecycle()
    val settingsTourStep = tourStepIndex == TourStep.SMS_BLOCKLIST.ordinal
    val settingsTourOpen = rememberTourWindowOpen(viewModel, TourStep.SMS_BLOCKLIST)
    var settingsOpenedByTour by remember { mutableStateOf(false) }
    LaunchedEffect(settingsTourOpen) {
        if (settingsTourOpen) showAccountCenterSettings = true else if (settingsOpenedByTour) showAccountCenterSettings = false
        settingsOpenedByTour = settingsTourOpen
    }
    var showAllAccountsInfo by remember { mutableStateOf(false) }
    // true = "Available" credit view, false = "Outstanding" — shared by the top summary box
    // and every Credit Card row so they always agree with the segmented toggle. Persisted so
    // it survives navigating away/back and app restarts.
    val ccViewMode by viewModel.ccAvailableViewMode.collectAsStateWithLifecycle()
    // Account id whose "linked cards" info popup is open (shared credit limit badge tap).
    var showSharedLimitInfoFor by remember { mutableStateOf<String?>(null) }

    val decFormat = remember(accountAmountDecimals, useIndianNumberFormat) {
        amountDecimalFormat(accountAmountDecimals, useIndianNumberFormat)
    }

    val activeAccounts = accounts.filter { !hiddenAccountIds.contains(it.id) }

    val bankAccounts = activeAccounts.filter { it.type == "BANK" || it.type == "DEBIT_CARD" }
    val creditCardAccounts = activeAccounts.filter { it.type == "CREDIT_CARD" }
    val walletAccounts = activeAccounts.filter { it.type == "WALLET" }
    val cashAccounts = activeAccounts.filter { it.type == "CASH" }

    // Cards without a credit limit can't show Available credit properly, so nudge the user to
    // set one: once per app launch, and only while this tab is really on screen (the pager also
    // composes it as a neighbouring page). A shared-limit card is covered when any card in its
    // group has the limit (see ccAvailableAmt).
    val ccGroupLimits = creditCardAccounts.groupBy { it.sharedLimitGroupId ?: it.id }.mapValues { (_, cards) -> cards.maxOf { it.creditLimit } }
    val cardsWithoutLimit = creditCardAccounts.filter { (ccGroupLimits[it.sharedLimitGroupId ?: it.id] ?: 0.0) <= 0.0 }
    var showCreditLimitPrompt by remember { mutableStateOf(false) }
    LaunchedEffect(isCurrentTab, cardsWithoutLimit.isNotEmpty()) {
        if (isCurrentTab && cardsWithoutLimit.isNotEmpty() && !viewModel.creditLimitPromptShown) {
            viewModel.creditLimitPromptShown = true
            showCreditLimitPrompt = true
        }
    }
    if (showCreditLimitPrompt && cardsWithoutLimit.isNotEmpty()) {
        val names = cardsWithoutLimit.map { it.name }
        val namesText = if (names.size == 1) names[0] else names.dropLast(1).joinToString(", ") + " and " + names.last()
        AlertDialog(
            onDismissRequest = { showCreditLimitPrompt = false },
            title = { Text(if (names.size == 1) "Set a credit limit" else "Set credit limits", fontWeight = FontWeight.Bold, color = c.text) },
            text = {
                Text(
                    if (names.size == 1) {
                        "$namesText doesn't have a credit limit yet. Set one so Available credit is shown correctly."
                    } else {
                        "$namesText don't have a credit limit yet. Set them so Available credit is shown correctly."
                    },
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreditLimitPrompt = false
                        selectedAccountForEdit = cardsWithoutLimit.first()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Set now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showCreditLimitPrompt = false },
                    colors = ButtonDefaults.buttonColors(containerColor = c.text.copy(alpha = 0.10f), contentColor = c.text),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Later", fontWeight = FontWeight.Bold)
                }
            },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg,
            // No tonal elevation, so the dark theme doesn't tint the window blue (as in ModernDialogFrame).
            tonalElevation = 0.dp
        )
    }

    // Single source of truth: the SAME `walletsBalances` figure Edit Account shows as
    // "Current Balance" (a negative balance = amount owed). Previously this tried to trust the
    // separately-tracked `acc.availableLimit`/`acc.creditLimit` fields directly, which drifted
    // out of sync with reality — stuck at their 0.0 default for never-synced/restored cards, or
    // double-counted across linked cards that each mirror the bank's own shared-pool figure —
    // producing an Available of 0 and an Outstanding equal to the full Credit Limit. Deriving
    // "used" from the real computed balance instead is immune to both problems. "Used" is how
    // much of a single card's own limit its tracked activity has consumed — the building block
    // for both the plain and shared-limit (pooled across linked cards) available totals below.
    // NOT clamped to 0 — a card paid MORE than it owed has a genuinely negative "used" (a credit
    // balance), which must flow through so Available correctly shows MORE than the plain limit
    // and Outstanding can be shown as "+₹X" instead of silently clamping it away to ₹0.00.
    fun ccUsedAmt(acc: Account) = -(walletsBalances[acc.name] ?: acc.balance)

    // Cards sharing a `sharedLimitGroupId` pool ONE combined credit limit — their individually
    // tracked "used" amounts are summed against the shared (not per-card) limit.
    fun ccGroupMembers(acc: Account): List<Account> =
        acc.sharedLimitGroupId?.let { gid -> creditCardAccounts.filter { it.sharedLimitGroupId == gid } } ?: listOf(acc)

    fun ccAvailableAmt(acc: Account): Double {
        val members = ccGroupMembers(acc)
        val groupLimit = members.maxOf { it.creditLimit }
        if (groupLimit <= 0) return (walletsBalances[acc.name] ?: acc.balance).coerceAtLeast(0.0)
        return (groupLimit - members.sumOf { ccUsedAmt(it) }).coerceAtLeast(0.0)
    }
    // Outstanding is NOT pooled, even for linked cards — each card's "used" amount reflects
    // only its own transactions, while the shared limit only affects how much is Available.
    // Can be negative (a credit balance) — the UI shows that case as "+₹X" in green.
    fun ccOutstandingAmt(acc: Account): Double = ccUsedAmt(acc)

    val totalAvailableBalance = (bankAccounts + walletAccounts + cashAccounts).sumOf { walletsBalances[it.name] ?: 0.0 }
    // Available is pooled per shared-limit group (counted once); Outstanding is a plain sum of
    // each card's own usage since it's never pooled.
    val distinctCcGroups = creditCardAccounts.groupBy { it.sharedLimitGroupId ?: it.id }.values
    val totalAvailableCredit = distinctCcGroups.sumOf { group -> ccAvailableAmt(group.first()) }
    val totalOutstandingCredit = creditCardAccounts.sumOf { ccOutstandingAmt(it) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("accounts_scroll_column"),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Upper balance HUD
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "ALL ACCOUNTS",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        color = c.accent
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "How is this calculated?",
                        tint = c.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(13.dp)
                            .clickable { showAllAccountsInfo = true }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showAccountCenterSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Account Settings", tint = c.text)
                        TourTip(viewModel, TourStep.ACCOUNT_SETTINGS)
                    }
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        OutlinedButton(
                            onClick = { showAddAccountDialog = true },
                            shape = RoundedCornerShape(percent = 50),
                            border = BorderStroke(1.dp, c.border),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = c.cardBg, contentColor = c.text),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Icon", tint = c.accent, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add account", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (showAccountCenterSettings) {
                AccountCenterSettingsDialog(
                    viewModel = viewModel,
                    accounts = accounts,
                    hiddenAccountIds = hiddenAccountIds,
                    accountAmountDecimals = accountAmountDecimals,
                    useIndianNumberFormat = useIndianNumberFormat,
                    walletsBalances = walletsBalances,
                    smsBlocklistPatterns = smsBlocklistPatterns,
                    blockedSmsAccountIds = blockedSmsAccountIds,
                    blockedAccountNames = blockedAccountNames,
                    onDismiss = { if (!settingsTourStep) showAccountCenterSettings = false }
                )
            }
            if (showAllAccountsInfo) {
                AlertDialog(
                    onDismissRequest = { showAllAccountsInfo = false },
                    title = { Text("All Accounts Balance", fontWeight = FontWeight.Bold, color = c.text) },
                    text = {
                        Text(
                            "Shows the combined balance across all your visible accounts.\n\n" +
                            "Each account's balance is computed from its full transaction history, anchored by any manual balance snapshots you've set.\n\n" +
                            "Credit Card accounts contribute their outstanding debt (Credit Limit − Available Limit) instead of a plain transaction balance — so your total net worth correctly decreases by the amount you owe.",
                            color = c.text, fontSize = 13.sp
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { showAllAccountsInfo = false }) {
                            Text("Got it", color = c.accent, fontWeight = FontWeight.Bold)
                        }
                    },
                    modifier = Modifier.dialogOutline(c),
                    containerColor = c.dialogBg
                )
            }
        }

        // Net Wealth Overview Card — now just the two big headline boxes, since the
        // "ALL ACCOUNTS" label moved up into the page header above.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = c.panelBg,
                        shape = RoundedCornerShape(18.dp),
                        border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                            Text("Available Balance", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(6.dp))
                            val balanceFormatted = if (showTotal) decFormat.format(totalAvailableBalance) else "₹ ••••"
                            AmountText(
                                text = balanceFormatted,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = headlineAmountFontSize(balanceFormatted),
                                color = if (totalAvailableBalance >= 0) c.income else c.expense,
                                maxLines = 2
                            )
                        }
                    }
                    Surface(
                        color = c.panelBg,
                        shape = RoundedCornerShape(18.dp),
                        border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                            Text(
                                if (ccViewMode) "Available Credit" else "Outstanding",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (ccViewMode) c.accent else c.expense,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            val isTotalCreditBalance = !ccViewMode && totalOutstandingCredit < -0.009
                            val creditFormatted = if (showTotal) {
                                val amt = if (ccViewMode) totalAvailableCredit else totalOutstandingCredit
                                val formatted = decFormat.format(kotlin.math.abs(amt))
                                // Outstanding is shown in red — prefix a minus sign to match this
                                // app's usual "red = negative" convention instead of a plain positive number.
                                // A net credit balance (cards overpaid more than they owe) instead
                                // shows as "+₹X" in green.
                                when {
                                    isTotalCreditBalance -> "+$formatted"
                                    !ccViewMode && amt > 0.009 -> "-$formatted"
                                    else -> formatted
                                }
                            } else "₹ ••••"
                            Text(
                                text = creditFormatted,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = headlineAmountFontSize(creditFormatted),
                                color = if (ccViewMode || isTotalCreditBalance) c.income else c.expense,
                                maxLines = 2
                            )
                        }
                    }
                }
                // Combined view: spending power when Available is selected (Balance + Credit),
                // or net worth after debt when Outstanding is selected (Balance − Outstanding).
                val combinedTotal = totalAvailableBalance + if (ccViewMode) totalAvailableCredit else -totalOutstandingCredit
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Combined:", fontSize = 11.sp, color = c.textSecondary, maxLines = 1)
                    Spacer(Modifier.width(4.dp))
                    AmountText(
                        text = if (showTotal) decFormat.format(combinedTotal) else "₹ ••••",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (combinedTotal >= 0) c.income else c.expense,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Actions: inter-wallet transfer setup
        item {
            if (c.isBorderless) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 1.dp else 1.5.dp)
            Button(
                onClick = { showTransferDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.cardBg,
                    contentColor = c.text
                ),
                border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                enabled = activeAccounts.size >= 2
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Transfer icon")
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (activeAccounts.size >= 2) "Transfer Funds Between Accounts" else "Add at least 2 wallets to transfer funds",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        if (activeAccounts.isEmpty()) {
            item {
                Surface(
                    color = c.panelBg,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, c.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "No wallets",
                            tint = c.textTertiary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "No wallets added yet",
                            color = c.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Add a wallet to track real balances. No default balances are created automatically.",
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            // Grouped the same way as the reference layout: Bank Accounts / Credit Cards
            // (with an Available ↔ Outstanding toggle) / Wallets / Cash — instead of one
            // flat list — each shown only when it has at least one visible account.
            val accountGroups = listOf(
                Triple("Bank Accounts", Icons.Default.AccountBalance, bankAccounts),
                Triple("Credit Cards", Icons.Default.CreditCard, creditCardAccounts),
                Triple("Wallets", Icons.Default.AccountBalanceWallet, walletAccounts),
                Triple("Cash", Icons.Default.Payments, cashAccounts)
            )
            accountGroups.forEach { (groupLabel, groupIcon, groupAccounts) ->
                if (groupAccounts.isNotEmpty()) {
                    val groupColor = when (groupLabel) {
                        "Bank Accounts" -> c.accent
                        "Credit Cards" -> c.expense
                        "Wallets" -> Color(0xFFFF9800)
                        else -> c.income
                    }
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(groupIcon, contentDescription = null, tint = groupColor, modifier = Modifier.size(16.dp))
                                    Text(groupLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.text)
                                }
                                if (groupLabel == "Credit Cards") {
                                    Surface(
                                        color = c.panelBg,
                                        shape = RoundedCornerShape(percent = 50),
                                        border = BorderStroke(1.dp, c.border)
                                    ) {
                                        Row {
                                            Text(
                                                "Available",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (ccViewMode) c.bg else c.textSecondary,
                                                modifier = Modifier
                                                    .background(if (ccViewMode) c.accent else Color.Transparent, RoundedCornerShape(percent = 50))
                                                    .clickable { viewModel.setCcAvailableViewMode(true) }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                            Text(
                                                "Outstanding",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (!ccViewMode) c.bg else c.textSecondary,
                                                modifier = Modifier
                                                    .background(if (!ccViewMode) c.accent else Color.Transparent, RoundedCornerShape(percent = 50))
                                                    .clickable { viewModel.setCcAvailableViewMode(false) }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            // One combined card per group — individual rows separated by a
                            // thin divider instead of a separate bordered box per account.
                            Surface(
                                color = c.cardBg,
                                shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
                                border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    groupAccounts.forEachIndexed { accIdx, acc ->
                                        val bal = walletsBalances[acc.name] ?: 0.0
                                        val smsTrackingBlocked = blockedSmsAccountIds.contains(acc.id)
                                        val color = when(acc.type) {
                                            "CASH" -> c.income
                                            "BANK" -> c.accent
                                            "CREDIT_CARD" -> c.expense
                                            "DEBIT_CARD" -> Color(0xFF0EA5E9)
                                            "WALLET" -> Color(0xFFFF9800)
                                            else -> Color(0xFF94A3B8)
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedAccountForEdit = acc }
                                                .padding(18.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            WalletIconGlyph(
                                                iconKey = acc.iconName,
                                                fallback = walletIconFor(acc.name, acc.type, acc.iconName),
                                                tint = color,
                                                size = 24.dp
                                            )

                                            Spacer(modifier = Modifier.width(14.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        acc.name,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp,
                                                        color = c.text,
                                                        maxLines = 2,
                                                        // `fill = false` so a long name wraps to a
                                                        // second line within its own space instead
                                                        // of pushing the "S" badge out of the row.
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (acc.type == "CREDIT_CARD" && acc.sharedLimitGroupId != null) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = c.accent.copy(alpha = 0.15f),
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .clickable { showSharedLimitInfoFor = acc.id }
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Text(
                                                                    "S",
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = c.accent,
                                                                    style = LocalTextStyle.current.copy(
                                                                        fontSize = 9.sp,
                                                                        lineHeight = 9.sp,
                                                                        textAlign = TextAlign.Center,
                                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                                        lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both)
                                                                    )
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                if (smsTrackingBlocked) {
                                                    Text(
                                                        text = "SMS auto-tracking blocked",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFFB923C)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))

                                            if (acc.type == "CREDIT_CARD") {
                                                // Follows the same Available ↔ Outstanding toggle
                                                // as the top summary box and the section header.
                                                val displayAmt = if (ccViewMode) ccAvailableAmt(acc) else ccOutstandingAmt(acc)
                                                // Outstanding can go negative when the card was paid
                                                // MORE than it owed (a credit balance) — show that as
                                                // "+₹X" in green instead of clamping it away to ₹0.00.
                                                val isCreditBalance = !ccViewMode && displayAmt < -0.009
                                                val displayFormatted = decFormat.format(kotlin.math.abs(displayAmt))
                                                AmountText(
                                                    // Outstanding debt is shown in red — prefix a minus
                                                    // sign to match "red = negative" elsewhere.
                                                    when {
                                                        isCreditBalance -> "+$displayFormatted"
                                                        !ccViewMode && displayAmt > 0.009 -> "-$displayFormatted"
                                                        else -> displayFormatted
                                                    },
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 16.sp,
                                                    color = if (ccViewMode || isCreditBalance) c.income else c.expense
                                                )
                                            } else {
                                                // Snap near-zero floating-point residue (e.g. -0.004
                                                // from repeated delta adjustments) to exactly 0 —
                                                // otherwise it displays as "-₹0.00" in red.
                                                val balSnapped = if (kotlin.math.abs(bal) < 0.01) 0.0 else bal
                                                AmountText(
                                                    decFormat.format(balSnapped),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 16.sp,
                                                    color = if (balSnapped >= 0) c.income else c.expense
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                                        }
                                        if (accIdx < groupAccounts.size - 1) HorizontalDivider(color = c.flatDivider)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Shared Credit Limit info popup — tapped via the small "S" badge next to a linked card's name.
    showSharedLimitInfoFor?.let { infoAccId ->
        val infoAcc = activeAccounts.find { it.id == infoAccId }
        if (infoAcc != null) {
            val linkedNames = creditCardAccounts
                .filter { it.sharedLimitGroupId == infoAcc.sharedLimitGroupId && it.id != infoAcc.id }
                .joinToString { it.name }
            AlertDialog(
                onDismissRequest = { showSharedLimitInfoFor = null },
                title = { Text("Shared Credit Limit", fontWeight = FontWeight.Bold, color = c.text) },
                text = {
                    Text(
                        "\"${infoAcc.name}\" shares one combined credit limit with: $linkedNames.\n\n" +
                        "Available credit is pooled across these cards, while each card's own Outstanding is based only on its own transactions.",
                        color = c.text, fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showSharedLimitInfoFor = null }) {
                        Text("Got it", color = c.accent, fontWeight = FontWeight.Bold)
                    }
                },
                modifier = Modifier.dialogOutline(c),
                containerColor = c.dialogBg
            )
        } else {
            LaunchedEffect(infoAccId) { showSharedLimitInfoFor = null }
        }
    }

    // Modal sheet: transfer funds popup
    if (showTransferDialog) {
        var trAmount by remember { mutableStateOf("") }
        var sourceWall by remember { mutableStateOf(activeAccounts.first().name) }
        var destWall by remember { mutableStateOf(activeAccounts.getOrNull(1)?.name ?: activeAccounts.first().name) }
        var trTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }

        val supportWallets = activeAccounts.map { it.name }

        AdaptiveEditorDialog(
            title = "Transfer Funds",
            onDismiss = { showTransferDialog = false },
            content = {
                    Text("Move funds between your accounts. Creates a single Transfer entry.", fontSize = 11.sp, color = c.textSecondary)

                    OutlinedTextField(
                        value = trAmount,
                        onValueChange = { trAmount = it },
                        label = { Text("Transfer Amount (₹)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.text, focusedBorderColor = c.accent, focusedLabelColor = c.accent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    TransactionDateTimePicker(
                        selectedTimestamp = trTimestamp,
                        onTimestampChange = { trTimestamp = it }
                    )

                    // Source Select Dropdown
                    Column {
                        Text("FROM SOURCE WALLET", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(supportWallets.size) { i ->
                                val w = supportWallets[i]
                                val sel = sourceWall == w
                                Box(
                                    modifier = Modifier
                                        .background(if (sel) c.accent.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(8.dp))
                                        .border(1.dp, if (sel) c.accent else c.text.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                        .clickable { sourceWall = w }
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = w,
                                        fontSize = 11.sp,
                                        color = if (sel) c.accent else c.text,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }

                    // Dest Select Dropdown
                    Column {
                        Text("TO DESTINATION WALLET", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(supportWallets.size) { i ->
                                val w = supportWallets[i]
                                val sel = destWall == w
                                Box(
                                    modifier = Modifier
                                        .background(if (sel) c.accent.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(8.dp))
                                        .border(1.dp, if (sel) c.accent else c.text.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                        .clickable { destWall = w }
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = w,
                                        fontSize = 11.sp,
                                        color = if (sel) c.accent else c.text,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
            },
            actions = {
                Column {
                    Button(
                        onClick = {
                            val dVal = trAmount.toDoubleOrNull() ?: 0.0
                            if (dVal > 0.0 && sourceWall != destWall) {
                                // Single TRANSFER entry with [Acc: SOURCE][To: DEST] note
                                viewModel.addTransaction(
                                    title = "Transfer",
                                    amount = dVal,
                                    categoryName = "TRANSFER",
                                    type = "TRANSFER",
                                    note = "[Acc: $sourceWall][To: $destWall]",
                                    timestamp = trTimestamp
                                )
                            }
                            showTransferDialog = false
                        },
                        enabled = trAmount.toDoubleOrNull()?.let { it > 0.0 } == true && sourceWall != destWall,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg)
                    ) {
                        Text("Execute Transfer", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showTransferDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.divider),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textSecondary)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }

    // Dialog: Add Custom Account Dialog — same AdaptiveEditorDialog frame as Edit Account.
    if (showAddAccountDialog) {
        var nameInput by remember { mutableStateOf("") }
        var baseBalanceInput by remember { mutableStateOf("") }
        var typeInput by remember { mutableStateOf("BANK") }
        var openingBalanceTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
        var iconInput by remember { mutableStateOf<String?>(null) }

        val types = listOf("CASH", "BANK", "CREDIT_CARD", "DEBIT_CARD", "WALLET")

        AdaptiveEditorDialog(
            title = "Add Account",
            onDismiss = { showAddAccountDialog = false },
            content = {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Account Name (e.g. SBI Bank)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.text, focusedBorderColor = c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = baseBalanceInput,
                        onValueChange = { baseBalanceInput = it },
                        label = { Text("Initial Ledger Balance (₹)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text("e.g. 25000", color = c.text.copy(0.4f)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.text, focusedBorderColor = c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )

                    TransactionDateTimePicker(
                        selectedTimestamp = openingBalanceTimestamp,
                        onTimestampChange = { openingBalanceTimestamp = it },
                        label = "Opening Balance Date & Time"
                    )

                    Column {
                        Text("ACCOUNT CATEGORY / TYPE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            types.forEach { t ->
                                val sel = typeInput == t
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(if (sel) c.accent.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(8.dp))
                                        .border(1.dp, if (sel) c.accent else c.text.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                        .clickable { typeInput = t }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(t.replace("_", " "), fontSize = 9.sp, color = if (sel) c.accent else c.text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    Column {
                        Text("ICON (OPTIONAL)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(walletIconOptions) { (key, icon, label) ->
                                val sel = iconInput == key
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { iconInput = if (sel) null else key }
                                        .padding(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (sel) c.accent.copy(alpha = 0.2f) else c.text.copy(alpha = 0.05f),
                                        border = if (sel) BorderStroke(1.5.dp, c.accent) else null,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            WalletIconGlyph(iconKey = key, fallback = icon, tint = if (sel) c.accent else (walletIconIntrinsicColor(key) ?: c.text.copy(alpha = 0.7f)), size = 20.dp)
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(label, fontSize = 8.sp, color = if (sel) c.accent else c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
            },
            actions = {
                Column {
                    // Add Account — primary, full width, matching Edit Account's
                    // "Save Changes" button style/position.
                    Button(
                        onClick = {
                            val initBal = baseBalanceInput.toDoubleOrNull() ?: 0.0
                            viewModel.addAccount(
                                name = nameInput,
                                balance = initBal,
                                type = typeInput,
                                lastFour = nameInput.filter { it.isDigit() }.takeLast(4).ifBlank { null },
                                openingBalanceTimestamp = openingBalanceTimestamp,
                                iconName = iconInput
                            )
                            showAddAccountDialog = false
                        },
                        enabled = nameInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg)
                    ) {
                        Text("Add Account", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showAddAccountDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.divider),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textSecondary)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }

    // Dialog: Adjust / Edit / Delete Account Dialog
    selectedAccountForEdit?.let { acc ->
        val computedBal = walletsBalances[acc.name] ?: acc.balance
        var editName by remember(acc) { mutableStateOf(acc.name) }
        var editBalanceInput by remember(acc) { mutableStateOf(String.format("%.2f", computedBal)) }
        var editType by remember(acc) { mutableStateOf(acc.type) }
        var editCreditLimit by remember(acc) { mutableStateOf(if (acc.creditLimit > 0) acc.creditLimit.toString() else "") }
        // Single source of truth: Credit Limit + computed balance (same formula as the account
        // card list) — not the separately-tracked `acc.availableLimit` field, which could drift
        // out of sync (e.g. it isn't touched when a transaction is marked Duplicate). Editable so
        // the user can still correct it directly for a one-off manual override.
        val initialAvailableLimitText = remember(acc) {
            if (acc.creditLimit > 0) String.format(Locale.getDefault(), "%.2f", (acc.creditLimit + computedBal).coerceAtLeast(0.0))
            else ""
        }
        var editAvailableLimit by remember(acc) { mutableStateOf(initialAvailableLimitText) }
        var editIconName by remember(acc) { mutableStateOf(acc.iconName) }
        // Effective date/time for the balance adjustment below — defaults to now, but the
        // user can backdate it (e.g. to correctly anchor a past period's starting balance).
        var editBalanceTimestamp by remember(acc) { mutableStateOf(System.currentTimeMillis()) }

        val types = listOf("CASH", "BANK", "CREDIT_CARD", "DEBIT_CARD", "WALLET")

        AdaptiveEditorDialog(
            title = "Edit Account",
            onDismiss = { selectedAccountForEdit = null },
            content = {
                    Surface(
                        color = c.accent.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.accent.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Current Balance", fontSize = 12.sp, color = c.textSecondary)
                            Text(
                                text = "₹${String.format("%.2f", computedBal)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.accent
                            )
                        }
                    }

                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Account Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.text, focusedBorderColor = c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editBalanceInput,
                        onValueChange = { editBalanceInput = it },
                        label = { Text("Set New Balance (₹)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text("e.g. 25000", color = c.text.copy(0.4f)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.text, focusedBorderColor = c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )

                    run {
                        val editBalCtx = LocalContext.current
                        val editBalPickerCtx = remember(c.isDark, editBalCtx) {
                            android.view.ContextThemeWrapper(editBalCtx, if (c.isDark) android.R.style.Theme_Material_Dialog else android.R.style.Theme_Material_Light_Dialog)
                        }
                        val editBalDateLabel = remember(editBalanceTimestamp) { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(editBalanceTimestamp)) }
                        val editBalTimeLabel = remember(editBalanceTimestamp) { SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(editBalanceTimestamp)) }
                        Column {
                            Text("BALANCE ADJUSTMENT DATE & TIME", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cal = Calendar.getInstance().apply { timeInMillis = editBalanceTimestamp }
                                        DatePickerDialog(editBalPickerCtx, { _, y, m, d ->
                                            val u = Calendar.getInstance().apply { timeInMillis = editBalanceTimestamp; set(y, m, d) }
                                            editBalanceTimestamp = u.timeInMillis
                                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, c.accent.copy(0.5f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text)
                                ) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp), tint = c.accent)
                                    Spacer(Modifier.width(6.dp))
                                    Text(editBalDateLabel, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cal = Calendar.getInstance().apply { timeInMillis = editBalanceTimestamp }
                                        TimePickerDialog(editBalPickerCtx, { _, h, min ->
                                            val u = Calendar.getInstance().apply {
                                                timeInMillis = editBalanceTimestamp
                                                set(Calendar.HOUR_OF_DAY, h)
                                                set(Calendar.MINUTE, min)
                                                // Zero seconds/millis too — otherwise picking "12:00 AM" to mark
                                                // the exact start of a period can still land a few seconds after
                                                // midnight (leftover from the initial "now" timestamp), missing
                                                // the period-start boundary check used for Starting Balance.
                                                set(Calendar.SECOND, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            editBalanceTimestamp = u.timeInMillis
                                        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, c.accent.copy(0.5f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text)
                                ) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp), tint = c.accent)
                                    Spacer(Modifier.width(6.dp))
                                    Text(editBalTimeLabel, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("Only applies if the balance above is changed", fontSize = 10.sp, color = c.textTertiary)
                        }
                    }

                    if (editType == "CREDIT_CARD") {
                        OutlinedTextField(
                            value = editCreditLimit,
                            onValueChange = { editCreditLimit = it },
                            label = { Text("Credit Limit (₹)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.text, focusedBorderColor = c.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editAvailableLimit,
                            onValueChange = { editAvailableLimit = it },
                            label = { Text("Available Limit (₹)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            placeholder = { Text("Auto: Credit Limit − used balance", color = c.text.copy(0.4f), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.text, focusedBorderColor = c.accent),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // ── Shared Credit Limit — link cards (e.g. a primary + add-on) that
                        // draw from one combined limit, so spending on either reduces the same
                        // pooled "Available" shown on both.
                        Column {
                            Text("SHARED CREDIT LIMIT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            if (acc.sharedLimitGroupId != null) {
                                val linkedNames = creditCardAccounts
                                    .filter { it.sharedLimitGroupId == acc.sharedLimitGroupId && it.id != acc.id }
                                    .joinToString { it.name }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.surface)
                                        .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Linked with $linkedNames", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Shares one combined credit limit", fontSize = 10.sp, color = c.textSecondary)
                                    }
                                    TextButton(onClick = { viewModel.updateAccount(acc.copy(sharedLimitGroupId = null), previousAccount = acc) }) {
                                        Text("Unlink", color = c.expense, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                val linkCandidates = creditCardAccounts.filter { it.id != acc.id }
                                if (linkCandidates.isEmpty()) {
                                    Text("Add another credit card to link a shared limit", fontSize = 11.sp, color = c.textTertiary)
                                } else {
                                    Text("Tap another card to pool one combined limit together", fontSize = 11.sp, color = c.textTertiary)
                                    Spacer(Modifier.height(6.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(linkCandidates) { other ->
                                            Box(
                                                modifier = Modifier
                                                    .background(c.surface, RoundedCornerShape(8.dp))
                                                    .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        val groupId = other.sharedLimitGroupId ?: java.util.UUID.randomUUID().toString()
                                                        val myLimit = editCreditLimit.toDoubleOrNull() ?: acc.creditLimit
                                                        val sharedLimit = if (myLimit > 0) myLimit else other.creditLimit
                                                        // Shift each card's OWN Available Limit by
                                                        // however much the shared limit differs from
                                                        // what it had before, so its real
                                                        // outstanding debt stays accurate.
                                                        val myDelta = sharedLimit - acc.creditLimit
                                                        val otherDelta = sharedLimit - other.creditLimit
                                                        viewModel.updateAccount(
                                                            acc.copy(
                                                                sharedLimitGroupId = groupId,
                                                                creditLimit = if (sharedLimit > 0) sharedLimit else acc.creditLimit,
                                                                availableLimit = if (sharedLimit > 0) (acc.availableLimit + myDelta).coerceAtLeast(0.0) else acc.availableLimit
                                                            ),
                                                            previousAccount = acc
                                                        )
                                                        viewModel.updateAccount(
                                                            other.copy(
                                                                sharedLimitGroupId = groupId,
                                                                creditLimit = if (sharedLimit > 0) sharedLimit else other.creditLimit,
                                                                availableLimit = if (sharedLimit > 0) (other.availableLimit + otherDelta).coerceAtLeast(0.0) else other.availableLimit
                                                            ),
                                                            previousAccount = other
                                                        )
                                                        selectedAccountForEdit = null
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Text(other.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Column {
                        Text("ACCOUNT CATEGORY / TYPE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            types.forEach { t ->
                                val sel = editType == t
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(if (sel) c.accent.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(8.dp))
                                        .border(1.dp, if (sel) c.accent else c.text.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                        .clickable { editType = t }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(t.replace("_", " "), fontSize = 9.sp, color = if (sel) c.accent else c.text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    Column {
                        Text("ICON (OPTIONAL)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(walletIconOptions) { (key, icon, label) ->
                                val sel = editIconName == key
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { editIconName = if (sel) null else key }
                                        .padding(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (sel) c.accent.copy(alpha = 0.2f) else c.text.copy(alpha = 0.05f),
                                        border = if (sel) BorderStroke(1.5.dp, c.accent) else null,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            WalletIconGlyph(iconKey = key, fallback = icon, tint = if (sel) c.accent else (walletIconIntrinsicColor(key) ?: c.text.copy(alpha = 0.7f)), size = 20.dp)
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(label, fontSize = 8.sp, color = if (sel) c.accent else c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
            },
            actions = {
                Column {
                    // Save Changes — primary, full width
                        Button(
                            onClick = {
                                val targetBal = editBalanceInput.toDoubleOrNull() ?: computedBal
                                val oldName = acc.name
                                if (Math.abs(targetBal - computedBal) >= 0.01) {
                                    viewModel.adjustAccountBalance(oldName, computedBal, targetBal, editBalanceTimestamp)
                                }
                                val newCreditLimit = editCreditLimit.toDoubleOrNull() ?: acc.creditLimit
                                // Only trust the typed Available Limit text if the user actually
                                // changed it from its prefilled value; otherwise shift it by the
                                // same delta as the Credit Limit change so the real outstanding
                                // debt doesn't silently go stale when only the limit is edited
                                // (this previously left linked cards with a mismatched Available
                                // after their Credit Limit was bumped to match the group).
                                val newAvailableLimit = if (editAvailableLimit.trim() != initialAvailableLimitText.trim()) {
                                    editAvailableLimit.toDoubleOrNull()
                                        ?: (if (newCreditLimit > 0) (newCreditLimit + targetBal).coerceIn(0.0, newCreditLimit) else acc.availableLimit)
                                } else {
                                    (acc.availableLimit + (newCreditLimit - acc.creditLimit)).coerceAtLeast(0.0)
                                }
                                val updatedAcc = acc.copy(
                                    name = editName,
                                    type = editType,
                                    lastFour = editName.filter { it.isDigit() }.takeLast(4).ifBlank { null },
                                    creditLimit = newCreditLimit,
                                    availableLimit = newAvailableLimit,
                                    iconName = editIconName
                                )
                                val metadataChanged = updatedAcc.name != acc.name ||
                                    updatedAcc.type != acc.type ||
                                    updatedAcc.lastFour != acc.lastFour ||
                                    updatedAcc.creditLimit != acc.creditLimit ||
                                    updatedAcc.availableLimit != acc.availableLimit ||
                                    updatedAcc.iconName != acc.iconName
                                if (metadataChanged) viewModel.updateAccount(updatedAcc, previousAccount = acc)
                                // Cards sharing a limit always stay on the SAME Credit Limit —
                                // propagate a change here to every other linked card too, shifting
                                // EACH member's own Available Limit by the same delta so their
                                // real outstanding debt doesn't go stale (only the shared limit
                                // itself changed, not how much any individual card has used).
                                val limitDelta = newCreditLimit - acc.creditLimit
                                if (acc.sharedLimitGroupId != null && limitDelta != 0.0) {
                                    creditCardAccounts
                                        .filter { it.sharedLimitGroupId == acc.sharedLimitGroupId && it.id != acc.id }
                                        .forEach { member ->
                                            viewModel.updateAccount(
                                                member.copy(creditLimit = newCreditLimit, availableLimit = (member.availableLimit + limitDelta).coerceAtLeast(0.0)),
                                                previousAccount = member
                                            )
                                        }
                                }
                                if (oldName != editName) viewModel.renameAccountTransactions(oldName, editName)
                                selectedAccountForEdit = null
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg)
                        ) {
                            Spacer(Modifier.width(8.dp))
                            Text("Save Changes", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        // Delete + Cancel in one row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.deleteAccount(acc.id)
                                    selectedAccountForEdit = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.expense.copy(0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.expense)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { selectedAccountForEdit = null },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.divider),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textSecondary)
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }
                        }
                }
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// SCREEN 5 — SMS SCAN HUB
// ═══════════════════════════════════════════════════════════════════════════

/** Positions of the SMS Scan list's cards that the tour scrolls to (keep in step with the list below). */
private const val SMS_SCAN_SCANNER_ITEM = 0
private const val SMS_SCAN_MERCHANT_RULES_ITEM = 2

/** Payment-like SMS the import left out, with the reason, so the user can import or ignore each one. */
@Composable
private fun SkippedSmsCard(viewModel: FinanceViewModel, entries: List<com.example.utils.SkippedSmsEntry>) {
    val c = LocalAppColors.current
    var expanded by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf<com.example.utils.SkippedSmsEntry?>(null) }
    val dateFormat = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    Card(
        colors = CardDefaults.cardColors(containerColor = c.cardBg),
        border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Skipped SMS (${entries.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text)
            Text("These look like payments but weren't imported. They stay on this phone.", fontSize = 11.sp, color = c.textSecondary)
            entries.take(if (expanded) entries.size else 3).forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(color = c.divider)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${entry.sender} · ${dateFormat.format(Date(entry.timestamp))}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.text)
                    Text(entry.body, fontSize = 12.sp, color = c.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("Reason: ${entry.reason}", fontSize = 11.sp, color = c.textTertiary)
                    Row {
                        TextButton(onClick = { importing = entry }) { Text("Import", color = c.accent, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = { viewModel.ignoreSkippedSms(entry) }) { Text("Ignore", color = c.textSecondary) }
                    }
                }
            }
            if (entries.size > 3) {
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show fewer" else "Show all ${entries.size}", color = c.accent) }
            }
        }
    }
    importing?.let { entry -> SkippedSmsImportDialog(viewModel, entry, onDismiss = { importing = null }) }
}

/** Shows what a skipped SMS would record and asks which account it belongs to. */
@Composable
private fun SkippedSmsImportDialog(viewModel: FinanceViewModel, entry: com.example.utils.SkippedSmsEntry, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val decimals by viewModel.accountAmountDecimals.collectAsStateWithLifecycle()
    val indianFormat by viewModel.useIndianNumberFormat.collectAsStateWithLifecycle()
    val decFormat = remember(decimals, indianFormat) { amountDecimalFormat(decimals, indianFormat) }
    val parsed = remember(entry) { viewModel.previewSkippedSms(entry) }
    // Preselected only when the SMS itself names the account.
    var account by remember(entry, accounts) {
        mutableStateOf(parsed?.accountRef?.let { ref -> accounts.singleOrNull { it.lastFour == ref } }?.name)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogOutline(c),
        containerColor = c.dialogBg,
        title = { Text("Import this SMS?", fontWeight = FontWeight.Bold, color = c.text) },
        text = {
            Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (parsed == null) {
                    Text("No amount was found in this SMS, so it can't be imported.", fontSize = 13.sp, color = c.textSecondary)
                } else {
                    val isIncome = parsed.type == "INCOME"
                    Text(parsed.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                    AmountText(
                        (if (isIncome) "+" else "-") + decFormat.format(parsed.amount),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = if (isIncome) c.income else c.expense
                    )
                    Text("Which account is it for?", fontSize = 12.sp, color = c.textSecondary)
                    accounts.forEach { option ->
                        val selected = option.name == account
                        Text(
                            option.name,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) c.bg else c.text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) c.accent else c.text.copy(alpha = 0.06f))
                                .clickable { account = option.name }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed != null && account != null,
                onClick = { account?.let { viewModel.importSkippedSms(entry, it) }; onDismiss() }
            ) { Text("Import", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textSecondary) } }
    )
}

/** SMS Scan tab — 100% on-device SMS parser for auto-tracking transactions.
 * Never uploads data; reads only verified bank/fintech SMS formats (-S/-T suffix).
 * Features:
 *  - Configurable scan range (1–3 months)
 *  - Custom inclusion/exclusion keyword rules
 *  - Manual SMS paste & analyze
 *  - Merchant → Category mapping rules (Pro)
 *  - Balance sync toggle
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoScanHubScreen(
    viewModel: FinanceViewModel,
    listState: LazyListState = rememberLazyListState(),
    autoRequestSmsPermission: Boolean = false,
    onAutoRequestConsumed: () -> Unit = {}
) {
    val c = LocalAppColors.current
    val isPaid by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSmsPermissionSettingsPrompt by remember { mutableStateOf(false) }
    var manualSmsSender by remember { mutableStateOf("") }
    var manualSmsBody by remember { mutableStateOf("") }
    var customPatternInput by remember { mutableStateOf("") }
    val forcePatternOptions = listOf(
        "debited", "credited", "spent", "paid", "received", "sent",
        "deducted", "withdrawn", "deposited", "charged", "refund", "transfer",
        "upi", "card", "wallet"
    )
    val suggestedForcePatterns = remember(manualSmsBody) {
        val lowerBody = manualSmsBody.lowercase()
        forcePatternOptions.filter { lowerBody.contains(it) }
    }
    // Default: only strict transactional verbs. "refund", "transfer", "upi", "card" and "wallet" are opt-in
    // (too broad on their own; a wallet SMS is only imported by these rules when a picked key matches it).
    val defaultSelectedPatterns = setOf("debited", "credited", "spent", "paid", "received", "sent", "deducted", "withdrawn", "deposited", "charged")
    var selectedForcePatterns by remember { mutableStateOf(defaultSelectedPatterns) }
    var customPatterns by remember { mutableStateOf(emptyList<String>()) }
    // 1 = this month only, 2 = last + this month, 3 = last 3 months (calendar start-of-month boundaries)
    val smsScanMonthsBack by viewModel.smsScanMonthsBack.collectAsStateWithLifecycle()
    val isSmsParsing by viewModel.isSmsParsing.collectAsStateWithLifecycle()
    val isWalletPfScanning by viewModel.isWalletPfScanning.collectAsStateWithLifecycle()
    val skippedSms by viewModel.skippedSms.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.loadSkippedSms() }
    var hasReadSmsPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED)
    }
    var hasReceiveSmsPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED)
    }
    val hasSmsPermissions = hasReadSmsPermission && hasReceiveSmsPermission
    // The first-run permission request (after the consent screen) hands over to the guided tour
    // on Records once it's answered; if denied, after the "SMS Permission Needed" prompt closes.
    var firstRunPermissionAsked by remember { mutableStateOf(false) }
    var startTourAfterPrompt by remember { mutableStateOf(false) }
    val requestSmsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasReadSmsPermission = result[Manifest.permission.READ_SMS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        hasReceiveSmsPermission = result[Manifest.permission.RECEIVE_SMS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        if (hasReadSmsPermission) {
            Toast.makeText(context, "SMS access enabled. Tap \"Scan Inbox\" to import messages.", Toast.LENGTH_LONG).show()
            if (firstRunPermissionAsked) viewModel.startTourIfPending()
        } else {
            // Denied (or the system silently no-op'd, e.g. a restricted-settings block on
            // sideloaded apps) — offer a direct path to the app's Settings page instead of
            // just a Toast the user can't act on.
            showSmsPermissionSettingsPrompt = true
            startTourAfterPrompt = firstRunPermissionAsked
        }
        firstRunPermissionAsked = false
    }
    // Wrapping the actual .launch() call: some devices/OS versions throw synchronously here
    // (e.g. a restricted-settings block, or a transient Activity/window state issue) instead
    // of just returning a denial through the normal callback — previously unguarded, that
    // crashed the whole app the instant this button was tapped.
    fun safeRequestSmsPermission(
        permissions: Array<String> = arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
    ) {
        try {
            requestSmsLauncher.launch(permissions)
        } catch (e: Throwable) {
            Toast.makeText(context, "Couldn't open the permission dialog: ${e.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
            if (firstRunPermissionAsked) {
                firstRunPermissionAsked = false
                viewModel.startTourIfPending()
            }
        }
    }
    // Auto-launch the SMS permission request once, right after the user agrees to the
    // first-run consent screen — so they land here already mid-flow instead of having to
    // find and tap "Enable Auto-Import" themselves. The notification permission (Android 13+)
    // is asked in the same request, so the two dialogs follow each other.
    LaunchedEffect(autoRequestSmsPermission) {
        if (autoRequestSmsPermission) {
            val missing = buildList {
                if (!hasSmsPermissions) {
                    add(Manifest.permission.READ_SMS)
                    add(Manifest.permission.RECEIVE_SMS)
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (missing.isNotEmpty()) {
                firstRunPermissionAsked = true
                safeRequestSmsPermission(missing.toTypedArray())
            } else {
                viewModel.startTourIfPending()
            }
            onAutoRequestConsumed()
        }
    }
    fun closePermissionPrompt() {
        showSmsPermissionSettingsPrompt = false
        if (startTourAfterPrompt) {
            startTourAfterPrompt = false
            viewModel.startTourIfPending()
        }
    }
    if (showSmsPermissionSettingsPrompt) {
        AlertDialog(
            onDismissRequest = { closePermissionPrompt() },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg,
            title = { Text("SMS Permission Needed", fontWeight = FontWeight.Bold, color = c.text) },
            text = {
                Text(
                    "AutoLedger needs SMS access to automatically track your transactions.\n\n" +
                    "If no permission prompt appeared, or you already denied it, open App Settings \u2192 Permissions and allow SMS manually.\n\n" +
                    "On some phones, apps installed outside the Play Store also need \"Allow restricted settings\" turned on first \u2014 tap the \u22ee menu on the App Info screen to find it.",
                    color = c.textSecondary, fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        closePermissionPrompt()
                        val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = android.net.Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg)
                ) { Text("Open Settings", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { closePermissionPrompt() }) { Text("Not now", color = c.textSecondary) }
            }
        )
    }
    val merchantRules by viewModel.merchantCategoryRules.collectAsStateWithLifecycle()
    val customCatsForMerchant by viewModel.allCustomCategories.collectAsStateWithLifecycle()
    // Build via CategoryResolver.getAll so custom overrides of standard categories appear only
    // once (with the correct display name), not as both a standard entry AND a custom entry.
    // Expense categories first, then income ones — a rule can target either; an income rule only
    // ever re-categorizes incoming money (see applyMerchantRulesToCategory).
    val allMerchantCategoryOptions = remember(customCatsForMerchant) {
        CategoryResolver.getAll(customCatsForMerchant)
            .filter { it.type == "EXPENSE" || it.type == "INCOME" }
            .sortedWith(compareBy({ if (it.type == "INCOME") 1 else 0 }, { it.displayName }))
    }
    var merchantPatternInput by remember { mutableStateOf("") }
    var merchantCategoryInput by remember { mutableStateOf("") }
    var merchantCategoryTypeInput by remember { mutableStateOf("EXPENSE") }
    var merchantCategoryDropdownExpanded by remember { mutableStateOf(false) }
    // How far back "Re-apply rules" reaches, in months (null = all records).
    var reapplyMonths by rememberSaveable { mutableStateOf<Int?>(1) }
    var showReapplyRangeMenu by remember { mutableStateOf(false) }
    // How the active merchant rules are listed: grouped by "CATEGORY", A–Z by "MERCHANT", or "NEWEST" first.
    // Saved in the settings, so it stays as picked after leaving the screen or restarting the app.
    val rulesSort by viewModel.merchantRulesSort.collectAsStateWithLifecycle()
    // Secret tap counter for the security badge icon
    val parserKeyRulesVisible by viewModel.parserKeyRulesVisible.collectAsStateWithLifecycle()
    val parserExclusionVisible by viewModel.parserExclusionVisible.collectAsStateWithLifecycle()
    var secIconTapCount by remember { mutableStateOf(0) }
    val secIconTapScope = rememberCoroutineScope()
    var secIconTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("auto_scan_hub_screen"),
        contentPadding = if (c.isBorderless) PaddingValues(horizontal = 6.dp, vertical = 4.dp) else PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Offline SMS scanner: permission, scan range and the scan buttons ────
        // (No screen title above it: like the other tabs, this screen starts with its first card.)
        item {
            // Scanning SMS is a Pro feature: without Pro the card is dimmed, with a PRO lock that opens the Pro page.
            ProGate(isPaid = isPaid, modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = if (c.isBorderless) Color.Transparent else c.cardBg,
                shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp),
                border = if (c.isBorderless) null else BorderStroke(1.dp, c.accent.copy(0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(if (c.isBorderless) PaddingValues(vertical = 8.dp) else PaddingValues(16.dp)),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Centered, as before: the shield on top, then the name, its tagline and what it does.
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        // The shield, on its own (no tile behind it): three quick taps show the parser exclusion
                        // rules, two hide them.
                        Icon(
                            Icons.Default.Security,
                            contentDescription = "Security badge",
                            tint = c.accent,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                ) {
                                    secIconTapCount++
                                    secIconTapJob?.cancel()
                                    secIconTapJob = secIconTapScope.launch {
                                        kotlinx.coroutines.delay(1200)
                                        when {
                                            secIconTapCount >= 3 -> {
                                                if (!parserExclusionVisible) {
                                                    viewModel.setParserExclusionVisible(true)
                                                    Toast.makeText(context, "\uD83D\uDD13 Parser exclusion rules unlocked", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "Exclusion rules already visible", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            secIconTapCount == 2 -> {
                                                if (parserExclusionVisible) {
                                                    viewModel.setParserExclusionVisible(false)
                                                    Toast.makeText(context, "\uD83D\uDD12 Parser exclusion rules hidden", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                        secIconTapCount = 0
                                    }
                                }
                        )
                        Spacer(Modifier.height(16.dp))
                        Text("Offline SMS Scanner", fontWeight = FontWeight.Bold, fontSize = 21.sp, color = c.text, textAlign = TextAlign.Center)
                        Text(
                            "Secure · automated · private",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = c.accent,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        // Same text style as the Parser Key Rules notes.
                        Text(
                            "Messages are parsed 100% on this phone using offline pattern matching. No internet connection is used, " +
                                "nothing is uploaded, and your financial information never leaves your device.",
                            fontSize = 11.sp,
                            color = c.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                    // SMS permission, on a line of its own so it never crowds the title.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SMS PERMISSION", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = c.textSecondary)
                        val permissionColor = if (hasSmsPermissions) c.income else c.expense
                        Surface(color = permissionColor.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                if (hasSmsPermissions) "ALLOWED" else "REQUIRED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = permissionColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    // Scan range: a pill toggle, like the other choices of this kind.
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SCAN RANGE", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = c.textSecondary)
                        Surface(
                            color = c.panelBg,
                            shape = RoundedCornerShape(percent = 50),
                            border = BorderStroke(1.dp, c.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row {
                                listOf(1 to "This month", 2 to "Last 2 months", 3 to "Last 3 months").forEach { (months, label) ->
                                    val selected = smsScanMonthsBack == months
                                    Text(
                                        label,
                                        color = if (selected) c.bg else c.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(if (selected) c.accent else Color.Transparent)
                                            .clickable { viewModel.setSmsScanMonthsBack(months) }
                                            .padding(vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (hasReadSmsPermission) {
                                    viewModel.scanDeviceSmsInbox(context, smsScanMonthsBack)
                                } else {
                                    safeRequestSmsPermission()
                                }
                            },
                            enabled = !isSmsParsing,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scan_device_sms_button")
                        ) {
                            if (isSmsParsing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = c.bg,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                ShrinkingSingleLineText("Scanning…", c.bg, 14f, 9f, Modifier, FontWeight.Bold, TextAlign.Center)
                            } else {
                                Icon(Icons.Default.Sms, contentDescription = null, tint = c.bg, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                ShrinkingSingleLineText(
                                    text = if (hasReadSmsPermission) "Scan Inbox" else "Enable Auto-Import",
                                    color = c.bg,
                                    initialFontSize = 14f,
                                    minFontSize = 9f,
                                    modifier = Modifier,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        // Scan Wallets button (PF tracking removed)
                        OutlinedButton(
                            onClick = {
                                if (hasReadSmsPermission) {
                                    viewModel.scanWalletsPfInbox(context, smsScanMonthsBack)
                                } else {
                                    safeRequestSmsPermission()
                                }
                            },
                            enabled = !isWalletPfScanning,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = c.accent),
                            border = BorderStroke(1.dp, c.accent.copy(alpha = if (isWalletPfScanning) 0.3f else 0.6f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            if (isWalletPfScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = c.accent, strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                ShrinkingSingleLineText("Scanning…", c.accent, 14f, 9f, Modifier, FontWeight.SemiBold, TextAlign.Center)
                            } else {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                ShrinkingSingleLineText(
                                    text = if (hasReadSmsPermission) "Scan Wallets" else "Enable Auto-Import",
                                    color = c.accent,
                                    initialFontSize = 14f,
                                    minFontSize = 9f,
                                    modifier = Modifier,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
            } // end ProGate (scanner)
        }
        // Manual pasted SMS analyzer — shown only when Parser Key Rules are unlocked
        // Parser Key Rules — always visible (no unlock needed)
        item {
            if (c.isBorderless) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 1.dp else 1.5.dp)
            Card(
                colors = CardDefaults.cardColors(containerColor = c.cardBg),
                border = if (c.isBorderless) null else BorderStroke(1.dp, c.income.copy(0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        "PARSER KEY RULES",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = c.textSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Only SMS from senders ending in -S or -T (verified bank/fintech format) are processed — this rule is always enforced.\n" +
                        "Select core keys and/or add custom patterns to filter the SMS body:\n" +
                        "  balance  →  any SMS containing \"balance\"\n" +
                        "  !(salary)  →  skip SMS containing \"salary\"\n" +
                        "Hit \"Scan Inbox with These Rules\" to apply globally.",
                        fontSize = 11.sp,
                        color = c.textSecondary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Parser keys (must contain at least one)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textSecondary
                    )
                    if (suggestedForcePatterns.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            "Suggested from pasted SMS: ${suggestedForcePatterns.joinToString(", ")}",
                            fontSize = 10.sp,
                            color = c.accent
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val chunkSize = 3
                    forcePatternOptions.chunked(chunkSize).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowItems.forEach { pattern ->
                                val selected = selectedForcePatterns.contains(pattern)
                                Surface(
                                    onClick = {
                                        selectedForcePatterns = if (selected)
                                            selectedForcePatterns - pattern
                                        else
                                            selectedForcePatterns + pattern
                                    },
                                    color = if (selected) c.income.copy(alpha = 0.18f) else c.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (selected) c.income.copy(alpha = 0.5f) else c.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = c.income, modifier = Modifier.size(10.dp))
                                        Spacer(Modifier.width(if (selected) 3.dp else 0.dp))
                                        Text(pattern, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                                            color = if (selected) c.income else c.text,
                                            softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center)
                                    }
                                }
                            }
                            // Pad incomplete last row so chips don't stretch
                            repeat(chunkSize - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customPatternInput,
                            onValueChange = { customPatternInput = it },
                            label = { Text("Add Custom Pattern", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            placeholder = { Text("balance | !(salary)") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = c.text, focusedBorderColor = c.accent, focusedLabelColor = c.accent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val pattern = customPatternInput.trim()
                                if (pattern.isNotBlank() && pattern !in customPatterns) {
                                    customPatterns = customPatterns + pattern
                                }
                                customPatternInput = ""
                            },
                            border = BorderStroke(1.dp, c.accent.copy(alpha = 0.45f))
                        ) {
                            Text("Add", color = c.accent, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (customPatterns.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            customPatterns.forEach { pattern ->
                                InputChip(
                                    selected = true,
                                    onClick = { customPatterns = customPatterns.filterNot { it == pattern } },
                                    label = { Text(pattern, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = {
                                        Icon(Icons.Default.Close, contentDescription = "Remove pattern", modifier = Modifier.size(16.dp))
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = c.income.copy(alpha = 0.15f),
                                        selectedLabelColor = c.income,
                                        selectedTrailingIconColor = c.income
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Scan Inbox with custom rules (global)
                    Button(
                        onClick = {
                            if (hasReadSmsPermission) {
                                viewModel.scanInboxWithCustomRules(
                                    context,
                                    selectedForcePatterns.toList(),
                                    customPatterns,
                                    smsScanMonthsBack
                                )
                            } else {
                                safeRequestSmsPermission()
                            }
                        },
                        enabled = !isSmsParsing,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E), contentColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        ShrinkingSingleLineText(
                            text = if (isSmsParsing) "Scanning…"
                            else if (!hasReadSmsPermission) "Enable SMS Permission to Scan"
                            else "Scan Inbox with These Rules",
                            color = Color.White,
                            initialFontSize = 14f,
                            minFontSize = 9f,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = c.divider)
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        "PASTE MISSED SMS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = c.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = manualSmsSender,
                        onValueChange = { manualSmsSender = it },
                        label = { Text("Sender ID", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.text, focusedBorderColor = c.accent, focusedLabelColor = c.accent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = manualSmsBody,
                        onValueChange = { manualSmsBody = it },
                        label = { Text("Real SMS Body", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.text, focusedBorderColor = c.accent, focusedLabelColor = c.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.analyzePastedSms(manualSmsBody, manualSmsSender, selectedForcePatterns.toList(), customPatterns) },
                        enabled = manualSmsBody.isNotBlank() && !isSmsParsing,
                        colors = ButtonDefaults.buttonColors(containerColor = c.income, contentColor = c.bg),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("analyze_pasted_sms_button")
                    ) {
                        ShrinkingSingleLineText(
                            text = if (isSmsParsing) "Analyzing…" else "Analyze & Import Pasted SMS",
                            color = c.bg,
                            initialFontSize = 15f,
                            minFontSize = 9f,
                            modifier = Modifier,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // ── Merchant → Category Mapping ───────────────────────────────────────
        item {
            if (c.isBorderless) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 1.dp else 1.5.dp)
            ProGate(isPaid = isPaid, modifier = Modifier.fillMaxWidth()) {
            val rulesPurple = Color(0xFF7C4DFF)
            Surface(
                color = if (c.isBorderless) Color.Transparent else c.cardBg,
                shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp),
                border = if (c.isBorderless) null else BorderStroke(1.dp, rulesPurple.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(if (c.isBorderless) PaddingValues(vertical = 8.dp) else PaddingValues(16.dp)),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(rulesPurple.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                                .border(1.dp, rulesPurple.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Category, contentDescription = null, tint = rulesPurple, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Merchant → Category Rules", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text)
                            Text("Auto-file SMS by merchant", fontSize = 11.sp, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            // Above the card, so the rules box itself stays in view; after the screen has
                            // slid in and scrolled down to it.
                            TourTip(viewModel, TourStep.MERCHANT_RULES, preferAbove = true, appearDelayMs = 700)
                        }
                    }
                    Text(
                        "Map merchant names to a category. A matching merchant's SMS is filed under it, ahead of the built-in categories:\n" +
                            "  gmart*  →  starts with \"gmart\"\n" +
                            "  *paytm*  →  contains \"paytm\"\n" +
                            "  *nova  →  ends with \"nova\"\n" +
                            "Without *, a pattern matches anywhere in the name.",
                        fontSize = 11.sp,
                        color = c.textSecondary
                    )

                    // Input row
                    OutlinedTextField(
                        value = merchantPatternInput,
                        onValueChange = { merchantPatternInput = it },
                        label = { Text("Merchant Pattern (e.g. *paytm*)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.text, unfocusedTextColor = c.text,
                            focusedBorderColor = Color(0xFF7C4DFF), unfocusedBorderColor = c.border,
                            focusedLabelColor = Color(0xFF7C4DFF), unfocusedLabelColor = c.textSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Category picker — OutlinedTextField style with icon + dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        val selectedResolved = remember(merchantCategoryInput, merchantCategoryTypeInput, allMerchantCategoryOptions) {
                            allMerchantCategoryOptions.firstOrNull { it.name == merchantCategoryInput && it.type == merchantCategoryTypeInput }
                        }
                        OutlinedTextField(
                            value = selectedResolved?.displayName ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Target Category", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = selectedResolved?.let { cat ->
                                { Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(18.dp)) }
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = if (merchantCategoryDropdownExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null, tint = Color(0xFF7C4DFF), modifier = Modifier.size(22.dp)
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = c.text, unfocusedTextColor = c.text,
                                focusedBorderColor = Color(0xFF7C4DFF), unfocusedBorderColor = c.border,
                                focusedLabelColor = Color(0xFF7C4DFF), unfocusedLabelColor = c.textSecondary,
                                disabledTextColor = c.text, disabledBorderColor = c.border,
                                disabledLabelColor = c.textSecondary,
                                disabledLeadingIconColor = selectedResolved?.color ?: c.textSecondary,
                                disabledTrailingIconColor = Color(0xFF7C4DFF)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Invisible overlay to intercept taps (readOnly TextField doesn't fire onClick)
                        Box(modifier = Modifier.matchParentSize().clickable {
                            merchantCategoryDropdownExpanded = !merchantCategoryDropdownExpanded
                        })
                        DropdownMenu(
                            expanded = merchantCategoryDropdownExpanded,
                            onDismissRequest = { merchantCategoryDropdownExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = c.surfaceVariant,
                            shadowElevation = 10.dp,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)
                        ) {
                            allMerchantCategoryOptions.forEachIndexed { optIdx, cat ->
                                if (optIdx == 0 || allMerchantCategoryOptions[optIdx - 1].type != cat.type) {
                                    Text(
                                        if (cat.type == "INCOME") "INCOME CATEGORIES" else "EXPENSE CATEGORIES",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = if (cat.type == "INCOME") c.income else c.expense,
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = if (optIdx == 0) 4.dp else 10.dp, bottom = 2.dp)
                                    )
                                }
                                val isSelected = cat.name == merchantCategoryInput && cat.type == merchantCategoryTypeInput
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(16.dp))
                                            Text(cat.displayName, fontSize = 13.sp, modifier = Modifier.weight(1f),
                                                color = if (isSelected) Color(0xFF7C4DFF) else c.text,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                            if (isSelected) Icon(Icons.Default.Check, contentDescription = null,
                                                tint = Color(0xFF7C4DFF), modifier = Modifier.size(14.dp))
                                        }
                                    },
                                    onClick = {
                                        merchantCategoryInput = cat.name
                                        merchantCategoryTypeInput = cat.type
                                        merchantCategoryDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Add button
                    Button(
                        onClick = {
                            if (merchantPatternInput.isNotBlank() && merchantCategoryInput.isNotBlank()) {
                                viewModel.addMerchantCategoryRule(merchantPatternInput.trim(), merchantCategoryInput.trim(), merchantCategoryTypeInput)
                                merchantPatternInput = ""
                                merchantCategoryInput = ""
                                merchantCategoryTypeInput = "EXPENSE"
                            }
                        },
                        enabled = merchantPatternInput.isNotBlank() && merchantCategoryInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF), contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Rule", fontWeight = FontWeight.Bold)
                    }

                    // Existing rules: grouped by category (the default), A–Z by merchant, or newest first.
                    if (merchantRules.isNotEmpty()) {
                        HorizontalDivider(color = c.divider)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "ACTIVE RULES (${merchantRules.size})",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(color = c.panelBg, shape = RoundedCornerShape(percent = 50), border = BorderStroke(1.dp, c.border)) {
                                Row {
                                    listOf("CATEGORY" to "Category", "MERCHANT" to "Merchant", "NEWEST" to "Newest").forEach { (key, label) ->
                                        val selected = rulesSort == key
                                        Text(
                                            label,
                                            color = if (selected) Color.White else c.textSecondary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(percent = 50))
                                                .background(if (selected) rulesPurple else Color.Transparent)
                                                .clickable { viewModel.setMerchantRulesSort(key) }
                                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                        // Each rule with its category's own name, icon and color.
                        val rulesWithCategory = merchantRules.map { rule ->
                            rule to (
                                allMerchantCategoryOptions.firstOrNull { it.name.equals(rule.category, ignoreCase = true) && it.type == rule.type }
                                    ?: CategoryResolver.resolve(rule.category, customCatsForMerchant)
                                )
                        }
                        Column {
                            if (rulesSort == "CATEGORY") {
                                rulesWithCategory
                                    .groupBy { (rule, cat) -> rule.type to cat.displayName }
                                    .entries
                                    .sortedWith(compareBy({ if (it.key.first == "INCOME") 1 else 0 }, { it.key.second.lowercase() }))
                                    .forEachIndexed { groupIdx, (key, group) ->
                                        val cat = group.first().second
                                        if (groupIdx > 0) HorizontalDivider(color = c.divider, modifier = Modifier.padding(vertical = 4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(24.dp).background(cat.color.copy(alpha = 0.16f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(14.dp))
                                            }
                                            Text(
                                                cat.displayName,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = c.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (key.first == "INCOME") {
                                                Text(
                                                    "INCOME",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = c.income,
                                                    modifier = Modifier
                                                        .background(c.income.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text("${group.size}", fontSize = 10.sp, color = c.textTertiary)
                                        }
                                        group.sortedBy { it.first.pattern.lowercase() }.forEach { (rule, _) ->
                                            Row(modifier = Modifier.fillMaxWidth().padding(start = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    rule.pattern,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = c.accent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = { viewModel.removeMerchantCategoryRule(rule.pattern, rule.type) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = c.expense, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }
                            } else {
                                val ordered = if (rulesSort == "MERCHANT") {
                                    rulesWithCategory.sortedBy { it.first.pattern.lowercase() }
                                } else {
                                    rulesWithCategory.asReversed()
                                }
                                ordered.forEachIndexed { idx, (rule, cat) ->
                                    if (idx > 0) HorizontalDivider(color = c.divider, thickness = 0.5.dp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            rule.pattern,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(color = cat.color.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(12.dp))
                                                Text(
                                                    cat.displayName,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = cat.color,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 120.dp)
                                                )
                                            }
                                        }
                                        if (rule.type == "INCOME") {
                                            Text(
                                                "INCOME",
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = c.income,
                                                modifier = Modifier
                                                    .background(c.income.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.removeMerchantCategoryRule(rule.pattern, rule.type) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = c.expense, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        // Re-apply to existing records from the period picked next to it
                        val reapplyOrange = Color(0xFFFF9800)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.reapplyMerchantRulesToExisting(reapplyMonths) },
                                border = BorderStroke(1.dp, reapplyOrange),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = reapplyOrange, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Re-apply rules", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = reapplyOrange, maxLines = 1)
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { showReapplyRangeMenu = true },
                                    border = BorderStroke(1.dp, reapplyOrange),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(start = 14.dp, end = 8.dp)
                                ) {
                                    Text(reapplyMonths?.let { "${it}M" } ?: "All", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = reapplyOrange)
                                    Icon(
                                        Icons.Default.ExpandMore, contentDescription = "Re-apply period",
                                        tint = reapplyOrange, modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showReapplyRangeMenu,
                                    onDismissRequest = { showReapplyRangeMenu = false },
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = c.surfaceVariant,
                                    shadowElevation = 10.dp
                                ) {
                                    listOf(1 to "Last month", 3 to "Last 3 months", 6 to "Last 6 months", null to "All records").forEach { (months, label) ->
                                        val selected = reapplyMonths == months
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        label, fontSize = 13.sp, modifier = Modifier.weight(1f),
                                                        color = if (selected) reapplyOrange else c.text,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                    if (selected) Icon(
                                                        Icons.Default.Check, contentDescription = null,
                                                        tint = reapplyOrange, modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            },
                                            onClick = { reapplyMonths = months; showReapplyRangeMenu = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            } // end ProGate (merchant rules)
        }

        if (skippedSms.isNotEmpty()) item(key = "skipped-sms") {
            SkippedSmsCard(viewModel = viewModel, entries = skippedSms)
        }

        // Parser exclusion rules reference card
        if (parserExclusionVisible) item {
            if (c.isBorderless) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 1.dp else 1.5.dp)
            Card(
                colors = CardDefaults.cardColors(containerColor = c.cardBg),
                border = if (c.isBorderless) null else BorderStroke(1.dp, c.expense.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "PARSER EXCLUSION & INCLUSION RULES",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = c.expense.copy(alpha = 0.8f)
                    )
                    Text(
                        "These are the hard-coded rules the parser uses. Messages matching ANY exclusion word are rejected. Messages missing ALL inclusion words are also rejected. " +
                            "Exception: a completed e-mandate charge is imported, and a new e-mandate goes to Upcoming.",
                        fontSize = 10.sp,
                        color = c.textSecondary
                    )

                    // EXCLUSION keywords (SmsFilterUtility hard-rejects)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("AUTO-REJECT if body contains:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.expense)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            maxItemsInEachRow = 5,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("due", "emi", "otp", "load", "apply", "loan", "eligibility", "mandate", "approved").forEach { kw ->
                                Surface(color = c.expense.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f)) {
                                    Text(kw, fontSize = 10.sp, color = c.expense, fontWeight = FontWeight.SemiBold,
                                        softWrap = false, textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }

                    // OTP / promo exclusions from SmsParser
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ALSO REJECTED (OTP / Promo / Reminder):", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF9800))
                        val otpItems = listOf(
                            "reminder:", "pay before", "outstanding", "do not share", "earn cashback",
                            "will be debited", "requesting money",
                            "one time password", "verification code", "scheduled transfer"
                        ) // sorted shortest → longest; items covered by AUTO-REJECT keywords removed
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val W = maxWidth.value
                            val estCharW = 5.5f  // conservative: 9sp ≈ 5.5dp/char
                            val estPad = 10f     // 5dp each side
                            val gap = 4f

                            // Weight-aware greedy: each row gives equal width to all N chips.
                            // The LONGEST item in the row determines the minimum chip width.
                            // Constraint: (W - (N-1)*gap) / N  >=  longestLen * estCharW + estPad
                            val chipRows = mutableListOf<List<String>>()
                            var rowStart = 0
                            while (rowStart < otpItems.size) {
                                var rowEnd = rowStart
                                while (rowEnd + 1 < otpItems.size) {
                                    val newEnd = rowEnd + 1
                                    val n = newEnd - rowStart + 1
                                    val longestLen = otpItems[newEnd].length // sorted asc → last is longest
                                    val chipW = (W - (n - 1) * gap) / n
                                    if (chipW >= longestLen * estCharW + estPad) rowEnd = newEnd else break
                                }
                                chipRows.add(otpItems.subList(rowStart, rowEnd + 1))
                                rowStart = rowEnd + 1
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                chipRows.forEach { rowItems ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        rowItems.forEach { kw ->
                                            Surface(color = Color(0xFFFF9800).copy(alpha = 0.1f), shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f)) {
                                                Text(kw, fontSize = 9.sp, color = Color(0xFFFF9800), fontWeight = FontWeight.SemiBold,
                                                    softWrap = false, textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 3.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // REQUIRED inclusion keywords
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("REQUIRED — must contain at least one:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.income)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            maxItemsInEachRow = 4,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            com.example.utils.SmsFilterUtility.INCLUSION_KEYWORDS.forEach { kw ->
                                Surface(color = c.income.copy(alpha = 0.1f), shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f)) {
                                    Text(kw, fontSize = 10.sp, color = c.income, fontWeight = FontWeight.SemiBold,
                                        softWrap = false, textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }

                    // Structural requirement
                    Surface(color = c.divider, shape = RoundedCornerShape(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CreditCard, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                            Text("Must contain a 3–4 digit account/card reference (e.g. a/c xx1234, card ending 4321, acc 567)",
                                fontSize = 10.sp, color = c.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// DIALOGS & UTILITY COMPOSABLES
// ═══════════════════════════════════════════════════════════════════════════

/** Evaluate a left-to-right arithmetic expression using +, -, ×, ÷. Returns null on error. */
private fun evalCalcExpr(expr: String): Double? {
    if (expr.isBlank()) return null
    // Split keeping the operator attached to the following token
    val segments = Regex("(?<=[0-9.])[+\\-×÷]").split(expr)
    val ops = Regex("(?<=[0-9.])[+\\-×÷]").findAll(expr).map { it.value }.toList()
    if (segments.isEmpty()) return null
    var result = segments[0].toDoubleOrNull() ?: return null
    for (i in ops.indices) {
        val next = segments.getOrNull(i + 1)?.toDoubleOrNull() ?: return null
        result = when (ops[i]) {
            "+" -> result + next
            "-" -> result - next
            "×" -> result * next
            "÷" -> if (next != 0.0) result / next else return null
            else -> return null
        }
    }
    return result
}

/** Format a calculator result: no trailing .00 for whole numbers. */
private fun formatCalcNum(d: Double): String =
    if (d == kotlin.math.floor(d) && d < 1_000_000_000.0) d.toLong().toString()
    else "%.2f".format(d)

@Composable
private fun ShrinkingSingleLineText(
    text: String,
    color: Color,
    initialFontSize: Float,
    minFontSize: Float,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign = TextAlign.Start
) {
    // Keyed on BOTH text and initialFontSize — keying on `text` alone meant that once the
    // dialog shrank (e.g. screen got smaller) and the font size was reduced to fit, the
    // remembered value never recovered when the screen returned to its normal size (since
    // `text`, e.g. the date/time label, hadn't changed). Including `initialFontSize` — which
    // is recomputed from the available height every time the container resizes — forces the
    // state to reset to the correct starting size whenever the layout's proportions change.
    var fontSize by remember(text, initialFontSize) { mutableStateOf(initialFontSize.sp) }
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && fontSize.value > minFontSize) {
                fontSize = (fontSize.value * 0.85f).coerceAtLeast(minFontSize).sp
            }
        }
    )
}

/** Forces a full-screen [Dialog]'s own Android Window to draw edge-to-edge (so
 * WindowInsets.safeDrawing / safeDrawingPadding are dispatched correctly) AND matches its
 * status/navigation bar icon contrast to the dialog's own background — instead of silently
 * inheriting whatever appearance the host Activity's window last set. Without this, a dialog
 * whose content extends behind the status bar (as all our full-screen dialogs do) can leave
 * status bar icons unreadable (e.g. light icons over a light dialog background) whenever the
 * dialog's theme differs from what the icons were last set up for.
 */
@Composable
private fun EdgeToEdgeDialogWindowEffect(isDarkBackground: Boolean) {
    val dialogView = LocalView.current
    SideEffect {
        (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController = WindowCompat.getInsetsController(window, dialogView)
            insetsController.isAppearanceLightStatusBars = !isDarkBackground
            insetsController.isAppearanceLightNavigationBars = !isDarkBackground
        }
    }
}

/** Full-screen dialog to log a new cash flow (expense or income).
 * Features an inline 4-function calculator, category/account pickers,
 * date-time picker, and notes field.
 * Remembers the last used category and account for convenience.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionDialog(
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String, String, String?, Long) -> Unit
) {
    val c = LocalAppColors.current
    var title by remember { mutableStateOf("") }
    var calcExpr by remember { mutableStateOf("") }
    var transactionType by remember { mutableStateOf("EXPENSE") }
    var categorySelection by remember { mutableStateOf(viewModel.getLastUsedCategory("EXPENSE").ifBlank { "FOOD" }) }
    var accountSelection by remember { mutableStateOf(viewModel.getLastUsedAccount()) }
    var notesStr by remember { mutableStateOf("") }
    var selectedTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showQuickAddAccount by remember { mutableStateOf(false) }
    var showQuickAddCategory by remember { mutableStateOf(false) }

    val customCats by viewModel.allCustomCategories.collectAsStateWithLifecycle(emptyList())
    val allCategories = CategoryResolver.getAll(customCats)
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val selectablesWallets = accounts.map { it.name }

    // Known payee names (from full transaction history) — used to flag a brand-new
    // Payee/Merchant entry with a "NEW" badge, the same visual cue used for freshly
    // imported SMS records elsewhere in the app.
    val txsForNewPayeeCheck by viewModel.allTransactions.collectAsStateWithLifecycle()
    val knownPayeeNames = remember(txsForNewPayeeCheck) {
        txsForNewPayeeCheck.map { it.title.trim().lowercase() }.toSet()
    }
    val isNewPayee = title.isNotBlank() && title.trim().lowercase() !in knownPayeeNames

    LaunchedEffect(accounts) {
        if (accounts.isNotEmpty() && accountSelection.isBlank()) {
            accountSelection = viewModel.getLastUsedAccount().ifBlank { accounts.first().name }
        }
    }

    val filteredCats = if (transactionType == "EXPENSE") {
        allCategories.filter { it.type == "EXPENSE" }
    } else {
        allCategories.filter { it.type == "INCOME" }
    }
    val selectedCategory = filteredCats.firstOrNull { it.name == categorySelection }
        ?: allCategories.firstOrNull { it.name == categorySelection }

    // ── Calculator logic ──────────────────────────────────────────────────────
    val hasOp = calcExpr.any { it in listOf('+', '-', '×', '÷') }
    val endsWithOp = calcExpr.isNotEmpty() && calcExpr.last() in listOf('+', '-', '×', '÷')
    val calcResult: Double? = if (hasOp && !endsWithOp) evalCalcExpr(calcExpr) else null
    val resolvedAmount: Double = calcResult ?: calcExpr.toDoubleOrNull() ?: 0.0

    fun onCalcKey(key: String) {
        when (key) {
            "C"  -> calcExpr = ""
            "⌫"  -> if (calcExpr.isNotEmpty()) calcExpr = calcExpr.dropLast(1)
            "="  -> {
                val res = evalCalcExpr(calcExpr)
                if (res != null) calcExpr = formatCalcNum(res)
            }
            "+", "-", "×", "÷" -> {
                if (calcExpr.isEmpty()) return
                calcExpr = calcExpr.trimEnd { it in listOf('+', '-', '×', '÷') } + key
            }
            "."  -> {
                val lastNum = calcExpr.split(Regex("[+\\-×÷]")).last()
                if (!lastNum.contains('.')) calcExpr += "."
            }
            "00" -> {
                if (calcExpr.isEmpty()) return
                val lastNum = calcExpr.split(Regex("[+\\-×÷]")).last()
                if (lastNum.length < 9) calcExpr += "00"
            }
            else -> {
                val lastNum = calcExpr.split(Regex("[+\\-×÷]")).last()
                if (lastNum.length < 10) calcExpr += key
            }
        }
    }

    val amountColor = if (transactionType == "INCOME") c.income else c.expense

    val calcRowDef = remember {
        listOf(
            listOf("+" to "op", "7" to "num", "8" to "num", "9" to "num"),
            listOf("-" to "op", "4" to "num", "5" to "num", "6" to "num"),
            listOf("×" to "op", "1" to "num", "2" to "num", "3" to "num"),
            listOf("÷" to "op", "00" to "num", "0" to "num", "." to "num")
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // Force the dialog's own Window to draw edge-to-edge (so WindowInsets.safeDrawing /
        // safeDrawingPadding is dispatched correctly) and keep status/nav bar icons legible
        // against this dialog's own background.
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        // decorFitsSystemWindows(false) alone doesn't reliably stop the OS from still
        // resizing/panning this Window on every device/OS version when the keyboard opens
        // — that residual, uncontrolled resize was the "portrait glitch" (a small
        // shrink/shift creeping in despite excluding the IME inset below). Explicitly
        // disabling ALL automatic adjustment here guarantees the ONLY thing that can ever
        // move this dialog in response to the keyboard is our own manual offset further
        // down (which only applies in landscape) — portrait is now mathematically
        // guaranteed to never react to the keyboard at all.
        val dialogViewForIme = LocalView.current
        SideEffect {
            (dialogViewForIme.parent as? DialogWindowProvider)?.window?.setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            )
        }
        Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
            // Manual "pan" instead of a Window-level SOFT_INPUT_ADJUST_PAN: this dialog's
            // Window already has decorFitsSystemWindows(false) set (edge-to-edge), and once
            // that's set Android expects the app to handle IME insets itself rather than
            // relying on the legacy adjustPan/adjustResize window behavior — so setting
            // SOFT_INPUT_ADJUST_PAN on the window here silently has no effect. Instead we
            // read the live IME height and shift the WHOLE column up with a plain offset —
            // offsets never affect measurement/layout size, so nothing shrinks.
            //
            // LANDSCAPE ONLY, and only a fraction of the raw IME height, capped — portrait
            // must stay completely untouched (its rows are tall enough that the keyboard
            // never covers the focused field there), and shifting by the FULL IME height in
            // landscape pushed the very top row (Payee box) up far enough to disappear
            // behind the status bar. Reduced by ~1/4 (not half) of the raw height, capped
            // at 90dp.
            //
            // Portrait must NEVER read WindowInsets.ime at all (not even indirectly via
            // safeDrawing.exclude(ime)) — the animated ime inset value changes every frame
            // while the keyboard is sliding in/out, and Compose recomposes/remeasures any
            // reader of that combined insets object on every one of those frames even
            // though the excluded net result is always 0dp. That per-frame remeasure of the
            // BoxWithConstraints below (whose `scale` is derived straight from its measured
            // height) is what was still visible as a brief shrink/pan in portrait despite
            // SOFT_INPUT_ADJUST_NOTHING. Building portrait's padding purely from
            // statusBars + navigationBars + displayCutout — none of which ever change when
            // the keyboard animates — makes it truly immune, not just "offset by zero".
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            val isLandscapeOrientation = configuration.screenWidthDp > configuration.screenHeightDp
            val outerModifier = if (isLandscapeOrientation) {
                val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)
                val imeOffsetDp = (with(LocalDensity.current) { imeBottomPx.toDp() } * 0.75f).coerceAtMost(90.dp)
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
                    .offset(y = -imeOffsetDp)
            } else {
                Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .windowInsetsPadding(WindowInsets.displayCutout)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(outerModifier)
            ) {

                // ── Body: every section (including the top controls row and the
                // calculator) gets a proportional weight of the available height. This
                // guarantees the WHOLE dialog always fits exactly — no scrolling, no
                // overflow, nothing ever hidden or clipped. The Close/Title/Save row used
                // to be a FIXED-height Surface living OUTSIDE this weight system — if the
                // dialog's total measured height was ever wrong (a known Compose Dialog
                // insets bug — see repo memory), that fixed row would consume its normal
                // height regardless, silently pushing the proportional error entirely onto
                // the content below it (worst-case: the calculator). Folding it into the
                // SAME weighted Column means every section — including the top row —
                // shares in any shrink/error equally, instead of one part of the screen
                // absorbing 100% of the discrepancy.
                // Material's OutlinedTextField / OutlinedButton both enforce their own
                // minimum touch-target height, which silently broke this math in earlier
                // attempts — replaced below with plain Surface/BasicTextField equivalents
                // that have no such floor and can shrink to whatever weight gives them.
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    val totalH = maxHeight
                    // Landscape packs the SAME sections into far fewer stacked rows per
                    // column (2-column layout below), so each row gets a much bigger share
                    // of totalH there than the equivalent portrait row does. Every size
                    // computed from `scale` further down needs to know this up front so
                    // landscape text/icons can be sized to actually fill their (bigger) box
                    // instead of looking small — see the isLandscape branches below.
                    val isLandscape = maxWidth > totalH

                    // Shared date/time state
                    val dateLabel = remember(selectedTimestamp) { java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(selectedTimestamp)) }
                    val timeLabel = remember(selectedTimestamp) { java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(selectedTimestamp)) }
                    val dialogCtxShared = LocalContext.current
                    val isDarkForPickerShared = isSystemInDarkTheme()
                    val pickerCtx = remember(isDarkForPickerShared, dialogCtxShared) { android.view.ContextThemeWrapper(dialogCtxShared, if (isDarkForPickerShared) android.R.style.Theme_Material_Dialog else android.R.style.Theme_Material_Light_Dialog) }

                    // Account / category shared values
                    val acctType  = accounts.find { it.name == accountSelection }?.type
                    val acctIconKey = accounts.find { it.name == accountSelection }?.iconName
                    val acctIcon  = walletIconFor(accountSelection, acctType, acctIconKey)
                    val acctColor = when (acctType) { "CASH" -> c.income; "BANK" -> c.accent; "CREDIT_CARD" -> c.expense; "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> c.accent }
                    val catIcon   = selectedCategory?.icon ?: Icons.Default.Category
                    val catColor  = selectedCategory?.color ?: c.accent

                    // Fonts/paddings shrink together with the screen — same totalH the calculator uses.
                    val scale  = (totalH.value / 700f).coerceIn(0.55f, 1f)
                    // Slightly more breathing room between rows, as requested.
                    val gap    = (7.dp * scale).coerceAtLeast(4.dp)
                    // Landscape variants are deliberately bigger at the same `scale` — each
                    // row there gets proportionally more of totalH than in portrait (fewer
                    // rows sharing the same column height), so a portrait-sized font/icon
                    // would look undersized inside a taller landscape box. All of these still
                    // safely shrink-to-fit (onTextLayout / ShrinkingSingleLineText) if a box
                    // ever ends up smaller than expected, so this can never overflow.
                    // lbFsz dialed back down (15→12/13) — the previous bump made the
                    // Account/Category sub-labels look too big/heavy.
                    val lbFsz  = ((if (isLandscape) 13f else 12f) * scale).coerceAtLeast(10f)
                    val inFsz  = ((if (isLandscape) 17f else 14f) * scale).coerceAtLeast(if (isLandscape) 12f else 10f)
                    // Dedicated, slightly bigger font just for the Payee/Merchant field —
                    // Date/Time intentionally keeps using its own dedicated `dtFsz` below so
                    // neither grows along with the other. Landscape floor bumped 11f→17f —
                    // landscape's shorter totalH keeps `scale` pinned near its 0.55 floor,
                    // which was silently overriding the bigger 19f base and leaving this
                    // stuck at its old, too-small floor regardless.
                    val payeeFsz = ((if (isLandscape) 19f else 16f) * scale).coerceAtLeast(if (isLandscape) 17f else 11f)
                    // Landscape Date/Time bumped up a bit, as requested — portrait unchanged
                    // (still uses the shared `inFsz`).
                    val dtFsz  = ((if (isLandscape) 21f else 14f) * scale).coerceAtLeast(if (isLandscape) 14f else 10f)
                    // Landscape floor bumped 13f→18f — same `scale`-pinned-to-floor issue
                    // as payeeFsz above was keeping this stuck too small under the titlebar.
                    val tgFsz  = ((if (isLandscape) 22f else 16f) * scale).coerceAtLeast(if (isLandscape) 18f else 13f)
                    // Landscape icon box dialed back a touch (26→22) — was reported bigger
                    // than it needed to be.
                    val icSz   = if (isLandscape) (22.dp * scale).coerceAtLeast(18.dp) else (17.dp * scale).coerceAtLeast(13.dp)
                    val bsSz   = (40.dp * scale).coerceAtLeast(26.dp)
                    val amtFszBase   = if (isLandscape) 30f else 24f
                    val titleFszBase = if (isLandscape) 27f else 21f
                    val saveFszBase  = if (isLandscape) 24f else 16f
                    // `scale` is often near its 0.55 floor in landscape (short totalH), which
                    // was crushing titleFszBase/saveFszBase back down close to their old
                    // small size despite the bigger base — these floors are raised
                    // specifically for landscape so the title/Save text actually stays big,
                    // matching the (already fixed-size, unscaled) bigger Close icon.
                    val titleFszFloor = if (isLandscape) 20f else 14f
                    val saveFszFloor  = if (isLandscape) 19f else 11f

                    // A shared, centered text style — disables extra font-padding and centers
                    // line-height so short text aligns visually with the middle of its
                    // container instead of drifting toward the bottom/border as the container
                    // shrinks (Compose's default Text vertical metrics otherwise leave
                    // asymmetric ascent/descent space around short single-line text). Declared
                    // early so every section below (type toggle, account/category buttons) can
                    // share it.
                    val centeredBtnTextStyle = LocalTextStyle.current.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both)
                    )

                    // A bordered, clickable row with NO enforced Material min-size — unlike
                    // OutlinedButton, this can shrink to whatever height weight() gives it.
                    // NOTE: uses the plain Surface constructor + Modifier.clickable — NOT
                    // Surface(onClick = ...), which silently applies a 48dp minimum
                    // interactive-component size and would reintroduce the same
                    // "clipped calculator" bug this rewrite is meant to fix.
                    @Composable
                    fun CustomOutlinedButton(modifier: Modifier, borderColor: Color, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp), onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
                        Surface(shape = shape, color = Color.Transparent, border = BorderStroke(1.dp, borderColor), modifier = modifier.clickable(onClick = onClick)) {
                            Row(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, content = content)
                        }
                    }

                    // A bordered text field built on BasicTextField — NO enforced Material
                    // min-height either, so it truly shrinks with the proportional layout.
                    // The label only floats up onto the border when the field is FOCUSED or
                    // already has content — matching the real Material OutlinedTextField
                    // behavior used in the Update Transaction dialog — instead of always
                    // sitting on the border regardless of focus.
                    //
                    // The floating label is offset UPWARD by half its own line height so it
                    // visually straddles the border line (its opaque background "cuts" a
                    // gap in the border stroke) exactly like Update Transaction's fields,
                    // instead of sitting fully inside the box. The content row below is
                    // reserved its own real space (a Spacer, not just padding under an
                    // overlay) sized to clear the label's lower half, so typed text can
                    // never end up hidden behind the label chip.
                    @Composable
                    fun CompactTextField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier, singleLine: Boolean = true, maxLines: Int = 1, showNewBadge: Boolean = false, contentFontSizeSp: Float? = null, reserveTopClearance: Boolean = true) {
                        val vAlign = if (singleLine) Alignment.CenterStart else Alignment.TopStart
                        var isFocused by remember { mutableStateOf(false) }
                        val floated = isFocused || value.isNotEmpty()
                        val fieldFsz = contentFontSizeSp ?: inFsz
                        val labelFs = (lbFsz * 0.82f).coerceAtLeast(8f)
                        // Approximate rendered line-height for the label's font size, used
                        // to center the label vertically ON the border line (half above,
                        // half below it) and to reserve just enough content-row clearance.
                        val labelLineHeight = labelFs * 1.25f
                        val topGap = (labelLineHeight / 2f + 4f).dp
                        val borderAlpha = if (isFocused) 0.9f else 0.4f
                        // A small fixed clearance ABOVE the bordered box itself (not just
                        // the internal label gap) — the floating label straddles the TOP
                        // border and pokes above the box's own bounds, which looked cramped
                        // against whatever sits directly above it (Type toggle / Date-time
                        // row) with no breathing room. Reserved unconditionally (not just
                        // while floated) so the box's size/position never jumps as it
                        // focuses/unfocuses. Skippable (reserveTopClearance = false) for
                        // instances that sit beside same-height sibling boxes in a Row
                        // (e.g. landscape's icon-only Account/Category buttons), where
                        // shrinking only this box would make it visibly shorter than them.
                        Box(modifier = if (reserveTopClearance) modifier.padding(top = 5.dp) else modifier) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, c.accent.copy(borderAlpha), RoundedCornerShape(8.dp))
                            ) {
                                // Reserved gap for the floating label — only present once
                                // floated. While unfocused/empty (no gap), the placeholder
                                // is perfectly vertically centered in the WHOLE box, exactly
                                // like Update Transaction's fields; it shifts down to make
                                // room for the label the moment it floats.
                                Spacer(Modifier.height(if (floated) topGap else 0.dp))
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = if (singleLine) 0.dp else 6.dp),
                                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
                                ) {
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = vAlign) {
                                        // Inline placeholder — only shown while unfocused AND
                                        // empty, i.e. exactly when the label is NOT floated.
                                        if (!floated) {
                                            Text(placeholder, fontSize = fieldFsz.sp, color = c.textSecondary.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        val focusManagerForField = LocalFocusManager.current
                                        BasicTextField(
                                            value = value,
                                            onValueChange = onValueChange,
                                            singleLine = singleLine,
                                            maxLines = maxLines,
                                            // includeFontPadding = false removes Compose's default
                                            // extra ascent/descent spacing that was pushing this
                                            // text visibly off-center (toward the bottom) inside
                                            // its Box despite Alignment.CenterStart — same fix
                                            // already used by `centeredBtnTextStyle` elsewhere.
                                            textStyle = TextStyle(fontSize = fieldFsz.sp, color = c.text, platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                            cursorBrush = SolidColor(c.accent),
                                            // Always a "Done" key (checkmark), even for the
                                            // multi-line Notes field — Notes previously fell
                                            // back to the default newline/return icon since it's
                                            // not singleLine, unlike Payee which got "Done" by
                                            // default. Pressing it now just dismisses the
                                            // keyboard instead of inserting a newline.
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(onDone = { focusManagerForField.clearFocus() }),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(if (!singleLine) Modifier.fillMaxHeight() else Modifier)
                                                .onFocusChanged { isFocused = it.isFocused }
                                        )
                                    }
                                    // "NEW" badge — sits INSIDE the box at its right-most end
                                    // (same visual chip used for newly-imported records),
                                    // reserved via a real Row slot so it never overlaps text.
                                    if (showNewBadge && floated && value.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(color = c.income.copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                                            Text("NEW", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = c.income, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                            }
                            // Floating label — only rendered once focused/filled. Offset
                            // upward by half its own line height so its vertical CENTER
                            // lands exactly on the border line (straddling it, same as a
                            // real Material OutlinedTextField), with an opaque background
                            // matching the dialog so it visually "cuts" a gap in the border.
                            if (floated) {
                                Text(
                                    placeholder,
                                    fontSize = labelFs.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isFocused) c.accent else c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = centeredBtnTextStyle,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset(x = 8.dp, y = -(labelLineHeight / 2f).dp)
                                        .background(c.bg)
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    @Composable
                    fun TypeToggle(modifier: Modifier) {
                        Row(modifier = modifier.background(c.text.copy(0.05f), RoundedCornerShape(6.dp)).padding((2.dp * scale).coerceAtLeast(1.dp))) {
                            listOf("EXPENSE" to "Expense", "INCOME" to "Income").forEach { (type, label) ->
                                val sel = transactionType == type
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(if (sel) (if (type == "EXPENSE") c.expense else c.income) else Color.Transparent).clickable { transactionType = type; categorySelection = if (type == "EXPENSE") "FOOD" else "SALARY" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    var fs by remember(scale) { mutableStateOf(tgFsz.sp) }
                                    Text(label, color = if (sel) Color.White else c.textSecondary, fontWeight = FontWeight.Bold, fontSize = fs, style = centeredBtnTextStyle, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, onTextLayout = { r -> if (r.hasVisualOverflow && fs.value > 9f) fs = (fs.value * 0.85f).sp })
                                }
                            }
                        }
                    }

                    @Composable
                    fun DateTimeRow(modifier: Modifier, fontSize: Float = inFsz) {
                        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CustomOutlinedButton(modifier = Modifier.weight(1f).fillMaxHeight(), borderColor = c.accent.copy(0.5f), shape = RoundedCornerShape(percent = 50), onClick = { val cal = java.util.Calendar.getInstance().apply { timeInMillis = selectedTimestamp }; android.app.DatePickerDialog(pickerCtx, { _, y, m, d -> val u = java.util.Calendar.getInstance().apply { timeInMillis = selectedTimestamp; set(y, m, d) }; selectedTimestamp = u.timeInMillis }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).show() }) {
                                ShrinkingSingleLineText(dateLabel, c.text, fontSize, 8f, Modifier.fillMaxWidth(), FontWeight.SemiBold, TextAlign.Center)
                            }
                            CustomOutlinedButton(modifier = Modifier.weight(1f).fillMaxHeight(), borderColor = c.accent.copy(0.5f), shape = RoundedCornerShape(percent = 50), onClick = { val cal = java.util.Calendar.getInstance().apply { timeInMillis = selectedTimestamp }; android.app.TimePickerDialog(pickerCtx, { _, h, min -> val u = java.util.Calendar.getInstance().apply { timeInMillis = selectedTimestamp; set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, min) }; selectedTimestamp = u.timeInMillis }, cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE), false).show() }) {
                                ShrinkingSingleLineText(timeLabel, c.text, fontSize, 8f, Modifier.fillMaxWidth(), FontWeight.SemiBold, TextAlign.Center)
                            }
                        }
                    }

                    @Composable
                    fun AccountCategoryRow(modifier: Modifier) {
                        // Pure weight-based split — label gets weight(0.36f), button gets
                        // weight(0.64f) of the SAME Column, using Compose's own weight
                        // algorithm exactly like every other row in this dialog. This is
                        // mathematically guaranteed to shrink at the identical rate as
                        // sibling rows (no custom formula that can silently drift out of
                        // proportion). The label starts at the SAME font size (`lbFsz`) as
                        // every other label in this dialog — consistent sizing — and only
                        // auto-shrinks-on-overflow (like ShrinkingSingleLineText) if it
                        // genuinely doesn't fit, instead of starting from an arbitrary
                        // fixed guess that was too small to begin with. The label's share
                        // was bumped from 0.32f to 0.36f — it was still shrinking below its
                        // intended size on shorter screens.
                        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                Box(modifier = Modifier.fillMaxWidth().weight(0.36f), contentAlignment = Alignment.CenterStart) {
                                    var lfs by remember(scale) { mutableStateOf(lbFsz.sp) }
                                    Text("Account", fontSize = lfs, color = c.textSecondary, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, modifier = Modifier.padding(start = 2.dp), onTextLayout = { r -> if (r.hasVisualOverflow && lfs.value > 7f) lfs = (lfs.value * 0.9f).sp })
                                }
                                // Fixed font size — long names WRAP to a second line
                                // instead of shrinking; the button never grows past its
                                // weighted height, so the icon is bumped up a bit to stay
                                // visually balanced against 2-line text.
                                CustomOutlinedButton(modifier = Modifier.fillMaxWidth().weight(0.64f), borderColor = acctColor, onClick = { showWalletPicker = true }) {
                                    WalletIconGlyph(iconKey = acctIconKey, fallback = acctIcon, tint = acctColor, size = icSz * 1.15f)
                                    Spacer(Modifier.width(6.dp))
                                    Text(accountSelection.ifBlank { "Account" }, fontSize = inFsz.sp, lineHeight = (inFsz + 1f).sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = c.text, style = centeredBtnTextStyle, textAlign = TextAlign.Start, modifier = Modifier.weight(1f))
                                }
                            }
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                Box(modifier = Modifier.fillMaxWidth().weight(0.36f), contentAlignment = Alignment.CenterStart) {
                                    var lfs by remember(scale) { mutableStateOf(lbFsz.sp) }
                                    Text("Category", fontSize = lfs, color = c.textSecondary, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, modifier = Modifier.padding(start = 2.dp), onTextLayout = { r -> if (r.hasVisualOverflow && lfs.value > 7f) lfs = (lfs.value * 0.9f).sp })
                                }
                                CustomOutlinedButton(modifier = Modifier.fillMaxWidth().weight(0.64f), borderColor = catColor, onClick = { showCategoryPicker = true }) {
                                    Icon(catIcon, null, tint = catColor, modifier = Modifier.size(icSz * 1.15f))
                                    Spacer(Modifier.width(6.dp))
                                    Text(selectedCategory?.displayName ?: "Category", fontSize = inFsz.sp, lineHeight = (inFsz + 1f).sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = c.text, style = centeredBtnTextStyle, textAlign = TextAlign.Start, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Landscape-only compact row: Account + Category shown icon-only (no
                    // text label, no "Account"/"Category" captions — just the picker icon)
                    // sitting side by side, together forming the left half of the row; the
                    // Notes box forms the other half. All three boxes share the row's full
                    // height, so they render at identical size.
                    @Composable
                    fun AccountCategoryNotesRow(modifier: Modifier) {
                        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CustomOutlinedButton(modifier = Modifier.weight(1f).fillMaxHeight(), borderColor = acctColor, onClick = { showWalletPicker = true }) {
                                    WalletIconGlyph(iconKey = acctIconKey, fallback = acctIcon, tint = acctColor, size = icSz)
                                }
                                CustomOutlinedButton(modifier = Modifier.weight(1f).fillMaxHeight(), borderColor = catColor, onClick = { showCategoryPicker = true }) {
                                    Icon(catIcon, contentDescription = "Category", tint = catColor, modifier = Modifier.size(icSz))
                                }
                            }
                            // reserveTopClearance = false — this Notes box sits in a Row
                            // right beside the Account/Category icon buttons, all sharing
                            // the exact same fillMaxHeight() slot; reserving the usual
                            // label clearance here would shrink ONLY this box, making it
                            // visibly shorter than its row-mates.
                            CompactTextField(value = notesStr, onValueChange = { notesStr = it }, placeholder = "Notes", modifier = Modifier.weight(1f).fillMaxHeight(), singleLine = false, maxLines = 3, reserveTopClearance = false)
                        }
                    }

                    @Composable
                    fun AmountDisplay(modifier: Modifier) {
                        Surface(shape = RoundedCornerShape(8.dp), border = BorderStroke(1.5.dp, amountColor.copy(0.5f)), color = Color.Transparent, modifier = modifier) {
                            Row(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    if (hasOp) Text(calcExpr, fontSize = (11f * scale).coerceAtLeast(9f).sp, color = c.textSecondary, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    var amtFs by remember(calcExpr, calcResult, scale) { mutableStateOf((amtFszBase * scale).coerceAtLeast(14f).sp) }
                                    Text(when { calcResult != null -> "₹ ${formatCalcNum(calcResult)}"; calcExpr.isEmpty() -> "₹ 0"; else -> "₹ $calcExpr" }, fontSize = amtFs, fontWeight = FontWeight.Bold, color = amountColor, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, onTextLayout = { r -> if (r.hasVisualOverflow && amtFs.value > 12f) amtFs = (amtFs.value * 0.85f).sp })
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(modifier = Modifier.size(bsSz).clip(RoundedCornerShape(8.dp)).background(c.accent.copy(0.12f)).combinedClickable(onClick = { onCalcKey("⌫") }, onLongClick = { onCalcKey("C") }), contentAlignment = Alignment.Center) {
                                    Text("⌫", fontSize = (bsSz.value * 0.44f).sp, fontWeight = FontWeight.Bold, color = c.accent)
                                }
                            }
                        }
                    }

                    // ── Calculator — gets a guaranteed proportional share of the height,
                    // exactly like every other row above it (weight-based, never "leftover").
                    // Key labels auto-shrink on overflow (the same proven pattern used by
                    // ShrinkingSingleLineText elsewhere) so they ALWAYS fit their cell,
                    // regardless of any estimation error in the initial font-size guess.
                    @Composable
                    fun Calculator(modifier: Modifier) {
                        BoxWithConstraints(modifier = modifier) {
                            val kH = maxHeight / 4
                            val kW = maxWidth / 4
                            val kNumFsInit = (minOf(kH.value * 0.32f, kW.value * 0.36f)).coerceIn(10f, 22f)
                            val kOpFsInit  = (minOf(kH.value * 0.36f, kW.value * 0.40f)).coerceIn(11f, 24f)
                            Column(modifier = Modifier.fillMaxSize()) {
                                calcRowDef.forEach { row ->
                                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                        row.forEach { (key, role) ->
                                            val kBg  = if (role == "op") c.accent.copy(0.09f) else Color.Transparent
                                            val kClr = if (role == "op") c.accent else c.text
                                            val kBdr = if (role == "op") BorderStroke(0.5.dp, c.accent.copy(0.5f)) else BorderStroke(0.5.dp, c.text.copy(0.22f))
                                            Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(1.5.dp).clip(RoundedCornerShape(4.dp)).background(kBg).border(kBdr, RoundedCornerShape(4.dp)).clickable { onCalcKey(key) }, contentAlignment = Alignment.Center) {
                                                var fs by remember(kH, kW, role) { mutableStateOf((if (role == "num") kNumFsInit else kOpFsInit).sp) }
                                                Text(key, fontSize = fs, fontWeight = if (role == "num") FontWeight.Medium else FontWeight.Bold, color = kClr, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, onTextLayout = { r -> if (r.hasVisualOverflow && fs.value > 8f) fs = (fs.value * 0.85f).sp })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Landscape gets its own compact 2-column layout (right: amount +
                    // calculator, left: everything else) so the calculator doesn't get
                    // squeezed to an unusable size under short landscape heights. Portrait
                    // keeps the original single-column proportional layout completely
                    // untouched below — this flag (computed earlier, alongside `scale`)
                    // only decides WHICH branch renders.

                    if (isLandscape) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Left column — header, type toggle, payee, date/time, and the
                            // compact icon-only account/category + notes row. Extra spacing
                            // (gap * 1.4) between rows here specifically, as requested.
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(gap * 1.4f + 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().weight(1.05f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxHeight().aspectRatio(1f).clip(CircleShape).clickable(onClick = onDismiss),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(28.dp))
                                    }
                                    Text("Log Cashflow", fontWeight = FontWeight.Bold, fontSize = (titleFszBase * scale).coerceAtLeast(titleFszFloor).sp, color = c.text, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Box(
                                        modifier = Modifier.fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(c.accent.copy(alpha = 0.15f)).clickable(enabled = resolvedAmount > 0.0) {
                                            val cleanTitle = if (title.isBlank()) "${selectedCategory?.displayName ?: categorySelection} Log" else title
                                            viewModel.saveLastUsedAccount(accountSelection)
                                            viewModel.saveLastUsedCategory(transactionType, categorySelection)
                                            onConfirm(cleanTitle, resolvedAmount, categorySelection, transactionType, makeNoteWithAccount(notesStr, accountSelection), selectedTimestamp)
                                        }.padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Save", fontWeight = FontWeight.Bold, color = c.accent, fontSize = (saveFszBase * scale).coerceAtLeast(saveFszFloor).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                TypeToggle(modifier = Modifier.fillMaxWidth().weight(1.0f))
                                // Weight trimmed 1.3f→1.15f, as requested (a little smaller).
                                CompactTextField(value = title, onValueChange = { title = it }, placeholder = "Payee / Merchant", modifier = Modifier.fillMaxWidth().weight(1.15f), showNewBadge = isNewPayee, contentFontSizeSp = payeeFsz)
                                // Weight trimmed 1.0f→0.85f, as requested (a little smaller).
                                DateTimeRow(modifier = Modifier.fillMaxWidth().weight(0.85f), fontSize = dtFsz)
                                // Account + Category (icon-only, side by side) form one half
                                // of this row; Notes forms the other half — all same height.
                                // Weight trimmed further, 1.0f→0.85f, as requested.
                                AccountCategoryNotesRow(modifier = Modifier.fillMaxWidth().weight(0.85f))
                            }
                            // Right column — amount display on top, calculator filling the
                            // rest. Amount's weight was trimmed from 1.6f to 1.15f (closer to
                            // one calculator row's share) since it was reported too big; the
                            // freed space goes to the calculator instead.
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(gap)
                            ) {
                                AmountDisplay(modifier = Modifier.fillMaxWidth().weight(1.15f))
                                Calculator(modifier = Modifier.fillMaxWidth().weight(4.65f).padding(bottom = 2.dp))
                            }
                        }
                    } else {
                    // ── Portrait layout — every section below gets a weight() proportional
                    // to its natural size at full height; as totalH shrinks, ALL sections —
                    // including the calculator — shrink together in lockstep. Nothing
                    // scrolls, nothing is ever pushed off-screen, and the calculator's
                    // bottom row can never be clipped because its slot is guaranteed by the
                    // same weight system as everything else, not "whatever space happens to
                    // be left over".
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        // Close / Title / Save — now weighted like everything else instead
                        // of a fixed-height Surface sitting outside the proportional system.
                        // Weight bumped 0.9f→1.05f for a bigger title bar, as requested.
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1.05f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.fillMaxHeight().aspectRatio(1f).clip(CircleShape).clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(20.dp))
                            }
                            Text("Log Cashflow", fontWeight = FontWeight.Bold, fontSize = (titleFszBase * scale).coerceAtLeast(titleFszFloor).sp, color = c.text, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(
                                modifier = Modifier.fillMaxHeight().clip(RoundedCornerShape(8.dp)).clickable(enabled = resolvedAmount > 0.0) {
                                    val cleanTitle = if (title.isBlank()) "${selectedCategory?.displayName ?: categorySelection} Log" else title
                                    viewModel.saveLastUsedAccount(accountSelection)
                                    viewModel.saveLastUsedCategory(transactionType, categorySelection)
                                    onConfirm(cleanTitle, resolvedAmount, categorySelection, transactionType, makeNoteWithAccount(notesStr, accountSelection), selectedTimestamp)
                                }.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Save", fontWeight = FontWeight.Bold, color = c.accent, fontSize = (saveFszBase * scale).coerceAtLeast(saveFszFloor).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        TypeToggle(modifier = Modifier.fillMaxWidth().weight(1.0f))
                        // Dedicated bigger font (payeeFsz) — Date/Time below intentionally
                        // keeps the smaller shared `inFsz` so it doesn't grow along with it.
                        // Weight also bumped slightly (1.18f → 1.3f) so the box stays just a
                        // little bigger than the Date/Time row (weight 1.0f), not equal to it.
                        CompactTextField(value = title, onValueChange = { title = it }, placeholder = "Payee / Merchant", modifier = Modifier.fillMaxWidth().weight(1.3f), showNewBadge = isNewPayee, contentFontSizeSp = payeeFsz)
                        // Pill-shaped, matches Update Transaction's date/time boxes; still
                        // shrinks proportionally since it's weight-based like everything else.
                        DateTimeRow(modifier = Modifier.fillMaxWidth().weight(1.0f))
                        // Bumped from 1.5f to 1.7f (together with the internal 0.68f button
                        // split) so the Account/Category pickers render close to Update
                        // Transaction's 44dp button height without looking oversized.
                        AccountCategoryRow(modifier = Modifier.fillMaxWidth().weight(1.7f))
                        // Notes gets a taller, ~3-row box for multi-line notes.
                        CompactTextField(value = notesStr, onValueChange = { notesStr = it }, placeholder = "Notes (Optional)", modifier = Modifier.fillMaxWidth().weight(2.3f), singleLine = false, maxLines = 3)
                        // Weight matches a single calculator row's share (7.0f / 4 rows =
                        // 1.75f) instead of an arbitrary value.
                        AmountDisplay(modifier = Modifier.fillMaxWidth().weight(1.75f))
                        // No top padding here — the Column's own spacedBy(gap) already
                        // supplies the gap above the calculator. The Compose BOM bump to
                        // 2025.08.00 fixed the Dialog WindowInsets bug (see repo memory),
                        // so safeDrawingPadding() on the outer Column now correctly clears
                        // the nav bar — only a tiny 2dp buffer is kept for visual breathing room.
                        Calculator(modifier = Modifier.fillMaxWidth().weight(7.0f).padding(bottom = 2.dp))
                    }
                    }               // end if/else (landscape/portrait)
                }               // end content BoxWithConstraints
            }                   // end Column(fillMaxSize) inside Surface
        }                       // end Surface(fillMaxSize)
    }                           // end Dialog


    if (showCategoryPicker) {
        CategorySelectionDialog(
            categories = filteredCats,
            selectedCategoryName = categorySelection,
            clearCategoryName = if (transactionType == "INCOME") "INCOME_OTHERS" else "OTHERS",
            onSelect = {
                categorySelection = it
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
            addActionLabel = "Add New Category",
            onAddAction = {
                showCategoryPicker = false
                showQuickAddCategory = true
            }
        )
    }

    if (showWalletPicker) {
        WalletSelectionDialog(
            walletOptions = selectablesWallets.map { walletName -> Triple(walletName, accounts.find { it.name == walletName }?.type, accounts.find { it.name == walletName }?.iconName) },
            selectedWallet = accountSelection,
            onSelect = {
                accountSelection = it
                showWalletPicker = false
            },
            onDismiss = { showWalletPicker = false },
            addActionLabel = "Add New Account",
            onAddAction = {
                showWalletPicker = false
                showQuickAddAccount = true
            }
        )
    }

    if (showQuickAddAccount) {
        QuickAddAccountDialog(
            onDismiss = { showQuickAddAccount = false },
            onAdd = { name, balance, type, lastFour, openingBalanceTimestamp ->
                val cleanName = name.trim()
                viewModel.addAccount(cleanName, balance, type, lastFour, openingBalanceTimestamp)
                accountSelection = cleanName
                showQuickAddAccount = false
            }
        )
    }

    if (showQuickAddCategory) {
        QuickAddCategoryDialog(
            defaultType = transactionType,
            onDismiss = { showQuickAddCategory = false },
            onAdd = { name, type, iconName, colorHex, initialBudget ->
                val cleanName = name.trim()
                showQuickAddCategory = false
                // Switch selection only once the category is actually written and visible
                // globally (this dialog's own `customCats` flow, the Budgets screen, and
                // every other picker all observe the same DB-backed flow) — avoids a brief
                // "nothing selected" flash from racing the async write.
                viewModel.addCustomCategory(cleanName, iconName, colorHex, type, onComplete = {
                    categorySelection = cleanName
                })
                if (type == "EXPENSE" && initialBudget > 0.0) {
                    viewModel.saveBudget(cleanName, cleanName, initialBudget)
                }
            }
        )
    }
}

@Composable
private fun FullScreenEditorDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable () -> Unit
) {
    val c = LocalAppColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        Surface(modifier = Modifier.fillMaxSize(), color = c.dialogBg) {
            // safeDrawingPadding on the column handles ALL insets (status bar, nav bar,
            // display cutout) in a single modifier, preventing double-counting and
            // avoiding lateral shifts in landscape mode.
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Surface(shadowElevation = 4.dp, color = c.dialogBg) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text)
                        }
                        Text(
                            title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = c.text,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        // Action area — caller injects Delete + Save icons here
                        actions()
                    }
                }
                HorizontalDivider(color = c.divider)
                // Content column — minimal trailing space (last item visibility only).
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    content()
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun AdaptiveEditorDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable () -> Unit
) {
    val c = LocalAppColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 520.dp)
                    .heightIn(max = maxHeight * 0.90f),
                color = c.dialogBg,
                border = c.dialogOutline?.let { BorderStroke(1.dp, it) },
                shape = RoundedCornerShape(16.dp)
            ) {
                Column {
                    // ── Header ──────────────────────────────────
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                            .heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = c.text, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text)
                        }
                    }
                    HorizontalDivider(color = c.divider)
                    // ── Scrollable fields ────────────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content
                    )
                    HorizontalDivider(color = c.divider)
                    // ── Action row ───────────────────────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        actions()
                    }
                }
            }
        }
    }
}

/** Small popup shown when a transaction row is tapped in a full-screen detail dialog
 * (Account Details, Category Details) — offers Duplicate / Edit / Delete instead of
 * jumping straight into editing. Edit/Delete are wired by the caller via [onEdit]/[onDelete]
 * so each screen can reuse its own existing EditTransactionDialog + delete-confirm flow.
 * [amountFormat] is the caller's ₹-less amount format, so the amount matches its window. */
@Composable
fun TransactionOptionsPopup(
    tx: TransactionEntry,
    customCategories: List<CustomCategory>,
    amountFormat: DecimalFormat,
    onDismiss: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val c = LocalAppColors.current
    val isTransfer = tx.type == "TRANSFER"
    val isSync = tx.type == "BALANCE_UPDATE"
    val transferColor = Color(0xFF3B82F6)
    val resolvedCat = CategoryResolver.resolve(tx.category, customCategories)
    val catColor = when { isSync -> c.textTertiary; isTransfer -> transferColor; else -> resolvedCat.color }
    val catIcon = when { isSync -> Icons.Default.Autorenew; isTransfer -> Icons.Default.SwapHoriz; else -> resolvedCat.icon }
    val amountColor = when {
        isSync -> c.textTertiary
        isTransfer -> transferColor
        tx.type == "INCOME" -> c.income
        tx.type == "EXPENSE" -> c.expense
        else -> c.text
    }
    val amountSign = when { isTransfer -> "\u21c4 "; tx.type == "INCOME" -> "+"; tx.type == "EXPENSE" -> "-"; else -> "" }
    val userNote = userNoteFrom(tx.note)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = c.dialogBg,
            border = c.dialogOutline?.let { BorderStroke(1.dp, it) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Surface(shape = CircleShape, color = catColor.copy(alpha = 0.15f), modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(catIcon, contentDescription = null, tint = catColor, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(tx.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (isTransfer) "Transfer" else if (isSync) "Balance Sync" else resolvedCat.displayName,
                            fontSize = 11.sp, color = catColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        AmountText(
                            "$amountSign\u20b9${amountFormat.format(tx.amount)}",
                            fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = amountColor, maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(tx.timestamp)), fontSize = 10.sp, color = c.textSecondary, maxLines = 1)
                    }
                }
                if (userNote.isNotBlank()) {
                    HorizontalDivider(color = c.divider)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Notes, contentDescription = "Note", tint = c.textTertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(userNote, fontSize = 12.sp, color = c.text.copy(alpha = 0.85f), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                    }
                }
                HorizontalDivider(color = c.divider)
                listOf(
                    Triple("Duplicate", Icons.Default.ContentCopy, onDuplicate),
                    Triple("Edit", Icons.Default.Edit, onEdit),
                    Triple("Delete", Icons.Default.Delete, onDelete)
                ).forEach { (label, icon, action) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { action(); onDismiss() }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = label, tint = if (label == "Delete") c.expense else c.text, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (label == "Delete") c.expense else c.text)
                    }
                }
            }
        }
    }
}

/** Dialog to update an existing transaction.
 * Supports type change, amount edit, category/account reassignment,
 * note editing, timestamp change, and optional batch-apply to all
 * same-payee transactions.
 */
@Composable
fun EditTransactionDialog(
    tx: TransactionEntry,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onConfirm: (TransactionEntry, Boolean) -> Unit
) {
    val c = LocalAppColors.current
    var title by remember { mutableStateOf(tx.title) }
    var amountStr by remember { mutableStateOf(if (tx.amount == kotlin.math.floor(tx.amount)) tx.amount.toLong().toString() else tx.amount.toString()) }
    var editType by remember { mutableStateOf(tx.type) }
    var categorySelection by remember {
        mutableStateOf(if (tx.category.equals("INCOME", ignoreCase = true)) "SALARY" else tx.category)
    }
    var accountSelection by remember { mutableStateOf(tx.getAccountName()) }
    var notesStr by remember {
        // Show only user-written content — all internal tags ([Acc:], [To:], [T:A], [IncRef:]) stripped
        mutableStateOf(userNoteFrom(tx.note))
    }
    var showSmsBody by remember { mutableStateOf(false) }
    var selectedTimestamp by remember { mutableStateOf(tx.timestamp) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var showToWalletPicker by remember { mutableStateOf(false) }
    var toAccountSelection by remember { mutableStateOf(tx.getTransferDestName() ?: "") }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showQuickAddAccount by remember { mutableStateOf(false) }
    var showQuickAddCategory by remember { mutableStateOf(false) }
    var applyToAllPayees by remember { mutableStateOf(false) }

    val customCats by viewModel.allCustomCategories.collectAsStateWithLifecycle(emptyList())
    val allCategories = CategoryResolver.getAll(customCats)
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val selectablesWallets = accounts.map { it.name }
    val isNoCategoryType = editType == "TRANSFER" || editType == "BALANCE_UPDATE" || editType == "DUPLICATE"
    val filteredCats = when (editType) {
        "INCOME" -> allCategories.filter { it.type == "INCOME" }
        else -> allCategories.filter { it.type == "EXPENSE" }
    }
    val selectedCategory = filteredCats.firstOrNull { it.name == categorySelection }
        ?: allCategories.firstOrNull { it.name == categorySelection }

    FullScreenEditorDialog(
        title = "Update Transaction",
        onDismiss = onDismiss,
        actions = {
            // Delete (trash icon) + Save (text button) in title bar.
            // The confirmation prompt for this action lives in the caller (the outer
            // `selectedTxForEdit?.let` block in MainAppScreen already shows an "Are you
            // sure?" AlertDialog before calling viewModel.deleteTransaction), so tapping
            // this icon must invoke onDelete() directly — an extra confirmation dialog
            // here previously meant the user had to confirm the deletion TWICE.
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete transaction", tint = c.expense)
            }
            TextButton(
                onClick = {
                    val dAmt = amountStr.toDoubleOrNull() ?: 0.0
                    // Balance Sync/BALANCE_UPDATE snapshots can legitimately be negative
                    // (e.g. a Credit Card's outstanding-debt snapshot is stored as a
                    // negative amount) — requiring >= 0.0 here silently blocked saving
                    // ANY edit to an already-negative balance update record (even one that
                    // only touched the title/date and never the amount), with no error
                    // shown to the user. Any parsed amount is valid for this type.
                    if ((if (editType == "BALANCE_UPDATE") true else dAmt > 0.0) && title.isNotBlank()) {
                        onConfirm(
                            tx.copy(
                                title = title,
                                amount = dAmt,
                                category = categorySelection,
                                type = editType,
                                timestamp = selectedTimestamp,
                                note = if (editType == "TRANSFER") {
                                    val userNote = userNoteFrom(notesStr.ifBlank { null })
                                    "[Acc: $accountSelection] [To: $toAccountSelection]${if (userNote.isNotBlank()) " $userNote" else ""}"
                                } else {
                                    rebuildNote(notesStr.ifBlank { null }, accountSelection, tx.note)
                                }
                            ),
                            applyToAllPayees
                        )
                    }
                }
            ) { Text("Save", fontWeight = FontWeight.Bold, color = c.accent, fontSize = 15.sp) }
        },
        content = {
                val amountColor = when (editType) {
                    "EXPENSE" -> c.expense
                    "INCOME" -> c.income
                    "DUPLICATE" -> c.textSecondary
                    else -> c.accent
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (₹)", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = amountColor
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = amountColor, unfocusedTextColor = amountColor,
                        focusedBorderColor = amountColor, unfocusedBorderColor = amountColor.copy(0.5f),
                        focusedLabelColor = amountColor, unfocusedLabelColor = amountColor.copy(0.7f)
                        // NOTE: deliberately no focused/unfocusedContainerColor override — a
                        // non-transparent container makes Material3 paint the floating
                        // label's border-cutout backdrop in a fixed default color instead of
                        // blending with the dialog background, producing a mismatched white
                        // patch behind "Amount" that the other fields (which stay fully
                        // transparent) don't have.
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Text("TRANSACTION TYPE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("EXPENSE", "INCOME", "TRANSFER", "DUPLICATE", "BALANCE_UPDATE").forEach { t ->
                            val sel = editType == t
                            val tLabel = when (t) { "BALANCE_UPDATE" -> "BAL"; "DUPLICATE" -> "DUP"; "TRANSFER" -> "XFR"; else -> t.take(3) }
                            Surface(
                                color = if (sel) c.accent.copy(0.15f) else Color.Transparent,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (sel) c.accent else c.divider),
                                modifier = Modifier.weight(1f).clickable { editType = t }
                            ) {
                                Text(tLabel, fontSize = 9.sp, color = if (sel) c.accent else c.textSecondary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Payee / Merchant", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.text, focusedBorderColor = c.accent, focusedLabelColor = c.accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                TransactionDateTimePicker(
                    selectedTimestamp = selectedTimestamp,
                    onTimestampChange = { selectedTimestamp = it }
                )

                val editAccType = accounts.find { it.name == accountSelection }?.type
                val editAccIconOverride = accounts.find { it.name == accountSelection }?.iconName
                val editAccColor = when (editAccType) { "CASH" -> c.income; "BANK" -> c.accent; "CREDIT_CARD" -> c.expense; "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> c.accent }
                // Fixed font size — long names WRAP to a second line instead of shrinking
                // the font, and the button itself never grows past its 44dp height; the
                // icon is a little bigger to stay visually balanced against 2-line text.
                val acctCatFontSize = 13.sp
                val acctCatIconSize = 20.dp
                when {
                    editType == "TRANSFER" -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("From Account", fontSize = 11.sp, color = c.textSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
                                OutlinedButton(onClick = { showWalletPicker = true }, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, editAccColor.copy(0.4f)), modifier = Modifier.fillMaxWidth().height(44.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                                    WalletIconGlyph(iconKey = editAccIconOverride, fallback = walletIconFor(accountSelection, editAccType, editAccIconOverride), tint = editAccColor, size = acctCatIconSize); Spacer(Modifier.width(6.dp))
                                    Text(accountSelection.ifBlank { "Account" }, fontSize = acctCatFontSize, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = c.text, textAlign = TextAlign.Start, modifier = Modifier.weight(1f))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("To Account", fontSize = 11.sp, color = c.textSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
                                val toAccType = accounts.find { it.name == toAccountSelection }?.type
                                val toAccIconOverride = accounts.find { it.name == toAccountSelection }?.iconName
                                val toAccColor = when (toAccType) { "CASH" -> c.income; "BANK" -> c.accent; "CREDIT_CARD" -> c.expense; "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> c.accent }
                                OutlinedButton(onClick = { showToWalletPicker = true }, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, toAccColor.copy(0.4f)), modifier = Modifier.fillMaxWidth().height(44.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                                    WalletIconGlyph(iconKey = toAccIconOverride, fallback = walletIconFor(toAccountSelection, toAccType, toAccIconOverride), tint = toAccColor, size = acctCatIconSize); Spacer(Modifier.width(6.dp))
                                    Text(toAccountSelection.ifBlank { "Select" }, fontSize = acctCatFontSize, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = c.text, textAlign = TextAlign.Start, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    !isNoCategoryType -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Account", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
                                OutlinedButton(onClick = { showWalletPicker = true }, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, editAccColor.copy(0.4f)), modifier = Modifier.fillMaxWidth().height(44.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                                    WalletIconGlyph(iconKey = editAccIconOverride, fallback = walletIconFor(accountSelection, editAccType, editAccIconOverride), tint = editAccColor, size = acctCatIconSize); Spacer(Modifier.width(6.dp))
                                    Text(accountSelection.ifBlank { "Account" }, fontSize = acctCatFontSize, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = c.text, textAlign = TextAlign.Start, modifier = Modifier.weight(1f))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Category", fontSize = 11.sp, color = c.textSecondary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
                                val catColor = selectedCategory?.color ?: c.accent
                                val catIcon = selectedCategory?.icon ?: Icons.Default.Category
                                OutlinedButton(onClick = { showCategoryPicker = true }, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, catColor.copy(0.4f)), modifier = Modifier.fillMaxWidth().height(44.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                                    Icon(catIcon, null, tint = catColor, modifier = Modifier.size(acctCatIconSize)); Spacer(Modifier.width(6.dp))
                                    Text(selectedCategory?.displayName ?: "Category", fontSize = acctCatFontSize, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = c.text, textAlign = TextAlign.Start, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    else -> PickerButton("Account", accountSelection, walletIconFor(accountSelection, editAccType, editAccIconOverride), editAccColor) { showWalletPicker = true }
                }

                OutlinedTextField(
                    value = notesStr,
                    onValueChange = { notesStr = it },
                    label = { Text("Note (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.text, focusedBorderColor = c.accent, focusedLabelColor = c.accent,
                        unfocusedTextColor = c.text, unfocusedBorderColor = c.accent.copy(0.35f)
                    ),
                    // Roughly 3 rows tall by default (instead of 1), and free to grow up to
                    // 6 rows for longer notes — sized relative to what's actually available
                    // rather than a fixed single line.
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                // SMS Body — hidden by default, tap to reveal
                if (!tx.smsBody.isNullOrBlank()) {
                    Surface(
                        onClick = { showSmsBody = !showSmsBody },
                        shape = RoundedCornerShape(8.dp),
                        color = c.surfaceVariant,
                        border = BorderStroke(1.dp, c.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "SMS Body",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.textSecondary
                                )
                                Icon(
                                    if (showSmsBody) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (showSmsBody) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    tx.smsBody ?: "",
                                    fontSize = 11.sp,
                                    color = c.textSecondary,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                // Apply-to-all-payees toggle (opt-in, only for EXPENSE/INCOME when category is not OTHERS)
                if (!isNoCategoryType && title.isNotBlank() && !categorySelection.equals("OTHERS", ignoreCase = true)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.textTertiary.copy(alpha = 0.06f))
                            .border(1.dp, c.divider, RoundedCornerShape(8.dp))
                            .clickable { applyToAllPayees = !applyToAllPayees }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Same category to all '${title.ifBlank { "..." }}' entries", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                        }
                        Switch(
                            checked = applyToAllPayees,
                            onCheckedChange = { applyToAllPayees = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = c.accent, checkedTrackColor = c.accent.copy(alpha = 0.4f))
                        )
                    }
                }
        }
    )

    if (showWalletPicker) {
        WalletSelectionDialog(
            walletOptions = selectablesWallets.map { walletName -> Triple(walletName, accounts.find { it.name == walletName }?.type, accounts.find { it.name == walletName }?.iconName) },
            selectedWallet = accountSelection,
            onSelect = {
                accountSelection = it
                showWalletPicker = false
            },
            onDismiss = { showWalletPicker = false },
            addActionLabel = "Add New Account",
            onAddAction = {
                showWalletPicker = false
                showQuickAddAccount = true
            }
        )
    }

    if (showToWalletPicker) {
        WalletSelectionDialog(
            walletOptions = selectablesWallets.map { walletName -> Triple(walletName, accounts.find { it.name == walletName }?.type, accounts.find { it.name == walletName }?.iconName) },
            selectedWallet = toAccountSelection,
            onSelect = {
                toAccountSelection = it
                showToWalletPicker = false
            },
            onDismiss = { showToWalletPicker = false }
        )
    }

    if (showCategoryPicker) {
        CategorySelectionDialog(
            categories = filteredCats,
            selectedCategoryName = categorySelection,
            clearCategoryName = if (editType == "INCOME") "INCOME_OTHERS" else "OTHERS",
            onSelect = {
                categorySelection = it
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
            addActionLabel = "Add New Category",
            onAddAction = {
                showCategoryPicker = false
                showQuickAddCategory = true
            }
        )
    }

    if (showQuickAddAccount) {
        QuickAddAccountDialog(
            onDismiss = { showQuickAddAccount = false },
            onAdd = { name, balance, type, lastFour, openingBalanceTimestamp ->
                val cleanName = name.trim()
                viewModel.addAccount(cleanName, balance, type, lastFour, openingBalanceTimestamp)
                accountSelection = cleanName
                showQuickAddAccount = false
            }
        )
    }

    if (showQuickAddCategory) {
        QuickAddCategoryDialog(
            defaultType = tx.type,
            onDismiss = { showQuickAddCategory = false },
            onAdd = { name, type, iconName, colorHex, initialBudget ->
                val cleanName = name.trim()
                showQuickAddCategory = false
                // Same fix as AddTransactionDialog — switch selection only after the write
                // actually completes, so it's guaranteed globally visible immediately
                // (Budgets screen, other pickers, etc. all read the same DB-backed flow).
                viewModel.addCustomCategory(cleanName, iconName, colorHex, type, onComplete = {
                    categorySelection = cleanName
                })
                if (type == "EXPENSE" && initialBudget > 0.0) {
                    viewModel.saveBudget(cleanName, cleanName, initialBudget)
                }
            }
        )
    }
}

/** Reusable date + time picker row using native Android pickers.
 * Themed to match the current light/dark mode.
 */
@Composable
fun TransactionDateTimePicker(
    selectedTimestamp: Long,
    onTimestampChange: (Long) -> Unit,
    label: String = "Transaction Date & Time"
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    // Use a themed context so the native pickers match the app's light/dark mode and
    // AM/PM buttons get proper selection highlight (Material Light gives white bg + coloured chip).
    val isDark = isSystemInDarkTheme()
    val dialogContext = remember(isDark, context) {
        android.view.ContextThemeWrapper(
            context,
            if (isDark) android.R.style.Theme_Material_Dialog
            else        android.R.style.Theme_Material_Light_Dialog
        )
    }
    val dateLabel = remember(selectedTimestamp) {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(selectedTimestamp))
    }
    val timeLabel = remember(selectedTimestamp) {
        SystemDateFormat.getTimeFormat(context).format(Date(selectedTimestamp))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val calendar = Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                    DatePickerDialog(
                        dialogContext,
                        { _, year, month, dayOfMonth ->
                            val updated = Calendar.getInstance().apply {
                                timeInMillis = selectedTimestamp
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            }
                            onTimestampChange(updated.timeInMillis)
                        },
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                    ).show()
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                border = BorderStroke(1.dp, c.accent.copy(0.45f)),
                modifier = Modifier.weight(1f)
            ) {
                ShrinkingSingleLineText(dateLabel, c.text, 14f, 9f, Modifier, FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = {
                    val calendar = Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                    TimePickerDialog(
                        dialogContext,
                        { _, hourOfDay, minute ->
                            val updated = Calendar.getInstance().apply {
                                timeInMillis = selectedTimestamp
                                set(Calendar.HOUR_OF_DAY, hourOfDay)
                                set(Calendar.MINUTE, minute)
                            }
                            onTimestampChange(updated.timeInMillis)
                        },
                        calendar.get(Calendar.HOUR_OF_DAY),
                        calendar.get(Calendar.MINUTE),
                        false  // AM/PM (12-hour) mode
                    ).show()
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                border = BorderStroke(1.dp, c.accent.copy(0.45f)),
                modifier = Modifier.weight(1f)
            ) {
                ShrinkingSingleLineText(timeLabel, c.text, 14f, 9f, Modifier, FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PickerButton(
    label: String,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val c = LocalAppColors.current
    Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
        border = BorderStroke(1.dp, c.divider)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(title, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.Default.ExpandMore, contentDescription = label, tint = c.text.copy(alpha = 0.7f))
        }
    }
}

/** Outline for an AlertDialog drawn in the page color (see [AppColors.dialogOutline]); the 28dp
 *  corners match AlertDialog's default (extra large) shape. No outline in themes that don't need one. */
private fun Modifier.dialogOutline(c: AppColors): Modifier =
    c.dialogOutline?.let { border(1.dp, it, RoundedCornerShape(28.dp)) } ?: this

@Composable
private fun ModernDialogFrame(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalAppColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // BoxWithConstraints ties the dialog's max height to the ACTUAL available
        // screen space (with systemBarsPadding accounted for) instead of a hardcoded
        // dp cap. This guarantees a consistent margin/bottom-padding around the
        // dialog on every screen size — taller content (e.g. category icon grid)
        // no longer risks touching or overflowing the screen edge.
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                // The theme's pop-up color (the page background in Dark, not the navy surface) with
                // its outline, and no tonal elevation: Material 3 tints a surface equal to its scheme
                // surface with the primary color. The shadow keeps the depth.
                color = c.dialogBg,
                border = c.dialogOutline?.let { BorderStroke(1.dp, it) },
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 460.dp)
                    .heightIn(max = maxHeight * 0.88f)
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ── Header: colored icon avatar + title + circular close button ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = CircleShape, color = iconColor.copy(alpha = 0.15f), modifier = Modifier.size(40.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Surface(
                            shape = CircleShape,
                            color = c.text.copy(alpha = 0.06f),
                            modifier = Modifier.size(32.dp).clickable(onClick = onDismiss)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = c.divider)
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content
                    )
                    if (actions != null) {
                        HorizontalDivider(color = c.divider)
                        Row(
                            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            content = actions
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletSelectionDialog(
    walletOptions: List<Triple<String, String?, String?>>,
    selectedWallet: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    addActionLabel: String? = null,
    onAddAction: (() -> Unit)? = null
) {
    val c = LocalAppColors.current
    ModernDialogFrame(
        title = "Select Wallet",
        icon = Icons.Default.AccountBalanceWallet,
        iconColor = c.accent,
        onDismiss = onDismiss
    ) {
        walletOptions.forEach { (walletName, walletType, walletIconName) ->
            val active = selectedWallet == walletName
            val acctColor = when (walletType) {
                "CASH"        -> c.income
                "BANK"        -> c.accent
                "CREDIT_CARD" -> c.expense
                "WALLET"      -> Color(0xFFFF9800)
                else          -> c.accent
            }
            Surface(
                color = if (active) acctColor.copy(alpha = 0.15f) else c.text.copy(alpha = 0.04f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (active) acctColor else c.divider),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(walletName) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WalletIconGlyph(
                        iconKey = walletIconName,
                        fallback = walletIconFor(walletName, walletType, walletIconName),
                        tint = acctColor,
                        size = 24.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(walletName, color = if (active) acctColor else c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (active) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = acctColor, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (addActionLabel != null && onAddAction != null) {
            Surface(
                onClick = onAddAction,
                shape = RoundedCornerShape(16.dp),
                color = c.accent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, c.accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = CircleShape, color = c.accent.copy(alpha = 0.18f), modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(addActionLabel, color = c.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CategorySelectionDialog(
    categories: List<DisplayCategory>,
    selectedCategoryName: String,
    clearCategoryName: String = "OTHERS",
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    addActionLabel: String? = null,
    onAddAction: (() -> Unit)? = null
) {
    val c = LocalAppColors.current
    val sortedCategories = remember(categories) { categories.sortedBy { it.displayName } }
    val clearDisplayName = categories.firstOrNull { it.name.equals(clearCategoryName, ignoreCase = true) }?.displayName ?: clearCategoryName
    ModernDialogFrame(
        title = "Select Category",
        icon = Icons.Default.Category,
        iconColor = c.accent,
        onDismiss = onDismiss
    ) {
        // "None / Remove" row — resets to the type-appropriate default category
        val clearActive = selectedCategoryName.isBlank() || selectedCategoryName.equals(clearCategoryName, ignoreCase = true)
        Surface(
            color = if (clearActive) c.textTertiary.copy(alpha = 0.12f) else c.text.copy(alpha = 0.04f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (clearActive) c.textTertiary else c.divider),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(clearCategoryName) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.RemoveCircle, contentDescription = "None", tint = c.textTertiary, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Text("None / $clearDisplayName", color = c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        sortedCategories.forEach { category ->
            val active = selectedCategoryName == category.name
            Surface(
                color = if (active) category.color.copy(alpha = 0.15f) else c.text.copy(alpha = 0.04f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (active) category.color else c.divider),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(category.name) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = category.displayName,
                        tint = category.color,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(category.displayName, color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (active) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = category.color, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (addActionLabel != null && onAddAction != null) {
            Surface(
                onClick = onAddAction,
                shape = RoundedCornerShape(16.dp),
                color = c.accent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, c.accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = CircleShape, color = c.accent.copy(alpha = 0.18f), modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(addActionLabel, color = c.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/** Selectable wallet/account icons — shown in the Add/Edit Account dialog's icon picker.
 * The chosen key is stored in [com.example.data.Account.iconName]; [walletIconFor] looks it
 * up first, before falling back to the name/type heuristic. Material Icons has no actual
 * brand logos for card networks, so each option uses a distinct generic icon instead. */
val walletIconOptions: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, String>> = listOf(
    Triple("mastercard", Icons.Default.CreditCard, "Mastercard"),
    Triple("visa", Icons.Default.Payment, "Visa"),
    Triple("rupay", Icons.Default.CreditCard, "RuPay"),
    Triple("amex", Icons.Default.CreditScore, "Amex"),
    Triple("creditcard", Icons.Default.CreditCard, "Credit Card"),
    Triple("debitcard", Icons.Default.Payments, "Debit Card"),
    Triple("cash", Icons.Default.Money, "Cash"),
    Triple("bank", Icons.Default.AccountBalance, "Bank"),
    Triple("wallet", Icons.Default.AccountBalanceWallet, "Wallet"),
    Triple("savings", Icons.Default.Savings, "Savings")
)

private fun iconForWalletIconName(iconName: String?): androidx.compose.ui.graphics.vector.ImageVector? =
    if (iconName.isNullOrBlank()) null else walletIconOptions.firstOrNull { it.first == iconName }?.second

private fun walletIconFor(name: String, type: String?, iconOverride: String? = null): androidx.compose.ui.graphics.vector.ImageVector {
    iconForWalletIconName(iconOverride)?.let { return it }
    return when {
        type == "CASH" || name.contains("cash", ignoreCase = true) -> Icons.Default.Money
        type == "BANK" || name.contains("bank", ignoreCase = true) -> Icons.Default.AccountBalance
        type == "CREDIT_CARD" || type == "DEBIT_CARD" || name.contains("card", ignoreCase = true) -> Icons.Default.CreditCard
        type == "WALLET" || name.contains("wallet", ignoreCase = true) -> Icons.Default.AccountBalanceWallet
        else -> Icons.Default.AccountBalanceWallet
    }
}

/** Fixed representative color for each icon-picker option, shown in the ICON (OPTIONAL) grid
 * so unselected icons aren't all washed-out gray — mastercard/visa/rupay are drawn with their
 * own fixed brand colors inside [WalletIconGlyph] already, so they don't need an entry here. */
private fun walletIconIntrinsicColor(key: String): Color? = when (key) {
    "amex" -> Color(0xFF2E77BB)
    "creditcard" -> Color(0xFF8B5CF6)
    "debitcard" -> Color(0xFF0EA5E9)
    "cash" -> Color(0xFF16A34A)
    "bank" -> Color(0xFF3B82F6)
    "wallet" -> Color(0xFFFF9800)
    "savings" -> Color(0xFF14B8A6)
    else -> null
}

/** Renders the wallet/account icon, special-casing "mastercard" (drawn as the classic
 * overlapping red/orange circles), "visa" (bold navy "VISA" wordmark) and "rupay" (two-tone
 * "RuPay" wordmark) since Material Icons has no real card-network logos — every other key just
 * falls back to [fallback]. Only kicks in when the user has actually picked one of these keys
 * via the icon picker; the generic name/type heuristic result (passed in as [fallback]) is used
 * otherwise. */
@Composable
private fun WalletIconGlyph(iconKey: String?, fallback: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    when (iconKey) {
        "mastercard" -> Canvas(modifier = modifier.size(size)) {
            val r = this.size.minDimension * 0.34f
            val cy = this.size.height / 2f
            val leftCx = this.size.width / 2f - r * 0.55f
            val rightCx = this.size.width / 2f + r * 0.55f
            drawCircle(color = Color(0xFFEB001B), radius = r, center = Offset(leftCx, cy))
            drawCircle(color = Color(0xFFF79E1B), radius = r, center = Offset(rightCx, cy), alpha = 0.85f)
        }
        "visa" -> if (size < 16.dp) {
            // The "VISA" wordmark is illegible (and effectively invisible) at the tiny 9–10dp
            // sizes used for account chips throughout Records/Category/Budget lists — fall back
            // to a solid brand-navy chip there instead, and only draw the wordmark when there's
            // enough room to actually read it (icon picker, Account Details header, etc.).
            Box(modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.22f)).background(Color(0xFF1A1F71)))
        } else {
            Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
                Text(
                    "VISA",
                    color = Color(0xFF1A1F71),
                    fontWeight = FontWeight.Black,
                    fontSize = (size.value * 0.34f).sp,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    softWrap = false
                )
            }
        }
        "rupay" -> if (size < 20.dp) {
            // Same legibility problem as Visa above — draw the blue/green two-tone chip instead
            // of trying to cram "RuPay" into a near-invisible sliver of text.
            Row(modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.22f))) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(Color(0xFF0B4EA2)))
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(Color(0xFF13A538)))
            }
        } else {
            Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ru", color = Color(0xFF0B4EA2), fontWeight = FontWeight.Black, fontSize = (size.value * 0.30f).sp, letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false)
                    Text("Pay", color = Color(0xFF13A538), fontWeight = FontWeight.Black, fontSize = (size.value * 0.30f).sp, letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false)
                }
            }
        }
        else -> Icon(fallback, contentDescription = null, tint = tint, modifier = modifier.size(size))
    }
}

/** Picks a representative icon + color for a notification based on its title, so the
 * notification list has some visual rhythm instead of being plain text rows — mirrors how
 * native notification centers show a per-source icon. */
private fun notificationIconFor(title: String): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    val t = title.lowercase()
    return when {
        // First, because these titles can also say "SMS" or "card".
        t.contains("bill") || t.contains("upcoming") || t.contains("mandate") || t.contains("card payment") ||
            t == "marked as paid" || t == "marked as received" -> Icons.AutoMirrored.Filled.ReceiptLong to Color(0xFFD81B60)
        t.contains("category") -> Icons.Default.Category to Color(0xFF9C27B0)
        t.contains("balance") -> Icons.Default.AccountBalanceWallet to Color(0xFF0EA5E9)
        t.contains("budget") -> Icons.Default.PieChart to Color(0xFFFF9800)
        t.contains("sms") || t.contains("import") -> Icons.Default.Sms to Color(0xFF00897B)
        t.contains("account") -> Icons.Default.AccountBalance to Color(0xFF3B82F6)
        t.contains("transfer") -> Icons.Default.SwapHoriz to Color(0xFF7E57C2)
        t.contains("delet") -> Icons.Default.Delete to Color(0xFFE53935)
        else -> Icons.Default.Notifications to Color(0xFFF9A825)
    }
}

/** Native-feeling relative time for the notification list — "Just now" / "5m ago" / "3h ago"
 * / "Yesterday" / an absolute short date beyond that, instead of a raw timestamp string. */
private fun relativeTimeText(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diffMs = (now - timestamp).coerceAtLeast(0L)
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour
    return when {
        diffMs < minute -> "Just now"
        diffMs < hour -> "${diffMs / minute}m ago"
        diffMs < day -> "${diffMs / hour}h ago"
        diffMs < 2 * day -> "Yesterday"
        diffMs < 7 * day -> "${diffMs / day}d ago"
        else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestamp))
    }
}

@Composable
private fun QuickAddAccountDialog(
    onDismiss: () -> Unit,
    onAdd: (String, Double, String, String?, Long) -> Unit
) {
    val c = LocalAppColors.current
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("BANK") }
    var openingBalanceTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    val types = listOf("CASH", "BANK", "CREDIT_CARD", "DEBIT_CARD", "WALLET")
    val typeColor = when (type) { "CASH" -> c.income; "BANK" -> c.accent; "CREDIT_CARD" -> c.expense; "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> c.accent }

    ModernDialogFrame(
        title = "Add New Account",
        icon = walletIconFor(name, type),
        iconColor = typeColor,
        onDismiss = onDismiss,
        actions = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(percent = 50),
                border = BorderStroke(1.dp, c.text.copy(alpha = 0.2f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Button(
                onClick = {
                    onAdd(name, amount.toDoubleOrNull() ?: 0.0, type, name.filter { it.isDigit() }.takeLast(4).ifBlank { null }, openingBalanceTimestamp)
                },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("Add Account", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Account Name (e.g. SBI Bank)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.text,
                focusedBorderColor = c.accent,
                focusedLabelColor = c.accent
            ),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = { Text("Initial Ledger Balance (₹)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.text,
                focusedBorderColor = c.accent,
                focusedLabelColor = c.accent
            ),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        TransactionDateTimePicker(
            selectedTimestamp = openingBalanceTimestamp,
            onTimestampChange = { openingBalanceTimestamp = it },
            label = "Opening Balance Date & Time"
        )
        Column {
            Text("ACCOUNT CATEGORY / TYPE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                types.forEach { option ->
                    val active = option == type
                    val optColor = when (option) { "CASH" -> c.income; "BANK" -> c.accent; "CREDIT_CARD" -> c.expense; "DEBIT_CARD" -> Color(0xFF0EA5E9); "WALLET" -> Color(0xFFFF9800); else -> c.accent }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) optColor.copy(alpha = 0.15f) else c.text.copy(alpha = 0.04f))
                            .border(1.dp, if (active) optColor else c.divider, RoundedCornerShape(10.dp))
                            .clickable { type = option }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(option.replace("_", " "), color = if (active) optColor else c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddCategoryDialog(
    defaultType: String,
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, Double) -> Unit
) {
    val c = LocalAppColors.current
    val quickAddCtx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(defaultType) }
    var selectedIconName by remember { mutableStateOf(if (defaultType == "INCOME") "salary" else "others") }
    var selectedColorHex by remember { mutableStateOf(if (defaultType == "INCOME") "#4CAF50" else "#607D8B") }
    var selectedColor by remember { mutableStateOf(if (defaultType == "INCOME") Color(0xFF4CAF50) else Color(0xFF607D8B)) }
    var initialBudgetAmt by remember { mutableStateOf("") }
    val selectedIconVec = suitableIconsList.firstOrNull { it.first == selectedIconName }?.second ?: Icons.Default.Category

    ModernDialogFrame(
        title = "Add New Category",
        icon = selectedIconVec,
        iconColor = selectedColor,
        onDismiss = onDismiss,
        actions = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(percent = 50),
                border = BorderStroke(1.dp, c.text.copy(alpha = 0.2f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Button(
                onClick = {
                    if (name.isBlank()) {
                        Toast.makeText(quickAddCtx, "Enter a category name", Toast.LENGTH_SHORT).show()
                    } else {
                        onAdd(name, type, selectedIconName, selectedColorHex, initialBudgetAmt.toDoubleOrNull() ?: 0.0)
                    }
                },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("Add Category", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Category Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.text,
                focusedBorderColor = c.accent,
                focusedLabelColor = c.accent
            ),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("EXPENSE", "INCOME").forEach { option ->
                val active = option == type
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) c.accent.copy(alpha = 0.15f) else c.text.copy(alpha = 0.04f))
                        .border(1.dp, if (active) c.accent else c.divider, RoundedCornerShape(10.dp))
                        .clickable {
                            type = option
                            if (option == "INCOME") {
                                selectedIconName = "salary"
                                selectedColorHex = "#4CAF50"
                                selectedColor = Color(0xFF4CAF50)
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(option, color = if (active) c.accent else c.text, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        if (type == "EXPENSE") {
            OutlinedTextField(
                value = initialBudgetAmt,
                onValueChange = { initialBudgetAmt = it },
                label = { Text("Monthly Budget Limit (₹, Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = c.text,
                    focusedBorderColor = c.accent,
                    focusedLabelColor = c.accent
                ),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text("Select Icon", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Bold)
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
        ) {
            items(suitableIconsList) { (iconName, iconVec) ->
                val isSelected = selectedIconName == iconName
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            selectedIconName = iconName
                            val defColor = iconDefaultColor(iconName)
                            selectedColor = defColor
                            selectedColorHex = String.format("#%06X", defColor.toArgb() and 0xFFFFFF)
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) selectedColor.copy(alpha = 0.25f) else iconDefaultColor(iconName).copy(alpha = 0.12f),
                        border = BorderStroke(if (isSelected) 2.dp else 0.dp, if (isSelected) selectedColor else Color.Transparent),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = iconName,
                                tint = if (isSelected) selectedColor else iconDefaultColor(iconName),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = iconLabel(iconName),
                        fontSize = 7.sp,
                        color = if (isSelected) selectedColor else c.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Text("Select Color", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            items(categoryColorsList) { (hexStr, colorObj) ->
                val isSelected = selectedColorHex == hexStr
                Surface(
                    shape = CircleShape,
                    color = colorObj,
                    border = BorderStroke(2.dp, if (isSelected) c.text else Color.Transparent),
                    modifier = Modifier
                        .size(36.dp)
                        .clickable {
                            selectedColorHex = hexStr
                            selectedColor = colorObj
                        }
                ) {
                    if (isSelected) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = c.text,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Dialog offering Excel (.xlsx) and PDF export of all transactions. */
@Composable
fun ExportCsvDialog(
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val excelExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    viewModel.writeExcelToUri(context, uri)
                    Toast.makeText(context, "Excel exported successfully!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                } catch (e: Exception) {
                    Toast.makeText(context, "Excel export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val pdfExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    viewModel.writePdfToUri(context, uri)
                    Toast.makeText(context, "PDF exported successfully!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                } catch (e: Exception) {
                    Toast.makeText(context, "PDF export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    ModernDialogFrame(
        title = "Export Financial Records",
        icon = Icons.Default.Upload,
        iconColor = c.accent,
        onDismiss = onDismiss,
        actions = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(percent = 50),
                border = BorderStroke(1.dp, c.text.copy(alpha = 0.2f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("Dismiss", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Button(
                onClick = {
                    // Real OOXML .xlsx (zip container with proper worksheet/table parts) —
                    // this now matches the actual file content and MIME type, fixing it
                    // failing to open correctly in Google Drive's viewer.
                    val fileName = "autoledger-${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())}.xlsx"
                    excelExporter.launch(fileName)
                },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("Excel", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Button(
                onClick = {
                    val fileName = "autoledger-${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())}.pdf"
                    pdfExporter.launch(fileName)
                },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(containerColor = c.income, contentColor = c.text),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("PDF", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    ) {
        Text(
            "Export styled month-wise financial reports as Excel or PDF for external analysis.",
            fontSize = 12.sp,
            color = c.text.copy(alpha = 0.7f)
        )
        Surface(
            color = c.text.copy(alpha = 0.05f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = "Includes month-wise transactions, category color breakdown, carry over balance, monthly net, closing balance, " +
                    "and your Upcoming bills & income (planned and completed).",
                fontSize = 10.sp,
                color = c.accent,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

/** Backup center — auto-backup frequency, custom folder, restore from list. */
@Composable
fun BackupDialog(
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val isPaid by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()

    val freq by viewModel.backupFrequency.collectAsStateWithLifecycle()
    val customBackupPath by viewModel.customBackupPath.collectAsStateWithLifecycle()
    val lastTime by viewModel.lastBackupTime.collectAsStateWithLifecycle()
    val availableBackups by viewModel.availableBackups.collectAsStateWithLifecycle()

    // UI states
    var isBackingUp by remember { mutableStateOf(false) }
    var backupStatusText by remember { mutableStateOf("") }
    var tempPathInput by remember(customBackupPath) { mutableStateOf(customBackupPath) }
    var isEditingPath by remember { mutableStateOf(false) }
    var restoreConfirmItem by remember { mutableStateOf<com.example.viewmodel.BackupItem?>(null) }
    var isRestoring by remember { mutableStateOf(false) }
    var exportedCsv by remember { mutableStateOf(false) }

    // Refresh backups list when dialog is shown or custom path changes
    LaunchedEffect(customBackupPath) {
        viewModel.refreshAvailableBackups()
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context, uri)
            exportedCsv = true
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isRestoring = true
            viewModel.restoreFromBackupUri(context, uri) { success, errMsg ->
                isRestoring = false
                if (success) {
                    Toast.makeText(context, "Backup restored successfully!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Failed to restore backup: ${errMsg ?: "Unknown error"}", Toast.LENGTH_LONG).show()
                }
                viewModel.refreshAvailableBackups()
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                // Persist read/write permission across reboots. Some devices/OS versions
                // don't actually grant every flag we ask for on the returned URI, which makes
                // this throw a SecurityException — previously unguarded, it crashed the app
                // immediately after picking a folder.
                val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
                val path = uri.toString()
                viewModel.setCustomBackupPath(path)
                Toast.makeText(context, "Backup folder updated!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Couldn't get persistent access to that folder: ${e.message ?: "unknown error"}. Try a different folder.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isBackingUp && !isRestoring) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Surface(shadowElevation = 6.dp, color = c.bg) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Backup & Recovery", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text, modifier = Modifier.weight(1f).padding(start = 16.dp))
                        IconButton(
                            onClick = { if (!isBackingUp && !isRestoring) onDismiss() },
                            modifier = Modifier.padding(end = 5.dp).size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.text.copy(alpha = 0.07f))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                HorizontalDivider(color = c.text.copy(alpha = 0.15f), thickness = 1.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    val isGoogleDrive = customBackupPath.contains("com.google.android.apps.docs")
                    val isOneDrive = customBackupPath.contains("onedrive") || customBackupPath.contains("microsoft")
                    val isDropbox = customBackupPath.contains("dropbox")
                    val isCloudFolder = isGoogleDrive || isOneDrive || isDropbox || customBackupPath.contains("cloud")
                    val folderLabel = when {
                        isGoogleDrive -> "Google Drive"
                        isOneDrive -> "OneDrive"
                        isDropbox -> "Dropbox"
                        else -> "Local backup folder"
                    }
                    val currentPath = when {
                        customBackupPath.isEmpty() -> viewModel.getBackupFolder(false, "").absolutePath
                        isGoogleDrive || isOneDrive || isDropbox -> null  // shown as cloud below
                        customBackupPath.startsWith("content://") -> {
                            try {
                                val uri = android.net.Uri.parse(customBackupPath)
                                val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
                                val decoded = java.net.URLDecoder.decode(docId, "UTF-8")
                                if (decoded.startsWith("primary:")) "/storage/emulated/0/" + decoded.removePrefix("primary:")
                                else decoded
                            } catch (_: Exception) { customBackupPath }
                        }
                        else -> customBackupPath
                    }
                    val displayPath = when {
                        isGoogleDrive -> "Synced to Google Drive"
                        isOneDrive -> "Synced to OneDrive"
                        isDropbox -> "Synced to Dropbox"
                        currentPath == null -> "Cloud Storage"
                        else -> currentPath.removePrefix("/storage/emulated/0").trimStart('/').let { if (it.isEmpty()) "Internal Storage" else it }
                    }
                    val backupFrequencies = listOf("MANUAL" to "Off", "DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly")
                    val frequencyLabel = backupFrequencies.firstOrNull { it.first == freq }?.second ?: freq
                    val lastBackupLabel = if (lastTime == 0L) "Never" else {
                        java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(lastTime))
                    }

                    // ── Status: last backup, and Back Up Now ───────────────────
                    ProGate(isPaid = isPaid, modifier = Modifier.fillMaxWidth()) {
                        BackupSectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                BackupIconTile(Icons.Default.CloudUpload, c.accent)
                                Column(modifier = Modifier.weight(1f)) {
                                    BackupSectionLabel("LAST BACKUP")
                                    Text(lastBackupLabel, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.text)
                                    Text(
                                        "Automatic: $frequencyLabel · $folderLabel",
                                        fontSize = 11.sp,
                                        color = c.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isBackingUp) {
                                Surface(
                                    color = c.accent.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, c.accent.copy(alpha = 0.3f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(color = c.accent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        Text(backupStatusText, fontSize = 12.sp, color = c.text, fontWeight = FontWeight.Medium)
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        coroutineScope.launch {
                                            isBackingUp = true
                                            backupStatusText = "Connecting to Secure Storage..."
                                            delay(700)
                                            backupStatusText = "Consolidating Database Snapshots..."
                                            delay(600)
                                            backupStatusText = "Encrypting backup archive (JSON format)..."
                                            delay(600)
                                            backupStatusText = "Saving to secure local system folders..."
                                            delay(500)
                                            viewModel.executeBackupNow { success, errMsg ->
                                                isBackingUp = false
                                                // No success toast — postBackupNotification (system) and
                                                // addNotification (in-app bell) already cover completion.
                                                if (!success) {
                                                    Toast.makeText(context, "Backup failed: ${errMsg ?: "Unknown error"}", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                ) {
                                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Back Up Now", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } // end ProGate (status and Back Up Now)
                    if (c.isBorderless) HorizontalDivider(color = c.flatDivider)

                    // ── Automatic backup ───────────────────────────────────────
                    ProGate(isPaid = isPaid, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BackupSectionLabel("AUTOMATIC BACKUP")
                            Surface(
                                color = c.panelBg,
                                shape = RoundedCornerShape(percent = 50),
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row {
                                    backupFrequencies.forEach { (value, label) ->
                                        val active = freq == value
                                        Text(
                                            label,
                                            color = if (active) c.bg else c.textSecondary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(percent = 50))
                                                .background(if (active) c.accent else Color.Transparent)
                                                .clickable { viewModel.setBackupFrequency(value) }
                                                .padding(vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } // end ProGate (automatic backup)
                    if (c.isBorderless) HorizontalDivider(color = c.flatDivider)

                    // ── Storage location ───────────────────────────────────────
                    ProGate(isPaid = isPaid, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BackupSectionLabel("STORAGE LOCATION")
                            BackupSectionCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    BackupIconTile(if (isCloudFolder) Icons.Default.Cloud else Icons.Default.Folder, c.accent)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(folderLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.text)
                                        // The default folder says so in a small chip right after its path, flowing with the text.
                                        val pathText = buildAnnotatedString {
                                            append(displayPath)
                                            if (customBackupPath.isEmpty()) {
                                                append("  ")
                                                appendInlineContent("defaultChip", "[Default]")
                                            }
                                        }
                                        Text(
                                            pathText,
                                            fontSize = 11.sp,
                                            color = c.textSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            inlineContent = mapOf(
                                                "defaultChip" to InlineTextContent(
                                                    Placeholder(
                                                        width = 4.6.em,
                                                        height = 1.5.em,
                                                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                                                    )
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(c.accent.copy(alpha = 0.15f), RoundedCornerShape(6.dp)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        // Its own line height: the 24sp one it would otherwise inherit (bodyLarge) is
                                                        // taller than the chip and cut the word off at the bottom.
                                                        Text(
                                                            "Default",
                                                            fontSize = 9.sp,
                                                            lineHeight = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = c.accent,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            )
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = {
                                            try {
                                                folderPickerLauncher.launch(null)
                                            } catch (e: Throwable) {
                                                Toast.makeText(
                                                    context,
                                                    "Couldn't open the folder picker: ${e.message ?: "unknown error"}",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        },
                                        border = BorderStroke(1.dp, c.accent.copy(alpha = 0.6f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.accent),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Change folder", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (customBackupPath.isNotEmpty()) {
                                        TextButton(
                                            onClick = {
                                                viewModel.setCustomBackupPath("")
                                                Toast.makeText(context, "Reset to default location", Toast.LENGTH_SHORT).show()
                                            }
                                        ) {
                                            Text("Reset", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.expense)
                                        }
                                    }
                                }
                            }
                        }
                    } // end ProGate (storage location)
                    if (c.isBorderless) HorizontalDivider(color = c.flatDivider)

                    // ── Restore from a backup ──────────────────────────────────
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BackupSectionLabel("RESTORE FROM A BACKUP")
                            IconButton(onClick = { viewModel.refreshAvailableBackups() }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Backups List", tint = c.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        BackupSectionCard(contentSpacing = 0.dp) {
                            if (availableBackups.isEmpty()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Storage, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(26.dp))
                                    Text(
                                        "No backups found yet. Tap Back Up Now to create one.",
                                        fontSize = 11.sp,
                                        color = c.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                val backupDateFormat = remember { java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault()) }
                                availableBackups.forEachIndexed { idx, item ->
                                    if (idx > 0) HorizontalDivider(color = c.divider)
                                    val storageMode = if (item.isGoogleStorage) "Cloud" else "Local"
                                    val sizeKb = String.format(java.util.Locale.getDefault(), "%.1f KB", item.sizeBytes / 1024.0)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { restoreConfirmItem = item }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        BackupIconTile(
                                            if (item.isGoogleStorage) Icons.Default.Cloud else Icons.Default.Storage,
                                            if (item.isGoogleStorage) c.accent else c.textSecondary,
                                            size = 36.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                item.name.ifBlank { "$storageMode backup" },
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = c.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            // No "Cloud"/"Local" word: the icon already shows it, and the
                                            // size then fits.
                                            Text(
                                                "${backupDateFormat.format(java.util.Date(item.timestamp))} · $sizeKb",
                                                fontSize = 10.sp,
                                                color = c.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { restoreConfirmItem = item }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.CloudDownload, contentDescription = "Restore", tint = c.accent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { viewModel.deleteBackup(item) }, modifier = Modifier.size(32.dp)) {
                                            Icon(
                                                Icons.Default.Delete, contentDescription = "Delete Backup File",
                                                tint = c.expense, modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (c.isBorderless) HorizontalDivider(color = c.flatDivider)

                    // ── Export ─────────────────────────────────────────────────
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackupSectionLabel("EXPORT")
                        OutlinedButton(
                            onClick = {
                                val date = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault()).format(java.util.Date())
                                createDocLauncher.launch("exported_backup_$date.csv")
                            },
                            border = BorderStroke(1.dp, c.border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export records as CSV", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (exportedCsv) {
                            Text("CSV exported successfully!", fontSize = 10.sp, color = c.income, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                HorizontalDivider(color = c.divider)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent.copy(alpha = 0.15f), contentColor = c.text),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Close Backup Center", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.text)
                    }
                }
            }
        }
    }

    // ── Dialog Subcomponents (Account Selector, Warning, Progress Loader) ────────────────

if (restoreConfirmItem != null) {
        val backupItem = restoreConfirmItem!!
        var cleanRestore by remember { mutableStateOf(false) }

        ModernDialogFrame(
            title = "Restore Backup",
            icon = Icons.Default.CloudDownload,
            iconColor = if (cleanRestore) c.expense else c.accent,
            onDismiss = { restoreConfirmItem = null },
            actions = {
                OutlinedButton(
                    onClick = { restoreConfirmItem = null },
                    shape = RoundedCornerShape(percent = 50),
                    border = BorderStroke(1.dp, c.text.copy(alpha = 0.2f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Button(
                    onClick = {
                        val itemToRestore = backupItem
                        val doClean = cleanRestore
                        restoreConfirmItem = null
                        isRestoring = true
                        coroutineScope.launch {
                            delay(600)
                            viewModel.executeRestore(itemToRestore, doClean) { success, errMsg ->
                                isRestoring = false
                                if (success) {
                                    Toast.makeText(context, "Backup restored successfully!", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "Failed to restore: ${errMsg ?: "Unknown error"}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(containerColor = if (cleanRestore) c.expense else c.accent),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (cleanRestore) "Replace All" else "Merge Restore", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            Text(
                "Restoring backup from ${
                    java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(backupItem.timestamp))
                }.",
                color = c.text, fontSize = 13.sp
            )

            // Merge info (default behaviour)
            Surface(
                color = c.accent.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, c.accent.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "By default only missing records are added — your existing data is kept intact.",
                    color = c.accent, fontSize = 11.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Clean restore toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clickable { cleanRestore = !cleanRestore }
            ) {
                Checkbox(
                    checked = cleanRestore,
                    onCheckedChange = { cleanRestore = it },
                    colors = CheckboxDefaults.colors(checkedColor = c.expense)
                )
                Column {
                    Text("Clean restore (replace all data)", color = if (cleanRestore) c.expense else c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Wipes current records before restoring", color = c.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    if (isRestoring) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = null,
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                ) {
                    CircularProgressIndicator(color = c.accent)
                    Text("Restoring database snap... please wait", color = c.text)
                }
            },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg
        )
    }
}

/** A Backup & Recovery section box: the theme's card color and outline in the regular style (no
 *  navy fill in the dark theme), an open section without a box in the flat style. */
@Composable
private fun BackupSectionCard(contentSpacing: androidx.compose.ui.unit.Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    Surface(
        color = if (c.isBorderless) Color.Transparent else c.cardBg,
        shape = RoundedCornerShape(14.dp),
        border = if (c.isBorderless) null else BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (c.isBorderless) PaddingValues(vertical = 4.dp) else PaddingValues(14.dp)),
            verticalArrangement = Arrangement.spacedBy(contentSpacing),
            content = content
        )
    }
}

/** A Backup & Recovery icon in a rounded square tinted with [tint] and outlined in it, so it stays
 *  clearly visible on every theme. */
@Composable
private fun BackupIconTile(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, size: androidx.compose.ui.unit.Dp = 44.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(tint.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size / 2))
    }
}

@Composable
private fun BackupSectionLabel(text: String) {
    Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = LocalAppColors.current.textSecondary)
}

/** Import a CSV or JSON backup file from storage. */
@Composable
fun RestoreBackupDialog(
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit
) {
    val c = LocalAppColors.current
    val context = LocalContext.current

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFromBackupUri(context, uri) { success, errMsg ->
                if (success) {
                    Toast.makeText(context, "Backup restored successfully!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Failed to restore backup: ${errMsg ?: "Unknown error"}", Toast.LENGTH_LONG).show()
                }
            }
            onDismiss()
        }
    }

    // Switched from a plain AlertDialog (whose auto-sized width made the "Cancel" +
    // "Browse File" action row wrap its text on narrower screens) to the app's standard
    // AdaptiveEditorDialog frame — same fixed-width card + footer action row used by every
    // other redesigned dialog, which gives the buttons a predictable width and never wraps.
    AdaptiveEditorDialog(
        title = "Import Backup",
        onDismiss = onDismiss,
        content = {
            // ── Icon header ────────────────────────────────────────────
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(c.expense.copy(alpha = 0.15f), CircleShape)
                        .border(1.5.dp, c.expense.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Restore,
                        contentDescription = null,
                        tint = c.expense,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Restore from a CSV or JSON backup file",
                    fontSize = 12.sp,
                    color = c.textSecondary
                )
            }

            HorizontalDivider(color = c.text.copy(0.08f))

            // ── What gets restored ─────────────────────────────────────
            Text(
                "WHAT GETS RESTORED",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = c.text.copy(0.4f)
            )
            listOf(
                Triple(Icons.Default.AccountBalanceWallet,        "Accounts",     "All wallets recreated with their types"),
                Triple(Icons.AutoMirrored.Filled.ReceiptLong,     "Transactions", "All records with date, amount, category"),
                Triple(Icons.Default.PieChart,                    "Budgets",      "Monthly limits and expected income targets"),
                Triple(Icons.Default.Rule,                        "Category Rules","Merchant → category rules too, if it's a JSON backup"),
                Triple(Icons.Default.MergeType,                   "Existing Data","Preserved — only missing records are added")
            ).forEachIndexed { idx, (icon, title, sub) ->
                val tint = if (idx == 4) c.expense else c.accent
                val bg   = if (idx == 4) c.expense.copy(0.1f) else c.accent.copy(0.08f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(bg, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                        Text(sub,   fontSize = 11.sp, color = c.textSecondary)
                    }
                }
            }
        },
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text.copy(0.7f)),
                    border = BorderStroke(1.dp, c.text.copy(0.15f))
                ) { Text("Cancel") }

                Button(
                    onClick = { openDocLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/json", "*/*")) },
                    modifier = Modifier.weight(2f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.expense,
                        contentColor = c.text
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Browse File", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// PRO GATE — dims content and overlays a lock badge; tapping shows upgrade UI.
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ProGate(
    isPaid: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    var showUpgrade by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Box(modifier = Modifier.alpha(if (isPaid) 1f else 0.45f)) { content() }
        if (!isPaid) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { showUpgrade = true }
            )
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                color = Color(0xFFFFA000),
                shape = RoundedCornerShape(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("PRO", fontSize = 7.sp, color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                }
            }
        }
    }
    if (showUpgrade) {
        ProUpgradeDialog(
            viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
            onDismiss = { showUpgrade = false }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// PRO UPGRADE DIALOG — shown when a locked feature is tapped.
// Also shown from MainAppScreen when the title is tapped (via showProUpgrade).
// Activation: user pays offline → receives an activation code from the team.
// ─────────────────────────────────────────────────────────────────────────────
/** Lifetime License codes. */
private val VALID_ACTIVATION_CODES = setOf("ALP2026-LIFETIME", "LEDGER-PRO-2026")

/** The paid passes by their plan's place on the Pro page (0 = Sachet, 1 = Annual; the Lifetime License never ends) → the pass and its length in days. */
private val PRO_PASSES: List<Pair<ProPlan, Int>> = listOf(ProPlan.SACHET to 90, ProPlan.ANNUAL to 365)

/** Pass codes → the pass they turn on and its length in days. */
private val PASS_ACTIVATION_CODES: Map<String, Pair<ProPlan, Int>> = mapOf(
    "ALP2026-SACHET" to PRO_PASSES[0],
    "ALP2026-ANNUAL" to PRO_PASSES[1]
)

/** Trial codes → number of days active before auto-expiry. */
private val TRIAL_ACTIVATION_CODES: Map<String, Int> = mapOf(
    "ALP-TRIAL7-26"  to 7,
    "ALP-TRIAL45-26" to 45
)

/** Pro upgrade screen — Pro status, feature list, pricing plans, UPI payment, activation code entry. */
@Composable
fun ProUpgradeDialog(
    autoTrackedThisMonth: Int = 0,
    viewModel: FinanceViewModel? = null,
    onDismiss: () -> Unit
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var codeError by remember { mutableStateOf(false) }
    var selectedPlan by remember { mutableStateOf(1) }  // 0=Sachet, 1=Annual, 2=Lifetime
    val isPaid = viewModel?.isPaidFeaturesEnabled?.collectAsStateWithLifecycle()?.value ?: false
    val proExpiresAt = viewModel?.proExpiresAt?.collectAsStateWithLifecycle()?.value ?: 0L
    val proPlan = viewModel?.proPlan?.collectAsStateWithLifecycle()?.value
    val hasLifetime = isPaid && proPlan == ProPlan.LIFETIME

    val upiLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val status = result.data?.getStringExtra("Status")
            ?: result.data?.getStringExtra("status") ?: ""
        when {
            status.equals("SUCCESS", ignoreCase = true) -> {
                // The Sachet and Annual passes run out; the Lifetime License doesn't.
                val pass = PRO_PASSES.getOrNull(selectedPlan)
                if (pass != null) viewModel?.activateProWithExpiry(pass.second, pass.first) else viewModel?.setPaidFeaturesEnabled(true)
                viewModel?.addProStatusInAppNotification(true)
                Toast.makeText(context, "✦ AutoLedger Pro activated! Payment confirmed.", Toast.LENGTH_LONG).show()
                onDismiss()
            }
            result.resultCode != android.app.Activity.RESULT_CANCELED && status.isNotEmpty() -> {
                Toast.makeText(context, "Payment status: $status. If you've paid, enter your activation code below.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val planAmountsStr = listOf("39.00", "149.00", "299.00")
    val planNames = listOf("Sachet Pass 3M", "Annual Pass", "Lifetime License")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
            val pageScroll = rememberScrollState()
            val pageScrolled by remember { derivedStateOf { pageScroll.value > 0 } }
            val topEdgeAlpha by animateFloatAsState(if (pageScrolled) 1f else 0f, label = "ProPageTopEdge")
            val topEdgeLine = c.text.copy(alpha = 0.15f)
            val topEdgeShade = Color.Black.copy(alpha = if (c.isDark) 0.45f else 0.10f)
            // The whole page scrolls, title included, between the status bar and the navigation bar (or keyboard).
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        // Once the page is scrolled, a line and a soft shadow under the status bar show where the
                        // window ends, so the content slides under them instead of seeming to run into the status bar.
                        .drawWithContent {
                            drawContent()
                            if (topEdgeAlpha > 0f) {
                                val shadeHeight = 10.dp.toPx()
                                drawRect(
                                    Brush.verticalGradient(listOf(topEdgeShade, Color.Transparent), endY = shadeHeight),
                                    size = Size(size.width, shadeHeight),
                                    alpha = topEdgeAlpha
                                )
                                val stroke = 1.dp.toPx()
                                drawLine(topEdgeLine, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), strokeWidth = stroke, alpha = topEdgeAlpha)
                            }
                        }
                        .verticalScroll(pageScroll)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ── Title: the icon on the left, the name and tagline on the right ──
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        Brush.linearGradient(listOf(c.accent.copy(alpha = 0.30f), c.accent.copy(alpha = 0.08f))),
                                        RoundedCornerShape(18.dp)
                                    )
                                    .border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = c.accent, modifier = Modifier.size(28.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AutoLedger Pro", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = c.text, maxLines = 1)
                                Text(
                                    "Let your SMS keep the books",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = c.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        // Same text style as the Parser Key Rules notes.
                        Text(
                            "Every bank, card and wallet transaction tracked and filed for you, on your phone.",
                            fontSize = 11.sp,
                            color = c.textSecondary
                        )
                    }

                    // ── Pro status (when it's on) ───────────────────────────────
                    if (isPaid) {
                        val statusText = if (proPlan != ProPlan.LIFETIME && proExpiresAt > 0L) {
                            val ends = java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(proExpiresAt))
                            "${(proPlan ?: ProPlan.TRIAL).label} · ends $ends"
                        } else {
                            "${ProPlan.LIFETIME.label} · all features unlocked"
                        }
                        Surface(
                            color = c.income.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, c.income.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = c.income, modifier = Modifier.size(22.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pro is active", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                                    Text(statusText, fontSize = 11.sp, color = c.textSecondary)
                                }
                            }
                        }
                    }

                    // ── This month's auto-tracking ──────────────────────────────
                    // The count in its own tile, what it means beside it, and the typing it saved as a chip.
                    if (autoTrackedThisMonth > 0) {
                        // About 30 seconds of typing per record, rounded up to whole minutes.
                        val savedMinutes = (autoTrackedThisMonth + 1) / 2
                        val savedText = when {
                            savedMinutes < 60 -> "$savedMinutes min"
                            savedMinutes % 60 == 0 -> "${savedMinutes / 60} h"
                            else -> "${savedMinutes / 60} h ${savedMinutes % 60} min"
                        }
                        Surface(
                            color = c.accent.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, c.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .background(c.accent.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                        .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ShrinkingSingleLineText(
                                        text = "$autoTrackedThisMonth",
                                        color = c.accent,
                                        initialFontSize = 24f,
                                        minFontSize = 12f,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-tracked this month", fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, color = c.text)
                                    Text("Transactions filed straight from your SMS", fontSize = 11.sp, lineHeight = 14.sp, color = c.textSecondary)
                                    Spacer(Modifier.height(7.dp))
                                    Surface(color = c.income.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Default.Timer, contentDescription = null, tint = c.income, modifier = Modifier.size(12.dp))
                                            Text(
                                                "About $savedText of typing saved",
                                                fontSize = 11.sp,
                                                lineHeight = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = c.income,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── What Pro unlocks ────────────────────────────────────────
                    Text("WHAT YOU UNLOCK", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 1.sp)
                    val features = listOf(
                        Triple(Icons.Default.Sms, "Auto SMS scan", "UPI, bank & wallet SMS"),
                        Triple(Icons.Default.Category, "Smart categories", "Merchants filed for you"),
                        Triple(Icons.Default.CloudUpload, "Auto backup", "Daily, to any folder"),
                        Triple(Icons.Default.FilterList, "Advanced filters", "Category, account & dates"),
                        Triple(Icons.Default.DateRange, "Long-range analysis", "3, 6 & 12-month views"),
                        Triple(Icons.Default.Calculate, "Budget tools", "Budgeted-only, income targets")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        features.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { (icon, label, desc) ->
                                    Surface(
                                        color = if (c.isBorderless) Color.Transparent else c.cardBg,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (c.isBorderless) c.flatBorder else c.border),
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier.size(30.dp).background(c.accent.copy(alpha = 0.14f), RoundedCornerShape(9.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                            }
                                            Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.text)
                                            Text(desc, fontSize = 10.sp, color = c.textSecondary, lineHeight = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── Plans ───────────────────────────────────────────────────
                    Text("CHOOSE YOUR PLAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 1.sp)
                    // Name, what it's for, how long it lasts, and its badge (if any).
                    val plans = listOf(
                        listOf("Sachet Pass", "Just testing it out", "3 months", ""),
                        listOf("Annual Pass", "Save 38% over a year of Sachets", "per year", "BEST VALUE"),
                        listOf("Lifetime License", "Pay once, use forever", "one-time", "MOST POPULAR")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        plans.forEachIndexed { idx, (name, tagline, term, badge) ->
                            val isSelected = selectedPlan == idx
                            Surface(
                                onClick = { selectedPlan = idx },
                                color = if (isSelected) c.accent.copy(alpha = 0.10f) else if (c.isBorderless) Color.Transparent else c.cardBg,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) c.accent else c.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedPlan = idx },
                                        colors = RadioButtonDefaults.colors(selectedColor = c.accent, unselectedColor = c.textSecondary)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                                            if (badge.isNotEmpty()) {
                                                val badgeColor = if (idx == 1) c.income else Color(0xFFFFA000)
                                                Surface(color = badgeColor.copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                                                    Text(
                                                        badge, fontSize = 7.sp, color = badgeColor, fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(tagline, fontSize = 11.sp, color = c.textSecondary)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "₹${planAmountsStr[idx].removeSuffix(".00")}",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 18.sp,
                                            color = if (isSelected) c.accent else c.text
                                        )
                                        Text(term, fontSize = 10.sp, color = c.textSecondary)
                                    }
                                }
                            }
                        }
                    }

                    Surface(color = c.income.copy(alpha = 0.07f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "\"Automate your budget for less than the price of one cutting chai a month.\"",
                            fontSize = 12.sp, color = c.income, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(12.dp)
                        )
                    }

                    // ── Buy with UPI ────────────────────────────────────────────
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                val upiUri = android.net.Uri.Builder()
                                    .scheme("upi").authority("pay")
                                    .appendQueryParameter("pa", "tamilselvanmsr@oksbi")
                                    .appendQueryParameter("pn", "AutoLedger")
                                    .appendQueryParameter("am", planAmountsStr[selectedPlan])
                                    .appendQueryParameter("cu", "INR")
                                    .appendQueryParameter("tn", "AutoLedger ${planNames[selectedPlan]}")
                                    .build()
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, upiUri)
                                try {
                                    upiLauncher.launch(intent)
                                } catch (_: android.content.ActivityNotFoundException) {
                                    Toast.makeText(context, "No UPI app found. Install GPay, PhonePe, or Paytm and try again.", Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            // With the Lifetime License on there's nothing left to buy (a pass wouldn't change anything).
                            enabled = !hasLifetime,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.income,
                                contentColor = Color.White,
                                disabledContainerColor = c.text.copy(alpha = 0.08f),
                                disabledContentColor = c.textSecondary
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                if (hasLifetime) Icons.Default.CheckCircle else Icons.Default.Payment,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (hasLifetime) "Lifetime License is active"
                                else "Buy ${planNames[selectedPlan]} — ₹${planAmountsStr[selectedPlan].removeSuffix(".00")}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            if (hasLifetime) "Every Pro feature is yours for good."
                            else "Opens your UPI app (GPay / PhonePe / Paytm). Pro unlocks as soon as the payment succeeds.",
                            fontSize = 10.sp, color = c.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(color = c.divider)

                    // ── Activation code ─────────────────────────────────────────
                    Text("HAVE AN ACTIVATION CODE?", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase().replace(" ", ""); codeError = false },
                            label = { Text("Activation code", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            isError = codeError,
                            supportingText = if (codeError) {
                                { Text("Invalid code. Please check and try again.", color = c.expense, fontSize = 11.sp) }
                            } else null,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.accent, focusedLabelColor = c.accent,
                                unfocusedBorderColor = c.border,
                                focusedTextColor = c.text, unfocusedTextColor = c.text
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = codeInput.trim()
                                val trialDays = TRIAL_ACTIVATION_CODES[trimmed]
                                val pass = PASS_ACTIVATION_CODES[trimmed]
                                val alreadyUsed = viewModel?.isCodeAlreadyUsed(trimmed) == true
                                val isProCode = trialDays != null || pass != null || trimmed in VALID_ACTIVATION_CODES
                                // The end date after activating, which includes any Pro time that was still left.
                                fun newEndDate(): String = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                                    .format(java.util.Date(viewModel?.proExpiresAt?.value ?: 0L))
                                when {
                                    trimmed.equals("DEACTIVATE", ignoreCase = true) -> {
                                        viewModel?.setPaidFeaturesEnabled(false)
                                        viewModel?.addProStatusInAppNotification(false)
                                        Toast.makeText(context, "AutoLedger Pro deactivated.", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    }
                                    alreadyUsed -> {
                                        codeError = true
                                        Toast.makeText(context, "This code has already been used on this device.", Toast.LENGTH_SHORT).show()
                                    }
                                    // The code isn't used up: a trial or pass can't add anything to the Lifetime License.
                                    isProCode && hasLifetime -> {
                                        Toast.makeText(context, "The Lifetime License is already active on this phone.", Toast.LENGTH_LONG).show()
                                    }
                                    trialDays != null -> {
                                        viewModel?.activateProWithExpiry(trialDays)
                                        viewModel?.addProStatusInAppNotification(true)
                                        viewModel?.markCodeUsed(trimmed)
                                        Toast.makeText(
                                            context, "✦ AutoLedger Pro trial ($trialDays days) activated! Expires ${newEndDate()}.", Toast.LENGTH_LONG
                                        ).show()
                                        onDismiss()
                                    }
                                    pass != null -> {
                                        viewModel?.activateProWithExpiry(pass.second, pass.first)
                                        viewModel?.addProStatusInAppNotification(true)
                                        viewModel?.markCodeUsed(trimmed)
                                        Toast.makeText(context, "✦ ${pass.first.label} activated! Pro until ${newEndDate()}.", Toast.LENGTH_LONG).show()
                                        onDismiss()
                                    }
                                    VALID_ACTIVATION_CODES.contains(trimmed) -> {
                                        viewModel?.setPaidFeaturesEnabled(true)
                                        viewModel?.addProStatusInAppNotification(true)
                                        viewModel?.markCodeUsed(trimmed)
                                        Toast.makeText(context, "✦ AutoLedger Pro activated! Enjoy all features.", Toast.LENGTH_LONG).show()
                                        onDismiss()
                                    }
                                    else -> codeError = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                            shape = RoundedCornerShape(12.dp),
                            enabled = codeInput.isNotBlank(),
                            modifier = Modifier.padding(top = 8.dp).height(48.dp)
                        ) {
                            Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Activate", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.text.copy(alpha = 0.08f), contentColor = c.text),
                        border = BorderStroke(1.dp, c.text.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Maybe later", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Returns [startMs, endMs] timestamp range for [mode] anchored to [anchorTime]. */
fun getPeriodRange(mode: DisplayMode, anchorTime: Long): Pair<Long, Long> {
    val cal = Calendar.getInstance().apply { timeInMillis = anchorTime }
    return when (mode) {
        DisplayMode.DAILY -> {
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val end = cal.timeInMillis
            Pair(start, end)
        }
        DisplayMode.WEEKLY -> {
            cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_WEEK, 6)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val end = cal.timeInMillis
            Pair(start, end)
        }
        DisplayMode.MONTHLY -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val end = cal.timeInMillis
            Pair(start, end)
        }
        DisplayMode.THREE_MONTHS -> {
            cal.add(Calendar.MONTH, -2)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis

            val calEnd = Calendar.getInstance().apply { timeInMillis = anchorTime }
            calEnd.set(Calendar.DAY_OF_MONTH, calEnd.getActualMaximum(Calendar.DAY_OF_MONTH))
            calEnd.set(Calendar.HOUR_OF_DAY, 23)
            calEnd.set(Calendar.MINUTE, 59)
            calEnd.set(Calendar.SECOND, 59)
            calEnd.set(Calendar.MILLISECOND, 999)
            val end = calEnd.timeInMillis
            Pair(start, end)
        }
        DisplayMode.SIX_MONTHS -> {
            cal.add(Calendar.MONTH, -5)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis

            val calEnd = Calendar.getInstance().apply { timeInMillis = anchorTime }
            calEnd.set(Calendar.DAY_OF_MONTH, calEnd.getActualMaximum(Calendar.DAY_OF_MONTH))
            calEnd.set(Calendar.HOUR_OF_DAY, 23)
            calEnd.set(Calendar.MINUTE, 59)
            calEnd.set(Calendar.SECOND, 59)
            calEnd.set(Calendar.MILLISECOND, 999)
            val end = calEnd.timeInMillis
            Pair(start, end)
        }
        DisplayMode.ONE_YEAR -> {
            cal.set(Calendar.MONTH, Calendar.JANUARY)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis

            cal.set(Calendar.MONTH, Calendar.DECEMBER)
            cal.set(Calendar.DAY_OF_MONTH, 31)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val end = cal.timeInMillis
            Pair(start, end)
        }
    }
}

/** Settings for Accounts tab — visibility toggles, CC details, SMS blocklist management. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountCenterSettingsDialog(
    viewModel: FinanceViewModel,
    accounts: List<Account>,
    hiddenAccountIds: Set<String>,
    accountAmountDecimals: Int,
    useIndianNumberFormat: Boolean,
    walletsBalances: Map<String, Double>,
    smsBlocklistPatterns: Set<String>,
    blockedSmsAccountIds: Set<String>,
    blockedAccountNames: Set<String>,
    onDismiss: () -> Unit
) {
    val c = LocalAppColors.current
    var patternInput by remember { mutableStateOf("") }
    // The tour's SMS blocklist step opens this window and, once it has finished opening, scrolls
    // smoothly down to the blocklist section.
    val blocklistInView = remember { BringIntoViewRequester() }
    val tourStepIndex by viewModel.tourStep.collectAsStateWithLifecycle()
    LaunchedEffect(tourStepIndex) {
        if (tourStepIndex == TourStep.SMS_BLOCKLIST.ordinal) {
            delay(400)
            blocklistInView.bringIntoView()
        }
    }
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = c.accent,
        checkedTrackColor = c.accent.copy(alpha = 0.45f),
        uncheckedThumbColor = c.textSecondary,
        uncheckedTrackColor = c.divider
    )
    val amountDecFormat = remember(accountAmountDecimals, useIndianNumberFormat) {
        amountDecimalFormat(accountAmountDecimals, useIndianNumberFormat)
    }

    AdaptiveEditorDialog(
        title = "Account Settings",
        onDismiss = onDismiss,
        content = {
            // ── Amount decimal places ──────────────────────────────
            Column {
                Text("AMOUNT DISPLAY", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 0.8.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(2 to "₹0.00", 1 to "₹0.0", 0 to "₹0").forEach { (decimals, sample) ->
                        val sel = accountAmountDecimals == decimals
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (sel) c.accent.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(8.dp))
                                .border(1.dp, if (sel) c.accent else c.text.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .clickable { viewModel.setAccountAmountDecimals(decimals) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(sample, fontSize = 12.sp, color = if (sel) c.accent else c.text, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("NUMBER FORMAT", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 0.8.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(true to "1,00,000 (Indian)", false to "100,000 (Global)").forEach { (indian, label) ->
                        val sel = useIndianNumberFormat == indian
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (sel) c.accent.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(8.dp))
                                .border(1.dp, if (sel) c.accent else c.text.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .clickable { viewModel.setUseIndianNumberFormat(indian) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                fontSize = 12.sp,
                                color = if (sel) c.accent else c.text,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = c.divider)

            // ── Account visibility ─────────────────────────────────
            Text("ACCOUNT VISIBILITY", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 0.8.sp)
            // Wrapped in its own tightly-spaced Column — otherwise each account row was a
            // direct child of the dialog's content Column and inherited its 12dp spacedBy,
            // which looked like way too much air between accounts.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            accounts.forEach { acc ->
                val visible = !hiddenAccountIds.contains(acc.id)
                // Each account's real type color (matching the color used everywhere else
                // in the app for this account type), just dimmed when hidden — instead of
                // every account looking identical (generic accent/textTertiary tint).
                val acctColor = when (acc.type) {
                    "CASH" -> c.income
                    "BANK" -> Color(0xFF3B82F6)
                    "CREDIT_CARD" -> c.expense
                    "DEBIT_CARD" -> Color(0xFF0EA5E9)
                    "WALLET" -> Color(0xFFFF9800)
                    else -> c.accent
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = acctColor.copy(alpha = if (visible) 0.15f else 0.08f), modifier = Modifier.size(34.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            WalletIconGlyph(iconKey = acc.iconName, fallback = walletIconFor(acc.name, acc.type, acc.iconName), tint = acctColor.copy(alpha = if (visible) 1f else 0.4f), size = 16.dp)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(acc.name, color = if (visible) c.text else c.textTertiary, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // Same single-source-of-truth balance as the account card list (not the
                    // separately-tracked `acc.availableLimit` field, which goes stale whenever a
                    // transaction is marked DUPLICATE instead of deleted — that reversal is
                    // intentionally skipped for availableLimit, but computeWalletBalances already
                    // excludes DUPLICATE transactions correctly either way).
                    val settingsBalRaw = walletsBalances[acc.name] ?: acc.balance
                    val settingsBal = if (kotlin.math.abs(settingsBalRaw) < 0.01) 0.0 else settingsBalRaw
                    AmountText(
                        amountDecFormat.format(settingsBal),
                        color = if (visible) c.textSecondary else c.textTertiary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Switch(
                        checked = visible,
                        onCheckedChange = { v -> viewModel.setAccountHidden(acc.id, !v) },
                        modifier = Modifier.scale(0.8f),
                        colors = switchColors
                    )
                }
            }
            }
            HorizontalDivider(color = c.divider)

            // ── SMS import blocklist ────────────────────────────────
            Column(modifier = Modifier.bringIntoViewRequester(blocklistInView)) {
                Text("SMS IMPORT BLOCKLIST", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 0.8.sp)
                Text(
                    "Block SMS imports by wallet name or sender. Wildcards: HDFC*, *1234, *paytm*",
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = patternInput,
                        onValueChange = { patternInput = it },
                        placeholder = { Text("e.g. HDFC*, *paytm*", color = c.text.copy(0.4f), fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.text.copy(0.3f),
                            focusedTextColor = c.text,
                            unfocusedTextColor = c.text
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            if (patternInput.isNotBlank()) {
                                viewModel.addSmsBlocklistPattern(patternInput.trim())
                                patternInput = ""
                            }
                        },
                        border = BorderStroke(1.dp, c.accent.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add pattern", tint = c.accent, modifier = Modifier.size(16.dp))
                    }
                }
                // After the window has opened and scrolled down here.
                TourTip(viewModel, TourStep.SMS_BLOCKLIST, appearDelayMs = 1_000)
            }
            smsBlocklistPatterns.toList().forEach { pattern ->
                Surface(
                    color = c.expense.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, c.expense.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Block, contentDescription = null, tint = c.expense, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(pattern, color = c.expense, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { viewModel.removeSmsBlocklistPattern(pattern) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = c.expense, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            // ── Accounts blocked via the Delete Account dialog (persist even after account deleted) ──
            if (blockedAccountNames.isNotEmpty()) {
                HorizontalDivider(color = c.divider)
                Text("BLOCKED ACCOUNTS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, letterSpacing = 0.8.sp)
                blockedAccountNames.toList().forEach { name ->
                    Surface(
                        color = c.expense.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, c.expense.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, color = c.expense, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Blocked from SMS import", color = c.textSecondary, fontSize = 10.sp)
                            }
                            IconButton(onClick = { viewModel.unblockAccountByName(name) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Unblock", tint = c.expense, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            if (smsBlocklistPatterns.isNotEmpty()) {
                OutlinedButton(
                    onClick = { viewModel.deleteTransactionsMatchingBlocklist() },
                    border = BorderStroke(1.dp, c.expense),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.expense)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = c.expense)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete Matching Transactions", color = c.expense, fontSize = 12.sp)
                }
            }
        },
        actions = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg)
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

/** Returns [startMs, endMs] for the analytics view, delegating to getPeriodRange. */
fun getAnalyticsRange(monthYear: String, filter: String, anchorTimeMs: Long = -1L): Pair<Long, Long> {
    val anchor = if (anchorTimeMs > 0) anchorTimeMs else System.currentTimeMillis()
    // Use the same period logic as Records view so both tabs show identical date ranges
    return when (filter) {
        "DAILY"   -> getPeriodRange(DisplayMode.DAILY, anchor)
        "WEEKLY"  -> getPeriodRange(DisplayMode.WEEKLY, anchor)
        "MONTHLY" -> getPeriodRange(DisplayMode.MONTHLY, anchor)
        "3M"      -> getPeriodRange(DisplayMode.THREE_MONTHS, anchor)
        "6M"      -> getPeriodRange(DisplayMode.SIX_MONTHS, anchor)
        "1Y"      -> getPeriodRange(DisplayMode.ONE_YEAR, anchor)
        else      -> getPeriodRange(DisplayMode.MONTHLY, anchor)
    }
}

/** Returns a new "yyyy-MM" string shifted by [amount] months. */
fun shiftMonthYear(monthYear: String, amount: Int): String {
    val calendar = Calendar.getInstance().apply {
        try {
            time = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(monthYear) ?: Date()
        } catch (_: Exception) {
            time = Date()
        }
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, amount)
    }
    return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)
}

/**
 * Maps a budget usage percentage to a colour:
 *  ≤30% → soft green (safe)   30-50% → yellow   50-75% → amber
 *  75-90% → orange            90-100% → red      >100% → dark red
 */
fun budgetProgressColor(percent: Double, appColors: com.example.ui.theme.AppColors): Color {
    return when {
        percent > 100.0 -> Color(0xFF991B1B)  // >100%: dark red (over budget)
        percent > 90.0  -> Color(0xFFEF4444)  // >90%: red (critical)
        percent > 75.0  -> Color(0xFFFF6B00)  // >75%: vivid orange
        percent > 50.0  -> Color(0xFFFFD500)  // >50%: bright yellow
        percent > 30.0  -> Color(0xFF16A34A)  // >30%: vibrant green (ok)
        else            -> Color(0xFF86EFAC)  // ≤30%: soft green (safe)
    }
}

/** Returns the canonical budget key for a category (always uses category.name). */
fun resolveBudgetCategoryName(category: DisplayCategory, editedName: String): String {
    // Always use category.name as the budget key.
    // For standard categories (even if icon/color customised), name is the enum value (e.g. "FOOD").
    // For user-renamed categories, name is the renamed value.
    // This ensures saveBudget and the activeBudgets lookup both use the same key.
    return category.name
}

/** Shifts the Analytics period by [amount] steps, updating the ViewModel anchor. */
fun shiftAnalyticsPeriod(viewModel: FinanceViewModel, monthYear: String, timeFilter: String, amount: Int, anchorTimeMs: Long = -1L) {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val cal = if ((timeFilter == "WEEKLY" || timeFilter == "DAILY") && anchorTimeMs > 0) {
        Calendar.getInstance().apply { timeInMillis = anchorTimeMs }
    } else {
        Calendar.getInstance().apply {
            try { time = sdf.parse(monthYear) ?: Date() } catch (_: Exception) { time = Date() }
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    when (timeFilter) {
        "DAILY"  -> cal.add(Calendar.DAY_OF_YEAR, amount)
        "WEEKLY" -> cal.add(Calendar.DAY_OF_YEAR, amount * 7)
        "MONTHLY" -> cal.add(Calendar.MONTH, amount)
        "3M" -> cal.add(Calendar.MONTH, amount * 3)
        "6M" -> cal.add(Calendar.MONTH, amount * 6)
        "1Y" -> cal.add(Calendar.YEAR, amount)
        else -> cal.add(Calendar.MONTH, amount)
    }
    viewModel.setAnchorDate(cal.timeInMillis)
}

/** Returns a human-readable label for the Analytics period bar. */
fun formatAnalyticsPeriodLabel(monthYear: String, timeFilter: String, anchorTimeMs: Long = -1L): String {
    val (startMs, endMs) = getAnalyticsRange(monthYear, timeFilter, anchorTimeMs)
    val startCal = Calendar.getInstance().apply { timeInMillis = startMs }
    val endCal = Calendar.getInstance().apply { timeInMillis = endMs }
    return when (timeFilter) {
        "DAILY"  -> SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(endCal.time)
        "WEEKLY" -> {
            val sdf = SimpleDateFormat("MMM d", Locale.getDefault())
            val sdfY = SimpleDateFormat("yyyy", Locale.getDefault())
            "${sdf.format(startCal.time)} – ${sdf.format(endCal.time)}, ${sdfY.format(endCal.time)}"
        }
        "MONTHLY" -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(endCal.time)
        "3M", "6M" -> {
            val sdf = SimpleDateFormat("MMM yyyy", Locale.getDefault())
            "${sdf.format(startCal.time)} – ${sdf.format(endCal.time)}"
        }
        "1Y" -> SimpleDateFormat("yyyy", Locale.getDefault()).format(endCal.time)
        else -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(endCal.time)
    }
}

/** Shifts the Records period by [amount] steps (±1) in the given display [mode]. */
fun shiftPeriod(viewModel: FinanceViewModel, mode: DisplayMode, anchorTime: Long, amount: Int) {
    val cal = Calendar.getInstance().apply { timeInMillis = anchorTime }
    when (mode) {
        DisplayMode.DAILY -> cal.add(Calendar.DAY_OF_YEAR, amount)
        DisplayMode.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, amount)
        DisplayMode.MONTHLY -> cal.add(Calendar.MONTH, amount)
        DisplayMode.THREE_MONTHS -> cal.add(Calendar.MONTH, amount * 3)
        DisplayMode.SIX_MONTHS -> cal.add(Calendar.MONTH, amount * 6)
        DisplayMode.ONE_YEAR -> cal.add(Calendar.YEAR, amount)
    }
    viewModel.setAnchorDate(cal.timeInMillis)
}

/** Returns a human-readable period label for the top bar (e.g. "July 2026", "Week 28–4 Jul"). */
fun formatPeriodLabel(mode: DisplayMode, anchorTime: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = anchorTime }
    return when (mode) {
        DisplayMode.DAILY -> {
            val sdf = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
            sdf.format(cal.time)
        }
        DisplayMode.WEEKLY -> {
            cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
            val start = cal.time
            cal.add(Calendar.DAY_OF_WEEK, 6)
            val end = cal.time
            val sdf = SimpleDateFormat("MMM d", Locale.getDefault())
            val sdfYear = SimpleDateFormat("yyyy", Locale.getDefault())
            "${sdf.format(start)} - ${sdf.format(end)}, ${sdfYear.format(start)}"
        }
        DisplayMode.MONTHLY -> {
            val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            sdf.format(cal.time)
        }
        DisplayMode.THREE_MONTHS -> {
            val endMonth = cal.time
            cal.add(Calendar.MONTH, -2)
            val startMonth = cal.time
            val sdf = SimpleDateFormat("MMM yyyy", Locale.getDefault())
            "${sdf.format(startMonth)} - ${sdf.format(endMonth)}"
        }
        DisplayMode.SIX_MONTHS -> {
            val endMonth = cal.time
            cal.add(Calendar.MONTH, -5)
            val startMonth = cal.time
            val sdf = SimpleDateFormat("MMM yyyy", Locale.getDefault())
            "${sdf.format(startMonth)} - ${sdf.format(endMonth)}"
        }
        DisplayMode.ONE_YEAR -> {
            val sdf = SimpleDateFormat("yyyy", Locale.getDefault())
            sdf.format(cal.time)
        }
    }
}

/** The periods offered in the Records options menu and the Analysis period menu, top to bottom. */
private val PERIOD_PICKER_OPTIONS = listOf(
    DisplayMode.DAILY to "Daily",
    DisplayMode.WEEKLY to "Weekly",
    DisplayMode.MONTHLY to "Monthly",
    DisplayMode.THREE_MONTHS to "3 Months",
    DisplayMode.SIX_MONTHS to "6 Months",
    DisplayMode.ONE_YEAR to "1 Year"
)
private val PRO_PERIODS = setOf(DisplayMode.THREE_MONTHS, DisplayMode.SIX_MONTHS, DisplayMode.ONE_YEAR)

/**
 * The period picker in the Records options menu and the Analysis period menu: the six periods one
 * below the other, right on the menu's background, and a highlight that glides to the [selected]
 * one when another is picked (the menu stays open, so the change can be seen). Without Pro, the
 * longer periods are dimmed with a PRO tag, and tapping one calls [onLockedTap] instead of [onSelect].
 */
@Composable
private fun PeriodPickerList(
    selected: DisplayMode,
    isPaid: Boolean,
    onSelect: (DisplayMode) -> Unit,
    onLockedTap: () -> Unit
) {
    val c = LocalAppColors.current
    val selectedIndex = PERIOD_PICKER_OPTIONS.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val highlightRow by animateFloatAsState(
        selectedIndex.toFloat(),
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "PeriodHighlightRow"
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "PERIOD",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = c.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            // The highlight: one row's size, placed (and moved while the animation runs) during
            // layout, under the rows. Menus measure their content's intrinsic size, which
            // BoxWithConstraints can't report, hence the plain layout modifier; for those
            // unbounded intrinsic queries the highlight takes no space of its own.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) return@layout layout(0, 0) {}
                        val rowHeight = constraints.maxHeight / PERIOD_PICKER_OPTIONS.size
                        val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(constraints.maxWidth, rowHeight))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(0, (rowHeight * highlightRow).roundToInt())
                        }
                    }
                    .background(c.accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                    .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            )
            Column {
                PERIOD_PICKER_OPTIONS.forEachIndexed { index, (mode, label) ->
                    val isSelected = index == selectedIndex
                    val locked = !isPaid && mode in PRO_PERIODS
                    val labelColor by animateColorAsState(if (isSelected) c.accent else c.text, label = "PeriodLabelColor")
                    val checkAlpha by animateFloatAsState(if (isSelected) 1f else 0f, label = "PeriodCheckAlpha")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { if (locked) onLockedTap() else onSelect(mode) }
                            .padding(horizontal = 6.dp)
                            .testTag("filter_mode_${mode.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            label,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (locked) 0.5f else 1f)
                        )
                        if (locked) {
                            Surface(color = Color(0xFFFFA000), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    "PRO", fontSize = 7.sp, color = Color.White, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        } else {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer {
                                        alpha = checkAlpha
                                        scaleX = 0.6f + 0.4f * checkAlpha
                                        scaleY = 0.6f + 0.4f * checkAlpha
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// GESTURE RECOGNITION OVERLAY
// Passively observes all touch strokes (never consumes events) and triggers:
//   • Draw "S"               → Scan Inbox
//   • Draw clockwise arc/⭕  → Backup
//   • Draw counter-clockwise arc/⭕ → Restore
// ──────────────────────────────────────────────────────────────────────────────

@Composable
fun GestureRecognitionOverlay(
    onScan: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    val c = LocalAppColors.current
    var strokePoints by remember { mutableStateOf<List<androidx.compose.ui.geometry.Offset>>(emptyList()) }
    var label by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize()) {
        // Draw the user's stroke as a glowing trail
        if (strokePoints.size > 1) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = Path()
                path.moveTo(strokePoints.first().x, strokePoints.first().y)
                strokePoints.drop(1).forEach { path.lineTo(it.x, it.y) }
                drawPath(
                    path = path,
                    color = c.accent.copy(alpha = 0.55f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = androidx.compose.ui.graphics.drawscope.Stroke.DefaultMiter.let {
                            androidx.compose.ui.graphics.StrokeJoin.Round
                        }
                    )
                )
            }
        }

        // Gesture feedback badge
        label?.let { lbl ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                color = c.accent.copy(alpha = 0.92f),
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 12.dp
            ) {
                Text(
                    lbl,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp)
                )
            }
        }

        // Invisible passthrough layer — observes touches via PointerEventPass.Final
        // so it never blocks scrolling, tapping, or swipe navigation below.
        Box(modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pts = mutableListOf(down.position)
                    strokePoints = pts.toList()

                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        event.changes.firstOrNull { it.id == down.id }?.let {
                            pts.add(it.position)
                            strokePoints = pts.toList()
                        }
                    } while (event.changes.any { it.pressed })

                    // Analyse stroke
                    val gesture = detectDrawnGesture(pts)
                    if (gesture != null) {
                        label = when (gesture) {
                            "SCAN"    -> "✦ Scanning Inbox…"
                            "BACKUP"  -> "✦ Backup…"
                            "RESTORE" -> "✦ Restore…"
                            else      -> null
                        }
                        scope.launch {
                            kotlinx.coroutines.delay(150)
                            when (gesture) {
                                "SCAN"    -> onScan()
                                "BACKUP"  -> onBackup()
                                "RESTORE" -> onRestore()
                            }
                            kotlinx.coroutines.delay(1400)
                            label = null
                            strokePoints = emptyList()
                        }
                    } else {
                        scope.launch {
                            kotlinx.coroutines.delay(250)
                            strokePoints = emptyList()
                        }
                    }
                }
            }
        )
    }
}

/**
 * Recognises three gesture shapes from a list of screen-space points:
 *
 *  "SCAN"    — Letter "S": non-closed stroke with ≥2 horizontal direction reversals
 *  "BACKUP"  — Clockwise arc/circle (positive shoelace signed area in screen coords)
 *  "RESTORE" — Counter-clockwise arc/circle (negative signed area)
 *
 * Returns null for any stroke that doesn't clearly match a shape, so normal
 * taps, scrolls, and swipes are never misidentified.
 */
private fun detectDrawnGesture(stroke: List<androidx.compose.ui.geometry.Offset>): String? {
    if (stroke.size < 12) return null

    // Total arc-length of the stroke
    val strokeLen = stroke.zipWithNext().sumOf { (a, b) ->
        sqrt(((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y)).toDouble())
    }.toFloat()
    if (strokeLen < 160f) return null   // too short — filter out taps & micro-swipes

    val minX = stroke.minOf { it.x }; val maxX = stroke.maxOf { it.x }
    val minY = stroke.minOf { it.y }; val maxY = stroke.maxOf { it.y }
    val w = maxX - minX
    val h = maxY - minY

    // ── Closed-loop test ──────────────────────────────────────────────────────
    val start = stroke.first(); val end = stroke.last()
    val closure = sqrt(((start.x - end.x) * (start.x - end.x) + (start.y - end.y) * (start.y - end.y)).toDouble()).toFloat()
    val isClosed = closure < strokeLen * 0.38f && w > 55f && h > 55f

    if (isClosed) {
        // Signed area via the shoelace formula.
        // In screen coords (Y downward): positive → clockwise, negative → CCW.
        var signedArea = 0.0
        for (i in stroke.indices) {
            val a = stroke[i]; val b = stroke[(i + 1) % stroke.size]
            signedArea += (a.x.toDouble() * b.y - b.x.toDouble() * a.y)
        }
        return if (signedArea > 0.0) "BACKUP" else "RESTORE"
    }

    // ── S-shape test ─────────────────────────────────────────────────────────
    // Must be taller than wide (portrait orientation of the letter),
    // have significant height, and at least 2 reversals on the X axis.
    if (h > 80f && w > 35f) {
        val xChanges = countDirectionChanges(stroke.map { it.x }, minDelta = w * 0.18f)
        if (xChanges >= 2) return "SCAN"
    }

    return null
}

/**
 * Counts how many times a 1-D sequence of float values reverses direction,
 * ignoring reversals smaller than [minDelta] to suppress noise.
 */
private fun countDirectionChanges(values: List<Float>, minDelta: Float = 15f): Int {
    var changes = 0
    var prevDir = 0
    var anchor = values.firstOrNull() ?: return 0
    for (v in values) {
        val delta = v - anchor
        if (kotlin.math.abs(delta) >= minDelta) {
            val dir = if (delta > 0) 1 else -1
            if (prevDir != 0 && dir != prevDir) changes++
            prevDir = dir
            anchor = v
        }
    }
    return changes
}

// ── Upcoming (planned income & expenses) ─────────────────────────────────────
// Reminders for future bills/income kept apart from transactions (see UpcomingSchedule), so
// they never change account balances, Records, Analytics or Budgets.

private fun upcomingRepeatLabel(frequency: String): String = when (frequency) {
    "WEEKLY" -> "Repeats weekly"
    "MONTHLY" -> "Repeats monthly"
    "YEARLY" -> "Repeats yearly"
    else -> "One-time"
}

private fun upcomingDayLabel(millis: Long): String {
    val sameYear = Calendar.getInstance().get(Calendar.YEAR) == Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)
    return SimpleDateFormat(if (sameYear) "d MMM" else "d MMM yyyy", Locale.getDefault()).format(Date(millis))
}

/** "This month" / "Next month" / "Last month", else "MMMM yyyy", for the month containing [millis]. */
private fun upcomingMonthLabel(millis: Long): String {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return when ((cal.get(Calendar.YEAR) - now.get(Calendar.YEAR)) * 12 + cal.get(Calendar.MONTH) - now.get(Calendar.MONTH)) {
        0 -> "This month"
        1 -> "Next month"
        -1 -> "Last month"
        else -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(millis))
    }
}

/** One row of the Upcoming screen — an item's next occurrence, or a Completed entry. */
private data class UpcomingRowData(
    val key: String,
    val title: String,
    val amount: Double,
    val type: String,
    val category: String,
    val frequency: String,
    val due: Long,
    val item: RecurringTransaction? = null,
    val entry: UpcomingDoneEntry? = null
)

@Composable
private fun UpcomingScreen(viewModel: FinanceViewModel, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val recurringAll by viewModel.allRecurringTransactions.collectAsStateWithLifecycle()
    val history by viewModel.upcomingDoneHistory.collectAsStateWithLifecycle()
    val newRows by viewModel.newUpcomingRows.collectAsStateWithLifecycle()
    val customCats by viewModel.allCustomCategories.collectAsStateWithLifecycle()
    val decimals by viewModel.accountAmountDecimals.collectAsStateWithLifecycle()
    val indianFormat by viewModel.useIndianNumberFormat.collectAsStateWithLifecycle()
    val decFormat = remember(decimals, indianFormat) { amountDecimalFormat(decimals, indianFormat) }
    var showCompleted by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editorItem by remember { mutableStateOf<RecurringTransaction?>(null) }
    var actionItem by remember { mutableStateOf<RecurringTransaction?>(null) }
    var actionEntry by remember { mutableStateOf<UpcomingDoneEntry?>(null) }
    var confirmDelete by remember { mutableStateOf<RecurringTransaction?>(null) }

    val items = remember(recurringAll) { recurringAll.filter { !it.autoLog } }
    val todayStart = UpcomingSchedule.startOfDay(System.currentTimeMillis())
    fun matchesQuery(vararg fields: String?): Boolean {
        val q = query.trim()
        return q.isEmpty() || fields.any { it?.contains(q, ignoreCase = true) == true }
    }
    fun categoryName(name: String) = CategoryResolver.resolve(name, customCats).displayName
    val rows: List<UpcomingRowData> = if (showCompleted) {
        history.filter { matchesQuery(it.title, categoryName(it.category)) }
            .sortedByDescending { it.dueDate }
            .map { UpcomingRowData(BillAutomation.doneRowKey(it.id), it.title, it.amount, it.type, it.category, it.frequency, it.dueDate, entry = it) }
    } else {
        items.mapNotNull { item -> UpcomingSchedule.nextDue(item)?.let { due -> item to due } }
            .filter { (item, _) -> matchesQuery(item.title, categoryName(item.category), item.note) }
            .sortedBy { it.second }
            .map { (item, due) -> UpcomingRowData(BillAutomation.itemRowKey(item.id), item.title, item.amount, item.type, item.category, item.frequency, due, item = item) }
    }
    // Rows are date-sorted, so groupBy keeps "overdue" (earliest) first on the Upcoming tab and the
    // newest month first on the Completed tab.
    val groups = rows.groupBy { row ->
        if (!showCompleted && row.due < todayStart) "overdue" else SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(row.due))
    }.toList()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        Surface(modifier = Modifier.fillMaxSize(), color = c.bg) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Surface(shadowElevation = 6.dp, color = c.bg) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                            Text("Upcoming", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.text)
                            Spacer(Modifier.height(1.dp))
                            Text(
                                "Planned bills & income · not counted in balances",
                                fontSize = 11.sp,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.text.copy(alpha = 0.07f))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = c.text, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                HorizontalDivider(color = c.text.copy(alpha = 0.15f), thickness = 1.dp)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "tabs") {
                        Surface(
                            color = c.panelBg,
                            shape = RoundedCornerShape(percent = 50),
                            border = BorderStroke(1.dp, c.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row {
                                listOf(false to "Upcoming", true to "Completed").forEach { (completedTab, label) ->
                                    val selected = showCompleted == completedTab
                                    val newCount = if (completedTab) {
                                        history.count { BillAutomation.doneRowKey(it.id) in newRows }
                                    } else {
                                        items.count { BillAutomation.itemRowKey(it.id) in newRows && UpcomingSchedule.nextDue(it) != null }
                                    }
                                    Text(
                                        if (newCount > 0) "$label · $newCount new" else label,
                                        color = if (selected) c.bg else c.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(if (selected) c.accent else Color.Transparent)
                                            .clickable { showCompleted = completedTab }
                                            .padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                    item(key = "search") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = {
                                    Text(if (showCompleted) "Search completed" else "Search upcoming", color = c.textTertiary, fontSize = 13.sp)
                                },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
                                trailingIcon = if (query.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { query = "" }) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Clear search",
                                                tint = c.textTertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = c.text,
                                    unfocusedTextColor = c.text,
                                    focusedBorderColor = c.accent,
                                    unfocusedBorderColor = c.border,
                                    cursorColor = c.accent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            // Add button right beside search, matching the field's height and corners.
                            FilledIconButton(
                                onClick = { editorItem = null; showEditor = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = c.accent, contentColor = c.bg),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add upcoming", modifier = Modifier.size(26.dp))
                            }
                        }
                    }
                    if (groups.isEmpty()) {
                        item(key = "empty") {
                            val (emptyTitle, emptyBody) = when {
                                query.isNotBlank() -> "No matches" to "Try a different name, category or note."
                                showCompleted -> "Nothing marked done yet" to "Items you mark as paid or received show up here."
                                items.isEmpty() -> Pair(
                                    "Nothing planned yet",
                                    "Tap + to add upcoming bills, subscriptions or expected income. " +
                                        "They're reminders only and never change account balances."
                                )
                                else -> "All caught up" to "Everything planned is marked done. Tap + to add something new."
                            }
                            Surface(
                                color = c.panelBg,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Event, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(40.dp))
                                    Text(emptyTitle, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.text, textAlign = TextAlign.Center)
                                    Text(emptyBody, fontSize = 12.sp, color = c.textSecondary, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                    groups.forEach { (groupKey, groupRows) ->
                        item(key = "group-$showCompleted-$groupKey") {
                            val isOverdue = groupKey == "overdue"
                            val net = groupRows.sumOf { if (it.type == "INCOME") it.amount else -it.amount }
                            Surface(
                                color = c.cardBg,
                                shape = if (c.isBorderless) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp),
                                border = if (c.isBorderless) null else BorderStroke(1.dp, if (isOverdue) c.expense.copy(alpha = 0.55f) else c.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            if (isOverdue) "Overdue" else upcomingMonthLabel(groupRows.first().due),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (isOverdue) c.expense else c.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                        AmountText(
                                            (if (net >= 0) "+" else "") + decFormat.format(net),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (net >= 0) c.income else c.expense
                                        )
                                    }
                                    groupRows.forEachIndexed { rowIdx, row ->
                                        if (rowIdx > 0) HorizontalDivider(color = c.divider)
                                        UpcomingRow(
                                            row = row,
                                            decFormat = decFormat,
                                            customCats = customCats,
                                            todayStart = todayStart,
                                            isNew = row.key in newRows,
                                            // Right on the row for what was marked from an SMS; for the rest it's in the dialog.
                                            onUndo = row.entry?.takeIf { it.paidBy != null && UpcomingSchedule.undoableItem(it, items) != null }
                                                ?.let { entry -> { viewModel.undoUpcomingDone(entry) } },
                                            onClick = {
                                                if (row.entry != null) actionEntry = row.entry else actionItem = row.item
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    actionItem?.let { item ->
        val cat = CategoryResolver.resolve(item.category, customCats)
        val due = UpcomingSchedule.nextDue(item)
        val isIncome = item.type == "INCOME"
        ModernDialogFrame(title = item.title, icon = cat.icon, iconColor = cat.color, onDismiss = { actionItem = null }) {
            AmountText(
                (if (isIncome) "+" else "-") + decFormat.format(item.amount),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = if (isIncome) c.income else c.expense
            )
            Text(
                listOfNotNull(due?.let { "Due ${upcomingDayLabel(it)}" }, upcomingRepeatLabel(item.frequency), cat.displayName).joinToString(" · "),
                fontSize = 12.sp,
                color = c.textSecondary
            )
            item.note?.let { Text(it, fontSize = 12.sp, color = c.textTertiary) }
            if (due != null) {
                val after = UpcomingSchedule.nextDue(item.copy(lastExecutedDate = due))
                Button(
                    onClick = { viewModel.markUpcomingDone(item); actionItem = null },
                    colors = ButtonDefaults.buttonColors(containerColor = c.income, contentColor = c.bg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isIncome) "Mark as received" else "Mark as paid", fontWeight = FontWeight.Bold)
                }
                Text(
                    if (after != null) "Next due after this: ${upcomingDayLabel(after)}" else "One-time, so it moves to Completed.",
                    fontSize = 11.sp,
                    color = c.textTertiary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { editorItem = item; showEditor = true; actionItem = null },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, c.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit")
                }
                OutlinedButton(
                    onClick = { confirmDelete = item; actionItem = null },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, c.expense.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.expense),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete")
                }
            }
        }
    }

    actionEntry?.let { entry ->
        val cat = CategoryResolver.resolve(entry.category, customCats)
        val isIncome = entry.type == "INCOME"
        val ownItem = UpcomingSchedule.undoableItem(entry, items)
        val canUndo = ownItem != null
        // Entries from before v2.60 don't hold the note and the billed amount, but their item may still have them.
        val note = entry.note ?: ownItem?.note
        val billed = if (entry.paidBy != null) entry.billedAmount ?: ownItem?.amount else null
        val amountNote = billed?.let { UpcomingSchedule.amountDifferenceNote(entry.amount, it, isIncome, amountDecimalFormat(2, indianFormat)) }
        ModernDialogFrame(title = entry.title, icon = cat.icon, iconColor = cat.color, onDismiss = { actionEntry = null }) {
            AmountText(
                (if (isIncome) "+" else "-") + decFormat.format(entry.amount),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = if (isIncome) c.income else c.expense
            )
            Text(
                "${if (isIncome) "Received" else "Paid"} · due ${upcomingDayLabel(entry.dueDate)} · marked ${upcomingDayLabel(entry.doneAt)}",
                fontSize = 12.sp,
                color = c.textSecondary
            )
            amountNote?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text) }
            note?.let { Text(it, fontSize = 12.sp, color = c.textTertiary) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (canUndo) {
                    Button(
                        onClick = { viewModel.undoUpcomingDone(entry); actionEntry = null },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Undo", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { viewModel.removeUpcomingDoneEntry(entry); actionEntry = null },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, c.expense.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.expense),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Remove", maxLines = 1)
                }
            }
        }
    }

    confirmDelete?.let { item ->
        val fromSms = com.example.utils.BillMatcher.isFromSms(item)
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete \"${item.title}\"?", fontWeight = FontWeight.Bold, color = c.text) },
            text = {
                Text(
                    "It's removed from Upcoming. Anything already marked done stays in Completed." +
                        if (fromSms) " It came from an SMS, so Scan Inbox adds it again unless you pick \"Don't add again\"." else "",
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                if (fromSms) {
                    TextButton(onClick = { viewModel.deleteUpcomingItem(item, neverAgain = true); confirmDelete = null }) {
                        Text("Don't add again", color = c.expense)
                    }
                }
                TextButton(onClick = { viewModel.deleteUpcomingItem(item); confirmDelete = null }) {
                    Text("Delete", color = c.expense, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel", color = c.textSecondary) }
            },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg
        )
    }

    if (showEditor) {
        val editing = editorItem
        UpcomingEditorDialog(
            existing = editing,
            customCats = customCats,
            onSave = { title, amount, category, type, frequency, dueDate, note ->
                viewModel.saveUpcomingItem(editing, title, amount, category, type, frequency, dueDate, note)
                showEditor = false
                editorItem = null
            },
            onDelete = editing?.let { item -> { confirmDelete = item; showEditor = false; editorItem = null } },
            onDismiss = { showEditor = false; editorItem = null }
        )
    }
}

@Composable
private fun UpcomingRow(
    row: UpcomingRowData,
    decFormat: DecimalFormat,
    customCats: List<CustomCategory>,
    todayStart: Long,
    isNew: Boolean = false,
    onUndo: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val c = LocalAppColors.current
    val cat = remember(row.category, customCats) { CategoryResolver.resolve(row.category, customCats) }
    val isIncome = row.type == "INCOME"
    val completed = row.entry != null
    val overdue = !completed && row.due < todayStart
    val tomorrowStart = remember(todayStart) { Calendar.getInstance().apply { timeInMillis = todayStart; add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis }
    val dayAfterStart = remember(todayStart) { Calendar.getInstance().apply { timeInMillis = todayStart; add(Calendar.DAY_OF_YEAR, 2) }.timeInMillis }
    val dueLabel = when {
        completed -> "${upcomingDayLabel(row.due)} ✓"
        overdue -> "Due ${upcomingDayLabel(row.due)}"
        row.due < tomorrowStart -> "Today"
        row.due < dayAfterStart -> "Tomorrow"
        else -> upcomingDayLabel(row.due)
    }
    val status = when {
        !completed -> ""
        row.entry?.paidBy != null -> if (isIncome) "Received automatically · " else "Paid automatically · "
        else -> if (isIncome) "Received · " else "Paid · "
    }
    val fromSms = row.item?.let { com.example.utils.BillMatcher.isFromSms(it) } == true
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(cat.color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isNew) {
                    Spacer(Modifier.width(6.dp))
                    Surface(color = c.income.copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            "NEW",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.income,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                status + (if (fromSms) "From SMS · " else "") + upcomingRepeatLabel(row.frequency) + " · " + cat.displayName,
                fontSize = 11.sp,
                color = c.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            AmountText(
                (if (isIncome) "+" else "-") + decFormat.format(row.amount),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                color = if (isIncome) c.income else c.expense,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                dueLabel,
                fontSize = 10.sp,
                color = if (overdue) c.expense else c.textTertiary,
                fontWeight = if (overdue) FontWeight.Bold else FontWeight.Normal
            )
            if (onUndo != null) {
                Text(
                    "Undo",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.accent,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onUndo).padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/** In-app reminder listing Upcoming items that are past their date, and credit card bills to pay in the next few days. */
@Composable
private fun OverdueReminderDialog(
    viewModel: FinanceViewModel,
    items: List<RecurringTransaction>,
    onView: () -> Unit,
    onLater: () -> Unit
) {
    val c = LocalAppColors.current
    val customCats by viewModel.allCustomCategories.collectAsStateWithLifecycle()
    val decimals by viewModel.accountAmountDecimals.collectAsStateWithLifecycle()
    val indianFormat by viewModel.useIndianNumberFormat.collectAsStateWithLifecycle()
    val decFormat = remember(decimals, indianFormat) { amountDecimalFormat(decimals, indianFormat) }
    val todayStart = remember { UpcomingSchedule.startOfDay(System.currentTimeMillis()) }
    val rows = remember(items) { items.mapNotNull { item -> UpcomingSchedule.nextDue(item)?.let { item to it } } }
    val (overdue, cardBills) = rows.partition { (_, due) -> due < todayStart }
    val maxRows = 5
    ModernDialogFrame(
        title = when {
            cardBills.isEmpty() -> if (rows.size == 1) "1 overdue item" else "${rows.size} overdue items"
            overdue.isEmpty() -> if (rows.size == 1) "1 card bill to pay" else "${rows.size} card bills to pay"
            else -> "${rows.size} bills need attention"
        },
        icon = if (overdue.isEmpty()) Icons.Default.CreditCard else Icons.Default.Event,
        iconColor = if (overdue.isEmpty()) c.accent else c.expense,
        onDismiss = onLater,
        actions = {
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onLater,
                colors = ButtonDefaults.buttonColors(containerColor = c.text.copy(alpha = 0.10f), contentColor = c.text),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Later", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onView,
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("View", fontWeight = FontWeight.Bold)
            }
        }
    ) {
        if (overdue.isNotEmpty()) {
            Text("These are past their date and not marked as paid or received yet.", fontSize = 13.sp, color = c.textSecondary)
        }
        if (cardBills.isNotEmpty()) {
            Text(
                "Pay card bills at least ${UpcomingReminders.CARD_SETTLE_DAYS} days early, so the payment reaches the card by the due date.",
                fontSize = 13.sp,
                color = c.textSecondary
            )
        }
        Column {
            (overdue.take(maxRows) + cardBills.take(maxRows)).forEach { (item, due) ->
                val isIncome = item.type == "INCOME"
                val cat = CategoryResolver.resolve(item.category, customCats)
                // Rounded so a 23 or 25 hour daylight-saving day still counts as one day.
                val daysAgo = ((todayStart - UpcomingSchedule.startOfDay(due)) / 86_400_000.0).roundToInt().coerceAtLeast(1)
                val daysLeft = UpcomingSchedule.daysUntil(due, todayStart)
                val dueText = when {
                    daysLeft < 0 -> "${if (isIncome) "Expected" else "Due"} ${upcomingDayLabel(due)}, " +
                        (if (daysAgo == 1) "1 day ago" else "$daysAgo days ago")
                    daysLeft <= UpcomingReminders.CARD_SETTLE_DAYS -> "${UpcomingSchedule.statusLabel(item.type, daysLeft)}, pay now"
                    else -> {
                        val payBy = Calendar.getInstance().apply { timeInMillis = due; add(Calendar.DAY_OF_YEAR, -UpcomingReminders.CARD_SETTLE_DAYS) }
                        "${UpcomingSchedule.statusLabel(item.type, daysLeft)}, pay by ${upcomingDayLabel(payBy.timeInMillis)}"
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(cat.color.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            dueText,
                            fontSize = 11.sp,
                            color = if (daysLeft <= UpcomingReminders.CARD_SETTLE_DAYS) c.expense else c.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    AmountText(
                        (if (isIncome) "+" else "-") + decFormat.format(item.amount),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = if (isIncome) c.income else c.expense,
                        maxLines = 1
                    )
                }
            }
        }
        val hidden = rows.size - minOf(overdue.size, maxRows) - minOf(cardBills.size, maxRows)
        if (hidden > 0) {
            Text("And $hidden more.", fontSize = 12.sp, color = c.textTertiary)
        }
    }
}

@Composable
private fun UpcomingEditorDialog(
    existing: RecurringTransaction?,
    customCats: List<CustomCategory>,
    onSave: (title: String, amount: Double, category: String, type: String, frequency: String, dueDate: Long, note: String?) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var type by remember { mutableStateOf(if (existing?.type == "INCOME") "INCOME" else "EXPENSE") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember {
        mutableStateOf(existing?.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var category by remember { mutableStateOf(existing?.category ?: "OTHERS") }
    var frequency by remember { mutableStateOf(existing?.frequency?.takeIf { it in UpcomingSchedule.FREQUENCIES } ?: "MONTHLY") }
    // The date shown is the NEXT due date — saving restarts the schedule from it.
    var dueDate by remember {
        mutableStateOf(existing?.let { UpcomingSchedule.nextDue(it) ?: it.startDate } ?: UpcomingSchedule.startOfDay(System.currentTimeMillis()))
    }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var showCategoryPicker by remember { mutableStateOf(false) }
    val categoriesForType = remember(type, customCats) { CategoryResolver.getAll(customCats).filter { it.type == type } }
    val selectedCat = remember(category, customCats) { CategoryResolver.resolve(category, customCats) }
    val amount = amountText.replace(",", "").trim().toDoubleOrNull()
    val canSave = title.isNotBlank() && amount != null && amount > 0.0
    val pickerCtx = remember(c.isDark, context) {
        android.view.ContextThemeWrapper(context, if (c.isDark) android.R.style.Theme_Material_Dialog else android.R.style.Theme_Material_Light_Dialog)
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.border,
        focusedLabelColor = c.accent,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.accent
    )

    ModernDialogFrame(
        title = if (existing == null) "New upcoming" else "Edit upcoming",
        icon = Icons.Default.Event,
        iconColor = c.accent,
        onDismiss = onDismiss,
        actions = {
            if (onDelete != null) {
                TextButton(onClick = onDelete) { Text("Delete", color = c.expense, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = c.text.copy(alpha = 0.10f), contentColor = c.text),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onSave(title.trim(), amount ?: 0.0, category, type, frequency, dueDate, note.trim().ifBlank { null }) },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.bg),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }
    ) {
        Surface(
            color = c.panelBg,
            shape = RoundedCornerShape(percent = 50),
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row {
                listOf("EXPENSE" to "Expense", "INCOME" to "Income").forEach { (key, label) ->
                    val selected = type == key
                    Text(
                        label,
                        color = if (selected) c.bg else c.textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(if (selected) (if (key == "INCOME") c.income else c.expense) else Color.Transparent)
                            .clickable {
                                if (type != key) {
                                    type = key
                                    category = if (key == "INCOME") "INCOME_OTHERS" else "OTHERS"
                                }
                            }
                            .padding(vertical = 9.dp)
                    )
                }
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            placeholder = { Text(if (type == "INCOME") "e.g. Salary" else "e.g. Monthly rent", color = c.textTertiary) },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        // Typed in the expense or income color, like the amount in Edit Transaction.
        val amountColor = if (type == "INCOME") c.income else c.expense
        OutlinedTextField(
            value = amountText,
            onValueChange = { v -> amountText = v.filter { it.isDigit() || it == '.' || it == ',' } },
            label = { Text("Amount (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = amountColor),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = amountColor,
                unfocusedTextColor = amountColor,
                focusedBorderColor = amountColor,
                unfocusedBorderColor = amountColor.copy(alpha = 0.5f),
                focusedLabelColor = amountColor,
                unfocusedLabelColor = amountColor.copy(alpha = 0.7f),
                cursorColor = amountColor
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = selectedCat.displayName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Category") },
                leadingIcon = { Icon(selectedCat.icon, contentDescription = null, tint = selectedCat.color, modifier = Modifier.size(18.dp)) },
                trailingIcon = { Icon(Icons.Default.ExpandMore, contentDescription = null, tint = c.textSecondary) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            // Invisible overlay to intercept taps (a readOnly TextField doesn't fire onClick)
            Box(modifier = Modifier.matchParentSize().clickable { showCategoryPicker = true })
        }
        Column {
            Text("DUE DATE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = dueDate }
                    DatePickerDialog(pickerCtx, { _, y, m, d ->
                        dueDate = Calendar.getInstance().apply { clear(); set(y, m, d) }.timeInMillis
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, c.accent.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp), tint = c.accent)
                Spacer(Modifier.width(6.dp))
                Text(SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(dueDate)), fontSize = 13.sp)
            }
        }
        Column {
            Text("REPEATS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(UpcomingSchedule.ONCE to "One-time", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly", "YEARLY" to "Yearly").forEach { (key, label) ->
                    val selected = frequency == key
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        color = if (selected) c.accent else c.textSecondary,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) c.accent.copy(alpha = 0.12f) else Color.Transparent)
                            .border(1.dp, if (selected) c.accent else c.border, RoundedCornerShape(10.dp))
                            .clickable { frequency = key }
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            maxLines = 3,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showCategoryPicker) {
        CategorySelectionDialog(
            categories = categoriesForType,
            selectedCategoryName = category,
            clearCategoryName = if (type == "INCOME") "INCOME_OTHERS" else "OTHERS",
            onSelect = { category = it; showCategoryPicker = false },
            onDismiss = { showCategoryPicker = false }
        )
    }
}
