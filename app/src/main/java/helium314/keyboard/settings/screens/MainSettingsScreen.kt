// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.net.toUri
import com.tal.task.TaskHitboxBridge
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Links
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.TalInter
import helium314.keyboard.latin.utils.TalJetBrainsMono
import helium314.keyboard.latin.utils.TalSpaceGrotesk
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.HigFloatingTabDock
import helium314.keyboard.settings.HigInsetDivider
import helium314.keyboard.settings.HigInsetGroupedSection
import helium314.keyboard.settings.HigLargeTitleHeader
import helium314.keyboard.settings.HigMetricRow
import helium314.keyboard.settings.HigMetricTile
import helium314.keyboard.settings.HigNavigationRow
import helium314.keyboard.settings.HigNavigationScaffold
import helium314.keyboard.settings.HigPrimaryButton
import helium314.keyboard.settings.HigSecondaryButton
import helium314.keyboard.settings.HigSegmentedControl
import helium314.keyboard.settings.HigTabItem
import helium314.keyboard.settings.HigToggleRow
import helium314.keyboard.settings.HigTokens
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.higPressFeedback
import helium314.keyboard.settings.initPreview
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class TaskHigTab(val title: String, val iconRes: Int) {
    KEYBOARD("Teclado", R.drawable.ic_settings_layout),
    STYLE("Estilo", R.drawable.ic_settings_appearance),
    ENGINE("Motor", R.drawable.ic_settings_advanced)
}

private data class MiniThemeSpec(
    val title: String,
    val subtitle: String,
    val key: String,
    val canvas: Color,
    val keyCap: Color,
    val funcCap: Color,
    val actionCap: Color
)

/**
 * T.A.S.K. v4.1.0 — From-Scratch Modern Liquid Glass HIG Settings App (T.A.L. v1.2 Identity).
 *
 * Replaces the legacy top-tab layout with:
 * - Floating Liquid Glass Bottom Tab Bar + Detached Circular Search Island
 * - Large Collapsing Canvas Titles (Teclado / Estilo / Motor)
 * - Borderless 24 dp Concentric Inset Grouped Cards
 * - Interactive Mini-Keyboard Theme Studio & 2x2 Visual Telemetry Tiles
 */
