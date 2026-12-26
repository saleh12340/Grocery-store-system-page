package com.example.data

import androidx.room.withTransaction
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class PosException(message: String) : Exception(message)

/**
 * Atomic repository guarding all financial, inventory, party, expense, and settings mutations.
 */
class PosRepository(private val db: PosDatabase) {

    private val itemDao = db.itemDao()
    private val moveDao = db.stockMovementDao()
    private val invoiceDao = db.invoiceDao()
    private val partyDao = db.partyDao()
    private val txDao = db.transactionDao()
    private val expenseDao = db.expenseDao()
    private val noteDao = db.noteDao()
    private val imageDao = db.invoiceImageDao()
    private val auditDao = db.auditLogDao()
    private val settingsDao = db.settingsDao()

    val items: Flow<List<ItemEntity>> = itemDao.observeAll()
    val allMovements: Flow<List<StockMovementEntity>> = moveDao.observeAll()
    val invoices: Flow<List<InvoiceEntity>> = invoiceDao.observeAll()
    val allInvoiceLines: Flow<List<InvoiceLineEntity>> = invoiceDao.observeAllLines()
    val customers: Flow<List<PartyEntity>> = partyDao.observeByType(PartyTypes.CUSTOMER)
    val suppliers: Flow<List<PartyEntity>> = partyDao.observeByType(PartyTypes.SUPPLIER)
    val transactions: Flow<List<TransactionEntity>> = txDao.observeAll()
    val expenses: Flow<List<ExpenseEntity>> = expenseDao.observeAll()
    val notes: Flow<List<NoteEntity>> = noteDao.observeAll()
    val invoiceImages: Flow<List<InvoiceImageEntity>> = imageDao.observeAll()
    val auditLogs: Flow<List<AuditLogEntity>> = auditDao.observeRecent()
    val settings: Flow<SettingsEntity> = settingsDao.observeSettings().map { it ?: SettingsEntity() }

    fun observeMovementsForItem(itemId: String): Flow<List<StockMovementEntity>> =
        moveDao.observeForItem(itemId)

    fun observeTransactionsForParty(partyId: String): Flow<List<TransactionEntity>> =
        txDao.observeForParty(partyId)

    suspend fun getSettingsOnce(): SettingsEntity =
        settingsDao.getSettings() ?: SettingsEntity().also { settingsDao.upsert(it) }

    suspend fun ensureDefaults() {
        if (settingsDao.getSettings() == null) {
            settingsDao.upsert(SettingsEntity())
        }
    }

    suspend fun saveSettings(updated: SettingsEntity) {
        db.withTransaction {
            settingsDao.upsert(updated)
            log("تحديث الإعدادات", "settings", updated.key, "تم حفظ إعدادات النظام")
        }
    }

    suspend fun findItemByBarcode(rawBarcode: String): ItemEntity? {
        val code = Formatters.toEnDigits(rawBarcode).trim()
        if (code.isEmpty()) return null
        return itemDao.getByBarcode(code)
    }

    suspend fun getInvoiceWithLines(invoiceId: String): InvoiceWithLines? {
        val inv = invoiceDao.getById(invoiceId) ?: return null
        val lines = invoiceDao.getLinesForInvoice(invoiceId)
        return InvoiceWithLines(inv, lines)
    }

