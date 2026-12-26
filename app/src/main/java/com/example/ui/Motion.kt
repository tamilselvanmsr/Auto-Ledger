package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppColors
import com.example.ui.theme.LocalAppColors

// Shared animations and the small controls built on them, so every screen moves the same way.
// All of them are short, and jump straight to the end when the phone's animations are turned off.

/** The app's card corners: big boxes, and the smaller boxes and rows inside a page. */
val CardShape = RoundedCornerShape(20.dp)
val TileShape = RoundedCornerShape(14.dp)

private const val COUNT_UP_MS = 650
private const val DRAW_IN_MS = 700

/** [target] counted up (or down) to from the last value shown; it starts from zero only the first time. */
@Composable
fun rememberCountUp(target: Double): State<Double> {
    val shown = rememberSaveable { mutableDoubleStateOf(0.0) }
    LaunchedEffect(target) {
        val start = shown.doubleValue
        if (start != target) {
            animate(0f, 1f, animationSpec = tween(COUNT_UP_MS, easing = FastOutSlowInEasing)) { done, _ ->
                shown.doubleValue = start + (target - start) * done
            }
            shown.doubleValue = target
        }
    }
    return shown
}

/** A progress bar's filled part (0 to 1), growing to [target] from where it last stood. */
@Composable
fun rememberFill(target: Float): State<Float> {
    val shown = rememberSaveable { mutableFloatStateOf(0f) }
    LaunchedEffect(target) {
        animate(shown.floatValue, target, animationSpec = tween(DRAW_IN_MS, easing = FastOutSlowInEasing)) { value, _ -> shown.floatValue = value }
    }
    return shown
}

/** Goes from 0 to 1 once for each new [data], for charts that draw themselves in. */
@Composable
fun rememberDrawIn(data: Any?): State<Float> {
    val shown = remember(data) { mutableFloatStateOf(0f) }
    LaunchedEffect(data) {
        animate(0f, 1f, animationSpec = tween(DRAW_IN_MS, easing = FastOutSlowInEasing)) { value, _ -> shown.floatValue = value }
    }
    return shown
}

/** Shrinks a little while pressed and springs back. */
@Composable
fun Modifier.pressScale(source: InteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "PressScale"
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** A [clickable] for cards and tiles that also reacts with [pressScale]. */
@Composable
fun Modifier.bouncyClickable(shape: Shape, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return pressScale(source).clip(shape).clickable(source, LocalIndication.current, onClick = onClick)
}

/** Fades and grows a pop-up in when it opens. */
@Composable
fun Modifier.popIn(): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 420f)) }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        val scale = 0.92f + 0.08f * shown.value
        scaleX = scale
        scaleY = scale
    }
}

/** Fades a full-screen page in while it rises into place. */
@Composable
fun Modifier.riseIn(): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 36.dp.toPx()
    }
}

/**
 * Draws a list row as its slice of one rounded card, so the rows of a day look like a single card
 * although each is a list item of its own (which lets it move and fade by itself).
 */
fun Modifier.cardSlice(first: Boolean, last: Boolean, fill: Color, outline: Color, divider: Color, radius: Dp = 20.dp): Modifier {
    val top = if (first) radius else 0.dp
    val bottom = if (last) radius else 0.dp
    return clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)).drawBehind {
        val line = 1.dp.toPx()
        val corner = CornerRadius(radius.toPx())
        // A slice that isn't an end runs past its edge, which clips the corners and the line there away.
        val from = if (first) line / 2 else -corner.y * 2
        val to = if (last) size.height - line / 2 else size.height + corner.y * 2
        val topLeft = Offset(line / 2, from)
        val box = Size(size.width - line, to - from)
        clipRect {
            drawRoundRect(fill, topLeft, box, corner)
            drawRoundRect(outline, topLeft, box, corner, style = Stroke(line))
            if (!last) drawLine(divider, Offset(68.dp.toPx(), size.height), Offset(size.width - 14.dp.toPx(), size.height), line)
        }
    }
}

