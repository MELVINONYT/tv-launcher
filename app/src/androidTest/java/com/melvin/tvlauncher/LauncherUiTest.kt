package com.melvin.tvlauncher

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LauncherUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val anyApp = SemanticsMatcher("is an app tile") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("app_") == true
    }

    private fun waitFor(matcher: SemanticsMatcher, ms: Long = 10_000) =
        rule.waitUntil(ms) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun homeShowsClockButtonsAndAllAppsTile() {
        waitFor(hasTestTag("home"))
        rule.onNodeWithTag("clock").assertIsDisplayed()
        rule.onNodeWithTag("btn_search").assertIsDisplayed()
        rule.onNodeWithTag("btn_customize").assertIsDisplayed()
        rule.onNodeWithTag("btn_settings").assertIsDisplayed()
        rule.onNodeWithTag("all_apps_tile").assertIsDisplayed()
    }

    @Test
    fun allAppsOpensListsAppsAndBackReturnsHome() {
        waitFor(hasTestTag("all_apps_tile"))
        rule.onNodeWithTag("all_apps_tile").press()
        waitFor(hasTestTag("all_apps"))
        waitFor(anyApp)
        Espresso.pressBack()
        waitFor(hasTestTag("home"))
    }

    @Test
    fun appMenuFavoriteHideAndUnhide() {
        rule.onNodeWithTag("all_apps_tile").press()
        waitFor(anyApp)
        val tile = rule.onAllNodes(anyApp)[0]
        val tag = tile.fetchSemanticsNode().config[SemanticsProperties.TestTag]
        val pkg = tag.removePrefix("app_")

        // Open the options menu with the remote's Menu key.
        tile.requestFocus()
        tile.performKeyInput { pressKey(Key.Menu) }
        waitFor(hasTestTag("app_menu"))
        rule.onNodeWithTag("menu_cancel").press()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("app_menu").fetchSemanticsNodes().isEmpty() }

        // Hide it: it leaves All apps and shows up under Settings > Hidden apps.
        rule.onNodeWithTag(tag).requestFocus()
        rule.onNodeWithTag(tag).performKeyInput { pressKey(Key.Menu) }
        waitFor(hasTestTag("menu_hide"))
        rule.onNodeWithTag("menu_hide").press()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }

        Espresso.pressBack()
        waitFor(hasTestTag("btn_customize"))
        rule.onNodeWithTag("btn_customize").press()
        waitFor(hasTestTag("unhide_$pkg"))
        rule.onNodeWithTag("unhide_$pkg").press()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("unhide_$pkg").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun settingsTogglesWork() {
        rule.onNodeWithTag("btn_customize").press()
        waitFor(hasTestTag("settings"))

        rule.onNodeWithTag("set_units").press()
        val first = if (hasTextNode("°C")) "°C" else "°F"
        rule.onNodeWithTag("set_units").press()
        waitFor(hasTestTag("set_units") and hasText(if (first == "°C") "°F" else "°C", substring = true), 5_000)

        rule.onNodeWithTag("set_inputs").press()
        rule.onNodeWithTag("set_inputs").press()
        rule.onNodeWithTag("set_version").assertIsDisplayed()

        Espresso.pressBack()
        waitFor(hasTestTag("home"))
    }

    @Test
    fun weatherCityCanBeSetAndCancelled() {
        rule.onNodeWithTag("btn_customize").press()
        waitFor(hasTestTag("set_city"))

        // Cancel leaves things as they were.
        rule.onNodeWithTag("set_city").press()
        waitFor(hasTestTag("city_field"))
        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        waitFor(hasTestTag("set_city"))

        // A real lookup against Open-Meteo.
        rule.onNodeWithTag("set_city").press()
        waitFor(hasTestTag("city_field"))
        rule.onNodeWithTag("city_field").performTextReplacement("Chicago")
        Espresso.closeSoftKeyboard()
        rule.onNode(hasText("Save")).press()
        waitFor(hasTestTag("settings_message") and hasText("Weather set to", substring = true), 25_000)

        // Nonsense city gives a friendly message, not a crash.
        rule.onNodeWithTag("set_city").press()
        waitFor(hasTestTag("city_field"))
        rule.onNodeWithTag("city_field").performTextReplacement("Qzxqzxqzx Nowhere")
        Espresso.closeSoftKeyboard()
        rule.onNode(hasText("Save")).press()
        waitFor(hasTestTag("settings_message") and hasText("Couldn't find", substring = true), 25_000)
    }

    /** Same as pressing OK on the remote while the item is selected. */
    private fun SemanticsNodeInteraction.press() = performSemanticsAction(SemanticsActions.OnClick)

    private fun hasTextNode(text: String) =
        rule.onAllNodes(hasTestTag("set_units") and hasText(text, substring = true), useUnmergedTree = false)
            .fetchSemanticsNodes().isNotEmpty()
}