@Composable
fun MainSettingsScreen(
    onClickAbout: () -> Unit,
    onClickTextCorrection: () -> Unit,
    onClickPreferences: () -> Unit,
    onClickToolbar: () -> Unit,
    onClickGestureTyping: () -> Unit,
    onClickAdvanced: () -> Unit,
    onClickAppearance: () -> Unit,
    onClickLanguage: () -> Unit,
    onClickLayouts: () -> Unit,
    onClickDictionaries: () -> Unit,
    onClickBack: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.prefs() }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val enabledSubtypes = SubtypeSettings.getEnabledSubtypes(true)

    var activeTab by rememberSaveable { mutableStateOf(TaskHigTab.KEYBOARD) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var playgroundExpanded by rememberSaveable { mutableStateOf(false) }
    var testInput by rememberSaveable { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf(TextFieldValue()) }
    val searchFocus = remember { FocusRequester() }
    val playgroundFocus = remember { FocusRequester() }

    val scrollKeyboard = rememberScrollState()
    val scrollStyle = rememberScrollState()
    val scrollEngine = rememberScrollState()
    val activeScroll = when (activeTab) {
        TaskHigTab.KEYBOARD -> scrollKeyboard
        TaskHigTab.STYLE -> scrollStyle
        TaskHigTab.ENGINE -> scrollEngine
    }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    LaunchedEffect(searchActive) {
        if (searchActive) runCatching { searchFocus.requestFocus() }
    }

    LaunchedEffect(playgroundExpanded) {
        if (playgroundExpanded) {
            delay(140)
            runCatching { playgroundFocus.requestFocus() }
        }
    }

    BackHandler(enabled = searchActive || searchQuery.text.isNotEmpty()) {
        searchActive = false
        searchQuery = TextFieldValue()
    }

    var gestureEnabledPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_GESTURE_INPUT, Defaults.PREF_GESTURE_INPUT))
    }
    var bilingualPtEnPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_MULTILINGUAL_PT_EN, Defaults.PREF_MULTILINGUAL_PT_EN))
    }
    var autospacePunctPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, Defaults.PREF_AUTOSPACE_AFTER_PUNCTUATION))
    }
    var smartToolbarPref by remember(refreshTick) {
        mutableStateOf(
            prefs.getBoolean(Settings.PREF_AUTO_SHOW_TOOLBAR, Defaults.PREF_AUTO_SHOW_TOOLBAR) &&
                prefs.getBoolean(Settings.PREF_AUTO_HIDE_TOOLBAR, Defaults.PREF_AUTO_HIDE_TOOLBAR)
        )
    }
    var showBottomPunctuationPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_SHOW_BOTTOM_PUNCTUATION, Defaults.PREF_SHOW_BOTTOM_PUNCTUATION))
    }
    var showHintsPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS))
    }
    var popupOnPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_POPUP_ON, Defaults.PREF_POPUP_ON))
    }
    var doubleSpacePeriodPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, Defaults.PREF_KEY_USE_DOUBLE_SPACE_PERIOD))
    }
    var activeThemePref by remember(refreshTick) {
        mutableStateOf(prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT) ?: Defaults.PREF_THEME_COLORS_NIGHT)
    }
    var keyboardHeightScale by remember(refreshTick) {
        mutableStateOf(Settings.readHeightScale(prefs, false, false))
    }

    val telemetry = remember(refreshTick, testInput) {
        TaskHitboxBridge.getTelemetrySnapshot(context)
    }

    val tabItems = remember {
        TaskHigTab.entries.map { HigTabItem(it.title, it.iconRes) }
    }

    HigNavigationScaffold(
        inlineTitle = if (searchActive) "Buscar" else activeTab.title,
        scrollState = if (searchActive && searchQuery.text.isNotBlank()) null else activeScroll,
        snackbarHostState = snackbarHostState,
        floatingBottomOverlay = {
            // Per HIG Virtual Keyboards spec: bottom tab bar recedes cleanly while typing in Playground,
            // while bottom Search stays anchored above the keyboard.
            if (!imeVisible || searchActive) {
                HigFloatingTabDock(
                    tabs = tabItems,
                    selectedIndex = activeTab.ordinal,
                    onSelectTab = { idx ->
                        activeTab = TaskHigTab.entries[idx]
                        refreshTick++
                    },
                    searchActive = searchActive,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onToggleSearch = { active ->
                        searchActive = active
                        if (!active) searchQuery = TextFieldValue()
                    },
                    searchFocusRequester = searchFocus,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                )
            }
        }
    ) {
        if (searchActive && searchQuery.text.isNotBlank()) {
            val matches = remember(searchQuery.text) {
                runCatching { SettingsActivity.settingsContainer.filter(searchQuery.text) }.getOrDefault(emptyList())
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = HigTokens.ScreenMargin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
            ) {
                HigLargeTitleHeader(title = "Resultados (${matches.size})")
                if (matches.isEmpty()) {
                    HigInsetGroupedSection(footer = "Nenhum ajuste encontrado para \"${searchQuery.text}\".") {
                        HigMetricRow("Busca", "0 itens")
                    }
                } else {
                    HigInsetGroupedSection {
                        matches.forEachIndexed { idx, setting ->
                            setting.Preference()
                            if (idx < matches.lastIndex) {
                                HigInsetDivider(hasLeadingIcon = false)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(HigTokens.FloatingBarClearance))
            }
        } else {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(tween(220, easing = HigTokens.DecelEase)) togetherWith
                        fadeOut(tween(120, easing = HigTokens.DecelEase))
                },
                modifier = Modifier.weight(1f),
                label = "higTabCrossfade"
            ) { tab ->
                val scrollState = when (tab) {
                    TaskHigTab.KEYBOARD -> scrollKeyboard
                    TaskHigTab.STYLE -> scrollStyle
                    TaskHigTab.ENGINE -> scrollEngine
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .imePadding()
                        .padding(horizontal = HigTokens.ScreenMargin),
                    verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
                ) {
                    // Clean HIG Large Navigation Title directly on the canvas
                    HigLargeTitleHeader(
                        title = tab.title,
                        scrollState = scrollState,
                        modifier = Modifier.padding(top = 18.dp)
                    )

                    when (tab) {
                        TaskHigTab.KEYBOARD -> {
                            // 1. HIG Top Profile / Identity Card (clean, unmistakable HIG Settings hero)
                            HigInsetGroupedSection {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = Color(0xFF080808),
                                        shape = CircleShape,
                                        modifier = Modifier.size(54.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_launcher_foreground),
                                            contentDescription = "Logo T.A.S.K.",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "T.A.S.K.",
                                            fontFamily = TalSpaceGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            lineHeight = 22.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "v${BuildConfig.VERSION_NAME} · 100% Offline · ${telemetry.adaptedKeyCount}/26 teclas",
                                            fontFamily = TalInter,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val testInteraction = remember { MutableInteractionSource() }
                                    Surface(
                                        color = if (playgroundExpanded) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .higPressFeedback(testInteraction, pressedScale = 0.94f)
                                            .clickable(
                                                interactionSource = testInteraction,
                                                indication = null,
                                                role = Role.Button
                                            ) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                playgroundExpanded = !playgroundExpanded
                                            }
                                    ) {
                                        Text(
                                            text = if (playgroundExpanded) "Fechar" else "Testar",
                                            fontFamily = TalInter,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (playgroundExpanded) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }

                                // Collapsible live calibration sandbox inside the Hero Card
                                AnimatedVisibility(
                                    visible = playgroundExpanded,
                                    enter = expandVertically(tween(240, easing = HigTokens.DecelEase)) + fadeIn(),
                                    exit = shrinkVertically(tween(180)) + fadeOut()
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        HigInsetDivider(hasLeadingIcon = false)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.background,
                                                shape = HigTokens.InnerShape,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp)
                                                ) {
                                                    if (testInput.isEmpty()) {
                                                        Text(
                                                            text = "Digite aqui para testar o teclado e o aprendizado na 1ª correção...",
                                                            fontFamily = TalInter,
                                                            fontSize = 12.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    BasicTextField(
                                                        value = testInput,
                                                        onValueChange = {
                                                            testInput = it
                                                            refreshTick++
                                                        },
                                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            fontSize = 18.sp
                                                        ),
                                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                        minLines = 2,
                                                        maxLines = 4,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .focusRequester(playgroundFocus)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${telemetry.rescuedTaps} resgates · ${telemetry.learnedCorrectionPairs} pares · ${telemetry.blockedAutocorrectWords} palavras aprendidas",
                                                fontFamily = TalJetBrainsMono,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Group 1: Geral (HIG Inset Grouped)
                            HigInsetGroupedSection(header = "Geral") {
                                HigNavigationRow(
                                    title = "Idiomas",
                                    subtitle = enabledSubtypes.joinToString(", ") { it.displayName() },
                                    iconRes = R.drawable.ic_settings_languages,
                                    onClick = onClickLanguage
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Preferências",
                                    trailingValue = "${"%.2f".format(keyboardHeightScale)}x",
                                    iconRes = R.drawable.ic_settings_preferences,
                                    onClick = onClickPreferences
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Dicionários",
                                    trailingValue = "PT · EN",
                                    iconRes = R.drawable.ic_dictionary,
                                    onClick = onClickDictionaries
                                )
                            }

                            // 3. Group 2: Escrita (all rows with matching 32 dp squircle badges)
                            HigInsetGroupedSection(header = "Escrita") {
                                HigNavigationRow(
                                    title = "Correção de texto",
                                    subtitle = "Autocorreção e aprendizado imediato",
                                    iconRes = R.drawable.ic_settings_correction,
                                    onClick = onClickTextCorrection
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Digitação por deslize",
                                    trailingValue = if (gestureEnabledPref) "Ativo" else "Off",
                                    iconRes = R.drawable.ic_settings_gesture,
                                    onClick = onClickGestureTyping
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Barra de ferramentas",
                                    iconRes = R.drawable.ic_edit,
                                    onClick = onClickToolbar
                                )
                            }

                            // 4. Group 3: Inteligência adaptativa (clean aligned toggles)
                            HigInsetGroupedSection(
                                header = "Inteligência adaptativa",
                                footer = "Palavras revertidas com Backspace (como nomes próprios e gírias) são aprendidas já na 1ª vez."
                            ) {
                                HigToggleRow(
                                    title = "Aprendizado por tecla",
                                    subtitle = "Adapta cada letra ao ângulo do seu polegar",
                                    checked = telemetry.adaptiveEnabled,
                                    onCheckedChange = { enabled ->
                                        TaskHitboxBridge.setAdaptiveThumbEnabled(context, enabled)
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Multilíngue PT-BR + EN-US",
                                    subtitle = "Prevê e corrige os dois idiomas simultaneamente",
                                    checked = bilingualPtEnPref,
                                    onCheckedChange = { enabled ->
                                        bilingualPtEnPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_MULTILINGUAL_PT_EN, enabled) }
                                        refreshTick++
                                    }
                                )
                            }
                        }

                        TaskHigTab.STYLE -> {
                            // 1. Live 2x2 Mini-Keyboard Theme Studio
                            val themes = remember {
                                listOf(
                                    MiniThemeSpec(
                                        title = "Liquid Dark",
                                        subtitle = "Vidro · Ice",
                                        key = KeyboardTheme.THEME_TAL_DARK,
                                        canvas = Color(0xFF111113),
                                        keyCap = Color(0xFF343437),
                                        funcCap = Color(0xFF212124),
                                        actionCap = Color(0xFF7EE3EA)
                                    ),
                                    MiniThemeSpec(
                                        title = "Liquid Light",
                                        subtitle = "Vidro · Teal",
                                        key = KeyboardTheme.THEME_TAL_LIGHT,
                                        canvas = Color(0xFFE5E5E2),
                                        keyCap = Color(0xFFFFFFFF),
                                        funcCap = Color(0xFFD0D0CC),
                                        actionCap = Color(0xFF0D6C74)
                                    ),
                                    MiniThemeSpec(
                                        title = "Esmeralda",
                                        subtitle = "OLED · Verde",
                                        key = KeyboardTheme.THEME_TASK_EMERALD,
                                        canvas = Color(0xFF000000),
                                        keyCap = Color(0xFF2B3135),
                                        funcCap = Color(0xFF084D3D),
                                        actionCap = Color(0xFFA3F0D6)
                                    ),
                                    MiniThemeSpec(
                                        title = "Dinâmico",
                                        subtitle = "Cores do sistema",
                                        key = KeyboardTheme.THEME_DYNAMIC,
                                        canvas = Color(0xFF141414),
                                        keyCap = Color(0xFF2D2D2D),
                                        funcCap = Color(0xFF1D1D1D),
                                        actionCap = Color(0xFF7EE3EA)
                                    )
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Temas do teclado",
                                    fontFamily = TalInter,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp)
                                )
                                for (rowStart in listOf(0, 2)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        for (idx in rowStart..(rowStart + 1)) {
                                            val spec = themes[idx]
                                            val selected = activeThemePref == spec.key
                                            MiniKeyboardThemeCard(
                                                spec = spec,
                                                selected = selected,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    activeThemePref = spec.key
                                                    prefs.edit {
                                                        putString(Settings.PREF_THEME_COLORS, spec.key)
                                                        putString(Settings.PREF_THEME_COLORS_NIGHT, spec.key)
                                                    }
                                                    KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                                    refreshTick++
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Ergonomics & Geometry
                            HigInsetGroupedSection(header = "Ergonomia e teclas") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Altura do teclado",
                                        fontFamily = TalInter,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val heightValues = remember { listOf(0.94f, 1.00f, 1.06f, 1.12f) }
                                    val heightLabels = remember { listOf("Compacto", "Padrão", "Alto", "Extra") }
                                    val selectedHeightIdx = remember(keyboardHeightScale) {
                                        heightValues.indices.minByOrNull { abs(heightValues[it] - keyboardHeightScale) } ?: 2
                                    }
                                    HigSegmentedControl(
                                        labels = heightLabels,
                                        selectedIndex = selectedHeightIdx,
                                        onSelect = { idx ->
                                            val target = heightValues[idx]
                                            keyboardHeightScale = target
                                            prefs.edit {
                                                for (i in 0 until 4) {
                                                    putFloat(
                                                        createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, i, 2),
                                                        target
                                                    )
                                                }
                                            }
                                            KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                            refreshTick++
                                        }
                                    )
                                }
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Dicas de números e símbolos",
                                    subtitle = "1–0 e símbolos no canto superior das letras",
                                    checked = showHintsPref,
                                    onCheckedChange = { enabled ->
                                        showHintsPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_SHOW_HINTS, enabled) }
                                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Vírgula e ponto na base",
                                    subtitle = "Teclas dedicadas com proteção anti-toque acidental",
                                    checked = showBottomPunctuationPref,
                                    onCheckedChange = { enabled ->
                                        showBottomPunctuationPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_SHOW_BOTTOM_PUNCTUATION, enabled) }
                                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Balão de ampliação ao tocar",
                                    subtitle = "Popup com mola criticamente amortecida",
                                    checked = popupOnPref,
                                    onCheckedChange = { enabled ->
                                        popupOnPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_POPUP_ON, enabled) }
                                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Espaço após pontuação",
                                    checked = autospacePunctPref,
                                    onCheckedChange = { enabled ->
                                        autospacePunctPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, enabled) }
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Ponto com duplo espaço",
                                    checked = doubleSpacePeriodPref,
                                    onCheckedChange = { enabled ->
                                        doubleSpacePeriodPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, enabled) }
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Barra inteligente",
                                    checked = smartToolbarPref,
                                    onCheckedChange = { enabled ->
                                        smartToolbarPref = enabled
                                        prefs.edit {
                                            putBoolean(Settings.PREF_AUTO_SHOW_TOOLBAR, enabled)
                                            putBoolean(Settings.PREF_AUTO_HIDE_TOOLBAR, enabled)
                                        }
                                        refreshTick++
                                    }
                                )
                            }

                            // 3. Advanced Styling & System
                            HigInsetGroupedSection(header = "Personalização avançada") {
                                HigNavigationRow(
                                    title = "Cores e papel de parede",
                                    iconRes = R.drawable.ic_settings_appearance,
                                    onClick = onClickAppearance
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = stringResource(R.string.settings_screen_secondary_layouts),
                                    iconRes = R.drawable.ic_settings_layout,
                                    onClick = onClickLayouts
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = stringResource(R.string.settings_screen_advanced),
                                    iconRes = R.drawable.ic_settings_advanced,
                                    onClick = onClickAdvanced
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = stringResource(R.string.settings_screen_about),
                                    trailingValue = "v${BuildConfig.VERSION_NAME}",
                                    iconRes = R.drawable.ic_settings_about,
                                    onClick = onClickAbout
                                )
                            }
                        }

                        TaskHigTab.ENGINE -> {
                            // 1. 2x2 Visual Telemetry Dashboard Tiles
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    HigMetricTile(
                                        value = "${"%.2f".format(telemetry.p99LatencyMs)}ms",
                                        label = "Latência p99",
                                        accent = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    HigMetricTile(
                                        value = "${telemetry.rescuedTaps}",
                                        label = "Toques resgatados",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    HigMetricTile(
                                        value = "${telemetry.adaptedKeyCount}/26",
                                        label = "Teclas adaptadas",
                                        modifier = Modifier.weight(1f)
                                    )
                                    HigMetricTile(
                                        value = "${telemetry.blockedAutocorrectWords}",
                                        label = "Palavras aprendidas",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // 2. Dynamic Tap Tuning & Visualizer
                            HigInsetGroupedSection(
                                header = "Dynamic Tap e diagnóstico",
                                footer = "Núcleo central de 44% travado em todas as letras. Overlay OFF mantém as zonas ativas sem marcação visual."
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Amplitude adaptativa",
                                        fontFamily = TalInter,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    HigSegmentedControl(
                                        labels = TaskHitboxBridge.Sensitivity.entries.map { it.label },
                                        selectedIndex = telemetry.sensitivity.ordinal,
                                        onSelect = { idx ->
                                            TaskHitboxBridge.setSensitivity(
                                                context,
                                                TaskHitboxBridge.Sensitivity.entries[idx]
                                            )
                                            refreshTick++
                                        }
                                    )
                                }
                                HigInsetDivider(hasLeadingIcon = false)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Overlay de zonas 2D",
                                        fontFamily = TalInter,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    HigSegmentedControl(
                                        labels = TaskHitboxBridge.VisualizerMode.entries.map { it.label },
                                        selectedIndex = telemetry.visualizerMode.ordinal,
                                        onSelect = { idx ->
                                            TaskHitboxBridge.setVisualizerMode(
                                                context,
                                                TaskHitboxBridge.VisualizerMode.entries[idx]
                                            )
                                            refreshTick++
                                        }
                                    )
                                }
                            }

                            // 3. Detailed Calibration & Reset with Undo
                            HigInsetGroupedSection(header = "Calibração por fileira") {
                                HigMetricRow("Mapa direcional", telemetry.topAdaptedSummary)
                                HigInsetDivider()
                                HigMetricRow("Pares erro -> correção", "${telemetry.learnedCorrectionPairs}")
                                HigInsetDivider()
                                HigMetricRow("Amostras acumuladas", "${telemetry.calibrationSamples}")
                                HigInsetDivider()
                                val rowNames = listOf("QWERTY", "ASDF", "ZXCV", "Base")
                                for (r in 0 until 4) {
                                    val bx = telemetry.rowBiasX[r] * 100f
                                    val by = telemetry.rowBiasY[r] * 100f
                                    HigMetricRow("Fileira ${rowNames[r]}", "dx=${"%+.1f".format(bx)}%  dy=${"%+.1f".format(by)}%")
                                    HigInsetDivider()
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HigSecondaryButton(
                                        text = "Restaurar",
                                        destructive = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val snapshot = TaskHitboxBridge.captureCalibrationSnapshot()
                                            TaskHitboxBridge.resetThumbCalibration(context)
                                            refreshTick++
                                            scope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "Aprendizado e vocabulário restaurados.",
                                                    actionLabel = "Desfazer",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    TaskHitboxBridge.restoreCalibrationSnapshot(context, snapshot)
                                                    refreshTick++
                                                }
                                            }
                                        }
                                    )
                                    HigSecondaryButton(
                                        text = "Zerar métricas",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            TaskHitboxBridge.resetTelemetry()
                                            refreshTick++
                                        }
                                    )
                                }
                            }

                            // 4. Privacy & Offline GitHub Releases
                            HigInsetGroupedSection(header = "Privacidade e atualizações") {
                                HigMetricRow("Permissão INTERNET", "AUSENTE (0)")
                                HigInsetDivider()
                                HigMetricRow("RAM Trie (Flat-Int)", "${telemetry.estimatedTrieRamKb} KB")
                                HigInsetDivider()
                                HigMetricRow("Versão", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                                HigInsetDivider()
                                HigMetricRow("Assinatura", "c8ccda66…1e0b5")
                                HigInsetDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HigPrimaryButton(
                                        text = "Ver releases",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, Links.GITHUB_RELEASES.toUri())
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            runCatching { context.startActivity(intent) }.onFailure {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        message = "Não foi possível abrir o navegador.",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                }
                                            }
                                        }
                                    )
                                    HigSecondaryButton(
                                        text = "Auto-update",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            try {
                                                val obtainiumIntent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Links.OBTAINIUM_ADD_URL.toUri()
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(obtainiumIntent)
                                            } catch (_: ActivityNotFoundException) {
                                                val cfgIntent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Links.GITHUB_OBTAINIUM_CONFIG.toUri()
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                runCatching { context.startActivity(cfgIntent) }
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        message = "Obtainium não encontrado; abrindo obtainium.json.",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Fixed T.A.L. Signature Footer + clearance for floating Liquid Glass Tab Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Developed by Totally Accurate Labs.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "© 2026 Totally Accurate Labs · MADE BY T.A.L.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(HigTokens.FloatingBarClearance))
                }
            }
        }
    }
}

