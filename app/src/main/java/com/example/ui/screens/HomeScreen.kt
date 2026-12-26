package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExpenseEntity
import com.example.data.InvoiceEntity
import com.example.data.InvoiceLineEntity
import com.example.data.InvoiceTypes
import com.example.data.MenuShortcutConfig
import com.example.data.SettingsEntity
import com.example.ui.AppScreen
import com.example.ui.components.NumText
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.DebtRedSoft
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBorder
import com.example.ui.theme.IncomeGreenSoft
import com.example.ui.theme.IndigoFree
import com.example.ui.theme.IndigoFreeSoft
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueBorder
import com.example.ui.theme.PrimaryBlueSoft
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberSoft
import com.example.util.Formatters

data class HomeShortcutMeta(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val fg: Color,
    val bg: Color
)

object HomeShortcutCatalog {
    val ALL: List<HomeShortcutMeta> = listOf(
        HomeShortcutMeta("sale", "فاتورة بيع", Icons.Filled.PointOfSale, IncomeGreen, IncomeGreenSoft),
        HomeShortcutMeta("purchase", "فاتورة شراء", Icons.Filled.ShoppingCart, PrimaryBlue, PrimaryBlueSoft),
        HomeShortcutMeta("free", "فاتورة حرة", Icons.Filled.Description, IndigoFree, IndigoFreeSoft),
        HomeShortcutMeta("items", "الأصناف والمخزون", Icons.Filled.Inventory2, HeaderBlue, PrimaryBlueSoft),
        HomeShortcutMeta("invoices", "سجل الفواتير", Icons.Filled.ReceiptLong, TextMain, SoftSlate),
        HomeShortcutMeta("customers", "العملاء", Icons.Filled.Group, IncomeGreen, IncomeGreenSoft),
        HomeShortcutMeta("suppliers", "الموردون", Icons.Filled.LocalShipping, DebtRed, DebtRedSoft),
        HomeShortcutMeta("accounts", "الحسابات والقبض", Icons.Filled.AccountBalanceWallet, PrimaryBlue, PrimaryBlueSoft),
        HomeShortcutMeta("expenses", "المصروفات", Icons.Filled.MoneyOff, DebtRed, DebtRedSoft),
        HomeShortcutMeta("reports", "التقارير", Icons.Filled.Assessment, HeaderBlue, PrimaryBlueSoft),
        HomeShortcutMeta("images", "صور الفواتير", Icons.Filled.PhotoLibrary, IndigoFree, IndigoFreeSoft),
        HomeShortcutMeta("notes", "ورقة الجرد", Icons.Filled.NoteAlt, WarnAmber, WarnAmberSoft),
        HomeShortcutMeta("settings", "الإعدادات", Icons.Filled.Settings, TextMain, SoftSlate)
    )

    fun metaFor(id: String): HomeShortcutMeta? = ALL.firstOrNull { it.id == id }
}

/** Shared financial helper used by reports and unit tests (daily net profit = sales - COGS - expenses). */
fun calculateDailyNetProfit(
    invoices: List<InvoiceEntity>,
    invoiceLines: List<InvoiceLineEntity>,
    expenses: List<ExpenseEntity>,
    dateStr: String
): Triple<Double, Double, Double> {
    val todaySalesInvoices = invoices.filter { it.type == InvoiceTypes.SALE && it.date == dateStr }
    val salesIds = todaySalesInvoices.map { it.id }.toSet()
    val todaySales = todaySalesInvoices.sumOf { it.total }
    val todayCost = invoiceLines
        .filter { it.invoiceId in salesIds }
        .sumOf { it.cost * it.qty * it.factor }
    val todayExpenses = expenses.filter { it.date == dateStr }.sumOf { it.amount }
    return Triple(
        Formatters.round2(todaySales),
        Formatters.round2(todayExpenses),
        Formatters.round2(todaySales - todayCost - todayExpenses)
    )
}

@Composable
fun HomeScreen(
    settings: SettingsEntity,
    menuConfig: List<MenuShortcutConfig>,
    onOpenInvoice: (String) -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    val todayDisplay = remember { Formatters.todayDisplayAr() }
    val visibleShortcuts = remember(menuConfig) {
        val out = mutableListOf<HomeShortcutMeta>()
        menuConfig.forEach { cfg ->
            if (cfg.visible) HomeShortcutCatalog.metaFor(cfg.id)?.let { out.add(it) }
        }
        HomeShortcutCatalog.ALL.forEach { meta ->
            if (menuConfig.none { it.id == meta.id }) out.add(meta)
        }
        out
    }

    val storeTitle = settings.storeName.ifBlank { "بقالة العزي" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact store header banner (no stat or summary cards)
        item(key = "header_banner") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, BorderSlate),
                shadowElevation = 0.5.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(PrimaryBlueSoft, RoundedCornerShape(10.dp))
                            .border(1.dp, PrimaryBlueBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = storeTitle,
                            tint = HeaderBlue,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = storeTitle,
                            color = TextMain,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        NumText(
                            text = todayDisplay,
                            color = TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(
                        modifier = Modifier
                            .background(IncomeGreenSoft, RoundedCornerShape(20.dp))
                            .border(0.8.dp, IncomeGreenBorder, RoundedCornerShape(20.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = "يعمل دون إنترنت",
                            tint = IncomeGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "محلي",
                            color = IncomeGreen,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Quick action header
        item(key = "shortcuts_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "الاختصارات السريعة",
                    color = HeaderBlue,
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "تخصيص من الإعدادات",
                    color = TextMuted,
                    fontFamily = AmiriFontFamily,
                    fontSize = 11.5.sp
                )
            }
        }

        // Clean 3-column shortcut grid
        val rows = visibleShortcuts.chunked(3)
        items(count = rows.size, key = { "sc_row_$it" }) { rowIdx ->
            val rowItems = rows[rowIdx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { shortcut ->
                    ShortcutTile(
                        shortcut = shortcut,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_shortcut_${shortcut.id}"),
                        onClick = {
                            when (shortcut.id) {
                                "sale" -> onOpenInvoice(InvoiceTypes.SALE)
                                "purchase" -> onOpenInvoice(InvoiceTypes.PURCHASE)
                                "free" -> onOpenInvoice(InvoiceTypes.FREE)
                                "items" -> onNavigate(AppScreen.Items)
                                "invoices" -> onNavigate(AppScreen.InvoicesList)
                                "customers" -> onNavigate(AppScreen.Customers)
                                "suppliers" -> onNavigate(AppScreen.Suppliers)
                                "accounts" -> onNavigate(AppScreen.Accounts)
                                "expenses" -> onNavigate(AppScreen.Expenses)
                                "reports" -> onNavigate(AppScreen.Reports)
                                "images" -> onNavigate(AppScreen.InvoiceImages)
                                "notes" -> onNavigate(AppScreen.Notes)
                                "settings" -> onNavigate(AppScreen.Settings)
                            }
                        }
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        item(key = "bottom_space") {
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ShortcutTile(
    shortcut: HomeShortcutMeta,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(92.dp),
        shape = RoundedCornerShape(10.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderSlate),
        shadowElevation = 0.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(shortcut.bg, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = shortcut.icon,
                    contentDescription = shortcut.title,
                    tint = shortcut.fg,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = shortcut.title,
                color = TextMain,
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
