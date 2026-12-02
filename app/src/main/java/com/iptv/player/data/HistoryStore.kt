package com.iptv.player.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

data class HistItem(val url: String, val name: String, val logo: String?, val group: String)

/** Last watched items, kept in SharedPreferences (no DB migration needed). */
class HistoryStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("history", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<HistItem>> = _items

    private fun load(): List<HistItem> = try {
        val a = JSONArray(sp.getString("list", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            HistItem(o.getString("u"), o.getString("n"), o.optString("l").ifBlank { null }, o.optString("g"))
        }
    } catch (e: Exception) { emptyList() }

    @Synchronized
    fun add(url: String, name: String, logo: String?, group: String) {
        val list = (listOf(HistItem(url, name, logo, group)) + _items.value.filter { it.url != url }).take(40)
        _items.value = list
        save(list)
    }

    @Synchronized
    fun replaceAll(list: List<HistItem>) { val l = list.take(40); _items.value = l; save(l) }

    @Synchronized
    fun clear() { _items.value = emptyList(); save(emptyList()) }

    private fun save(list: List<HistItem>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("u", it.url).put("n", it.name).put("l", it.logo ?: "").put("g", it.group))
        }
        sp.edit().putString("list", a.toString()).apply()
    }
}
