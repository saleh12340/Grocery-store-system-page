package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.example.data.InvoiceEntity
import com.example.data.InvoiceTypes
import com.example.data.ItemEntity
import com.example.data.MenuShortcutConfig
import com.example.data.PartyEntity
import com.example.ui.AppScreen
import com.example.ui.components.NumText
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DebtRed
import com.example.ui.theme.DebtRedBorder
import com.example.ui.theme.DebtRedSoft
import com.example.ui.theme.HeaderBlue
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBorder
import com.example.ui.theme.IncomeGreenSoft
import com.example.ui.theme.IndigoFree
import com.example.ui.theme.IndigoFreeBorder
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
    val bg: Color,
    val border: Color
)

object HomeShortcutCatalog {
    val ALL: List<HomeShortcutMeta> = listOf(
        HomeShortcutMeta("sale", "فاتورة بيع", Icons.Filled.PointOfSale, IncomeGreen, IncomeGreenSoft, IncomeGreenBorder),
        HomeShortcutMeta("purchase", "فاتورة شراء", Icons.Filled.ShoppingCart, PrimaryBlue, PrimaryBlueSoft, PrimaryBlueBorder),
        HomeShortcutMeta("free", "فاتورة حرة", Icons.Filled.Description, IndigoFree, IndigoFreeSoft, IndigoFreeBorder),
        HomeShortcutMeta("items", "الأصناف والمخزون", Icons.Filled.Inventory2, HeaderBlue, PrimaryBlueSoft, PrimaryBlueBorder),
        HomeShortcutMeta("invoices", "سجل الفواتير", Icons.Filled.ReceiptLong, TextMain, SoftSlate, BorderSlate),
        HomeShortcutMeta("customers", "العملاء", Icons.Filled.Group, IncomeGreen, IncomeGreenSoft, IncomeGreenBorder),
        HomeShortcutMeta("suppliers", "الموردون", Icons.Filled.LocalShipping, DebtRed, DebtRedSoft, DebtRedBorder),
        HomeShortcutMeta("accounts", "الحسابات والقبض", Icons.Filled.AccountBalanceWallet, WarnAmber, WarnAmberSoft, WarnAmberBorder),
        HomeShortcutMeta("expenses", "المصروفات", Icons.Filled.MoneyOff, DebtRed, DebtRedSoft, DebtRedBorder),
        HomeShortcutMeta("reports", "التقارير", Icons.Filled.Assessment, HeaderBlue, PrimaryBlueSoft, PrimaryBlueBorder),
        HomeShortcutMeta("images", "صور الفواتير", Icons.Filled.PhotoLibrary, IndigoFree, IndigoFreeSoft, IndigoFreeBorder),
        HomeShortcutMeta("notes", "الملاحظات", Icons.Filled.NoteAlt, WarnAmber, WarnAmberSoft, WarnAmberBorder),
        HomeShortcutMeta("settings", "الإعدادات", Icons.Filled.Settings, TextMain, SoftSlate, BorderSlate)
    )

    fun metaFor(id: String): HomeShortcutMeta? = ALL.firstOrNull { it.id == id }
}

@Composable
fun HomeScreen(
    invoices: List<InvoiceEntity>,
    items: List<ItemEntity>,
    customers: List<PartyEntity>,
    menuConfig: List<MenuShortcutConfig>,
    onOpenInvoice: (String) -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    val today = remember { Formatters.todayStr() }
    val todaySales = remember(invoices, today) {
        invoices.filter { it.type == InvoiceTypes.SALE && it.date == today }.sumOf { it.total }
    }
    val totalDebts = remember(customers) {
        customers.sumOf { it.balance.coerceAtLeast(0.0) }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        // Compact mini-stats bar matching the ruled ledger style
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite, RoundedCornerShape(6.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(6.dp))
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniStatCell(
                label = "مبيعات اليوم",
                value = Formatters.fmt(todaySales),
                valueColor = IncomeGreen,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigate(AppScreen.Reports) }
            )
            Spacer(
                modifier = Modifier
                    .size(width = 1.dp, height = 30.dp)
                    .background(BorderSlate)
            )
            MiniStatCell(
                label = "ديون العملاء",
                value = Formatters.fmt(totalDebts),
                valueColor = DebtRed,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigate(AppScreen.Customers) }
            )
            Spacer(
                modifier = Modifier
                    .size(width = 1.dp, height = 30.dp)
                    .background(BorderSlate)
            )
            MiniStatCell(
                label = "النواقص",
                value = lowStockCount.toString(),
                valueColor = if (lowStockCount > 0) WarnAmber else TextMain,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigate(AppScreen.Items) }
            )
        }

        Spacer(Modifier.height(10.dp))

        // Compact direct shortcuts grid (3 columns, crisp & fast)
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visibleShortcuts, key = { it.id }) { shortcut ->
                Surface(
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
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .testTag("home_shortcut_${shortcut.id}"),
                    shape = RoundedCornerShape(8.dp),
                    color = shortcut.bg,
                    border = BorderStroke(1.dp, shortcut.border),
                    tonalElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = shortcut.icon,
                            contentDescription = shortcut.title,
                            tint = shortcut.fg,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = shortcut.title,
                            color = shortcut.fg,
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            lineHeight = 15.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 11.sp,
            fontFamily = AmiriFontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        NumText(
            text = value,
            color = valueColor,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
