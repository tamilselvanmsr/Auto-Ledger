package com.example.ui

import android.graphics.BlurMaskFilter
import android.os.Build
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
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

/** A [clickable] for cards and tiles that also reacts with [pressScale]. A card on the page gets its shadow with [elevation]. */
@Composable
fun Modifier.bouncyClickable(shape: Shape, elevation: Dp = 0.dp, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return pressScale(source).shadow(elevation, shape).clip(shape).clickable(source, LocalIndication.current, onClick = onClick)
}

/**
 * Stretches a row that scrolls sideways over the page's [side] padding, so its cards slide out at the screen's edge.
 * Give the row the same content padding. Without this the row's own edge would cut off the first card's shadow.
 */
fun Modifier.overSidePadding(side: Dp): Modifier = layout { measurable, constraints ->
    val extra = side.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val row = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, row.height) { row.place(-extra, 0) }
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
fun Modifier.cardSlice(first: Boolean, last: Boolean, fill: Color, outline: Color, divider: Color, radius: Dp = AppStyle.radius(20.dp), elevation: Dp = 0.dp): Modifier {
    val top = if (first) radius else 0.dp
    val bottom = if (last) radius else 0.dp
    return sliceShadow(first, last, radius, elevation).clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)).drawBehind {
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

/**
 * The shadow of a card that is drawn in slices. Each slice draws only its own part (a normal shadow would
 * also fall on the slice above it). Android blurs shapes from version 9; older phones show no shadow here.
 */
private fun Modifier.sliceShadow(first: Boolean, last: Boolean, radius: Dp, elevation: Dp): Modifier =
    if (elevation == 0.dp || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) this else drawBehind {
        val blur = elevation.toPx() * 1.5f
        val drop = elevation.toPx() * 0.5f
        val corner = radius.toPx()
        val reach = blur * 2 + drop
        val paint = Paint().apply {
            color = Color.Black.copy(alpha = 0.22f)
            asFrameworkPaint().maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        val top = if (first) drop else -corner * 2 - reach
        val bottom = if (last) size.height + drop else size.height + corner * 2 + reach
        clipRect(left = -reach, top = if (first) -reach else 0f, right = size.width + reach, bottom = if (last) size.height + reach else size.height) {
            drawIntoCanvas { it.drawRoundRect(0f, top, size.width, bottom, corner, corner, paint) }
        }
    }

/**
 * A page's headline card: an edge that runs from [tint] into the plain outline, on black in dark themes
 * and on a hint of [tint] in light ones. Flat style has no box, unless [boxInFlat].
 */
fun Modifier.heroCard(c: AppColors, tint: Color, boxInFlat: Boolean = false): Modifier {
    if (c.isBorderless && !boxInFlat) return this
    val fill = if (c.isDark) Modifier else Modifier.background(Brush.linearGradient(listOf(tint.copy(alpha = 0.10f), tint.copy(alpha = 0.02f))))
    return shadow(c.cardElevation, CardShape).clip(CardShape).background(c.cardBg).then(fill)
        .border(BorderStroke(1.dp, Brush.linearGradient(listOf(tint.copy(alpha = 0.85f), tint.copy(alpha = 0.25f), c.border))), CardShape)
}

/** A group of rows (a day's transactions) as one plain card; flat style has no card. Put a [RowDivider] between the rows. */
@Composable
fun RowCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    if (c.isBorderless) Column(modifier.fillMaxWidth(), content = content) else Surface(
        color = c.cardBg, shape = TileShape, border = BorderStroke(1.dp, c.border), shadowElevation = c.cardElevation, modifier = modifier.fillMaxWidth()
    ) { Column(content = content) }
}

@Composable
fun RowDivider() {
    val c = LocalAppColors.current
    if (c.isBorderless) HorizontalDivider(color = c.flatDivider, thickness = if (c.isDark) 0.5.dp else 1.dp)
    else HorizontalDivider(color = c.divider, modifier = Modifier.padding(horizontal = 12.dp))
}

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
    Surface(color = c.cardBg, shape = ControlShape, border = BorderStroke(1.dp, c.subtleBorder), shadowElevation = c.cardElevation, modifier = modifier) {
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
    fontSize: TextUnit = 13.sp,
    height: Dp = 44.dp,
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
            .clip(ControlShape)
            .background(c.panelBg)
            .border(1.dp, c.border, ControlShape)
            .padding(3.dp)
            .drawBehind {
                val slot = size.width / options.size
                val round = if (AppStyle.corners == Corners.SHARP) AppStyle.radius(12.dp).toPx() else size.height / 2
                drawRoundRect(fill, Offset(slot * place, 0f), Size(slot, size.height), CornerRadius(round))
            }
    ) {
        options.forEachIndexed { index, option ->
            val color by animateColorAsState(if (index == selected) highlightText else c.textSecondary, tween(200), label = "PillText")
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(ControlShape)
                    .selectable(selected = index == selected, role = Role.Tab) { onSelect(index) }
                    .then(tags.getOrNull(index)?.let { Modifier.testTag(it) } ?: Modifier),
                contentAlignment = Alignment.Center
            ) {
                Text(option, color = color, fontWeight = FontWeight.Bold, fontSize = fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
