/*
 * Copyright (C) 2021 The Android Open Source Project
 * parts taken from Material3 AlertDialog.kt
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */
package helium314.keyboard.settings.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import helium314.keyboard.latin.utils.TalInter
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.HigTokens

/**
 * HIG Modal Alert / Sheet Dialog on T.A.L. v1.2 tokens:
 * - 24 dp continuous rounded container with 0.5 dp hairline edge
 * - Centered Space Grotesk title, calm body measure, 0.5 dp hairline action separators
 * - 48 dp full-bleed HIG action buttons (side-by-side for 2 actions, stacked for 3 actions)
 */
@Composable
fun ThreeButtonAlertDialog(
    onDismissRequest: () -> Unit,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    title: @Composable (() -> Unit)? = null,
    content: @Composable (() -> Unit)? = null,
    scrollContent: Boolean = false,
    onNeutral: () -> Unit = { },
    checkOk: () -> Boolean = { true },
    confirmButtonText: String? = stringResource(android.R.string.ok),
    cancelButtonText: String = stringResource(android.R.string.cancel),
    neutralButtonText: String? = null,
    reducePadding: Boolean = false,
    properties: DialogProperties = DialogProperties()
) {
    val haptic = LocalHapticFeedback.current
    val okEnabled = checkOk()
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        Box(
            modifier = modifier.widthIn(min = 280.dp, max = 520.dp),
            propagateMinConstraints = true
        ) {
            Surface(
                shape = HigTokens.DialogShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = contentColorFor(MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(HigTokens.Hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(weight = 1f, fill = false)
                            .padding(
                                horizontal = if (reducePadding) 12.dp else 20.dp,
                                vertical = if (reducePadding) 12.dp else 18.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        title?.let {
                            CompositionLocalProvider(
                                LocalTextStyle provides MaterialTheme.typography.titleMedium.copy(
                                    textAlign = TextAlign.Center
                                )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = if (reducePadding) 8.dp else 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    title()
                                }
                            }
                        }
                        content?.let {
                            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium) {
                                if (scrollContent) {
                                    val scrollState = rememberScrollState()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(weight = 1f, fill = false)
                                            .verticalScroll(scrollState)
                                    ) {
                                        content()
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(weight = 1f, fill = false)
                                    ) {
                                        content()
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = HigTokens.Hairline,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)
                    )

                    val actionCount = 1 + (if (confirmButtonText != null) 1 else 0) + (if (neutralButtonText != null) 1 else 0)
                    if (actionCount <= 2) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            HigAlertActionCell(
                                text = cancelButtonText,
                                emphasized = false,
                                enabled = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismissRequest()
                                }
                            )
                            if (confirmButtonText != null) {
                                Box(
                                    modifier = Modifier
                                        .width(HigTokens.Hairline)
                                        .height(48.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.40f))
                                )
                                HigAlertActionCell(
                                    text = confirmButtonText,
                                    emphasized = true,
                                    enabled = okEnabled,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onConfirmed()
                                        onDismissRequest()
                                    }
                                )
                            } else if (neutralButtonText != null) {
                                Box(
                                    modifier = Modifier
                                        .width(HigTokens.Hairline)
                                        .height(48.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.40f))
                                )
                                HigAlertActionCell(
                                    text = neutralButtonText,
                                    emphasized = true,
                                    enabled = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNeutral()
                                    }
                                )
                            }
                        }
                    } else {
                        // 3 actions stacked cleanly with 0.5 dp HIG hairlines
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (confirmButtonText != null) {
                                HigAlertActionCell(
                                    text = confirmButtonText,
                                    emphasized = true,
                                    enabled = okEnabled,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onConfirmed()
                                        onDismissRequest()
                                    }
                                )
                                HorizontalDivider(
                                    thickness = HigTokens.Hairline,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)
                                )
                            }
                            if (neutralButtonText != null) {
                                HigAlertActionCell(
                                    text = neutralButtonText,
                                    emphasized = false,
                                    enabled = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNeutral()
                                    }
                                )
                                HorizontalDivider(
                                    thickness = HigTokens.Hairline,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)
                                )
                            }
                            HigAlertActionCell(
                                text = cancelButtonText,
                                emphasized = false,
                                enabled = true,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismissRequest()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HigAlertActionCell(
    text: String,
    emphasized: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = TalInter,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview
@Composable
private fun Preview() {
    Theme(previewDark) {
        ThreeButtonAlertDialog(
            onDismissRequest = {},
            onConfirmed = { },
            content = { Text("hello") },
            title = { Text("title") },
            neutralButtonText = "Default"
        )
    }
}
