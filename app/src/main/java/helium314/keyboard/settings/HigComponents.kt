// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.TalInter
import helium314.keyboard.latin.utils.TalJetBrainsMono
import helium314.keyboard.latin.utils.TalSpaceGrotesk
import kotlin.math.roundToInt

/**
 * T.A.S.K. v4.0.0 — Unified HIG × T.A.L. v1.2 Fluid Design System.
 *
 * Implements HIG layout, navigation bars, inset-grouped lists, translucent chrome,
 * capsule toggles, segmented controls, search fields, sliders with accessible steppers,
 * and critically-damped spring physics strictly on T.A.L. v1.2 tokens & 2x Grid.
 */
object HigTokens {
    val ScreenMargin = 24.dp
    val GroupRadius = 12.dp
    val InnerRadius = 6.dp
    val PillRadius = 12.dp
    val RowMinHeight = 48.dp
    val RowPadH = 12.dp
    val RowPadV = 12.dp
    val SectionGap = 24.dp
    val ItemGap = 12.dp
    val SmallGap = 6.dp
    val IconBadgeSize = 36.dp
    val IconSize = 24.dp
    val Hairline = 0.5.dp

    val GroupShape = RoundedCornerShape(GroupRadius)
    val InnerShape = RoundedCornerShape(InnerRadius)
    val PillShape = RoundedCornerShape(PillRadius)
    val DialogShape = RoundedCornerShape(24.dp)

    // Critically damped springs (zeta = 1.0): zero overshoot, velocity-preserving mid-flight interruption
    val QuickSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 986.96f // T = 0.20s
    )
    val StandardSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 438.65f // T = 0.30s
    )
    val QuickDpSpring = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 986.96f
    )
    val DecelEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1.0f)
}

/**
 * First-frame pointer acknowledgment rendered strictly in graphicsLayer (zero layout churn).
 */
fun Modifier.higPressFeedback(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = HigTokens.QuickSpring,
        label = "higPressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * HIG Translucent Inline Navigation Bar paired with a collapsing Large Navigation Title.
 * Scroll offset drives inline title alpha and bottom hairline chrome strictly in graphicsLayer.
 */
@Composable
fun HigNavigationScaffold(
    inlineTitle: String,
    scrollState: ScrollState? = null,
    onClickBack: (() -> Unit)? = null,
    backLabel: String? = null,
    trailingActions: @Composable RowScope.() -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    headerExtra: @Composable (ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val collapseThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    val rawCollapse = if (scrollState == null) 1f else (scrollState.value / collapseThresholdPx).coerceIn(0f, 1f)
    val collapseProgress by animateFloatAsState(
        targetValue = rawCollapse,
        animationSpec = HigTokens.QuickSpring,
        label = "higNavCollapse"
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            if (snackbarHostState != null) {
                SnackbarHost(hostState = snackbarHostState)
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Translucent HIG top navigation chrome
            val chromeAlpha = 0.88f + 0.08f * collapseProgress
            Surface(
                color = if (collapseProgress > 0.05f) {
                    MaterialTheme.colorScheme.surface.copy(alpha = chromeAlpha)
                } else {
                    MaterialTheme.colorScheme.background
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 12.dp)
                    ) {
                        if (onClickBack != null) {
                            HigBackButton(
                                label = backLabel,
                                onClick = onClickBack,
                                modifier = Modifier.align(Alignment.CenterStart)
                            )
                        }

                        Text(
                            text = inlineTitle,
                            fontFamily = TalSpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 64.dp)
                                .graphicsLayer { alpha = collapseProgress }
                        )

                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            content = trailingActions
                        )
                    }

                    if (headerExtra != null) {
                        headerExtra()
                    }

                    HorizontalDivider(
                        thickness = HigTokens.Hairline,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f * collapseProgress)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                content = content
            )
        }
    }
}

/**
 * HIG Leading Navigation Back Control (chevron + optional parent title, >= 48 dp touch target).
 */
@Composable
fun HigBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(HigTokens.InnerShape)
            .higPressFeedback(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_left),
            contentDescription = label ?: "Voltar",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontFamily = TalInter,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * HIG Large Title block placed at the top of scrollable content; fades smoothly as it scrolls under chrome.
 */
