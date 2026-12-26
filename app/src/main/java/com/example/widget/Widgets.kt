package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.example.MainActivity
import com.example.R
import com.example.amountDecimalFormat
import com.example.budgetProgressColor
import com.example.computeWalletBalances
import com.example.data.CategoryResolver
import com.example.data.FinanceDatabase
import com.example.ui.theme.AppColors
import com.example.ui.theme.appColorsFor
import com.example.utils.UpcomingSchedule
import com.example.utils.isProActive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Home screen widgets: this month, upcoming bills and quick add. They show what was in the database when
// they were last refreshed: on leaving the app, after an SMS import, a reminder or an answered bill, and
// at midnight. Android draws them from RemoteViews, so their looks are set by name and number here.

/** What the widgets show, read from the database in one go. */
internal data class WidgetData(
    val month: String,
    val spent: Double,
    /** Spending counted against [budget], which leaves out other categories when Budgets does. */
    val budgetSpent: Double,
    val budget: Double,
    val received: Double,
    val balance: Double,
    val bills: List<WidgetBill>,
    /** Overdue, or due within the next 7 days. */
    val dueSoon: Int
)

internal data class WidgetBill(val title: String, val amount: Double, val income: Boolean, val due: Long, val icon: ImageVector, val color: Color)

object Widgets {
    const val HIDE_AMOUNTS_PREF = "widget_hide_amounts"
    internal const val ACTION_NEW_DAY = "com.example.widget.NEW_DAY"
    internal const val HIDDEN = "₹••••"
    private const val TAG = "Widgets"
    private val PROVIDERS = listOf(MonthWidget::class.java, BillsWidget::class.java, QuickAddWidget::class.java)

    /** Redraws the widgets in the background, if any are on the home screen. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch { update(app) }
    }

    /** Redraws every widget on the home screen (or only [ids]) and returns once that's done. */
    suspend fun update(context: Context, ids: IntArray? = null) {
        try {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val placed = PROVIDERS.flatMap { type -> manager.getAppWidgetIds(ComponentName(context, type)).map { it to type } }
                .filter { ids == null || it.first in ids }
            if (placed.isEmpty()) return
            val look = WidgetLook(context)
            val data = if (placed.all { it.second == QuickAddWidget::class.java }) null else read(context)
            placed.forEach { (id, type) ->
                val views = when (type) {
                    MonthWidget::class.java -> monthViews(context, look, data!!, heightOf(context, manager.getAppWidgetOptions(id)))
                    BillsWidget::class.java -> billsViews(context, look, data!!, heightOf(context, manager.getAppWidgetOptions(id)))
                    else -> quickAddViews(context, look)
                }
                manager.updateAppWidget(id, views)
            }
            if (data != null) wakeAtMidnight(context)
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't refresh the widgets: ${e.message}", e)
        }
    }

