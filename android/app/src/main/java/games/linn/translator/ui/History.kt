package games.linn.translator.ui

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HistoryEntry(val source: String, val target: String, val direction: String, val time: Long)

class History(private val file: File, private val limit: Int = 200) {
    fun load(): List<HistoryEntry> {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        return List(arr.length()) { i ->
            arr.getJSONObject(i).run { HistoryEntry(getString("s"), getString("t"), getString("d"), getLong("ts")) }
        }
    }

    fun save(entries: List<HistoryEntry>) {
        val arr = JSONArray()
        entries.take(limit).forEach {
            arr.put(JSONObject().put("s", it.source).put("t", it.target).put("d", it.direction).put("ts", it.time))
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }
}