@Composable
fun HigLargeTitleHeader(
    title: String,
    subtitle: String? = null,
    scrollState: ScrollState? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fadePx = with(LocalDensity.current) { 40.dp.toPx() }
    val alphaVal = if (scrollState == null) 1f else (1f - scrollState.value / fadePx).coerceIn(0f, 1f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = alphaVal },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HigTokens.ItemGap)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = TalSpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.02).sp,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = TalInter,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * HIG Inset Grouped Section: calm uppercase header, continuous rounded elevated surface with
 * subtle 0.5 dp hairline edge, and optional explanatory footer.
 */
@Composable
fun HigInsetGroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header.uppercase(),
                fontFamily = TalJetBrainsMono,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.04.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                    .semantics { heading() }
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = HigTokens.GroupShape,
            border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                fontFamily = TalInter,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp)
            )
        }
    }
}

/**
 * HIG Inset Hairline Divider: 0.5 dp separator indented past the leading icon badge when present.
 */
@Composable
fun HigInsetDivider(
    hasLeadingIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    HorizontalDivider(
        modifier = modifier.padding(start = if (hasLeadingIcon) 60.dp else 12.dp),
        thickness = HigTokens.Hairline,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    )
}

/**
 * HIG Disclosure Chevron (trailing right indicator).
 */
@Composable
fun HigDisclosureChevron(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_arrow_left),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
            .size(18.dp)
            .rotate(180f)
    )
}

/**
 * HIG Settings Navigation Row: 36 dp continuous-corner icon badge (24 dp glyph centered),
 * clear title/subtitle hierarchy, optional trailing value readout, and disclosure chevron.
 */
@Composable
fun HigNavigationRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingValue: String? = null,
    @DrawableRes iconRes: Int? = null,
    accentIcon: Boolean = true,
    showChevron: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HigTokens.RowMinHeight)
            .higPressFeedback(interactionSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = HigTokens.RowPadH, vertical = HigTokens.RowPadV)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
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
                    tint = if (accentIcon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(HigTokens.IconSize)
                )
            }
            Spacer(Modifier.width(HigTokens.ItemGap))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = TalInter,
                fontWeight = FontWeight.Medium,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = TalInter,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingValue,
                fontFamily = TalJetBrainsMono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            Spacer(Modifier.width(6.dp))
            HigDisclosureChevron()
        }
    }
}

/**
 * HIG Capsule Switch (51x31 dp physical pill inside 48 dp touch target) with critically-damped
 * spring thumb slide and authentic HIG press-stretch elongation.
 */
@Composable
fun HigToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val trackWidth = 51.dp
    val trackHeight = 31.dp
    val thumbDiameter = 27.dp
    val thumbPadding = 2.dp
    val thumbWidth by animateDpAsState(
        targetValue = if (isPressed && enabled) 32.dp else thumbDiameter,
        animationSpec = HigTokens.QuickDpSpring,
        label = "higToggleStretch"
    )
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = HigTokens.QuickSpring,
        label = "higToggleSlide"
    )

    val activeTrack = MaterialTheme.colorScheme.primary
    val inactiveTrack = MaterialTheme.colorScheme.surfaceContainerHighest
    val trackColor = if (checked) activeTrack else inactiveTrack
    val thumbColor = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    val density = LocalDensity.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .width(trackWidth)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "Ativado" else "Desativado"
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = trackWidth, height = trackHeight)
                .clip(CircleShape)
                .background(trackColor)
                .border(
                    width = HigTokens.Hairline,
                    color = if (checked) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                    shape = CircleShape
                )
        ) {
            val maxTravelPx = with(density) { (trackWidth - thumbWidth - thumbPadding * 2).toPx().coerceAtLeast(0f) }
            val padPx = with(density) { thumbPadding.toPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((padPx + maxTravelPx * progress).roundToInt(), 0) }
                    .size(width = thumbWidth, height = thumbDiameter)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * HIG Toggle Row: title + optional subtitle + trailing HigToggle with full-row tap support.
 */
@Composable
fun HigToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HigTokens.RowMinHeight)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(horizontal = HigTokens.RowPadH, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = HigTokens.ItemGap)) {
            Text(
                text = title,
                fontFamily = TalInter,
                fontWeight = FontWeight.Medium,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = TalInter,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        HigToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

/**
 * HIG Segmented Control: capsule container, spring-sliding elevated thumb (respecting T.A.L. <= 5%
 * accent budget), and subtle vertical hairline separators between inactive segments.
 */
@Composable
fun HigSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = labels.size.coerceAtLeast(1)
    val clampedIndex = selectedIndex.coerceIn(0, count - 1)
    val animatedIndex by animateFloatAsState(
        targetValue = clampedIndex.toFloat(),
        animationSpec = HigTokens.StandardSpring,
        label = "higSegmentedThumb"
    )
    val haptic = LocalHapticFeedback.current

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = HigTokens.PillShape,
        border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(HigTokens.RowMinHeight)
                .padding(4.dp)
        ) {
            val segmentWidthPx = constraints.maxWidth.toFloat() / count
            val segmentWidthDp = maxWidth / count

            // Elevated physical HIG thumb (neutral surface with subtle accent hairline / high-contrast text)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .offset { IntOffset((animatedIndex * segmentWidthPx).roundToInt(), 0) }
                    .width(segmentWidthDp)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                labels.forEachIndexed { idx, label ->
                    val selected = idx == clampedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .higPressFeedback(interactionSource, pressedScale = 0.96f)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(idx)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontFamily = TalJetBrainsMono,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    // Subtle HIG hairline separator between inactive adjacent segments
                    if (idx < count - 1) {
                        val showSep = idx != clampedIndex && (idx + 1) != clampedIndex
                        Box(
                            modifier = Modifier
                                .width(HigTokens.Hairline)
                                .height(18.dp)
                                .graphicsLayer { alpha = if (showSep) 0.45f else 0f }
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                }
            }
        }
    }
}

