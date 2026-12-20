// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.TalColors
import helium314.keyboard.latin.utils.TalInter
import helium314.keyboard.latin.utils.TalJetBrainsMono
import helium314.keyboard.latin.utils.TalSpaceGrotesk
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.latin.utils.previewDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * HIG Onboarding Wizard on T.A.L. v1.2 identity:
 * - Centered Adaptive Matrix identity badge + calm Large Title
 * - Capsule step progress bar (1 · 2 · 3)
 * - Inset Grouped step card + full-width 48 dp HIG capsule CTA
 */
@Composable
fun WelcomeWizard(
    close: () -> Unit,
    finish: () -> Unit
) {
    val ctx = LocalContext.current
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    fun determineStep(): Int = when {
        !UncachedInputMethodManagerUtils.isThisImeEnabled(ctx, imm) -> 0
        !UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm) -> 2
        else -> 3
    }
    var step by rememberSaveable { mutableIntStateOf(determineStep()) }
    val scope = rememberCoroutineScope { Dispatchers.IO }
    LaunchedEffect(step) {
        if (step == 2) {
            scope.launch {
                while (step == 2 && !UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm)) {
                    delay(50)
                }
                step = 3
            }
        }
    }
    val appName = stringResource(ctx.applicationInfo.labelRes)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        step = determineStep()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HigTokens.ScreenMargin, vertical = HigTokens.SectionGap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Identity hero
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Surface(
                    color = TalColors.AbsoluteBlack,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.size(96.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = "Logo T.A.S.K.",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    text = appName,
                    fontFamily = TalSpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Teclado inteligente 100% offline com Dynamic Tap adaptativo por tecla.",
                    fontFamily = TalInter,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Step content
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (fadeIn(tween(240, easing = HigTokens.DecelEase)) +
                        slideInHorizontally(tween(240, easing = HigTokens.DecelEase)) { it / 6 }) togetherWith
                        (fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { -it / 6 })
                },
                label = "higOnboardingStep",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = HigTokens.SectionGap)
            ) { currentStep ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(HigTokens.ItemGap)
                ) {
                    if (currentStep > 0) {
                        HigStepIndicator(activeStep = currentStep)
                    }

                    when (currentStep) {
                        0 -> {
                            HigInsetGroupedSection(header = "Destaques") {
                                HigOnboardingHighlightRow(
                                    iconRes = R.drawable.ic_settings_dynamic_tap,
                                    title = "Dynamic Tap por tecla",
                                    body = "Aprende onde seu polegar toca e expande cada tecla na direção certa."
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigOnboardingHighlightRow(
                                    iconRes = R.drawable.ic_dictionary,
                                    title = "Aprende na 1ª correção",
                                    body = "Nomes e gírias revertidos com Backspace são gravados imediatamente."
                                )
                                HigInsetDivider(hasLeadingIcon = true)
                                HigOnboardingHighlightRow(
                                    iconRes = R.drawable.ic_settings_about,
                                    title = "Privacidade absoluta",
                                    body = "Zero permissão de internet, zero telemetria externa, 100% local."
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            HigPrimaryButton(
                                text = stringResource(R.string.setup_start_action),
                                onClick = { step = 1 },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        1 -> {
                            HigInsetGroupedSection(header = "Passo 1 de 3") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.setup_step1_title, appName),
                                        fontFamily = TalSpaceGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.setup_step1_instruction, appName),
                                        fontFamily = TalInter,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HigPrimaryButton(
                                text = stringResource(R.string.setup_step1_action),
                                onClick = {
                                    val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                                        .addCategory(Intent.CATEGORY_DEFAULT)
                                    launcher.launch(intent)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        2 -> {
                            HigInsetGroupedSection(header = "Passo 2 de 3") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.setup_step2_title, appName),
                                        fontFamily = TalSpaceGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.setup_step2_instruction, appName),
                                        fontFamily = TalInter,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HigPrimaryButton(
                                text = stringResource(R.string.setup_step2_action),
                                onClick = imm::showInputMethodPicker,
                                modifier = Modifier.fillMaxWidth()
                            )
                            HigSecondaryButton(
                                text = stringResource(R.string.setup_step3_action),
                                onClick = close,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        else -> {
                            HigInsetGroupedSection(header = "Passo 3 de 3") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.setup_step3_title),
                                        fontFamily = TalSpaceGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.setup_step3_instruction, appName),
                                        fontFamily = TalInter,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HigPrimaryButton(
                                text = stringResource(R.string.setup_step3_action),
                                onClick = close,
                                modifier = Modifier.fillMaxWidth()
                            )
                            HigSecondaryButton(
                                text = stringResource(R.string.setup_finish_action),
                                onClick = finish,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Text(
                text = "MADE BY T.A.L.",
                fontFamily = TalJetBrainsMono,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
    }
}

@Composable
private fun HigStepIndicator(activeStep: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..3) {
            val active = i == activeStep
            val completed = i < activeStep
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            active || completed -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$i",
                    fontFamily = TalJetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (active || completed) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (i < 3) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(2.dp)
                        .background(
                            if (i < activeStep) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                )
            }
        }
    }
}

@Composable
private fun HigOnboardingHighlightRow(
    iconRes: Int,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(HigTokens.IconBadgeSize)
                .clip(HigTokens.InnerShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(HigTokens.IconSize)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = TalInter,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                fontFamily = TalInter,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Preview
@Composable
private fun PreviewWizard() {
    Theme(previewDark) {
        WelcomeWizard(close = {}, finish = {})
    }
}
