package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalAppColors

// Rows that belong together sit in one rounded group, 2dp apart (Settings, Analysis, Budgets, SMS Scan).
// In the Dark theme, where cards are as black as the page, the group is outlined with a thin line between
// the rows instead. In flat style a group has no boxes, only a thin line under each row.

private val ROW_GAP = 2.dp

/** The small heading above a [RowGroup]. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, color: Color = LocalAppColors.current.accent) {
    Text(
        text.uppercase(), modifier = modifier.padding(start = if (LocalAppColors.current.isBorderless) 0.dp else 8.dp), fontSize = 11.sp, lineHeight = 15.sp,
        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun RowGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    if (c.isBorderless) Column(modifier.fillMaxWidth(), content = content)
    // What shows between the rows is the group's own background.
    else Column(
        modifier.fillMaxWidth().shadow(c.cardElevation, CardShape).clip(CardShape).background(if (c.outlinedGroups) c.text.copy(alpha = 0.12f).compositeOver(c.groupBg) else c.effectiveBg)
            .groupOutline(),
        verticalArrangement = Arrangement.spacedBy(if (c.outlinedGroups) 1.dp else ROW_GAP), content = content
    )
}

@Composable
private fun Modifier.groupOutline(): Modifier {
    val c = LocalAppColors.current
    return if (c.outlinedGroups) border(1.dp, c.border, CardShape) else this
}

/** A box in a [RowGroup]'s color, for a chart or a form. Flat style has no box. */
@Composable
fun GroupCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(16.dp), content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    if (c.isBorderless) Column(modifier.fillMaxWidth().padding(vertical = 8.dp), content = content)
    else Column(modifier.fillMaxWidth().shadow(c.cardElevation, CardShape).clip(CardShape).background(c.groupBg).groupOutline().padding(padding), content = content)
}

/** The box of one row in a [RowGroup]. [fill] replaces its color (a picked or dragged row). */
@Composable
fun Modifier.groupRow(fill: Color = Color.Unspecified): Modifier {
    val c = LocalAppColors.current
    if (c.isBorderless) {
        val line = c.flatDivider
        return fillMaxWidth().then(if (fill == Color.Unspecified) Modifier else Modifier.background(fill))
            .drawBehind { drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), if (c.isDark) 0.5.dp.toPx() else 1.dp.toPx()) }
    }
    return fillMaxWidth().clip(if (c.outlinedGroups) RectangleShape else corner(5.dp)).background(if (fill == Color.Unspecified) c.groupBg else fill)
}

/** The padding inside a [groupRow]. */
val groupRowPadding: PaddingValues
    @Composable get() = if (LocalAppColors.current.isBorderless) PaddingValues(horizontal = 4.dp, vertical = 9.dp) else PaddingValues(horizontal = 14.dp, vertical = 12.dp)

/** An icon on a soft tile of its own color. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 42.dp, description: String? = null) {
    Box(modifier.size(size).clip(TileShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.53f))
    }
}

/** One row: icon tile, title with an optional line below, and [trailing] (by default an arrow when the row opens something). */
@Composable
fun GroupRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    subtitleLines: Int = 1,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = { if (onClick != null) RowArrow() }
) {
    val c = LocalAppColors.current
    Row(
        modifier.groupRow().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(groupRowPadding).heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, tint)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(
                subtitle, fontSize = 12.sp, lineHeight = 16.sp, color = c.textSecondary, maxLines = subtitleLines, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
fun RowArrow() {
    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = LocalAppColors.current.textTertiary, modifier = Modifier.size(20.dp))
}

/** A [GroupRow] with a switch; the whole row flips it. */
@Composable
fun SwitchRow(icon: ImageVector, tint: Color, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    GroupRow(icon, tint, title, subtitle, modifier, subtitleLines = 2, onClick = { onChange(!checked) }) { AppSwitch(checked, onChange) }
}

@Composable
fun AppSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Switch(
        checked, onChange, modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.accent, checkedTrackColor = c.accent.copy(alpha = 0.3f), checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = c.textSecondary, uncheckedTrackColor = c.text.copy(alpha = 0.08f), uncheckedBorderColor = c.text.copy(alpha = 0.18f)
        )
    )
}

/** A full-screen page over the tabs: back arrow and [title], then [content] in a scrolling column. */
@Composable
fun FullPage(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissable: Boolean = true,
    spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalAppColors.current
    val close = { if (dismissable) onDismiss() }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        EdgeToEdgeDialogWindowEffect(isDarkBackground = c.isDark)
        val page by animateColorAsState(c.effectiveBg, label = "PageColor")
        Surface(Modifier.fillMaxSize().riseIn(), color = page, contentColor = c.text) {
            Column(modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close, modifier = Modifier.testTag("page_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.accent)
                    }
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (c.isBorderless) HorizontalDivider(color = c.flatDivider)
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                        .padding(start = if (c.isBorderless) 10.dp else 14.dp, end = if (c.isBorderless) 10.dp else 14.dp, top = 6.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing), content = content
                )
            }
        }
    }
}
