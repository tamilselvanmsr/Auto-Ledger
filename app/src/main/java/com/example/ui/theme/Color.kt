package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Material 3 seed colors ─────────────────────────────────────────────────────
// Light palette (soft blue-gray aesthetic)
val LightPrimary = Color(0xFF0369A1)
val LightSecondary = Color(0xFF475569)
val LightTertiary = Color(0xFF059669)
val LightBackground = Color(0xFFF4F6FA)
val LightSurface = Color(0xFFFFFFFF)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF0F172A)
val LightOutline = Color(0xFFD6DDE8)
val LightSurfaceVariant = Color(0xFFEEF2F8)
val LightPrimaryContainer = Color(0xFFDCEEFA)
val LightOnPrimaryContainer = Color(0xFF0F172A)

// Dark palette (navy aesthetic)
val DarkPrimary = Color(0xFF00E5FF)
val DarkSecondary = Color(0xFF94A3B8)
val DarkTertiary = Color(0xFF10B981)
val DarkBackground = Color(0xFF060A12)
val DarkSurface = Color(0xFF0F1826)
val DarkOnBackground = Color(0xFFFFFFFF)
val DarkOnSurface = Color(0xFFFFFFFF)
val DarkOutline = Color(0xFF1E293B)
val DarkSurfaceVariant = Color(0xFF17222F)
val DarkPrimaryContainer = Color(0xFF00E5FF)
val DarkOnPrimaryContainer = Color(0xFF0B0F19)

// ── App-level color scheme (used throughout all composables) ───────────────────
data class AppColors(
    val bg: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val accent: Color,
    val accentDim: Color,
    val income: Color,
    val expense: Color,
    val isDark: Boolean,
    val flatBg: Color = Color.Unspecified,      // screen bg in flat/borderless mode
    val flatCardBg: Color = Color.Transparent,  // card bg in flat mode (default = transparent)
    val regularCardBg: Color = Color.Unspecified, // card bg outside flat mode (Unspecified = surface)
    val popupBg: Color = Color.Unspecified,     // pop-up window bg (Unspecified = surface)
    val isBorderless: Boolean = false
) {
    val cardBg: Color get() = if (isBorderless) flatCardBg else if (regularCardBg != Color.Unspecified) regularCardBg else surface
    /** Background for pop-up windows (dialogs, sheets): [popupBg] when the theme sets one, else [surface]. */
    val dialogBg: Color get() = if (popupBg != Color.Unspecified) popupBg else surface
    /** Thin neutral outline for floating pop-ups drawn in the page color ([popupBg]), so their edges
     *  stay visible over the dimmed screen; null when the pop-up already stands out on its own. */
    val dialogOutline: Color? get() = if (popupBg != Color.Unspecified) text.copy(alpha = 0.14f) else null
    /** In-page boxes (headline boxes, pill toggles, empty states) that stay a solid [surface]
     *  in flat mode, where [cardBg] is transparent, but follow [cardBg] in regular style. */
    val panelBg: Color get() = if (isBorderless) surface else cardBg
    val cardBorderColor: Color get() = if (isBorderless) Color.Transparent else border
    val effectiveBg: Color get() = if (isBorderless && flatBg != Color.Unspecified) flatBg else bg
    /** Thin flat-mode divider — auto-adapts: faint on dark, visible on light. */
    val flatDivider: Color get() = text.copy(alpha = if (isDark) 0.15f else 0.26f)
    /** Bold flat-mode section-title underline — stronger than flatDivider. */
    val flatDividerBold: Color get() = text.copy(alpha = if (isDark) 0.30f else 0.50f)
    /** Lighter than [flatDivider] — a divider's alpha wrapped around all four sides of a
     *  box (period selectors, icon buttons) reads noticeably bolder than the same alpha
     *  used for a single straight line, so box outlines get their own, fainter value. */
    val flatBorder: Color get() = text.copy(alpha = if (isDark) 0.08f else 0.18f)
    /** Border for compact controls (period boxes, search/filter icon buttons) — subtle in
     *  flat mode, same as the normal theme's border otherwise. */
    val subtleBorder: Color get() = if (isBorderless) flatBorder else border
}

