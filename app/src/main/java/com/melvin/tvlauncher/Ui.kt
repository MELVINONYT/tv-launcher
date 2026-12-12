package com.melvin.tvlauncher

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF0B0C0E)
private val Tile = Color(0xFF17181C)
private val TileHi = Color(0xFF24262B)
private val Fg = Color(0xFFE8E8EA)
private val Muted = Color(0xFFA4A6AD)
private val Focus = Color(0xFFF2F2F3)

private val TileShape = RoundedCornerShape(12.dp)

@Composable
fun LauncherRoot(state: LauncherState) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg, surface = Tile, onSurface = Fg, onBackground = Fg,
        )
    ) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            when (state.screen) {
                Screen.Home -> HomeScreen(state)
                Screen.AllApps -> AllAppsScreen(state)
                Screen.Settings -> SettingsScreen(state)
            }
            state.menuFor?.let { AppMenu(state, it) }
        }
    }
}

/** Focuses [requester] once it's on screen, re-running whenever a key changes. */
@Composable
private fun AutoFocus(requester: FocusRequester, vararg keys: Any?) {
    LaunchedEffect(*keys) {
        repeat(5) {
            withFrameNanos { }
            if (runCatching { requester.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }
}

// ---------------------------------------------------------------- Home

@Composable
private fun HomeScreen(state: LauncherState) {
    BackHandler(enabled = state.menuFor == null) { /* Already home: stay here. */ }
    val firstFocus = remember { FocusRequester() }
    val favs = state.favoriteApps
    AutoFocus(firstFocus, state.homeSignal, state.loaded, favs.isEmpty())

    Column(
        Modifier.fillMaxSize().padding(horizontal = 44.dp, vertical = 40.dp).testTag("home")
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Clock()
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DateText()
                    state.weatherText?.let {
                        Text("  ·  ", color = Muted, fontSize = 18.sp)
                        Text(it, color = Muted, fontSize = 18.sp, modifier = Modifier.testTag("weather"))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundButton(Icons.Default.Search, "Search", "btn_search") { state.openSearch() }
                RoundButton(Icons.Default.Edit, "Customize home screen", "btn_customize") {
                    state.screen = Screen.Settings
                }
                RoundButton(Icons.Default.Settings, "TV settings", "btn_settings") { state.openSystemSettings() }
            }
        }

        Spacer(Modifier.weight(1f))

        SectionLabel("Favorites")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 20.dp),
            modifier = Modifier.padding(start = 0.dp).testTag("favorites_row"),
        ) {
            itemsIndexed(favs, key = { _, a -> a.pkg }) { i, app ->
                AppTile(
                    app = app,
                    modifier = Modifier.width(176.dp)
                        .then(if (i == 0) Modifier.focusRequester(firstFocus) else Modifier),
                    onClick = { state.launch(app) },
                    onMenu = { state.menuFor = app },
                )
            }
            item(key = "all_apps") {
                AllAppsTile(
                    modifier = if (favs.isEmpty()) Modifier.focusRequester(firstFocus) else Modifier,
                    onClick = { state.screen = Screen.AllApps },
                )
            }
        }
        if (state.loaded && favs.isEmpty()) {
            Text(
                "Open All apps and hold OK on an app to add it here.",
                color = Muted, fontSize = 16.sp, modifier = Modifier.padding(start = 20.dp),
            )
        }

        if (state.showInputs && state.inputs.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SectionLabel("Inputs")
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(start = 20.dp, top = 8.dp).testTag("inputs_row"),
            ) {
                state.inputs.forEach { input -> Chip(input.label) { state.openInput(input) } }
            }
        }
    }
}

@Composable
private fun Clock() {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000 - now % 1000)
        }
    }
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    Text(
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now)),
        color = Fg, fontSize = 84.sp, fontWeight = FontWeight.Light,
        letterSpacing = (-2).sp, modifier = Modifier.testTag("clock"),
    )
}

@Composable
private fun DateText() {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    Text(
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(now)),
        color = Muted, fontSize = 18.sp,
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, color = Muted, fontSize = 15.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 20.dp),
    )
}

// ---------------------------------------------------------------- Tiles

