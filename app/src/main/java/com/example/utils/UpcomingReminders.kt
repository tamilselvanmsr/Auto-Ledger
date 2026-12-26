package com.example.utils

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.example.data.FinanceDatabase
import com.example.data.FinanceRepository
import com.example.data.RecurringTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** One reminder to show: an Upcoming item whose next due date is near or already past. */
data class UpcomingReminder(
    val itemId: Int,
    val itemTitle: String,
    val title: String,
    val text: String,
    val summaryLine: String,
    val daysUntilDue: Int // 0 = today, negative = overdue
)

/**
 * Daily 9 AM system reminders for Upcoming items (see [UpcomingSchedule]). Each item's next
 * unpaid due date is announced 3, 2 and 1 day(s) before, on the day itself, and every day after
 * that until it's marked done. The wording deliberately avoids dashes.
 */
object UpcomingReminders {
    const val LEAD_DAYS = 3

    /** Credit card bills are shown when the app opens from this many days before they're due... */
    const val CARD_LEAD_DAYS = 7

    /** ...because a card payment can take this long to reach the card. */
    const val CARD_SETTLE_DAYS = 3
    // "_v2" because Android keeps a channel's importance once it exists: the first one was DEFAULT
    // (no pop-up, no vibration), so it's replaced the same way Budget Alerts and Backup Status were.
    internal const val CHANNEL_ID = "upcoming_reminders_v2"
    private const val OLD_CHANNEL_ID = "upcoming_reminders"
    private const val GROUP_KEY = "upcoming_reminders"
    private const val SUMMARY_ID = 72_000
    private const val ITEM_ID_BASE = 72_001
    private const val DAY_MS = 86_400_000.0

    fun notificationId(itemId: Int) = ITEM_ID_BASE + itemId

    /** Reminders for the day containing [now], most overdue first. */
    fun build(items: List<RecurringTransaction>, now: Long, amountFormat: DecimalFormat): List<UpcomingReminder> {
        val todayStart = UpcomingSchedule.startOfDay(now)
        return items.filter { !it.autoLog }.mapNotNull { item ->
            val due = UpcomingSchedule.nextDue(item) ?: return@mapNotNull null
            // Rounded rather than truncated, so a 23 or 25 hour daylight-saving day still counts as one day.
            val days = ((UpcomingSchedule.startOfDay(due) - todayStart) / DAY_MS).roundToInt()
            if (days > LEAD_DAYS) null else reminderFor(item, due, days, now, amountFormat)
        }.sortedBy { it.daysUntilDue }
    }

    /** What to remind about when the app opens: overdue items and credit card bills due soon, earliest first. */
    fun launchPrompt(items: List<RecurringTransaction>, now: Long): List<RecurringTransaction> = items.filter { !it.autoLog }
        .mapNotNull { item -> UpcomingSchedule.nextDue(item)?.let { item to it } }
        .filter { (item, due) ->
            val days = UpcomingSchedule.daysUntil(due, now)
            days < 0 || (days <= CARD_LEAD_DAYS && BillMatcher.isCardBill(item))
        }
        .sortedBy { it.second }.map { it.first }

    private fun reminderFor(item: RecurringTransaction, due: Long, days: Int, now: Long, fmt: DecimalFormat): UpcomingReminder {
        val income = item.type == "INCOME"
        val name = item.title
        val amount = fmt.format(item.amount)
        val date = dateLabel(due, now)
        val dueWord = if (income) "expected" else "due"
        val doneWord = if (income) "received" else "paid"
        val daysAgo = if (-days == 1) "1 day ago" else "${-days} days ago"
        val title: String
        val text: String
        val status: String
        when {
            days < 0 -> {
                title = if (income) "$name not received yet" else "$name is overdue"
                text = "$amount was $dueWord on $date ($daysAgo). Tap to mark it as $doneWord."
                status = if (income) "expected $daysAgo" else "overdue by ${if (-days == 1) "1 day" else "${-days} days"}"
            }
            days == 0 -> {
                title = "$name $dueWord today"
                text = "$amount is $dueWord today. Tap to mark it as $doneWord once ${if (income) "it arrives" else "done"}."
                status = "$dueWord today"
            }
            days == 1 -> {
                title = "$name $dueWord tomorrow"
                text = "$amount is $dueWord tomorrow ($date). Tap to view or mark it as $doneWord."
                status = "$dueWord tomorrow"
            }
            else -> {
                title = "$name $dueWord in $days days"
                text = "$amount is $dueWord on $date. Tap to view or mark it as $doneWord."
                status = "$dueWord in $days days"
            }
        }
        return UpcomingReminder(item.id, name, title, text, "$name: $amount $status", days)
    }