    /** "Today" and "Tomorrow" change at midnight, and so may the month. Doesn't wake a sleeping phone; it runs once that's next on. */
    private fun wakeAtMidnight(context: Context) {
        val midnight = Calendar.getInstance().apply { timeInMillis = UpcomingSchedule.startOfDay(timeInMillis); add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        val operation = PendingIntent.getBroadcast(
            context, 0, Intent(context, MonthWidget::class.java).setAction(ACTION_NEW_DAY), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, midnight + 5_000, operation)
    }

    /** The widget's height in dp the way the phone is held now, or 0 when the home screen doesn't say. */
    private fun heightOf(context: Context, options: Bundle?): Int {
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        return options?.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
    }

    internal suspend fun read(context: Context, now: Long = System.currentTimeMillis()): WidgetData {
        val dao = FinanceDatabase.getDatabase(context).financeDao()
        val prefs = settings(context)
        val transactions = dao.getAllTransactionsOnce()
        val accounts = dao.getAllAccountsOnce()
        val customCategories = dao.getAllCustomCategoriesOnce()
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val thisMonth = monthKey.format(Date(now))
        val monthStart = Calendar.getInstance().apply { timeInMillis = UpcomingSchedule.startOfDay(now); set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
        val inMonth = transactions.filter { it.timestamp >= monthStart && monthKey.format(Date(it.timestamp)) == thisMonth }
        val expenses = inMonth.filter { it.type == "EXPENSE" }

        // The same sums as the Budgets and Accounts screens.
        val expenseCategories = CategoryResolver.getAll(customCategories).filter { it.type == "EXPENSE" }.map { it.name.lowercase() }.toSet()
        val budgets = dao.getAllBudgetsOnce().filter { it.monthYear == thisMonth }
        val budgeted = budgets.map { it.category.lowercase() }.toSet()
        val budgetedOnly = prefs.getBoolean("budget_show_budgeted_only", false) && isProActive(context)
        val balances = computeWalletBalances(transactions, accounts, prefs.getBoolean("carry_over_previous_amount", true))

        val today = UpcomingSchedule.startOfDay(now)
        val nextWeek = Calendar.getInstance().apply { timeInMillis = today; add(Calendar.DAY_OF_YEAR, 8) }.timeInMillis
        val bills = dao.getAllRecurringTransactionsSync().filter { !it.autoLog }
            .mapNotNull { item ->
                val due = UpcomingSchedule.nextDue(item) ?: return@mapNotNull null
                val category = CategoryResolver.resolve(item.category, customCategories)
                WidgetBill(item.title, item.amount, item.type == "INCOME", due, category.icon, category.color)
            }
            .sortedBy { it.due }
        return WidgetData(
            month = SimpleDateFormat("MMMM", Locale.getDefault()).format(Date(now)),
            spent = expenses.sumOf { it.amount },
            budgetSpent = expenses.filter { !budgetedOnly || it.category.lowercase() in budgeted }.sumOf { it.amount },
            budget = budgets.filter { it.category.lowercase() in expenseCategories }.sumOf { it.amountLimit },
            received = inMonth.filter { it.type == "INCOME" }.sumOf { it.amount },
            // Cards count as what is owed on them.
            balance = accounts.filter { it.type in setOf("BANK", "WALLET", "CASH", "CREDIT_CARD") }
                .sumOf { balances[it.name] ?: if (it.type == "CREDIT_CARD") it.balance else 0.0 },
            bills = bills,
            dueSoon = bills.count { it.due < nextWeek }
        )
    }

    internal fun settings(context: Context) = context.getSharedPreferences("finance_settings", Context.MODE_PRIVATE)

    // ── The widgets ─────────────────────────────────────────────────────────

    internal fun monthViews(context: Context, look: WidgetLook, data: WidgetData, height: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_month)
        val hasBudget = data.budget > 0
        val left = data.budget - data.budgetSpent
        look.card(views)
        look.text(views, R.id.month_label, "${data.month} · spent".uppercase(Locale.getDefault())) { it.textSecondary }
        look.text(views, R.id.month_spent, look.amount(data.spent)) { it.text }
        look.tint(views, R.id.month_add_tile) { it.accent }
        look.tint(views, R.id.month_add_icon) { it.bg }

        views.setViewVisibility(R.id.month_bar, if (hasBudget) View.VISIBLE else View.GONE)
        if (hasBudget) {
            look.tint(views, R.id.month_bar_track) { it.text.copy(alpha = 0.12f).compositeOver(look.cardColor(it)) }
            // How full the bar is also tells about the amounts, so it stays empty when they're hidden.
            val share = if (look.hideAmounts) 0f else (data.budgetSpent / data.budget).toFloat().coerceIn(0f, 1f)
            views.setImageViewBitmap(R.id.month_bar_fill, bar(share))
            look.tint(views, R.id.month_bar_fill) { budgetProgressColor(data.budgetSpent / data.budget * 100, it) }
        }

        // A widget made very low keeps the headline and the bar.
        views.setViewVisibility(R.id.month_details, if (height in 1..104) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.month_left_box, if (hasBudget) View.VISIBLE else View.GONE)
        val over = left < 0 && !look.hideAmounts
        look.text(views, R.id.month_left_label, context.getString(if (over) R.string.widget_over_budget else R.string.widget_budget_left)) { it.textSecondary }
        look.text(views, R.id.month_left, look.amount(if (over) -left else left)) { if (over) it.expense else it.text }
        look.text(views, R.id.month_received_label, context.getString(R.string.widget_received)) { it.textSecondary }
        look.text(views, R.id.month_received, look.amount(data.received)) { it.income }
        look.text(views, R.id.month_balance_label, context.getString(R.string.widget_balance)) { it.textSecondary }
        look.text(views, R.id.month_balance, if (look.hideTotals) HIDDEN else look.amount(data.balance)) { it.text }

        views.setOnClickPendingIntent(R.id.widget_root, open(context, "records"))
        views.setOnClickPendingIntent(R.id.month_add, open(context, "add_expense"))
        return views
    }

    internal fun billsViews(context: Context, look: WidgetLook, data: WidgetData, height: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_bills)
        look.card(views)
        look.text(views, R.id.bills_label, context.getString(R.string.widget_upcoming)) { it.textSecondary }
        look.text(views, R.id.bills_count, if (data.dueSoon > 0) "${data.dueSoon} due this week" else "") { look.orange(it) }
        views.removeAllViews(R.id.bills_list)
        // The heading and the padding take 40dp, each bill 44dp.
        val rows = if (height <= 0) 3 else ((height - 40) / 44).coerceIn(1, 12)
        data.bills.take(rows).forEach { bill -> views.addView(R.id.bills_list, billRow(context, look, bill)) }
        look.text(views, R.id.bills_empty, context.getString(R.string.widget_no_bills)) { it.textSecondary }
        views.setViewVisibility(R.id.bills_list, if (data.bills.isEmpty()) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.bills_empty, if (data.bills.isEmpty()) View.VISIBLE else View.GONE)
        views.setOnClickPendingIntent(R.id.widget_root, open(context, "upcoming"))
        return views
    }

