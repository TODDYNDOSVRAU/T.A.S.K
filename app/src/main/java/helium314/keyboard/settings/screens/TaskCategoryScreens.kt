// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.net.toUri
import com.tal.task.TaskHitboxBridge
import com.tal.task.TaskPopupLearner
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
import helium314.keyboard.latin.utils.prefs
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
import helium314.keyboard.settings.HigToggleRow
import helium314.keyboard.settings.HigTokens
import helium314.keyboard.settings.higPressFeedback
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

internal data class MiniThemeSpec(
    val title: String,
    val subtitle: String,
    val key: String,
    val canvas: Color,
    val keyCap: Color,
    val funcCap: Color,
    val actionCap: Color
)

private val PtBrLocale = Locale("pt", "BR")

internal val KEYBOARD_HEIGHT_VALUES = listOf(0.96f, 1.06f, 1.12f, 1.18f)
internal val KEYBOARD_HEIGHT_LABELS = listOf("Compacto", "Padrão", "Alto", "Extra")

internal fun heightScaleDisplayName(scale: Float): String {
    val idx = KEYBOARD_HEIGHT_VALUES.indices.minByOrNull { abs(KEYBOARD_HEIGHT_VALUES[it] - scale) } ?: 1
    return if (abs(KEYBOARD_HEIGHT_VALUES[idx] - scale) <= 0.025f) {
        KEYBOARD_HEIGHT_LABELS[idx]
    } else {
        "${"%.2f".format(PtBrLocale, scale)}x"
    }
}

internal fun themeDisplayName(themeKey: String): String = when (themeKey) {
    KeyboardTheme.THEME_TAL_DARK -> "Escuro"
    KeyboardTheme.THEME_TAL_LIGHT -> "Claro"
    KeyboardTheme.THEME_TASK_EMERALD -> "Esmeralda"
    KeyboardTheme.THEME_DYNAMIC -> "Sistema"
    else -> "Personalizado"
}

internal fun resolveActiveThemeSummary(prefs: SharedPreferences): String {
    val dayNight = prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)
    val dayKey = prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)
        ?: Defaults.PREF_THEME_COLORS
    val nightKey = prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT)
        ?: Defaults.PREF_THEME_COLORS_NIGHT
    return when {
        dayKey == KeyboardTheme.THEME_DYNAMIC && nightKey == KeyboardTheme.THEME_DYNAMIC -> "Sistema"
        dayNight && dayKey != nightKey -> "Automático"
        else -> themeDisplayName(nightKey)
    }
}

/**
 * Folder 1: Aparência e tema
 * Essential visual theme cards & day/night mode + "Mais opções de aparência" progressive disclosure.
 */
