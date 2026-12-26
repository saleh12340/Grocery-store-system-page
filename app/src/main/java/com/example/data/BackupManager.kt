package com.example.data

import androidx.room.withTransaction
import com.example.util.Formatters
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full-database JSON Backup & Atomic Restore engine.
 * Validates schema and unique primary keys BEFORE wiping any local data,
 * and replaces everything inside a single Room SQLite transaction.
 */
object BackupManager {
    private const val BACKUP_VERSION = 2
    private const val MAX_JSON_CHARS = 50_000_000

    suspend fun exportJson(db: PosDatabase): String {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", Formatters.formatDateTime(System.currentTimeMillis()))

        val data = JSONObject()

        data.put("items", JSONArray().apply {
            db.itemDao().getAll().forEach { it ->
                put(JSONObject().apply {
                    put("id", it.id); put("name", it.name); put("barcode", it.barcode)
                    put("baseUnit", it.baseUnit); put("majorUnit", it.majorUnit)
                    put("majorFactor", it.majorFactor); put("buyPrice", it.buyPrice)
                    put("sellPrice", it.sellPrice); put("qty", it.qty)
                    put("minQty", it.minQty); put("updatedAt", it.updatedAt)
                })
            }
        })

        data.put("stockMovements", JSONArray().apply {
            db.stockMovementDao().getAll().forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("itemId", m.itemId); put("itemName", m.itemName)
                    put("date", m.date); put("type", m.type); put("qtyDelta", m.qtyDelta)
                    put("unitLabel", m.unitLabel); put("balanceAfter", m.balanceAfter)
                    put("invoiceId", m.invoiceId ?: JSONObject.NULL)
                    put("invoiceNumber", m.invoiceNumber ?: JSONObject.NULL)
                    put("note", m.note); put("createdAt", m.createdAt)
                })
            }
        })

        data.put("invoices", JSONArray().apply {
            db.invoiceDao().getAll().forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id); put("number", i.number); put("type", i.type)
                    put("date", i.date); put("payType", i.payType)
                    put("partyId", i.partyId ?: JSONObject.NULL)
                    put("partyName", i.partyName); put("subtotal", i.subtotal)
                    put("discount", i.discount); put("total", i.total)
                    put("paid", i.paid); put("remaining", i.remaining)
                    put("notes", i.notes); put("createdAt", i.createdAt)
                })
            }
        })

        data.put("invoiceLines", JSONArray().apply {
            db.invoiceDao().getAllLines().forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("invoiceId", l.invoiceId)
                    put("itemId", l.itemId ?: JSONObject.NULL)
                    put("name", l.name); put("qty", l.qty); put("price", l.price)
                    put("cost", l.cost); put("total", l.total)
                    put("unitLabel", l.unitLabel); put("factor", l.factor)
                    put("majorUnit", l.majorUnit); put("majorFactor", l.majorFactor)
                    put("baseUnit", l.baseUnit); put("lineOrder", l.lineOrder)
                })
            }
        })

        data.put("parties", JSONArray().apply {
            db.partyDao().getAll().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("type", p.type); put("name", p.name)
                    put("phone", p.phone); put("address", p.address)
                    put("balance", p.balance); put("createdAt", p.createdAt)
                })
            }
        })

        data.put("transactions", JSONArray().apply {
            db.transactionDao().getAll().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("partyId", t.partyId ?: JSONObject.NULL)
                    put("partyType", t.partyType); put("partyName", t.partyName)
                    put("date", t.date); put("type", t.type); put("amount", t.amount)
                    put("cashDirection", t.cashDirection); put("cashAmount", t.cashAmount)
                    put("invoiceId", t.invoiceId ?: JSONObject.NULL)
                    put("expenseId", t.expenseId ?: JSONObject.NULL)
                    put("note", t.note); put("createdAt", t.createdAt)
                })
            }
        })

        data.put("expenses", JSONArray().apply {
            db.expenseDao().getAll().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id); put("title", e.title); put("amount", e.amount)
                    put("category", e.category); put("date", e.date)
                    put("note", e.note); put("createdAt", e.createdAt)
                })
            }
        })

        data.put("notes", JSONArray().apply {
            db.noteDao().getAll().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("text", n.text); put("pinned", n.pinned)
                    put("date", n.date); put("createdAt", n.createdAt)
                })
            }
        })

        data.put("auditLogs", JSONArray().apply {
            db.auditLogDao().getAll().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("action", a.action); put("entityType", a.entityType)
                    put("entityId", a.entityId); put("details", a.details)
                    put("date", a.date); put("createdAt", a.createdAt)
                })
            }
        })

        val s = db.settingsDao().getSettings() ?: SettingsEntity()
        data.put("settings", JSONObject().apply {
            put("key", s.key); put("storeName", s.storeName)
            put("storePhone", s.storePhone); put("storeAddress", s.storeAddress)
            put("currency", s.currency); put("defaultBaseUnit", s.defaultBaseUnit)
            put("paperWidth", s.paperWidth); put("nextSaleNo", s.nextSaleNo)
            put("nextPurchaseNo", s.nextPurchaseNo); put("nextFreeNo", s.nextFreeNo)
            put("menuConfigJson", s.menuConfigJson); put("appLockEnabled", s.appLockEnabled)
            put("pinCode", s.pinCode); put("barcodeAutoAdd", s.barcodeAutoAdd)
            put("allowNegativeStock", s.allowNegativeStock)
            put("printerName", s.printerName); put("printerAddress", s.printerAddress)
            put("footerText", s.footerText)
        })

        root.put("data", data)
        return root.toString(2)
    }

    suspend fun importJson(db: PosDatabase, rawJson: String): Int {
        if (rawJson.length > MAX_JSON_CHARS) throw PosException("حجم ملف النسخة الاحتياطية كبير جداً")
        val root = try {
            JSONObject(rawJson)
        } catch (_: Exception) {
            throw PosException("ملف النسخة الاحتياطية غير صالح (ليس JSON)")
        }
        val data = root.optJSONObject("data") ?: throw PosException("بنية ملف النسخة غير صالحة")

        val items = parseItems(data.optJSONArray("items") ?: throw PosException("قسم الأصناف مفقود"))
        val moves = parseMovements(data.optJSONArray("stockMovements") ?: JSONArray())
        val invoices = parseInvoices(data.optJSONArray("invoices") ?: throw PosException("قسم الفواتير مفقود"))
        val lines = parseLines(data.optJSONArray("invoiceLines") ?: JSONArray())
        val parties = parseParties(data.optJSONArray("parties") ?: throw PosException("قسم العملاء/الموردين مفقود"))
        val txs = parseTransactions(data.optJSONArray("transactions") ?: JSONArray())
        val expenses = parseExpenses(data.optJSONArray("expenses") ?: JSONArray())
        val notes = parseNotes(data.optJSONArray("notes") ?: JSONArray())
        val audits = parseAuditLogs(data.optJSONArray("auditLogs") ?: JSONArray())
        val settingsObj = data.optJSONObject("settings")

        val settings = if (settingsObj != null) {
            SettingsEntity(
                key = "app_settings",
                storeName = settingsObj.optString("storeName", "بقالة الأمانة"),
                storePhone = settingsObj.optString("storePhone", ""),
                storeAddress = settingsObj.optString("storeAddress", ""),
                currency = settingsObj.optString("currency", "ر.ي"),
                defaultBaseUnit = settingsObj.optString("defaultBaseUnit", "حبة"),
                paperWidth = settingsObj.optString("paperWidth", "80mm"),
                nextSaleNo = settingsObj.optInt("nextSaleNo", 1).coerceAtLeast(1),
                nextPurchaseNo = settingsObj.optInt("nextPurchaseNo", 1).coerceAtLeast(1),
                nextFreeNo = settingsObj.optInt("nextFreeNo", 1).coerceAtLeast(1),
                menuConfigJson = settingsObj.optString("menuConfigJson", ""),
                appLockEnabled = settingsObj.optBoolean("appLockEnabled", false),
                pinCode = settingsObj.optString("pinCode", ""),
                barcodeAutoAdd = settingsObj.optBoolean("barcodeAutoAdd", true),
                allowNegativeStock = settingsObj.optBoolean("allowNegativeStock", false),
                printerName = settingsObj.optString("printerName", ""),
                printerAddress = settingsObj.optString("printerAddress", ""),
                footerText = settingsObj.optString("footerText", "شكراً لتعاملكم معنا")
            )
        } else {
            SettingsEntity()
        }

        // Replace everything inside ONE atomic SQLite transaction
        db.withTransaction {
            db.itemDao().clear()
            db.stockMovementDao().clear()
            db.invoiceDao().clearLines()
            db.invoiceDao().clearInvoices()
            db.partyDao().clear()
            db.transactionDao().clear()
            db.expenseDao().clear()
            db.noteDao().clear()
            db.auditLogDao().clear()

            if (items.isNotEmpty()) db.itemDao().upsertAll(items)
            if (moves.isNotEmpty()) db.stockMovementDao().upsertAll(moves)
            if (invoices.isNotEmpty()) db.invoiceDao().upsertInvoices(invoices)
            if (lines.isNotEmpty()) db.invoiceDao().upsertLines(lines)
            if (parties.isNotEmpty()) db.partyDao().upsertAll(parties)
            if (txs.isNotEmpty()) db.transactionDao().upsertAll(txs)
            if (expenses.isNotEmpty()) db.expenseDao().upsertAll(expenses)
            if (notes.isNotEmpty()) db.noteDao().upsertAll(notes)
            if (audits.isNotEmpty()) db.auditLogDao().upsertAll(audits)
            db.settingsDao().upsert(settings)
            db.auditLogDao().upsert(
                AuditLogEntity(
                    id = Formatters.uid(),
                    action = "استعادة نسخة احتياطية",
                    entityType = "backup",
                    entityId = "restore",
                    details = "تم استعادة ${items.size} صنف و ${invoices.size} فاتورة",
                    date = Formatters.todayStr()
                )
            )
        }
        return items.size + invoices.size + parties.size
    }

    private fun checkUnique(seen: MutableSet<String>, id: String, table: String) {
        if (id.isBlank()) throw PosException("معرف فارغ في قسم $table")
        if (!seen.add(id)) throw PosException("معرف مكرر ($id) في قسم $table")
    }

    private fun optNullableString(o: JSONObject, key: String): String? =
        if (!o.has(key) || o.isNull(key)) null else o.optString(key).takeIf { it.isNotBlank() }

    private fun parseItems(arr: JSONArray): List<ItemEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "الأصناف")
            ItemEntity(
                id = id,
                name = o.optString("name"),
                barcode = o.optString("barcode"),
                baseUnit = o.optString("baseUnit", "حبة"),
                majorUnit = o.optString("majorUnit", ""),
                majorFactor = o.optDouble("majorFactor", 1.0).coerceAtLeast(1.0),
                buyPrice = o.optDouble("buyPrice", 0.0),
                sellPrice = o.optDouble("sellPrice", 0.0),
                qty = o.optDouble("qty", 0.0),
                minQty = o.optDouble("minQty", 5.0),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }

    private fun parseMovements(arr: JSONArray): List<StockMovementEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "حركة المخزون")
            StockMovementEntity(
                id = id,
                itemId = o.optString("itemId"),
                itemName = o.optString("itemName"),
                date = o.optString("date"),
                type = o.optString("type"),
                qtyDelta = o.optDouble("qtyDelta", 0.0),
                unitLabel = o.optString("unitLabel"),
                balanceAfter = o.optDouble("balanceAfter", 0.0),
                invoiceId = optNullableString(o, "invoiceId"),
                invoiceNumber = optNullableString(o, "invoiceNumber"),
                note = o.optString("note"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun parseInvoices(arr: JSONArray): List<InvoiceEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "الفواتير")
            InvoiceEntity(
                id = id,
                number = o.optString("number"),
                type = o.optString("type"),
                date = o.optString("date"),
                payType = o.optString("payType", PayTypes.CASH),
                partyId = optNullableString(o, "partyId"),
                partyName = o.optString("partyName"),
                subtotal = o.optDouble("subtotal", 0.0),
                discount = o.optDouble("discount", 0.0),
                total = o.optDouble("total", 0.0),
                paid = o.optDouble("paid", 0.0),
                remaining = o.optDouble("remaining", 0.0),
                notes = o.optString("notes"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun parseLines(arr: JSONArray): List<InvoiceLineEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "أسطر الفواتير")
            InvoiceLineEntity(
                id = id,
                invoiceId = o.optString("invoiceId"),
                itemId = optNullableString(o, "itemId"),
                name = o.optString("name"),
                qty = o.optDouble("qty", 1.0),
                price = o.optDouble("price", 0.0),
                cost = o.optDouble("cost", 0.0),
                total = o.optDouble("total", 0.0),
                unitLabel = o.optString("unitLabel", "حبة"),
                factor = o.optDouble("factor", 1.0).coerceAtLeast(1.0),
                majorUnit = o.optString("majorUnit"),
                majorFactor = o.optDouble("majorFactor", 1.0).coerceAtLeast(1.0),
                baseUnit = o.optString("baseUnit", "حبة"),
                lineOrder = o.optInt("lineOrder", i)
            )
        }
    }

    private fun parseParties(arr: JSONArray): List<PartyEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "العملاء والموردين")
            PartyEntity(
                id = id,
                type = o.optString("type", PartyTypes.CUSTOMER),
                name = o.optString("name"),
                phone = o.optString("phone"),
                address = o.optString("address"),
                balance = o.optDouble("balance", 0.0),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun parseTransactions(arr: JSONArray): List<TransactionEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "الحركات المالية")
            TransactionEntity(
                id = id,
                partyId = optNullableString(o, "partyId"),
                partyType = o.optString("partyType"),
                partyName = o.optString("partyName"),
                date = o.optString("date"),
                type = o.optString("type"),
                amount = o.optDouble("amount", 0.0),
                cashDirection = o.optString("cashDirection"),
                cashAmount = o.optDouble("cashAmount", 0.0),
                invoiceId = optNullableString(o, "invoiceId"),
                expenseId = optNullableString(o, "expenseId"),
                note = o.optString("note"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun parseExpenses(arr: JSONArray): List<ExpenseEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "المصروفات")
            ExpenseEntity(
                id = id,
                title = o.optString("title"),
                amount = o.optDouble("amount", 0.0),
                category = o.optString("category", "عام"),
                date = o.optString("date"),
                note = o.optString("note"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun parseNotes(arr: JSONArray): List<NoteEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "الملاحظات")
            NoteEntity(
                id = id,
                text = o.optString("text"),
                pinned = o.optBoolean("pinned", false),
                date = o.optString("date"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun parseAuditLogs(arr: JSONArray): List<AuditLogEntity> {
        val seen = mutableSetOf<String>()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            checkUnique(seen, id, "سجل التدقيق")
            AuditLogEntity(
                id = id,
                action = o.optString("action"),
                entityType = o.optString("entityType"),
                entityId = o.optString("entityId"),
                details = o.optString("details"),
                date = o.optString("date"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }
}
