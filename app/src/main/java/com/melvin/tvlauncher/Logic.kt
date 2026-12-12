package com.melvin.tvlauncher

import org.json.JSONObject

/** Pure helpers with no Android dependencies, so they can be unit-tested. */
object Logic {

    /** Apps put in Favorites the first time, if they're installed. */
    val DEFAULT_FAVORITES = listOf(
        "com.google.android.youtube.tv",
        "com.netflix.ninja",
        "com.disney.disneyplus",
        "com.spotify.tv.android",
        "com.amazon.amazonvideo.livingroom",
    )

    fun seedFavorites(installed: List<String>): List<String> {
        val preferred = DEFAULT_FAVORITES.filter { it in installed }
        return preferred.ifEmpty { installed.take(5) }
    }

    fun toggle(list: List<String>, pkg: String): List<String> =
        if (pkg in list) list - pkg else list + pkg

    /** Moves [pkg] by [delta] places (-1 = left, +1 = right), clamped to the list. */
    fun move(list: List<String>, pkg: String, delta: Int): List<String> {
        val from = list.indexOf(pkg)
        if (from < 0) return list
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (to == from) return list
        val out = list.toMutableList()
        out.removeAt(from)
        out.add(to, pkg)
        return out
    }

    fun encodeList(list: List<String>): String = list.joinToString("|")

    fun decodeList(raw: String?): List<String> =
        raw?.split("|")?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct() ?: emptyList()

    /** Open-Meteo weather codes to plain words. */
    fun describeWeather(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Storms"
        else -> ""
    }

    data class Place(val lat: Double, val lon: Double, val name: String)

    fun parsePlace(json: String): Place? {
        val results = JSONObject(json).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val r = results.getJSONObject(0)
        if (!r.has("latitude") || !r.has("longitude")) return null
        val name = r.optString("name", "")
        val region = r.optString("admin1", "")
        val label = if (region.isNotEmpty() && region != name) "$name, $region" else name
        return Place(r.getDouble("latitude"), r.getDouble("longitude"), label)
    }

    data class Current(val temp: Int, val code: Int)

    fun parseCurrent(json: String): Current? {
        val current = JSONObject(json).optJSONObject("current") ?: return null
        if (!current.has("temperature_2m")) return null
        val temp = Math.round(current.getDouble("temperature_2m")).toInt()
        return Current(temp, current.optInt("weather_code", -1))
    }
}
