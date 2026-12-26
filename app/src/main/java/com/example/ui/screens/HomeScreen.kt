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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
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
import com.example.data.ItemEntity
import com.example.data.MenuShortcutConfig
import com.example.data.PartyEntity
import com.example.data.SettingsEntity
import com.example.data.TransactionEntity
import com.example.data.TxTypes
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
import com.example.ui.theme.WarnAmberBorder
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
        HomeShortcutMeta("notes", "الملاحظات", Icons.Filled.NoteAlt, WarnAmber, WarnAmberSoft),
        HomeShortcutMeta("settings", "الإعدادات", Icons.Filled.Settings, TextMain, SoftSlate)
    )

    fun metaFor(id: String): HomeShortcutMeta? = ALL.firstOrNull { it.id == id }
}

/** Calculates daily net profit = todaySales - todayCOGS - todayExpenses accurately. */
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
    invoices: List<InvoiceEntity>,
    invoiceLines: List<InvoiceLineEntity>,
    expenses: List<ExpenseEntity>,
    items: List<ItemEntity>,
    customers: List<PartyEntity>,
    suppliers: List<PartyEntity>,
    transactions: List<TransactionEntity>,
    menuConfig: List<MenuShortcutConfig>,
    onOpenInvoice: (String) -> Unit,
    onOpenLowStockItems: () -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    val today = remember { Formatters.todayStr() }
    val todayDisplay = remember { Formatters.todayDisplayAr() }

    val (todaySales, todayExpenses, todayNetProfit) = remember(invoices, invoiceLines, expenses, today) {
        calculateDailyNetProfit(invoices, invoiceLines, expenses, today)
    }
    val todayPurchases = remember(invoices, today) {
        invoices.filter { it.type == InvoiceTypes.PURCHASE && it.date == today }.sumOf { it.total }
    }
    val customerDebts = remember(customers) {
        customers.sumOf { it.balance.coerceAtLeast(0.0) }
    }
    val supplierDebts = remember(suppliers) {
        suppliers.sumOf { it.balance.coerceAtLeast(0.0) }
    }
    val netCash = remember(transactions) {
        val cashIn = transactions.sumOf { t ->
            if (t.cashDirection == "in") t.cashAmount.coerceAtLeast(0.0)
            else if (t.type == TxTypes.CASH_IN) t.amount.coerceAtLeast(0.0)
            else 0.0
        }
        val cashOut = transactions.sumOf { t ->
            if (t.cashDirection == "out") t.cashAmount.coerceAtLeast(0.0)
            else if (t.type == TxTypes.CASH_OUT) kotlin.math.abs(t.amount.coerceAtMost(0.0))
            else 0.0
        }
        Formatters.round2(cashIn - cashOut)
    }
    val lowStockCount = remember(items) {
        items.count { it.qty <= it.minQty }
    }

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
    val currency = settings.currency.ifBlank { "ر.ي" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1) Compact Store Identity & Date Card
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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(PrimaryBlueSoft, RoundedCornerShape(10.dp))
                            .border(1.dp, PrimaryBlueBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = storeTitle,
                            tint = HeaderBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = storeTitle,
                            color = TextMain,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        NumText(
                            text = todayDisplay,
                            color = TextMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(
                        modifier = Modifier
                            .background(IncomeGreenSoft, RoundedCornerShape(20.dp))
                            .border(0.8.dp, IncomeGreenBorder, RoundedCornerShape(20.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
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

        // 2) Executive KPI Grid (2 columns × 4 compact rows)
        item(key = "kpi_row_1") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiCard(
                    title = "مبيعات اليوم",
                    value = Formatters.fmt(todaySales),
                    subtitle = currency,
                    accent = IncomeGreen,
                    iconBg = IncomeGreenSoft,
                    icon = Icons.Filled.PointOfSale,
                    modifier = Modifier.weight(1f).testTag("kpi_today_sales"),
                    onClick = { onNavigate(AppScreen.Reports) }
                )
                DashboardKpiCard(
                    title = "مشتريات اليوم",
                    value = Formatters.fmt(todayPurchases),
                    subtitle = currency,
                    accent = PrimaryBlue,
                    iconBg = PrimaryBlueSoft,
                    icon = Icons.Filled.ShoppingCart,
                    modifier = Modifier.weight(1f).testTag("kpi_today_purchases"),
                    onClick = { onNavigate(AppScreen.InvoicesList) }
                )
            }
        }

        item(key = "kpi_row_2") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiCard(
                    title = "المصروفات اليوم",
                    value = Formatters.fmt(todayExpenses),
                    subtitle = currency,
                    accent = DebtRed,
                    iconBg = DebtRedSoft,
                    icon = Icons.Filled.MoneyOff,
                    modifier = Modifier.weight(1f).testTag("kpi_today_expenses"),
                    onClick = { onNavigate(AppScreen.Expenses) }
                )
                DashboardKpiCard(
                    title = "صافي ربح اليوم",
                    value = Formatters.fmt(todayNetProfit),
                    subtitle = "بعد التكلفة والمصروف",
                    accent = if (todayNetProfit >= 0) IncomeGreen else DebtRed,
                    iconBg = if (todayNetProfit >= 0) IncomeGreenSoft else DebtRedSoft,
                    icon = Icons.Filled.TrendingUp,
                    modifier = Modifier.weight(1f).testTag("kpi_today_profit"),
                    onClick = { onNavigate(AppScreen.Reports) }
                )
            }
        }

        item(key = "kpi_row_3") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiCard(
                    title = "الديون (لنا / علينا)",
                    value = Formatters.fmt(customerDebts),
                    subtitle = "علينا: ${Formatters.fmt(supplierDebts)}",
                    accent = DebtRed,
                    iconBg = DebtRedSoft,
                    icon = Icons.Filled.Group,
                    modifier = Modifier.weight(1f).testTag("kpi_debts"),
                    onClick = { onNavigate(AppScreen.Customers) }
                )
                DashboardKpiCard(
                    title = "النقدية المتوفرة",
                    value = Formatters.fmt(netCash),
                    subtitle = "صافي الحركة المسجلة",
                    accent = if (netCash >= 0) HeaderBlue else DebtRed,
                    iconBg = if (netCash >= 0) PrimaryBlueSoft else DebtRedSoft,
                    icon = Icons.Filled.AccountBalanceWallet,
                    modifier = Modifier.weight(1f).testTag("kpi_cash"),
                    onClick = { onNavigate(AppScreen.Accounts) }
                )
            }
        }

        item(key = "kpi_row_4") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiCard(
                    title = "عدد الأصناف",
                    value = items.size.toString(),
                    subtitle = "مسجل بالمخزون",
                    accent = HeaderBlue,
                    iconBg = PrimaryBlueSoft,
                    icon = Icons.Filled.Inventory2,
                    modifier = Modifier.weight(1f).testTag("kpi_items_count"),
                    onClick = { onNavigate(AppScreen.Items) }
                )
                DashboardKpiCard(
                    title = "تنبيهات النواقص",
                    value = lowStockCount.toString(),
                    subtitle = if (lowStockCount > 0) "تحتاج إعادة طلب" else "المخزون ممتاز",
                    accent = if (lowStockCount > 0) WarnAmber else IncomeGreen,
                    iconBg = if (lowStockCount > 0) WarnAmberSoft else IncomeGreenSoft,
                    borderOverride = if (lowStockCount > 0) WarnAmberBorder else BorderSlate,
                    icon = Icons.Filled.WarningAmber,
                    modifier = Modifier.weight(1f).testTag("kpi_low_stock"),
                    onClick = {
                        if (lowStockCount > 0) onOpenLowStockItems() else onNavigate(AppScreen.Items)
                    }
                )
            }
        }

        // 3) Quick Shortcuts Header
        item(key = "shortcuts_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "الاختصارات السريعة",
                    color = HeaderBlue,
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp
                )
                Text(
                    text = "تخصيص من الإعدادات",
                    color = TextMuted,
                    fontFamily = AmiriFontFamily,
                    fontSize = 11.5.sp
                )
            }
        }

        // 4) Clean 3-column White Shortcut Grid (compact, balanced, fast)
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
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    iconBg: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    borderOverride: Color = BorderSlate,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, borderOverride),
        shadowElevation = 0.5.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextMuted,
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                NumText(
                    text = value,
                    color = accent,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontFamily = AmiriFontFamily,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
        modifier = modifier.height(78.dp),
        shape = RoundedCornerShape(10.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderSlate),
        shadowElevation = 0.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(shortcut.bg, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = shortcut.icon,
                    contentDescription = shortcut.title,
                    tint = shortcut.fg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = shortcut.title,
                color = TextMain,
                fontFamily = AmiriFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                lineHeight = 13.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
