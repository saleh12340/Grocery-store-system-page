package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvoiceTypes
import com.example.data.ItemEntity
import com.example.data.PartyEntity
import com.example.data.PayTypes
import com.example.data.SettingsEntity
import com.example.ui.InvoiceDraft
import com.example.ui.InvoiceLineDraft
import com.example.ui.components.LedgerField
import com.example.ui.components.LedgerHeaderCell
import com.example.ui.components.LedgerHeaderRow
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.components.PosOutlineButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IndigoFree
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueBorder
import com.example.ui.theme.PrimaryBlueSoft
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.util.Formatters

@Composable
fun InvoiceEditorScreen(
    draft: InvoiceDraft,
    items: List<ItemEntity>,
    parties: List<PartyEntity>,
    settings: SettingsEntity,
    isSaving: Boolean,
    onBack: () -> Unit,
    onUpdateDraft: ((InvoiceDraft) -> InvoiceDraft) -> Unit,
    onSetPayType: (String) -> Unit,
    onSetDiscount: (Double) -> Unit,
    onAddBarcode: (String) -> Unit,
    onAddStockItem: (ItemEntity) -> Unit,
    onAddFreeLine: (String, Double, Double) -> Unit,
    onUpdateLineQty: (String, Double) -> Unit,
    onUpdateLineTotal: (String, Double) -> Unit,
    onToggleLineUnit: (String, Boolean) -> Unit,
    onRemoveLine: (String) -> Unit,
    onSave: (andPrint: Boolean) -> Unit
) {
    BackHandler { onBack() }

    val isFreeInvoice = draft.type == InvoiceTypes.FREE
    var entryModeStock by remember { mutableStateOf(!isFreeInvoice) }
    var barcodeInput by remember { mutableStateOf("") }
    var showItemPicker by remember { mutableStateOf(false) }
    var showPartyMenu by remember { mutableStateOf(false) }
    var showPayMenu by remember { mutableStateOf(false) }

    var freeName by remember { mutableStateOf("") }
    var freeQty by remember { mutableStateOf("1") }
    var freeTotal by remember { mutableStateOf("") }

    var discountText by remember(draft.id) { mutableStateOf(Formatters.fmtPlain(draft.discount)) }
    var paidText by remember(draft.id, draft.paid, draft.payType) { mutableStateOf(Formatters.fmtPlain(draft.paid)) }

    val partyLabel = if (draft.type == InvoiceTypes.PURCHASE) "المورد" else "العميل"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1) Compact invoice header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(0.8f)) {
                    Text("رقم", fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(
                        value = draft.number,
                        onValueChange = { v -> onUpdateDraft { it.copy(number = v) } },
                        isNumeric = true,
                        fontWeight = FontWeight.Bold,
                        minHeightDp = 38
                    )
                }
                Column(modifier = Modifier.weight(1.25f)) {
                    Text("التاريخ", fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(
                        value = draft.date,
                        onValueChange = { v -> onUpdateDraft { it.copy(date = v) } },
                        isNumeric = true,
                        placeholder = "YYYY-MM-DD",
                        minHeightDp = 38
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("الدفع", fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    Box {
                        Surface(
                            onClick = { showPayMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp)
                                .testTag("invoice_pay_type_selector"),
                            shape = RoundedCornerShape(5.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = when (draft.payType) {
                                        PayTypes.CASH -> "نقدي"
                                        PayTypes.CREDIT -> "آجل"
                                        else -> "جزئي"
                                    },
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = PrimaryBlue
                                )
                            }
                        }
                        DropdownMenu(expanded = showPayMenu, onDismissRequest = { showPayMenu = false }) {
                            DropdownMenuItem(text = { Text("نقدي", fontFamily = AmiriFontFamily) }, onClick = {
                                onSetPayType(PayTypes.CASH); showPayMenu = false
                            })
                            DropdownMenuItem(text = { Text("آجل", fontFamily = AmiriFontFamily) }, onClick = {
                                onSetPayType(PayTypes.CREDIT); showPayMenu = false
                            })
                            DropdownMenuItem(text = { Text("دفعة جزئية", fontFamily = AmiriFontFamily) }, onClick = {
                                onSetPayType(PayTypes.PARTIAL); showPayMenu = false
                            })
                        }
                    }
                }
            }

            // Party selector
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { showPartyMenu = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .testTag("invoice_party_selector"),
                    shape = RoundedCornerShape(5.dp),
                    color = SoftSlate,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (draft.partyName.isBlank()) "$partyLabel: نقدي / بدون اسم" else "$partyLabel: ${draft.partyName}",
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TextMain,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("تغيير", fontFamily = AmiriFontFamily, fontSize = 12.sp, color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                }
                DropdownMenu(expanded = showPartyMenu, onDismissRequest = { showPartyMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("نقدي / بدون اسم", fontFamily = AmiriFontFamily) },
                        onClick = {
                            onUpdateDraft { it.copy(partyId = null, partyName = "") }
                            showPartyMenu = false
                        }
                    )
                    parties.forEach { party ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(party.name, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                                    NumText(
                                        text = Formatters.fmt(party.balance),
                                        color = if (party.balance > 0) DebtRed else IncomeGreen,
                                        fontSize = 12.sp
                                    )
                                }
                            },
                            onClick = {
                                onUpdateDraft { it.copy(partyId = party.id, partyName = party.name) }
                                showPartyMenu = false
                            }
                        )
                    }
                }
            }
        }

        // 2) Dual-mode Item Entry Bar (Stock item / Barcode  OR  Free line item)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PrimaryBlueSoft, RoundedCornerShape(10.dp))
                .border(1.dp, PrimaryBlueBorder, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isFreeInvoice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceWhite, RoundedCornerShape(5.dp))
                        .border(1.dp, PrimaryBlueBorder, RoundedCornerShape(5.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = { entryModeStock = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .testTag("invoice_tab_stock"),
                        shape = RoundedCornerShape(4.dp),
                        color = if (entryModeStock) PrimaryBlue else SurfaceWhite
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "مقيد بالمخزن",
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = if (entryModeStock) SurfaceWhite else TextMuted
                            )
                        }
                    }
                    Surface(
                        onClick = { entryModeStock = false },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .testTag("invoice_tab_free"),
                        shape = RoundedCornerShape(4.dp),
                        color = if (!entryModeStock) IndigoFree else SurfaceWhite
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "إدخال حر",
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = if (!entryModeStock) SurfaceWhite else TextMuted
                            )
                        }
                    }
                }
            }

            if (!isFreeInvoice && entryModeStock) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LedgerField(
                        value = barcodeInput,
                        onValueChange = { barcodeInput = it },
                        placeholder = "امسح أو أدخل الباركود...",
                        isNumeric = true,
                        textAlign = TextAlign.Start,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invoice_barcode_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (barcodeInput.isNotBlank()) {
                                onAddBarcode(barcodeInput)
                                barcodeInput = ""
                            }
                        })
                    )
                    PosActionButton(
                        text = "إضافة",
                        containerColor = PrimaryBlue,
                        onClick = {
                            onAddBarcode(barcodeInput)
                            barcodeInput = ""
                        },
                        icon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("invoice_barcode_add_btn")
                    )
                }
                PosActionButton(
                    text = "اختيار صنف بالاسم (${items.size})",
                    containerColor = IncomeGreen,
                    onClick = { showItemPicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_pick_item_btn"),
                    icon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LedgerField(
                        value = freeTotal,
                        onValueChange = { freeTotal = it },
                        placeholder = "الإجمالي",
                        isNumeric = true,
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("invoice_free_total_input")
                    )
                    LedgerField(
                        value = freeQty,
                        onValueChange = { freeQty = it },
                        placeholder = "الكمية",
                        isNumeric = true,
                        modifier = Modifier
                            .weight(0.75f)
                            .testTag("invoice_free_qty_input")
                    )
                    LedgerField(
                        value = freeName,
                        onValueChange = { freeName = it },
                        placeholder = "وصف البند الحر...",
                        modifier = Modifier
                            .weight(1.8f)
                            .testTag("invoice_free_name_input")
                    )
                }
                PosActionButton(
                    text = if (isFreeInvoice) "إضافة البند للفاتورة الحرة" else "إضافة بند حر (لا يغير المخزون)",
                    containerColor = IndigoFree,
                    onClick = {
                        onAddFreeLine(
                            freeName,
                            Formatters.parseDouble(freeQty),
                            Formatters.parseDouble(freeTotal)
                        )
                        freeName = ""
                        freeQty = "1"
                        freeTotal = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_free_add_btn"),
                    icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        // 3) Compact Ledger Lines Table
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("الإجمالي", modifier = Modifier.weight(0.95f), textAlign = TextAlign.Center)
                LedgerHeaderCell("الكمية", modifier = Modifier.weight(0.7f), textAlign = TextAlign.Center)
                LedgerHeaderCell("الصنف", modifier = Modifier.weight(1.5f), textAlign = TextAlign.Start)
                LedgerHeaderCell("سعر الوحدة", modifier = Modifier.weight(0.85f), textAlign = TextAlign.Center)
                LedgerHeaderCell("حذف", modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
            }

            if (draft.lines.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "لا توجد أصناف مضافة بعد",
                        color = TextMuted,
                        fontFamily = AmiriFontFamily,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(draft.lines.withIndex().toList(), key = { it.value.id }) { (idx, line) ->
                        InvoiceLineRow(
                            rowIndex = idx,
                            line = line,
                            isEven = idx % 2 == 1,
                            onTotalChange = { onUpdateLineTotal(line.id, it) },
                            onQtyChange = { onUpdateLineQty(line.id, it) },
                            onToggleUnit = { useMajor -> onToggleLineUnit(line.id, useMajor) },
                            onRemove = { onRemoveLine(line.id) }
                        )
                        HorizontalDivider(color = LedgerLine, thickness = 0.8.dp)
                    }
                }
            }
        }

        // 4) Totals & Save Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("المجموع", fontSize = 11.sp, color = TextMuted, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                    NumText(Formatters.fmt(draft.subtotal), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("الخصم", fontSize = 11.sp, color = TextMuted, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                    LedgerField(
                        value = discountText,
                        onValueChange = {
                            discountText = it
                            onSetDiscount(Formatters.parseDouble(it))
                        },
                        isNumeric = true,
                        minHeightDp = 36
                    )
                }
                Column(modifier = Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
                    Text("الصافي (${settings.currency})", fontSize = 11.sp, color = HeaderBlue, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                    NumText(Formatters.fmt(draft.total), color = HeaderBlue, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }

            HorizontalDivider(color = LedgerLine)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("المدفوع", fontSize = 11.sp, color = IncomeGreen, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                    LedgerField(
                        value = paidText,
                        onValueChange = {
                            paidText = it
                            val num = Formatters.parseDouble(it).coerceAtLeast(0.0)
                            onUpdateDraft { d -> d.copy(paid = num) }
                        },
                        isNumeric = true,
                        textColor = IncomeGreen,
                        fontWeight = FontWeight.Bold,
                        minHeightDp = 36,
                        modifier = Modifier.testTag("invoice_paid_input")
                    )
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("المتبقي (آجل)", fontSize = 11.sp, color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                    NumText(
                        Formatters.fmt(draft.remaining),
                        color = if (draft.remaining > 0) DebtRed else IncomeGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PosActionButton(
                    text = if (isSaving) "جاري الحفظ..." else "حفظ الفاتورة",
                    containerColor = IncomeGreen,
                    enabled = !isSaving && draft.lines.isNotEmpty(),
                    onClick = { onSave(false) },
                    icon = { Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("invoice_save_btn")
                )
                PosActionButton(
                    text = "حفظ وطباعة",
                    containerColor = PrimaryBlue,
                    enabled = !isSaving && draft.lines.isNotEmpty(),
                    onClick = { onSave(true) },
                    icon = { Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("invoice_save_print_btn")
                )
            }
        }
    }

    if (showItemPicker) {
        ItemPickerDialog(
            items = items,
            currency = settings.currency,
            isPurchase = draft.type == InvoiceTypes.PURCHASE,
            onDismiss = { showItemPicker = false },
            onSelect = {
                onAddStockItem(it)
                showItemPicker = false
            }
        )
    }
}

@Composable
private fun InvoiceLineRow(
    rowIndex: Int,
    line: InvoiceLineDraft,
    isEven: Boolean,
    onTotalChange: (Double) -> Unit,
    onQtyChange: (Double) -> Unit,
    onToggleUnit: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    // Keep text local per row id and only resync on external model changes (e.g., barcode repeat or unit toggle)
    // so users can smoothly type decimal values like "12." without cursor/text resets.
    var totalText by remember(line.id) { mutableStateOf(Formatters.fmtPlain(line.total)) }
    var qtyText by remember(line.id) { mutableStateOf(Formatters.fmtQty(line.qty)) }

    if (kotlin.math.abs(Formatters.parseDouble(totalText) - line.total) > 0.001 &&
        totalText.isNotEmpty() && !totalText.endsWith(".")
    ) {
        totalText = Formatters.fmtPlain(line.total)
    }
    if (kotlin.math.abs(Formatters.parseDouble(qtyText) - line.qty) > 0.0001 &&
        qtyText.isNotEmpty() && !qtyText.endsWith(".")
    ) {
        qtyText = Formatters.fmtQty(line.qty)
    }

    // Strict RTL column order: 1. الإجمالي  2. الكمية  3. الصنف  4. سعر الوحدة (عرض فقط)  5. حذف
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isEven) TableAltRow else SurfaceWhite)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1) الإجمالي (Primary editable numeric input)
        LedgerField(
            value = totalText,
            onValueChange = { raw ->
                val sanitized = Formatters.sanitizeDecimalInput(raw)
                totalText = sanitized
                onTotalChange(Formatters.parseDouble(sanitized))
            },
            isNumeric = true,
            textColor = HeaderBlue,
            fontWeight = FontWeight.Bold,
            minHeightDp = 38,
            modifier = Modifier
                .weight(0.95f)
                .testTag("invoice_line_total_$rowIndex")
        )

        // 2) الكمية (Editable numeric input, default 1)
        LedgerField(
            value = qtyText,
            onValueChange = { raw ->
                val sanitized = Formatters.sanitizeDecimalInput(raw)
                qtyText = sanitized
                onQtyChange(Formatters.parseDouble(sanitized))
            },
            isNumeric = true,
            minHeightDp = 38,
            modifier = Modifier
                .weight(0.7f)
                .testTag("invoice_line_qty_$rowIndex")
        )

        // 3) الصنف (Item name + unit switcher or free tag)
        Column(modifier = Modifier.weight(1.5f)) {
            Text(
                text = line.name,
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = TextMain,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )
            if (line.majorUnit.isNotBlank() && line.majorFactor > 1.0) {
                val usingMajor = line.factor > 1.0
                Surface(
                    onClick = { onToggleUnit(!usingMajor) },
                    shape = RoundedCornerShape(4.dp),
                    color = SoftSlate,
                    border = BorderStroke(0.8.dp, BorderSlate),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = if (usingMajor) "${line.majorUnit} (${Formatters.fmtQty(line.majorFactor)}) ⇄" else "${line.baseUnit} ⇄",
                        fontFamily = AmiriFontFamily,
                        fontSize = 11.sp,
                        color = PrimaryBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = if (line.itemId == null) "بند حر" else line.unitLabel,
                    fontFamily = AmiriFontFamily,
                    fontSize = 10.5.sp,
                    color = if (line.itemId == null) IndigoFree else TextMuted
                )
            }
        }

        // 4) سعر الوحدة (Read-only auto-derived = الإجمالي ÷ الكمية)
        Box(
            modifier = Modifier
                .weight(0.85f)
                .background(SoftSlate, RoundedCornerShape(4.dp))
                .border(0.8.dp, BorderSlate, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            NumText(
                text = Formatters.fmt(if (line.qty > 0.0) line.price else 0.0),
                color = TextMain,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("invoice_line_price_$rowIndex")
            )
        }

        // 5) حذف (Remove row button, 48dp min touch target via unsized IconButton)
        IconButton(
            onClick = onRemove,
            modifier = Modifier.testTag("invoice_line_delete_$rowIndex")
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "حذف السطر",
                tint = DebtRed,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ItemPickerDialog(
    items: List<ItemEntity>,
    currency: String,
    isPurchase: Boolean,
    onDismiss: () -> Unit,
    onSelect: (ItemEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) {
        val q = Formatters.toEnDigits(query).trim().lowercase()
        if (q.isEmpty()) items
        else items.filter {
            it.name.lowercase().contains(q) || it.barcode.lowercase().contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text("اختر صنفاً", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "ابحث بالاسم أو الباركود..."
                )
                if (filtered.isEmpty()) {
                    Text(
                        "لا توجد أصناف مطابقة",
                        color = TextMuted,
                        fontFamily = AmiriFontFamily,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(item) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        NumText(
                                            text = "متوفر: ${Formatters.fmtQty(item.qty)}",
                                            color = if (item.qty <= item.minQty) DebtRed else IncomeGreen,
                                            fontSize = 11.5.sp
                                        )
                                        Text(item.baseUnit, fontFamily = AmiriFontFamily, fontSize = 11.sp, color = TextMuted)
                                    }
                                }
                                NumText(
                                    text = "${Formatters.fmt(if (isPurchase) item.buyPrice else item.sellPrice)} $currency",
                                    color = PrimaryBlue,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            HorizontalDivider(color = LedgerLine)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
            }
        }
    )
}
