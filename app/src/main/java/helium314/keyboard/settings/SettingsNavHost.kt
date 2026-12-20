// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.settings.getTransitionAnimationScale
import helium314.keyboard.settings.screens.AboutScreen
import helium314.keyboard.settings.screens.AdvancedSettingsScreen
import helium314.keyboard.settings.screens.AppearanceScreen
import helium314.keyboard.settings.screens.ColorsScreen
import helium314.keyboard.settings.screens.DebugScreen
import helium314.keyboard.settings.screens.DictionaryScreen
import helium314.keyboard.settings.screens.DynamicTapScreen
import helium314.keyboard.settings.screens.GestureTypingScreen
import helium314.keyboard.settings.screens.KeysAndLayoutScreen
import helium314.keyboard.settings.screens.LanguageScreen
import helium314.keyboard.settings.screens.LanguagesAndDictsScreen
import helium314.keyboard.settings.screens.MainSettingsScreen
import helium314.keyboard.settings.screens.PersonalDictionariesScreen
import helium314.keyboard.settings.screens.PersonalDictionaryScreen
import helium314.keyboard.settings.screens.PreferencesScreen
import helium314.keyboard.settings.screens.SecondaryLayoutScreen
import helium314.keyboard.settings.screens.SubtypeScreen
import helium314.keyboard.settings.screens.TextCorrectionScreen
import helium314.keyboard.settings.screens.ThemeAndStyleScreen
import helium314.keyboard.settings.screens.ToolbarScreen
import helium314.keyboard.settings.screens.TypingAndCorrectionScreen
import helium314.keyboard.settings.screens.UpdatesAndAboutScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun SettingsNavHost(
    onClickBack: () -> Unit,
    startDestination: String? = null,
) {
    val navController = rememberNavController()
    val dir = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val target = SettingsDestination.navTarget.collectAsState()

    // HIG parallax push/pop: critically-damped spring matching internal controls (zero-latency snap when reduced motion is active)
    val animScale = getTransitionAnimationScale(LocalContext.current)
    val animation: FiniteAnimationSpec<IntOffset> = if (animScale <= 0f) {
        snap()
    } else {
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 438.65f / (animScale * animScale).coerceIn(0.25f, 4f)
        )
    }

    fun goBack() {
        if (!navController.popBackStack()) onClickBack()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination ?: SettingsDestination.Settings,
        enterTransition = { slideInHorizontally(initialOffsetX = { +it * dir }, animationSpec = animation) },
        exitTransition = { slideOutHorizontally(targetOffsetX = { -(it * 0.30f).toInt() * dir }, animationSpec = animation) },
        popEnterTransition = { slideInHorizontally(initialOffsetX = { -(it * 0.30f).toInt() * dir }, animationSpec = animation) },
        popExitTransition = { slideOutHorizontally(targetOffsetX = { +it * dir }, animationSpec = animation) }
    ) {
        composable(SettingsDestination.Settings) {
            MainSettingsScreen(
                onClickThemeAndStyle = { navController.navigate(SettingsDestination.ThemeAndStyle) },
                onClickKeysAndLayout = { navController.navigate(SettingsDestination.KeysAndLayout) },
                onClickLanguagesAndDicts = { navController.navigate(SettingsDestination.LanguagesAndDicts) },
                onClickTypingAndCorrection = { navController.navigate(SettingsDestination.TypingAndCorrection) },
                onClickDynamicTap = { navController.navigate(SettingsDestination.DynamicTap) },
                onClickAdvanced = { navController.navigate(SettingsDestination.Advanced) },
                onClickUpdatesAndAbout = { navController.navigate(SettingsDestination.UpdatesAndAbout) },
                onClickBack = ::goBack,
            )
        }
        composable(SettingsDestination.ThemeAndStyle) {
            ThemeAndStyleScreen(
                onClickBack = ::goBack,
                onClickMoreAppearance = { navController.navigate(SettingsDestination.Appearance) }
            )
        }
        composable(SettingsDestination.KeysAndLayout) {
            KeysAndLayoutScreen(
                onClickBack = ::goBack,
                onClickToolbar = { navController.navigate(SettingsDestination.Toolbar) },
                onClickLayouts = { navController.navigate(SettingsDestination.Layouts) },
                onClickMorePreferences = { navController.navigate(SettingsDestination.Preferences) }
            )
        }
        composable(SettingsDestination.LanguagesAndDicts) {
            LanguagesAndDictsScreen(
                onClickBack = ::goBack,
                onClickLanguages = { navController.navigate(SettingsDestination.Languages) },
                onClickDictionaries = { navController.navigate(SettingsDestination.Dictionaries) },
                onClickPersonalDict = { navController.navigate(SettingsDestination.PersonalDictionaries) }
            )
        }
        composable(SettingsDestination.TypingAndCorrection) {
            TypingAndCorrectionScreen(
                onClickBack = ::goBack,
                onClickGestureTyping = { navController.navigate(SettingsDestination.GestureTyping) },
                onClickMoreCorrection = { navController.navigate(SettingsDestination.TextCorrection) }
            )
        }
        composable(SettingsDestination.DynamicTap) {
            DynamicTapScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.UpdatesAndAbout) {
            UpdatesAndAboutScreen(
                onClickBack = ::goBack,
                onClickProjectAbout = { navController.navigate(SettingsDestination.About) }
            )
        }
        composable(SettingsDestination.About) {
            AboutScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.TextCorrection) {
            TextCorrectionScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Preferences) {
            PreferencesScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Toolbar) {
            ToolbarScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.GestureTyping) {
            GestureTypingScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Advanced) {
            AdvancedSettingsScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Debug) {
            DebugScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Appearance) {
            AppearanceScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.PersonalDictionary + "{locale}") {
            val locale = it.arguments?.getString("locale")?.takeIf { loc -> loc.isNotBlank() }?.constructLocale()
            PersonalDictionaryScreen(
                onClickBack = ::goBack,
                locale = locale
            )
        }
        composable(SettingsDestination.PersonalDictionaries) {
            PersonalDictionariesScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Languages) {
            LanguageScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Dictionaries) {
            DictionaryScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Layouts) {
            SecondaryLayoutScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Colors + "{theme}") {
            ColorsScreen(isNight = false, theme = it.arguments?.getString("theme"), onClickBack = ::goBack)
        }
        composable(SettingsDestination.ColorsNight + "{theme}") {
            ColorsScreen(isNight = true, theme = it.arguments?.getString("theme"), onClickBack = ::goBack)
        }
        composable(SettingsDestination.Subtype + "{subtype}") {
            SubtypeScreen(initialSubtype = it.arguments?.getString("subtype")!!.toSettingsSubtype(), onClickBack = ::goBack)
        }
    }
    if (target.value != SettingsDestination.Settings/* && target.value != navController.currentBackStackEntry?.destination?.route*/)
        navController.navigate(route = target.value)
}

