package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object InvoiceTypes {
    const val SALE = "sale"
    const val PURCHASE = "purchase"
    const val FREE = "free"
}

object PayTypes {
    const val CASH = "cash"
    const val CREDIT = "credit"
    const val PARTIAL = "partial"
}

object PartyTypes {
    const val CUSTOMER = "customer"
    const val SUPPLIER = "supplier"
}

object StockMoveTypes {
    const val SALE = "sale"
    const val PURCHASE = "purchase"
    const val ADJUSTMENT = "adjustment"
    const val RETURN = "return"
    const val REVERSAL = "reversal"
    const val INITIAL = "initial"
}

object TxTypes {
    const val INVOICE = "invoice"
    const val PAYMENT = "payment"
    const val CASH_IN = "cash_in"
    const val CASH_OUT = "cash_out"
    const val OPENING = "opening"
}

@Entity(
    tableName = "items",
    indices = [
        Index(value = ["barcode"]),
        Index(value = ["name"])
    ]
)
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val barcode: String = "",
    val baseUnit: String = "حبة",
    val majorUnit: String = "كرتون",
    val majorFactor: Double = 1.0,
    val buyPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val qty: Double = 0.0,
    val minQty: Double = 5.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stock_movements",
    indices = [
        Index(value = ["itemId"]),
        Index(value = ["invoiceId"]),
        Index(value = ["date"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    val itemName: String,
    val date: String,
    val type: String,
    val qtyDelta: Double,
    val unitLabel: String,
    val balanceAfter: Double,
    val invoiceId: String? = null,
    val invoiceNumber: String? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "invoices",
    indices = [
        Index(value = ["date"]),
        Index(value = ["type"]),
        Index(value = ["partyId"])
    ]
)
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val number: String,
    val type: String,
    val date: String,
    val payType: String = PayTypes.CASH,
    val partyId: String? = null,
    val partyName: String = "",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val remaining: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "invoice_lines",
    indices = [
        Index(value = ["invoiceId"]),
        Index(value = ["itemId"])
    ]
)
data class InvoiceLineEntity(
    @PrimaryKey val id: String,
    val invoiceId: String,
    val itemId: String? = null,
    val name: String,
    val qty: Double,
    val price: Double,
    val cost: Double = 0.0,
    val total: Double,
    val unitLabel: String = "حبة",
    val factor: Double = 1.0,
    val majorUnit: String = "",
    val majorFactor: Double = 1.0,
    val baseUnit: String = "حبة",
    val lineOrder: Int = 0
)

@Entity(
    tableName = "parties",
    indices = [
        Index(value = ["type"]),
        Index(value = ["name"])
    ]
)
data class PartyEntity(
    @PrimaryKey val id: String,
    val type: String,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val balance: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["partyId"]),
        Index(value = ["invoiceId"]),
        Index(value = ["expenseId"]),
        Index(value = ["date"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val partyId: String? = null,
    val partyType: String = "",
    val partyName: String = "",
    val date: String,
    val type: String,
    val amount: Double,
    val cashDirection: String = "",
    val cashAmount: Double = 0.0,
    val invoiceId: String? = null,
    val expenseId: String? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "expenses",
    indices = [Index(value = ["date"])]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amount: Double,
    val category: String = "عام",
    val date: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val text: String,
    val pinned: Boolean = false,
    val date: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "invoice_images",
    indices = [Index(value = ["invoiceId"])]
)
data class InvoiceImageEntity(
    @PrimaryKey val id: String,
    val title: String,
    val invoiceId: String? = null,
    val invoiceNumber: String? = null,
    val filePath: String,
    val date: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["date"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val details: String,
    val date: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val key: String = "app_settings",
    val storeName: String = "بقالة الأمانة",
    val storePhone: String = "",
    val storeAddress: String = "",
    val currency: String = "ر.ي",
    val defaultBaseUnit: String = "حبة",
    val paperWidth: String = "80mm",
    val nextSaleNo: Int = 1,
    val nextPurchaseNo: Int = 1,
    val nextFreeNo: Int = 1,
    val menuConfigJson: String = "",
    val appLockEnabled: Boolean = false,
    val pinCode: String = "",
    val barcodeAutoAdd: Boolean = true,
    val allowNegativeStock: Boolean = false,
    val printerName: String = "",
    val printerAddress: String = "",
    val footerText: String = "شكراً لتعاملكم معنا"
)

data class InvoiceWithLines(
    val invoice: InvoiceEntity,
    val lines: List<InvoiceLineEntity>
)

data class MenuShortcutConfig(
    val id: String,
    val visible: Boolean = true
)

object DefaultMenuIds {
    val ALL = listOf(
        "sale",
        "purchase",
        "free",
        "items",
        "invoices",
        "customers",
        "suppliers",
        "accounts",
        "expenses",
        "reports",
        "images",
        "notes",
        "settings"
    )
}