    // region Items & Inventory
    suspend fun saveItem(item: ItemEntity, isNew: Boolean) {
        val cleanName = item.name.trim()
        if (cleanName.isEmpty()) throw PosException("اسم الصنف مطلوب")
        if (item.majorFactor <= 0.0 || !item.majorFactor.isFinite()) {
            throw PosException("معامل الوحدة الكبرى يجب أن يكون أكبر من صفر")
        }
        if (item.buyPrice < 0.0 || item.sellPrice < 0.0) {
            throw PosException("الأسعار لا يمكن أن تكون سالبة")
        }
        if (item.minQty < 0.0) throw PosException("حد النواقص لا يمكن أن يكون سالباً")
        if (item.qty < 0.0 && !getSettingsOnce().allowNegativeStock) {
            throw PosException("الكمية المتوفرة لا يمكن أن تكون سالبة")
        }

        val cleanBarcode = Formatters.toEnDigits(item.barcode).trim()
        db.withTransaction {
            if (cleanBarcode.isNotEmpty()) {
                val duplicate = itemDao.getByBarcode(cleanBarcode)
                if (duplicate != null && duplicate.id != item.id) {
                    throw PosException("الباركود مستخدم مسبقاً للصنف: ${duplicate.name}")
                }
            }
            val existing = itemDao.getById(item.id)
            val saved = item.copy(
                name = cleanName,
                barcode = cleanBarcode,
                baseUnit = item.baseUnit.trim().ifEmpty { "حبة" },
                majorUnit = item.majorUnit.trim(),
                majorFactor = Formatters.round3(item.majorFactor.coerceAtLeast(1.0)),
                buyPrice = Formatters.round2(item.buyPrice),
                sellPrice = Formatters.round2(item.sellPrice),
                qty = Formatters.round3(item.qty),
                minQty = Formatters.round3(item.minQty),
                updatedAt = System.currentTimeMillis()
            )
            itemDao.upsert(saved)

            if (existing == null && saved.qty != 0.0) {
                moveDao.upsert(
                    StockMovementEntity(
                        id = Formatters.uid(),
                        itemId = saved.id,
                        itemName = saved.name,
                        date = Formatters.todayStr(),
                        type = StockMoveTypes.INITIAL,
                        qtyDelta = saved.qty,
                        unitLabel = saved.baseUnit,
                        balanceAfter = saved.qty,
                        note = "رصيد افتتاحي عند إضافة الصنف"
                    )
                )
            } else if (existing != null && Formatters.round3(existing.qty) != saved.qty) {
                val delta = Formatters.round3(saved.qty - existing.qty)
                moveDao.upsert(
                    StockMovementEntity(
                        id = Formatters.uid(),
                        itemId = saved.id,
                        itemName = saved.name,
                        date = Formatters.todayStr(),
                        type = StockMoveTypes.ADJUSTMENT,
                        qtyDelta = delta,
                        unitLabel = saved.baseUnit,
                        balanceAfter = saved.qty,
                        note = "تسوية يدوية من بطاقة الصنف"
                    )
                )
            }
            log(
                if (isNew) "إضافة صنف" else "تعديل صنف",
                "item",
                saved.id,
                "${saved.name} (الكمية: ${Formatters.fmtQty(saved.qty)} ${saved.baseUnit})"
            )
        }
    }

    suspend fun adjustItemStock(itemId: String, newQty: Double, moveType: String, note: String) {
        if (!newQty.isFinite()) throw PosException("الكمية غير صالحة")
        db.withTransaction {
            val item = itemDao.getById(itemId) ?: throw PosException("الصنف غير موجود")
            val allowNeg = (settingsDao.getSettings() ?: SettingsEntity()).allowNegativeStock
            if (newQty < 0.0 && !allowNeg) throw PosException("لا يمكن أن تصبح الكمية سالبة")
            val rounded = Formatters.round3(newQty)
            val delta = Formatters.round3(rounded - item.qty)
            if (delta == 0.0) throw PosException("لا يوجد تغيير في الكمية")
            itemDao.upsert(item.copy(qty = rounded, updatedAt = System.currentTimeMillis()))
            moveDao.upsert(
                StockMovementEntity(
                    id = Formatters.uid(),
                    itemId = item.id,
                    itemName = item.name,
                    date = Formatters.todayStr(),
                    type = moveType,
                    qtyDelta = delta,
                    unitLabel = item.baseUnit,
                    balanceAfter = rounded,
                    note = note.trim().ifEmpty { "تسوية مخزنية" }
                )
            )
            log("تسوية مخزون", "item", item.id, "${item.name}: ${Formatters.fmtQty(delta)} => ${Formatters.fmtQty(rounded)}")
        }
    }

    suspend fun deleteItemSafely(itemId: String): ItemEntity {
        return db.withTransaction {
            val item = itemDao.getById(itemId) ?: throw PosException("الصنف غير موجود")
            val usedCount = invoiceDao.countLinesUsingItem(itemId)
            if (usedCount > 0) {
                throw PosException("لا يمكن حذف الصنف لأنه مرتبط بـ $usedCount سطر فاتورة محفوظ")
            }
            itemDao.deleteById(itemId)
            log("حذف صنف", "item", itemId, "تم حذف الصنف: ${item.name}")
            item
        }
    }

    suspend fun restoreItem(item: ItemEntity) {
        db.withTransaction {
            itemDao.upsert(item)
            log("استعادة صنف", "item", item.id, "تم التراجع عن حذف الصنف: ${item.name}")
        }
    }
    // endregion

