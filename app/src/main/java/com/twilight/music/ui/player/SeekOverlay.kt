package com.twilight.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val STEP_MS = 10_000L

/** One double-tap burst: which side, and how many seconds in total so far. */
private data class SeekHint(val forward: Boolean, val seconds: Int, val tap: Int)

/**
 * Double-tap the left half to go back 10 s, the right half to go forward 10 s.
 * Quick repeated double-taps on the same side add up, and a bubble shows the total.
 */
@Composable
fun BoxScope.DoubleTapSeek(enabled: Boolean, onSeek: (deltaMs: Long) -> Unit) {
    var hint by remember { mutableStateOf<SeekHint?>(null) }
    val seek by rememberUpdatedState(onSeek)

    // Hide the bubble shortly after the last double-tap.
    LaunchedEffect(hint?.tap) {
        if (hint != null) {
            delay(800)
            hint = null
        }
    }

    Box(
        Modifier
            .matchParentSize()
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { offset ->
                            val forward = offset.x > size.width / 2f
                            seek(if (forward) STEP_MS else -STEP_MS)
                            val previous = hint
                            hint = if (previous != null && previous.forward == forward) {
                                previous.copy(seconds = previous.seconds + 10, tap = previous.tap + 1)
                            } else {
                                SeekHint(forward, 10, (previous?.tap ?: 0) + 1)
                            }
                        })
                    }
                } else {
                    Modifier
                },
            ),
    )

    val current = hint
    SeekBubble(visible = current != null && !current.forward, forward = false, seconds = current?.seconds ?: 10)
    SeekBubble(visible = current != null && current.forward, forward = true, seconds = current?.seconds ?: 10)
}

@Composable
private fun BoxScope.SeekBubble(visible: Boolean, forward: Boolean, seconds: Int) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(250)),
        modifier = Modifier
            .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
            .fillMaxWidth(0.5f)
            .fillMaxHeight(),
    ) {
        // Shade over the whole height of that half: darkest at the cover's edge, clear toward the middle.
        val shade = Color.Black.copy(alpha = 0.55f)
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        if (forward) listOf(Color.Transparent, shade) else listOf(shade, Color.Transparent),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    if (forward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
                AnimatedContent(targetState = seconds, label = "seconds") { s ->
                    Text(
                        stringResource(if (forward) R.string.seek_forward else R.string.seek_back, s),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
