// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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
 * T.A.S.K. v4.1.0 — Modern Liquid Glass HIG × T.A.L. v1.2 Design System.
 *
 * Implements the cardinal HIG separation of Control vs. Content:
 * - Content lives on clean, borderless 24 dp concentric Inset Grouped surfaces.
 * - Navigation & primary controls float on refractive Liquid Glass capsules with specular top rims,
 *   critically-damped spring physics (zeta = 1.0), and one-handed thumb ergonomics.
 */
object HigTokens {
    val ScreenMargin = 20.dp
    val GroupRadius = 24.dp          // Concentric outer HIG section radius (T.A.L. 2x chain)
    val InnerRadius = 12.dp          // Concentric inner radius (24 - 12 = 12 dp)
    val SmallRadius = 6.dp
    val RowMinHeight = 52.dp
    val RowPadH = 16.dp
    val RowPadV = 12.dp
    val SectionGap = 24.dp
    val ItemGap = 12.dp
    val SmallGap = 6.dp
    val IconBadgeSize = 32.dp
    val IconSize = 18.dp
    val Hairline = 0.5.dp
    val FloatingBarHeight = 60.dp
    val FloatingBarClearance = 116.dp

    val GroupShape = RoundedCornerShape(GroupRadius)
    val InnerShape = RoundedCornerShape(InnerRadius)
    val BadgeShape = RoundedCornerShape(8.dp)
    val PillShape = CircleShape
    val DialogShape = RoundedCornerShape(24.dp)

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

fun Modifier.higPressFeedback(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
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
 * Refractive Liquid Glass floating capsule container (strictly on T.A.L. v1.2 palette tokens):
 * translucent frosted gradient fill + luminous top-to-bottom specular rim + soft elevation.
 */
@Composable
fun HigLiquidGlassCapsule(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = CircleShape,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surfaceFill = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
    }
    val subtleEdge = if (isDark) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
    }

    Surface(
        color = surfaceFill,
        shape = shape,
        border = BorderStroke(0.5.dp, subtleEdge),
        shadowElevation = if (isDark) 8.dp else 6.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.clip(shape),
            content = content
        )
    }
}

data class HigTabItem(
    val label: String,
    @DrawableRes val iconRes: Int
)

/**
 * Modern HIG Floating Liquid Glass Bottom Tab Bar + Detached Circular Search Island.
 * Floats above scrolling content with a soft bottom canvas scrim so content peeks underneath.
 */