    // region Invoices (Atomic Save / Edit / Delete)
    suspend fun saveNewInvoice(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>): InvoiceWithLines {
        validateInvoiceInput(invoice, lines)
        return db.withTransaction {
            if (invoiceDao.getById(invoice.id) != null) {
                throw PosException("هذه الفاتورة محفوظة مسبقاً")
            }
            val settings = settingsDao.getSettings() ?: SettingsEntity()
            val normalizedLines = lines.mapIndexed { idx, line ->
                line.copy(
                    invoiceId = invoice.id,
                    qty = Formatters.round3(line.qty),
                    price = Formatters.round2(line.price),
                    cost = Formatters.round2(line.cost),
                    total = Formatters.round2(line.total),
                    factor = Formatters.round3(line.factor.coerceAtLeast(1.0)),
                    lineOrder = idx
                )
            }
            val subtotal = Formatters.round2(normalizedLines.sumOf { it.total })
            val discount = Formatters.round2(invoice.discount.coerceAtLeast(0.0))
            val total = Formatters.round2((subtotal - discount).coerceAtLeast(0.0))
            val paid = Formatters.round2(invoice.paid.coerceAtLeast(0.0))
            if (paid > total + 0.001) {
                throw PosException("المبلغ المدفوع أكبر من صافي الفاتورة")
            }
            val remaining = Formatters.round2((total - paid).coerceAtLeast(0.0))
            if (remaining > 0.0 && invoice.partyId.isNullOrBlank() && invoice.type != InvoiceTypes.FREE) {
                throw PosException("يرجى اختيار العميل أو المورد للفاتورة الآجلة أو الجزئية")
            }

            val finalInv = invoice.copy(
                number = Formatters.toEnDigits(invoice.number).trim().ifEmpty { "1" },
                subtotal = subtotal,
                discount = discount,
                total = total,
                paid = paid,
                remaining = remaining,
                createdAt = System.currentTimeMillis()
            )

            applyInvoiceEffects(finalInv, normalizedLines, settings.allowNegativeStock, isReversal = false)

            invoiceDao.upsertInvoice(finalInv)
            invoiceDao.upsertLines(normalizedLines)

            val updatedSettings = when (finalInv.type) {
                InvoiceTypes.SALE -> settings.copy(nextSaleNo = settings.nextSaleNo + 1)
                InvoiceTypes.PURCHASE -> settings.copy(nextPurchaseNo = settings.nextPurchaseNo + 1)
                else -> settings.copy(nextFreeNo = settings.nextFreeNo + 1)
            }
            settingsDao.upsert(updatedSettings)
            log(
                "حفظ فاتورة",
                "invoice",
                finalInv.id,
                "${typeLabel(finalInv.type)} #${finalInv.number} بقيمة ${Formatters.fmt(finalInv.total)}"
            )
            InvoiceWithLines(finalInv, normalizedLines)
        }
    }

    suspend fun updateExistingInvoice(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>): InvoiceWithLines {
        validateInvoiceInput(invoice, lines)
        return db.withTransaction {
            val oldInv = invoiceDao.getById(invoice.id) ?: throw PosException("الفاتورة الأصلية غير موجودة")
            val oldLines = invoiceDao.getLinesForInvoice(invoice.id)
            val settings = settingsDao.getSettings() ?: SettingsEntity()

            // Reverse old stock, party balance, and transactions first
            reverseInvoiceEffects(oldInv, oldLines, allowNegativeStock = true, keepAuditNote = "تعديل فاتورة #${oldInv.number}")
            invoiceDao.deleteLinesForInvoice(oldInv.id)
            txDao.deleteByInvoiceId(oldInv.id)
            moveDao.deleteByInvoiceId(oldInv.id)

            val normalizedLines = lines.mapIndexed { idx, line ->
                line.copy(
                    invoiceId = invoice.id,
                    qty = Formatters.round3(line.qty),
                    price = Formatters.round2(line.price),
                    cost = Formatters.round2(line.cost),
                    total = Formatters.round2(line.total),
                    factor = Formatters.round3(line.factor.coerceAtLeast(1.0)),
                    lineOrder = idx
                )
            }
            val subtotal = Formatters.round2(normalizedLines.sumOf { it.total })
            val discount = Formatters.round2(invoice.discount.coerceAtLeast(0.0))
            val total = Formatters.round2((subtotal - discount).coerceAtLeast(0.0))
            val paid = Formatters.round2(invoice.paid.coerceAtLeast(0.0))
            if (paid > total + 0.001) {
                throw PosException("المبلغ المدفوع أكبر من صافي الفاتورة")
            }
            val remaining = Formatters.round2((total - paid).coerceAtLeast(0.0))
            if (remaining > 0.0 && invoice.partyId.isNullOrBlank() && invoice.type != InvoiceTypes.FREE) {
                throw PosException("يرجى اختيار العميل أو المورد للفاتورة الآجلة")
            }

            val finalInv = invoice.copy(
                number = Formatters.toEnDigits(invoice.number).trim().ifEmpty { oldInv.number },
                subtotal = subtotal,
                discount = discount,
                total = total,
                paid = paid,
                remaining = remaining,
                createdAt = oldInv.createdAt
            )

            applyInvoiceEffects(finalInv, normalizedLines, settings.allowNegativeStock, isReversal = false)
            invoiceDao.upsertInvoice(finalInv)
            invoiceDao.upsertLines(normalizedLines)
            log(
                "تعديل فاتورة",
                "invoice",
                finalInv.id,
                "${typeLabel(finalInv.type)} #${finalInv.number} (الجديد: ${Formatters.fmt(finalInv.total)})"
            )
            InvoiceWithLines(finalInv, normalizedLines)
        }
    }

