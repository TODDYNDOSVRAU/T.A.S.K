// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tal.task.TaskHitboxBridge
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.TalColors
import helium314.keyboard.latin.utils.TalInter
import helium314.keyboard.latin.utils.TalJetBrainsMono
import helium314.keyboard.latin.utils.TalSpaceGrotesk
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.HigInsetDivider
import helium314.keyboard.settings.HigInsetGroupedSection
import helium314.keyboard.settings.HigLargeTitleHeader
import helium314.keyboard.settings.HigMetricRow
import helium314.keyboard.settings.HigNavigationRow
import helium314.keyboard.settings.HigNavigationScaffold
import helium314.keyboard.settings.HigSearchField
import helium314.keyboard.settings.HigTokens
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.higPressFeedback
import helium314.keyboard.settings.initPreview
import kotlinx.coroutines.delay

/**
 * T.A.S.K. v4.8.0 — Slim Hierarchical Settings Root (HIG Inset-Grouped Folders × T.A.L. v1.2).
 *
 * Single quiet root list with live reactive preference summaries:
 * - Collapsing large title + inline capsule search (zero duplicate header during search)
 * - Compact identity card with 1-tap expandable keyboard tester
 * - 7 zero-overlap category folders organized in 3 organic blocks (Teclado, Escrita, Sistema)
 */