fun darkAppColors(flat: Boolean = false) = AppColors(
    // Same deep shade flat mode used to use exclusively — the slightly lighter shade this
    // used to be made regular (non-flat) dark mode look visibly "washed out"/shadowed next
    // to flat mode's screen bg, so both now share one consistent background.
    bg            = Color(0xFF060A12),
    // Dialogs/sheets/menus/chips keep the navy surface tones in both styles. Regular-style
    // in-page cards have no fill of their own (see regularCardBg below) and are outlined by
    // a neutral grey border so they stay clearly visible against the page; flat style keeps
    // navy borders for its few outlined controls.
    surface       = Color(0xFF0F1826),
    surfaceVariant = Color(0xFF17222F),
    border        = if (flat) Color(0xFF1C2A3C) else Color(0xFF333333),
    borderStrong  = if (flat) Color(0xFF2A3C52) else Color(0xFF474747),
    text          = Color.White,
    textSecondary = Color(0xFF94A3B8),
    textTertiary  = Color(0xFF64748B),
    divider       = Color(0x14FFFFFF),
    accent        = Color(0xFF00E5FF),
    accentDim     = Color(0x2600E5FF),
    income        = Color(0xFF10B981),
    expense       = Color(0xFFF43F5E),
    isDark        = true,
    flatBg        = Color(0xFF060A12),
    // Regular-style cards use the same page bg as flat mode (no fill of their own) and keep
    // their borders; overlays keep the solid surface above so they still stand out.
    regularCardBg = Color(0xFF060A12),
    // Pop-up windows (dialogs, editors, sheets) use the page background too instead of the navy
    // surface, which read as blue-blended; a thin outline (dialogOutline) keeps their edges visible.
    popupBg       = Color(0xFF060A12)
)

fun lightAppColors() = AppColors(
    // Balanced the same way as Gold, but anchored on the card color: the app bg uses the same
    // white as the cards (instead of white cards on a grey-blue bg), and a clear blue-grey
    // border at Gold's contrast level is what defines each card.
    bg            = Color(0xFFFFFFFF),
    surface       = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEF2F8),
    border        = Color(0xFF829BC2),
    borderStrong  = Color(0xFF5D759B),
    text          = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textTertiary  = Color(0xFF94A3B8),
    divider       = Color(0xFFE6EBF4),
    accent        = Color(0xFF0369A1),
    accentDim     = Color(0x200369A1),
    income        = Color(0xFF059669),
    expense       = Color(0xFFDC2626),
    isDark        = false,
    flatBg        = Color(0xFFFFFFFF),   // same white screen bg in flat mode
    flatCardBg    = Color(0xFFFFFFFF)    // white cards too — dividers provide separation
)

val LocalAppColors = staticCompositionLocalOf { darkAppColors() }

// ── Theme 3: Forest — deep forest greens, amber accents, colored surfaces ────
fun forestAppColors() = AppColors(
    bg            = Color(0xFFF0F7EF),
    surface       = Color(0xFFD8EED5),  // distinctly green surface
    surfaceVariant = Color(0xFFC8E4C4),
    border        = Color(0xFF9EC89A),
    borderStrong  = Color(0xFF6BA565),
    text          = Color(0xFF1A3320),
    textSecondary = Color(0xFF3D6648),
    textTertiary  = Color(0xFF6B9B72),
    divider       = Color(0xFFBED9BA),
    accent        = Color(0xFF1B7040),
    accentDim     = Color(0x201B7040),
    income        = Color(0xFF16A34A),
    expense       = Color(0xFFC2410C),
    isDark        = false
)

// ── Theme 4: Sunset — warm cream, vivid tangerine, colored surfaces ───────────
fun sunsetAppColors() = AppColors(
    bg            = Color(0xFFFFF8EF),
    surface       = Color(0xFFFFE4C4),  // distinctly warm tan surface
    surfaceVariant = Color(0xFFFFD8A0),
    border        = Color(0xFFD4A055),
    borderStrong  = Color(0xFFB87C30),
    text          = Color(0xFF2D1B00),
    textSecondary = Color(0xFF7A4511),
    textTertiary  = Color(0xFFBF7B45),
    divider       = Color(0xFFEDC990),
    accent        = Color(0xFFD35400),
    accentDim     = Color(0x20D35400),
    income        = Color(0xFF27AE60),
    expense       = Color(0xFFC0392B),
    isDark        = false
)