    suspend fun deleteInvoice(invoiceId: String) {
        db.withTransaction {
            val inv = invoiceDao.getById(invoiceId) ?: throw PosException("الفاتورة غير موجودة")
            val lines = invoiceDao.getLinesForInvoice(invoiceId)
            val allowNeg = (settingsDao.getSettings() ?: SettingsEntity()).allowNegativeStock

            reverseInvoiceEffects(inv, lines, allowNegativeStock = allowNeg, keepAuditNote = "عكس حذف فاتورة #${inv.number}")
            txDao.deleteByInvoiceId(invoiceId)
            invoiceDao.deleteLinesForInvoice(invoiceId)
            invoiceDao.deleteInvoiceById(invoiceId)
            log(
                "حذف فاتورة",
                "invoice",
                invoiceId,
                "تم حذف ${typeLabel(inv.type)} #${inv.number} وعكس المخزون والحساب"
            )
        }
    }

    private fun validateInvoiceInput(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
        if (lines.isEmpty()) throw PosException("لا يمكن حفظ فاتورة فارغة")
        for (line in lines) {
            if (line.name.isBlank()) throw PosException("يوجد صنف بدون اسم في الفاتورة")
            if (!line.qty.isFinite() || line.qty <= 0.0) throw PosException("الكمية يجب أن تكون أكبر من صفر للصنف: ${line.name}")
            if (!line.price.isFinite() || line.price < 0.0) throw PosException("السعر غير صحيح للصنف: ${line.name}")
            if (!line.total.isFinite() || line.total < 0.0) throw PosException("الإجمالي غير صحيح للصنف: ${line.name}")
            if (!line.factor.isFinite() || line.factor <= 0.0) throw PosException("معامل الوحدة غير صحيح للصنف: ${line.name}")
        }
        if (!invoice.discount.isFinite() || invoice.discount < 0.0) throw PosException("الخصم غير صحيح")
        if (!invoice.paid.isFinite() || invoice.paid < 0.0) throw PosException("المدفوع غير صحيح")
    }