@Composable
private fun AppTile(
    app: AppEntry,
    modifier: Modifier,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            onLongClick = onMenu,
            modifier = modifier
                .aspectRatio(16f / 9f)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.Menu) {
                        onMenu(); true
                    } else false
                }
                .testTag("app_${app.pkg}"),
            shape = ClickableSurfaceDefaults.shape(TileShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Tile, contentColor = Fg,
                focusedContainerColor = TileHi, focusedContentColor = Fg,
                pressedContainerColor = TileHi, pressedContentColor = Fg,
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            border = ClickableSurfaceDefaults.border(
                focusedBorder = Border(BorderStroke(3.dp, Focus), shape = TileShape)
            ),
        ) {
            val banner = app.banner
            val icon = app.icon
            if (banner != null) {
                Image(
                    bitmap = banner, contentDescription = app.label,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    Modifier.fillMaxSize().padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        app.label, color = Fg, fontSize = 14.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            app.label, color = Fg, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alpha(if (focused) 1f else 0f),
        )
    }
}

@Composable
private fun AllAppsTile(modifier: Modifier, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            modifier = modifier.width(99.dp).aspectRatio(1f).testTag("all_apps_tile"),
            shape = ClickableSurfaceDefaults.shape(TileShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent, contentColor = Muted,
                focusedContainerColor = Focus, focusedContentColor = Bg,
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            border = ClickableSurfaceDefaults.border(
                border = Border(BorderStroke(2.dp, TileHi), shape = TileShape),
            ),
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                GridGlyph()
                Spacer(Modifier.height(8.dp))
                Text("All apps", fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(" ", fontSize = 14.sp)
    }
}

@Composable
private fun GridGlyph() {
    val color = androidx.tv.material3.LocalContentColor.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(2) {
                    Box(Modifier.size(10.dp).border(2.dp, color, RoundedCornerShape(3.dp)))
                }
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp).testTag(tag),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Tile, contentColor = Fg,
            focusedContainerColor = Focus, focusedContentColor = Bg,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp).align(Alignment.Center))
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Tile, contentColor = Fg,
            focusedContainerColor = Focus, focusedContentColor = Bg,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
    ) {
        Text(label, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
    }
}

// ---------------------------------------------------------------- All apps

@Composable
private fun AllAppsScreen(state: LauncherState) {
    BackHandler(enabled = state.menuFor == null) { state.screen = Screen.Home }
    val firstFocus = remember { FocusRequester() }
    val apps = state.visibleApps
    AutoFocus(firstFocus, apps.isEmpty())

    Column(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 36.dp).testTag("all_apps")) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("All apps", color = Fg, fontSize = 34.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("Hold OK or press Menu for options", color = Muted, fontSize = 15.sp)
        }
        Spacer(Modifier.height(16.dp))
        if (apps.isEmpty()) {
            Text(if (state.loaded) "No apps found." else "Loading…", color = Muted, fontSize = 18.sp)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize().testTag("apps_grid"),
        ) {
            gridItemsIndexed(apps, key = { _, a -> a.pkg }) { i, app ->
                AppTile(
                    app = app,
                    modifier = Modifier.fillMaxWidth()
                        .then(if (i == 0) Modifier.focusRequester(firstFocus) else Modifier),
                    onClick = { state.launch(app) },
                    onMenu = { state.menuFor = app },
                )
            }
        }
    }
}

// ---------------------------------------------------------------- App menu

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppMenu(state: LauncherState, app: AppEntry) {
    BackHandler { state.menuFor = null }
    val firstFocus = remember { FocusRequester() }
    AutoFocus(firstFocus, app.pkg)
    val isFav = app.pkg in state.favorites
    val isHidden = app.pkg in state.hidden
    val close = { state.menuFor = null }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(380.dp)
                .background(Tile, RoundedCornerShape(20.dp))
                .padding(20.dp)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .testTag("app_menu"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                app.label, color = Fg, fontSize = 22.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp, bottom = 12.dp),
            )
            MenuButton(
                if (isFav) "Remove from Favorites" else "Add to Favorites",
                Modifier.focusRequester(firstFocus), "menu_favorite",
            ) { state.toggleFavorite(app.pkg); close() }
            if (isFav) {
                MenuButton("Move left", tag = "menu_left") { state.moveFavorite(app.pkg, -1) }
                MenuButton("Move right", tag = "menu_right") { state.moveFavorite(app.pkg, 1) }
            }
            MenuButton(if (isHidden) "Unhide app" else "Hide app", tag = "menu_hide") {
                state.toggleHidden(app.pkg); close()
            }
            MenuButton("App info", tag = "menu_info") { close(); state.openAppInfo(app.pkg) }
            MenuButton("Cancel", tag = "menu_cancel") { close() }
        }
    }
}

