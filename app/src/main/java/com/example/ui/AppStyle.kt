package com.example.ui

import android.content.SharedPreferences
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.ui.theme.CardLift

enum class Corners(val label: String) { SHARP("Sharp"), ROUNDED("Rounded"), PILL("Pill") }

/** How much room things take: every size and gap is multiplied by [scale]; text keeps its size. */
enum class Spacing(val label: String, val scale: Float) { COMPACT("Compact", 0.9f), COMFORTABLE("Comfortable", 1f), SPACIOUS("Spacious", 1.1f) }

/**
 * The Appearance choices that shape every screen. They are read all over the app (each corner asks [corner]),
 * so they live here instead of being passed around; FinanceViewModel loads and saves them.
 */
object AppStyle {
    var corners by mutableStateOf(Corners.ROUNDED)
    var spacing by mutableStateOf(Spacing.COMFORTABLE)
    var shadows by mutableStateOf(CardLift.FLAT)

    fun load(prefs: SharedPreferences) {
        corners = Corners.entries.firstOrNull { it.name == prefs.getString("style_corners", null) } ?: Corners.ROUNDED
        spacing = Spacing.entries.firstOrNull { it.name == prefs.getString("style_spacing", null) } ?: Spacing.COMFORTABLE
        shadows = CardLift.entries.firstOrNull { it.name == prefs.getString("style_shadows", null) } ?: CardLift.FLAT
    }

    /** A corner that is [size] in the Rounded style, in the picked one. */
    fun radius(size: Dp): Dp = when (corners) {
        Corners.SHARP -> size * 0.2f
        Corners.ROUNDED -> size
        Corners.PILL -> if (size < 8.dp) size * 1.5f else maxOf(size, minOf(size * 1.6f, 30.dp))
    }
}

/** The shape for a box whose corners are [size] in the Rounded style. Use it instead of RoundedCornerShape. */
fun corner(size: Dp): RoundedCornerShape = RoundedCornerShape(AppStyle.radius(size))

/** The app's card corners: big boxes, and the smaller boxes and rows inside a page. */
val CardShape: RoundedCornerShape get() = corner(20.dp)
val TileShape: RoundedCornerShape get() = corner(14.dp)

/** Toggles, steppers and wide buttons: fully round, unless the corners are Sharp. */
val ControlShape: Shape get() = if (AppStyle.corners == Corners.SHARP) corner(20.dp) else CircleShape

/** [base] with its sizes multiplied by [scale] while text stays exactly as large as in [base]. */
private class ScaledDensity(val base: Density, private val scale: Float) : Density {
    override val density = base.density * scale
    override val fontScale = base.fontScale / scale
    // Asked of the base, which also knows the phone's larger font sizes (those don't grow evenly).
    override fun TextUnit.toDp(): Dp = with(base) { this@toDp.toDp() } / scale
    override fun Dp.toSp(): TextUnit = with(base) { (this@toSp * scale).toSp() }
}

/** Gives [content] the picked density and corners (the latter for Material's own boxes, menus and text fields). */
@Composable
fun AppStyleProvider(content: @Composable () -> Unit) {
    val shapes = Shapes(extraSmall = corner(4.dp), small = corner(8.dp), medium = corner(12.dp), large = corner(16.dp), extraLarge = corner(28.dp))
    MaterialTheme(colorScheme = MaterialTheme.colorScheme, typography = MaterialTheme.typography, shapes = shapes) { WithSpacing(content) }
}

@Composable
private fun WithSpacing(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val scale = AppStyle.spacing.scale
    val density = remember(base, scale) { if (scale == 1f) base else ScaledDensity(base, scale) }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}

/** Compose's Dialog in the picked density, which a window of its own doesn't take over from the page behind it. */
@Composable
fun Dialog(onDismissRequest: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable () -> Unit) {
    // Compose opens a new window whenever the density around it changes, which would close and reopen
    // the pages on screen when another spacing is picked. The phone's own density stays the same.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides ((density as? ScaledDensity)?.base ?: density)) {
        androidx.compose.ui.window.Dialog(onDismissRequest, properties) { WithSpacing(content) }
    }
}

/** Lets a full-screen window draw behind the system bars, with their icons light or dark to suit it. */
@Composable
fun EdgeToEdgeDialogWindowEffect(isDarkBackground: Boolean) {
    val dialogView = LocalView.current
    SideEffect {
        (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController = WindowCompat.getInsetsController(window, dialogView)
            insetsController.isAppearanceLightStatusBars = !isDarkBackground
            insetsController.isAppearanceLightNavigationBars = !isDarkBackground
        }
    }
}
