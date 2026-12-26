package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupManager
import com.example.data.InvoiceEntity
import com.example.data.InvoiceLineEntity
import com.example.data.InvoiceTypes
import com.example.data.ItemEntity
import com.example.data.PartyEntity
import com.example.data.PartyTypes
import com.example.data.PayTypes
import com.example.data.PosDatabase
import com.example.data.PosException
import com.example.data.PosRepository
import com.example.util.Formatters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GroceryPosRepositoryTest {

    private lateinit var db: PosDatabase
    private lateinit var repo: PosRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PosRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `arabic digits convert cleanly to english digits`() {
        assertEquals("12345.67", Formatters.toEnDigits("١٢٣٤٥٫٦٧"))
        assertEquals(1234.5, Formatters.parseDouble("١,٢٣٤٫٥"), 0.001)
    }

    @Test
    fun `add item, purchase invoice increases stock, sale invoice deducts stock accurately`() = runTest {
        repo.ensureDefaults()
        val rice = ItemEntity(
            id = "item_rice",
            name = "أرز بسمتي",
            barcode = "628100001",
            baseUnit = "كيس",
            majorUnit = "كرتون",
            majorFactor = 10.0,
            buyPrice = 100.0,
            sellPrice = 130.0,
            qty = 20.0,
            minQty = 5.0
        )
        repo.saveItem(rice, isNew = true)

        // Barcode lookup
        val found = repo.findItemByBarcode("٦٢٨١٠٠٠٠١")
        assertNotNull(found)
        assertEquals("أرز بسمتي", found!!.name)

        // Purchase 2 cartons (= 20 base units) => stock should be 40
        val purchaseInv = InvoiceEntity(
            id = "inv_p1",
            number = "1",
            type = InvoiceTypes.PURCHASE,
            date = "2026-12-26",
            payType = PayTypes.CASH,
            subtotal = 2000.0,
            total = 2000.0,
            paid = 2000.0,
            remaining = 0.0
        )
        val purchaseLine = InvoiceLineEntity(
            id = "pl_1",
            invoiceId = "inv_p1",
            itemId = "item_rice",
            name = "أرز بسمتي",
            qty = 2.0,
            price = 1000.0,
            cost = 100.0,
            total = 2000.0,
            unitLabel = "كرتون",
            factor = 10.0
        )
        repo.saveNewInvoice(purchaseInv, listOf(purchaseLine))
        assertEquals(40.0, db.itemDao().getById("item_rice")!!.qty, 0.001)

        // Sale with duplicate item rows (1 carton=10 + 3 base=3 => total 13 deducted) => stock should be 27
        val saleInv = InvoiceEntity(
            id = "inv_s1",
            number = "1",
            type = InvoiceTypes.SALE,
            date = "2026-12-26",
            payType = PayTypes.CASH,
            subtotal = 1740.0,
            total = 1740.0,
            paid = 1740.0,
            remaining = 0.0
        )
        val saleLines = listOf(
            InvoiceLineEntity(
                id = "sl_1", invoiceId = "inv_s1", itemId = "item_rice", name = "أرز بسمتي",
                qty = 1.0, price = 1300.0, cost = 100.0, total = 1300.0, unitLabel = "كرتون", factor = 10.0
            ),
            InvoiceLineEntity(
                id = "sl_2", invoiceId = "inv_s1", itemId = "item_rice", name = "أرز بسمتي",
                qty = 3.0, price = 130.0, cost = 100.0, total = 390.0, unitLabel = "كيس", factor = 1.0
            ),
            // Inline free line inside sale invoice must NOT touch stock
            InvoiceLineEntity(
                id = "sl_3", invoiceId = "inv_s1", itemId = null, name = "كيس تغليف",
                qty = 1.0, price = 50.0, cost = 0.0, total = 50.0, unitLabel = "حر", factor = 1.0
            )
        )
        repo.saveNewInvoice(saleInv, saleLines)
        assertEquals(27.0, db.itemDao().getById("item_rice")!!.qty, 0.001)

        // Stock movements recorded properly
        val moves = repo.observeMovementsForItem("item_rice").first()
        assertEquals(3, moves.size) // initial + purchase + aggregated sale
    }

    @Test
    fun `free invoice never alters stock and customer partial payment updates balance accurately`() = runTest {
        repo.ensureDefaults()
        repo.saveItem(
            ItemEntity(id = "it1", name = "سكر", qty = 15.0, buyPrice = 50.0, sellPrice = 70.0),
            isNew = true
        )
        repo.saveParty(
            PartyEntity(id = "c1", type = PartyTypes.CUSTOMER, name = "أحمد علي", balance = 100.0),
            isNew = true
        )

        // Free invoice must NOT affect stock
        val freeInv = InvoiceEntity(
            id = "inv_f1", number = "1", type = InvoiceTypes.FREE, date = "2026-12-26",
            payType = PayTypes.PARTIAL, partyId = "c1", partyName = "أحمد علي",
            subtotal = 500.0, total = 500.0, paid = 200.0, remaining = 300.0
        )
        repo.saveNewInvoice(
            freeInv,
            listOf(InvoiceLineEntity(id = "fl1", invoiceId = "inv_f1", itemId = null, name = "خدمة توصيل", qty = 1.0, price = 500.0, total = 500.0))
        )
        assertEquals(15.0, db.itemDao().getById("it1")!!.qty, 0.001)
        assertEquals(400.0, db.partyDao().getById("c1")!!.balance, 0.001)

        // Record customer payment of 150 => balance becomes 250
        repo.recordPayment("c1", 150.0, "دفعة نقدية")
        assertEquals(250.0, db.partyDao().getById("c1")!!.balance, 0.001)
    }

    @Test
    fun `delete invoice reverses stock and balance and duplicate save is rejected`() = runTest {
        repo.ensureDefaults()
        repo.saveItem(ItemEntity(id = "it_tea", name = "شاي", qty = 10.0, buyPrice = 20.0, sellPrice = 30.0), true)
        repo.saveParty(PartyEntity(id = "cust_1", type = PartyTypes.CUSTOMER, name = "سالم", balance = 0.0), true)

        val inv = InvoiceEntity(
            id = "inv_dup", number = "1", type = InvoiceTypes.SALE, date = "2026-12-26",
            payType = PayTypes.CREDIT, partyId = "cust_1", partyName = "سالم",
            subtotal = 120.0, total = 120.0, paid = 0.0, remaining = 120.0
        )
        val line = InvoiceLineEntity(id = "l_dup", invoiceId = "inv_dup", itemId = "it_tea", name = "شاي", qty = 4.0, price = 30.0, total = 120.0)
        repo.saveNewInvoice(inv, listOf(line))
        assertEquals(6.0, db.itemDao().getById("it_tea")!!.qty, 0.001)
        assertEquals(120.0, db.partyDao().getById("cust_1")!!.balance, 0.001)

        // Duplicate ID save must fail
        var dupFailed = false
        try {
            repo.saveNewInvoice(inv, listOf(line))
        } catch (_: PosException) {
            dupFailed = true
        }
        assertTrue(dupFailed)

        // Cannot delete item linked to invoice
        var itemDelFailed = false
        try {
            repo.deleteItemSafely("it_tea")
        } catch (_: PosException) {
            itemDelFailed = true
        }
        assertTrue(itemDelFailed)

        // Deleting invoice reverses stock and balance completely
        repo.deleteInvoice("inv_dup")
        assertEquals(10.0, db.itemDao().getById("it_tea")!!.qty, 0.001)
        assertEquals(0.0, db.partyDao().getById("cust_1")!!.balance, 0.001)
    }

    @Test
    fun `backup export and atomic restore preserve all data and reject corrupted files`() = runTest {
        repo.ensureDefaults()
        repo.saveItem(ItemEntity(id = "bk_it1", name = "حليب", barcode = "111222", qty = 33.0, buyPrice = 10.0, sellPrice = 15.0), true)
        repo.saveParty(PartyEntity(id = "bk_c1", type = PartyTypes.CUSTOMER, name = "خالد", balance = 75.0), true)

        val exported = BackupManager.exportJson(db)
        assertTrue(exported.contains("حليب"))

        // Corrupt JSON must NOT wipe existing database
        var failed = false
        try {
            BackupManager.importJson(db, "{not valid json")
        } catch (_: PosException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(1, db.itemDao().getAll().size)

        // Clear DB and restore cleanly
        db.itemDao().clear()
        db.partyDao().clear()
        assertEquals(0, db.itemDao().getAll().size)

        val restoredCount = BackupManager.importJson(db, exported)
        assertTrue(restoredCount >= 2)
        assertEquals(33.0, db.itemDao().getById("bk_it1")!!.qty, 0.001)
        assertEquals(75.0, db.partyDao().getById("bk_c1")!!.balance, 0.001)
    }

    @Test
    fun `invoice total-first editing derives unit price and guards division by zero`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ui.PosViewModel(app)
        vm.openNewInvoice(InvoiceTypes.SALE)

        val item = ItemEntity(
            id = "calc_item",
            name = "زيت طبخ",
            baseUnit = "حبة",
            buyPrice = 80.0,
            sellPrice = 100.0,
            qty = 20.0
        )
        vm.addStockItemToDraft(item)
        var line = vm.activeDraft.value!!.lines.single()
        assertEquals(1.0, line.qty, 0.001)
        assertEquals(100.0, line.total, 0.001)
        assertEquals(100.0, line.price, 0.001)

        // Change total to 300 with qty 1 => derived unit price = 300
        vm.updateDraftLineTotal(line.id, 300.0)
        line = vm.activeDraft.value!!.lines.single()
        assertEquals(300.0, line.total, 0.001)
        assertEquals(300.0, line.price, 0.001)
        assertEquals(300.0, vm.activeDraft.value!!.total, 0.001)

        // Change qty to 4 keeping total 300 => derived unit price = 75
        vm.updateDraftLineQty(line.id, 4.0)
        line = vm.activeDraft.value!!.lines.single()
        assertEquals(4.0, line.qty, 0.001)
        assertEquals(300.0, line.total, 0.001)
        assertEquals(75.0, line.price, 0.001)

        // Division-by-zero protection: qty = 0 => derived unit price = 0
        vm.updateDraftLineQty(line.id, 0.0)
        line = vm.activeDraft.value!!.lines.single()
        assertEquals(0.0, line.qty, 0.001)
        assertEquals(0.0, line.price, 0.001)
    }

    @Test
    fun `arabic weekday display formats with english date digits`() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, java.util.Calendar.DECEMBER, 26, 10, 0, 0)
        val formatted = Formatters.todayDisplayAr(cal.time)
        assertEquals("السبت 2026-12-26", formatted)
    }

    @Test
    fun `statement running balance tracks opening, debts, and payments accurately`() {
        val party = PartyEntity(
            id = "p_stmt",
            type = PartyTypes.CUSTOMER,
            name = "محمد حسن",
            balance = 250.0
        )
        val txs = listOf(
            com.example.data.TransactionEntity(
                id = "t1", partyId = "p_stmt", partyName = "محمد حسن",
                type = com.example.data.TxTypes.INVOICE, amount = 300.0,
                date = "2026-12-20", note = "فاتورة بيع 1", createdAt = 100L
            ),
            com.example.data.TransactionEntity(
                id = "t2", partyId = "p_stmt", partyName = "محمد حسن",
                type = com.example.data.TxTypes.PAYMENT, amount = -150.0,
                date = "2026-12-22", note = "دفعة نقدية", createdAt = 200L
            )
        )
        // Expected opening = 250 - (300 - 150) = 100
        val (opening, rows) = com.example.util.ReceiptPrintHelper.computeStatementRows(party, txs)
        assertEquals(100.0, opening, 0.001)
        assertEquals(2, rows.size)
        assertEquals(400.0, rows[0].balanceAfter, 0.001)
        assertEquals(250.0, rows[1].balanceAfter, 0.001)
    }

    @Test
    fun `daily net profit equals sales minus cogs minus expenses`() {
        val invoices = listOf(
            InvoiceEntity(id = "s1", number = "1", type = InvoiceTypes.SALE, date = "2026-12-26", total = 1000.0),
            InvoiceEntity(id = "s_old", number = "2", type = InvoiceTypes.SALE, date = "2026-12-25", total = 500.0)
        )
        val lines = listOf(
            InvoiceLineEntity(id = "l1", invoiceId = "s1", itemId = "i1", name = "أرز", qty = 2.0, price = 500.0, factor = 2.0, cost = 150.0, total = 1000.0),
            InvoiceLineEntity(id = "l_old", invoiceId = "s_old", itemId = "i1", name = "أرز", qty = 1.0, price = 500.0, factor = 1.0, cost = 150.0, total = 500.0)
        )
        val expenses = listOf(
            com.example.data.ExpenseEntity(id = "e1", title = "كهرباء", amount = 120.0, date = "2026-12-26"),
            com.example.data.ExpenseEntity(id = "e_old", title = "إيجار", amount = 900.0, date = "2026-12-25")
        )
        // todaySales = 1000, todayCOGS = 2 * 2 * 150 = 600, todayExpenses = 120 => net = 280
        val (sales, exp, net) = com.example.ui.screens.calculateDailyNetProfit(invoices, lines, expenses, "2026-12-26")
        assertEquals(1000.0, sales, 0.001)
        assertEquals(120.0, exp, 0.001)
        assertEquals(280.0, net, 0.001)
    }

    @Test
    fun `inventory sheet codec round-trips 4 rows across 2 halves and keeps legacy notes`() {
        val data = com.example.util.InventorySheetData(
            title = "جرد السبت",
            rows = listOf(
                com.example.util.InventorySheetRow(qty = "١٢", name = "أرز بسمتي"),
                com.example.util.InventorySheetRow(qty = "5", name = "سكر أبيض"),
                com.example.util.InventorySheetRow(qty = "3.5", name = "زيت"),
                com.example.util.InventorySheetRow(qty = "", name = "")
            )
        )
        val encoded = com.example.util.InventorySheetCodec.encode(data)
        val decoded = com.example.util.InventorySheetCodec.decode(encoded)
        assertEquals("جرد السبت", decoded.title)
        assertEquals(4, decoded.rows.size)
        assertEquals("12", decoded.rows[0].qty)
        assertEquals("أرز بسمتي", decoded.rows[0].name)
        assertEquals("3.5", decoded.rows[2].qty)
        assertTrue(decoded.matchesQuery("سكر"))
        assertTrue(decoded.matchesQuery("١٢"))

        // Legacy plain-text note stays readable inside row 0
        val legacy = com.example.util.InventorySheetCodec.decode("شراء حليب من المورد")
        assertEquals(4, legacy.rows.size)
        assertEquals("شراء حليب من المورد", legacy.rows[0].name)
    }

    @Test
    fun `party edit preserves live balance and delete restore works`() = runTest {
        repo.ensureDefaults()
        repo.saveParty(
            PartyEntity(id = "p_edit", type = PartyTypes.CUSTOMER, name = "خالد", phone = "777000111", balance = 200.0),
            isNew = true
        )
        // Edit metadata with stale balance=0 passed in; real balance 200 MUST remain preserved
        repo.saveParty(
            PartyEntity(id = "p_edit", type = PartyTypes.CUSTOMER, name = "خالد محمد", phone = "777999888", address = "الشارع العام", balance = 0.0),
            isNew = false
        )
        val updated = db.partyDao().getById("p_edit")!!
        assertEquals("خالد محمد", updated.name)
        assertEquals("777999888", updated.phone)
        assertEquals(200.0, updated.balance, 0.001)

        // Fresh zero-balance party can be deleted and restored cleanly
        repo.saveParty(
            PartyEntity(id = "p_zero", type = PartyTypes.SUPPLIER, name = "مورد تجريبي", balance = 0.0),
            isNew = true
        )
        val deleted = repo.deletePartySafely("p_zero")
        assertEquals("مورد تجريبي", deleted.name)
        assertEquals(null, db.partyDao().getById("p_zero"))
        repo.restoreParty(deleted)
        assertNotNull(db.partyDao().getById("p_zero"))
    }

    @Test
    fun `expense update, delete, and restore keep cash ledger consistent`() = runTest {
        repo.ensureDefaults()
        repo.addExpense("كهرباء", 100.0, "مرافق", "", "2026-12-26")
        val original = db.expenseDao().getAll().first()

        repo.updateExpense(original.copy(title = "كهرباء ومياه", amount = 250.0))
        val updated = db.expenseDao().getById(original.id)!!
        assertEquals("كهرباء ومياه", updated.title)
        assertEquals(250.0, updated.amount, 0.001)
        val linkedTx = db.transactionDao().getAll().first { it.expenseId == original.id }
        assertEquals(-250.0, linkedTx.amount, 0.001)

        val deleted = repo.deleteExpense(original.id)
        assertNotNull(deleted)
        assertEquals(null, db.expenseDao().getById(original.id))
        assertTrue(db.transactionDao().getAll().none { it.expenseId == original.id })

        repo.restoreExpense(deleted!!)
        assertNotNull(db.expenseDao().getById(original.id))
        assertEquals(-250.0, db.transactionDao().getAll().first { it.expenseId == original.id }.amount, 0.001)
    }

    @Test
    fun `standalone transaction update, delete, and restore adjust party balance atomically`() = runTest {
        repo.ensureDefaults()
        repo.saveParty(
            PartyEntity(id = "p_tx", type = PartyTypes.CUSTOMER, name = "علي", balance = 500.0),
            isNew = true
        )
        repo.recordPayment("p_tx", 150.0, "دفعة أولى", "2026-12-26")
        assertEquals(350.0, db.partyDao().getById("p_tx")!!.balance, 0.001)

        val paymentTx = db.transactionDao().getAll().first { it.partyId == "p_tx" && it.type == com.example.data.TxTypes.PAYMENT }
        // Update payment from 150 to 200 => customer balance becomes 300
        repo.updateTransaction(paymentTx.id, "2026-12-26", "دفعة معدلة", 200.0)
        assertEquals(300.0, db.partyDao().getById("p_tx")!!.balance, 0.001)

        // Delete payment of 200 => balance reverses back to 500
        val deleted = repo.deleteTransactionSafely(paymentTx.id)
        assertEquals(500.0, db.partyDao().getById("p_tx")!!.balance, 0.001)

        // Restore payment of 200 => balance returns to 300
        repo.restoreTransaction(deleted)
        assertEquals(300.0, db.partyDao().getById("p_tx")!!.balance, 0.001)
    }
}

