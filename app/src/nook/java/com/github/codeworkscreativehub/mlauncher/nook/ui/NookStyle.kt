package com.github.codeworkscreativehub.mlauncher.nook.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.github.codeworkscreativehub.mlauncher.R

/**
 * The Ramen Sign tokens (nook launcher design, "Design" artifact) for nook's own screens.
 * Colors come from the generated nook_* resources (nook/gen-theme.py), so they follow the palette.
 */
@Immutable
data class NookColors(
    val bg000: Color, val bg100: Color, val bg200: Color, val bg300: Color,
    val line: Color, val ink: Color, val muted: Color, val faint: Color, val dim: Color,
    val focus: Color, val accent: Color, val success: Color, val warning: Color, val error: Color,
    val media: Color, val time: Color, val files: Color, val dev: Color, val comms: Color,
    val net: Color, val system: Color, val session: Color,
) {
    /** The block clock's rows, fire → ice (media · time · danger · files · dev · focus). */
    val fireToIce get() = listOf(media, time, warning, files, dev, focus)
    val glass get() = bg100.copy(alpha = 0.85f)
    /** For sheets over busy content: the design's glass sits on a 16px backdrop blur, which Compose can't do. */
    val sheet get() = bg100.copy(alpha = 0.97f)
    val scrim get() = bg000.copy(alpha = 0.55f)
    fun soft(c: Color) = c.copy(alpha = 0.16f)
}

@Composable
fun nookColors(): NookColors = NookColors(
    bg000 = colorResource(R.color.nook_bg000), bg100 = colorResource(R.color.nook_bg100),
    bg200 = colorResource(R.color.nook_bg200), bg300 = colorResource(R.color.nook_bg300),
    line = colorResource(R.color.nook_line), ink = colorResource(R.color.nook_ink),
    muted = colorResource(R.color.nook_muted), faint = colorResource(R.color.nook_faint),
    dim = colorResource(R.color.nook_dim), focus = colorResource(R.color.nook_focus),
    accent = colorResource(R.color.nook_accent), success = colorResource(R.color.nook_success),
    warning = colorResource(R.color.nook_warning), error = colorResource(R.color.nook_error),
    media = colorResource(R.color.nook_media), time = colorResource(R.color.nook_time),
    files = colorResource(R.color.nook_files), dev = colorResource(R.color.nook_dev),
    comms = colorResource(R.color.nook_comms), net = colorResource(R.color.nook_net),
    system = colorResource(R.color.nook_system), session = colorResource(R.color.nook_session),
)

object NookFonts {
    val sans = FontFamily(Font(R.font.nook_geist_semibold, FontWeight.SemiBold))
    val mono = FontFamily(Font(R.font.nook_jetbrains_mono, FontWeight.Normal))
}

/** Design px are CSS px on a 390px-wide phone = dp. Text sizes ignore the system font scale
 *  on purpose: the block clock and the rows are drawn to fit the screen width. */
@Composable
fun Dp.fixedSp(): TextUnit = with(LocalDensity.current) { this@fixedSp.toSp() }

@Composable
fun nookText(size: Dp, color: Color, lineHeight: Dp = size * 1.33f, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = NookFonts.sans, fontWeight = weight, fontSize = size.fixedSp(),
        lineHeight = lineHeight.fixedSp(), color = color)

/** --text-label: 600 11/16, uppercase, letter-spacing 0.8px, faint. */
@Composable
fun nookLabel(c: NookColors) = nookText(11.dp, c.faint, 16.dp).copy(letterSpacing = 0.8.dp.fixedSp())

// ── icons: the design's 24-grid line icons, 1.75 stroke, square caps, miter joins ──

/** One stroke group of an icon: its path data (SVG d, lines and rects written as paths) and hue. */
data class IconPart(val d: String, val color: Color)

@Composable
fun NookIcon(parts: List<IconPart>, size: Dp = 16.dp, modifier: Modifier = Modifier) {
    val paths = remember(parts.map { it.d }) { parts.map { PathParser().parsePathString(it.d).toPath() } }
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            paths.forEachIndexed { i, p ->
                drawPath(p, parts[i].color, style = Stroke(width = 1.75f, cap = StrokeCap.Square, join = StrokeJoin.Miter))
            }
        }
    }
}