    private suspend fun applyInvoiceEffects(
        inv: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        allowNegativeStock: Boolean,
        isReversal: Boolean
    ) {
        if (inv.type == InvoiceTypes.SALE || inv.type == InvoiceTypes.PURCHASE) {
            val deltas = linkedMapOf<String, Double>()
            for (line in lines) {
                val itemId = line.itemId ?: continue
                val baseQty = Formatters.round3(line.qty * line.factor)
                deltas[itemId] = Formatters.round3((deltas[itemId] ?: 0.0) + baseQty)
            }
            for ((itemId, baseDelta) in deltas) {
                val item = itemDao.getById(itemId) ?: throw PosException("أحد أصناف الفاتورة لم يعد موجوداً")
                val signedDelta = if (inv.type == InvoiceTypes.SALE) -baseDelta else baseDelta
                val nextQty = Formatters.round3(item.qty + signedDelta)
                if (inv.type == InvoiceTypes.SALE && nextQty < -0.0001 && !allowNegativeStock) {
                    throw PosException("الكمية غير كافية للصنف: ${item.name} (المتوفر: ${Formatters.fmtQty(item.qty)} ${item.baseUnit})")
                }
                itemDao.upsert(item.copy(qty = nextQty, updatedAt = System.currentTimeMillis()))
                moveDao.upsert(
                    StockMovementEntity(
                        id = Formatters.uid(),
                        itemId = item.id,
                        itemName = item.name,
                        date = inv.date,
                        type = if (isReversal) StockMoveTypes.REVERSAL else if (inv.type == InvoiceTypes.SALE) StockMoveTypes.SALE else StockMoveTypes.PURCHASE,
                        qtyDelta = signedDelta,
                        unitLabel = item.baseUnit,
                        balanceAfter = nextQty,
                        invoiceId = inv.id,
                        invoiceNumber = inv.number,
                        note = "${typeLabel(inv.type)} #${inv.number}"
                    )
                )
            }
        }

        if (!inv.partyId.isNullOrBlank() && inv.remaining > 0.0) {
            val party = partyDao.getById(inv.partyId) ?: throw PosException("العميل أو المورد غير موجود")
            val newBal = Formatters.round2(party.balance + inv.remaining)
            partyDao.upsert(party.copy(balance = newBal))
            txDao.upsert(
                TransactionEntity(
                    id = Formatters.uid(),
                    partyId = party.id,
                    partyType = party.type,
                    partyName = party.name,
                    date = inv.date,
                    type = TxTypes.INVOICE,
                    amount = inv.remaining,
                    invoiceId = inv.id,
                    note = "${typeLabel(inv.type)} #${inv.number}"
                )
            )
        }

        if (inv.paid > 0.0) {
            val isPurchase = inv.type == InvoiceTypes.PURCHASE
            txDao.upsert(
                TransactionEntity(
                    id = Formatters.uid(),
                    partyId = inv.partyId?.takeIf { it.isNotBlank() },
                    partyType = if (isPurchase) PartyTypes.SUPPLIER else PartyTypes.CUSTOMER,
                    partyName = inv.partyName.ifBlank { "نقدي" },
                    date = inv.date,
                    type = if (isPurchase) TxTypes.CASH_OUT else TxTypes.CASH_IN,
                    amount = if (isPurchase) -inv.paid else inv.paid,
                    cashDirection = if (isPurchase) "out" else "in",
                    cashAmount = inv.paid,
                    invoiceId = inv.id,
                    note = "المدفوع نقداً من ${typeLabel(inv.type)} #${inv.number}"
                )
            )
        }
    }

    private suspend fun reverseInvoiceEffects(
        inv: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        allowNegativeStock: Boolean,
        keepAuditNote: String
    ) {
        if (inv.type == InvoiceTypes.SALE || inv.type == InvoiceTypes.PURCHASE) {
            val deltas = linkedMapOf<String, Double>()
            for (line in lines) {
                val itemId = line.itemId ?: continue
                val baseQty = Formatters.round3(line.qty * line.factor)
                deltas[itemId] = Formatters.round3((deltas[itemId] ?: 0.0) + baseQty)
            }
            for ((itemId, baseDelta) in deltas) {
                val item = itemDao.getById(itemId) ?: throw PosException("تعذر عكس المخزون: أحد الأصناف غير موجود")
                val reversal = if (inv.type == InvoiceTypes.SALE) baseDelta else -baseDelta
                val nextQty = Formatters.round3(item.qty + reversal)
                if (nextQty < -0.0001 && !allowNegativeStock) {
                    throw PosException("عكس الفاتورة سيؤدي لمخزون سالب للصنف: ${item.name}")
                }
                itemDao.upsert(item.copy(qty = nextQty, updatedAt = System.currentTimeMillis()))
                moveDao.upsert(
                    StockMovementEntity(
                        id = Formatters.uid(),
                        itemId = item.id,
                        itemName = item.name,
                        date = Formatters.todayStr(),
                        type = StockMoveTypes.REVERSAL,
                        qtyDelta = reversal,
                        unitLabel = item.baseUnit,
                        balanceAfter = nextQty,
                        invoiceId = null,
                        invoiceNumber = inv.number,
                        note = keepAuditNote
                    )
                )
            }
        }
        if (!inv.partyId.isNullOrBlank() && inv.remaining > 0.0) {
            val party = partyDao.getById(inv.partyId)
            if (party != null) {
                partyDao.upsert(party.copy(balance = Formatters.round2(party.balance - inv.remaining)))
            }
        }
    }
    // endregion

    // region Parties & Payments
    suspend fun saveParty(party: PartyEntity, isNew: Boolean) {
        val cleanName = party.name.trim()
        if (cleanName.isEmpty()) throw PosException("الاسم مطلوب")
        db.withTransaction {
            val existing = if (!isNew) partyDao.getById(party.id) else null
            val clean = party.copy(
                name = cleanName,
                phone = Formatters.toEnDigits(party.phone).trim(),
                address = party.address.trim(),
                balance = if (existing != null) existing.balance else Formatters.round2(party.balance)
            )
            partyDao.upsert(clean)
            if (isNew && clean.balance != 0.0) {
                txDao.upsert(
                    TransactionEntity(
                        id = Formatters.uid(),
                        partyId = clean.id,
                        partyType = clean.type,
                        partyName = clean.name,
                        date = Formatters.todayStr(),
                        type = TxTypes.OPENING,
                        amount = clean.balance,
                        note = "رصيد افتتاحي"
                    )
                )
            }
            log(
                if (isNew) "إضافة ${partyLabel(clean.type)}" else "تعديل ${partyLabel(clean.type)}",
                "party",
                clean.id,
                clean.name
            )
        }
    }

