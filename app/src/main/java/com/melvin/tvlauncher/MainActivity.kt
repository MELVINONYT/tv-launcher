package com.melvin.tvlauncher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var state: LauncherState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = LauncherState(applicationContext)
        setContent { LauncherRoot(state) }
        openRequestedScreen(intent)
    }

    /** Lets testing tools open a screen directly, e.g. --es screen settings. */
    private fun openRequestedScreen(intent: Intent?) {
        when (intent?.getStringExtra("screen")) {
            "settings" -> state.screen = Screen.Settings
            "apps" -> state.screen = Screen.AllApps
        }
    }

    override fun onResume() {
        super.onResume()
        state.refresh(lifecycleScope)
    }

    /** Pressing Home while the launcher is open goes back to the main screen. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        state.goHome()
        openRequestedScreen(intent)
    }
}

enum class Screen { Home, AllApps, Settings }

class LauncherState(private val context: Context) {
    private val prefs = Prefs(context)

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    var favorites by mutableStateOf(prefs.favorites)
        private set
    var hidden by mutableStateOf(prefs.hidden)
        private set
    var inputs by mutableStateOf<List<TvInput>>(emptyList())
        private set
    var weatherText by mutableStateOf<String?>(null)
        private set
    var place by mutableStateOf(prefs.place)
        private set
    var fahrenheit by mutableStateOf(prefs.fahrenheit)
        private set
    var showInputs by mutableStateOf(prefs.showInputs)
        private set

    var screen by mutableStateOf(Screen.Home)
    var menuFor by mutableStateOf<AppEntry?>(null)
    var homeSignal by mutableIntStateOf(0)
        private set

    private var lastWeather = 0L

    val favoriteApps: List<AppEntry>
        get() = favorites.mapNotNull { p -> apps.firstOrNull { it.pkg == p && it.pkg !in hidden } }

    val visibleApps: List<AppEntry> get() = apps.filter { it.pkg !in hidden }
    val hiddenApps: List<AppEntry> get() = apps.filter { it.pkg in hidden }

    fun goHome() {
        menuFor = null
        screen = Screen.Home
        homeSignal++
    }

    fun refresh(scope: CoroutineScope) {
        scope.launch {
            val list = withContext(Dispatchers.IO) { AppRepository.load(context) }
            apps = list
            if (!prefs.hasFavorites) saveFavorites(Logic.seedFavorites(list.map { it.pkg }))
            loaded = true
            inputs = withContext(Dispatchers.IO) { Inputs.list(context) }
            if (System.currentTimeMillis() - lastWeather > 30 * 60 * 1000L) refreshWeather()
        }
    }

    suspend fun refreshWeather() {
        val p = place ?: run { weatherText = null; return }
        val now = WeatherClient.current(p, fahrenheit)
        if (now != null) {
            lastWeather = System.currentTimeMillis()
            val words = Logic.describeWeather(now.code)
            weatherText = if (words.isEmpty()) "${now.temp}°" else "${now.temp}° $words"
        }
    }

    /** Returns the place found, or null if no match. */
    suspend fun setCity(name: String): Logic.Place? {
        if (name.isBlank()) {
            prefs.place = null; place = null; weatherText = null
            return null
        }
        val found = WeatherClient.findPlace(name) ?: return null
        prefs.place = found
        place = found
        lastWeather = 0
        refreshWeather()
        return found
    }

    suspend fun setFahrenheit(value: Boolean) {
        prefs.fahrenheit = value
        fahrenheit = value
        refreshWeather()
    }

    fun updateShowInputs(value: Boolean) {
        prefs.showInputs = value
        showInputs = value
    }

    private fun saveFavorites(list: List<String>) {
        favorites = list
        prefs.favorites = list
    }

    fun toggleFavorite(pkg: String) = saveFavorites(Logic.toggle(favorites, pkg))
    fun moveFavorite(pkg: String, delta: Int) = saveFavorites(Logic.move(favorites, pkg, delta))

    fun toggleHidden(pkg: String) {
        val list = Logic.toggle(hidden, pkg)
        hidden = list
        prefs.hidden = list
        if (pkg in list && pkg in favorites) saveFavorites(favorites - pkg)
    }

    fun launch(app: AppEntry) = AppRepository.launch(context, app)
    fun openInput(input: TvInput) = Inputs.open(context, input)
    fun openSearch() = Actions.openSearch(context)
    fun openSystemSettings() = Actions.openSystemSettings(context)
    fun openAppInfo(pkg: String) = Actions.openAppInfo(context, pkg)
}