@Composable
private fun MenuButton(text: String, modifier: Modifier = Modifier, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(50.dp).testTag(tag),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, contentColor = Fg,
            focusedContainerColor = Focus, focusedContentColor = Bg,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Text(text, fontSize = 17.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp))
    }
}

// ---------------------------------------------------------------- Settings

@Composable
private fun SettingsScreen(state: LauncherState) {
    BackHandler(enabled = state.menuFor == null) { state.screen = Screen.Home }
    val scope = rememberCoroutineScope()
    val firstFocus = remember { FocusRequester() }
    var editingCity by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    AutoFocus(firstFocus, editingCity)

    Column(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 36.dp).testTag("settings")) {
        Text("Home screen settings", color = Fg, fontSize = 34.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text("No ads. No tracking. Only what you choose.", color = Muted, fontSize = 16.sp)
        Spacer(Modifier.height(24.dp))

        if (editingCity) {
            CityEditor(
                initial = state.place?.name.orEmpty(),
                focus = firstFocus,
                onCancel = { editingCity = false },
                onSave = { text ->
                    scope.launch {
                        message = "Looking up \"$text\"…"
                        val found = state.setCity(text)
                        message = when {
                            text.isBlank() -> "Weather turned off."
                            found == null -> "Couldn't find \"$text\". Check the spelling and internet, then try again."
                            else -> "Weather set to ${found.name}."
                        }
                        editingCity = false
                    }
                },
            )
            return@Column
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
            modifier = Modifier.width(640.dp).testTag("settings_list"),
        ) {
            item {
                SettingRow(
                    "Weather location", state.place?.name ?: "Not set",
                    Modifier.focusRequester(firstFocus), "set_city",
                ) { message = null; editingCity = true }
            }
            item {
                SettingRow("Temperature", if (state.fahrenheit) "°F" else "°C", tag = "set_units") {
                    scope.launch { state.setFahrenheit(!state.fahrenheit) }
                }
            }
            item {
                SettingRow(
                    "Show inputs row", if (state.showInputs) "On" else "Off", tag = "set_inputs",
                ) { state.updateShowInputs(!state.showInputs) }
            }
            item {
                SettingRow("Hidden apps", state.hiddenApps.size.toString(), enabled = false, tag = "set_hidden_header") {}
            }
            items(state.hiddenApps.size) { i ->
                val app = state.hiddenApps[i]
                SettingRow("Unhide ${app.label}", "", tag = "unhide_${app.pkg}") { state.toggleHidden(app.pkg) }
            }
            item {
                SettingRow("Android TV settings", "Open", tag = "set_system") { state.openSystemSettings() }
            }
            item {
                SettingRow("Version", BuildInfo.version(LocalContext.current), enabled = false, tag = "set_version") {}
            }
        }
        message?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = Muted, fontSize = 16.sp, modifier = Modifier.testTag("settings_message"))
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    tag: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(58.dp).testTag(tag),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Tile, contentColor = Fg,
            focusedContainerColor = Focus, focusedContentColor = Bg,
            disabledContainerColor = Color.Transparent, disabledContentColor = Muted,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, fontSize = 17.sp, maxLines = 1)
        }
    }
}

@Composable
private fun CityEditor(
    initial: String,
    focus: FocusRequester,
    onCancel: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    BackHandler { onCancel() }
    Column(Modifier.width(640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Type your city (leave empty to turn weather off)", color = Muted, fontSize = 16.sp)
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(60) },
            singleLine = true,
            textStyle = TextStyle(color = Fg, fontSize = 22.sp),
            cursorBrush = SolidColor(Fg),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(text) }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus)
                .background(Tile, RoundedCornerShape(12.dp))
                .border(2.dp, TileHi, RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .testTag("city_field"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("Save") { onSave(text) }
            Chip("Cancel") { onCancel() }
        }
    }
}

object BuildInfo {
    fun version(context: android.content.Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (_: Exception) {
        "?"
    }
}