    suspend fun recordPayment(
        partyId: String,
        amount: Double,
        note: String,
        date: String = Formatters.todayStr()
    ) {
        if (!amount.isFinite() || amount <= 0.0) throw PosException("أدخل مبلغاً صحيحاً أكبر من صفر")
        val rounded = Formatters.round2(amount)
        db.withTransaction {
            val party = partyDao.getById(partyId) ?: throw PosException("الحساب غير موجود")
            val nextBal = Formatters.round2(party.balance - rounded)
            partyDao.upsert(party.copy(balance = nextBal))
            val isSupplier = party.type == PartyTypes.SUPPLIER
            val cleanNote = note.trim().ifEmpty {
                if (isSupplier) "سند صرف للمورد" else "سند قبض من العميل"
            }
            txDao.upsert(
                TransactionEntity(
                    id = Formatters.uid(),
                    partyId = party.id,
                    partyType = party.type,
                    partyName = party.name,
                    date = date,
                    type = TxTypes.PAYMENT,
                    amount = -rounded,
                    cashDirection = if (isSupplier) "out" else "in",
                    cashAmount = rounded,
                    note = cleanNote
                )
            )
            log(
                if (isSupplier) "سند صرف" else "سند قبض",
                "party",
                party.id,
                "${party.name}: ${Formatters.fmt(rounded)}"
            )
        }
    }

    suspend fun recordDebtAdjustment(
        partyId: String,
        amount: Double,
        note: String,
        date: String = Formatters.todayStr()
    ) {
        if (!amount.isFinite() || amount <= 0.0) throw PosException("أدخل مبلغاً صحيحاً أكبر من صفر")
        val rounded = Formatters.round2(amount)
        db.withTransaction {
            val party = partyDao.getById(partyId) ?: throw PosException("الحساب غير موجود")
            val nextBal = Formatters.round2(party.balance + rounded)
            partyDao.upsert(party.copy(balance = nextBal))
            txDao.upsert(
                TransactionEntity(
                    id = Formatters.uid(),
                    partyId = party.id,
                    partyType = party.type,
                    partyName = party.name,
                    date = date,
                    type = TxTypes.INVOICE,
                    amount = rounded,
                    note = note.trim().ifEmpty { "قيد مديونية" }
                )
            )
            log("قيد مديونية", "party", party.id, "${party.name}: +${Formatters.fmt(rounded)}")
        }
    }

    suspend fun deletePartySafely(partyId: String): PartyEntity {
        return db.withTransaction {
            val party = partyDao.getById(partyId) ?: throw PosException("الحساب غير موجود")
            if (kotlin.math.abs(party.balance) > 0.01) {
                throw PosException("لا يمكن حذف حساب برصيد غير صفري (${Formatters.fmt(party.balance)})")
            }
            if (invoiceDao.countInvoicesForParty(partyId) > 0 || txDao.countForParty(partyId) > 0) {
                throw PosException("لا يمكن حذف الحساب لوجود فواتير أو حركات مالية مرتبطة به")
            }
            partyDao.deleteById(partyId)
            log("حذف حساب", "party", partyId, party.name)
            party
        }
    }

    suspend fun restoreParty(party: PartyEntity) {
        db.withTransaction {
            partyDao.upsert(party)
            log("استعادة حساب", "party", party.id, party.name)
        }
    }

