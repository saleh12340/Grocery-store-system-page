package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.InvoiceWithLines
import com.example.data.SettingsEntity
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.components.PosOutlineButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextMain
import com.example.util.ReceiptPrintHelper
import kotlinx.coroutines.launch

@Composable
fun PrintPreviewDialog(
    data: InvoiceWithLines,
    settings: SettingsEntity,
    onDismiss: () -> Unit,
    onMessage: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var paperWidth by remember(settings.paperWidth) { mutableStateOf(settings.paperWidth) }
    var isPrintingBt by remember { mutableStateOf(false) }

    val receiptBitmap: Bitmap = remember(data, settings, paperWidth) {
        ReceiptPrintHelper.renderReceiptBitmap(context, data.invoice, data.lines, settings, paperWidth)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .background(SurfaceWhite, RoundedCornerShape(10.dp))
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TextMain, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "معاينة الطباعة الحرارية (${paperWidth})",
                    color = Color.White,
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                }
            }

            // Paper width switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SoftSlate)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("عرض الورق:", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                listOf("58mm", "80mm").forEach { w ->
                    val active = paperWidth == w
                    Surface(
                        onClick = { paperWidth = w },
                        shape = RoundedCornerShape(5.dp),
                        color = if (active) PrimaryBlue else SurfaceWhite,
                        border = BorderStroke(1.dp, if (active) PrimaryBlue else BorderSlate)
                    ) {
                        NumText(
                            text = w,
                            color = if (active) Color.White else TextMain,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Actual bitmap receipt preview
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFE2E8F0))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Image(
                    bitmap = receiptBitmap.asImageBitmap(),
                    contentDescription = "معاينة الفاتورة",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth(if (paperWidth == "58mm") 0.72f else 0.94f)
                        .background(Color.White)
                )
            }

            // Print / Share Actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PosActionButton(
                        text = if (isPrintingBt) "جاري الإرسال..." else "طباعة بلوتوث",
                        containerColor = IncomeGreen,
                        enabled = !isPrintingBt,
                        onClick = {
                            isPrintingBt = true
                            scope.launch {
                                val res = ReceiptPrintHelper.printBitmapBluetooth(context, settings.printerAddress, receiptBitmap)
                                isPrintingBt = false
                                res.onSuccess {
                                    onMessage("تم إرسال الفاتورة إلى الطابعة", false)
                                }.onFailure { err ->
                                    onMessage(err.message ?: "تعذر الاتصال بالطابعة", true)
                                }
                            }
                        },
                        icon = { Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    PosActionButton(
                        text = "طباعة / PDF",
                        containerColor = PrimaryBlue,
                        onClick = {
                            val html = ReceiptPrintHelper.buildReceiptHtml(data.invoice, data.lines, settings)
                            ReceiptPrintHelper.printViaSystem(
                                context,
                                "Invoice_${data.invoice.number}",
                                html,
                                paperWidth
                            )
                        },
                        icon = { Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PosOutlineButton(
                        text = "مشاركة كصورة",
                        onClick = {
                            try {
                                ReceiptPrintHelper.shareBitmap(
                                    context,
                                    receiptBitmap,
                                    "invoice_${data.invoice.number}",
                                    "مشاركة صورة الفاتورة"
                                )
                            } catch (e: Exception) {
                                onMessage("تعذر مشاركة الصورة", true)
                            }
                        },
                        icon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    PosOutlineButton(
                        text = "مشاركة كنص",
                        onClick = {
                            val txt = ReceiptPrintHelper.buildPlainTextReceipt(data.invoice, data.lines, settings)
                            ReceiptPrintHelper.sharePlainText(context, txt, "مشاركة نص الفاتورة")
                        },
                        icon = { Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
