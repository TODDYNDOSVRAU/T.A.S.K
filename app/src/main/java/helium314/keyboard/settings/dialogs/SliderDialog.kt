// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.dialogs

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.HigSliderControl

@Composable
fun SliderDialog(
    onDismissRequest: () -> Unit,
    onDone: (Float) -> Unit,
    initialValue: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    showDefault: Boolean = false,
    onDefault: () -> Unit = { },
    onValueChanged: (Float) -> Unit = { },
    title: (@Composable () -> Unit)? = null,
    intermediateSteps: Int? = null,
    positionString: (@Composable (Float) -> String) = { it.toString() },
) {
    var sliderPosition by remember { mutableFloatStateOf(initialValue) }
    val stepAmount = remember(range, intermediateSteps) {
        val span = (range.endInclusive - range.start).coerceAtLeast(0.01f)
        if (intermediateSteps != null && intermediateSteps > 0) {
            span / (intermediateSteps + 1)
        } else {
            span / 20f
        }
    }

    ThreeButtonAlertDialog(
        onDismissRequest = onDismissRequest,
        neutralButtonText = if (showDefault) stringResource(R.string.button_default) else null,
        onNeutral = { onDismissRequest(); onDefault() },
        onConfirmed = { onDone(sliderPosition) },
        modifier = modifier,
        title = title,
        content = {
            HigSliderControl(
                value = sliderPosition,
                valueRange = range,
                valueLabel = positionString(sliderPosition),
                onValueChange = { sliderPosition = it },
                onValueChangeFinished = { onValueChanged(sliderPosition) },
                stepAmount = stepAmount,
                steps = intermediateSteps ?: 0,
                onResetDefault = if (showDefault) {
                    {
                        onDismissRequest()
                        onDefault()
                    }
                } else null
            )
        },
    )
}

@Preview
@Composable
private fun PreviewSliderDialog() {
    Theme(previewDark) {
        SliderDialog(
            onDismissRequest = { },
            onDone = { },
            initialValue = 100f,
            range = 0f..500f,
            title = { Text("Ajuste") },
            showDefault = true
        )
    }
}