    suspend fun updateTransaction(txId: String, newDate: String, newNote: String, newAbsAmount: Double) {
        if (!newAbsAmount.isFinite() || newAbsAmount <= 0.0) throw PosException("أدخل مبلغاً صحيحاً أكبر من صفر")
        db.withTransaction {
            val old = txDao.getById(txId) ?: throw PosException("الحركة غير موجودة")
            if (!old.invoiceId.isNullOrBlank()) {
                throw PosException("هذه الحركة مرتبطة بفاتورة؛ عدّل الفاتورة نفسها من سجل الفواتير")
            }
            if (!old.expenseId.isNullOrBlank()) {
                throw PosException("هذه الحركة مرتبطة بمصروف؛ عدّل المصروف من شاشة المصروفات")
            }
            val signedNew = if (old.amount < 0) -Formatters.round2(newAbsAmount) else Formatters.round2(newAbsAmount)
            val delta = Formatters.round2(signedNew - old.amount)
            val cleanDate = Formatters.toEnDigits(newDate).trim().ifEmpty { old.date }
            val cleanNote = newNote.trim().ifEmpty { old.note }
            if (!old.partyId.isNullOrBlank() && delta != 0.0) {
                val party = partyDao.getById(old.partyId) ?: throw PosException("الحساب المرتبط غير موجود")
                partyDao.upsert(party.copy(balance = Formatters.round2(party.balance + delta)))
            }
            txDao.upsert(
                old.copy(
                    date = cleanDate,
                    note = cleanNote,
                    amount = signedNew,
                    cashAmount = if (old.cashDirection.isNotBlank()) Formatters.round2(newAbsAmount) else old.cashAmount
                )
            )
            log("تعديل حركة مالية", "transaction", txId, "${old.partyName}: ${Formatters.fmt(signedNew)}")
        }
    }

    suspend fun deleteTransactionSafely(txId: String): TransactionEntity {
        return db.withTransaction {
            val old = txDao.getById(txId) ?: throw PosException("الحركة غير موجودة")
            if (!old.invoiceId.isNullOrBlank()) {
                throw PosException("لا يمكن حذف حركة فاتورة مباشرة؛ احذف الفاتورة من سجل الفواتير")
            }
            if (!old.expenseId.isNullOrBlank()) {
                throw PosException("لا يمكن حذف حركة مصروف مباشرة؛ احذف المصروف من شاشة المصروفات")
            }
            if (!old.partyId.isNullOrBlank()) {
                val party = partyDao.getById(old.partyId)
                if (party != null) {
                    partyDao.upsert(party.copy(balance = Formatters.round2(party.balance - old.amount)))
                }
            }
            txDao.deleteById(txId)
            log("حذف حركة مالية", "transaction", txId, "${old.partyName}: ${old.note}")
            old
        }
    }

    suspend fun restoreTransaction(tx: TransactionEntity) {
        db.withTransaction {
            if (!tx.partyId.isNullOrBlank()) {
                val party = partyDao.getById(tx.partyId)
                if (party != null) {
                    partyDao.upsert(party.copy(balance = Formatters.round2(party.balance + tx.amount)))
                }
            }
            txDao.upsert(tx)
            log("استعادة حركة مالية", "transaction", tx.id, "${tx.partyName}: ${tx.note}")
        }
    }
    // endregion