/**
 * HIG Capsule Search Field with leading search icon, clear button, and animated Cancel button.
 */
@Composable
fun HigSearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    showCancel: Boolean = false,
    onCancel: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = HigTokens.PillShape,
            border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.sym_keyboard_search_lxx),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontFamily = TalInter,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {}),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    )
                }
                if (value.text.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onValueChange(TextFieldValue())
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Limpar",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showCancel && onCancel != null,
            enter = fadeIn(tween(160)) + expandHorizontally(),
            exit = fadeOut(tween(120)) + shrinkHorizontally()
        ) {
            Text(
                text = "Cancelar",
                fontFamily = TalInter,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(HigTokens.InnerShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCancel?.invoke()
                    }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
        }
    }
}

/**
 * HIG Slider with accessible 48 dp steppers (WCAG 2.5.7) and double-tap reset to default.
 */
@Composable
fun HigSliderControl(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    stepAmount: Float = ((valueRange.endInclusive - valueRange.start) / 20f).coerceAtLeast(0.01f),
    steps: Int = 0,
    onResetDefault: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(onResetDefault) {
                    if (onResetDefault != null) {
                        detectTapGestures(onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onResetDefault()
                        })
                    }
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = valueLabel,
                fontFamily = TalJetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.primary
            )
            if (onResetDefault != null) {
                Text(
                    text = "Toque duplo p/ padrão",
                    fontFamily = TalInter,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HigStepperCircle(
                symbol = "−",
                contentDescription = "Diminuir",
                enabled = value > valueRange.start,
                onClick = {
                    val next = (value - stepAmount).coerceIn(valueRange.start, valueRange.endInclusive)
                    onValueChange(next)
                    onValueChangeFinished()
                }
            )
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = valueRange,
                steps = steps.coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.onSurface,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier.weight(1f)
            )
            HigStepperCircle(
                symbol = "+",
                contentDescription = "Aumentar",
                enabled = value < valueRange.endInclusive,
                onClick = {
                    val next = (value + stepAmount).coerceIn(valueRange.start, valueRange.endInclusive)
                    onValueChange(next)
                    onValueChangeFinished()
                }
            )
        }
    }
}

@Composable
private fun HigStepperCircle(
    symbol: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .higPressFeedback(interactionSource, pressedScale = 0.92f)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = CircleShape,
            border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = symbol,
                    fontFamily = TalJetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * HIG Primary Filled Capsule Button (48 dp height, high contrast, spring press scale).
 */
@Composable
fun HigPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = HigTokens.PillShape,
        modifier = modifier
            .height(HigTokens.RowMinHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .higPressFeedback(interactionSource)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontFamily = TalInter,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * HIG Tinted / Secondary Capsule Button (48 dp height, surfaceVariant fill, hairline edge).
 */
@Composable
fun HigSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = HigTokens.PillShape,
        border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .height(HigTokens.RowMinHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .higPressFeedback(interactionSource)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(if (destructive) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontFamily = TalInter,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = if (destructive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * HIG Tabular Metric Row for Engineering diagnostics (zero overlap, JetBrains Mono values).
 */
@Composable
fun HigMetricRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HigTokens.RowPadH, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = TalInter,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Text(
            text = value,
            fontFamily = TalJetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
