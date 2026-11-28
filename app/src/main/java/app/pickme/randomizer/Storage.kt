package app.pickme.randomizer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("pickme", Context.MODE_PRIVATE)

    fun loadItems(): List<Item> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_ITEMS, "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Item(
                id = o.getLong("id"),
                name = o.getString("name"),
                weight = o.optInt("weight", MIN_WEIGHT).coerceIn(MIN_WEIGHT, MAX_WEIGHT),
            )
        }
    }.getOrDefault(emptyList())

    fun saveItems(items: List<Item>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("weight", it.weight)) }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    fun loadDrawn(): List<Long> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_DRAWN, "[]"))
        (0 until arr.length()).map { arr.getLong(it) }
    }.getOrDefault(emptyList())

    fun saveDrawn(ids: List<Long>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(KEY_DRAWN, arr.toString()).apply()
    }

    var round: Int
        get() = prefs.getInt(KEY_ROUND, 1)
        set(value) = prefs.edit().putInt(KEY_ROUND, value).apply()

    var mode: DisplayMode
        get() = runCatching { DisplayMode.valueOf(prefs.getString(KEY_MODE, null)!!) }
            .getOrDefault(DisplayMode.WHEEL)
        set(value) = prefs.edit().putString(KEY_MODE, value.name).apply()

    private companion object {
        const val KEY_ITEMS = "items"
        const val KEY_DRAWN = "drawn"
        const val KEY_ROUND = "round"
        const val KEY_MODE = "mode"
    }
}
