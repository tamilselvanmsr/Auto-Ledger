package com.example.ui

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalAppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// The opening animation: two cards slip into the wallet of the app's icon, its clasp closes with a ring, and
// the wallet opens into the app. All times are milliseconds from its start.
private const val LEAVE_AT = 1_650f
private const val LEAVE_MS = 350f
private const val END = LEAVE_AT + LEAVE_MS
private const val STILL_MS = 900L

/** The size of the opening_ drawables, and of a unit in them. The wallet is centered by its middle, (54, 61) in the icon. */
private val PICTURE = 288.dp
private const val UNITS = 151.6f
private const val LEFT = 21.8f
private const val TOP = 14.8f

private val Arrive = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val Overshoot = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)
private val Leave = CubicBezierEasing(0.5f, 0f, 0.2f, 1f)

/** How far the part that starts at [start] and takes [length] has come at [now], from 0 to 1. */
private fun part(now: Float, start: Float, length: Float, easing: Easing = Arrive): Float = easing.transform(((now - start) / length).coerceIn(0f, 1f))

/**
 * Plays the opening animation over [content] if [play], once. [systemScreenGone] tells whether Android's own opening
 * screen has gone, which would hide it. While `opening` is true, [content] must not open windows of its own: they'd cover it.
 */
@Composable
fun OpeningScreen(play: Boolean, systemScreenGone: () -> Boolean, content: @Composable (opening: Boolean) -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var opening by remember { mutableStateOf(play) }
    var appShown by remember { mutableStateOf(!play) }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!opening) return@LaunchedEffect
        // First only the wallet, then the app behind it. The cards wait until that work is done, or they'd be over before anyone saw them.
        repeat(2) { withFrameNanos { } }
        appShown = true
        withTimeoutOrNull(1_500) { snapshotFlow { systemScreenGone() }.first { it } }
        awaitSteadyFrames()
        if (Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) {
            // Animations are turned off on this phone: the finished picture, for a moment.
            clock.snapTo(LEAVE_AT)
            delay(STILL_MS)
        } else {
            clock.animateTo(END, tween(END.toInt(), easing = LinearEasing))
        }
        opening = false
    }
    Box(Modifier.fillMaxSize().then(if (opening) Modifier.background(c.effectiveBg) else Modifier)) {
        if (appShown) {
            val growing = if (!opening) Modifier else Modifier.graphicsLayer {
                val scale = 0.94f + 0.06f * part(clock.value, LEAVE_AT, LEAVE_MS)
                scaleX = scale
                scaleY = scale
            }
            Box(growing) { content(opening) }
        }
        if (opening) OpeningWallet { clock.value }
    }
}

/** Returns once the app has kept up with the screen for a few frames, or after a little over a second. */
private suspend fun awaitSteadyFrames() {
    val start = withFrameNanos { it }
    var last = start
    var steady = 0
    while (steady < 8 && last - start < 1_200_000_000L) {
        val now = withFrameNanos { it }
        steady = if (now - last < 40_000_000L) steady + 1 else 0
        last = now
    }
}

@Composable
private fun OpeningWallet(now: () -> Float) {
    val c = LocalAppColors.current
    Box(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics { testTag = "opening" }
            // The app behind it can't be tapped yet.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            .graphicsLayer { alpha = 1f - part(now(), LEAVE_AT, LEAVE_MS, Leave) }
            .background(c.effectiveBg),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(PICTURE).graphicsLayer {
                val scale = 1f + 0.9f * part(now(), LEAVE_AT, LEAVE_MS, Leave)
                scaleX = scale
                scaleY = scale
            }
        ) {
            Picture(R.drawable.opening_card_back, 60f, 47f) { slipIn(part(now(), 150f, 420f), from = -87f, tilt = 9f) }
            Picture(R.drawable.opening_card_front, 51f, 51f) { slipIn(part(now(), 380f, 420f), from = -99f, tilt = -9f) }
            Picture(R.drawable.opening_wallet, 54f, 71f) { }
            Picture(R.drawable.opening_clasp, 54f, 65f) {
                val scale = part(now(), 740f, 260f, Overshoot)
                scaleX = scale
                scaleY = scale
            }
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val time = part(now(), 850f, 520f, LinearEasing)
                    val unit = size.width / UNITS
                    if (time > 0f && time < 1f) drawCircle(
                        Color(0xFFFFB300), radius = unit * 9f * (1f + 3.4f * Arrive.transform(time)), center = Offset(unit * (54f + LEFT), unit * (65f + TOP)),
                        alpha = 0.9f * (1f - time), style = Stroke(unit * 2f)
                    )
                }
            )
            Text(
                "AutoLedger", color = c.text, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 207.dp).graphicsLayer {
                    val done = part(now(), 620f, 320f)
                    alpha = done
                    translationY = (1f - done) * 10.dp.toPx()
                }
            )
        }
    }
}

/** One opening_ drawable, which [move] moves around the point ([x], [y]) in it. */
@Composable
private fun Picture(@DrawableRes drawable: Int, x: Float, y: Float, move: GraphicsLayerScope.() -> Unit) {
    Image(
        painterResource(drawable), contentDescription = null,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = TransformOrigin((x + LEFT) / UNITS, (y + TOP) / UNITS)
            move()
        }
    )
}

/** A card on its way down into the wallet, from [from] dp and turned by [tilt] degrees. */
private fun GraphicsLayerScope.slipIn(done: Float, from: Float, tilt: Float) {
    translationY = (1f - done) * from.dp.toPx()
    rotationZ = (1f - done) * tilt
    alpha = (done / 0.3f).coerceIn(0f, 1f)
}