    // region Expenses, Notes, Invoice Images
    suspend fun addExpense(
        title: String,
        amount: Double,
        category: String = "عام",
        note: String = "",
        date: String = Formatters.todayStr()
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) throw PosException("أدخل بيان المصروف")
        if (!amount.isFinite() || amount <= 0.0) throw PosException("أدخل مبلغاً صحيحاً أكبر من صفر")
        val rounded = Formatters.round2(amount)
        db.withTransaction {
            val id = Formatters.uid()
            expenseDao.upsert(
                ExpenseEntity(
                    id = id,
                    title = cleanTitle,
                    amount = rounded,
                    category = category.trim().ifEmpty { "عام" },
                    date = date,
                    note = note.trim()
                )
            )
            txDao.upsert(
                TransactionEntity(
                    id = Formatters.uid(),
                    partyId = null,
                    partyType = "cash",
                    partyName = "مصروفات",
                    date = date,
                    type = TxTypes.CASH_OUT,
                    amount = -rounded,
                    cashDirection = "out",
                    cashAmount = rounded,
                    expenseId = id,
                    note = "مصروف: $cleanTitle"
                )
            )
            log("تسجيل مصروف", "expense", id, "$cleanTitle (${Formatters.fmt(rounded)})")
        }
    }

    suspend fun updateExpense(updated: ExpenseEntity) {
        val cleanTitle = updated.title.trim()
        if (cleanTitle.isEmpty()) throw PosException("أدخل بيان المصروف")
        if (!updated.amount.isFinite() || updated.amount <= 0.0) throw PosException("أدخل مبلغاً صحيحاً أكبر من صفر")
        val rounded = Formatters.round2(updated.amount)
        val cleanDate = Formatters.toEnDigits(updated.date).trim().ifEmpty { Formatters.todayStr() }
        val cleanCat = updated.category.trim().ifEmpty { "عام" }
        db.withTransaction {
            val old = expenseDao.getById(updated.id) ?: throw PosException("المصروف غير موجود")
            expenseDao.upsert(
                old.copy(
                    title = cleanTitle,
                    amount = rounded,
                    category = cleanCat,
                    date = cleanDate,
                    note = updated.note.trim()
                )
            )
            txDao.deleteByExpenseId(old.id)
            txDao.upsert(
                TransactionEntity(
                    id = Formatters.uid(),
                    partyId = null,
                    partyType = "cash",
                    partyName = "مصروفات",
                    date = cleanDate,
                    type = TxTypes.CASH_OUT,
                    amount = -rounded,
                    cashDirection = "out",
                    cashAmount = rounded,
                    expenseId = old.id,
                    note = "مصروف: $cleanTitle"
                )
            )
            log("تعديل مصروف", "expense", old.id, "$cleanTitle (${Formatters.fmt(rounded)})")
        }
    }

    suspend fun deleteExpense(expenseId: String): ExpenseEntity? {
        return db.withTransaction {
            val exp = expenseDao.getById(expenseId) ?: return@withTransaction null
            txDao.deleteByExpenseId(expenseId)
            expenseDao.deleteById(expenseId)
            log("حذف مصروف", "expense", expenseId, "${exp.title} (${Formatters.fmt(exp.amount)})")
            exp
        }
    }

    suspend fun restoreExpense(exp: ExpenseEntity) {
        db.withTransaction {
            expenseDao.upsert(exp)
            txDao.deleteByExpenseId(exp.id)
            txDao.upsert(
                TransactionEntity(
                    id = Formatters.uid(),
                    partyId = null,
                    partyType = "cash",
                    partyName = "مصروفات",
                    date = exp.date,
                    type = TxTypes.CASH_OUT,
                    amount = -exp.amount,
                    cashDirection = "out",
                    cashAmount = exp.amount,
                    expenseId = exp.id,
                    note = "مصروف: ${exp.title}"
                )
            )
            log("استعادة مصروف", "expense", exp.id, "${exp.title} (${Formatters.fmt(exp.amount)})")
        }
    }

    suspend fun saveNote(note: NoteEntity) {
        noteDao.upsert(note)
    }

    suspend fun deleteNote(id: String): NoteEntity? {
        return db.withTransaction {
            val existing = noteDao.getById(id) ?: return@withTransaction null
            noteDao.deleteById(id)
            existing
        }
    }

    suspend fun restoreNote(note: NoteEntity) {
        noteDao.upsert(note)
    }

    suspend fun saveInvoiceImage(img: InvoiceImageEntity) {
        imageDao.upsert(img)
        log("حفظ صورة فاتورة", "image", img.id, img.title)
    }

    suspend fun updateInvoiceImage(img: InvoiceImageEntity) {
        imageDao.upsert(img.copy(title = img.title.trim().ifBlank { "صورة فاتورة" }, note = img.note.trim()))
        log("تعديل صورة فاتورة", "image", img.id, img.title)
    }

    suspend fun deleteInvoiceImage(id: String) {
        imageDao.deleteById(id)
        log("حذف صورة فاتورة", "image", id, id)
    }
    // endregion

    // region Menu Config Serialization
    fun parseMenuConfig(json: String): List<MenuShortcutConfig> {
        val list = mutableListOf<MenuShortcutConfig>()
        if (json.isNotBlank()) {
            try {
                val arr = JSONArray(json)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    if (id.isNotEmpty() && id in DefaultMenuIds.ALL && list.none { it.id == id }) {
                        list.add(MenuShortcutConfig(id, obj.optBoolean("visible", true)))
                    }
                }
            } catch (_: Exception) {
                // fallback to default order
            }
        }
        for (id in DefaultMenuIds.ALL) {
            if (list.none { it.id == id }) {
                list.add(MenuShortcutConfig(id, true))
            }
        }
        return list
    }

    fun serializeMenuConfig(list: List<MenuShortcutConfig>): String {
        val arr = JSONArray()
        for (item in list) {
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("visible", item.visible)
            })
        }
        return arr.toString()
    }
    // endregion

    private suspend fun log(action: String, entityType: String, entityId: String, details: String) {
        auditDao.upsert(
            AuditLogEntity(
                id = Formatters.uid(),
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details,
                date = Formatters.todayStr()
            )
        )
    }

    private fun typeLabel(type: String): String = when (type) {
        InvoiceTypes.SALE -> "فاتورة بيع"
        InvoiceTypes.PURCHASE -> "فاتورة شراء"
        else -> "فاتورة حرة"
    }

    private fun partyLabel(type: String): String =
        if (type == PartyTypes.SUPPLIER) "مورد" else "عميل"
}
