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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.ExpenseEntity
import com.example.data.SettingsEntity
import com.example.ui.components.LedgerField
import com.example.ui.components.LedgerHeaderCell
import com.example.ui.components.LedgerHeaderRow
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TableAltRow
import com.example.ui.theme.TextMuted
import com.example.util.Formatters

@Composable
fun ExpensesScreen(
    expenses: List<ExpenseEntity>,
    settings: SettingsEntity,
    onBack: () -> Unit,
    onAddExpense: (title: String, amount: Double, category: String, note: String) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    BackHandler { onBack() }

    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("عام") }
    var pendingDelete by remember { mutableStateOf<ExpenseEntity?>(null) }

    val total = remember(expenses) { expenses.sumOf { it.amount } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(6.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LedgerField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "بند المصروف (كهرباء، إيجار، نقل...)",
                    modifier = Modifier.weight(1.8f)
                )
                LedgerField(
                    value = amount,
                    onValueChange = { amount = it },
                    placeholder = "المبلغ",
                    isNumeric = true,
                    modifier = Modifier.weight(0.95f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LedgerField(
                    value = category,
                    onValueChange = { category = it },
                    placeholder = "التصنيف",
                    modifier = Modifier.weight(1f)
                )
                PosActionButton(
                    text = "تسجيل مصروف",
                    containerColor = DebtRed,
                    onClick = {
                        val amt = Formatters.parseDouble(amount)
                        onAddExpense(title, amt, category, "")
                        if (title.isNotBlank() && amt > 0) {
                            title = ""
                            amount = ""
                        }
                    },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(6.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("إجمالي المصروفات:", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            NumText("${Formatters.fmt(total)} ${settings.currency}", color = DebtRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(6.dp))
                .border(1.dp, LedgerLine, RoundedCornerShape(6.dp))
        ) {
            LedgerHeaderRow {
                LedgerHeaderCell("التاريخ", modifier = Modifier.weight(0.95f))
                LedgerHeaderCell("البيان / التصنيف", modifier = Modifier.weight(1.8f))
                LedgerHeaderCell("المبلغ", modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                LedgerHeaderCell("حذف", modifier = Modifier.weight(0.55f), textAlign = TextAlign.Center)
            }
            if (expenses.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد مصروفات مسجلة", color = TextMuted, fontFamily = AmiriFontFamily)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(expenses.withIndex().toList(), key = { it.value.id }) { (idx, exp) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (idx % 2 == 1) TableAltRow else SurfaceWhite)
                                .padding(start = 6.dp, top = 2.dp, bottom = 2.dp, end = 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NumText(exp.date, fontSize = 10.5.sp, color = TextMuted, modifier = Modifier.weight(0.95f))
                            Column(modifier = Modifier.weight(1.8f)) {
                                Text(exp.title, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(exp.category, fontFamily = AmiriFontFamily, fontSize = 10.5.sp, color = TextMuted)
                            }
                            NumText(Formatters.fmt(exp.amount), color = DebtRed, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                            Box(modifier = Modifier.weight(0.55f), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { pendingDelete = exp }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف المصروف", tint = DebtRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = LedgerLine, thickness = 0.8.dp)
                    }
                }
            }
        }
    }

    pendingDelete?.let { exp ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SurfaceWhite,
            title = { Text("حذف المصروف", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف المصروف \"${exp.title}\" وعكس خروجه من الصندوق؟", fontFamily = AmiriFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteExpense(exp.id)
                    pendingDelete = null
                }) { Text("حذف", color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }
}
