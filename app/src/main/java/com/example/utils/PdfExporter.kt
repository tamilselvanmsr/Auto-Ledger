package com.example.utils

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.toArgb
import com.example.amountDecimalFormat
import com.example.computeWalletBalances
import com.example.data.CategoryResolver
import com.example.data.Account
import com.example.data.CustomCategory
import com.example.data.RecurringTransaction
import com.example.data.TransactionEntry
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PdfExporter {

    // ─── Page constants ───────────────────────────────────────────────────────
    private const val PW = 595f   // A4 width  (pts)
    private const val PH = 842f   // A4 height (pts)
    private const val M  = 28f    // margin

    // ─── Palette ──────────────────────────────────────────────────────────────
    private val C_BG_DARK  = Color.parseColor("#0F172A")
    private val C_BG_MID   = Color.parseColor("#1E293B")
    private val C_ACCENT   = Color.parseColor("#0EA5E9")
    private val C_TEAL     = Color.parseColor("#0F766E")
    private val C_PURPLE   = Color.parseColor("#6D28D9")
    private val C_INC      = Color.parseColor("#047857")
    private val C_INC_BG   = Color.parseColor("#ECFDF5")
    private val C_INC_ALT  = Color.parseColor("#D1FAE5")
    private val C_EXP      = Color.parseColor("#BE123C")
    private val C_EXP_BG   = Color.parseColor("#FFF1F2")
    private val C_EXP_ALT  = Color.parseColor("#FFE4E6")
    private val C_TRACK    = Color.parseColor("#E2E8F0")
    private val C_ROW_ALT  = Color.parseColor("#F1F5F9")
    private val C_TEXT     = Color.parseColor("#0F172A")
    private val C_MUTED    = Color.parseColor("#64748B")
    private val C_WHITE    = Color.WHITE
    private val C_DIVIDER  = Color.parseColor("#CBD5E1")

    // Set at the start of every export call from the caller's number-format preferences —
    // [fmtAmt] reads this so every amount in the PDF (cards, tables, summaries) matches the
    // in-app Indian/Global grouping and decimal-places settings instead of a hardcoded format.
    private var amtFormat = amountDecimalFormat(2, false)

    fun exportToPdfBytes(
        transactions: List<TransactionEntry>,
        accounts: List<Account>,
        customCategories: List<CustomCategory>,
        decimals: Int = 2,
        indianFormat: Boolean = false,
        upcoming: List<RecurringTransaction> = emptyList(),
        upcomingDone: List<UpcomingDoneEntry> = emptyList()
    ): ByteArray {
        amtFormat = amountDecimalFormat(decimals, indianFormat)
        // ─── Build monthly data ──────────────────────────────────────────────
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val dateFormat  = SimpleDateFormat("dd MMM yy", Locale.getDefault())
        val timeFormat  = SimpleDateFormat("HH:mm", Locale.getDefault())
        val tsFormat    = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

        val monthlyGroups = transactions
            .filter { it.type == "INCOME" || it.type == "EXPENSE" }
            .groupBy { monthFormat.format(Date(it.timestamp)) }
            .toSortedMap()

        val allTx = transactions.filter { it.type == "INCOME" || it.type == "EXPENSE" }
        val grandInc = allTx.filter { it.type == "INCOME" }.sumOf { it.amount }
        val grandExp = allTx.filter { it.type == "EXPENSE" }.sumOf { it.amount }

        val sections = mutableListOf<MonthlyPdfSection>()
        // Opening/closing balances are the REAL net wallet balance (via the same logic used
        // everywhere else in the app — honors each account's base balance, BALANCE_UPDATE
        // syncs, and TRANSFERs), not just a running sum of this period's income minus expense.
        // The latter silently diverges from reality whenever a manual balance sync/adjustment
        // ever touched an account, since none of that is captured by INCOME/EXPENSE rows.
        fun monthBounds(monthKey: String): Pair<Long, Long> {
            val (y, m) = monthKey.split("-").map { it.toInt() }
            val cal = Calendar.getInstance()
            cal.clear()
            cal.set(y, m - 1, 1, 0, 0, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            cal.add(Calendar.MILLISECOND, -1)
            return start to cal.timeInMillis
        }
        fun netWalletBalanceAt(cutoff: Long): Double =
            computeWalletBalances(transactions.filter { it.timestamp <= cutoff }, accounts, carryOverPreviousAmount = true, consolidate = false)
                .values.sum()
        monthlyGroups.forEach { (month, monthTx) ->
            val inc = monthTx.filter { it.type == "INCOME" }.sumOf { it.amount }
            val exp = monthTx.filter { it.type == "EXPENSE" }.sumOf { it.amount }
            val net = inc - exp
            val (monthStart, monthEnd) = monthBounds(month)
            val opening = netWalletBalanceAt(monthStart - 1)
            val closing = netWalletBalanceAt(monthEnd)
            val expTx = monthTx.filter { it.type == "EXPENSE" }
            val totExp = expTx.sumOf { it.amount }
            val breakdown = expTx.groupBy { it.category }.map { (cat, entries) ->
                val resolved = CategoryResolver.resolve(cat, customCategories)
                MonthlyPdfBreakdown(
                    name  = resolved.displayName,
                    // .toArgb() correctly converts a Compose Color — bit-masking .value
                    // directly (as this used to) produced garbage that always rendered black.
                    color = resolved.color.toArgb(),
                    total = entries.sumOf { it.amount },
                    pct   = if (totExp > 0.0) entries.sumOf { it.amount } / totExp else 0.0
                )
            }.sortedByDescending { it.total }
            sections += MonthlyPdfSection(month, opening, inc, exp, net, closing,
                monthTx.sortedByDescending { it.timestamp }, breakdown)
        }

        // ─── PDF document state ───────────────────────────────────────────────
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PW.toInt(), PH.toInt(), pageNum).create())
        var cv: Canvas = page.canvas
        var y = M

        fun finishAndNextPage() {
            drawPageFooter(cv, pageNum)
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PW.toInt(), PH.toInt(), pageNum).create())
            cv = page.canvas
            y = M
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PH - M - 16f) finishAndNextPage()
        }

        // ─── COVER PAGE ───────────────────────────────────────────────────────
        // Dark header band — title, subtitle and the generated date all share one row
        // instead of three stacked lines.
        cv.drawRect(0f, 0f, PW, 64f, p(C_BG_DARK))
        val titlePaint = paint(20f, C_WHITE, bold = true)
        cv.drawText("AutoLedger", M, 40f, titlePaint)
        cv.drawText("Financial Report", M + titlePaint.measureText("AutoLedger") + 10f, 40f, paint(12f, C_ACCENT))
        cv.drawText("Generated: ${tsFormat.format(Date())}", PW - M, 40f, paintRight(9f, C_MUTED))

        y = 80f

        // Overall summary cards
        val cardW = (PW - M * 2 - 16f) / 3f
        drawCard(cv, "Total Income",   grandInc, M,                  y, cardW, C_TEAL)
        drawCard(cv, "Total Expense",  grandExp, M + cardW + 8f,     y, cardW, C_EXP)
        drawCard(cv, "Net Balance",    grandInc - grandExp,
            M + (cardW + 8f) * 2, y, cardW,
            if (grandInc >= grandExp) C_INC else C_EXP)
        y += 62f

        // Overall income vs expense bar
        y += 8f
        cv.drawText("Income vs Expense Overview", M, y, paint(10f, C_BG_DARK, bold = true))
        y += 14f
        val maxVal = maxOf(grandInc, grandExp, 1.0)
        val barZoneW = PW - M * 2
        drawLabeledBar(cv, "Income",  grandInc, (grandInc / maxVal).toFloat(), M, y, barZoneW, C_TEAL)
        y += 22f
        drawLabeledBar(cv, "Expense", grandExp, (grandExp / maxVal).toFloat(), M, y, barZoneW, C_EXP)
        y += 28f

        // Monthly overview mini-table
        cv.drawText("Monthly Overview", M, y, paint(10f, C_BG_DARK, bold = true))
        y += 22f
        val colM = floatArrayOf(M, M + 90f, M + 200f, M + 310f, M + 420f)
        drawTableHeader(
            cv, y, floatArrayOf(colM[0], colM[2] - 6f, colM[3] - 6f, colM[4] - 6f, PW - M - 6f),
            arrayOf("Month", "Income", "Expense", "Net", "Closing Balance"),
            booleanArrayOf(false, true, true, true, true)
        )
        y += 20f

        sections.sortedByDescending { it.month }.forEach { s ->
            ensureSpace(18f)
            val netColor = if (s.net >= 0) C_INC else C_EXP
            val gcColor  = if (s.closingBalance >= 0) C_ACCENT else C_EXP
            cv.drawText(s.month,                             colM[0], y, paint(9f, C_TEXT))
            cv.drawText(fmtAmt(s.income),   colM[2] - 6f, y, paintRight(9f, C_INC, bold = true))
            cv.drawText(fmtAmt(s.expense),  colM[3] - 6f, y, paintRight(9f, C_EXP, bold = true))
            cv.drawText(fmtAmt(s.net),      colM[4] - 6f, y, paintRight(9f, netColor, bold = true))
            cv.drawText(fmtAmt(s.closingBalance), PW - M - 6f, y, paintRight(9f, gcColor, bold = true))
            // Divider drawn right below THIS row's own text (not after the y increment) so it
            // doesn't visually drift toward the next row's content.
            cv.drawLine(M, y + 5f, PW - M, y + 5f, p(C_DIVIDER, strokeWidth = 0.5f))
            y += 18f
        }
        // Closing Balance isn't a sum of the columns before it, so say what it is.
        ensureSpace(14f)
        cv.drawText(CLOSING_BALANCE_NOTE, M, y + 2f, paint(7.5f, C_MUTED))
        y += 12f

        // ─── ACCOUNT BALANCES TABLE ───────────────────────────────────────────
        if (accounts.isNotEmpty()) {
            // Compute actual balances (same logic as computeWalletBalances)
            val latestSnap = mutableMapOf<String, Pair<Long, Double>>()
            for (tx in transactions) {
                if (tx.type != "BALANCE_UPDATE") continue
                val name = tx.getAccountName()
                val prev = latestSnap[name]
                if (prev == null || tx.timestamp > prev.first) latestSnap[name] = tx.timestamp to tx.amount
            }
            val computedBal: Map<String, Double> = accounts.associate { acc ->
                val snap = latestSnap[acc.name]
                var bal = snap?.second ?: acc.balance
                for (tx in transactions) {
                    if (tx.type == "DUPLICATE" || tx.type == "BALANCE_UPDATE") continue
                    if (snap != null && tx.timestamp <= snap.first) continue
                    when {
                        tx.type == "INCOME"   && tx.getAccountName() == acc.name -> bal += tx.amount
                        tx.type == "EXPENSE"  && tx.getAccountName() == acc.name -> bal -= tx.amount
                        tx.type == "TRANSFER" && tx.getAccountName() == acc.name -> bal -= tx.amount
                        tx.type == "TRANSFER" && run {
                            val n = tx.note ?: ""; val s = n.indexOf("[To: "); val e = if (s >= 0) n.indexOf("]", s + 5) else -1
                            if (s >= 0 && e > s) n.substring(s + 5, e) else null
                        } == acc.name -> {
                            val ds = latestSnap[acc.name]
                            if (ds == null || tx.timestamp > ds.first) bal += tx.amount
                        }
                    }
                }
                acc.name to bal
            }

            ensureSpace(20f + accounts.size * 18f)
            y += 14f
            cv.drawText("Account Balances", M, y, paint(10f, C_BG_DARK, bold = true))
            y += 22f
            val colA = floatArrayOf(M, M + 185f, M + 290f, M + 400f)
            drawTableHeader(
                cv, y, floatArrayOf(colA[0], colA[1], colA[3] - 6f, PW - M - 6f),
                arrayOf("Account", "Type", "Current Balance", "Income / Expense"),
                booleanArrayOf(false, false, true, true)
            )
            y += 20f
            // Bank Accounts, Credit Cards, Wallets, Cash — instead of the DB's alphabetical
            // order — matching how the Accounts Center groups them in-app.
            accounts.sortedBy { accountTypeSortOrder(it.type) }.forEach { acc ->
                ensureSpace(16f)
                val bal = computedBal[acc.name] ?: acc.balance
                val balColor = if (bal >= 0) C_INC else C_EXP
                val activity = transactions
                    .filter { it.getAccountName() == acc.name }
                val inc = activity.filter { it.type == "INCOME" }.sumOf { it.amount }
                val exp = activity.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                val typeLabel = when (acc.type) {
                    "BANK" -> "Bank"; "CREDIT_CARD" -> "Credit Card"; "DEBIT_CARD" -> "Debit Card"
                    "CASH" -> "Cash"; "WALLET" -> "Wallet"; else -> acc.type
                }
                cv.drawText(acc.name.take(30),   colA[0], y, paint(8.5f, C_TEXT))
                cv.drawText(typeLabel,           colA[1], y, paint(8.5f, C_MUTED))
                cv.drawText(fmtAmt(bal),         colA[3] - 6f, y, paintRight(8.5f, balColor, bold = true))
                cv.drawText("${fmtAmt(inc)} / ${fmtAmt(exp)}", PW - M - 6f, y, paintRight(8.5f, C_TEXT))
                cv.drawLine(M, y + 5f, PW - M, y + 5f, p(C_DIVIDER, strokeWidth = 0.5f))
                y += 18f
            }
        }

        // ─── UPCOMING BILLS & INCOME ──────────────────────────────────────────
        // Planned items (never part of any balance) by next due date, then the ones marked done.
        val now = System.currentTimeMillis()
        val planned = upcoming.filter { !it.autoLog }
            .mapNotNull { item -> UpcomingSchedule.nextDue(item)?.let { due -> item to due } }
            .sortedBy { it.second }
        if (planned.isNotEmpty() || upcomingDone.isNotEmpty()) {
            finishAndNextPage()
            cv.drawRoundRect(RectF(M, y, PW - M, y + 36f), 10f, 10f, p(C_BG_DARK))
            cv.drawText("Upcoming Bills & Income", M + 14f, y + 24f, paint(14f, C_WHITE, bold = true))
            y += 48f

            val bills = planned.filter { it.first.type != "INCOME" }
            val overdueBills = bills.filter { UpcomingSchedule.daysUntil(it.second, now) < 0 }
            val cw = (PW - M * 2 - 16f) / 3f
            drawCard(cv, "Bills to Pay", bills.sumOf { it.first.amount }, M, y, cw, C_EXP)
            drawCard(cv, "Income Expected", planned.filter { it.first.type == "INCOME" }.sumOf { it.first.amount }, M + cw + 8f, y, cw, C_TEAL)
            drawCard(cv, "Overdue Bills (${overdueBills.size})", overdueBills.sumOf { it.first.amount }, M + (cw + 8f) * 2, y, cw, C_PURPLE)
            y += 62f

            fun rowBackground(isInc: Boolean, alt: Boolean) = if (isInc) (if (alt) C_INC_ALT else C_INC_BG) else (if (alt) C_EXP_ALT else C_EXP_BG)

            if (planned.isNotEmpty()) {
                ensureSpace(66f)
                cv.drawRoundRect(RectF(M, y, PW - M, y + 26f), 8f, 8f, p(C_BG_MID))
                cv.drawText("Planned (${planned.size})", M + 10f, y + 18f, paint(10f, C_WHITE, bold = true))
                y += 38f
                val cols = floatArrayOf(M, M + 62f, M + 190f, M + 272f, M + 320f)
                drawTableHeader(
                    cv, y, floatArrayOf(cols[0], cols[1], cols[2], cols[3], cols[4], PW - M - 6f),
                    arrayOf("Due", "Title", "Category", "Repeats", "Status", "Amount"),
                    booleanArrayOf(false, false, false, false, false, true)
                )
                y += 20f
                planned.forEachIndexed { idx, (item, due) ->
                    ensureSpace(18f)
                    val isInc = item.type == "INCOME"
                    val days = UpcomingSchedule.daysUntil(due, now)
                    cv.drawRect(M, y - 13f, PW - M, y + 5f, p(rowBackground(isInc, idx % 2 != 0)))
                    cv.drawText(dateFormat.format(Date(due)), cols[0], y, paint(8.5f, C_TEXT))
                    cv.drawText(trim(item.title, 22), cols[1], y, paint(8.5f, C_TEXT))
                    cv.drawText(trim(CategoryResolver.resolve(item.category, customCategories).displayName, 14), cols[2], y, paint(8.5f, C_MUTED))
                    cv.drawText(UpcomingSchedule.repeatsLabel(item.frequency), cols[3], y, paint(8.5f, C_MUTED))
                    val statusPaint = paint(8.5f, if (days < 0) C_EXP else C_TEXT, bold = days < 0)
                    cv.drawText(trim(UpcomingSchedule.statusLabel(item.type, days), 20), cols[4], y, statusPaint)
                    cv.drawText(fmtAmt(if (isInc) item.amount else -item.amount), PW - M - 6f, y, paintRight(8.5f, if (isInc) C_INC else C_EXP, bold = true))
                    y += 18f
                }
                y += 12f
            }

            if (upcomingDone.isNotEmpty()) {
                val done = upcomingDone.sortedByDescending { it.doneAt }
                ensureSpace(66f)
                cv.drawRoundRect(RectF(M, y, PW - M, y + 26f), 8f, 8f, p(C_TEAL))
                cv.drawText("Completed (${done.size})", M + 10f, y + 18f, paint(10f, C_WHITE, bold = true))
                y += 38f
                val cols = floatArrayOf(M, M + 62f, M + 124f, M + 280f, M + 380f)
                drawTableHeader(
                    cv, y, floatArrayOf(cols[0], cols[1], cols[2], cols[3], cols[4], PW - M - 6f),
                    arrayOf("Due", "Done", "Title", "Category", "Repeats", "Amount"),
                    booleanArrayOf(false, false, false, false, false, true)
                )
                y += 20f
                done.forEachIndexed { idx, entry ->
                    ensureSpace(18f)
                    val isInc = entry.type == "INCOME"
                    cv.drawRect(M, y - 13f, PW - M, y + 5f, p(rowBackground(isInc, idx % 2 != 0)))
                    cv.drawText(dateFormat.format(Date(entry.dueDate)), cols[0], y, paint(8.5f, C_TEXT))
                    cv.drawText(dateFormat.format(Date(entry.doneAt)), cols[1], y, paint(8.5f, C_MUTED))
                    cv.drawText(trim(entry.title, 26), cols[2], y, paint(8.5f, C_TEXT))
                    cv.drawText(trim(CategoryResolver.resolve(entry.category, customCategories).displayName, 16), cols[3], y, paint(8.5f, C_MUTED))
                    cv.drawText(UpcomingSchedule.repeatsLabel(entry.frequency), cols[4], y, paint(8.5f, C_MUTED))
                    cv.drawText(fmtAmt(if (isInc) entry.amount else -entry.amount), PW - M - 6f, y, paintRight(8.5f, if (isInc) C_INC else C_EXP, bold = true))
                    y += 18f
                }
            }
        }

        // ─── PER-MONTH SECTIONS ───────────────────────────────────────────────
        sections.sortedByDescending { it.month }.forEach { s ->
            finishAndNextPage()

            // Month title band
            cv.drawRoundRect(RectF(M, y, PW - M, y + 36f), 10f, 10f, p(C_BG_DARK))
            cv.drawText(s.month, M + 14f, y + 24f, paint(14f, C_WHITE, bold = true))
            y += 48f

            // Summary cards
            val cw = (PW - M * 2 - 16f) / 3f
            drawCard(cv, "Carry Over",   s.openingBalance, M,              y, cw, Color.parseColor("#1D4ED8"))
            drawCard(cv, "Monthly Net",  s.net,            M + cw + 8f,    y, cw, if (s.net >= 0) C_TEAL else C_EXP)
            drawCard(cv, "Closing Balance",  s.closingBalance, M + (cw+8f)*2, y, cw, C_PURPLE)
            y += 62f

            // Income vs expense for this month
            val mMax = maxOf(s.income, s.expense, 1.0)
            drawLabeledBar(cv, "Income",  s.income, (s.income / mMax).toFloat(),  M, y, PW - M * 2, C_TEAL)
            y += 22f
            drawLabeledBar(cv, "Expense", s.expense, (s.expense / mMax).toFloat(), M, y, PW - M * 2, C_EXP)
            y += 26f

            // Category breakdown bar chart — show every category the month actually has
            // spend in (was capped at 8, silently dropping categories from busier months).
            if (s.breakdown.isNotEmpty()) {
                ensureSpace(20f + s.breakdown.size * 20f)
                cv.drawRoundRect(RectF(M, y, PW - M, y + 22f), 8f, 8f, p(C_ACCENT))
                cv.drawText("Category Breakdown", M + 10f, y + 15f, paint(10f, C_WHITE, bold = true))
                y += 30f
                drawCategoryBars(cv, s.breakdown, M, y, PW - M * 2)
                y += s.breakdown.size * 20f + 10f
            }

            // Transaction table
            ensureSpace(46f)
            cv.drawRoundRect(RectF(M, y, PW - M, y + 26f), 8f, 8f, p(C_BG_MID))
            cv.drawText("Transactions (${s.transactions.size})", M + 10f, y + 18f, paint(10f, C_WHITE, bold = true))
            y += 38f

            val txCols = floatArrayOf(M, M + 62f, M + 107f, M + 267f, M + 377f, M + 462f)
            drawTableHeader(
                cv, y, floatArrayOf(txCols[0], txCols[1], txCols[2], txCols[3], txCols[4], PW - M - 6f),
                arrayOf("Date", "Time", "Payee", "Wallet", "Category", "Amount"),
                booleanArrayOf(false, false, false, false, false, true)
            )
            y += 20f

            s.transactions.forEachIndexed { idx, tx ->
                ensureSpace(18f)
                val resolved = CategoryResolver.resolve(tx.category, customCategories)
                val isInc = tx.type == "INCOME"
                val alt   = idx % 2 != 0

                // Row background (18px tall, 2px breathing room above/below text)
                val rowBg = when {
                    isInc && alt  -> C_INC_ALT
                    isInc         -> C_INC_BG
                    !isInc && alt -> C_EXP_ALT
                    else          -> C_EXP_BG
                }
                cv.drawRect(M, y - 13f, PW - M, y + 5f, p(rowBg))

                val amtColor = if (isInc) C_INC else C_EXP
                cv.drawText(dateFormat.format(Date(tx.timestamp)),              txCols[0], y, paint(8.5f, C_TEXT))
                cv.drawText(timeFormat.format(Date(tx.timestamp)),              txCols[1], y, paint(8.5f, C_MUTED))
                cv.drawText(trim(tx.title, 22),                                 txCols[2], y, paint(8.5f, C_TEXT))
                cv.drawText(trim(tx.getAccountName(), 15),                      txCols[3], y, paint(8.5f, C_TEXT))
                cv.drawText(trim(resolved.displayName, 13),                     txCols[4], y, paint(8.5f, C_MUTED))
                cv.drawText(
                    fmtAmt(if (isInc) tx.amount else -tx.amount),
                    PW - M - 6f, y, paintRight(8.5f, amtColor, bold = true)
                )
                y += 18f
            }

            // Monthly totals
            y += 6f
            ensureSpace(52f)
            drawSummaryRow(cv, "Carry Over Balance", s.openingBalance, y, C_ACCENT);  y += 18f
            drawSummaryRow(cv, "Monthly Net",        s.net,            y, if (s.net >= 0) C_TEAL else C_EXP); y += 18f
            drawSummaryRow(cv, "Closing Balance",    s.closingBalance, y, C_PURPLE);  y += 18f
        }

        drawPageFooter(cv, pageNum)
        doc.finishPage(page)

        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    // ─── Drawing helpers ──────────────────────────────────────────────────────

    private fun drawCard(canvas: Canvas, label: String, value: Double, x: Float, y: Float, w: Float, color: Int) {
        canvas.drawRoundRect(RectF(x, y, x + w, y + 52f), 10f, 10f, p(color))
        canvas.drawText(label, x + 10f, y + 17f, paint(8f, C_WHITE))
        canvas.drawText(fmtAmt(value), x + 10f, y + 36f, paint(11f, C_WHITE, bold = true))
    }

    private fun drawLabeledBar(
        canvas: Canvas, label: String, value: Double,
        fill: Float, x: Float, y: Float, totalW: Float, color: Int
    ) {
        val labelW = 62f
        val amtW   = 90f
        val barW   = totalW - labelW - amtW
        canvas.drawText(label, x, y + 11f, paint(9f, C_TEXT))
        // track
        canvas.drawRoundRect(RectF(x + labelW, y, x + labelW + barW, y + 14f), 5f, 5f, p(C_TRACK))
        // fill
        val fillPx = (barW * fill.coerceIn(0f, 1f)).coerceAtLeast(4f)
        canvas.drawRoundRect(RectF(x + labelW, y, x + labelW + fillPx, y + 14f), 5f, 5f, p(color))
        canvas.drawText(fmtAmt(value), x + labelW + barW + 6f, y + 11f, paint(9f, C_TEXT, bold = true))
    }

    private fun drawCategoryBars(
        canvas: Canvas, items: List<MonthlyPdfBreakdown>,
        x: Float, startY: Float, totalW: Float
    ) {
        val labelW = 100f
        val pctW   = 38f
        val amtW   = 78f
        val barW   = totalW - labelW - pctW - amtW
        items.forEach { entry ->
            val y = startY + items.indexOf(entry) * 20f
            // label
            canvas.drawText(trim(entry.name, 16), x, y + 11f, paint(9f, C_TEXT))
            // track
            canvas.drawRoundRect(RectF(x + labelW, y, x + labelW + barW, y + 12f), 4f, 4f, p(C_TRACK))
            // fill
            val fillPx = (barW * entry.pct.toFloat().coerceIn(0f, 1f)).coerceAtLeast(4f)
            canvas.drawRoundRect(RectF(x + labelW, y, x + labelW + fillPx, y + 12f), 4f, 4f, p(entry.color))
            // pct
            canvas.drawText(String.format(Locale.getDefault(), "%.0f%%", entry.pct * 100),
                x + labelW + barW + 5f, y + 10f, paint(8f, C_MUTED))
            // amount
            canvas.drawText(fmtAmt(entry.total),
                x + labelW + barW + pctW + 5f, y + 10f, paint(8f, C_TEXT, bold = true))
        }
    }

    // `cols[i]` is the LEFT edge for a normal column, but the RIGHT edge (matching exactly
    // where that column's data cells are drawn) for any index flagged in `rightAlign` — so
    // amount-column headers line up with the right-aligned numbers underneath them instead
    // of sitting flush left while the values below sit flush right.
    private fun drawTableHeader(canvas: Canvas, y: Float, cols: FloatArray, labels: Array<String>, rightAlign: BooleanArray = BooleanArray(labels.size)) {
        canvas.drawRect(M, y - 12f, PW - M, y + 4f, p(C_BG_MID))
        labels.forEachIndexed { i, label ->
            if (rightAlign.getOrElse(i) { false }) {
                canvas.drawText(label, cols[i], y, paintRight(8.5f, C_WHITE, bold = true))
            } else {
                canvas.drawText(label, cols[i] + 2f, y, paint(8.5f, C_WHITE, bold = true))
            }
        }
    }

    private fun drawSummaryRow(canvas: Canvas, label: String, value: Double, y: Float, valueColor: Int) {
        canvas.drawRect(M, y - 12f, PW - M, y + 4f, p(C_TRACK))
        canvas.drawText(label, M + 8f, y, paint(9f, C_TEXT, bold = true))
        canvas.drawText(fmtAmt(value), PW - M - 8f, y, paintRight(9f, valueColor, bold = true))
    }

    private fun drawPageFooter(canvas: Canvas, pageNum: Int) {
        canvas.drawLine(M, PH - 18f, PW - M, PH - 18f, p(C_DIVIDER, strokeWidth = 0.5f))
        canvas.drawText("Page $pageNum", PW / 2f, PH - 7f, paint(7f, C_MUTED).also { it.textAlign = android.graphics.Paint.Align.CENTER })
    }

    // ─── Paint factory ────────────────────────────────────────────────────────

    private fun p(color: Int, strokeWidth: Float = 0f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        if (strokeWidth > 0f) { style = Paint.Style.STROKE; this.strokeWidth = strokeWidth }
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size * 1.3f   // pts → px for A4 at 72dpi (reduced from 2.0 to stop cell overflow)
            this.color = color
            isFakeBoldText = bold
        }

    // Numeric/amount cells are right-aligned to their column's right edge so a wider value
    // (more digits) grows leftward into its own column's whitespace instead of bleeding into
    // the next column and visually overlapping/"striking through" its text.
    private fun paintRight(size: Float, color: Int, bold: Boolean = false): Paint =
        paint(size, color, bold).apply { textAlign = Paint.Align.RIGHT }

    // ─── Utilities ────────────────────────────────────────────────────────────

    private fun fmtAmt(value: Double): String = amtFormat.format(value)

    private fun trim(text: String, max: Int): String =
        if (text.length <= max) text else text.take(max - 1) + "…"

    private fun accountTypeSortOrder(type: String): Int = when (type) {
        "BANK", "DEBIT_CARD" -> 0
        "CREDIT_CARD" -> 1
        "WALLET" -> 2
        "CASH" -> 3
        else -> 4
    }

    // ─── Data classes ─────────────────────────────────────────────────────────

    private data class MonthlyPdfSection(
        val month: String,
        val openingBalance: Double,
        val income: Double,
        val expense: Double,
        val net: Double,
        val closingBalance: Double,
        val transactions: List<TransactionEntry>,
        val breakdown: List<MonthlyPdfBreakdown>
    )

    private data class MonthlyPdfBreakdown(
        val name: String,
        val color: Int,
        val total: Double,
        val pct: Double
    )
}