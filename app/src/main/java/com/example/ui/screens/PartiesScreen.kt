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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.PartyTypes
import com.example.data.SettingsEntity
import com.example.data.TransactionEntity
import com.example.ui.components.LedgerField
import com.example.ui.components.LedgerHeaderCell
import com.example.ui.components.LedgerHeaderRow
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.util.Formatters
import com.example.util.ReceiptPrintHelper
import kotlinx.coroutines.flow.Flow

@Composable
fun PartiesScreen(
    partyType: String,
    parties: List<PartyEntity>,
    settings: SettingsEntity,
    observeTransactions: (String) -> Flow<List<TransactionEntity>>,
    onBack: () -> Unit,
    onSaveParty: (PartyEntity, Boolean, () -> Unit) -> Unit,
    onRecordPayment: (String, Double, String, () -> Unit) -> Unit,
    onRecordDebt: (String, Double, String, () -> Unit) -> Unit,
    onDeleteParty: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val isSupplier = partyType == PartyTypes.SUPPLIER
    val singular = if (isSupplier) "مورد" else "عميل"

    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<PartyEntity?>(null) }
    var paymentTarget by remember { mutableStateOf<PartyEntity?>(null) }
    var statementTarget by remember { mutableStateOf<PartyEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PartyEntity?>(null) }

    val filtered = remember(parties, search) {
        val q = Formatters.toEnDigits(search).trim().lowercase()
        if (q.isEmpty()) parties
        else parties.filter {
            it.name.lowercase().contains(q) ||
                it.phone.contains(q) ||
                it.address.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LedgerField(
                value = search,
                onValueChange = { search = it },
                placeholder = "ابحث بالاسم أو الهاتف أو العنوان...",
                modifier = Modifier.weight(1f).testTag("party_search_input")
            )
            PosActionButton(
                text = singular,
                containerColor = PrimaryBlue,
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("party_add_btn")
            )
        }

        // Clean party ledger table (no top summary/stat card)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("الاسم", modifier = Modifier.weight(1.45f))
                LedgerHeaderCell("الرصيد", modifier = Modifier.weight(0.85f), textAlign = TextAlign.End)
                LedgerHeaderCell("إجراء", modifier = Modifier.weight(1.65f), textAlign = TextAlign.Center)
            }
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد حسابات مسجلة", color = TextMuted, fontFamily = AmiriFontFamily)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered.withIndex().toList(), key = { it.value.id }) { (idx, party) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) TableAltRow else SurfaceWhite)
                                .padding(start = 8.dp, top = 3.dp, bottom = 3.dp, end = 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.45f)) {
                                Text(
                                    party.name,
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (party.phone.isNotBlank()) {
                                    NumText(party.phone, fontSize = 10.5.sp, color = TextMuted)
                                }
                            }
                            NumText(
                                text = Formatters.fmt(party.balance),
                                color = if (party.balance > 0) (if (isSupplier) DebtRed else IncomeGreen) else TextMain,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.85f)
                            )
                            Row(
                                modifier = Modifier.weight(1.65f),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(
                                    onClick = { paymentTarget = party },
                                    modifier = Modifier.testTag("party_pay_${party.id}")
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = "قبض/سداد", tint = IncomeGreen, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { statementTarget = party },
                                    modifier = Modifier.testTag("party_stmt_${party.id}")
                                ) {
                                    Icon(Icons.Filled.ReceiptLong, contentDescription = "كشف حساب", tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { editTarget = party },
                                    modifier = Modifier.testTag("party_edit_${party.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = TextMain, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deleteTarget = party },
                                    modifier = Modifier.testTag("party_del_${party.id}")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = DebtRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = LedgerLine, thickness = 0.8.dp)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var opening by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("إضافة $singular جديد", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الاسم *", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(name, { name = it })
                    Text("الهاتف", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(phone, { phone = it }, isNumeric = true, textAlign = TextAlign.Start)
                    Text("العنوان", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(address, { address = it })
                    Text("الرصيد الافتتاحي", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(opening, { opening = it }, isNumeric = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveParty(
                        PartyEntity(
                            id = Formatters.uid(),
                            type = partyType,
                            name = name,
                            phone = phone,
                            address = address,
                            balance = Formatters.parseDouble(opening)
                        ),
                        true
                    ) { showAddDialog = false }
                }) {
                    Text("حفظ", color = PrimaryBlue, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }

    editTarget?.let { party ->
        var name by remember(party.id) { mutableStateOf(party.name) }
        var phone by remember(party.id) { mutableStateOf(party.phone) }
        var address by remember(party.id) { mutableStateOf(party.address) }
        AlertDialog(
            onDismissRequest = { editTarget = null },
            containerColor = SurfaceWhite,
            title = { Text("تعديل بيانات $singular", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الاسم *", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(name, { name = it })
                    Text("الهاتف", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(phone, { phone = it }, isNumeric = true, textAlign = TextAlign.Start)
                    Text("العنوان", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(address, { address = it })
                    Text(
                        "الرصيد المالي محفوظ تلقائياً ولا يتغير عند تعديل البيانات.",
                        fontFamily = AmiriFontFamily,
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveParty(
                        party.copy(
                            name = name,
                            phone = phone,
                            address = address
                        ),
                        false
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

    paymentTarget?.let { party ->
        var isDebt by remember { mutableStateOf(false) }
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            containerColor = SurfaceWhite,
            title = { Text("حركة مالية: ${party.name}", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = { isDebt = false },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = if (!isDebt) IncomeGreen else SurfaceWhite,
                            border = BorderStroke(1.dp, if (!isDebt) IncomeGreen else BorderSlate)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 9.dp)) {
                                Text(
                                    if (isSupplier) "صرف / سداد" else "قبض / دفعة",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (!isDebt) SurfaceWhite else TextMain
                                )
                            }
                        }
                        Surface(
                            onClick = { isDebt = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDebt) DebtRed else SurfaceWhite,
                            border = BorderStroke(1.dp, if (isDebt) DebtRed else BorderSlate)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 9.dp)) {
                                Text(
                                    "قيد مديونية",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isDebt) SurfaceWhite else TextMain
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("الرصيد الحالي:", fontFamily = AmiriFontFamily)
                        NumText("${Formatters.fmt(party.balance)} ${settings.currency}", fontWeight = FontWeight.Bold, color = DebtRed)
                    }
                    Text("المبلغ", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(amount, { amount = it }, isNumeric = true, placeholder = "0")
                    Text("البيان / ملاحظة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(note, { note = it }, placeholder = if (isDebt) "دين إضافي..." else "دفعة نقدية...")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amt = Formatters.parseDouble(amount)
                    if (isDebt) {
                        onRecordDebt(party.id, amt, note) { paymentTarget = null }
                    } else {
                        onRecordPayment(party.id, amt, note) { paymentTarget = null }
                    }
                }) {
                    Text("حفظ الحركة", color = if (isDebt) DebtRed else IncomeGreen, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentTarget = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }

    statementTarget?.let { party ->
        val txs by observeTransactions(party.id).collectAsState(initial = emptyList())
        var newestFirst by remember(party.id) { mutableStateOf(false) }
        val (openingBalance, chronoRows) = remember(party, txs) {
            ReceiptPrintHelper.computeStatementRows(party, txs)
        }
        val displayRows = remember(chronoRows, newestFirst) {
            if (newestFirst) chronoRows.reversed() else chronoRows
        }
        AlertDialog(
            onDismissRequest = { statementTarget = null },
            containerColor = SurfaceWhite,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "كشف حساب: ${party.name}",
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { newestFirst = !newestFirst }) {
                        Icon(
                            Icons.Filled.SwapVert,
                            contentDescription = if (newestFirst) "الأقدم أولاً" else "الأحدث أولاً",
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = {
                        val html = ReceiptPrintHelper.buildStatementHtml(party, txs, settings)
                        ReceiptPrintHelper.printA4HtmlViaSystem(context, "كشف حساب ${party.name}", html)
                    }) {
                        Icon(Icons.Filled.Print, contentDescription = "طباعة أو PDF", tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = {
                        val txt = ReceiptPrintHelper.buildStatementText(party, txs, settings)
                        ReceiptPrintHelper.sharePlainText(context, txt, "مشاركة كشف الحساب")
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = "مشاركة كشف الحساب", tint = IncomeGreen, modifier = Modifier.size(20.dp))
                    }
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TableAltRow, RoundedCornerShape(8.dp))
                            .border(0.8.dp, BorderSlate, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("افتتاحي قبل الحركات", fontFamily = AmiriFontFamily, fontSize = 10.5.sp, color = TextMuted)
                            NumText(Formatters.fmt(openingBalance), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextMain)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("الترتيب", fontFamily = AmiriFontFamily, fontSize = 10.5.sp, color = TextMuted)
                            Text(
                                if (newestFirst) "الأحدث أولاً" else "الأقدم أولاً",
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = PrimaryBlue
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("الرصيد الحالي", fontFamily = AmiriFontFamily, fontSize = 10.5.sp, color = TextMuted)
                            NumText(
                                "${Formatters.fmt(party.balance)} ${settings.currency}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = if (party.balance > 0) (if (isSupplier) DebtRed else IncomeGreen) else TextMain
                            )
                        }
                    }
                    if (displayRows.isEmpty()) {
                        Text("لا توجد حركات مسجلة لهذا الحساب", color = TextMuted, fontFamily = AmiriFontFamily)
                    } else {
                        LedgerHeaderRow {
                            LedgerHeaderCell("التاريخ", modifier = Modifier.weight(0.9f))
                            LedgerHeaderCell("البيان", modifier = Modifier.weight(1.15f))
                            LedgerHeaderCell("المبلغ", modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                            LedgerHeaderCell("الرصيد", modifier = Modifier.weight(0.85f), textAlign = TextAlign.End)
                        }
                        LazyColumn(modifier = Modifier.heightIn(max = 290.dp)) {
                            items(displayRows, key = { it.tx.id }) { row ->
                                val t = row.tx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NumText(t.date, fontSize = 9.5.sp, color = TextMuted, modifier = Modifier.weight(0.9f))
                                    Text(t.note, fontFamily = AmiriFontFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.15f))
                                    NumText(
                                        text = (if (t.amount >= 0) "+" else "") + Formatters.fmt(t.amount),
                                        color = if (t.amount >= 0) DebtRed else IncomeGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    NumText(
                                        text = Formatters.fmt(row.balanceAfter),
                                        color = PrimaryBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.85f)
                                    )
                                }
                                HorizontalDivider(color = LedgerLine, thickness = 0.6.dp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { statementTarget = null }) {
                    Text("إغلاق", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    deleteTarget?.let { party ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceWhite,
            title = { Text("حذف الحساب", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("هل أنت متأكد من حذف الحساب \"${party.name}\"؟ (لا يُحذف إذا كان له رصيد أو حركات مرتبطة)", fontFamily = AmiriFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteParty(party.id)
                    deleteTarget = null
                }) { Text("حذف", color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }
}
