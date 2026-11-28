package app.pickme.randomizer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("pickme", Context.MODE_PRIVATE)

    fun loadGroups(): List<Group> {
        prefs.getString(KEY_GROUPS, null)?.let { json ->
            return runCatching { parseGroups(JSONArray(json)) }.getOrDefault(emptyList())
        }
        // Übernahme aus Version 1.0 (eine einzige Liste ohne Gruppen)
        val oldItems = runCatching { parseItems(JSONArray(prefs.getString(KEY_V1_ITEMS, "[]"))) }
            .getOrDefault(emptyList())
        if (oldItems.isEmpty()) return emptyList()
        val oldDrawn = runCatching { parseIds(JSONArray(prefs.getString(KEY_V1_DRAWN, "[]"))) }
            .getOrDefault(emptyList())
        val migrated = listOf(
            Group(id = 1, name = "Meine Liste", items = oldItems, drawnIds = oldDrawn, round = prefs.getInt(KEY_V1_ROUND, 1)),
        )
        saveGroups(migrated)
        prefs.edit().remove(KEY_V1_ITEMS).remove(KEY_V1_DRAWN).remove(KEY_V1_ROUND).apply()
        return migrated
    }

    fun saveGroups(groups: List<Group>) {
        val arr = JSONArray()
        groups.forEach { g ->
            arr.put(
                JSONObject()
                    .put("id", g.id)
                    .put("name", g.name)
                    .put("items", JSONArray().apply {
                        g.items.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("weight", it.weight)) }
                    })
                    .put("drawn", JSONArray().apply { g.drawnIds.forEach { put(it) } })
                    .put("round", g.round)
                    .put("spins", g.spins)
                    .put("lastUsed", g.lastUsed),
            )
        }
        prefs.edit().putString(KEY_GROUPS, arr.toString()).apply()
    }

    var mode: DisplayMode
        get() = runCatching { DisplayMode.valueOf(prefs.getString(KEY_MODE, null)!!) }
            .getOrDefault(DisplayMode.WHEEL)
        set(value) = prefs.edit().putString(KEY_MODE, value.name).apply()

    var autoUpdateCheck: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATE, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()

    var animationMs: Int
        get() = prefs.getInt(KEY_ANIMATION_MS, DEFAULT_ANIMATION_MS)
        set(value) = prefs.edit().putInt(KEY_ANIMATION_MS, value).apply()

    private fun parseGroups(arr: JSONArray): List<Group> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Group(
            id = o.getLong("id"),
            name = o.getString("name"),
            items = parseItems(o.optJSONArray("items") ?: JSONArray()),
            drawnIds = parseIds(o.optJSONArray("drawn") ?: JSONArray()),
            round = o.optInt("round", 1),
            spins = o.optInt("spins", 0),
            lastUsed = o.optLong("lastUsed", 0L),
        )
    }

    private fun parseItems(arr: JSONArray): List<Item> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Item(
            id = o.getLong("id"),
            name = o.getString("name"),
            weight = o.optInt("weight", MIN_WEIGHT).coerceIn(MIN_WEIGHT, MAX_WEIGHT),
        )
    }

    private fun parseIds(arr: JSONArray): List<Long> = (0 until arr.length()).map { arr.getLong(it) }

    private companion object {
        const val KEY_GROUPS = "groups"
        const val KEY_MODE = "mode"
        const val KEY_AUTO_UPDATE = "autoUpdateCheck"
        const val KEY_ANIMATION_MS = "animationMs"
        const val KEY_V1_ITEMS = "items"
        const val KEY_V1_DRAWN = "drawn"
        const val KEY_V1_ROUND = "round"
    }
}
