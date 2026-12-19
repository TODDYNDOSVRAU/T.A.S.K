// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import helium314.keyboard.latin.utils.SearchIcon
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.TalInter
import helium314.keyboard.latin.utils.TalJetBrainsMono
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.HigInsetDivider
import helium314.keyboard.settings.HigInsetGroupedSection
import helium314.keyboard.settings.HigLargeTitleHeader
import helium314.keyboard.settings.HigMetricRow
import helium314.keyboard.settings.HigNavigationRow
import helium314.keyboard.settings.HigNavigationScaffold
import helium314.keyboard.settings.HigSearchField
import helium314.keyboard.settings.HigSecondaryButton
import helium314.keyboard.settings.HigSegmentedControl
import helium314.keyboard.settings.HigToggleRow
import helium314.keyboard.settings.HigTokens
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.higPressFeedback
import helium314.keyboard.settings.initPreview
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class TaskSettingsLayer(val label: String) {
    ESSENTIAL("ESSENTIAL"),
    ADVANCED("ADVANCED"),
    ENGINEERING("ENGINEERING")
}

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

    var activeLayer by rememberSaveable { mutableStateOf(TaskSettingsLayer.ESSENTIAL) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var testInput by rememberSaveable { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf(TextFieldValue()) }
    val searchFocus = remember { FocusRequester() }

    val essentialScroll = rememberScrollState()
    val advancedScroll = rememberScrollState()
    val engineeringScroll = rememberScrollState()
    val currentScroll = when (activeLayer) {
        TaskSettingsLayer.ESSENTIAL -> essentialScroll
        TaskSettingsLayer.ADVANCED -> advancedScroll
        TaskSettingsLayer.ENGINEERING -> engineeringScroll
    }

    LaunchedEffect(showSearch) {
        if (showSearch) runCatching { searchFocus.requestFocus() }
    }

    BackHandler(enabled = showSearch || searchQuery.text.isNotEmpty()) {
        showSearch = false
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

    HigNavigationScaffold(
        inlineTitle = "T.A.S.K.",
        scrollState = if (searchQuery.text.isBlank()) currentScroll else null,
        snackbarHostState = snackbarHostState,
        trailingActions = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = HigTokens.InnerShape,
                border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "OFFLINE",
                    fontFamily = TalJetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            IconButton(onClick = {
                showSearch = !showSearch
                if (!showSearch) searchQuery = TextFieldValue()
            }) {
                SearchIcon()
            }
        },
        headerExtra = {
            AnimatedVisibility(visible = showSearch) {
                HigSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Buscar em todas as configurações...",
                    focusRequester = searchFocus,
                    showCancel = true,
                    onCancel = {
                        showSearch = false
                        searchQuery = TextFieldValue()
                    },
                    modifier = Modifier.padding(horizontal = HigTokens.ScreenMargin, vertical = 6.dp)
                )
            }
            if (searchQuery.text.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = HigTokens.ScreenMargin, vertical = 6.dp)
                ) {
                    HigSegmentedControl(
                        labels = TaskSettingsLayer.entries.map { it.label },
                        selectedIndex = activeLayer.ordinal,
                        onSelect = { idx ->
                            activeLayer = TaskSettingsLayer.entries[idx]
                            refreshTick++
                        }
                    )
                }
            }
        }
    ) {
        if (searchQuery.text.isNotBlank()) {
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
                if (matches.isEmpty()) {
                    HigInsetGroupedSection(
                        header = "Busca",
                        footer = "Nenhuma configuração encontrada para \"${searchQuery.text}\"."
                    ) {
                        HigMetricRow("Resultados", "0")
                    }
                } else {
                    HigInsetGroupedSection(header = "Resultados (${matches.size})") {
                        matches.forEachIndexed { idx, setting ->
                            setting.Preference()
                            if (idx < matches.lastIndex) {
                                HigInsetDivider(hasLeadingIcon = false)
                            }
                        }
                    }
                }
            }
        } else {
            AnimatedContent(
                targetState = activeLayer,
                transitionSpec = {
                    (fadeIn(tween(240, easing = HigTokens.DecelEase)) +
                        slideInVertically(tween(240, easing = HigTokens.DecelEase)) { it / 20 }) togetherWith
                        fadeOut(tween(130, easing = HigTokens.DecelEase))
                },
                modifier = Modifier.weight(1f),
                label = "taskHigLayerTransition"
            ) { layer ->
                val scrollState = when (layer) {
                    TaskSettingsLayer.ESSENTIAL -> essentialScroll
                    TaskSettingsLayer.ADVANCED -> advancedScroll
                    TaskSettingsLayer.ENGINEERING -> engineeringScroll
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = HigTokens.ScreenMargin),
                    verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
                ) {
                    // HIG Large Collapsing Navigation Title with T.A.S.K. Adaptive Matrix emblem
                    HigLargeTitleHeader(
                        title = "T.A.S.K.",
                        subtitle = "Totally Accurate Smart Keyboard · v${BuildConfig.VERSION_NAME}",
                        scrollState = scrollState,
                        trailing = {
                            Surface(
                                color = Color(0xFF080808),
                                shape = HigTokens.GroupShape,
                                border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = "Logo T.A.S.K.",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        },
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    when (layer) {
                        TaskSettingsLayer.ESSENTIAL -> {
                            // 1. Live Typing Calibration Playground
                            HigInsetGroupedSection(
                                header = "Teste ao vivo",
                                footer = "Digite normalmente acima. Ao reverter uma autocorreção com Backspace, a palavra é aprendida já na 1ª vez."
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = testInput,
                                        onValueChange = {
                                            testInput = it
                                            refreshTick++
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        placeholder = {
                                            Text(
                                                "Digite aqui para testar o Dynamic Tap em tempo real.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        shape = HigTokens.GroupShape,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                            focusedContainerColor = MaterialTheme.colorScheme.background,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                                        ),
                                        minLines = 2,
                                        maxLines = 4
                                    )
                                    Text(
                                        text = "${telemetry.adaptedKeyCount}/26 teclas · ${telemetry.learnedCorrectionPairs} pares · ${telemetry.blockedAutocorrectWords} palavras aprendidas · ${telemetry.rescuedTaps} resgates",
                                        fontFamily = TalJetBrainsMono,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // 2. HIG Inset-Grouped Core Settings Navigation
                            HigInsetGroupedSection(header = "Configurações do teclado") {
                                HigNavigationRow(
                                    title = "Idiomas e layouts",
                                    subtitle = enabledSubtypes.joinToString(", ") { it.displayName() },
                                    iconRes = R.drawable.ic_settings_languages,
                                    onClick = onClickLanguage
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Preferências",
                                    subtitle = "Som discreto e resposta tátil",
                                    trailingValue = "${"%.2f".format(keyboardHeightScale)}x",
                                    iconRes = R.drawable.ic_settings_preferences,
                                    onClick = onClickPreferences
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Aparência",
                                    subtitle = "Temas Escuro, Esmeralda, Claro e bordas",
                                    iconRes = R.drawable.ic_settings_appearance,
                                    onClick = onClickAppearance
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Correção de texto",
                                    subtitle = "Autocorreção adaptativa e aprendizado na 1ª reversão",
                                    iconRes = R.drawable.ic_settings_correction,
                                    onClick = onClickTextCorrection
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Digitação por deslize",
                                    subtitle = "T.A.S.K. Glide offline PT-BR + EN-US",
                                    iconRes = R.drawable.ic_settings_gesture,
                                    onClick = onClickGestureTyping
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Barra de ferramentas",
                                    subtitle = "Microfone, Clipboard, Editor DPAD e Flutuante",
                                    iconRes = R.drawable.ic_settings_toolbar,
                                    onClick = onClickToolbar
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = "Dicionário",
                                    subtitle = "Léxico offline PT-BR (169k) · EN-US (129k)",
                                    iconRes = R.drawable.ic_dictionary,
                                    onClick = onClickDictionaries
                                )
                            }

                            // 3. Adaptive Anti-Error Controls
                            HigInsetGroupedSection(
                                header = "Motor anti-erro adaptativo",
                                footer = "O núcleo central de 44% de cada letra permanece travado para evitar erros de vizinhança."
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Amplitude do Dynamic Tap",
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
                                HigToggleRow(
                                    title = "Aprendizado direcional por tecla",
                                    subtitle = "Expande cada letra na direção do seu toque real",
                                    checked = telemetry.adaptiveEnabled,
                                    onCheckedChange = { enabled ->
                                        TaskHitboxBridge.setAdaptiveThumbEnabled(context, enabled)
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Digitação por deslize (Glide)",
                                    subtitle = "Deslize contínuo entre letras 100% offline",
                                    checked = gestureEnabledPref,
                                    onCheckedChange = { enabled ->
                                        gestureEnabledPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_GESTURE_INPUT, enabled) }
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Multilíngue simultâneo (PT-BR + EN-US)",
                                    subtitle = "Prevê, corrige e desliza nos dois idiomas juntos",
                                    checked = bilingualPtEnPref,
                                    onCheckedChange = { enabled ->
                                        bilingualPtEnPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_MULTILINGUAL_PT_EN, enabled) }
                                        refreshTick++
                                    }
                                )
                            }
                        }

                        TaskSettingsLayer.ADVANCED -> {
                            // 1. Quick Visual Theme Swatches
                            HigInsetGroupedSection(
                                header = "Temas e aparência rápida",
                                footer = "Os temas aplicam-se instantaneamente ao teclado em modo claro e escuro."
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val themeChoices = remember {
                                        listOf(
                                            Triple("Escuro", KeyboardTheme.THEME_TAL_DARK, Color(0xFF0A4E52)),
                                            Triple("Esmeralda", KeyboardTheme.THEME_TASK_EMERALD, Color(0xFF084D3D)),
                                            Triple("Claro", KeyboardTheme.THEME_TAL_LIGHT, Color(0xFFD4EAEB)),
                                            Triple("Dinâmico", KeyboardTheme.THEME_DYNAMIC, Color(0xFF7EE3EA))
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        for ((label, themeKey, swatchColor) in themeChoices) {
                                            val selected = activeThemePref == themeKey
                                            val chipInteraction = remember { MutableInteractionSource() }
                                            Surface(
                                                color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceVariant,
                                                shape = HigTokens.GroupShape,
                                                border = BorderStroke(
                                                    width = if (selected) 1.5.dp else HigTokens.Hairline,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = HigTokens.RowMinHeight)
                                                    .higPressFeedback(chipInteraction)
                                                    .clickable(
                                                        interactionSource = chipInteraction,
                                                        indication = null
                                                    ) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        activeThemePref = themeKey
                                                        prefs.edit {
                                                            putString(Settings.PREF_THEME_COLORS, themeKey)
                                                            putString(Settings.PREF_THEME_COLORS_NIGHT, themeKey)
                                                        }
                                                        KeyboardSwitcher.getInstance().setThemeNeedsReload()
                                                        refreshTick++
                                                    }
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .background(swatchColor)
                                                    )
                                                    Text(
                                                        text = label,
                                                        fontFamily = TalInter,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                HigInsetDivider(hasLeadingIcon = false)
                                HigNavigationRow(
                                    title = "Cores e papel de parede",
                                    subtitle = "Estilos completos, imagem de fundo e espaçamento",
                                    iconRes = R.drawable.ic_settings_appearance,
                                    onClick = onClickAppearance
                                )
                            }

                            // 2. Layout & Typing Ergonomics
                            HigInsetGroupedSection(header = "Layout e ergonomia") {
                                HigToggleRow(
                                    title = "Dicas de números e símbolos",
                                    subtitle = "Exibe números 1–0 e símbolos no canto das teclas",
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
                                    title = "Vírgula e ponto na fileira inferior",
                                    subtitle = "Teclas dedicadas ao lado da barra de espaço com proteção de borda",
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
                                    title = "Ampliação da tecla ao tocar",
                                    subtitle = "Balão elevado com mola criticamente amortecida acima do toque",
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
                                    title = "Espaço automático após pontuação",
                                    subtitle = "Insere espaço após vírgula, ponto e interrogação",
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
                                    subtitle = "Desligado por padrão para evitar pontos acidentais",
                                    checked = doubleSpacePeriodPref,
                                    onCheckedChange = { enabled ->
                                        doubleSpacePeriodPref = enabled
                                        prefs.edit { putBoolean(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, enabled) }
                                        refreshTick++
                                    }
                                )
                                HigInsetDivider(hasLeadingIcon = false)
                                HigToggleRow(
                                    title = "Barra inteligente de ferramentas",
                                    subtitle = "Alterna automaticamente entre ferramentas e sugestões",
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
                                HigInsetDivider(hasLeadingIcon = false)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Altura física do teclado",
                                        fontFamily = TalInter,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val heightValues = remember { listOf(0.94f, 1.00f, 1.06f, 1.12f) }
                                    val heightLabels = remember { listOf("0.94x", "1.00x", "1.06x", "1.12x") }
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
                            }

                            // 3. System Sub-Screens
                            HigInsetGroupedSection(header = "Sistema") {
                                HigNavigationRow(
                                    title = stringResource(R.string.settings_screen_secondary_layouts),
                                    subtitle = "Símbolos, teclado numérico 3x4 e emojis",
                                    iconRes = R.drawable.ic_settings_layout,
                                    onClick = onClickLayouts
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = stringResource(R.string.settings_screen_advanced),
                                    subtitle = "Parâmetros avançados do motor de entrada",
                                    iconRes = R.drawable.ic_settings_advanced,
                                    onClick = onClickAdvanced
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigNavigationRow(
                                    title = stringResource(R.string.settings_screen_about),
                                    subtitle = "T.A.S.K. v${BuildConfig.VERSION_NAME} · Totally Accurate Labs (GPL-3.0)",
                                    iconRes = R.drawable.ic_settings_about,
                                    onClick = onClickAbout
                                )
                            }
                        }

                        TaskSettingsLayer.ENGINEERING -> {
                            // 1. Live 2D Zone Overlay Control
                            HigInsetGroupedSection(
                                header = "Visualizador de zonas 2D",
                                footer = "Padrão OFF mantém as zonas dinâmicas ativas de forma invisível."
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Modo do overlay sobre o teclado",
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

                            // 2. Live Telemetry Readout
                            HigInsetGroupedSection(header = "Telemetria e aprendizado (meta <= 2.00 ms)") {
                                HigMetricRow("p99 resolução", "${"%.3f".format(telemetry.p99LatencyMs)} ms")
                                HigInsetDivider()
                                HigMetricRow("Última resolução", "${"%.3f".format(telemetry.lastLatencyMs)} ms")
                                HigInsetDivider()
                                HigMetricRow("Último mapeamento", "${telemetry.lastGeoChar} -> ${telemetry.lastResChar} (${telemetry.lastProbPercent}%)")
                                HigInsetDivider()
                                HigMetricRow("Total de toques", "${telemetry.totalTaps}")
                                HigInsetDivider()
                                HigMetricRow("Toques resgatados", "${telemetry.rescuedTaps}")
                                HigInsetDivider()
                                HigMetricRow("Núcleo protegido (44%/52%)", "${telemetry.coreProtectedTaps}")
                                HigInsetDivider()
                                HigMetricRow("Teclas adaptadas", "${telemetry.adaptedKeyCount}/26")
                                HigInsetDivider()
                                HigMetricRow("Pares erro -> correção", "${telemetry.learnedCorrectionPairs}")
                                HigInsetDivider()
                                HigMetricRow("Palavras aprendidas (1ª reversão)", "${telemetry.blockedAutocorrectWords}")
                                HigInsetDivider()
                                HigMetricRow("Mapa direcional ativo", telemetry.topAdaptedSummary)
                                HigInsetDivider()
                                HigMetricRow("Offset vertical", "${"%.1f".format(telemetry.lastOffsetYPx)} px")
                                HigInsetDivider()
                                val activePrev = telemetry.prevWord.ifEmpty { "—" }
                                val activePref = telemetry.currentPrefix.ifEmpty { "—" }
                                HigMetricRow("Contexto (${telemetry.contextWordCount}w)", "$activePrev -> $activePref")
                            }

                            // 3. Per-Row Calibration & Undoable Reset
                            HigInsetGroupedSection(header = "Calibração por fileira e controle") {
                                val rowNames = listOf("Fileira 0 (QWERTY)", "Fileira 1 (ASDF)", "Fileira 2 (ZXCV)", "Fileira 3 (Base)")
                                for (r in 0 until 4) {
                                    val bx = telemetry.rowBiasX[r] * 100f
                                    val by = telemetry.rowBiasY[r] * 100f
                                    HigMetricRow(rowNames[r], "dx=${"%+.1f".format(bx)}%  dy=${"%+.1f".format(by)}%")
                                    HigInsetDivider()
                                }
                                HigMetricRow("Amostras acumuladas", "${telemetry.calibrationSamples}")
                                HigInsetDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HigSecondaryButton(
                                        text = "Restaurar aprendizado",
                                        destructive = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val snapshot = TaskHitboxBridge.captureCalibrationSnapshot()
                                            TaskHitboxBridge.resetThumbCalibration(context)
                                            refreshTick++
                                            scope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "Aprendizado direcional e vocabulário local restaurados.",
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

                            // 4. Privacy & Native Engine Audit
                            HigInsetGroupedSection(header = "Auditoria de privacidade e motor") {
                                HigMetricRow("Motor nativo", "AOSP C++ libjni_latinime.so")
                                HigInsetDivider()
                                HigMetricRow("Motor Glide", "T.A.S.K. SHARK² offline")
                                HigInsetDivider()
                                HigMetricRow("Último deslize", "${telemetry.lastGlideWord} (${"%.2f".format(telemetry.lastGlideLatencyMs)} ms · ${telemetry.totalGlides}x)")
                                HigInsetDivider()
                                HigMetricRow("Idiomas simultâneos", if (telemetry.bilingualPtEn) "PT-BR + EN-US" else "Idioma único")
                                HigInsetDivider()
                                HigMetricRow("RAM Trie (Flat-Int)", "${telemetry.estimatedTrieRamKb} KB")
                                HigInsetDivider()
                                HigMetricRow("Permissão INTERNET", "AUSENTE (0)")
                                HigInsetDivider()
                                HigMetricRow("Permissão READ_CONTACTS", "AUSENTE (0)")
                                HigInsetDivider()
                                HigMetricRow("Armazenamento local", "Vetores + vocabulário offline")
                                HigInsetDivider()
                                HigMetricRow("Campos sensíveis", "Estático · zero gravação")
                            }

                            // 5. GitHub Releases & Zero-Permission Updates
                            HigInsetGroupedSection(header = "Atualizações e integridade (GitHub)") {
                                HigMetricRow("Versão instalada", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                                HigInsetDivider()
                                HigMetricRow("Assinatura SHA-256", "c8ccda66…1e0b5")
                                HigInsetDivider()
                                HigMetricRow("Canal de atualização", "GitHub Releases · 0 permissão rede")
                                HigInsetDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HigSecondaryButton(
                                        text = "Ver releases",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, Links.GITHUB_RELEASES.toUri())
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            runCatching { context.startActivity(intent) }.onFailure {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        message = "Não foi possível abrir o navegador. Acesse TODDYNDOSVRAU/T.A.S.K no GitHub.",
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
                                                        message = "Obtainium não encontrado; abrindo obtainium.json para atualização automática pelo GitHub.",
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

                    // Fixed T.A.L. Signature Footer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 18.dp),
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