/**
 * Interactive 24 dp concentric HIG Theme Card rendering an authentic miniature 4-row keyboard preview.
 */
@Composable
private fun MiniKeyboardThemeCard(
    spec: MiniThemeSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = HigTokens.GroupShape,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .higPressFeedback(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Miniature live keyboard preview inside concentric 12 dp frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HigTokens.InnerShape)
                    .background(spec.canvas)
                    .padding(6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Row 1: 8 mini alpha keys
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        repeat(8) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(spec.keyCap)
                            )
                        }
                    }
                    // Row 2: 7 mini alpha keys inset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        repeat(7) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(spec.keyCap)
                            )
                        }
                    }
                    // Row 3: Shift + 5 keys + Backspace
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(spec.funcCap)
                        )
                        repeat(5) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(spec.keyCap)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(spec.funcCap)
                        )
                    }
                    // Row 4: ?123 + Spacebar + Capsule Enter Action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.6f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(spec.funcCap)
                        )
                        Box(
                            modifier = Modifier
                                .weight(4.6f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(spec.keyCap)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1.8f)
                                .height(11.dp)
                                .clip(CircleShape)
                                .background(spec.actionCap)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.title,
                        fontFamily = TalInter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spec.subtitle,
                        fontFamily = TalInter,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_setup_check),
                            contentDescription = "Selecionado",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            MainSettingsScreen({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
    }
}
