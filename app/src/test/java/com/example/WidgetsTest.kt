package com.example

import android.app.Application
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.ListView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.Account
import com.example.data.BudgetEntry
import com.example.data.FinanceDatabase
import com.example.data.RecurringTransaction
import com.example.data.TransactionEntry
import com.example.utils.UpcomingSchedule
import com.example.widget.WidgetBill
import com.example.widget.WidgetData
import com.example.widget.WidgetLook
import com.example.widget.Widgets
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the home screen widgets the way a launcher does, from their RemoteViews. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
class WidgetsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val prefs = app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE)
    private val day = 86_400_000L
    private val today = UpcomingSchedule.startOfDay(System.currentTimeMillis())
    private val sample = WidgetData(
        month = "December", spent = 19480.0, budgetSpent = 19480.0, budget = 30000.0, received = 52000.0, balance = 84310.0,
        bills = listOf(
            WidgetBill("Electricity", 1240.0, false, today + day, Icons.Default.Bolt, Color(0xFFFFB300)),
            WidgetBill("Card bill", 6480.0, false, today + 4 * day, Icons.Default.CreditCard, Color(0xFFF43F5E)),
            WidgetBill("Internet", 799.0, false, today + 7 * day, Icons.Default.Wifi, Color(0xFF3B82F6)),
            WidgetBill("Rent", 12000.0, false, today + 9 * day, Icons.Default.Bolt, Color(0xFF3B82F6))
        ),
        dueSoon = 3
    )

    @Before fun reset() {
        prefs.edit().clear().putString("theme_mode", "dark").commit()
    }

    @After fun close() {
        prefs.edit().clear().commit()
    }

    private fun month(data: WidgetData = sample, width: Int = 340, height: Int = 160) = Widgets.monthViews(app, WidgetLook(app), data, width, height)

    private fun draw(name: String, views: RemoteViews, widthDp: Int, heightDp: Int): View {
        val density = app.resources.displayMetrics.density
        val width = (widthDp * density).toInt()
        val height = (heightDp * density).toInt()
        val view = views.apply(app, AppWidgetHostView(app))
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/outputs/roborazzi/widget-$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return view
    }

    private fun View.textOf(id: Int) = findViewById<TextView>(id).text.toString()

    /** A list row's ids are its own: looked up from the widget they give the picker's sample row. */
    private fun View.firstBill(): View = findViewById<ListView>(R.id.bills_list).getChildAt(0)

    @Test fun `this month leads with the balance and explains the budget bar`() {
        val view = draw("month-dark", month(), 340, 160)
        assertEquals("₹84,310", view.textOf(R.id.month_balance))
        assertEquals("₹52,000", view.textOf(R.id.month_received))
        assertEquals("₹19,480", view.textOf(R.id.month_spent))
        assertEquals("₹10,520", view.textOf(R.id.month_left))
        assertEquals("December budget", view.textOf(R.id.month_note))
        assertEquals("65% of ₹30,000 used", view.textOf(R.id.month_used))
        prefs.edit().putString("theme_mode", "gold").commit()
        val over = draw("month-gold", month(sample.copy(budgetSpent = 31250.0, spent = 31250.0)), 340, 160)
        assertEquals("Over budget", over.textOf(R.id.month_left_label))
        assertEquals("₹1,250", over.textOf(R.id.month_left))
        prefs.edit().putString("theme_mode", "light").commit()
        draw("month-light", month(sample.copy(balance = 1284310.0, received = 152000.0)), 380, 190)
        val plain = draw("month-no-budget", month(sample.copy(budget = 0.0)), 340, 160)
        assertEquals(View.GONE, plain.findViewById<View>(R.id.month_bar).visibility)
        assertEquals("Received and spent in December", plain.textOf(R.id.month_note))
    }

    @Test fun `a small month widget keeps the balance and what fits`() {
        fun View.shows(id: Int) = findViewById<View>(id).visibility == View.VISIBLE
        val middle = draw("month-middle", month(height = 130), 340, 130)
        assertEquals(listOf(true, false), listOf(middle.shows(R.id.month_details), middle.shows(R.id.month_budget)))
        val low = draw("month-low", month(height = 104), 340, 104)
        assertEquals(listOf(false, true), listOf(low.shows(R.id.month_details), low.shows(R.id.month_budget)))
        val narrow = draw("month-narrow", month(width = 250), 250, 160)
        assertEquals(false, narrow.shows(R.id.month_balance_box))
        assertEquals("₹84,310", narrow.textOf(R.id.month_balance))
    }

    @Test fun `amounts are hidden while App Lock is on, unless allowed`() {
        prefs.edit().putBoolean("app_lock_enabled", true).commit()
        val hidden = draw("month-hidden", month(), 340, 160)
        listOf(R.id.month_spent, R.id.month_left, R.id.month_received, R.id.month_balance).forEach { assertEquals(Widgets.HIDDEN, hidden.textOf(it)) }
        assertEquals("", hidden.textOf(R.id.month_used))
        val bills = draw("bills-hidden", Widgets.billsViews(app, WidgetLook(app), sample), 340, 180)
        assertEquals(Widgets.HIDDEN, bills.firstBill().textOf(R.id.bill_amount))
        prefs.edit().putBoolean(Widgets.HIDE_AMOUNTS_PREF, false).commit()
        assertEquals("₹19,480", draw("month-allowed", month(), 340, 160).textOf(R.id.month_spent))
    }

    @Test fun `upcoming lists every bill and scrolls`() {
        val many = sample.copy(bills = List(3) { sample.bills }.flatten())
        val view = draw("bills-dark", Widgets.billsViews(app, WidgetLook(app), many), 340, 180)
        val list = view.findViewById<ListView>(R.id.bills_list)
        assertEquals(12, list.adapter.count)
        assertTrue("more than fits: ${list.childCount}", list.childCount in 3..4 && list.canScrollVertically(1))
        assertEquals("Tomorrow", view.firstBill().textOf(R.id.bill_due))
        assertEquals("3 due this week", view.textOf(R.id.bills_count))
        assertEquals(30, Widgets.billRows(app, WidgetLook(app), sample.copy(bills = List(20) { sample.bills }.flatten())).size)
        prefs.edit().putString("theme_mode", "light").commit()
        val none = draw("bills-empty", Widgets.billsViews(app, WidgetLook(app), sample.copy(bills = emptyList(), dueSoon = 0)), 340, 160)
        assertEquals(View.VISIBLE, none.findViewById<View>(R.id.bills_empty).visibility)
    }

    @Test fun `quick add draws in the phone's own colours`() {
        prefs.edit().putString("theme_mode", "system").commit()
        draw("add-device", Widgets.quickAddViews(app, WidgetLook(app)), 160, 80)
        prefs.edit().putString("theme_mode", "dark").commit()
        draw("add-dark", Widgets.quickAddViews(app, WidgetLook(app)), 160, 80)
    }

    @Test fun `the figures come from this month's records, budgets and planned bills`() = runBlocking {
        val dao = FinanceDatabase.getDatabase(app).financeDao()
        dao.clearAllTransactions()
        dao.clearAllBudgets()
        dao.clearAllRecurringTransactions()
        val now = System.currentTimeMillis()
        fun record(amount: Double, type: String, time: Long) =
            TransactionEntry(title = "Sample", amount = amount, category = if (type == "INCOME") "SALARY" else "FOOD", type = type, timestamp = time)
        dao.insertTransactions(listOf(record(250.0, "EXPENSE", now), record(100.0, "EXPENSE", now), record(900.0, "INCOME", now), record(75.0, "EXPENSE", now - 40 * day)))
        dao.insertBudget(BudgetEntry(category = "FOOD", amountLimit = 1000.0, monthYear = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(now))))
        fun bill(title: String, inDays: Int, automatic: Boolean = false) = RecurringTransaction(
            title = title, amount = 50.0, category = "BILLS", type = "EXPENSE", frequency = UpcomingSchedule.ONCE,
            startDate = today + inDays * day, endDate = today + inDays * day, autoLog = automatic
        )
        listOf(bill("Later", 20), bill("Soon", 2), bill("Not a bill", 1, automatic = true)).forEach { dao.insertRecurringTransaction(it) }
        listOf("BANK" to "Bank", "DEBIT_CARD" to "Card").forEach { (type, name) -> dao.insertAccount(Account(name = name, balance = 500.0, type = type)) }
        val data = Widgets.read(app, now)
        val accounts = dao.getAllAccountsOnce()
        val balances = computeWalletBalances(dao.getAllTransactionsOnce(), accounts, true)
        assertEquals("the same total as Net Wallet Assets", accounts.sumOf { balances[it.name] ?: 0.0 }, data.balance, 0.001)
        assertEquals(listOf(350.0, 350.0, 1000.0, 900.0), listOf(data.spent, data.budgetSpent, data.budget, data.received))
        assertEquals(listOf("Soon", "Later"), data.bills.map { it.title })
        assertEquals(1, data.dueSoon)
    }
}