object SettingsDestination {
    const val Settings = "settings"
    const val ThemeAndStyle = "theme_and_style"
    const val KeysAndLayout = "keys_and_layout"
    const val LanguagesAndDicts = "languages_and_dicts"
    const val TypingAndCorrection = "typing_and_correction"
    const val DynamicTap = "dynamic_tap"
    const val UpdatesAndAbout = "updates_and_about"
    const val About = "about"
    const val TextCorrection = "text_correction"
    const val Preferences = "preferences"
    const val Toolbar = "toolbar"
    const val GestureTyping = "gesture_typing"
    const val Advanced = "advanced"
    const val Debug = "debug"
    const val Appearance = "appearance"
    const val Colors = "colors/"
    const val ColorsNight = "colors_night/"
    const val PersonalDictionaries = "personal_dictionaries"
    const val PersonalDictionary = "personal_dictionary/"
    const val Languages = "languages"
    const val Subtype = "subtype/"
    const val Layouts = "layouts"
    const val Dictionaries = "dictionaries"
    val navTarget = MutableStateFlow(Settings)

    private val navScope = CoroutineScope(Dispatchers.Default)
    fun navigateTo(target: String) {
        if (navTarget.value == target) {
            // triggers recompose twice, but that's ok as it's a rare event
            navTarget.value = Settings
            navScope.launch { delay(10); navTarget.value = target }
        } else
            navTarget.value = target
        navScope.launch { delay(50); navTarget.value = Settings }
    }
}
