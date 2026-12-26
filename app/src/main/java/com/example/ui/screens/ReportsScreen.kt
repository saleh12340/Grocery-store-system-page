package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExpenseEntity
import com.example.data.InvoiceEntity
import com.example.data.InvoiceLineEntity
import com.example.data.InvoiceTypes
import com.example.data.ItemEntity
import com.example.data.PartyEntity
import com.example.data.SettingsEntity
import com.example.data.StockMovementEntity
import com.example.data.TransactionEntity
import com.example.data.TxTypes
import com.example.ui.components.LedgerField
import com.example.ui.components.LedgerHeaderCell
import com.example.ui.components.LedgerHeaderRow
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarnAmber
import com.example.util.Formatters
import com.example.util.ReceiptPrintHelper

@Composable
fun ReportsScreen(
    invoices: List<InvoiceEntity>,
    invoiceLines: List<InvoiceLineEntity>,
    expenses: List<ExpenseEntity>,
    items: List<ItemEntity>,
    customers: List<PartyEntity>,
    suppliers: List<PartyEntity>,
    transactions: List<TransactionEntity>,
    movements: List<StockMovementEntity>,
    settings: SettingsEntity,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    val today = remember { Formatters.todayStr() }
    val monthStart = remember { Formatters.monthPrefix() + "-01" }

    var period by remember { mutableStateOf("month") } // today, month, all, custom
    var fromDate by remember { mutableStateOf(monthStart) }
    var toDate by remember { mutableStateOf(today) }

    val (activeFrom, activeTo) = when (period) {
        "today" -> today to today
        "month" -> monthStart to today
        "custom" -> fromDate.trim() to toDate.trim()
        else -> "" to "9999-12-31"
    }

    val inRange: (String) -> Boolean = { d ->
        (activeFrom.isEmpty() || d >= activeFrom) && (activeTo.isEmpty() || d <= activeTo)
    }

    val filteredInvoices = remember(invoices, activeFrom, activeTo) { invoices.filter { inRange(it.date) } }
    val filteredExpenses = remember(expenses, activeFrom, activeTo) { expenses.filter { inRange(it.date) } }
    val filteredTxs = remember(transactions, activeFrom, activeTo) { transactions.filter { inRange(it.date) } }
    val filteredMoves = remember(movements, activeFrom, activeTo) { movements.filter { inRange(it.date) } }

    val salesInvoices = filteredInvoices.filter { it.type == InvoiceTypes.SALE }
    val purchaseInvoices = filteredInvoices.filter { it.type == InvoiceTypes.PURCHASE }
    val freeInvoices = filteredInvoices.filter { it.type == InvoiceTypes.FREE }
    val salesIds = remember(salesInvoices) { salesInvoices.map { it.id }.toSet() }

    val totalSales = salesInvoices.sumOf { it.total }
    val totalPurchases = purchaseInvoices.sumOf { it.total }
    val totalFree = freeInvoices.sumOf { it.total }
    val totalExpenses = filteredExpenses.sumOf { it.amount }

    val cashIn = filteredTxs.sumOf { t ->
        if (t.cashDirection == "in") t.cashAmount.coerceAtLeast(0.0)
        else if (t.type == TxTypes.CASH_IN) t.amount.coerceAtLeast(0.0)
        else 0.0
    }
    val cashOut = filteredTxs.sumOf { t ->
        if (t.cashDirection == "out") t.cashAmount.coerceAtLeast(0.0)
        else if (t.type == TxTypes.CASH_OUT) kotlin.math.abs(t.amount.coerceAtMost(0.0))
        else 0.0
    }
    val netCash = cashIn - cashOut

    val estCost = remember(invoiceLines, salesIds) {
        invoiceLines.filter { it.invoiceId in salesIds }
            .sumOf { it.cost * it.qty * it.factor }
    }
    val grossProfit = totalSales - estCost
    val netProfit = grossProfit - totalExpenses

    val custDebts = remember(customers) { customers.sumOf { it.balance.coerceAtLeast(0.0) } }
    val suppDebts = remember(suppliers) { suppliers.sumOf { it.balance.coerceAtLeast(0.0) } }
    val lowItems = remember(items) { items.filter { it.qty <= it.minQty } }

    val topSelling = remember(invoiceLines, salesIds) {
        invoiceLines
            .filter { it.invoiceId in salesIds }
            .groupBy { it.name }
            .map { (name, list) ->
                Triple(name, list.sumOf { it.qty * it.factor }, list.sumOf { it.total })
            }
            .sortedByDescending { it.third }
            .take(8)
    }

    val shareSummary = {
        val txt = buildString {
            appendLine(settings.storeName)
            appendLine("تقرير مالي (${if (period == "all") "الكل" else "$activeFrom إلى $activeTo"})")
            appendLine("----------------------------")
            appendLine("المبيعات: ${Formatters.fmt(totalSales)} ${settings.currency}")
            appendLine("المشتريات: ${Formatters.fmt(totalPurchases)} ${settings.currency}")
            appendLine("الفواتير الحرة: ${Formatters.fmt(totalFree)} ${settings.currency}")
            appendLine("المصروفات: ${Formatters.fmt(totalExpenses)} ${settings.currency}")
            appendLine("الربح التقديري بعد المصروفات: ${Formatters.fmt(netProfit)} ${settings.currency}")
            appendLine("المقبوض النقدي: ${Formatters.fmt(cashIn)} ${settings.currency}")
            appendLine("المدفوع النقدي: ${Formatters.fmt(cashOut)} ${settings.currency}")
            appendLine("صافي حركة الصندوق: ${Formatters.fmt(netCash)} ${settings.currency}")
            appendLine("ديون العملاء (لنا): ${Formatters.fmt(custDebts)} ${settings.currency}")
            appendLine("ديون الموردين (علينا): ${Formatters.fmt(suppDebts)} ${settings.currency}")
            appendLine("عدد الأصناف الناقصة: ${lowItems.size}")
        }
        ReceiptPrintHelper.sharePlainText(context, txt, "مشاركة التقرير المالي")
    }

    val exportPdfReport = {
        val periodLabel = when (period) {
            "today" -> "اليوم ($today)"
            "month" -> "الشهر ($monthStart إلى $today)"
            "custom" -> "$activeFrom إلى $activeTo"
            else -> "كل الفترات"
        }
        val htmlRows = listOf(
            Triple("إجمالي المبيعات (${salesInvoices.size} فاتورة)", totalSales, "green"),
            Triple("إجمالي المشتريات (${purchaseInvoices.size} فاتورة)", totalPurchases, "blue"),
            Triple("إجمالي الفواتير الحرة (${freeInvoices.size})", totalFree, ""),
            Triple("تكلفة الأصناف المباعة", estCost, ""),
            Triple("إجمالي الربح (قبل المصروفات)", grossProfit, if (grossProfit >= 0) "green" else "red"),
            Triple("إجمالي المصروفات المسجلة", totalExpenses, "red"),
            Triple("الربح التقديري الصافي", netProfit, if (netProfit >= 0) "green" else "red"),
            Triple("المقبوض النقدي (فواتير + قبض)", cashIn, "green"),
            Triple("المدفوع النقدي (شراء + صرف + مصروف)", cashOut, "red"),
            Triple("صافي حركة الصندوق المسجلة", netCash, if (netCash >= 0) "blue" else "red"),
            Triple("ديون العملاء (لنا) — الحالي", custDebts, "green"),
            Triple("ديون الموردين (علينا) — الحالي", suppDebts, "red")
        )
        val html = ReceiptPrintHelper.buildReportHtml(settings, periodLabel, htmlRows, topSelling, lowItems)
        ReceiptPrintHelper.printA4HtmlViaSystem(context, "تقرير ${settings.storeName.ifBlank { "بقالة العزي" }}", html)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Period Selector
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("today" to "اليوم", "month" to "الشهر", "all" to "الكل", "custom" to "مخصص").forEach { (k, label) ->
                val active = period == k
                Surface(
                    onClick = { period = k },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) PrimaryBlue else SurfaceWhite,
                    border = BorderStroke(1.dp, if (active) PrimaryBlue else BorderSlate)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(label, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (active) SurfaceWhite else TextMain)
                    }
                }
            }
        }

        if (period == "custom") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("من تاريخ", fontSize = 11.sp, fontFamily = AmiriFontFamily, color = TextMuted, fontWeight = FontWeight.Bold)
                    LedgerField(fromDate, { fromDate = it }, isNumeric = true, placeholder = "YYYY-MM-DD")
                }
                Column(Modifier.weight(1f)) {
                    Text("إلى تاريخ", fontSize = 11.sp, fontFamily = AmiriFontFamily, color = TextMuted, fontWeight = FontWeight.Bold)
                    LedgerField(toDate, { toDate = it }, isNumeric = true, placeholder = "YYYY-MM-DD")
                }
            }
        }

        // Main financial ledger table
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("البند المالي", modifier = Modifier.weight(1.7f))
                LedgerHeaderCell("المبلغ (${settings.currency})", modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
            ReportRow("إجمالي المبيعات (${salesInvoices.size} فاتورة)", totalSales, IncomeGreen, false)
            ReportRow("إجمالي المشتريات (${purchaseInvoices.size} فاتورة)", totalPurchases, PrimaryBlue, true)
            ReportRow("إجمالي الفواتير الحرة (${freeInvoices.size})", totalFree, TextMain, false)
            ReportRow("تكلفة الأصناف المباعة", estCost, TextMuted, true)
            ReportRow("إجمالي الربح (قبل المصروفات)", grossProfit, if (grossProfit >= 0) IncomeGreen else DebtRed, false)
            ReportRow("إجمالي المصروفات المسجلة", totalExpenses, DebtRed, true)
            ReportRow("الربح التقديري الصافي", netProfit, if (netProfit >= 0) IncomeGreen else DebtRed, false)
            ReportRow("المقبوض النقدي (فواتير + قبض)", cashIn, IncomeGreen, true)
            ReportRow("المدفوع النقدي (شراء + صرف + مصروف)", cashOut, DebtRed, false)
            ReportRow("صافي حركة الصندوق المسجلة", netCash, if (netCash >= 0) HeaderBlue else DebtRed, true)
            ReportRow("ديون العملاء (لنا) — الحالي", custDebts, IncomeGreen, false)
            ReportRow("ديون الموردين (علينا) — الحالي", suppDebts, DebtRed, true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceWhite)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("حركات المخزون بالفترة", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.weight(1.7f))
                NumText(filteredMoves.size.toString(), color = WarnAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            }
        }

        Text(
            "ملاحظة: صافي حركة الصندوق يعكس الحركات المسجلة ضمن الفترة المحددة وليس رصيداً افتتاحياً أو جرداً فعلياً للدرج.",
            fontFamily = AmiriFontFamily,
            fontSize = 11.sp,
            color = TextMuted,
            modifier = Modifier
                .fillMaxWidth()
                .background(SoftSlate, RoundedCornerShape(8.dp))
                .border(0.8.dp, BorderSlate, RoundedCornerShape(8.dp))
                .padding(8.dp)
        )

        // Top-selling items
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("الأصناف الأكثر مبيعاً", modifier = Modifier.weight(1.6f))
                LedgerHeaderCell("الكمية", modifier = Modifier.weight(0.7f), textAlign = TextAlign.Center)
                LedgerHeaderCell("الإجمالي", modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
            }
            if (topSelling.isEmpty()) {
                Text("لا توجد مبيعات في هذه الفترة", fontFamily = AmiriFontFamily, color = TextMuted, modifier = Modifier.padding(10.dp))
            } else {
                topSelling.forEachIndexed { idx, (name, qty, sum) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (idx % 2 == 1) TableAltRow else SurfaceWhite)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.weight(1.6f))
                        NumText(Formatters.fmtQty(qty), textAlign = TextAlign.Center, modifier = Modifier.weight(0.7f))
                        NumText(Formatters.fmt(sum), color = IncomeGreen, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                    }
                    HorizontalDivider(color = LedgerLine, thickness = 0.6.dp)
                }
            }
        }

        // Low stock alerts
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("الأصناف الناقصة", modifier = Modifier.weight(1.6f))
                LedgerHeaderCell("المتبقي", modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
            }
            if (lowItems.isEmpty()) {
                Text("لا توجد نواقص حالياً", fontFamily = AmiriFontFamily, color = IncomeGreen, modifier = Modifier.padding(10.dp))
            } else {
                lowItems.forEach { it ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(it.name, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.weight(1.6f))
                        NumText("${Formatters.fmtQty(it.qty)} ${it.baseUnit}", color = DebtRed, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                    }
                    HorizontalDivider(color = LedgerLine, thickness = 0.6.dp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PosActionButton(
                text = "طباعة / تصدير PDF",
                containerColor = HeaderBlue,
                onClick = exportPdfReport,
                icon = { Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f).testTag("reports_pdf_btn")
            )
            PosActionButton(
                text = "مشاركة النص",
                containerColor = PrimaryBlue,
                onClick = shareSummary,
                icon = { Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f).testTag("reports_share_btn")
            )
        }
    }
}

@Composable
private fun ReportRow(label: String, value: Double, color: Color, alt: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (alt) TableAltRow else SurfaceWhite)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.weight(1.7f))
        NumText(Formatters.fmt(value), color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
    HorizontalDivider(color = LedgerLine, thickness = 0.6.dp)
}
