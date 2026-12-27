package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject

/** A table under an answer. Every cell is ready to be shown. */
class TableCard(val columns: List<String>, val rows: List<List<String>>, val from: String, /** How wide each column is, in parts. */ val widths: List<Float> = columns.mapIndexed { i, _ -> if (i == 0) 2f else 1f }) {
    fun toJson(): JSONObject = JSONObject().put("columns", JSONArray(columns)).put("rows", JSONArray().apply { rows.forEach { put(JSONArray(it)) } }).put("from", from).put("widths", JSONArray(widths.map { it.toDouble() }))

    companion object {
        private fun JSONArray.strings() = (0 until length()).map { getString(it) }
        fun fromJson(o: JSONObject): TableCard {
            val columns = o.getJSONArray("columns").strings()
            val rows = o.getJSONArray("rows").let { a -> (0 until a.length()).map { a.getJSONArray(it).strings() } }
            val widths = o.getJSONArray("widths").let { a -> (0 until a.length()).map { a.getDouble(it).toFloat() } }
            return TableCard(columns, rows, o.optString("from"), widths)
        }
    }
}
