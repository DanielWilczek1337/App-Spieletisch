package com.passtimer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Game(val id: Long, val name: String, val checked: Boolean)

/** The game list, saved on the phone so it survives closing the app. */
class GamesViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("games", Context.MODE_PRIVATE)

    private val _games = MutableStateFlow(load())
    val games: StateFlow<List<Game>> = _games.asStateFlow()

    fun add(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val nextId = (_games.value.maxOfOrNull { it.id } ?: 0L) + 1
        save(_games.value + Game(nextId, trimmed, checked = true))
    }

    fun toggle(id: Long) = save(_games.value.map { if (it.id == id) it.copy(checked = !it.checked) else it })

    fun remove(id: Long) = save(_games.value.filterNot { it.id == id })

    fun setAll(checked: Boolean) = save(_games.value.map { it.copy(checked = checked) })

    fun selectedNames(): List<String> = _games.value.filter { it.checked }.map { it.name }

    private fun save(list: List<Game>) {
        _games.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("checked", it.checked))
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }

    private fun load(): List<Game> {
        val raw = prefs.getString("list", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Game(o.getLong("id"), o.getString("name"), o.getBoolean("checked"))
            }
        }.getOrDefault(emptyList())
    }
}
