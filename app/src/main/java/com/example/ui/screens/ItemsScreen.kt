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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.SwapVert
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.example.data.ItemEntity
import com.example.data.SettingsEntity
import com.example.data.StockMoveTypes
import com.example.data.StockMovementEntity
import com.example.ui.components.LedgerField
import com.example.ui.components.LedgerHeaderCell
import com.example.ui.components.LedgerHeaderRow
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.DebtRedSoft
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueSoft
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberBorder
import com.example.ui.theme.WarnAmberSoft
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow

@Composable
fun ItemsScreen(
    items: List<ItemEntity>,
    settings: SettingsEntity,
    initialLowOnly: Boolean = false,
    onClearInitialLowOnly: () -> Unit = {},
    observeMovements: (String) -> Flow<List<StockMovementEntity>>,
    onBack: () -> Unit,
    onSaveItem: (ItemEntity, isNew: Boolean, onDone: () -> Unit) -> Unit,
    onAdjustStock: (String, Double, String, String, () -> Unit) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    BackHandler { onBack() }

    var search by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf(if (initialLowOnly) "low" else "all") } // all, low, available
    var sortMode by remember { mutableStateOf("name") } // name, qty_asc, price_desc, updated_desc
    var showSortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(initialLowOnly) {
        if (initialLowOnly) {
            stockFilter = "low"
            onClearInitialLowOnly()
        }
    }

    var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
    var isNewItem by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<ItemEntity?>(null) }
    var historyTarget by remember { mutableStateOf<ItemEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ItemEntity?>(null) }

    val lowCount = remember(items) { items.count { it.qty <= it.minQty } }
    val availCount = remember(items) { items.count { it.qty > it.minQty } }

    val filtered = remember(items, search, stockFilter, sortMode) {
        val q = Formatters.toEnDigits(search).trim().lowercase()
        val matched = items.filter { it ->
            val matchFilter = when (stockFilter) {
                "low" -> it.qty <= it.minQty
                "available" -> it.qty > it.minQty
                else -> true
            }
            val matchQ = q.isEmpty() || it.name.lowercase().contains(q) || it.barcode.lowercase().contains(q)
            matchFilter && matchQ
        }
        when (sortMode) {
            "qty_asc" -> matched.sortedBy { it.qty }
            "price_desc" -> matched.sortedByDescending { it.sellPrice }
            "updated_desc" -> matched.sortedByDescending { it.updatedAt }
            else -> matched.sortedBy { it.name.lowercase() }
        }
    }

    val sortLabel = when (sortMode) {
        "qty_asc" -> "الأقل كمية"
        "price_desc" -> "الأعلى سعراً"
        "updated_desc" -> "الأحدث تعديلاً"
        else -> "الاسم"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Search + Sort + Add row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LedgerField(
                value = search,
                onValueChange = { search = it },
                placeholder = "ابحث بالاسم أو الباركود...",
                modifier = Modifier
                    .weight(1f)
                    .testTag("items_search_input")
            )
            Box {
                Surface(
                    onClick = { showSortMenu = true },
                    shape = RoundedCornerShape(8.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("items_sort_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Sort, contentDescription = "ترتيب", tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                        Text(sortLabel, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = TextMain, maxLines = 1)
                    }
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                    containerColor = SurfaceWhite
                ) {
                    listOf(
                        "name" to "الاسم (أ-ي)",
                        "qty_asc" to "الأقل كمية",
                        "price_desc" to "الأعلى سعراً",
                        "updated_desc" to "الأحدث تعديلاً"
                    ).forEach { (key, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    label,
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = if (sortMode == key) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sortMode == key) PrimaryBlue else TextMain
                                )
                            },
                            onClick = {
                                sortMode = key
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
            PosActionButton(
                text = "صنف",
                containerColor = PrimaryBlue,
                onClick = {
                    isNewItem = true
                    editingItem = ItemEntity(
                        id = Formatters.uid(),
                        name = "",
                        baseUnit = settings.defaultBaseUnit.ifBlank { "حبة" },
                        majorUnit = "كرتون",
                        majorFactor = 12.0,
                        minQty = 5.0
                    )
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("items_add_btn")
            )
        }

        // Filter Chips: الكل / منخفض المخزون / متوفر
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Triple("all", "الكل (${items.size})", PrimaryBlue),
                Triple("low", "منخفض المخزون ($lowCount)", DebtRed),
                Triple("available", "متوفر ($availCount)", IncomeGreen)
            ).forEach { (key, label, activeColor) ->
                val active = stockFilter == key
                Surface(
                    onClick = { stockFilter = key },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) activeColor else SurfaceWhite,
                    border = BorderStroke(1.dp, if (active) activeColor else BorderSlate),
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("items_filter_$key")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                        Text(
                            label,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (active) SurfaceWhite else if (key == "low" && lowCount > 0) DebtRed else TextMain
                        )
                    }
                }
            }
        }

        // Compact white ledger table
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("الصنف / الباركود", modifier = Modifier.weight(1.6f))
                LedgerHeaderCell("الكمية / الحد", modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center)
                LedgerHeaderCell("شراء", modifier = Modifier.weight(0.65f), textAlign = TextAlign.Center)
                LedgerHeaderCell("بيع", modifier = Modifier.weight(0.65f), textAlign = TextAlign.Center)
                LedgerHeaderCell("إجراء", modifier = Modifier.weight(1.3f), textAlign = TextAlign.Center)
            }
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد أصناف مسجلة", color = TextMuted, fontFamily = AmiriFontFamily)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered.withIndex().toList(), key = { it.value.id }) { (idx, item) ->
                        val isLow = item.qty <= item.minQty
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    when {
                                        isLow -> DebtRedSoft
                                        idx % 2 == 1 -> TableAltRow
                                        else -> SurfaceWhite
                                    }
                                )
                                .padding(start = 6.dp, top = 3.dp, bottom = 3.dp, end = 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.6f)) {
                                Text(
                                    item.name,
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = buildString {
                                    if (item.barcode.isNotBlank()) append(item.barcode)
                                    if (item.majorUnit.isNotBlank() && item.majorFactor > 1.0) {
                                        if (isNotEmpty()) append(" | ")
                                        append("${item.majorUnit}=${Formatters.fmtQty(item.majorFactor)}")
                                    }
                                }
                                if (sub.isNotBlank()) {
                                    NumText(sub, fontSize = 10.sp, color = TextMuted)
                                }
                            }
                            Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.CenterHorizontally) {
                                NumText(
                                    Formatters.fmtQty(item.qty),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLow) DebtRed else IncomeGreen,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    text = "${item.baseUnit} / حد ${Formatters.fmtQty(item.minQty)}",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 9.5.sp,
                                    color = if (isLow) DebtRed else TextMuted,
                                    maxLines = 1
                                )
                                if (isLow) {
                                    Text(
                                        text = "ناقص",
                                        fontFamily = AmiriFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = WarnAmber,
                                        modifier = Modifier
                                            .background(WarnAmberSoft, RoundedCornerShape(4.dp))
                                            .border(0.6.dp, WarnAmberBorder, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            NumText(
                                Formatters.fmt(item.buyPrice),
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.65f)
                            )
                            NumText(
                                Formatters.fmt(item.sellPrice),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.65f)
                            )
                            Row(modifier = Modifier.weight(1.3f), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { historyTarget = item }) {
                                    Icon(Icons.Filled.History, contentDescription = "سجل الحركة", tint = WarnAmber, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { adjustTarget = item }) {
                                    Icon(Icons.Filled.SwapVert, contentDescription = "تسوية", tint = IncomeGreen, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { isNewItem = false; editingItem = item }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteTarget = item }) {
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

    editingItem?.let { target ->
        ItemFormDialog(
            initial = target,
            isNew = isNewItem,
            onDismiss = { editingItem = null },
            onSave = { saved ->
                onSaveItem(saved, isNewItem) { editingItem = null }
            }
        )
    }

    adjustTarget?.let { item ->
        StockAdjustDialog(
            item = item,
            onDismiss = { adjustTarget = null },
            onConfirm = { newQty, moveType, note ->
                onAdjustStock(item.id, newQty, moveType, note) { adjustTarget = null }
            }
        )
    }

    historyTarget?.let { item ->
        val moves by observeMovements(item.id).collectAsState(initial = emptyList())
        ItemMovementsDialog(
            item = item,
            movements = moves,
            onDismiss = { historyTarget = null }
        )
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceWhite,
            title = { Text("تأكيد الحذف", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("هل أنت متأكد من حذف الصنف: ${item.name}؟", fontFamily = AmiriFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteItem(item.id)
                    deleteTarget = null
                }) {
                    Text("حذف", color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("إلغاء", fontFamily = AmiriFontFamily)
                }
            }
        )
    }
}

@Composable
private fun ItemFormDialog(
    initial: ItemEntity,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var barcode by remember { mutableStateOf(initial.barcode) }
    var baseUnit by remember { mutableStateOf(initial.baseUnit) }
    var majorUnit by remember { mutableStateOf(initial.majorUnit) }
    var majorFactor by remember { mutableStateOf(Formatters.fmtQty(initial.majorFactor)) }
    var buyPrice by remember { mutableStateOf(Formatters.fmtPlain(initial.buyPrice)) }
    var sellPrice by remember { mutableStateOf(Formatters.fmtPlain(initial.sellPrice)) }
    var qty by remember { mutableStateOf(Formatters.fmtQty(initial.qty)) }
    var minQty by remember { mutableStateOf(Formatters.fmtQty(initial.minQty)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                if (isNew) "إضافة صنف جديد" else "تعديل صنف",
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("اسم الصنف *", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                LedgerField(name, { name = it }, placeholder = "مثال: أرز بسمتي 5 كجم")
                Text("الباركود", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                LedgerField(barcode, { barcode = it }, isNumeric = true, textAlign = TextAlign.Start, placeholder = "اختياري")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("وحدة أساسية", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                        LedgerField(baseUnit, { baseUnit = it }, placeholder = "حبة / كيس")
                    }
                    Column(Modifier.weight(1f)) {
                        Text("وحدة كبرى", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                        LedgerField(majorUnit, { majorUnit = it }, placeholder = "كرتون / دزينة")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("عدد الحبات بالكبرى", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                        LedgerField(majorFactor, { majorFactor = it }, isNumeric = true)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("حد النواقص", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                        LedgerField(minQty, { minQty = it }, isNumeric = true)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("سعر الشراء", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                        LedgerField(buyPrice, { buyPrice = it }, isNumeric = true)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("سعر البيع", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                        LedgerField(sellPrice, { sellPrice = it }, isNumeric = true)
                    }
                }
                Text("الكمية المتوفرة ($baseUnit)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                LedgerField(qty, { qty = it }, isNumeric = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    initial.copy(
                        name = name,
                        barcode = barcode,
                        baseUnit = baseUnit,
                        majorUnit = majorUnit,
                        majorFactor = Formatters.parseDouble(majorFactor).coerceAtLeast(1.0),
                        buyPrice = Formatters.parseDouble(buyPrice),
                        sellPrice = Formatters.parseDouble(sellPrice),
                        qty = Formatters.parseDouble(qty),
                        minQty = Formatters.parseDouble(minQty)
                    )
                )
            }) {
                Text("حفظ", color = PrimaryBlue, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", fontFamily = AmiriFontFamily)
            }
        }
    )
}

@Composable
private fun StockAdjustDialog(
    item: ItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, String) -> Unit
) {
    var mode by remember { mutableStateOf(StockMoveTypes.ADJUSTMENT) }
    var newQtyText by remember { mutableStateOf(Formatters.fmtQty(item.qty)) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text("تسوية / مرتجع: ${item.name}", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(StockMoveTypes.ADJUSTMENT to "تسوية جرد", StockMoveTypes.RETURN to "مرتجع").forEach { (k, label) ->
                        val active = mode == k
                        Surface(
                            onClick = { mode = k },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(5.dp),
                            color = if (active) PrimaryBlue else SurfaceWhite,
                            border = BorderStroke(1.dp, if (active) PrimaryBlue else BorderSlate)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(label, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, color = if (active) SurfaceWhite else TextMain, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الرصيد الحالي:", fontFamily = AmiriFontFamily, fontSize = 13.sp)
                    NumText("${Formatters.fmtQty(item.qty)} ${item.baseUnit}", fontWeight = FontWeight.Bold, color = PrimaryBlue)
                }
                Text("الكمية الفعلية الجديدة (${item.baseUnit})", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                LedgerField(newQtyText, { newQtyText = it }, isNumeric = true)
                Text("السبب / ملاحظة", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                LedgerField(note, { note = it }, placeholder = "مثال: جرد يومي / تالف / مرتجع")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(Formatters.parseDouble(newQtyText), mode, note)
            }) {
                Text("تطبيق التسوية", color = IncomeGreen, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", fontFamily = AmiriFontFamily) }
        }
    )
}

@Composable
private fun ItemMovementsDialog(
    item: ItemEntity,
    movements: List<StockMovementEntity>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text("سجل حركة: ${item.name}", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (movements.isEmpty()) {
                    Text("لا توجد حركات مسجلة لهذا الصنف", color = TextMuted, fontFamily = AmiriFontFamily)
                } else {
                    LedgerHeaderRow {
                        LedgerHeaderCell("التاريخ", modifier = Modifier.weight(1.05f))
                        LedgerHeaderCell("البيان", modifier = Modifier.weight(1.25f))
                        LedgerHeaderCell("تغيير", modifier = Modifier.weight(0.75f), textAlign = TextAlign.Center)
                        LedgerHeaderCell("رصيد", modifier = Modifier.weight(0.7f), textAlign = TextAlign.End)
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(movements, key = { it.id }) { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NumText(m.date, fontSize = 10.5.sp, color = TextMuted, modifier = Modifier.weight(1.05f))
                                Text(m.note, fontFamily = AmiriFontFamily, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.25f))
                                NumText(
                                    text = (if (m.qtyDelta >= 0) "+" else "") + Formatters.fmtQty(m.qtyDelta),
                                    color = if (m.qtyDelta >= 0) IncomeGreen else DebtRed,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.75f)
                                )
                                NumText(
                                    Formatters.fmtQty(m.balanceAfter),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.7f)
                                )
                            }
                            HorizontalDivider(color = LedgerLine, thickness = 0.6.dp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
        }
    )
}
