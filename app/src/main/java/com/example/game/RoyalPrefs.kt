package com.example.game

import android.content.Context
import android.content.SharedPreferences
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class MatchHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val modeTitle: String,
    val diceModeLabel: String,
    val playerNames: List<String>,
    val winnerLabel: String,
    val isHotspot: Boolean = false,
) {
    fun formattedDate(): String =
        SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.getDefault()).format(Date(timestampMillis))
}

/**
 * Local SharedPreferences storage for Custom Player Names and Match History.
 */
class RoyalPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val historyListType = Types.newParameterizedType(List::class.java, MatchHistoryEntry::class.java)
    private val historyAdapter = moshi.adapter<List<MatchHistoryEntry>>(historyListType)

    fun loadPlayerNames(): Map<PlayerColor, String> =
        PlayerColor.entries.associateWith { color ->
            val saved = prefs.getString(keyForColor(color), null)?.trim()
            if (!saved.isNullOrBlank()) saved else color.displayName
        }

    fun savePlayerName(color: PlayerColor, name: String) {
        val cleaned = name.trim().take(16).ifBlank { color.displayName }
        prefs.edit().putString(keyForColor(color), cleaned).apply()
    }

    fun savePlayerNames(names: Map<PlayerColor, String>) {
        val editor = prefs.edit()
        names.forEach { (color, name) ->
            val cleaned = name.trim().take(16).ifBlank { color.displayName }
            editor.putString(keyForColor(color), cleaned)
        }
        editor.apply()
    }

    fun loadHotspotPlayerName(): String {
        return prefs.getString(KEY_HOTSPOT_NAME, null)?.trim()?.takeIf { it.isNotBlank() }
            ?: loadPlayerNames()[PlayerColor.RED]
            ?: "Player"
    }

    fun saveHotspotPlayerName(name: String) {
        val cleaned = name.trim().take(16).ifBlank { "Player" }
        prefs.edit().putString(KEY_HOTSPOT_NAME, cleaned).apply()
    }

    fun loadMatchHistory(): List<MatchHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { historyAdapter.fromJson(raw).orEmpty() }
            .getOrDefault(emptyList())
            .sortedByDescending { it.timestampMillis }
    }

    fun addMatchHistoryEntry(entry: MatchHistoryEntry): List<MatchHistoryEntry> {
        val updated = (listOf(entry) + loadMatchHistory()).take(MAX_HISTORY_ITEMS)
        val json = historyAdapter.toJson(updated)
        prefs.edit().putString(KEY_HISTORY, json).apply()
        return updated
    }

    fun clearMatchHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    private fun keyForColor(color: PlayerColor): String = "player_name_${color.name.lowercase()}"

    companion object {
        private const val PREFS_NAME = "royal_ludo_prefs"
        private const val KEY_HISTORY = "match_history_json"
        private const val KEY_HOTSPOT_NAME = "hotspot_player_name"
        private const val MAX_HISTORY_ITEMS = 50
    }
}