// ── Theme 5: Gold ──────────────────────────────────────────────────────────
fun goldAppColors() = AppColors(
    bg            = Color(0xFFFEFCE8), surface = Color(0xFFFFFDE8), surfaceVariant = Color(0xFFFEF9C3),
    border        = Color(0xFFCA8A04), borderStrong = Color(0xFFA86004),
    text          = Color(0xFF1C1000), textSecondary = Color(0xFF78580A), textTertiary = Color(0xFFB08030),
    divider       = Color(0xFFF5EDBC), accent = Color(0xFFCA8A04), accentDim = Color(0x20CA8A04),
    income        = Color(0xFF166534), expense = Color(0xFF991B1B), isDark = false,
    flatBg        = Color(0xFFFFFDE8), flatCardBg = Color(0xFFFFFDE8)
)

// ── Theme 6: Jade ──────────────────────────────────────────────────────────
// Balanced the same way as Gold: cards are the app bg nudged a hair lighter (no visible
// fill contrast) and outlined by a clear mid-tone border; chips/menus and dividers are
// light tints at Gold's lightness levels, all in this theme's own hue.
fun jadeAppColors() = AppColors(
    bg            = Color(0xFFF0FDF8), surface = Color(0xFFF1FEF9), surfaceVariant = Color(0xFFDDFFF5),
    border        = Color(0xFF33B08C), borderStrong = Color(0xFF0D886A),
    text          = Color(0xFF0A2920), textSecondary = Color(0xFF1E6550), textTertiary = Color(0xFF4A9C80),
    divider       = Color(0xFFC9F8E4), accent = Color(0xFF0D7A5C), accentDim = Color(0x200D7A5C),
    income        = Color(0xFF15803D), expense = Color(0xFFB91C1C), isDark = false,
    flatBg        = Color(0xFFF1FEF9), flatCardBg = Color(0xFFF1FEF9)
)

// ── Theme 7: Sand ──────────────────────────────────────────────────────────
// Balanced the same way as Gold (see Jade above), in warm sand tones.
fun sandAppColors() = AppColors(
    bg            = Color(0xFFFDF8F2), surface = Color(0xFFFEF9F3), surfaceVariant = Color(0xFFFFF5E5),
    border        = Color(0xFFBA9059), borderStrong = Color(0xFF926C3E),
    text          = Color(0xFF2A1A08), textSecondary = Color(0xFF6E4C2A), textTertiary = Color(0xFFA07850),
    divider       = Color(0xFFFBE8CE), accent = Color(0xFF92400E), accentDim = Color(0x2092400E),
    income        = Color(0xFF3D7A3D), expense = Color(0xFFA83232), isDark = false,
    flatBg        = Color(0xFFFEF9F3), flatCardBg = Color(0xFFFEF9F3)
)

// ── Theme 8: Midnight — deep blue-black, elegant ──────────────────────────
fun midnightAppColors() = AppColors(
    bg            = Color(0xFF0D0D1A), surface = Color(0xFF16162A), surfaceVariant = Color(0xFF1E1E38),
    border        = Color(0xFF2A2A50), borderStrong = Color(0xFF3A3A70),
    text          = Color(0xFFE8E8FF), textSecondary = Color(0xFF9090C0), textTertiary = Color(0xFF6060A0),
    divider       = Color(0x18FFFFFF), accent = Color(0xFF818CF8), accentDim = Color(0x26818CF8),
    income        = Color(0xFF34D399), expense = Color(0xFFF87171), isDark = true,
    flatBg        = Color(0xFF060610)
)

// ── Theme 9: Ocean — teal blue, clear and vibrant ─────────────────────────
fun oceanAppColors() = AppColors(
    bg            = Color(0xFFECF5F9), surface = Color(0xFFD6EDF8), surfaceVariant = Color(0xFFC0E4F4),
    border        = Color(0xFF77BBDD), borderStrong = Color(0xFF4499BB),
    text          = Color(0xFF0A2535), textSecondary = Color(0xFF1A5070), textTertiary = Color(0xFF4A8AAA),
    divider       = Color(0xFFAAD4E8), accent = Color(0xFF0077B6), accentDim = Color(0x200077B6),
    income        = Color(0xFF00897B), expense = Color(0xFFD84315), isDark = false
)


