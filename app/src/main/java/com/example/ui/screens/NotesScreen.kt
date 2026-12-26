package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteEntity
import com.example.ui.components.LedgerField
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberBorder
import com.example.ui.theme.WarnAmberSoft
import com.example.util.Formatters

@Composable
fun NotesScreen(
    notes: List<NoteEntity>,
    onBack: () -> Unit,
    onSaveNote: (NoteEntity) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    BackHandler { onBack() }

    var draftText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(6.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LedgerField(
                value = draftText,
                onValueChange = { draftText = it },
                placeholder = "اكتب ملاحظة سريعة أو طلبات نواقص...",
                singleLine = false,
                maxLines = 4,
                minHeightDp = 64
            )
            PosActionButton(
                text = "حفظ الملاحظة",
                containerColor = PrimaryBlue,
                onClick = {
                    if (draftText.isNotBlank()) {
                        onSaveNote(NoteEntity(id = Formatters.uid(), text = draftText, date = Formatters.todayStr()))
                        draftText = ""
                    }
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (notes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("لا توجد ملاحظات محفوظة", color = TextMuted, fontFamily = AmiriFontFamily)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WarnAmberSoft, RoundedCornerShape(6.dp))
                            .border(1.dp, WarnAmberBorder, RoundedCornerShape(6.dp))
                            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.text, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextMain)
                            NumText(note.date, fontSize = 10.5.sp, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
                        }
                        IconButton(onClick = { onSaveNote(note.copy(pinned = !note.pinned)) }) {
                            Icon(
                                if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = "تثبيت",
                                tint = if (note.pinned) WarnAmber else TextMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(onClick = { onDeleteNote(note.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = DebtRed, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}
