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
import androidx.compose.material.icons.filled.Print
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvoiceEntity
import com.example.data.InvoiceTypes
import com.example.ui.components.LedgerField
import com.example.ui.components.LedgerHeaderCell
import com.example.ui.components.LedgerHeaderRow
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IndigoFree
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.util.Formatters

@Composable
fun InvoicesListScreen(
    invoices: List<InvoiceEntity>,
    onBack: () -> Unit,
    onNewInvoice: (String) -> Unit,
    onEditInvoice: (String) -> Unit,
    onPrintInvoice: (String) -> Unit,
    onDeleteInvoice: (String) -> Unit
) {
    BackHandler { onBack() }

    var filterType by remember { mutableStateOf("all") }
    var search by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<InvoiceEntity?>(null) }

    val filtered = remember(invoices, filterType, search) {
        val q = Formatters.toEnDigits(search).trim().lowercase()
        invoices.filter { inv ->
            val matchType = filterType == "all" || inv.type == filterType
            val matchQuery = q.isEmpty() ||
                inv.number.lowercase().contains(q) ||
                inv.partyName.lowercase().contains(q) ||
                inv.date.contains(q)
            matchType && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Quick create buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PosActionButton("+ بيع", IncomeGreen, { onNewInvoice(InvoiceTypes.SALE) }, modifier = Modifier.weight(1f))
            PosActionButton("+ شراء", PrimaryBlue, { onNewInvoice(InvoiceTypes.PURCHASE) }, modifier = Modifier.weight(1f))
            PosActionButton("+ حرة", IndigoFree, { onNewInvoice(InvoiceTypes.FREE) }, modifier = Modifier.weight(1f))
        }

        // Filter chips + Search
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("all" to "الكل", InvoiceTypes.SALE to "بيع", InvoiceTypes.PURCHASE to "شراء", InvoiceTypes.FREE to "حرة").forEach { (key, label) ->
                val active = filterType == key
                Surface(
                    onClick = { filterType = key },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) PrimaryBlue else SurfaceWhite,
                    border = BorderStroke(1.dp, if (active) PrimaryBlue else BorderSlate)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            label,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (active) SurfaceWhite else TextMain
                        )
                    }
                }
            }
        }

        LedgerField(
            value = search,
            onValueChange = { search = it },
            placeholder = "ابحث برقم الفاتورة أو الاسم أو التاريخ..."
        )

        // Ledger table
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("رقم", modifier = Modifier.weight(0.55f))
                LedgerHeaderCell("النوع", modifier = Modifier.weight(0.6f), textAlign = TextAlign.Center)
                LedgerHeaderCell("الطرف / التاريخ", modifier = Modifier.weight(1.35f))
                LedgerHeaderCell("الصافي", modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                LedgerHeaderCell("إجراء", modifier = Modifier.weight(1.1f), textAlign = TextAlign.Center)
            }
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد فواتير مطابقة", color = TextMuted, fontFamily = AmiriFontFamily)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered.withIndex().toList(), key = { it.value.id }) { (idx, inv) ->
                        val typeColor = when (inv.type) {
                            InvoiceTypes.SALE -> IncomeGreen
                            InvoiceTypes.PURCHASE -> PrimaryBlue
                            else -> IndigoFree
                        }
                        val typeTxt = when (inv.type) {
                            InvoiceTypes.SALE -> "بيع"
                            InvoiceTypes.PURCHASE -> "شراء"
                            else -> "حرة"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) TableAltRow else SurfaceWhite)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NumText(inv.number, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.55f))
                            Text(
                                typeTxt,
                                color = typeColor,
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.6f)
                            )
                            Column(modifier = Modifier.weight(1.35f)) {
                                Text(
                                    inv.partyName.ifBlank { "نقدي" },
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                NumText(inv.date, fontSize = 10.5.sp, color = TextMuted)
                            }
                            Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                                NumText(Formatters.fmt(inv.total), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                if (inv.remaining > 0) {
                                    NumText("آجل: ${Formatters.fmt(inv.remaining)}", color = DebtRed, fontSize = 10.sp)
                                }
                            }
                            Row(modifier = Modifier.weight(1.1f), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { onPrintInvoice(inv.id) }) {
                                    Icon(Icons.Filled.Print, contentDescription = "طباعة", tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onEditInvoice(inv.id) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = TextMain, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { pendingDelete = inv }) {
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

    pendingDelete?.let { inv ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SurfaceWhite,
            title = { Text("حذف الفاتورة #${inv.number}", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتم حذف الفاتورة #${inv.number} (${inv.partyName.ifBlank { "نقدي" }}) وعكس أثرها على المخزون والحساب المرتبط. هل تريد المتابعة؟",
                    fontFamily = AmiriFontFamily
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteInvoice(inv.id)
                    pendingDelete = null
                }) {
                    Text("حذف وعكس الأثر", color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("إلغاء", fontFamily = AmiriFontFamily)
                }
            }
        )
    }
}
