// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Intent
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

internal fun themeDisplayName(themeKey: String): String = when (themeKey) {
    KeyboardTheme.THEME_TAL_DARK -> "Escuro"
    KeyboardTheme.THEME_TAL_LIGHT -> "Claro"
    KeyboardTheme.THEME_TASK_EMERALD -> "Esmeralda"
    KeyboardTheme.THEME_DYNAMIC -> "Sistema"
    else -> "Personalizado"
}

/**
 * Folder 1: Aparência e tema
 * Essential visual controls up front + "Mais opções de aparência" progressive disclosure.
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

    var activeThemePref by remember(refreshTick) {
        mutableStateOf(
            prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT)
                ?: Defaults.PREF_THEME_COLORS_NIGHT
        )
    }
    var keyboardHeightScale by remember(refreshTick) {
        mutableStateOf(Settings.readHeightScale(prefs, false, false))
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

            HigInsetGroupedSection(header = "Tamanho e modo") {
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
                    title = "Seguir claro e escuro do aparelho",
                    checked = dayNightPref,
                    onCheckedChange = { enabled ->
                        dayNightPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_THEME_DAY_NIGHT, enabled) }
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
 * Essential key ergonomics, haptic/sound, toolbar, clipboard + "Mais preferências" progressive disclosure.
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
                    subtitle = "Amplia a letra ao pressionar",
                    checked = popupOnPref,
                    onCheckedChange = { enabled ->
                        popupOnPref = enabled
                        prefs.edit { putBoolean(Settings.PREF_POPUP_ON, enabled) }
                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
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
                    trailingValue = "PT · EN",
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
                footer = "Palavras desfeitas com Backspace são aprendidas já na 1ª vez."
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
                    trailingValue = if (gestureEnabled) "Ativo" else "Off",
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
 * Folder 5: Aprendizado e Dynamic Tap (signature T.A.S.K. engine folder)
 */
@Composable
fun DynamicTapScreen(
    onClickBack: () -> Unit,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var refreshTick by remember { mutableIntStateOf(0) }

    val telemetry = remember(refreshTick) {
        TaskHitboxBridge.getTelemetrySnapshot(context)
    }

    HigNavigationScaffold(
        inlineTitle = "Aprendizado",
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
                title = "Aprendizado e Dynamic Tap",
                scrollState = scrollState,
                modifier = Modifier.padding(top = 6.dp)
            )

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

            HigInsetGroupedSection(
                header = "Motor adaptativo",
                footer = "Núcleo central de 32% travado protege siglas e nomes. OFF mantém as zonas ativas; Sutil destaca apenas o brilho das próximas letras sem grade."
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
                        fontSize = 18.sp,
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
                            TaskHitboxBridge.setVisualizerMode(context, TaskHitboxBridge.VisualizerMode.entries[idx])
                            refreshTick++
                        }
                    )
                }
            }

            HigInsetGroupedSection(header = "Calibração por fileira") {
                HigMetricRow("Perfil ativo", telemetry.activePostureLabel)
                HigInsetDivider()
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
                footer = "Sem permissão de internet no app. O download ocorre direto pelo navegador e mantém o teclado 100% offline."
            ) {
                HigMetricRow("Versão instalada", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                HigInsetDivider()
                HigMetricRow("Permissão INTERNET", "Ausente (0)")
                HigInsetDivider()
                HigMetricRow("RAM Trie", "${telemetry.estimatedTrieRamKb} KB")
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
                        text = "Baixar atualização",
                        modifier = Modifier.weight(1f),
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
                        text = "Ver novidades",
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
                }
            }

            HigInsetGroupedSection(header = "Informações") {
                HigNavigationRow(
                    title = "Licença, wiki e logs",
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
