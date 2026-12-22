package com.twilight.music.ui.settings

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.twilight.music.R
import com.twilight.music.ui.components.GlassBottomSheet
import com.twilight.music.ui.theme.colorCode
import com.twilight.music.ui.theme.parseColorCode
import com.twilight.music.ui.theme.singleColorScheme
import kotlinx.coroutines.launch

/**
 * Pick any single color for the app. The panel wears the theme made from the color being picked, so it
 * previews itself while you drag.
 */
@Composable
fun ColorPickerSheet(initial: Color, onPick: (Color) -> Unit, onDismiss: () -> Unit) {
    val start = remember { FloatArray(3).also { AndroidColor.colorToHSV(initial.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    var brightness by remember { mutableFloatStateOf(start[2]) }
    val color = Color.hsv(hue, saturation, brightness)
    // What's typed in the code field; null while it simply follows the color.
    var typed by remember { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var touching by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    MaterialTheme(
        colorScheme = remember(color, dark) { singleColorScheme(color, dark) },
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
    ) {
        GlassBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, gesturesEnabled = !touching) {
            Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
                Text(stringResource(R.string.custom_color), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))

                // Left to right: grey to colorful. Top to bottom: bright to dark.
                val areaLabel = stringResource(R.string.color_area)
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(MaterialTheme.shapes.large)
                        .semantics { contentDescription = areaLabel }
                        .dragPosition({ touching = it }) { x, y ->
                            saturation = x
                            brightness = 1f - y
                            typed = null
                        },
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val r = 13.dp.toPx()
                    thumb(Offset(size.width * saturation, size.height * (1f - brightness)), r, color)
                }
                Spacer(Modifier.height(16.dp))

                val hueLabel = stringResource(R.string.color_hue)
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = hueLabel }
                        .dragPosition({ touching = it }) { x, _ ->
                            hue = x * 360f
                            typed = null
                        },
                ) {
                    drawRect(Brush.horizontalGradient(HueStops))
                    thumb(Offset(size.width * hue / 360f, size.height / 2), 13.dp.toPx(), Color.hsv(hue, 1f, 1f))
                }
                Spacer(Modifier.height(20.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f), CircleShape),
                    )
                    Spacer(Modifier.width(16.dp))
                    val invalid = typed?.let { parseColorCode(it) == null } == true
                    OutlinedTextField(
                        value = typed ?: colorCode(color),
                        onValueChange = { text ->
                            typed = text.take(7)
                            parseColorCode(text)?.let {
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(it.toArgb(), hsv)
                                // A grey has no hue of its own: leave the bar where it is.
                                if (hsv[1] > 0f) hue = hsv[0]
                                saturation = hsv[1]
                                brightness = hsv[2]
                            }
                        },
                        label = { Text(stringResource(R.string.color_code)) },
                        isError = invalid,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        // Slide away first, then recolor the app, so the slide isn't interrupted.
                        scope.launch { sheetState.hide() }.invokeOnCompletion { onPick(color); onDismiss() }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text(stringResource(R.string.color_use), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

private val HueStops = List(7) { Color.hsv((it * 60f) % 360f, 1f, 1f) }

private fun DrawScope.thumb(at: Offset, radius: Float, color: Color) {
    // Kept fully inside, so it's never cut off at the edges.
    val center = Offset(at.x.coerceIn(radius, size.width - radius), at.y.coerceIn(radius, size.height - radius))
    drawCircle(Color.Black.copy(alpha = 0.25f), radius + 1.dp.toPx(), center)
    drawCircle(Color.White, radius, center)
    drawCircle(color, radius - 3.dp.toPx(), center)
}

/** Reports where the finger is, as 0..1 across and down, from the first touch until it lifts. */
@Composable
private fun Modifier.dragPosition(onTouching: (Boolean) -> Unit, onPosition: (Float, Float) -> Unit): Modifier {
    val touching by rememberUpdatedState(onTouching)
    val position by rememberUpdatedState(onPosition)
    return pointerInput(Unit) {
        fun report(p: Offset) = position((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            touching(true)
            try {
                report(down.position)
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    change.consume()
                    report(change.position)
                }
            } finally {
                touching(false)
            }
        }
    }
}