@Composable
fun ThemeAndStyleScreen(
    onClickBack: () -> Unit,
    onClickMoreAppearance: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.prefs() }
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    var refreshTick by remember { mutableIntStateOf(0) }

    var dayThemePref by remember(refreshTick) {
        mutableStateOf(
            prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)
                ?: Defaults.PREF_THEME_COLORS
        )
    }
    var nightThemePref by remember(refreshTick) {
        mutableStateOf(
            prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT)
                ?: Defaults.PREF_THEME_COLORS_NIGHT
        )
    }
    var dayNightPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT))
    }

    val themes = remember {
        listOf(
            MiniThemeSpec(
                title = "Escuro",
                subtitle = "Grafite",
                key = KeyboardTheme.THEME_TAL_DARK,
                canvas = Color(0xFF161618),
                keyCap = Color(0xFF3B3B3E),
                funcCap = Color(0xFF262629),
                actionCap = Color(0xFF0D6C74)
            ),
            MiniThemeSpec(
                title = "Claro",
                subtitle = "Branco",
                key = KeyboardTheme.THEME_TAL_LIGHT,
                canvas = Color(0xFFD6D6D3),
                keyCap = Color(0xFFFFFFFF),
                funcCap = Color(0xFFBDBDB9),
                actionCap = Color(0xFF0D6C74)
            ),
            MiniThemeSpec(
                title = "Esmeralda",
                subtitle = "Preto · Verde",
                key = KeyboardTheme.THEME_TASK_EMERALD,
                canvas = Color(0xFF000000),
                keyCap = Color(0xFF2B3135),
                funcCap = Color(0xFF084D3D),
                actionCap = Color(0xFF084D3D)
            ),
            MiniThemeSpec(
                title = "Sistema",
                subtitle = "Automático",
                key = KeyboardTheme.THEME_DYNAMIC,
                canvas = Color(0xFF141414),
                keyCap = Color(0xFF2D2D2D),
                funcCap = Color(0xFF1D1D1D),
                actionCap = Color(0xFF0D6C74)
            )
        )
    }

    val selectedCardKey = remember(dayThemePref, nightThemePref, dayNightPref) {
        when {
            dayThemePref == KeyboardTheme.THEME_DYNAMIC && nightThemePref == KeyboardTheme.THEME_DYNAMIC ->
                KeyboardTheme.THEME_DYNAMIC
            dayNightPref && dayThemePref != nightThemePref ->
                KeyboardTheme.THEME_DYNAMIC
            else -> nightThemePref
        }
    }

    HigNavigationScaffold(
        inlineTitle = "Aparência e tema",
        scrollState = scrollState,
        onClickBack = onClickBack,
        backLabel = "T.A.S.K."
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = HigTokens.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
        ) {
            HigLargeTitleHeader(
                title = "Aparência e tema",
                scrollState = scrollState,
                modifier = Modifier.padding(top = 6.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tema do teclado",
                    fontFamily = TalInter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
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
                            val selected = selectedCardKey == spec.key
                            MiniKeyboardThemeCard(
                                spec = spec,
                                selected = selected,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val isSystemCard = spec.key == KeyboardTheme.THEME_DYNAMIC
                                    prefs.edit {
                                        if (isSystemCard) {
                                            putBoolean(Settings.PREF_THEME_DAY_NIGHT, true)
                                            putString(Settings.PREF_THEME_COLORS, KeyboardTheme.THEME_TAL_LIGHT)
                                            putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_TAL_DARK)
                                        } else {
                                            putBoolean(Settings.PREF_THEME_DAY_NIGHT, false)
                                            putString(Settings.PREF_THEME_COLORS, spec.key)
                                            putString(Settings.PREF_THEME_COLORS_NIGHT, spec.key)
                                        }
                                    }
                                    KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                    refreshTick++
                                }
                            )
                        }
                    }
                }
            }

            HigInsetGroupedSection(
                header = "Modo de cores",
                footer = "Alterna entre Claro e Escuro conforme o tema do sistema."
            ) {
                HigToggleRow(
                    title = "Seguir claro e escuro do aparelho",
                    checked = dayNightPref,
                    onCheckedChange = { enabled ->
                        dayNightPref = enabled
                        prefs.edit {
                            putBoolean(Settings.PREF_THEME_DAY_NIGHT, enabled)
                            if (enabled && dayThemePref == nightThemePref && dayThemePref != KeyboardTheme.THEME_DYNAMIC) {
                                putString(Settings.PREF_THEME_COLORS, KeyboardTheme.THEME_TAL_LIGHT)
                                putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_TAL_DARK)
                            }
                        }
                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
                        refreshTick++
                    }
                )
            }

            HigInsetGroupedSection(footer = "Cores personalizadas, papel de parede, fonte e modo dividido.") {
                HigNavigationRow(
                    title = "Mais opções de aparência",
                    onClick = onClickMoreAppearance
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * Folder 2: Teclas e layout
 * Keyboard height, key ergonomics, haptic/sound, toolbar, clipboard + "Mais preferências" progressive disclosure.
 */
@Composable
fun KeysAndLayoutScreen(
    onClickBack: () -> Unit,
    onClickToolbar: () -> Unit,
    onClickLayouts: () -> Unit,
    onClickMorePreferences: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.prefs() }
    val scrollState = rememberScrollState()
    var refreshTick by remember { mutableIntStateOf(0) }

    var keyboardHeightScale by remember(refreshTick) {
        mutableStateOf(Settings.readHeightScale(prefs, false, false))
    }
    var showHintsPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS))
    }
    var showBottomPunctPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_SHOW_BOTTOM_PUNCTUATION, Defaults.PREF_SHOW_BOTTOM_PUNCTUATION))
    }
    var showNumberRowPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_SHOW_NUMBER_ROW, Defaults.PREF_SHOW_NUMBER_ROW))
    }
    var popupOnPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_POPUP_ON, Defaults.PREF_POPUP_ON))
    }
    var longPressNoDragPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_LONG_PRESS_NO_DRAG, Defaults.PREF_LONG_PRESS_NO_DRAG))
    }
    var popupAdaptiveFirstPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_POPUP_ADAPTIVE_FIRST, Defaults.PREF_POPUP_ADAPTIVE_FIRST))
    }
    var vibratePref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_VIBRATE_ON, Defaults.PREF_VIBRATE_ON))
    }
    var soundPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_SOUND_ON, Defaults.PREF_SOUND_ON))
    }
    var clipboardPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Defaults.PREF_ENABLE_CLIPBOARD_HISTORY))
    }

    HigNavigationScaffold(
        inlineTitle = "Teclas e layout",
        scrollState = scrollState,
        onClickBack = onClickBack,
        backLabel = "T.A.S.K."
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = HigTokens.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
        ) {
            HigLargeTitleHeader(
                title = "Teclas e layout",
                scrollState = scrollState,
                modifier = Modifier.padding(top = 6.dp)
            )

            HigInsetGroupedSection(header = "Tamanho") {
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
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val selectedHeightIdx = remember(keyboardHeightScale) {
                        KEYBOARD_HEIGHT_VALUES.indices.minByOrNull { abs(KEYBOARD_HEIGHT_VALUES[it] - keyboardHeightScale) } ?: 1
                    }
                    HigSegmentedControl(
                        labels = KEYBOARD_HEIGHT_LABELS,
                        selectedIndex = selectedHeightIdx,
                        onSelect = { idx ->
                            val target = KEYBOARD_HEIGHT_VALUES[idx]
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
            }

            HigInsetGroupedSection(header = "Teclas") {
                HigToggleRow(
                    title = "Dicas de números e símbolos",
                    subtitle = "Nos cantos das teclas",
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
                    subtitle = "Ao lado da barra de espaço",
                    checked = showBottomPunctPref,
                    onCheckedChange = { enabled ->
                        showBottomPunctPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_SHOW_BOTTOM_PUNCTUATION, enabled) }
                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigToggleRow(
                    title = "Fileira dedicada de números",
                    checked = showNumberRowPref,
                    onCheckedChange = { enabled ->
                        showNumberRowPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_SHOW_NUMBER_ROW, enabled) }
                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigToggleRow(
                    title = "Balão ao tocar",
                    subtitle = "Amplia a letra sob o dedo",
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
                    title = "Segurar seleciona sem arrastar",
                    subtitle = "Soltar a tecla confirma a 1ª opção do menu",
                    checked = longPressNoDragPref,
                    onCheckedChange = { enabled ->
                        longPressNoDragPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_LONG_PRESS_NO_DRAG, enabled) }
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigToggleRow(
                    title = "Alternativa mais usada primeiro",
                    subtitle = "Promove o acento ou símbolo mais escolhido de cada tecla",
                    checked = popupAdaptiveFirstPref,
                    onCheckedChange = { enabled ->
                        popupAdaptiveFirstPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_POPUP_ADAPTIVE_FIRST, enabled) }
                        TaskPopupLearner.bumpGeneration()
                        refreshTick++
                    }
                )
            }

            HigInsetGroupedSection(header = "Retorno ao digitar") {
                HigToggleRow(
                    title = "Vibração ao tocar",
                    checked = vibratePref,
                    onCheckedChange = { enabled ->
                        vibratePref = enabled
                        prefs.edit { putBoolean(Settings.PREF_VIBRATE_ON, enabled) }
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigToggleRow(
                    title = "Som ao tocar",
                    checked = soundPref,
                    onCheckedChange = { enabled ->
                        soundPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_SOUND_ON, enabled) }
                        refreshTick++
                    }
                )
            }

            HigInsetGroupedSection(header = "Barra e histórico") {
                HigToggleRow(
                    title = "Histórico da área de transferência",
                    checked = clipboardPref,
                    onCheckedChange = { enabled ->
                        clipboardPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, enabled) }
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigNavigationRow(
                    title = "Barra de ferramentas",
                    onClick = onClickToolbar
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigNavigationRow(
                    title = "Layouts secundários",
                    onClick = onClickLayouts
                )
            }

            HigInsetGroupedSection(footer = "Duração da vibração, volume, teclas extras e retenção do histórico.") {
                HigNavigationRow(
                    title = "Mais preferências",
                    onClick = onClickMorePreferences
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * Folder 3: Idiomas e dicionários
 */
@Composable
fun LanguagesAndDictsScreen(
    onClickBack: () -> Unit,
    onClickLanguages: () -> Unit,
    onClickDictionaries: () -> Unit,
    onClickPersonalDict: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.prefs() }
    val scrollState = rememberScrollState()
    val enabledSubtypes = SubtypeSettings.getEnabledSubtypes(true)
    var refreshTick by remember { mutableIntStateOf(0) }
    var bilingualPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_MULTILINGUAL_PT_EN, Defaults.PREF_MULTILINGUAL_PT_EN))
    }
    val dictSummary = remember(bilingualPref, refreshTick) {
        resolveLanguagesSummary(bilingualPref)
    }

    HigNavigationScaffold(
        inlineTitle = "Idiomas e dicionários",
        scrollState = scrollState,
        onClickBack = onClickBack,
        backLabel = "T.A.S.K."
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = HigTokens.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
        ) {
            HigLargeTitleHeader(
                title = "Idiomas e dicionários",
                scrollState = scrollState,
                modifier = Modifier.padding(top = 6.dp)
            )

            HigInsetGroupedSection(header = "Idiomas") {
                HigNavigationRow(
                    title = "Idiomas do teclado",
                    subtitle = enabledSubtypes.joinToString(", ") { it.displayName() },
                    onClick = onClickLanguages
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigToggleRow(
                    title = "Português + Inglês",
                    subtitle = "Sugestões nos dois idiomas ao mesmo tempo",
                    checked = bilingualPref,
                    onCheckedChange = { enabled ->
                        bilingualPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_MULTILINGUAL_PT_EN, enabled) }
                        refreshTick++
                    }
                )
            }

            HigInsetGroupedSection(
                header = "Vocabulário local",
                footer = "Todos os dicionários rodam offline no aparelho."
            ) {
                HigNavigationRow(
                    title = "Dicionários offline",
                    trailingValue = dictSummary,
                    onClick = onClickDictionaries
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigNavigationRow(
                    title = "Dicionário pessoal",
                    onClick = onClickPersonalDict
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * Folder 4: Escrita e correção
 */
@Composable
fun TypingAndCorrectionScreen(
    onClickBack: () -> Unit,
    onClickGestureTyping: () -> Unit,
    onClickMoreCorrection: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.prefs() }
    val scrollState = rememberScrollState()
    var refreshTick by remember { mutableIntStateOf(0) }

    var autocorrectPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION))
    }
    var backspaceRevertsPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, Defaults.PREF_BACKSPACE_REVERTS_AUTOCORRECT))
    }
    var autoCapPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_AUTO_CAP, Defaults.PREF_AUTO_CAP))
    }
    var doubleSpacePeriodPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, Defaults.PREF_KEY_USE_DOUBLE_SPACE_PERIOD))
    }
    var autospacePunctPref by remember(refreshTick) {
        mutableStateOf(prefs.getBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, Defaults.PREF_AUTOSPACE_AFTER_PUNCTUATION))
    }
    val gestureEnabled = remember(refreshTick) {
        prefs.getBoolean(Settings.PREF_GESTURE_INPUT, Defaults.PREF_GESTURE_INPUT)
    }

    HigNavigationScaffold(
        inlineTitle = "Escrita e correção",
        scrollState = scrollState,
        onClickBack = onClickBack,
        backLabel = "T.A.S.K."
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = HigTokens.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
        ) {
            HigLargeTitleHeader(
                title = "Escrita e correção",
                scrollState = scrollState,
                modifier = Modifier.padding(top = 6.dp)
            )

            HigInsetGroupedSection(
                header = "Correção",
                footer = "Palavras revertidas com Backspace são aprendidas já na primeira vez."
            ) {
                HigToggleRow(
                    title = "Autocorreção",
                    checked = autocorrectPref,
                    onCheckedChange = { enabled ->
                        autocorrectPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_AUTO_CORRECTION, enabled) }
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigToggleRow(
                    title = "Desfazer correção com Backspace",
                    checked = backspaceRevertsPref,
                    onCheckedChange = { enabled ->
                        backspaceRevertsPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, enabled) }
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigToggleRow(
                    title = "Maiúscula no início da frase",
                    checked = autoCapPref,
                    onCheckedChange = { enabled ->
                        autoCapPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_AUTO_CAP, enabled) }
                        refreshTick++
                    }
                )
            }

            HigInsetGroupedSection(header = "Espaço e gestos") {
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
                    title = "Espaço após pontuação",
                    checked = autospacePunctPref,
                    onCheckedChange = { enabled ->
                        autospacePunctPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, enabled) }
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
                HigNavigationRow(
                    title = "Digitação por deslize",
                    trailingValue = if (gestureEnabled) "Ativo" else "Inativo",
                    onClick = onClickGestureTyping
                )
            }

            HigInsetGroupedSection(footer = "Nível de confiança, bloqueio de palavras ofensivas e previsão de próxima palavra.") {
                HigNavigationRow(
                    title = "Mais opções de correção",
                    onClick = onClickMoreCorrection
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * Folder 5: Dynamic Tap (signature T.A.S.K. adaptive engine folder)
 * Cleanly separates ESSENTIAL controls, editable Learned Words, and collapsible ENGINEERING Diagnostics.
 */
@Composable
fun DynamicTapScreen(
    onClickBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var refreshTick by remember { mutableIntStateOf(0) }
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }

    val telemetry = remember(refreshTick) {
        TaskHitboxBridge.getTelemetrySnapshot(context)
    }
    val learnedWords = remember(refreshTick) {
        TaskHitboxBridge.getLearnedWordsList(context)
    }

    HigNavigationScaffold(
        inlineTitle = "Dynamic Tap",
        scrollState = scrollState,
        onClickBack = onClickBack,
        backLabel = "T.A.S.K.",
        snackbarHostState = snackbarHostState
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = HigTokens.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
        ) {
            HigLargeTitleHeader(
                title = "Dynamic Tap",
                scrollState = scrollState,
                modifier = Modifier.padding(top = 6.dp)
            )

            // 1. Essential User Controls
            HigInsetGroupedSection(
                header = "Motor adaptativo",
                footer = "Desligado mantém o aprendizado ativo em segundo plano. Sutil realça as próximas letras prováveis sem exibir grade. O núcleo central de 32% permanece travado para proteger siglas e nomes."
            ) {
                HigToggleRow(
                    title = "Aprendizado por tecla",
                    subtitle = "Ajusta o toque de cada tecla ao seu uso",
                    checked = telemetry.adaptiveEnabled,
                    onCheckedChange = { enabled ->
                        TaskHitboxBridge.setAdaptiveThumbEnabled(context, enabled)
                        refreshTick++
                    }
                )
                HigInsetDivider(hasLeadingIcon = false)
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
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HigSegmentedControl(
                        labels = TaskHitboxBridge.Sensitivity.entries.map { it.label },
                        selectedIndex = telemetry.sensitivity.ordinal,
                        onSelect = { idx ->
                            TaskHitboxBridge.setSensitivity(context, TaskHitboxBridge.Sensitivity.entries[idx])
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
                        text = "Guia visual das teclas",
                        fontFamily = TalInter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HigSegmentedControl(
                        labels = TaskHitboxBridge.VisualizerMode.entries.map { it.label },
                        selectedIndex = telemetry.visualizerMode.ordinal,
                        onSelect = { idx ->
                            TaskHitboxBridge.setVisualizerMode(context, TaskHitboxBridge.VisualizerMode.entries[idx])
                            refreshTick++
                        }
                    )
                }
            }

            // 2. Concise User-Facing Progress Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HigMetricTile(
                    value = "${telemetry.rescuedTaps}",
                    label = "Toques resgatados",
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
                HigMetricTile(
                    value = "${telemetry.adaptedKeyCount}/26",
                    label = "Teclas adaptadas",
                    modifier = Modifier.weight(1f)
                )
            }

            // 3. Individual Learned Words Manager with 1-tap Undo
            HigInsetGroupedSection(
                header = "Palavras aprendidas (${learnedWords.size})",
                footer = if (learnedWords.isEmpty()) {
                    "Palavras revertidas com Backspace são gravadas automaticamente e protegidas da autocorreção."
                } else {
                    "Toque no X para remover uma palavra específica sem apagar o restante do aprendizado."
                }
            ) {
                if (learnedWords.isEmpty()) {
                    HigMetricRow("Vocabulário aprendido", "Nenhuma palavra")
                } else {
                    learnedWords.forEachIndexed { idx, word ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = HigTokens.RowMinHeight)
                                .padding(start = HigTokens.RowPadH, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = word,
                                fontFamily = TalInter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (TaskHitboxBridge.removeLearnedWord(context, word)) {
                                            refreshTick++
                                            scope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "\"$word\" removida.",
                                                    actionLabel = "Desfazer",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    TaskHitboxBridge.restoreLearnedWord(context, word)
                                                    refreshTick++
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close_rounded),
                                    contentDescription = "Remover $word",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < learnedWords.lastIndex) {
                            HigInsetDivider(hasLeadingIcon = false)
                        }
                    }
                }
            }

            // 4. Collapsible ENGINEERING Diagnostics (separated cleanly from daily controls)
            HigInsetGroupedSection(header = "Engenharia") {
                val chevronRotation by animateFloatAsState(
                    targetValue = if (diagnosticsExpanded) 270f else 180f,
                    animationSpec = HigTokens.QuickSpring,
                    label = "diagChevron"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = HigTokens.RowMinHeight)
                        .clickable(role = Role.Button) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            diagnosticsExpanded = !diagnosticsExpanded
                        }
                        .padding(horizontal = HigTokens.RowPadH, vertical = HigTokens.RowPadV),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Diagnóstico",
                            fontFamily = TalInter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${"%.2f".format(PtBrLocale, telemetry.p99LatencyMs)} ms · ${telemetry.activePostureLabel}",
                            fontFamily = TalInter,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_left_rounded),
                        contentDescription = if (diagnosticsExpanded) "Recolher diagnóstico" else "Expandir diagnóstico",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }

                AnimatedVisibility(
                    visible = diagnosticsExpanded,
                    enter = expandVertically(tween(220, easing = HigTokens.DecelEase)) + fadeIn(),
                    exit = shrinkVertically(tween(160)) + fadeOut()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HigInsetDivider()
                        HigMetricRow("Latência p99", "${"%.2f".format(PtBrLocale, telemetry.p99LatencyMs)} ms")
                        HigInsetDivider()
                        HigMetricRow("Perfil ativo", telemetry.activePostureLabel)
                        HigInsetDivider()
                        HigMetricRow("Mapa direcional", telemetry.topAdaptedSummary)
                        HigInsetDivider()
                        HigMetricRow("Correções aprendidas", "${telemetry.learnedCorrectionPairs}")
                        HigInsetDivider()
                        HigMetricRow("Amostras acumuladas", "${telemetry.calibrationSamples}")
                        HigInsetDivider()
                        val rowNames = listOf("QWERTY", "ASDF", "ZXCV", "Base")
                        for (r in 0 until 4) {
                            val bx = telemetry.rowBiasX[r] * 100f
                            val by = telemetry.rowBiasY[r] * 100f
                            HigMetricRow(
                                "Fileira ${rowNames[r]}",
                                "dx=${"%+.1f".format(PtBrLocale, bx)}%  dy=${"%+.1f".format(PtBrLocale, by)}%"
                            )
                            HigInsetDivider()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            HigSecondaryButton(
                                text = "Zerar métricas",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    TaskHitboxBridge.resetTelemetry()
                                    refreshTick++
                                }
                            )
                        }
                    }
                }
            }

            // 5. Destructive Reset (unmistakable WCAG AA semantic red + 1-tap Undo)
            HigInsetGroupedSection(
                footer = "Apaga a calibração das teclas e o vocabulário aprendido. Você pode desfazer logo após tocar."
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    HigSecondaryButton(
                        text = "Redefinir aprendizado",
                        destructive = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val snapshot = TaskHitboxBridge.captureCalibrationSnapshot()
                            TaskHitboxBridge.resetThumbCalibration(context)
                            refreshTick++
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Aprendizado e vocabulário redefinidos.",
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
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * Folder 7: Sobre e atualizações
 */
@Composable
fun UpdatesAndAboutScreen(
    onClickBack: () -> Unit,
    onClickProjectAbout: () -> Unit,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val telemetry = remember { TaskHitboxBridge.getTelemetrySnapshot(context) }

    HigNavigationScaffold(
        inlineTitle = "Sobre e atualizações",
        scrollState = scrollState,
        onClickBack = onClickBack,
        backLabel = "T.A.S.K.",
        snackbarHostState = snackbarHostState
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = HigTokens.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
        ) {
            HigLargeTitleHeader(
                title = "Sobre e atualizações",
                scrollState = scrollState,
                modifier = Modifier.padding(top = 6.dp)
            )

            HigInsetGroupedSection(
                header = "Atualizações e privacidade",
                footer = "Sem permissão de rede no app. O download ocorre pelo navegador e mantém o teclado 100% offline."
            ) {
                HigMetricRow("Versão instalada", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                HigInsetDivider()
                HigMetricRow("Acesso à rede", "Sem permissão")
                HigInsetDivider()
                HigMetricRow("Memória dos dicionários", "${telemetry.estimatedTrieRamKb} KB")
                HigInsetDivider()
                HigMetricRow("Assinatura", "c8ccda66…1e0b5")
                HigInsetDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HigPrimaryButton(
                        text = "Baixar atualização",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Links.GITHUB_LATEST_APK.toUri())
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
                        text = "Ver todas as versões",
                        modifier = Modifier.fillMaxWidth(),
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
                }
            }

            HigInsetGroupedSection(header = "Informações") {
                HigNavigationRow(
                    title = "Licença, dicas e logs",
                    onClick = onClickProjectAbout
                )
            }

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

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
internal fun MiniKeyboardThemeCard(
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HigTokens.InnerShape)
                    .background(spec.canvas)
                    .padding(6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.6f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(spec.funcCap)
                        )
                        Box(
                            modifier = Modifier
                                .weight(4.6f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(spec.keyCap)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1.8f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(3.dp))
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
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spec.subtitle,
                        fontFamily = TalInter,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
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
