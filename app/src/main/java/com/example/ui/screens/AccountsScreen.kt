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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SettingsEntity
import com.example.data.TransactionEntity
import com.example.data.TxTypes
import com.example.ui.AppScreen
import com.example.ui.components.LedgerField
import com.example.ui.components.LedgerHeaderCell
import com.example.ui.components.LedgerHeaderRow
import com.example.ui.components.NumText
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.DebtRedSoft
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenSoft
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueSoft
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.util.Formatters
import kotlin.math.abs

@Composable
fun AccountsScreen(
    transactions: List<TransactionEntity>,
    settings: SettingsEntity,
    onNavigate: (AppScreen) -> Unit = {},
    onUpdateTransaction: (txId: String, date: String, note: String, absAmount: Double, onDone: () -> Unit) -> Unit = { _, _, _, _, d -> d() },
    onDeleteTransaction: (txId: String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var filter by remember { mutableStateOf("all") }
    var search by remember { mutableStateOf("") }
    var editTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<TransactionEntity?>(null) }

    val filtered = remember(transactions, filter, search) {
        val q = Formatters.toEnDigits(search).trim().lowercase()
        transactions.filter { t ->
            val matchType = when (filter) {
                "all" -> true
                "invoice" -> t.type == TxTypes.INVOICE || t.type == TxTypes.OPENING
                "payment" -> t.type == TxTypes.PAYMENT
                "cash_in" -> t.cashDirection == "in" || t.type == TxTypes.CASH_IN
                "cash_out" -> t.cashDirection == "out" || t.type == TxTypes.CASH_OUT
                else -> true
            }
            val matchQ = q.isEmpty() ||
                t.partyName.lowercase().contains(q) ||
                t.note.lowercase().contains(q) ||
                t.date.contains(q)
            matchType && matchQ
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Quick Accounting Hub Navigation Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple("العملاء", Icons.Filled.Group, IncomeGreen to IncomeGreenSoft) to AppScreen.Customers,
                Triple("الموردون", Icons.Filled.LocalShipping, DebtRed to DebtRedSoft) to AppScreen.Suppliers,
                Triple("الفواتير", Icons.Filled.ReceiptLong, HeaderBlue to PrimaryBlueSoft) to AppScreen.InvoicesList,
                Triple("المصروفات", Icons.Filled.MoneyOff, DebtRed to DebtRedSoft) to AppScreen.Expenses
            ).forEach { (meta, dest) ->
                val (label, icon, colors) = meta
                Surface(
                    onClick = { onNavigate(dest) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(colors.second, RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = label, tint = colors.first, modifier = Modifier.size(16.dp))
                        }
                        Text(label, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TextMain, maxLines = 1)
                    }
                }
            }
        }

        // Filter chips (zero summary/stat card)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "all" to "الكل",
                "invoice" to "مديونية",
                "payment" to "دفعات",
                "cash_in" to "قبض",
                "cash_out" to "صرف"
            ).forEach { (k, label) ->
                val active = filter == k
                Surface(
                    onClick = { filter = k },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) PrimaryBlue else SurfaceWhite,
                    border = BorderStroke(1.dp, if (active) PrimaryBlue else BorderSlate)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(label, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = if (active) SurfaceWhite else TextMain)
                    }
                }
            }
        }

        LedgerField(
            value = search,
            onValueChange = { search = it },
            placeholder = "ابحث بالاسم أو البيان أو التاريخ...",
            modifier = Modifier.testTag("accounts_search_input")
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("التاريخ / الطرف", modifier = Modifier.weight(1.25f))
                LedgerHeaderCell("البيان", modifier = Modifier.weight(1.25f))
                LedgerHeaderCell("المبلغ", modifier = Modifier.weight(0.85f), textAlign = TextAlign.End)
                LedgerHeaderCell("إجراء", modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center)
            }
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد حركات مالية مسجلة", color = TextMuted, fontFamily = AmiriFontFamily)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered.withIndex().toList(), key = { it.value.id }) { (idx, t) ->
                        val isEditable = t.invoiceId.isNullOrBlank() && t.expenseId.isNullOrBlank()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) TableAltRow else SurfaceWhite)
                                .padding(start = 6.dp, top = 4.dp, bottom = 4.dp, end = 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.25f)) {
                                Text(
                                    t.partyName.ifBlank { "نقدي" },
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                NumText(t.date, fontSize = 10.sp, color = TextMuted)
                            }
                            Text(
                                t.note,
                                fontFamily = AmiriFontFamily,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.25f)
                            )
                            NumText(
                                text = (if (t.amount >= 0) "+" else "") + Formatters.fmt(t.amount),
                                color = if (t.amount >= 0) DebtRed else IncomeGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.85f)
                            )
                            Row(
                                modifier = Modifier.weight(0.9f),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isEditable) {
                                    IconButton(
                                        onClick = { editTarget = t },
                                        modifier = Modifier.testTag("tx_edit_${t.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "تعديل الحركة", tint = PrimaryBlue, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = t },
                                        modifier = Modifier.testTag("tx_del_${t.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "حذف الحركة", tint = DebtRed, modifier = Modifier.size(17.dp))
                                    }
                                } else {
                                    Text(
                                        "مرتبط",
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 10.sp,
                                        color = TextMuted,
                                        modifier = Modifier.padding(end = 6.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = LedgerLine, thickness = 0.8.dp)
                    }
                }
            }
        }
    }

    editTarget?.let { tx ->
        var date by remember(tx.id) { mutableStateOf(tx.date) }
        var note by remember(tx.id) { mutableStateOf(tx.note) }
        var amount by remember(tx.id) { mutableStateOf(Formatters.fmtPlain(abs(tx.amount))) }
        AlertDialog(
            onDismissRequest = { editTarget = null },
            containerColor = SurfaceWhite,
            title = { Text("تعديل حركة مالية", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الطرف: ${tx.partyName.ifBlank { "نقدي" }}", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, color = HeaderBlue, fontSize = 13.sp)
                    Text("التاريخ", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(date, { date = it }, isNumeric = true, placeholder = "YYYY-MM-DD")
                    Text("المبلغ (${settings.currency})", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(amount, { amount = it }, isNumeric = true)
                    Text("البيان", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(note, { note = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateTransaction(
                        tx.id,
                        date,
                        note,
                        Formatters.parseDouble(amount)
                    ) { editTarget = null }
                }) {
                    Text("حفظ التعديل", color = PrimaryBlue, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }

    deleteTarget?.let { tx ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceWhite,
            title = { Text("حذف الحركة المالية", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "هل تريد حذف الحركة \"${tx.note}\" بقيمة ${Formatters.fmt(abs(tx.amount))} ${settings.currency} وعكس أثرها على رصيد ${tx.partyName.ifBlank { "الصندوق" }}؟",
                    fontFamily = AmiriFontFamily
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteTransaction(tx.id)
                    deleteTarget = null
                }) { Text("حذف", color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }
}