@Composable
fun HigFloatingTabDock(
    tabs: List<HigTabItem>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    searchActive: Boolean,
    searchQuery: TextFieldValue,
    onSearchQueryChange: (TextFieldValue) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    searchFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val count = tabs.size.coerceAtLeast(1)
    val clamped = selectedIndex.coerceIn(0, count - 1)
    val animatedIndex by animateFloatAsState(
        targetValue = clamped.toFloat(),
        animationSpec = HigTokens.StandardSpring,
        label = "higFloatingTabThumb"
    )
    val haptic = LocalHapticFeedback.current
    val bg = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.28f to bg.copy(alpha = 0.84f),
                    1f to bg
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = HigTokens.ScreenMargin, vertical = 12.dp)
    ) {
        if (searchActive) {
            // Morph into full-width bottom Floating Liquid Glass Search Bar under the user's thumb
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HigLiquidGlassCapsule(
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(HigTokens.FloatingBarHeight)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.sym_keyboard_search_rounded),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.text.isEmpty()) {
                                Text(
                                    text = "Buscar ajustes...",
                                    fontFamily = TalInter,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 18.sp
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {}),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester)
                            )
                        }
                        if (searchQuery.text.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSearchQueryChange(TextFieldValue())
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close_rounded),
                                    contentDescription = "Limpar",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Detached Liquid Glass Dismiss Circle
                val closeInteraction = remember { MutableInteractionSource() }
                HigLiquidGlassCapsule(
                    shape = CircleShape,
                    modifier = Modifier
                        .size(HigTokens.FloatingBarHeight)
                        .higPressFeedback(closeInteraction, pressedScale = 0.92f)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            role = Role.Button
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleSearch(false)
                        }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_rounded),
                        contentDescription = "Fechar busca",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(22.dp)
                    )
                }
            }
        } else {
            // Standard HIG Liquid Glass Floating Tab Capsule + Detached Circular Search Island
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HigLiquidGlassCapsule(
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(HigTokens.FloatingBarHeight)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp)
                    ) {
                        val segPx = constraints.maxWidth.toFloat() / count
                        val segDp = maxWidth / count
                        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

                        // Internal refractive active-tab pill sliding with critically-damped spring
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((animatedIndex * segPx).roundToInt(), 0) }
                                .width(segDp)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    if (isDark) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
                                )
                        )

                        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            tabs.forEachIndexed { idx, tab ->
                                val selected = idx == clamped
                                val itemInteraction = remember { MutableInteractionSource() }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .higPressFeedback(itemInteraction, pressedScale = 0.94f)
                                        .clickable(
                                            interactionSource = itemInteraction,
                                            indication = null,
                                            role = Role.Tab
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(idx)
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(tab.iconRes),
                                        contentDescription = tab.label,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        fontFamily = TalInter,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        lineHeight = 14.sp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Detached HIG Circular Search Island (60x60 dp thumb-reachable glass sphere)
                val searchInteraction = remember { MutableInteractionSource() }
                HigLiquidGlassCapsule(
                    shape = CircleShape,
                    modifier = Modifier
                        .size(HigTokens.FloatingBarHeight)
                        .higPressFeedback(searchInteraction, pressedScale = 0.92f)
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = null,
                            role = Role.Button
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleSearch(true)
                        }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.sym_keyboard_search_rounded),
                        contentDescription = "Buscar",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * HIG Translucent Inline Navigation Bar paired with a collapsing Large Navigation Title.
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
    floatingBottomOverlay: @Composable (BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val collapseThresholdPx = with(LocalDensity.current) { 42.dp.toPx() }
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
                Box(modifier = Modifier.padding(bottom = if (floatingBottomOverlay != null) 76.dp else 0.dp)) {
                    SnackbarHost(hostState = snackbarHostState)
                }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val pinnedTopBar = onClickBack != null || headerExtra != null
            Column(modifier = Modifier.fillMaxSize()) {
                if (pinnedTopBar) {
                    Surface(
                        color = if (collapseProgress > 0.05f) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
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
                                        .padding(horizontal = 76.dp)
                                        .graphicsLayer { alpha = collapseProgress }
                                )

                                Row(
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    content = trailingActions
                                )
                            }

                            if (headerExtra != null) {
                                headerExtra()
                            }

                            HorizontalDivider(
                                thickness = HigTokens.Hairline,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f * collapseProgress)
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.statusBarsPadding())
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    content = content
                )
            }

            // Smooth overlay inline title bar on root tabs (zero 48 dp layout jump on scroll)
            if (!pinnedTopBar && collapseProgress > 0.02f) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f * collapseProgress),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = collapseProgress }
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
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = inlineTitle,
                                fontFamily = TalSpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(
                            thickness = HigTokens.Hairline,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f * collapseProgress)
                        )
                    }
                }
            }

            if (floatingBottomOverlay != null) {
                floatingBottomOverlay()
            }
        }
    }
}

/**
 * HIG Leading Navigation Back Pill (Liquid Glass-style circular/capsule back button).
 */
@Composable
fun HigBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = CircleShape,
        modifier = modifier
            .heightIn(min = 38.dp)
            .higPressFeedback(interactionSource, pressedScale = 0.94f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = if (label.isNullOrBlank()) 8.dp else 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_left_rounded),
                contentDescription = label ?: "Voltar",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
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
}

/**
 * Matching 38 dp circular top-bar action button balanced symmetrically with HigBackButton.
 */
@Composable
fun HigTopBarIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = CircleShape,
        modifier = modifier
            .size(38.dp)
            .higPressFeedback(interactionSource, pressedScale = 0.92f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * HIG Large Title block sitting directly on canvas; fades smoothly as it scrolls under top chrome.
 */
@Composable
fun HigLargeTitleHeader(
    title: String,
    subtitle: String? = null,
    scrollState: ScrollState? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fadePx = with(LocalDensity.current) { 38.dp.toPx() }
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
 * HIG Concentric 24 dp Inset Grouped Section (borderless flat elevated content layer).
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
                text = header,
                fontFamily = TalInter,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .semantics { heading() }
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = HigTokens.GroupShape,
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
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
    }
}

