package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuditLogEntity
import com.example.data.BackupManager
import com.example.data.ExpenseEntity
import com.example.data.InvoiceEntity
import com.example.data.InvoiceImageEntity
import com.example.data.InvoiceLineEntity
import com.example.data.InvoiceTypes
import com.example.data.InvoiceWithLines
import com.example.data.ItemEntity
import com.example.data.MenuShortcutConfig
import com.example.data.NoteEntity
import com.example.data.PartyEntity
import com.example.data.PartyTypes
import com.example.data.PayTypes
import com.example.data.PosDatabase
import com.example.data.PosException
import com.example.data.PosRepository
import com.example.data.SettingsEntity
import com.example.data.StockMovementEntity
import com.example.data.TransactionEntity
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed class AppScreen(val title: String, val navKey: String = "") {
    data object Home : AppScreen("الرئيسية", "home")
    data class InvoiceEditor(val invoiceType: String, val editing: Boolean = false) :
        AppScreen(
            when (invoiceType) {
                InvoiceTypes.SALE -> if (editing) "تعديل فاتورة بيع" else "فاتورة بيع"
                InvoiceTypes.PURCHASE -> if (editing) "تعديل فاتورة شراء" else "فاتورة شراء"
                else -> if (editing) "تعديل فاتورة حرة" else "فاتورة حرة"
            },
            if (invoiceType == InvoiceTypes.SALE) "sale" else if (invoiceType == InvoiceTypes.PURCHASE) "purchase" else ""
        )
    data object Items : AppScreen("الأصناف والمخزون", "items")
    data object InvoicesList : AppScreen("سجل الفواتير")
    data object Customers : AppScreen("العملاء")
    data object Suppliers : AppScreen("الموردون")
    data object Accounts : AppScreen("الحسابات والقبض", "accounts")
    data object Expenses : AppScreen("المصروفات")
    data object Reports : AppScreen("التقارير")
    data object InvoiceImages : AppScreen("صور الفواتير")
    data object Notes : AppScreen("الملاحظات")
    data object Settings : AppScreen("الإعدادات")
}

data class InvoiceLineDraft(
    val id: String = Formatters.uid(),
    val itemId: String? = null,
    val name: String,
    val qty: Double = 1.0,
    val price: Double = 0.0,
    val cost: Double = 0.0,
    val total: Double = 0.0,
    val unitLabel: String = "حبة",
    val factor: Double = 1.0,
    val majorUnit: String = "",
    val majorFactor: Double = 1.0,
    val baseUnit: String = "حبة"
)

data class InvoiceDraft(
    val id: String = Formatters.uid(),
    val isEditing: Boolean = false,
    val number: String = "1",
    val type: String = InvoiceTypes.SALE,
    val date: String = Formatters.todayStr(),
    val payType: String = PayTypes.CASH,
    val partyId: String? = null,
    val partyName: String = "",
    val lines: List<InvoiceLineDraft> = emptyList(),
    val discount: Double = 0.0,
    val paid: Double = 0.0,
    val notes: String = ""
) {
    val subtotal: Double get() = Formatters.round2(lines.sumOf { it.total })
    val total: Double get() = Formatters.round2((subtotal - discount).coerceAtLeast(0.0))
    val remaining: Double get() = Formatters.round2((total - paid).coerceAtLeast(0.0))
}

