package com.example.util

import org.json.JSONArray
import org.json.JSONObject

data class InventorySheetRow(
    val qty: String = "",
    val name: String = ""
)

data class InventorySheetData(
    val title: String = "",
    val rows: List<InventorySheetRow> = List(4) { InventorySheetRow() }
) {
    fun normalized(): InventorySheetData {
        val fixed = MutableList(4) { idx ->
            rows.getOrNull(idx)?.let {
                InventorySheetRow(
                    qty = Formatters.toEnDigits(it.qty),
                    name = it.name
                )
            } ?: InventorySheetRow()
        }
        return copy(rows = fixed)
    }

    fun matchesQuery(query: String): Boolean {
        val q = Formatters.toEnDigits(query).trim().lowercase()
        if (q.isEmpty()) return true
        if (title.lowercase().contains(q)) return true
        return rows.any { r ->
            r.name.lowercase().contains(q) || r.qty.lowercase().contains(q)
        }
    }
}

/**
 * Serializes 2-half / 4-row paper inventory sheets inside existing NoteEntity.text
 * with zero Room schema changes and 100% backward compatibility with legacy plain-text notes.
 */
object InventorySheetCodec {
    private const val PREFIX = "SHEET_V1:"

    fun encode(data: InventorySheetData): String {
        val norm = data.normalized()
        val arr = JSONArray()
        norm.rows.forEach { r ->
            arr.put(JSONObject().apply {
                put("q", r.qty)
                put("n", r.name)
            })
        }
        val root = JSONObject().apply {
            put("title", norm.title)
            put("rows", arr)
        }
        return PREFIX + root.toString()
    }

    fun decode(raw: String): InventorySheetData {
        if (raw.startsWith(PREFIX)) {
            return try {
                val json = raw.removePrefix(PREFIX)
                val obj = JSONObject(json)
                val arr = obj.optJSONArray("rows") ?: JSONArray()
                val list = MutableList(4) { idx ->
                    val ro = arr.optJSONObject(idx)
                    if (ro != null) {
                        InventorySheetRow(
                            qty = Formatters.toEnDigits(ro.optString("q", "")),
                            name = ro.optString("n", "")
                        )
                    } else InventorySheetRow()
                }
                InventorySheetData(
                    title = obj.optString("title", ""),
                    rows = list
                )
            } catch (_: Exception) {
                InventorySheetData(
                    title = "ورقة جرد",
                    rows = listOf(InventorySheetRow(qty = "", name = raw), InventorySheetRow(), InventorySheetRow(), InventorySheetRow())
                )
            }
        }
        // Backward compatibility for existing plain-text notes
        return InventorySheetData(
            title = "ملاحظة محفوظة",
            rows = listOf(
                InventorySheetRow(qty = "", name = raw),
                InventorySheetRow(),
                InventorySheetRow(),
                InventorySheetRow()
            )
        )
    }
}