    private fun billRow(context: Context, look: WidgetLook, bill: WidgetBill): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_bill_row)
        val today = UpcomingSchedule.startOfDay(System.currentTimeMillis())
        val inDays = Math.round((bill.due - today) / 86_400_000.0).toInt()
        val due = when {
            inDays < 0 -> "Overdue since " + SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(bill.due))
            inDays == 0 -> "Today"
            inDays == 1 -> "Tomorrow"
            else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(bill.due))
        }
        look.tint(row, R.id.bill_tile) { bill.color.copy(alpha = 0.18f).compositeOver(look.cardColor(it)) }
        row.setImageViewBitmap(R.id.bill_icon, picture(bill.icon))
        look.tint(row, R.id.bill_icon) { bill.color }
        look.text(row, R.id.bill_title, bill.title) { it.text }
        look.text(row, R.id.bill_due, due) { if (inDays < 0) it.expense else if (inDays <= 1) look.orange(it) else it.textSecondary }
        // No amount yet, for a bill that varies.
        val amount = if (bill.amount <= 0.0) "" else if (look.hideAmounts) HIDDEN else (if (bill.income) "+" else "") + look.amount(bill.amount)
        look.text(row, R.id.bill_amount, amount) { if (bill.income) it.income else it.text }
        return row
    }

    internal fun quickAddViews(context: Context, look: WidgetLook): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
        look.card(views)
        look.tint(views, R.id.add_expense_tile) { it.expense.copy(alpha = 0.18f).compositeOver(look.cardColor(it)) }
        look.tint(views, R.id.add_expense_icon) { it.expense }
        look.text(views, R.id.add_expense_label, context.getString(R.string.widget_expense)) { it.expense }
        look.tint(views, R.id.add_income_tile) { it.income.copy(alpha = 0.18f).compositeOver(look.cardColor(it)) }
        look.tint(views, R.id.add_income_icon) { it.income }
        look.text(views, R.id.add_income_label, context.getString(R.string.widget_income)) { it.income }
        views.setOnClickPendingIntent(R.id.add_expense, open(context, "add_expense"))
        views.setOnClickPendingIntent(R.id.add_income, open(context, "add_income"))
        return views
    }

    /** Opens the app at [target] (see FinanceViewModel.setPendingDeepLink). */
    private fun open(context: Context, target: String): PendingIntent = PendingIntent.getActivity(
        context, 0,
        // The action keeps the targets apart; Android ignores extras when it compares two of these.
        Intent(context, MainActivity::class.java).setAction("com.example.widget.$target").putExtra(MainActivity.EXTRA_DEEPLINK_TARGET, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** A bar filled up to [share], in white for tinting. It is stretched to the widget's width. */
    private fun bar(share: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(600, 16, Bitmap.Config.ARGB_8888)
        if (share > 0f) Canvas(bitmap).drawRoundRect(
            0f, 0f, (bitmap.width * share).coerceAtLeast(16f), 16f, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
        )
        return bitmap
    }

    /** One of the app's icons as a picture, in white for tinting. */
    private fun picture(icon: ImageVector): Bitmap {
        val size = 72
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { scale(size / icon.viewportWidth, size / icon.viewportHeight) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
        fun draw(group: VectorGroup) {
            for (node in group) when (node) {
                is VectorGroup -> draw(node)
                is VectorPath -> canvas.drawPath(PathParser().addPathNodes(node.pathData).toPath().asAndroidPath(), paint)
            }
        }
        draw(icon.root)
        return bitmap
    }
}

/** The app's theme and settings, as far as widgets follow them. */
internal class WidgetLook(context: Context) {
    private val prefs = Widgets.settings(context)
    private val theme = prefs.getString("theme_mode", "system") ?: "system"
    private val phoneIsDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val light = appColorsFor(theme, systemDark = false)
    private val dark = appColorsFor(theme, systemDark = true)
    private val format = amountDecimalFormat(0, prefs.getBoolean("use_indian_number_format", true))

    /** The home screen is visible to others while the app itself is locked, so amounts are left out there unless allowed in Settings. */
    val hideAmounts = prefs.getBoolean("app_lock_enabled", false) && prefs.getBoolean(Widgets.HIDE_AMOUNTS_PREF, true)
    /** Also when the eye on Records has hidden the balances. */
    val hideTotals = hideAmounts || !prefs.getBoolean("show_total", true)

    fun amount(value: Double): String = if (hideAmounts) Widgets.HIDDEN else format.format(value)

    fun cardColor(colors: AppColors): Color = colors.bg

    fun orange(colors: AppColors): Color = if (colors.isDark) Color(0xFFFF9800) else Color(0xFFC25700)

    fun card(views: RemoteViews) = tint(views, R.id.widget_card, ::cardColor)

    fun tint(views: RemoteViews, id: Int, color: (AppColors) -> Color) = paint(views, id, "setColorFilter", color)

    fun text(views: RemoteViews, id: Int, text: String, color: (AppColors) -> Color) {
        views.setTextViewText(id, text)
        paint(views, id, "setTextColor", color)
    }

    /** With the Device theme (from Android 12) the widget gets both colors, so it turns dark or light together with the phone. */
    private fun paint(views: RemoteViews, id: Int, method: String, color: (AppColors) -> Color) {
        if (theme == "system" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) views.setColorInt(id, method, color(light).toArgb(), color(dark).toArgb())
        else views.setInt(id, method, color(if (phoneIsDark) dark else light).toArgb())
    }
}

/** Redraws on Android's requests: a widget was added or resized, or the phone restarted. */
sealed class AppWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) = redraw(context, intArrayOf(id))

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Widgets.ACTION_NEW_DAY) redraw(context, null) else super.onReceive(context, intent)
    }

    private fun redraw(context: Context, ids: IntArray?) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Widgets.update(app, ids)
            } finally {
                pending.finish()
            }
        }
    }
}

class MonthWidget : AppWidget()
class BillsWidget : AppWidget()
class QuickAddWidget : AppWidget()