enum class ToastKind { INFO, SUCCESS, WARN, ERROR }
data class ToastMessage(
    val text: String,
    val kind: ToastKind = ToastKind.INFO,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

class PosViewModel(application: Application) : AndroidViewModel(application) {

    val database: PosDatabase = PosDatabase.getInstance(application)
    val repo: PosRepository = PosRepository(database)

    val items: StateFlow<List<ItemEntity>> =
        repo.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMovements: StateFlow<List<StockMovementEntity>> =
        repo.allMovements.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceEntity>> =
        repo.invoices.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInvoiceLines: StateFlow<List<InvoiceLineEntity>> =
        repo.allInvoiceLines.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<PartyEntity>> =
        repo.customers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<PartyEntity>> =
        repo.suppliers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionEntity>> =
        repo.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> =
        repo.expenses.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> =
        repo.notes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoiceImages: StateFlow<List<InvoiceImageEntity>> =
        repo.invoiceImages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> =
        repo.auditLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<SettingsEntity> =
        repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsEntity())

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _activeDraft = MutableStateFlow<InvoiceDraft?>(null)
    val activeDraft: StateFlow<InvoiceDraft?> = _activeDraft.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _previewInvoice = MutableStateFlow<InvoiceWithLines?>(null)
    val previewInvoice: StateFlow<InvoiceWithLines?> = _previewInvoice.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _toast = MutableSharedFlow<ToastMessage>(extraBufferCapacity = 8)
    val toast: SharedFlow<ToastMessage> = _toast.asSharedFlow()

    private var lockChecked = false
    private var lastBarcode = ""
    private var lastBarcodeTime = 0L

    init {
        viewModelScope.launch {
            repo.ensureDefaults()
            val s = repo.getSettingsOnce()
            if (!lockChecked) {
                lockChecked = true
                if (s.appLockEnabled && s.pinCode.length == 4) {
                    _isLocked.value = true
                }
            }
        }
    }

    fun showToast(
        text: String,
        kind: ToastKind = ToastKind.INFO,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        _toast.tryEmit(ToastMessage(text, kind, actionLabel, onAction))
    }

    fun unlockApp(pin: String): Boolean {
        val current = settings.value
        return if (pin == current.pinCode) {
            _isLocked.value = false
            true
        } else {
            showToast("رمز القفل غير صحيح", ToastKind.ERROR)
            false
        }
    }

    fun lockNow() {
        val s = settings.value
        if (s.appLockEnabled && s.pinCode.length == 4) {
            _isLocked.value = true
        }
    }

    fun navigate(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun goHome() {
        _currentScreen.value = AppScreen.Home
    }

    fun openNewInvoice(type: String) {
        val s = settings.value
        val nextNo = when (type) {
            InvoiceTypes.SALE -> s.nextSaleNo
            InvoiceTypes.PURCHASE -> s.nextPurchaseNo
            else -> s.nextFreeNo
        }
        _activeDraft.value = InvoiceDraft(
            id = Formatters.uid(),
            isEditing = false,
            number = nextNo.toString(),
            type = type,
            date = Formatters.todayStr(),
            payType = PayTypes.CASH
        )
        _currentScreen.value = AppScreen.InvoiceEditor(type, editing = false)
    }

    fun openEditInvoice(invoiceId: String) {
        viewModelScope.launch {
            val pair = repo.getInvoiceWithLines(invoiceId)
            if (pair == null) {
                showToast("الفاتورة غير موجودة", ToastKind.WARN)
                return@launch
            }
            val inv = pair.invoice
            _activeDraft.value = InvoiceDraft(
                id = inv.id,
                isEditing = true,
                number = inv.number,
                type = inv.type,
                date = inv.date,
                payType = inv.payType,
                partyId = inv.partyId,
                partyName = inv.partyName,
                lines = pair.lines.map { l ->
                    InvoiceLineDraft(
                        id = l.id,
                        itemId = l.itemId,
                        name = l.name,
                        qty = l.qty,
                        price = l.price,
                        cost = l.cost,
                        total = l.total,
                        unitLabel = l.unitLabel,
                        factor = l.factor,
                        majorUnit = l.majorUnit,
                        majorFactor = l.majorFactor,
                        baseUnit = l.baseUnit
                    )
                },
                discount = inv.discount,
                paid = inv.paid,
                notes = inv.notes
            )
            _currentScreen.value = AppScreen.InvoiceEditor(inv.type, editing = true)
        }
    }

    fun updateDraft(transform: (InvoiceDraft) -> InvoiceDraft) {
        _activeDraft.update { current -> current?.let(transform) }
    }

    fun setDraftPayType(payType: String) {
        updateDraft { d ->
            val nextPaid = when (payType) {
                PayTypes.CASH -> d.total
                PayTypes.CREDIT -> 0.0
                else -> d.paid.coerceIn(0.0, d.total)
            }
            d.copy(payType = payType, paid = nextPaid)
        }
    }

    fun setDraftDiscount(discount: Double) {
        updateDraft { d ->
            val disc = discount.coerceAtLeast(0.0)
            val newTotal = Formatters.round2((d.subtotal - disc).coerceAtLeast(0.0))
            val nextPaid = if (d.payType == PayTypes.CASH) newTotal else d.paid.coerceAtMost(newTotal)
            d.copy(discount = disc, paid = nextPaid)
        }
    }

    fun addStockItemToDraft(item: ItemEntity) {
        updateDraft { d ->
            val price = if (d.type == InvoiceTypes.PURCHASE) item.buyPrice else item.sellPrice
            val existingIdx = d.lines.indexOfFirst { it.itemId == item.id && it.factor == 1.0 }
            val updatedLines = if (existingIdx >= 0) {
                d.lines.mapIndexed { idx, line ->
                    if (idx == existingIdx) {
                        val nextQty = Formatters.round3(line.qty + 1.0)
                        val unitRate = if (line.price > 0.0) line.price else price
                        val nextTotal = Formatters.round2(unitRate * nextQty)
                        val derivedPrice = if (nextQty > 0.0) Formatters.round2(nextTotal / nextQty) else 0.0
                        line.copy(qty = nextQty, total = nextTotal, price = derivedPrice)
                    } else line
                }
            } else {
                val initialQty = 1.0
                val initialTotal = Formatters.round2(price * initialQty)
                val derivedPrice = Formatters.round2(initialTotal / initialQty)
                d.lines + InvoiceLineDraft(
                    itemId = item.id,
                    name = item.name,
                    qty = initialQty,
                    price = derivedPrice,
                    cost = item.buyPrice,
                    total = initialTotal,
                    unitLabel = item.baseUnit.ifBlank { "حبة" },
                    factor = 1.0,
                    majorUnit = item.majorUnit,
                    majorFactor = item.majorFactor.coerceAtLeast(1.0),
                    baseUnit = item.baseUnit.ifBlank { "حبة" }
                )
            }
            val temp = d.copy(lines = updatedLines)
            val nextPaid = if (d.payType == PayTypes.CASH) temp.total else d.paid
            temp.copy(paid = nextPaid)
        }
        showToast("تمت إضافة: ${item.name}", ToastKind.SUCCESS)
    }

    fun addFreeLineToDraft(name: String, qty: Double, total: Double) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || qty <= 0.0 || !qty.isFinite() || total < 0.0 || !total.isFinite()) {
            showToast("أدخل الوصف والكمية والقيمة الصحيحة", ToastKind.WARN)
            return
        }
        val price = Formatters.round2(total / qty)
        updateDraft { d ->
            val temp = d.copy(
                lines = d.lines + InvoiceLineDraft(
                    itemId = null,
                    name = cleanName,
                    qty = Formatters.round3(qty),
                    price = price,
                    cost = 0.0,
                    total = Formatters.round2(total),
                    unitLabel = "حر",
                    factor = 1.0
                )
            )
            val nextPaid = if (d.payType == PayTypes.CASH) temp.total else d.paid
            temp.copy(paid = nextPaid)
        }
        showToast("تمت إضافة بند حر: $cleanName", ToastKind.SUCCESS)
    }

    fun addByBarcode(rawCode: String) {
        val code = Formatters.toEnDigits(rawCode).trim()
        if (code.isEmpty()) return
        // Debounce accidental repeated barcode scans within 400ms
        val now = System.currentTimeMillis()
        if (code == lastBarcode && now - lastBarcodeTime < 400L) return
        lastBarcode = code
        lastBarcodeTime = now

        viewModelScope.launch {
            val found = repo.findItemByBarcode(code)
            if (found == null) {
                showToast("الباركود غير موجود: $code", ToastKind.WARN)
            } else {
                addStockItemToDraft(found)
            }
        }
    }

    fun updateDraftLineQty(lineId: String, newQty: Double) {
        updateDraft { d ->
            val updatedLines = d.lines.map { l ->
                if (l.id == lineId) {
                    val safeQty = if (newQty.isFinite()) newQty.coerceAtLeast(0.0) else 0.0
                    // Keep total fixed as the primary input and derive unit price = total / qty (no div by zero)
                    val derivedPrice = if (safeQty > 0.0) Formatters.round2(l.total / safeQty) else 0.0
                    l.copy(qty = safeQty, price = derivedPrice)
                } else l
            }
            val temp = d.copy(lines = updatedLines)
            val nextPaid = if (d.payType == PayTypes.CASH) temp.total else d.paid
            temp.copy(paid = nextPaid)
        }
    }

    fun updateDraftLineTotal(lineId: String, newTotal: Double) {
        updateDraft { d ->
            val updatedLines = d.lines.map { l ->
                if (l.id == lineId) {
                    val safeTotal = if (newTotal.isFinite()) Formatters.round2(newTotal.coerceAtLeast(0.0)) else 0.0
                    val derivedPrice = if (l.qty > 0.0) Formatters.round2(safeTotal / l.qty) else 0.0
                    l.copy(total = safeTotal, price = derivedPrice)
                } else l
            }
            val temp = d.copy(lines = updatedLines)
            val nextPaid = if (d.payType == PayTypes.CASH) temp.total else d.paid
            temp.copy(paid = nextPaid)
        }
    }

    fun toggleDraftLineUnit(lineId: String, useMajor: Boolean) {
        updateDraft { d ->
            val updatedLines = d.lines.map { l ->
                if (l.id == lineId && l.majorFactor > 1.0 && l.majorUnit.isNotBlank()) {
                    val basePrice = l.price / l.factor.coerceAtLeast(1.0)
                    if (useMajor) {
                        val nextPrice = Formatters.round2(basePrice * l.majorFactor)
                        l.copy(
                            factor = l.majorFactor,
                            unitLabel = l.majorUnit,
                            price = nextPrice,
                            total = Formatters.round2(l.qty * nextPrice)
                        )
                    } else {
                        val nextPrice = Formatters.round2(basePrice)
                        l.copy(
                            factor = 1.0,
                            unitLabel = l.baseUnit,
                            price = nextPrice,
                            total = Formatters.round2(l.qty * nextPrice)
                        )
                    }
                } else l
            }
            val temp = d.copy(lines = updatedLines)
            val nextPaid = if (d.payType == PayTypes.CASH) temp.total else d.paid
            temp.copy(paid = nextPaid)
        }
    }

    fun removeDraftLine(lineId: String) {
        updateDraft { d ->
            val temp = d.copy(lines = d.lines.filterNot { it.id == lineId })
            val nextPaid = if (d.payType == PayTypes.CASH) temp.total else d.paid.coerceAtMost(temp.total)
            temp.copy(paid = nextPaid)
        }
    }

    fun saveActiveInvoice(andPrint: Boolean) {
        if (_isSaving.value) return
        val draft = _activeDraft.value ?: return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                val invEntity = InvoiceEntity(
                    id = draft.id,
                    number = draft.number,
                    type = draft.type,
                    date = draft.date,
                    payType = draft.payType,
                    partyId = draft.partyId,
                    partyName = draft.partyName,
                    subtotal = draft.subtotal,
                    discount = draft.discount,
                    total = draft.total,
                    paid = draft.paid,
                    remaining = draft.remaining,
                    notes = draft.notes
                )
                val lineEntities = draft.lines.mapIndexed { idx, l ->
                    InvoiceLineEntity(
                        id = l.id,
                        invoiceId = draft.id,
                        itemId = l.itemId,
                        name = l.name,
                        qty = l.qty,
                        price = l.price,
                        cost = l.cost,
                        total = l.total,
                        unitLabel = l.unitLabel,
                        factor = l.factor,
                        majorUnit = l.majorUnit,
                        majorFactor = l.majorFactor,
                        baseUnit = l.baseUnit,
                        lineOrder = idx
                    )
                }
                val saved = if (draft.isEditing) {
                    repo.updateExistingInvoice(invEntity, lineEntities)
                } else {
                    repo.saveNewInvoice(invEntity, lineEntities)
                }
                _activeDraft.value = null
                showToast("تم حفظ الفاتورة وتحديث المخزون والحساب", ToastKind.SUCCESS)
                if (andPrint) {
                    _previewInvoice.value = saved
                }
                _currentScreen.value = AppScreen.Home
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر حفظ الفاتورة", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("حدث خطأ أثناء الحفظ: ${e.message ?: ""}", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun openPrintPreview(invoiceId: String) {
        viewModelScope.launch {
            val pair = repo.getInvoiceWithLines(invoiceId)
            if (pair == null) showToast("الفاتورة غير موجودة", ToastKind.WARN)
            else _previewInvoice.value = pair
        }
    }

    fun closePrintPreview() {
        _previewInvoice.value = null
    }

    fun deleteInvoice(invoiceId: String) {
        viewModelScope.launch {
            try {
                repo.deleteInvoice(invoiceId)
                showToast("تم حذف الفاتورة وعكس آثارها", ToastKind.SUCCESS)
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر حذف الفاتورة", ToastKind.ERROR)
            }
        }
    }

    fun saveItem(item: ItemEntity, isNew: Boolean, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.saveItem(item, isNew)
                showToast(if (isNew) "تمت إضافة الصنف" else "تم تعديل الصنف بنجاح", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر حفظ الصنف", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("حدث خطأ أثناء حفظ الصنف", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun adjustItemStock(itemId: String, newQty: Double, moveType: String, note: String, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.adjustItemStock(itemId, newQty, moveType, note)
                showToast("تم تسجيل تسوية المخزون", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر تسوية المخزون", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("تعذر تسوية المخزون", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            try {
                val deleted = repo.deleteItemSafely(itemId)
                showToast(
                    text = "تم حذف الصنف: ${deleted.name}",
                    kind = ToastKind.INFO,
                    actionLabel = "تراجع",
                    onAction = {
                        viewModelScope.launch {
                            try {
                                repo.restoreItem(deleted)
                                showToast("تمت استعادة الصنف", ToastKind.SUCCESS)
                            } catch (e: Exception) {
                                showToast("تعذرت استعادة الصنف", ToastKind.ERROR)
                            }
                        }
                    }
                )
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر حذف الصنف", ToastKind.ERROR)
            }
        }
    }

    fun saveParty(party: PartyEntity, isNew: Boolean, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.saveParty(party, isNew)
                showToast(if (isNew) "تمت إضافة الحساب بنجاح" else "تم تعديل بيانات الحساب", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر الحفظ", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("تعذر حفظ الحساب", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun recordPayment(partyId: String, amount: Double, note: String, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.recordPayment(partyId, amount, note)
                showToast("تم تسجيل الدفعة وتحديث الرصيد", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر تسجيل الدفعة", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("تعذر تسجيل الدفعة", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun recordDebt(partyId: String, amount: Double, note: String, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.recordDebtAdjustment(partyId, amount, note)
                showToast("تم تسجيل المديونية", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر تسجيل المديونية", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("تعذر تسجيل المديونية", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteParty(partyId: String) {
        viewModelScope.launch {
            try {
                val deleted = repo.deletePartySafely(partyId)
                showToast(
                    text = "تم حذف الحساب: ${deleted.name}",
                    kind = ToastKind.INFO,
                    actionLabel = "تراجع",
                    onAction = {
                        viewModelScope.launch {
                            try {
                                repo.restoreParty(deleted)
                                showToast("تمت استعادة الحساب", ToastKind.SUCCESS)
                            } catch (e: Exception) {
                                showToast("تعذرت استعادة الحساب", ToastKind.ERROR)
                            }
                        }
                    }
                )
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر حذف الحساب", ToastKind.ERROR)
            }
        }
    }

    fun updateTransaction(txId: String, date: String, note: String, absAmount: Double, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.updateTransaction(txId, date, note, absAmount)
                showToast("تم تعديل الحركة المالية", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر تعديل الحركة", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("تعذر تعديل الحركة", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            try {
                val deleted = repo.deleteTransactionSafely(txId)
                showToast(
                    text = "تم حذف الحركة وعكس أثرها",
                    kind = ToastKind.INFO,
                    actionLabel = "تراجع",
                    onAction = {
                        viewModelScope.launch {
                            try {
                                repo.restoreTransaction(deleted)
                                showToast("تمت استعادة الحركة المالية", ToastKind.SUCCESS)
                            } catch (e: Exception) {
                                showToast("تعذرت استعادة الحركة", ToastKind.ERROR)
                            }
                        }
                    }
                )
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر حذف الحركة", ToastKind.ERROR)
            }
        }
    }

    fun addExpense(title: String, amount: Double, category: String, note: String, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.addExpense(title, amount, category, note)
                showToast("تم تسجيل المصروف وخصمه من الصندوق", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر تسجيل المصروف", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("تعذر تسجيل المصروف", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updateExpense(updated: ExpenseEntity, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repo.updateExpense(updated)
                showToast("تم تعديل المصروف بنجاح", ToastKind.SUCCESS)
                onDone()
            } catch (e: PosException) {
                showToast(e.message ?: "تعذر تعديل المصروف", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("تعذر تعديل المصروف", ToastKind.ERROR)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteExpense(id: String) {
        viewModelScope.launch {
            try {
                val deleted = repo.deleteExpense(id)
                if (deleted != null) {
                    showToast(
                        text = "تم حذف المصروف: ${deleted.title}",
                        kind = ToastKind.INFO,
                        actionLabel = "تراجع",
                        onAction = {
                            viewModelScope.launch {
                                try {
                                    repo.restoreExpense(deleted)
                                    showToast("تمت استعادة المصروف", ToastKind.SUCCESS)
                                } catch (e: Exception) {
                                    showToast("تعذرت استعادة المصروف", ToastKind.ERROR)
                                }
                            }
                        }
                    )
                }
            } catch (e: Exception) {
                showToast("تعذر حذف المصروف", ToastKind.ERROR)
            }
        }
    }

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch {
            try {
                repo.saveNote(note)
                showToast("تم حفظ ورقة الجرد", ToastKind.SUCCESS)
            } catch (e: Exception) {
                showToast("تعذر حفظ الورقة", ToastKind.ERROR)
            }
        }
    }

    fun saveNoteSilent(note: NoteEntity) {
        viewModelScope.launch {
            try {
                repo.saveNote(note)
            } catch (_: Exception) {
            }
        }
    }

    fun deleteNote(id: String, displayTitle: String = "ورقة الجرد") {
        viewModelScope.launch {
            try {
                val deleted = repo.deleteNote(id)
                if (deleted != null) {
                    showToast(
                        text = "تم حذف $displayTitle",
                        kind = ToastKind.INFO,
                        actionLabel = "تراجع",
                        onAction = {
                            viewModelScope.launch {
                                try {
                                    repo.restoreNote(deleted)
                                    showToast("تمت استعادة $displayTitle", ToastKind.SUCCESS)
                                } catch (_: Exception) {
                                    showToast("تعذرت الاستعادة", ToastKind.ERROR)
                                }
                            }
                        }
                    )
                }
            } catch (_: Exception) {
                showToast("تعذر حذف الورقة", ToastKind.ERROR)
            }
        }
    }

    fun importInvoiceImageFromPicker(context: Context, uri: Uri, title: String, invoiceId: String?, invoiceNumber: String?, note: String) {
        viewModelScope.launch {
            try {
                val savedPath = withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "invoice_images").apply { mkdirs() }
                    val file = File(dir, "inv_${Formatters.uid()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    } ?: throw PosException("تعذر قراءة الصورة المختارة")
                    file.absolutePath
                }
                repo.saveInvoiceImage(
                    InvoiceImageEntity(
                        id = Formatters.uid(),
                        title = title.trim().ifBlank { "صورة فاتورة" },
                        invoiceId = invoiceId,
                        invoiceNumber = invoiceNumber,
                        filePath = savedPath,
                        date = Formatters.todayStr(),
                        note = note.trim()
                    )
                )
                showToast("تم حفظ صورة الفاتورة", ToastKind.SUCCESS)
            } catch (e: Exception) {
                showToast(e.message ?: "تعذر حفظ الصورة", ToastKind.ERROR)
            }
        }
    }

    fun updateInvoiceImage(img: InvoiceImageEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                repo.updateInvoiceImage(img)
                showToast("تم تعديل بيانات الصورة", ToastKind.SUCCESS)
                onDone()
            } catch (e: Exception) {
                showToast("تعذر تعديل بيانات الصورة", ToastKind.ERROR)
            }
        }
    }

    fun deleteInvoiceImage(img: InvoiceImageEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try { File(img.filePath).delete() } catch (_: Exception) {}
            }
            repo.deleteInvoiceImage(img.id)
            showToast("تم حذف صورة الفاتورة", ToastKind.INFO)
        }
    }

    fun saveSettings(updated: SettingsEntity) {
        viewModelScope.launch {
            repo.saveSettings(updated)
            showToast("تم حفظ الإعدادات", ToastKind.SUCCESS)
        }
    }

    fun getMenuConfig(): List<MenuShortcutConfig> =
        repo.parseMenuConfig(settings.value.menuConfigJson)

    fun saveMenuConfig(list: List<MenuShortcutConfig>) {
        val current = settings.value
        val updated = current.copy(menuConfigJson = repo.serializeMenuConfig(list))
        viewModelScope.launch {
            repo.saveSettings(updated)
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) { BackupManager.exportJson(database) }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw PosException("تعذر فتح ملف التصدير")
                }
                showToast("تم تصدير النسخة الاحتياطية بنجاح", ToastKind.SUCCESS)
            } catch (e: Exception) {
                showToast("فشل التصدير: ${e.message ?: ""}", ToastKind.ERROR)
            }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { ins ->
                        ins.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw PosException("تعذر قراءة الملف")
                }
                val count = withContext(Dispatchers.IO) { BackupManager.importJson(database, json) }
                showToast("تمت استعادة النسخة بنجاح ($count سجل)", ToastKind.SUCCESS)
                _currentScreen.value = AppScreen.Home
            } catch (e: PosException) {
                showToast(e.message ?: "فشل الاستيراد، بياناتك الحالية لم تتغير", ToastKind.ERROR)
            } catch (e: Exception) {
                showToast("فشل الاستيراد، بياناتك الحالية لم تتغير", ToastKind.ERROR)
            }
        }
    }

    fun observeItemMovements(itemId: String) = repo.observeMovementsForItem(itemId)
    fun observePartyTransactions(partyId: String) = repo.observeTransactionsForParty(partyId)
}
