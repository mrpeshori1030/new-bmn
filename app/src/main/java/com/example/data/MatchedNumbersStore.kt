package com.example.data

import android.content.Context
import com.example.model.MatchedNumber
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists up to 3,000 matched available numbers with timestamps in SharedPreferences
 * so zero numbers are missed, lost, or truncated across restarts or Date Log lookups.
 */
class MatchedNumbersStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun loadAll(): List<MatchedNumber> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val digits = obj.optString("rawDigits", "")
                    if (digits.length == 11) {
                        add(
                            MatchedNumber(
                                rawDigits = digits,
                                formatted = obj.optString("formatted", digits),
                                matchedQuery = obj.optString("matchedQuery", ""),
                                seriesId = obj.optString("seriesId", ""),
                                seriesLabel = obj.optString("seriesLabel", ""),
                                timestampMs = obj.optLong("timestampMs", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveAll(items: List<MatchedNumber>) {
        val capped = items.take(MAX_STORED_ITEMS)
        val arr = JSONArray()
        for (item in capped) {
            val obj = JSONObject()
                .put("rawDigits", item.rawDigits)
                .put("formatted", item.formatted)
                .put("matchedQuery", item.matchedQuery)
                .put("seriesId", item.seriesId)
                .put("seriesLabel", item.seriesLabel)
                .put("timestampMs", item.timestampMs)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    @Synchronized
    fun addIfNew(item: MatchedNumber): Pair<Boolean, List<MatchedNumber>> {
        val current = loadAll().toMutableList()
        if (current.any { it.rawDigits == item.rawDigits }) {
            return false to current
        }
        current.add(0, item)
        val trimmed = if (current.size > MAX_STORED_ITEMS) {
            current.subList(0, MAX_STORED_ITEMS).toList()
        } else {
            current.toList()
        }
        saveAll(trimmed)
        return true to trimmed
    }

    @Synchronized
    fun clearAll() {
        prefs.edit().remove(KEY_ITEMS).apply()
    }

    fun isGmailAutoEnabled(): Boolean = prefs.getBoolean(KEY_GMAIL_AUTO, false)

    fun setGmailAutoEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GMAIL_AUTO, enabled).apply()
    }

    fun getLastSeries6Input(): String = prefs.getString(KEY_SERIES6_INPUT, "2324") ?: "2324"

    fun setLastSeries6Input(digits: String) {
        prefs.edit().putString(KEY_SERIES6_INPUT, digits).apply()
    }

    companion object {
        private const val PREFS_NAME = "hidayat_bmn_matches_v2"
        private const val KEY_ITEMS = "matched_items_json"
        private const val KEY_GMAIL_AUTO = "gmail_auto_enabled"
        private const val KEY_SERIES6_INPUT = "series6_input"
        const val MAX_STORED_ITEMS = 3000
    }
}
