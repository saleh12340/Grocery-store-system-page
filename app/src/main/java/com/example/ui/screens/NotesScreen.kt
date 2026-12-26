package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteEntity
import com.example.ui.components.LedgerField
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.NumericFontFamily
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueBorder
import com.example.ui.theme.PrimaryBlueSoft
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarnAmber
import com.example.util.Formatters
import com.example.util.InventorySheetCodec
import com.example.util.InventorySheetData
import com.example.util.InventorySheetRow
import kotlinx.coroutines.delay

@Composable
fun NotesScreen(
    notes: List<NoteEntity>,
    onBack: () -> Unit,
    onSaveNote: (NoteEntity) -> Unit,
    onSaveNoteSilent: (NoteEntity) -> Unit = onSaveNote,
    onDeleteNote: (String, String) -> Unit
) {
    BackHandler { onBack() }

    var search by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Pair<NoteEntity, String>?>(null) }

    val createNewSheet = {
        val initial = InventorySheetData(
            title = "ورقة جرد",
            rows = List(4) { InventorySheetRow() }
        )
        onSaveNote(
            NoteEntity(
                id = Formatters.uid(),
                text = InventorySheetCodec.encode(initial),
                date = Formatters.todayStr(),
                pinned = false
            )
        )
    }

    val filteredNotes = remember(notes, search) {
        val q = Formatters.toEnDigits(search).trim()
        if (q.isEmpty()) notes
        else notes.filter { note ->
            InventorySheetCodec.decode(note.text).matchesQuery(q) || note.date.contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top search + create sheet row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LedgerField(
                value = search,
                onValueChange = { search = it },
                placeholder = "ابحث عن صنف أو ورقة...",
                modifier = Modifier
                    .weight(1f)
                    .testTag("notes_search_input")
            )
            PosActionButton(
                text = "ورقة جديدة",
                containerColor = PrimaryBlue,
                onClick = createNewSheet,
                icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("notes_add_sheet_btn")
            )
        }

        if (filteredNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NoteAlt,
                        contentDescription = null,
                        tint = PrimaryBlueBorder,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (search.isBlank()) "لا توجد أوراق جرد بعد" else "لا توجد نتائج مطابقة للبحث",
                        color = TextMuted,
                        fontFamily = AmiriFontFamily,
                        fontSize = 14.5.sp
                    )
                    if (search.isBlank()) {
                        PosActionButton(
                            text = "إنشاء ورقة جرد جديدة",
                            containerColor = PrimaryBlue,
                            onClick = createNewSheet,
                            icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredNotes, key = { it.id }) { note ->
                    InventorySheetCard(
                        note = note,
                        onSaveSilent = onSaveNoteSilent,
                        onRequestDelete = { title -> deleteTarget = note to title }
                    )
                }
            }
        }
    }

    deleteTarget?.let { (note, title) ->
        val safeTitle = title.trim().ifBlank { "ورقة جرد" }
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceWhite,
            title = {
                Text(
                    "حذف ورقة الجرد",
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "هل أنت متأكد من حذف \"$safeTitle\" بتاريخ ${note.date}؟ يمكنك التراجع بعد الحذف مباشرة.",
                    fontFamily = AmiriFontFamily
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteNote(note.id, safeTitle)
                    deleteTarget = null
                }) {
                    Text(
                        "حذف",
                        color = DebtRed,
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold
                    )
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
private fun InventorySheetCard(
    note: NoteEntity,
    onSaveSilent: (NoteEntity) -> Unit,
    onRequestDelete: (String) -> Unit
) {
    val decoded = remember(note.id, note.text) { InventorySheetCodec.decode(note.text) }
    var sheetState by remember(note.id) { mutableStateOf(decoded) }
    var lastSavedEncoded by remember(note.id) { mutableStateOf(note.text) }
    var dirty by remember(note.id) { mutableStateOf(false) }

    // Sync only if external note update arrived (e.g., restore/undo) and user isn't mid-edit
    LaunchedEffect(note.text) {
        if (!dirty && note.text != lastSavedEncoded) {
            sheetState = InventorySheetCodec.decode(note.text)
            lastSavedEncoded = note.text
        }
    }

    val currentNote by rememberUpdatedState(note)
    val currentState by rememberUpdatedState(sheetState)
    val currentOnSave by rememberUpdatedState(onSaveSilent)

    val flushNow: () -> Unit = {
        if (dirty) {
            val encoded = InventorySheetCodec.encode(currentState)
            if (encoded != lastSavedEncoded) {
                lastSavedEncoded = encoded
                currentOnSave(currentNote.copy(text = encoded))
            }
            dirty = false
        }
    }

    // Debounced auto-save for smooth inline typing with zero DB thrashing
    LaunchedEffect(sheetState, dirty) {
        if (dirty) {
            delay(450L)
            flushNow()
        }
    }

    // Flush unsaved edits immediately when leaving the screen or scrolling out of composition
    DisposableEffect(note.id) {
        onDispose { flushNow() }
    }

    val updateRow: (Int, InventorySheetRow) -> Unit = { idx, row ->
        val nextRows = sheetState.rows.toMutableList()
        if (idx in 0..3) {
            nextRows[idx] = row
            sheetState = sheetState.copy(rows = nextRows)
            dirty = true
        }
    }

    val clearRow: (Int) -> Unit = { idx ->
        updateRow(idx, InventorySheetRow(qty = "", name = ""))
        flushNow()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_sheet_${note.id}"),
        shape = RoundedCornerShape(10.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, if (note.pinned) PrimaryBlueBorder else BorderSlate),
        shadowElevation = 0.5.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sheet Header: Editable title, date, pin, delete
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (note.pinned) PrimaryBlueSoft else SoftSlate)
                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = sheetState.title,
                        onValueChange = {
                            sheetState = sheetState.copy(title = it)
                            dirty = true
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = HeaderBlue,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                        ),
                        cursorBrush = SolidColor(PrimaryBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { if (!it.isFocused) flushNow() }
                            .testTag("sheet_title_${note.id}"),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (sheetState.title.isEmpty()) {
                                    Text(
                                        "عنوان ورقة الجرد...",
                                        color = TextMuted,
                                        fontFamily = AmiriFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    NumText(
                        text = note.date,
                        fontSize = 10.5.sp,
                        color = TextMuted
                    )
                }

                IconButton(
                    onClick = {
                        flushNow()
                        val encoded = InventorySheetCodec.encode(sheetState)
                        onSaveSilent(note.copy(text = encoded, pinned = !note.pinned))
                    },
                    modifier = Modifier.testTag("sheet_pin_${note.id}")
                ) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (note.pinned) "إلغاء التثبيت" else "تثبيت الورقة",
                        tint = if (note.pinned) WarnAmber else TextMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = {
                        flushNow()
                        onRequestDelete(sheetState.title)
                    },
                    modifier = Modifier.testTag("sheet_del_${note.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "حذف الورقة",
                        tint = DebtRed,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            HorizontalDivider(color = BorderSlate, thickness = 1.dp)

            // 2-HALF PAPER SHEET (Right half: rows 0 & 1 | vertical divider | Left half: rows 2 & 3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                // RIGHT HALF (In RTL, first child is placed on the right)
                SheetHalfColumn(
                    halfLabel = "النصف الأيمن",
                    firstRowIndex = 0,
                    secondRowIndex = 1,
                    rows = sheetState.rows,
                    noteId = note.id,
                    onUpdateRow = updateRow,
                    onBlur = flushNow,
                    isLastRowDone = false,
                    modifier = Modifier.weight(1f)
                )

                // Crisp central vertical sheet divider
                Box(
                    modifier = Modifier
                        .width(1.2.dp)
                        .fillMaxHeight()
                        .background(PrimaryBlueBorder)
                )

                // LEFT HALF (In RTL, second child is placed on the left)
                SheetHalfColumn(
                    halfLabel = "النصف الأيسر",
                    firstRowIndex = 2,
                    secondRowIndex = 3,
                    rows = sheetState.rows,
                    noteId = note.id,
                    onUpdateRow = updateRow,
                    onBlur = flushNow,
                    isLastRowDone = true,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = LedgerLine, thickness = 0.8.dp)

            // Compact accessible row-clear strip below sheet (keeps item-name fields maximally wide)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TableAltRow)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "مسح صف:",
                    fontFamily = AmiriFontFamily,
                    fontSize = 11.sp,
                    color = TextMuted,
                    fontWeight = FontWeight.Bold
                )
                for (rowIdx in 0..3) {
                    val hasData = sheetState.rows.getOrNull(rowIdx)?.let {
                        it.qty.isNotBlank() || it.name.isNotBlank()
                    } ?: false
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            onClick = { clearRow(rowIdx) },
                            enabled = hasData,
                            shape = RoundedCornerShape(6.dp),
                            color = if (hasData) SurfaceWhite else SoftSlate,
                            border = BorderStroke(0.8.dp, if (hasData) BorderSlate else LedgerLine),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sheet_clear_${note.id}_$rowIdx")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                NumText(
                                    text = "${rowIdx + 1}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasData) DebtRed else TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHalfColumn(
    halfLabel: String,
    firstRowIndex: Int,
    secondRowIndex: Int,
    rows: List<InventorySheetRow>,
    noteId: String,
    onUpdateRow: (Int, InventorySheetRow) -> Unit,
    onBlur: () -> Unit,
    isLastRowDone: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        // Mini header row for each half: الكمية | اسم الصنف
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SoftSlate)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "الكمية",
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = HeaderBlue,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(46.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "اسم الصنف ($halfLabel)",
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = HeaderBlue,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = LedgerLine, thickness = 0.8.dp)

        SheetEditableRow(
            rowIndex = firstRowIndex,
            row = rows.getOrElse(firstRowIndex) { InventorySheetRow() },
            noteId = noteId,
            nameImeAction = ImeAction.Next,
            onRowChange = { onUpdateRow(firstRowIndex, it) },
            onBlur = onBlur,
            isAlt = false
        )
        HorizontalDivider(color = LedgerLine, thickness = 0.8.dp)

        SheetEditableRow(
            rowIndex = secondRowIndex,
            row = rows.getOrElse(secondRowIndex) { InventorySheetRow() },
            noteId = noteId,
            nameImeAction = if (isLastRowDone) ImeAction.Done else ImeAction.Next,
            onRowChange = { onUpdateRow(secondRowIndex, it) },
            onBlur = onBlur,
            isAlt = true
        )
    }
}

@Composable
private fun SheetEditableRow(
    rowIndex: Int,
    row: InventorySheetRow,
    noteId: String,
    nameImeAction: ImeAction,
    onRowChange: (InventorySheetRow) -> Unit,
    onBlur: () -> Unit,
    isAlt: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isAlt) TableAltRow else SurfaceWhite)
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Narrow quantity input (English digits 0-9)
        BasicTextField(
            value = row.qty,
            onValueChange = { raw ->
                val sanitized = Formatters.sanitizeDecimalInput(raw).take(6)
                onRowChange(row.copy(qty = sanitized))
            },
            singleLine = true,
            textStyle = TextStyle(
                color = HeaderBlue,
                fontFamily = NumericFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(PrimaryBlue),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .width(46.dp)
                .heightIn(min = 38.dp)
                .background(SurfaceWhite, RoundedCornerShape(6.dp))
                .border(0.8.dp, BorderSlate, RoundedCornerShape(6.dp))
                .padding(horizontal = 3.dp, vertical = 8.dp)
                .onFocusChanged { if (!it.isFocused) onBlur() }
                .testTag("sheet_qty_${noteId}_$rowIndex"),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.Center) {
                    if (row.qty.isEmpty()) {
                        Text(
                            text = "0",
                            color = BorderSlate,
                            fontFamily = NumericFontFamily,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    inner()
                }
            }
        )

        Spacer(Modifier.width(4.dp))

        // Wide Arabic item name input
        BasicTextField(
            value = row.name,
            onValueChange = { onRowChange(row.copy(name = it)) },
            singleLine = true,
            textStyle = TextStyle(
                color = TextMain,
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            ),
            cursorBrush = SolidColor(PrimaryBlue),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = nameImeAction
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 38.dp)
                .background(SurfaceWhite, RoundedCornerShape(6.dp))
                .border(0.8.dp, BorderSlate, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .onFocusChanged { if (!it.isFocused) onBlur() }
                .testTag("sheet_name_${noteId}_$rowIndex"),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (row.name.isEmpty()) {
                        Text(
                            text = "صنف ${rowIndex + 1}",
                            color = BorderSlate,
                            fontFamily = AmiriFontFamily,
                            fontSize = 11.5.sp
                        )
                    }
                    inner()
                }
            }
        )
    }
}