object NookIconData {
    // weather row
    const val SUN = "M5.2 11.5a4 4 0 1 1 7.1-3.4 M9 2L9 1.5 M3 8L2 8 M4.6 3.6L3.9 2.9 M13.4 3.6L14.1 2.9"
    const val CLOUD = "M9 20h9a3.5 3.5 0 0 0 .3-7A5.2 5.2 0 0 0 8.4 14.2 2.9 2.9 0 0 0 9 20z"
    const val CLOUD_FULL = "M6 20h12a4 4 0 0 0 .3-8A6 6 0 0 0 6.6 13.4 3.3 3.3 0 0 0 6 20z"
    const val SUN_FULL = "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M12 2L12 4 M12 20L12 22 M2 12L4 12 M20 12L22 12 M4.9 4.9L6.3 6.3 M17.7 17.7L19.1 19.1 M4.9 19.1L6.3 17.7 M17.7 6.3L19.1 4.9"
    const val RAIN_DROPS = "M9 21L8 23 M13 21L12 23 M17 21L16 23"
    const val UMBRELLA = "M3 12a9 9 0 0 1 18 0z M12 12v7a2 2 0 0 1-4 0"
    const val UMBRELLA_TIP = "M12 2L12 3"
    const val WIND = "M3 9h11a3 3 0 1 0-3-3 M3 15h15a3 3 0 1 1-3 3 M3 12L9 12"
    const val SUNSET_GROUND = "M2 19L22 19 M9 6L12 9L15 6"
    const val SUNSET_SUN = "M7 15.5a5 5 0 0 1 10 0 M12 2.5L12 8.5 M4 12L2.5 11 M20 12L21.5 11"

    // home // options
    const val SETTINGS = "M4 7h10M18 7h2M4 17h2M10 17h10 M14 5h4v4h-4z M6 15h4v4h-4z"
    const val WALLPAPER = "M3 4h18v16H3z M3 16l5-5 5 5 3-3 5 5"
    const val EDIT_APPS = "M4 6h16M4 12h16M4 18h10"
    /** The drawer's search: a square lens with a handle (design). */
    const val HOUSE = "M3 11l9-7 9 7M5 9.5V20h14V9.5M10 20v-6h4v6"
    const val SEARCH = "M4 4h12v12H4zM16 16l5 5"
    const val HIDE = "M3 12s3.5-6 9-6 9 6 9 6-3.5 6-9 6-9-6-9-6zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6M4 4l16 16"
    const val TRASH = "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6"
    const val CHECK = "M5 12l5 5 9-10"

    // shortcut column
    const val NOTES = "M5 3h10l4 4v14H5zM14 3v5h5M8 12h8M8 16h6"
    const val CALENDAR = "M4 5h16v16H4zM4 10h16M8 3v4M16 3v4M8 14h3v3H8z"
    const val CAMERA = "M3 7h4l2-3h6l2 3h4v13H3zM9 10h6v6H9z"
    const val PASSWORDS = "M5 11h14v10H5zM8 11V7a4 4 0 0 1 8 0v4M12 15v2"
    const val PHONE = "M5 3h4l2 5-3 2a11 11 0 0 0 6 6l2-3 5 2v4a2 2 0 0 1-2 2A17 17 0 0 1 3 5a2 2 0 0 1 2-2z"
    const val CALCULATOR = "M5 3h14v18H5zM8 7h8M8 12h2M14 12h2M8 16h2M14 16h2"
    const val MAPS = "M3 6l6-3 6 3 6-3v15l-6 3-6-3-6 3zM9 3v15M15 6v15"
    const val MUSIC = "M9 18V5l11-2v13M9 18a3 3 0 1 1-3-3h3M20 16a3 3 0 1 1-3-3h3"
    const val TERMINAL = "M3 4h18v16H3zM7 9l3 3-3 3M12 15h5"
}
