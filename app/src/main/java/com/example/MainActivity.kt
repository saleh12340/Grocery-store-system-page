package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.InvoiceTypes
import com.example.data.PartyTypes
import com.example.ui.AppScreen
import com.example.ui.PosViewModel
import com.example.ui.ToastKind
import com.example.ui.ToastMessage
import com.example.ui.components.ruledPaperBackground
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InvoiceEditorScreen
import com.example.ui.screens.InvoiceImagesScreen
import com.example.ui.screens.InvoicesListScreen
import com.example.ui.screens.ItemsScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.PrintPreviewDialog
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.GroceryPosTheme
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueSoft
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarnAmber
import com.example.util.Formatters
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: PosViewModel by viewModels()

    // Global HID Keyboard Barcode Scanner buffer (supports USB/Bluetooth scanners seamlessly)
    private val barcodeBuffer = StringBuilder()
    private var lastKeyTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GroceryPosTheme {
                GroceryPosApp(viewModel)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val screen = viewModel.currentScreen.value
        val s = viewModel.settings.value
        if (s.barcodeAutoAdd && screen is AppScreen.InvoiceEditor && screen.invoiceType != InvoiceTypes.FREE) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val now = System.currentTimeMillis()
                if (event.keyCode == KeyEvent.KEYCODE_ENTER && barcodeBuffer.length >= 4 && (now - lastKeyTime) < 120L) {
                    val scanned = Formatters.toEnDigits(barcodeBuffer.toString()).trim()
                    barcodeBuffer.clear()
                    viewModel.addByBarcode(scanned)
                    return true
                }
                val ch = event.unicodeChar
                if (ch in 32..126) {
                    if (now - lastKeyTime > 80L) barcodeBuffer.clear()
                    barcodeBuffer.append(ch.toChar())
                    lastKeyTime = now
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun GroceryPosApp(vm: PosViewModel) {
    val context = LocalContext.current
    val screen by vm.currentScreen.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val invoices by vm.invoices.collectAsStateWithLifecycle()
    val allLines by vm.allInvoiceLines.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val suppliers by vm.suppliers.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val movements by vm.allMovements.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val images by vm.invoiceImages.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val draft by vm.activeDraft.collectAsStateWithLifecycle()
    val isSaving by vm.isSaving.collectAsStateWithLifecycle()
    val preview by vm.previewInvoice.collectAsStateWithLifecycle()
    val isLocked by vm.isLocked.collectAsStateWithLifecycle()

    val menuConfig = remember(settings.menuConfigJson) { vm.getMenuConfig() }
    val saveableHolder = rememberSaveableStateHolder()
    var showOverflowMenu by remember { mutableStateOf(false) }
    var openItemsLowOnly by remember { mutableStateOf(false) }

    var activeToast by remember { mutableStateOf<ToastMessage?>(null) }
    LaunchedEffect(Unit) {
        vm.toast.collect { msg ->
            activeToast = msg
            delay(if (msg.onAction != null) 4500L else 2600L)
            if (activeToast == msg) activeToast = null
        }
    }

    if (isLocked) {
        LockScreen(
            storeName = settings.storeName,
            onUnlock = { vm.unlockApp(it) }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed Top Ledger Header Bar (respects notch/status bar insets)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderBlue)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { vm.goHome() },
                        modifier = Modifier.testTag("header_home_btn")
                    ) {
                        Icon(
                            imageVector = if (screen is AppScreen.Home) Icons.Filled.Home else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "الرئيسية",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = settings.storeName.ifBlank { "بقالة العزي" },
                        color = Color.White,
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = screen.title,
                        color = Color.White,
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(Color(0x38000000), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "محلي",
                        color = Color.White,
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier
                            .background(IncomeGreen, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("header_more_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "المزيد من الخيارات",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = SurfaceWhite
                        ) {
                            OverflowMenuItem("سجل الفواتير", Icons.Filled.ReceiptLong) {
                                showOverflowMenu = false; vm.navigate(AppScreen.InvoicesList)
                            }
                            OverflowMenuItem("فاتورة حرة", Icons.Filled.Description) {
                                showOverflowMenu = false; vm.openNewInvoice(InvoiceTypes.FREE)
                            }
                            HorizontalDivider(color = BorderSlate)
                            OverflowMenuItem("العملاء", Icons.Filled.Group) {
                                showOverflowMenu = false; vm.navigate(AppScreen.Customers)
                            }
                            OverflowMenuItem("الموردون", Icons.Filled.LocalShipping) {
                                showOverflowMenu = false; vm.navigate(AppScreen.Suppliers)
                            }
                            OverflowMenuItem("المصروفات", Icons.Filled.MoneyOff) {
                                showOverflowMenu = false; vm.navigate(AppScreen.Expenses)
                            }
                            OverflowMenuItem("التقارير المالية", Icons.Filled.Assessment) {
                                showOverflowMenu = false; vm.navigate(AppScreen.Reports)
                            }
                            HorizontalDivider(color = BorderSlate)
                            OverflowMenuItem("صور الفواتير", Icons.Filled.PhotoLibrary) {
                                showOverflowMenu = false; vm.navigate(AppScreen.InvoiceImages)
                            }
                            OverflowMenuItem("الملاحظات", Icons.Filled.NoteAlt) {
                                showOverflowMenu = false; vm.navigate(AppScreen.Notes)
                            }
                            OverflowMenuItem("الإعدادات والنسخ", Icons.Filled.Settings) {
                                showOverflowMenu = false; vm.navigate(AppScreen.Settings)
                            }
                            if (settings.appLockEnabled && settings.pinCode.length == 4) {
                                HorizontalDivider(color = BorderSlate)
                                OverflowMenuItem("قفل التطبيق", Icons.Filled.Lock, tint = DebtRed) {
                                    showOverflowMenu = false; vm.lockNow()
                                }
                            }
                        }
                    }
                }
            }

            // Inner scrollable content area with clean #F5F7FA surface and light crossfade
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .ruledPaperBackground()
            ) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(120))
                    },
                    label = "screen_transition"
                ) { cur ->
                    val stateKey = when (cur) {
                        is AppScreen.InvoiceEditor -> "editor_${cur.invoiceType}_${cur.editing}"
                        else -> cur::class.simpleName ?: "screen"
                    }
                    saveableHolder.SaveableStateProvider(stateKey) {
                        when (cur) {
                    AppScreen.Home -> HomeScreen(
                        settings = settings,
                        menuConfig = menuConfig,
                        onOpenInvoice = { vm.openNewInvoice(it) },
                        onNavigate = {
                            if (it == AppScreen.Items) openItemsLowOnly = false
                            vm.navigate(it)
                        }
                    )
                    is AppScreen.InvoiceEditor -> {
                        val active = draft
                        if (active != null) {
                            InvoiceEditorScreen(
                                draft = active,
                                items = items,
                                parties = if (active.type == InvoiceTypes.PURCHASE) suppliers else customers,
                                settings = settings,
                                isSaving = isSaving,
                                onBack = { vm.goHome() },
                                onUpdateDraft = { vm.updateDraft(it) },
                                onSetPayType = { vm.setDraftPayType(it) },
                                onSetDiscount = { vm.setDraftDiscount(it) },
                                onAddBarcode = { vm.addByBarcode(it) },
                                onAddStockItem = { vm.addStockItemToDraft(it) },
                                onAddFreeLine = { n, q, t -> vm.addFreeLineToDraft(n, q, t) },
                                onUpdateLineQty = { id, q -> vm.updateDraftLineQty(id, q) },
                                onUpdateLineTotal = { id, t -> vm.updateDraftLineTotal(id, t) },
                                onToggleLineUnit = { id, u -> vm.toggleDraftLineUnit(id, u) },
                                onRemoveLine = { vm.removeDraftLine(it) },
                                onSave = { vm.saveActiveInvoice(it) }
                            )
                        }
                    }
                    AppScreen.InvoicesList -> InvoicesListScreen(
                        invoices = invoices,
                        onBack = { vm.goHome() },
                        onNewInvoice = { vm.openNewInvoice(it) },
                        onEditInvoice = { vm.openEditInvoice(it) },
                        onPrintInvoice = { vm.openPrintPreview(it) },
                        onDeleteInvoice = { vm.deleteInvoice(it) }
                    )
                    AppScreen.Items -> ItemsScreen(
                        items = items,
                        settings = settings,
                        initialLowOnly = openItemsLowOnly,
                        onClearInitialLowOnly = { openItemsLowOnly = false },
                        observeMovements = { vm.observeItemMovements(it) },
                        onBack = { vm.goHome() },
                        onSaveItem = { it, isNew, done -> vm.saveItem(it, isNew, done) },
                        onAdjustStock = { id, q, m, n, done -> vm.adjustItemStock(id, q, m, n, done) },
                        onDeleteItem = { vm.deleteItem(it) }
                    )
                    AppScreen.Customers -> PartiesScreen(
                        partyType = PartyTypes.CUSTOMER,
                        parties = customers,
                        settings = settings,
                        observeTransactions = { vm.observePartyTransactions(it) },
                        onBack = { vm.goHome() },
                        onSaveParty = { p, isNew, done -> vm.saveParty(p, isNew, done) },
                        onRecordPayment = { id, amt, note, done -> vm.recordPayment(id, amt, note, done) },
                        onRecordDebt = { id, amt, note, done -> vm.recordDebt(id, amt, note, done) },
                        onDeleteParty = { vm.deleteParty(it) }
                    )
                    AppScreen.Suppliers -> PartiesScreen(
                        partyType = PartyTypes.SUPPLIER,
                        parties = suppliers,
                        settings = settings,
                        observeTransactions = { vm.observePartyTransactions(it) },
                        onBack = { vm.goHome() },
                        onSaveParty = { p, isNew, done -> vm.saveParty(p, isNew, done) },
                        onRecordPayment = { id, amt, note, done -> vm.recordPayment(id, amt, note, done) },
                        onRecordDebt = { id, amt, note, done -> vm.recordDebt(id, amt, note, done) },
                        onDeleteParty = { vm.deleteParty(it) }
                    )
                    AppScreen.Accounts -> AccountsScreen(
                        transactions = transactions,
                        settings = settings,
                        onNavigate = { vm.navigate(it) },
                        onUpdateTransaction = { id, d, n, amt, done -> vm.updateTransaction(id, d, n, amt, done) },
                        onDeleteTransaction = { vm.deleteTransaction(it) },
                        onBack = { vm.goHome() }
                    )
                    AppScreen.Expenses -> ExpensesScreen(
                        expenses = expenses,
                        settings = settings,
                        onBack = { vm.goHome() },
                        onAddExpense = { t, a, c, n, done -> vm.addExpense(t, a, c, n, done) },
                        onUpdateExpense = { exp, done -> vm.updateExpense(exp, done) },
                        onDeleteExpense = { vm.deleteExpense(it) }
                    )
                    AppScreen.Reports -> ReportsScreen(
                        invoices = invoices,
                        invoiceLines = allLines,
                        expenses = expenses,
                        items = items,
                        customers = customers,
                        suppliers = suppliers,
                        transactions = transactions,
                        movements = movements,
                        settings = settings,
                        onBack = { vm.goHome() }
                    )
                    AppScreen.InvoiceImages -> InvoiceImagesScreen(
                        images = images,
                        onBack = { vm.goHome() },
                        onImportImage = { uri, t, no, note -> vm.importInvoiceImageFromPicker(context, uri, t, null, no, note) },
                        onUpdateImage = { img, done -> vm.updateInvoiceImage(img, done) },
                        onDeleteImage = { vm.deleteInvoiceImage(it) }
                    )
                    AppScreen.Notes -> NotesScreen(
                        notes = notes,
                        onBack = { vm.goHome() },
                        onSaveNote = { vm.saveNote(it) },
                        onSaveNoteSilent = { vm.saveNoteSilent(it) },
                        onDeleteNote = { id, title -> vm.deleteNote(id, title) }
                    )
                    AppScreen.Settings -> SettingsScreen(
                        settings = settings,
                        menuConfig = menuConfig,
                        auditLogs = auditLogs,
                        onBack = { vm.goHome() },
                        onSaveSettings = { vm.saveSettings(it) },
                        onSaveMenuConfig = { vm.saveMenuConfig(it) },
                        onExportBackup = { vm.exportBackupToUri(context, it) },
                        onImportBackup = { vm.importBackupFromUri(context, it) }
                    )
                    }
                    }
                }
            }

            // Fixed Bottom Navigation Bar (5 exact tabs, respects gesture pill / 3-button nav insets)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceWhite,
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = BorderSlate, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        BottomNavItem("الرئيسية", Icons.Filled.Home, screen.navKey == "home", Modifier.weight(1f).testTag("nav_home")) {
                            vm.goHome()
                        }
                        BottomNavItem("المبيعات", Icons.Filled.PointOfSale, screen.navKey == "sale", Modifier.weight(1f).testTag("nav_sale")) {
                            vm.openNewInvoice(InvoiceTypes.SALE)
                        }
                        BottomNavItem("المشتريات", Icons.Filled.ShoppingCart, screen.navKey == "purchase", Modifier.weight(1f).testTag("nav_purchase")) {
                            vm.openNewInvoice(InvoiceTypes.PURCHASE)
                        }
                        BottomNavItem("الأصناف", Icons.Filled.Inventory2, screen.navKey == "items", Modifier.weight(1f).testTag("nav_items")) {
                            openItemsLowOnly = false
                            vm.navigate(AppScreen.Items)
                        }
                        BottomNavItem("الحسابات", Icons.Filled.AccountBalanceWallet, screen.navKey == "accounts", Modifier.weight(1f).testTag("nav_accounts")) {
                            vm.navigate(AppScreen.Accounts)
                        }
                    }
                }
            }
        }

        // Non-blocking toast banner
        AnimatedVisibility(
            visible = activeToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 56.dp, start = 16.dp, end = 16.dp)
        ) {
            activeToast?.let { t ->
                val bg = when (t.kind) {
                    ToastKind.SUCCESS -> IncomeGreen
                    ToastKind.ERROR -> DebtRed
                    ToastKind.WARN -> WarnAmber
                    ToastKind.INFO -> HeaderBlue
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = if (t.onAction != null) 4.dp else 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = t.text,
                        color = Color.White,
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    if (t.actionLabel != null && t.onAction != null) {
                        TextButton(
                            onClick = {
                                t.onAction.invoke()
                                activeToast = null
                            },
                            modifier = Modifier.testTag("toast_undo_btn")
                        ) {
                            Text(
                                text = t.actionLabel,
                                color = Color.White,
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }

    preview?.let { data ->
        PrintPreviewDialog(
            data = data,
            settings = settings,
            onDismiss = { vm.closePrintPreview() },
            onMessage = { msg, isErr ->
                vm.showToast(msg, if (isErr) ToastKind.ERROR else ToastKind.SUCCESS)
            }
        )
    }
}

@Composable
private fun OverflowMenuItem(
    title: String,
    icon: ImageVector,
    tint: Color = HeaderBlue,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = title,
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        },
        onClick = onClick
    )
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(52.dp)
            .background(if (selected) PrimaryBlueSoft else SurfaceWhite, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) PrimaryBlue else TextMuted,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = if (selected) PrimaryBlue else TextMuted,
            fontFamily = AmiriFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
