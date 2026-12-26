package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.AuditLogEntity
import com.example.data.MenuShortcutConfig
import com.example.data.SettingsEntity
import com.example.ui.components.LedgerField
import com.example.ui.components.NumText
import com.example.ui.components.PosActionButton
import com.example.ui.components.PosOutlineButton
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.LedgerLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.util.Formatters
import com.example.util.PairedPrinter
import com.example.util.ReceiptPrintHelper

@Composable
fun SettingsScreen(
    settings: SettingsEntity,
    menuConfig: List<MenuShortcutConfig>,
    auditLogs: List<AuditLogEntity>,
    onBack: () -> Unit,
    onSaveSettings: (SettingsEntity) -> Unit,
    onSaveMenuConfig: (List<MenuShortcutConfig>) -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var storeName by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var storePhone by remember(settings.storePhone) { mutableStateOf(settings.storePhone) }
    var storeAddress by remember(settings.storeAddress) { mutableStateOf(settings.storeAddress) }
    var currency by remember(settings.currency) { mutableStateOf(settings.currency) }
    var defaultBaseUnit by remember(settings.defaultBaseUnit) { mutableStateOf(settings.defaultBaseUnit) }
    var paperWidth by remember(settings.paperWidth) { mutableStateOf(settings.paperWidth) }
    var footerText by remember(settings.footerText) { mutableStateOf(settings.footerText) }
    var barcodeAutoAdd by remember(settings.barcodeAutoAdd) { mutableStateOf(settings.barcodeAutoAdd) }
    var allowNegativeStock by remember(settings.allowNegativeStock) { mutableStateOf(settings.allowNegativeStock) }
    var appLockEnabled by remember(settings.appLockEnabled) { mutableStateOf(settings.appLockEnabled) }
    var pinCode by remember(settings.pinCode) { mutableStateOf(settings.pinCode) }
    var printerName by remember(settings.printerName) { mutableStateOf(settings.printerName) }
    var printerAddress by remember(settings.printerAddress) { mutableStateOf(settings.printerAddress) }

    var localMenu by remember(menuConfig) { mutableStateOf(menuConfig) }
    var showPrinterDialog by remember { mutableStateOf(false) }
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }
    var showAuditDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pairedPrinters = ReceiptPrintHelper.listPairedBluetoothPrinters(context)
            showPrinterDialog = true
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1) Store & Invoice Settings
        SettingsSectionCard("بيانات البقالة وتنسيق الفواتير") {
            FieldLabel("اسم البقالة")
            LedgerField(storeName, { storeName = it })
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    FieldLabel("رقم الهاتف")
                    LedgerField(storePhone, { storePhone = it }, isNumeric = true, textAlign = TextAlign.Start)
                }
                Column(Modifier.weight(0.75f)) {
                    FieldLabel("العملة")
                    LedgerField(currency, { currency = it })
                }
            }
            FieldLabel("العنوان")
            LedgerField(storeAddress, { storeAddress = it })
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    FieldLabel("الوحدة الافتراضية")
                    LedgerField(defaultBaseUnit, { defaultBaseUnit = it })
                }
                Column(Modifier.weight(1f)) {
                    FieldLabel("مقاس ورق الطابعة")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("58mm", "80mm").forEach { w ->
                            val active = paperWidth == w
                            Surface(
                                onClick = { paperWidth = w },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(5.dp),
                                color = if (active) PrimaryBlue else SurfaceWhite,
                                border = BorderStroke(1.dp, if (active) PrimaryBlue else BorderSlate)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 9.dp)) {
                                    NumText(w, color = if (active) SurfaceWhite else TextMain, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
            FieldLabel("تذييل الفاتورة")
            LedgerField(footerText, { footerText = it })

            // Bluetooth printer selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SoftSlate, RoundedCornerShape(5.dp))
                    .border(1.dp, BorderSlate, RoundedCornerShape(5.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("الطابعة الحرارية (Bluetooth):", fontFamily = AmiriFontFamily, fontSize = 11.5.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                    Text(
                        if (printerName.isBlank()) "غير محددة (يمكن استخدام طباعة النظام/PDF)" else printerName,
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                PosOutlineButton(
                    text = "اختيار",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                pairedPrinters = ReceiptPrintHelper.listPairedBluetoothPrinters(context)
                                showPrinterDialog = true
                            } else {
                                btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        } else {
                            pairedPrinters = ReceiptPrintHelper.listPairedBluetoothPrinters(context)
                            showPrinterDialog = true
                        }
                    },
                    icon = { Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            // Operational switches
            ToggleRow("الإضافة التلقائية بالباركود", barcodeAutoAdd) { barcodeAutoAdd = it }
            ToggleRow("السماح بالبيع بالسالب (مخزون مكشوف)", allowNegativeStock) { allowNegativeStock = it }
            ToggleRow("تفعيل قفل التطبيق برمز PIN", appLockEnabled) { appLockEnabled = it }
            if (appLockEnabled) {
                FieldLabel("رمز القفل (4 أرقام إنجليزية)")
                LedgerField(
                    value = pinCode,
                    onValueChange = { raw ->
                        pinCode = Formatters.toEnDigits(raw).filter { it.isDigit() }.take(4)
                    },
                    isNumeric = true,
                    placeholder = "1234"
                )
            }

            PosActionButton(
                text = "حفظ جميع الإعدادات",
                containerColor = PrimaryBlue,
                onClick = {
                    val safeLock = appLockEnabled && pinCode.length == 4
                    onSaveSettings(
                        settings.copy(
                            storeName = storeName.trim().ifBlank { "بقالة الأمانة" },
                            storePhone = Formatters.toEnDigits(storePhone).trim(),
                            storeAddress = storeAddress.trim(),
                            currency = currency.trim().ifBlank { "ر.ي" },
                            defaultBaseUnit = defaultBaseUnit.trim().ifBlank { "حبة" },
                            paperWidth = paperWidth,
                            footerText = footerText.trim(),
                            barcodeAutoAdd = barcodeAutoAdd,
                            allowNegativeStock = allowNegativeStock,
                            appLockEnabled = safeLock,
                            pinCode = if (safeLock) pinCode else pinCode,
                            printerName = printerName,
                            printerAddress = printerAddress
                        )
                    )
                },
                icon = { Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 2) Home Shortcuts Visibility & Reordering
        SettingsSectionCard("إظهار وإعادة ترتيب أيقونات الرئيسية") {
            localMenu.forEachIndexed { idx, cfg ->
                val meta = HomeShortcutCatalog.metaFor(cfg.id)
                if (meta != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SoftSlate, RoundedCornerShape(5.dp))
                            .border(0.8.dp, BorderSlate, RoundedCornerShape(5.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = cfg.visible,
                            onCheckedChange = { checked ->
                                val next = localMenu.toMutableList()
                                next[idx] = cfg.copy(visible = checked)
                                localMenu = next
                                onSaveMenuConfig(next)
                            },
                            colors = CheckboxDefaults.colors(checkedColor = PrimaryBlue)
                        )
                        Icon(meta.icon, contentDescription = null, tint = meta.fg, modifier = Modifier.size(18.dp))
                        Text(
                            meta.title,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        )
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                val next = localMenu.toMutableList()
                                val tmp = next[idx - 1]
                                next[idx - 1] = next[idx]
                                next[idx] = tmp
                                localMenu = next
                                onSaveMenuConfig(next)
                            }
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "تحريك للأعلى", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            enabled = idx < localMenu.lastIndex,
                            onClick = {
                                val next = localMenu.toMutableList()
                                val tmp = next[idx + 1]
                                next[idx + 1] = next[idx]
                                next[idx] = tmp
                                localMenu = next
                                onSaveMenuConfig(next)
                            }
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "تحريك للأسفل", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 3) Backup & Restore + Audit Log
        SettingsSectionCard("النسخ الاحتياطي وسجل التدقيق") {
            PosActionButton(
                text = "تصدير نسخة احتياطية كاملة (JSON)",
                containerColor = IncomeGreen,
                onClick = { exportLauncher.launch("pos-backup-${Formatters.todayStr()}.json") },
                icon = { Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
            PosOutlineButton(
                text = "استعادة نسخة احتياطية (JSON)",
                onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                icon = { Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
            PosOutlineButton(
                text = "عرض سجل التدقيق (${auditLogs.size})",
                onClick = { showAuditDialog = true },
                icon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showPrinterDialog) {
        AlertDialog(
            onDismissRequest = { showPrinterDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("اختر طابعة بلوتوث مقترنة", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                if (pairedPrinters.isEmpty()) {
                    Text(
                        "لم يتم العثور على طابعات بلوتوث مقترنة. تأكد من تشغيل البلوتوث واقتران الطابعة من إعدادات Android أولاً.",
                        fontFamily = AmiriFontFamily
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(pairedPrinters, key = { it.address }) { p ->
                            Surface(
                                onClick = {
                                    printerName = p.name
                                    printerAddress = p.address
                                    showPrinterDialog = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                shape = RoundedCornerShape(5.dp),
                                color = if (p.address == printerAddress) SoftSlate else SurfaceWhite,
                                border = BorderStroke(1.dp, BorderSlate)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(p.name, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold)
                                    NumText(p.address, fontSize = 11.sp, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrinterDialog = false }) { Text("إغلاق", fontFamily = AmiriFontFamily) }
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            containerColor = SurfaceWhite,
            title = { Text("تأكيد استعادة النسخة", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتم استبدال جميع البيانات الحالية بمحتوى ملف النسخة الاحتياطية بعد التحقق من سلامته. إذا فشل التحقق لن تُحذف بياناتك الحالية. هل تريد المتابعة؟",
                    fontFamily = AmiriFontFamily
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onImportBackup(uri)
                    pendingRestoreUri = null
                }) { Text("استعادة الآن", color = DebtRed, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("إلغاء", fontFamily = AmiriFontFamily) }
            }
        )
    }

    if (showAuditDialog) {
        AlertDialog(
            onDismissRequest = { showAuditDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("سجل التدقيق", fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                if (auditLogs.isEmpty()) {
                    Text("لا توجد عمليات مسجلة", fontFamily = AmiriFontFamily, color = TextMuted)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(auditLogs, key = { it.id }) { a ->
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(a.action, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, color = HeaderBlue, fontSize = 12.5.sp)
                                    NumText(Formatters.formatDateTime(a.createdAt), fontSize = 10.sp, color = TextMuted)
                                }
                                Text(a.details, fontFamily = AmiriFontFamily, fontSize = 11.5.sp, color = TextMain)
                            }
                            HorizontalDivider(color = LedgerLine, thickness = 0.6.dp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAuditDialog = false }) { Text("إغلاق", fontFamily = AmiriFontFamily) }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceWhite, RoundedCornerShape(6.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = HeaderBlue)
        HorizontalDivider(color = LedgerLine)
        content()
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = TextMain)
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = AmiriFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = PrimaryBlue)
        )
    }
}