    private fun dateLabel(millis: Long, now: Long): String {
        val year = { t: Long -> Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.YEAR) }
        return SimpleDateFormat(if (year(millis) == year(now)) "EEE, d MMM" else "EEE, d MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    /** "Rent and Broadband", "Rent, Broadband and Salary", "Rent, Broadband and 2 more". */
    fun summaryText(reminders: List<UpcomingReminder>): String {
        val names = reminders.map { it.itemTitle }
        return when {
            names.size <= 1 -> names.firstOrNull() ?: ""
            names.size == 2 -> "${names[0]} and ${names[1]}"
            names.size == 3 -> "${names[0]}, ${names[1]} and ${names[2]}"
            else -> "${names[0]}, ${names[1]} and ${names.size - 2} more"
        }
    }

    /** Shows one notification per reminder (each replaces that item's notification from the day
     *  before), grouped under a summary when there are several. Skipped without the Android 13+
     *  notification permission. */
    fun post(context: Context, reminders: List<UpcomingReminder>) {
        if (reminders.isEmpty()) return
        try {
            ensureChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val manager = NotificationManagerCompat.from(context)
            val openUpcoming = openUpcomingIntent(context)
            val grouped = reminders.size >= 2
            reminders.forEach { r ->
                val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle(r.title)
                    .setContentText(r.text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(r.text))
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    // Pops up with sound and vibration like Budget Alerts (Android 8+ takes this from the channel).
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setGroup(GROUP_KEY)
                    .setAutoCancel(true)
                    .setContentIntent(openUpcoming)
                // Several at once alert once, through the summary, instead of buzzing for each one.
                if (grouped) builder.setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                manager.notify(notificationId(r.itemId), builder.build())
            }
            if (grouped) {
                val title = "${reminders.size} upcoming reminders"
                val inbox = NotificationCompat.InboxStyle().setBigContentTitle(title)
                reminders.forEach { inbox.addLine(it.summaryLine) }
                val summary = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle(title)
                    .setContentText(summaryText(reminders))
                    .setStyle(inbox)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setGroup(GROUP_KEY)
                    .setGroupSummary(true)
                    .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                    .setAutoCancel(true)
                    .setContentIntent(openUpcoming)
                    .build()
                manager.notify(SUMMARY_ID, summary)
            } else {
                manager.cancel(SUMMARY_ID)
            }
        } catch (e: Exception) {
            Log.w("UpcomingReminders", "Couldn't post upcoming reminders: ${e.message}", e)
        }
    }

    /** Clears an item's reminder once it's marked done, edited or deleted. */
    fun cancel(context: Context, itemId: Int) {
        try {
            val manager = NotificationManagerCompat.from(context)
            manager.cancel(notificationId(itemId))
            manager.cancel(SUMMARY_ID)
        } catch (_: Exception) {}
    }

    /** Creates the HIGH importance "Upcoming Reminders" channel, with vibration like Budget Alerts
     *  (also called at app start, so it's listed in the app's notification settings before the first
     *  reminder), and removes the first, DEFAULT importance one. Re-creating an existing channel only
     *  refreshes its name and description; the user's own channel settings are kept. */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.deleteNotificationChannel(OLD_CHANNEL_ID)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Upcoming Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders at 9 AM for upcoming and overdue bills and expected income"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 250, 250)
                enableLights(true)
            }
        )
    }

    internal fun openUpcomingIntent(context: Context): PendingIntent {
        val intent = Intent(context, com.example.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(com.example.MainActivity.EXTRA_DEEPLINK_TARGET, "upcoming")
        }
        return PendingIntent.getActivity(
            context, "upcoming".hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Fires the Upcoming reminders at 9:00 AM local time every day with an exact, wall-clock AlarmManager
 * alarm that may wake the phone from Doze. A WorkManager delay can't promise that: it counts time from
 * when it was queued (so clock and time zone changes are ignored) and Doze can hold it back for hours.
 */
object UpcomingReminderScheduler {
    const val ACTION_REMIND = "com.example.action.UPCOMING_REMINDERS"
    private const val TAG = "UpcomingReminders"
    private const val REMIND_HOUR = 9
    private const val REQUEST_CODE = 72_000
    private const val PREFS = "finance_settings"
    private const val LAST_RUN_DAY = "upcoming_reminders_last_run_day"
    private const val LAST_RUN_WALL = "upcoming_reminders_last_run_wall"
    private const val LAST_RUN_ELAPSED = "upcoming_reminders_last_run_elapsed"
    private const val LEGACY_WORK_NAME = "upcoming_reminders_daily"
    private const val FALLBACK_WINDOW_MS = 10 * 60_000L
    private const val DUPLICATE_WINDOW_MS = 60_000L
    private val runLock = Mutex()

    /** 9:00 AM local time on the day containing [now]. */
    fun runTimeOn(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, REMIND_HOUR)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** The first 9:00 AM local time after [now]. */
    fun nextRunAt(now: Long): Long {
        val today = runTimeOn(now)
        return if (today > now) today else Calendar.getInstance().apply { timeInMillis = today; add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    }

    /** True when today's 9 AM has passed without a run (the phone was off at 9, for example). */
    fun missedTodaysRun(now: Long, lastRunDay: String?): Boolean =
        lastRunDay != null && now >= runTimeOn(now) && lastRunDay != dayKey(now)

    private fun dayKey(millis: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    /**
     * Called at app start and after a reboot, a clock or time zone change, an app update or a change
     * in exact-alarm access: posts today's reminders right away if today's 9 AM run was missed, then
     * arms the alarm for the next 9 AM.
     */
    suspend fun ensureScheduled(context: Context) {
        try {
            // The first builds of this feature queued the 9 AM run with WorkManager; the alarm replaces it.
            WorkManager.getInstance(context).cancelUniqueWork(LEGACY_WORK_NAME)
        } catch (_: Exception) {}
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastRunDay = prefs.getString(LAST_RUN_DAY, null)
        if (lastRunDay == null) {
            // First start of this scheduler (install or update): a 9 AM already passed today counts as
            // done, so installing or updating later in the day doesn't post a burst of reminders.
            prefs.edit().putString(LAST_RUN_DAY, if (now >= runTimeOn(now)) dayKey(now) else "").apply()
        } else if (missedTodaysRun(now, lastRunDay)) {
            runNow(context)
            return
        }
        arm(context, nextRunAt(now))
    }

    /** Posts today's reminders, then arms the alarm for the next 9 AM. */
    suspend fun runNow(context: Context) = runLock.withLock {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        // A forward clock change past 9 AM can deliver the alarm and the missed-run catch-up together.
        val justRan = prefs.contains(LAST_RUN_ELAPSED) &&
            elapsed - prefs.getLong(LAST_RUN_ELAPSED, 0L) in 0 until DUPLICATE_WINDOW_MS &&
            abs(now - prefs.getLong(LAST_RUN_WALL, 0L)) < DUPLICATE_WINDOW_MS
        if (!justRan) {
            try {
                val amountFormat = com.example.amountDecimalFormat(
                    prefs.getInt("account_amount_decimals", 0),
                    prefs.getBoolean("use_indian_number_format", true)
                )
                val repo = FinanceRepository(FinanceDatabase.getDatabase(context).financeDao())
                UpcomingReminders.post(context, UpcomingReminders.build(repo.getAllRecurringTransactionsSync(), now, amountFormat))
            } catch (e: Exception) {
                Log.w(TAG, "Upcoming reminder run failed: ${e.message}", e)
            }
        }
        prefs.edit()
            .putString(LAST_RUN_DAY, dayKey(now))
            .putLong(LAST_RUN_WALL, now)
            .putLong(LAST_RUN_ELAPSED, elapsed)
            .apply()
        // Always arm tomorrow's run, even after a failure, so the reminders never stop.
        arm(context, nextRunAt(now))
    }

    private fun arm(context: Context, at: Long) {
        try {
            val manager = context.getSystemService(AlarmManager::class.java) ?: return
            val operation = PendingIntent.getBroadcast(
                context, REQUEST_CODE,
                Intent(context, UpcomingReminderReceiver::class.java).setAction(ACTION_REMIND),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
                    return
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Exact alarm not allowed: ${e.message}")
            }
            // Without exact-alarm access (only if it was revoked on Android 12), use the tightest
            // window Android allows an inexact alarm.
            manager.setWindow(AlarmManager.RTC_WAKEUP, at, FALLBACK_WINDOW_MS, operation)
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't schedule upcoming reminders: ${e.message}", e)
        }
    }
}

/**
 * Runs the 9 AM Upcoming reminders, and re-arms that alarm after a reboot (alarms don't survive
 * one), a clock or time zone change, an app update or a change in exact-alarm access.
 */
class UpcomingReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == UpcomingReminderScheduler.ACTION_REMIND) {
                    UpcomingReminderScheduler.runNow(appContext)
                } else {
                    UpcomingReminderScheduler.ensureScheduled(appContext)
                }
                com.example.widget.Widgets.update(appContext)
            } catch (e: Exception) {
                Log.w("UpcomingReminders", "Upcoming reminder broadcast failed: ${e.message}", e)
            } finally {
                result.finish()
            }
        }
    }
}
