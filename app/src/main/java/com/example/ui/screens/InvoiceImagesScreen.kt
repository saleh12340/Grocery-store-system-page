package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.InvoiceImageEntity
import com.example.ui.components.LedgerField
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextMuted
import java.io.File

/**
 * Invoice photos archive using zero-permission Android Photo Picker (Play Policy compliant).
 */
@Composable
fun InvoiceImagesScreen(
    images: List<InvoiceImageEntity>,
    onBack: () -> Unit,
    onImportImage: (Uri, title: String, invoiceNumber: String?, note: String) -> Unit,
    onUpdateImage: (InvoiceImageEntity, onDone: () -> Unit) -> Unit = { _, d -> d() },
    onDeleteImage: (InvoiceImageEntity) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var viewing by remember { mutableStateOf<InvoiceImageEntity?>(null) }
    var editing by remember { mutableStateOf<InvoiceImageEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<InvoiceImageEntity?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedUri = uri
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PosActionButton(
            text = "إضافة صورة فاتورة من المعرض",
            containerColor = PrimaryBlue,
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            icon = { Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.fillMaxWidth()
        )

        if (images.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "لا توجد صور فواتير محفوظة بعد",
                    color = TextMuted,
                    fontFamily = AmiriFontFamily,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(images, key = { it.id }) { img ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceWhite, RoundedCornerShape(10.dp))
                            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                            .clickable { viewing = img }
                            .padding(5.dp)
                    ) {
                        AsyncImage(
                            model = File(img.filePath),
                            contentDescription = img.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                                .clip(RoundedCornerShape(7.dp))
                        )
                        Text(
                            img.title,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp, start = 3.dp, end = 3.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NumText(
                                img.date,
                                fontSize = 10.sp,
                                color = TextMuted,
                                modifier = Modifier.padding(start = 3.dp).weight(1f)
                            )
                            IconButton(onClick = { editing = img }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل بيانات الصورة", tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { pendingDelete = img }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف الصورة", tint = DebtRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    pickedUri?.let { uri ->
        var title by remember { mutableStateOf("") }
        var invNo by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pickedUri = null },
            containerColor = SurfaceWhite,
            title = { Text("حفظ صورة فاتورة", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AsyncImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    LedgerField(title, { title = it }, placeholder = "عنوان الصورة (مثال: فاتورة المورد أحمد)")
                    LedgerField(invNo, { invNo = it }, isNumeric = true, textAlign = TextAlign.Start, placeholder = "رقم الفاتورة (اختياري)")
                    LedgerField(note, { note = it }, placeholder = "ملاحظة (اختياري)")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onImportImage(uri, title, invNo.takeIf { it.isNotBlank() }, note)
                    pickedUri = null
                }) { Text("حفظ", color = PrimaryBlue, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pickedUri = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }

    editing?.let { img ->
        var title by remember(img.id) { mutableStateOf(img.title) }
        var invNo by remember(img.id) { mutableStateOf(img.invoiceNumber ?: "") }
        var note by remember(img.id) { mutableStateOf(img.note) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = SurfaceWhite,
            title = { Text("تعديل بيانات الصورة", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("عنوان الصورة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(title, { title = it }, placeholder = "عنوان الصورة")
                    Text("رقم الفاتورة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(invNo, { invNo = it }, isNumeric = true, textAlign = TextAlign.Start, placeholder = "اختياري")
                    Text("ملاحظة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = AmiriFontFamily)
                    LedgerField(note, { note = it }, placeholder = "اختياري")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateImage(
                        img.copy(
                            title = title,
                            invoiceNumber = invNo.trim().ifBlank { null },
                            note = note
                        )
                    ) { editing = null }
                }) { Text("حفظ التعديل", color = PrimaryBlue, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }

    viewing?.let { img ->
        AlertDialog(
            onDismissRequest = { viewing = null },
            containerColor = SurfaceWhite,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(img.title, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        try {
                            val file = File(img.filePath)
                            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة صورة الفاتورة"))
                        } catch (_: Exception) {}
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AsyncImage(
                        model = File(img.filePath),
                        contentDescription = img.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    if (!img.invoiceNumber.isNullOrBlank()) {
                        NumText("رقم الفاتورة: #${img.invoiceNumber}", fontWeight = FontWeight.Bold)
                    }
                    if (img.note.isNotBlank()) {
                        Text(img.note, fontFamily = AmiriFontFamily, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewing = null }) { Text("إغلاق", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            }
        )
    }

    pendingDelete?.let { img ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SurfaceWhite,
            title = { Text("حذف صورة الفاتورة", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("هل أنت متأكد من حذف الصورة \"${img.title}\" نهائياً من الجهاز؟", fontFamily = AmiriFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteImage(img)
                    pendingDelete = null
                }) { Text("حذف", color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }
}