/**
 * HIG Inset Hairline Divider: 0.5 dp separator indented past the leading icon badge.
 */
@Composable
fun HigInsetDivider(
    hasLeadingIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    HorizontalDivider(
        modifier = modifier.padding(start = if (hasLeadingIcon) 60.dp else 16.dp),
        thickness = HigTokens.Hairline,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    )
}

/**
 * HIG Disclosure Chevron (trailing right indicator).
 */
@Composable
fun HigDisclosureChevron(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_arrow_left_rounded),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .size(18.dp)
            .rotate(180f)
    )
}

/**
 * HIG Settings Navigation Row: 32 dp tinted squircle icon badge, clean Inter hierarchy,
 * trailing value readout, and rounded disclosure chevron.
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
                    .clip(HigTokens.BadgeShape)
                    .background(
                        if (accentIcon) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (accentIcon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(HigTokens.IconSize)
                )
            }
            Spacer(Modifier.width(12.dp))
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
            Spacer(Modifier.width(4.dp))
            HigDisclosureChevron()
        }
    }
}

/**
 * HIG Capsule Switch (51x31 dp pill inside 48 dp touch target) with critically-damped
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

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // Consistent crisp white thumb in both ON/OFF states with animated Deep Teal track (5.5:1 AA contrast)
    val onTrackColor = if (isDark) Color(0xFF0D6C74) else MaterialTheme.colorScheme.primary
    val trackColor by animateColorAsState(
        targetValue = if (checked) onTrackColor else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(180, easing = HigTokens.DecelEase),
        label = "higToggleTrackColor"
    )
    val thumbColor = Color(0xFFF2F2F0)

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
        ) {
            val maxTravelPx = with(density) { (trackWidth - thumbWidth - thumbPadding * 2).toPx().coerceAtLeast(0f) }
            val padPx = with(density) { thumbPadding.toPx() }
            Surface(
                color = thumbColor,
                shape = CircleShape,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((padPx + maxTravelPx * progress).roundToInt(), 0) }
                    .size(width = thumbWidth, height = thumbDiameter)
            ) {}
        }
    }
}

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
 * HIG Full-Capsule Segmented Control with spring-sliding elevated thumb and fading hairlines.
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
        shape = CircleShape,
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(3.dp)
        ) {
            val segmentWidthPx = constraints.maxWidth.toFloat() / count
            val segmentWidthDp = maxWidth / count
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

            Surface(
                color = if (isDark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surface,
                shape = CircleShape,
                shadowElevation = if (isDark) 2.dp else 3.dp,
                modifier = Modifier
                    .offset { IntOffset((animatedIndex * segmentWidthPx).roundToInt(), 0) }
                    .width(segmentWidthDp)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                labels.forEachIndexed { idx, label ->
                    val selected = idx == clampedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(160, easing = HigTokens.DecelEase),
                        label = "higSegmentLabel"
                    )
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
                            fontFamily = TalInter,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    if (idx < count - 1) {
                        val showSep = idx != clampedIndex && (idx + 1) != clampedIndex
                        Box(
                            modifier = Modifier
                                .width(HigTokens.Hairline)
                                .height(16.dp)
                                .graphicsLayer { alpha = if (showSep) 0.40f else 0f }
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                }
            }
        }
    }
}

/**
 * HIG Capsule Search Field with clear button and animated Cancel button.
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
            shape = CircleShape,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.sym_keyboard_search_rounded),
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
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onValueChange(TextFieldValue())
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close_rounded),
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
                    .clip(CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCancel?.invoke()
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
    }
}

/**
 * HIG Slider with accessible 48 dp steppers (WCAG 2.5.7) and double-tap reset.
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
        shape = CircleShape,
        modifier = modifier
            .height(48.dp)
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
                .padding(horizontal = 20.dp),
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
        shape = CircleShape,
        modifier = modifier
            .height(48.dp)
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
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontFamily = TalInter,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (destructive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HigMetricRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HigTokens.RowPadH, vertical = 12.dp)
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

/**
 * HIG 2x2 Dashboard Stat Tile (24 dp concentric card with bold 24 sp JetBrains Mono readout).
 */
@Composable
fun HigMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = HigTokens.GroupShape,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                fontFamily = TalJetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontFamily = TalInter,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
