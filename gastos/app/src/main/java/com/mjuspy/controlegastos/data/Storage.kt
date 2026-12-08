package com.mjuspy.controlegastos.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Codec {

    fun toJson(snapshot: Snapshot): String {
        val array = JSONArray()
        snapshot.entries.forEach { e ->
            array.put(
                JSONObject()
                    .put("id", e.id)
                    .put("kind", e.kind.name)
                    .put("cents", e.cents)
                    .put("cat", e.categoryId)
                    .put("note", e.note)
                    .put("day", e.epochDay)
                    .put("group", e.group)
                    .put("part", e.part)
                    .put("total", e.total),
            )
        }
        val budgets = JSONObject()
        snapshot.budgets.forEach { (id, cents) -> budgets.put(id, cents) }
        return JSONObject().put("version", 1).put("entries", array).put("budgets", budgets).toString()
    }

    fun fromJson(text: String): Snapshot {
        val root = JSONObject(text)
        val array = root.optJSONArray("entries") ?: throw IllegalArgumentException("sem lançamentos")
        val entries = ArrayList<Entry>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val kind = runCatching { Kind.valueOf(o.getString("kind")) }.getOrNull() ?: continue
            val cents = o.optLong("cents", 0L)
            if (cents <= 0L) continue
            entries.add(
                Entry(
                    id = o.optLong("id", 0L),
                    kind = kind,
                    cents = cents,
                    categoryId = o.optString("cat", "outros"),
                    note = o.optString("note", ""),
                    epochDay = o.optLong("day", LocalDate.now().toEpochDay()),
                    group = o.optLong("group", 0L),
                    part = o.optInt("part", 0),
                    total = o.optInt("total", 0),
                ),
            )
        }
        val budgets = HashMap<String, Long>()
        val raw = root.optJSONObject("budgets")
        if (raw != null) {
            val keys = raw.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = raw.optLong(key, 0L)
                if (value > 0L) budgets[key] = value
            }
        }
        return Snapshot(entries, budgets)
    }

    fun toCsv(entries: List<Entry>): String {
        val format = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
        val out = StringBuilder("Data;Tipo;Categoria;Valor;Descrição\n")
        entries.sortedWith(compareBy<Entry> { it.epochDay }.thenBy { it.id }).forEach { e ->
            val note = e.note.replace("\"", "\"\"")
            val value = String.format(Locale.ROOT, "%d,%02d", e.cents / 100, e.cents % 100)
            out.append(e.date.format(format)).append(';')
                .append(if (e.kind == Kind.Expense) "Despesa" else "Receita").append(';')
                .append(Categories.find(e.categoryId).name).append(';')
                .append(value).append(';')
                .append('"').append(note).append('"').append('\n')
        }
        return out.toString()
    }
}

class Storage(private val file: File) {

    fun load(): Snapshot =
        runCatching { Codec.fromJson(file.readText()) }.getOrDefault(Snapshot(emptyList(), emptyMap()))

    fun save(snapshot: Snapshot) {
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(Codec.toJson(snapshot))
        if (!temp.renameTo(file)) {
            file.writeText(Codec.toJson(snapshot))
            temp.delete()
        }
    }
}