/** The soft [tint] gradient behind a page's headline card. Flat style has no box, unless [boxInFlat]. */
fun Modifier.heroCard(c: AppColors, tint: Color, boxInFlat: Boolean = false): Modifier = if (c.isBorderless && !boxInFlat) this else clip(CardShape)
    .background(c.cardBg)
    .background(Brush.linearGradient(listOf(tint.copy(alpha = if (c.isDark) 0.24f else 0.18f), tint.copy(alpha = 0.03f))))
    .border(BorderStroke(1.dp, tint.copy(alpha = 0.35f)), CardShape)

/** A rounded bar filled up to [fraction], which grows into place. */
@Composable
fun FillBar(fraction: Float, color: Color, modifier: Modifier = Modifier, track: Color = LocalAppColors.current.divider, height: Dp = 7.dp) {
    val fill = rememberFill(fraction.coerceIn(0f, 1f))
    Box(
        modifier.fillMaxWidth().height(height).clip(CircleShape).background(track).drawBehind {
            val width = size.width * fill.value
            if (width > 0f) drawRoundRect(
                Brush.horizontalGradient(listOf(color.copy(alpha = 0.65f), color), endX = width),
                size = Size(width.coerceAtLeast(size.height), size.height), cornerRadius = CornerRadius(size.height / 2)
            )
        }
    )
}

/** Previous / next arrows around a period's name, which slides the way the arrows go. */
@Composable
fun PeriodStepper(
    label: String,
    position: Long,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "Period",
    content: @Composable () -> Unit = {}
) {
    val c = LocalAppColors.current
    Surface(color = c.cardBg, shape = CircleShape, border = BorderStroke(1.dp, c.subtleBorder), modifier = modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous $unit", tint = c.accent, modifier = Modifier.size(20.dp))
            }
            AnimatedContent(
                targetState = position to label,
                transitionSpec = {
                    val way = if (targetState.first >= initialState.first) 1 else -1
                    (slideInHorizontally(tween(240)) { way * it / 3 } + fadeIn(tween(240)))
                        .togetherWith(slideOutHorizontally(tween(180)) { -way * it / 3 } + fadeOut(tween(120)))
                        .using(SizeTransform(clip = false))
                },
                label = "PeriodName",
                modifier = Modifier.weight(1f)
            ) { (_, name) ->
                Text(
                    name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.text, textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth()
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next $unit", tint = c.accent, modifier = Modifier.size(20.dp))
            }
        }
        content()
    }
}

/** Choices in one pill, with the highlight gliding to the picked one. [tags] are the options' test tags. */
@Composable
fun PillToggle(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.sp,
    height: Dp = 38.dp,
    tags: List<String> = emptyList(),
    highlight: Color = LocalAppColors.current.accent,
    highlightText: Color = LocalAppColors.current.bg
) {
    val c = LocalAppColors.current
    val fill by animateColorAsState(highlight, tween(200), label = "PillFill")
    val place by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.78f, stiffness = 380f), label = "PillPlace")
    Row(
        modifier
            .height(height)
            .clip(CircleShape)
            .background(c.panelBg)
            .border(1.dp, c.border, CircleShape)
            .padding(3.dp)
            .drawBehind {
                val slot = size.width / options.size
                drawRoundRect(fill, Offset(slot * place, 0f), Size(slot, size.height), CornerRadius(size.height / 2))
            }
    ) {
        options.forEachIndexed { index, option ->
            val color by animateColorAsState(if (index == selected) highlightText else c.textSecondary, tween(200), label = "PillText")
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .selectable(selected = index == selected, role = Role.Tab) { onSelect(index) }
                    .then(tags.getOrNull(index)?.let { Modifier.testTag(it) } ?: Modifier),
                contentAlignment = Alignment.Center
            ) {
                Text(option, color = color, fontWeight = FontWeight.Bold, fontSize = fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