@Composable
fun MainSettingsScreen(
    onClickThemeAndStyle: () -> Unit,
    onClickKeysAndLayout: () -> Unit,
    onClickLanguagesAndDicts: () -> Unit,
    onClickTypingAndCorrection: () -> Unit,
    onClickDynamicTap: () -> Unit,
    onClickAdvanced: () -> Unit,
    onClickUpdatesAndAbout: () -> Unit,
    onClickBack: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.prefs() }
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val lifecycleOwner = LocalLifecycleOwner.current

    val settingsActivity = remember(context) { context.getActivity() as? SettingsActivity }
    val prefTick = settingsActivity?.prefChanged?.collectAsState()?.value ?: 0
    var resumeTick by remember { mutableIntStateOf(0) }
    var playgroundExpanded by rememberSaveable { mutableStateOf(false) }
    var testInput by rememberSaveable { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf(TextFieldValue()) }
    val playgroundFocus = remember { FocusRequester() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(playgroundExpanded) {
        if (playgroundExpanded) {
            delay(140)
            runCatching { playgroundFocus.requestFocus() }
        }
    }

    BackHandler(enabled = searchQuery.text.isNotEmpty()) {
        searchQuery = TextFieldValue()
    }

    val stateKey = prefTick * 31 + resumeTick
    val activeThemeSummary = remember(stateKey) {
        resolveActiveThemeSummary(prefs)
    }
    val heightScale = remember(stateKey) { Settings.readHeightScale(prefs, false, false) }
    val autocorrectOn = remember(stateKey) {
        prefs.getBoolean(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION)
    }
    val bilingualOn = remember(stateKey) {
        prefs.getBoolean(Settings.PREF_MULTILINGUAL_PT_EN, Defaults.PREF_MULTILINGUAL_PT_EN)
    }
    val languageSummary = remember(stateKey) {
        resolveLanguagesSummary(bilingualOn)
    }
    val telemetry = remember(stateKey, testInput) {
        TaskHitboxBridge.getTelemetrySnapshot(context)
    }

    HigNavigationScaffold(
        inlineTitle = "T.A.S.K.",
        scrollState = scrollState
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = HigTokens.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
        ) {
            // 1. Large HIG Navigation Title + inline capsule search directly underneath
            Column(
                modifier = Modifier.padding(top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HigLargeTitleHeader(
                    title = "T.A.S.K.",
                    scrollState = scrollState
                )
                HigSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Buscar ajustes…",
                    showCancel = searchQuery.text.isNotEmpty(),
                    onCancel = { searchQuery = TextFieldValue() }
                )
            }

            if (searchQuery.text.isNotBlank()) {
                val query = searchQuery.text.trim()
                val matches = remember(query) {
                    runCatching { SettingsActivity.settingsContainer.filter(query) }.getOrDefault(emptyList())
                }
                if (matches.isEmpty()) {
                    HigInsetGroupedSection(footer = "Nenhum ajuste encontrado para \"$query\".") {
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
            } else {
                // 2. Compact Identity & 1-Tap Live Keyboard Tester
                HigInsetGroupedSection {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = TalColors.AbsoluteBlack,
                            shape = CircleShape,
                            border = BorderStroke(
                                HigTokens.Hairline,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.size(50.dp)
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
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} · Offline",
                                fontFamily = TalInter,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val testInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .higPressFeedback(testInteraction, pressedScale = 0.94f)
                                .clickable(
                                    interactionSource = testInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playgroundExpanded = !playgroundExpanded
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = if (playgroundExpanded) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = if (playgroundExpanded) "Fechar" else "Testar",
                                    fontFamily = TalInter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (playgroundExpanded) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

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
                                                text = "Digite algo para testar…",
                                                fontFamily = TalInter,
                                                fontSize = 15.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        BasicTextField(
                                            value = testInput,
                                            onValueChange = {
                                                testInput = it
                                                resumeTick++
                                            },
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 17.sp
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
                                    text = "${telemetry.rescuedTaps} resgates · ${telemetry.adaptedKeyCount}/26 teclas · ${telemetry.blockedAutocorrectWords} aprendidas",
                                    fontFamily = TalJetBrainsMono,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 3. Block 1 — Teclado (Visual & Ergonomics)
                HigInsetGroupedSection(header = "Teclado") {
                    HigNavigationRow(
                        title = "Aparência e tema",
                        trailingValue = activeThemeSummary,
                        iconRes = R.drawable.ic_settings_appearance,
                        accentIcon = false,
                        onClick = onClickThemeAndStyle
                    )
                    HigInsetDivider(hasLeadingIcon = true)
                    HigNavigationRow(
                        title = "Teclas e layout",
                        trailingValue = heightScaleDisplayName(heightScale),
                        iconRes = R.drawable.ic_settings_layout,
                        accentIcon = false,
                        onClick = onClickKeysAndLayout
                    )
                }

                // 4. Block 2 — Escrita (Languages, Correction & Dynamic Tap)
                HigInsetGroupedSection(header = "Escrita") {
                    HigNavigationRow(
                        title = "Idiomas e dicionários",
                        trailingValue = languageSummary,
                        iconRes = R.drawable.ic_settings_languages,
                        accentIcon = false,
                        onClick = onClickLanguagesAndDicts
                    )
                    HigInsetDivider(hasLeadingIcon = true)
                    HigNavigationRow(
                        title = "Escrita e correção",
                        trailingValue = if (autocorrectOn) "Ativo" else "Inativo",
                        iconRes = R.drawable.ic_settings_correction,
                        accentIcon = false,
                        onClick = onClickTypingAndCorrection
                    )
                    HigInsetDivider(hasLeadingIcon = true)
                    HigNavigationRow(
                        title = "Dynamic Tap",
                        trailingValue = if (telemetry.adaptiveEnabled) "Ativo" else "Inativo",
                        iconRes = R.drawable.ic_settings_dynamic_tap,
                        accentIcon = true, // Single focal T.A.L. accent badge (<=5% rule)
                        onClick = onClickDynamicTap
                    )
                }

                // 5. Block 3 — Sistema (Advanced, Backup & Offline Updates)
                HigInsetGroupedSection(header = "Sistema") {
                    HigNavigationRow(
                        title = "Avançado e backup",
                        iconRes = R.drawable.ic_settings_preferences,
                        accentIcon = false,
                        onClick = onClickAdvanced
                    )
                    HigInsetDivider(hasLeadingIcon = true)
                    HigNavigationRow(
                        title = "Sobre e atualizações",
                        trailingValue = "v${BuildConfig.VERSION_NAME}",
                        iconRes = R.drawable.ic_settings_about,
                        accentIcon = false,
                        onClick = onClickUpdatesAndAbout
                    )
                }

                // 6. T.A.L. Official Signature Footer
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
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

internal fun resolveLanguagesSummary(bilingualOn: Boolean): String {
    if (bilingualOn) return "PT · EN"
    val codes = runCatching {
        SubtypeSettings.getEnabledSubtypes(true)
            .map { it.locale().language.uppercase() }
            .distinct()
            .take(2)
    }.getOrDefault(emptyList())
    return if (codes.isEmpty()) "PT" else codes.joinToString(" · ")
}

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            MainSettingsScreen({}, {}, {}, {}, {}, {}, {}, {})
        }
    }
}
