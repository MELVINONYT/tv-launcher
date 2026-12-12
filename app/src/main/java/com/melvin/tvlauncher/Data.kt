package com.melvin.tvlauncher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.media.tv.TvContract
import android.media.tv.TvInputManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AppEntry(
    val pkg: String,
    val activity: String,
    val label: String,
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
)

data class TvInput(val id: String, val label: String)

/** Finds installed apps and their official banners/icons (the real logos). */
object AppRepository {
    private val cache = HashMap<String, AppEntry>()

    fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val leanback = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0
        )
        val phone = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        )
        val byPkg = LinkedHashMap<String, ResolveInfo>()
        (leanback + phone).forEach { byPkg.putIfAbsent(it.activityInfo.packageName, it) }
        byPkg.remove(context.packageName)
        return byPkg.values.mapNotNull { toEntry(pm, it) }.sortedBy { it.label.lowercase() }
    }

    private fun toEntry(pm: PackageManager, ri: ResolveInfo): AppEntry? = try {
        val ai = ri.activityInfo
        val updated = try {
            pm.getPackageInfo(ai.packageName, 0).lastUpdateTime
        } catch (_: Exception) {
            0L
        }
        val key = "${ai.packageName}/${ai.name}@$updated"
        synchronized(cache) {
            cache.getOrPut(key) {
                val banner = ai.loadBanner(pm) ?: ai.applicationInfo.loadBanner(pm)
                AppEntry(
                    pkg = ai.packageName,
                    activity = ai.name,
                    label = ri.loadLabel(pm).toString().ifBlank { ai.packageName },
                    banner = banner?.render(480, 270),
                    icon = if (banner == null) ai.loadIcon(pm)?.render(160, 160) else null,
                )
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun Drawable.render(w: Int, h: Int): ImageBitmap? = try {
        toBitmap(w, h).asImageBitmap()
    } catch (_: Exception) {
        null
    }

    fun launch(context: Context, app: AppEntry) {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(app.pkg)
            ?: pm.getLaunchIntentForPackage(app.pkg)
            ?: Intent(Intent.ACTION_MAIN).setClassName(app.pkg, app.activity)
        Actions.start(context, intent, "Couldn't open ${app.label}")
    }
}

object Actions {
    fun start(context: Context, intent: Intent, failMessage: String): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        toast(context, failMessage); false
    } catch (_: SecurityException) {
        toast(context, failMessage); false
    }

    fun toast(context: Context, text: String) =
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun openSearch(context: Context) {
        val tries = listOf(
            Intent("android.search.action.GLOBAL_SEARCH"),
            Intent(Intent.ACTION_ASSIST),
            Intent(Intent.ACTION_WEB_SEARCH),
        )
        val pm = context.packageManager
        val intent = tries.firstOrNull { it.resolveActivity(pm) != null }
        if (intent == null) toast(context, "Search isn't available on this TV")
        else start(context, intent, "Search isn't available on this TV")
    }

    fun openSystemSettings(context: Context) =
        start(context, Intent(Settings.ACTION_SETTINGS), "Couldn't open Settings")

    fun openAppInfo(context: Context, pkg: String) = start(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
        "Couldn't open app info",
    )
}

/** HDMI and other physical inputs, read from Android's TV input service. */
object Inputs {
    fun list(context: Context): List<TvInput> = try {
        val tim = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        tim?.tvInputList.orEmpty()
            .filter { it.isPassthroughInput && !it.isHidden(context) }
            .map { TvInput(it.id, (it.loadCustomLabel(context) ?: it.loadLabel(context)).toString()) }
            .sortedBy { it.label }
    } catch (_: Exception) {
        emptyList()
    }

    fun open(context: Context, input: TvInput) {
        val uri = TvContract.buildChannelUriForPassthroughInput(input.id)
        Actions.start(context, Intent(Intent.ACTION_VIEW, uri), "Couldn't switch to ${input.label}")
    }
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    val hasFavorites: Boolean get() = sp.contains("favorites")
    var favorites: List<String>
        get() = Logic.decodeList(sp.getString("favorites", null))
        set(v) = sp.edit().putString("favorites", Logic.encodeList(v)).apply()

    var hidden: List<String>
        get() = Logic.decodeList(sp.getString("hidden", null))
        set(v) = sp.edit().putString("hidden", Logic.encodeList(v)).apply()

    var fahrenheit: Boolean
        get() = sp.getBoolean("fahrenheit", true)
        set(v) = sp.edit().putBoolean("fahrenheit", v).apply()

    var showInputs: Boolean
        get() = sp.getBoolean("showInputs", true)
        set(v) = sp.edit().putBoolean("showInputs", v).apply()

    var place: Logic.Place?
        get() = if (!sp.contains("lat")) null else Logic.Place(
            sp.getFloat("lat", 0f).toDouble(),
            sp.getFloat("lon", 0f).toDouble(),
            sp.getString("placeName", "") ?: "",
        )
        set(v) {
            val e = sp.edit()
            if (v == null) e.remove("lat").remove("lon").remove("placeName")
            else e.putFloat("lat", v.lat.toFloat()).putFloat("lon", v.lon.toFloat()).putString("placeName", v.name)
            e.apply()
        }
}

/** Weather from Open-Meteo: free, no account, no API key, no tracking. */
object WeatherClient {
    suspend fun findPlace(name: String): Logic.Place? = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(name.trim(), "UTF-8")
        get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&format=json&name=$q")
            ?.let { runCatching { Logic.parsePlace(it) }.getOrNull() }
    }

    suspend fun current(place: Logic.Place, fahrenheit: Boolean): Logic.Current? = withContext(Dispatchers.IO) {
        val unit = if (fahrenheit) "fahrenheit" else "celsius"
        get(
            "https://api.open-meteo.com/v1/forecast?latitude=${place.lat}&longitude=${place.lon}" +
                "&current=temperature_2m,weather_code&temperature_unit=$unit"
        )?.let { runCatching { Logic.parseCurrent(it) }.getOrNull() }
    }

    private fun get(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            if (conn.responseCode != 200) null else conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
