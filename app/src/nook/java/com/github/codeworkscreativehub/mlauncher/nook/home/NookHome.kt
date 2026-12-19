package com.github.codeworkscreativehub.mlauncher.nook.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.codeworkscreativehub.mlauncher.nook.ui.IconPart
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookColors
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookFonts
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookIcon
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookIconData
import com.github.codeworkscreativehub.mlauncher.nook.ui.fixedSp
import com.github.codeworkscreativehub.mlauncher.nook.ui.nookLabel
import com.github.codeworkscreativehub.mlauncher.nook.ui.nookText

// ── what the home screen shows; built by NookHomeFragment ──

data class HomeApp(val name: String, val hue: Color, val empty: Boolean)
data class AgendaRow(val time: String, val title: String, val hue: Color, val glow: Boolean, val whenText: String, val whenColor: Color)
data class ShortcutTile(val name: String, val icon: String, val hue: Color)

data class NookHomeState(
    val time: String,                 // HH:mm
    val date: String,                 // "samstag, 19. dez."
    val battery: Int?,                // percent
    val batteryHue: Color,
    val weather: NookWeather?,
    val agendaAllowed: Boolean,
    val agenda: List<AgendaRow>,
    val apps: List<HomeApp>,
    val editing: Boolean,
    val shortcuts: List<ShortcutTile>,
    val optionsOpen: Boolean,
    val showSetDefault: Boolean,
)

interface NookHomeActions {
    fun openApp(i: Int)
    fun changeApp(i: Int)
    fun openShortcut(i: Int)
    fun openWeather()
    fun openAgenda()
    fun openDrawer()
    fun openOptions()
    fun closeOptions()
    fun openSettings()
    fun pickWallpaper()
    fun editApps()
    fun setDefault()
}

// The NOOK shadow-block digits (same font as the desktop lock screen's bin/nook-lockclock).
private val GLYPHS = mapOf(
    '0' to listOf(" ██████╗ ", "██╔═████╗", "██║██╔██║", "████╔╝██║", "╚██████╔╝", " ╚═════╝ "),
    '1' to listOf(" ██╗", "███║", "╚██║", " ██║", " ██║", " ╚═╝"),
    '2' to listOf("██████╗ ", "╚════██╗", " █████╔╝", "██╔═══╝ ", "███████╗", "╚══════╝"),
    '3' to listOf("██████╗ ", "╚════██╗", " █████╔╝", " ╚═══██╗", "██████╔╝", "╚═════╝ "),
    '4' to listOf("██╗  ██╗", "██║  ██║", "███████║", "╚════██║", "     ██║", "     ╚═╝"),
    '5' to listOf("███████╗", "██╔════╝", "███████╗", "╚════██║", "███████║", "╚══════╝"),
    '6' to listOf(" ██████╗ ", "██╔════╝ ", "███████╗ ", "██╔═══██╗", "╚██████╔╝", " ╚═════╝ "),
    '7' to listOf("███████╗", "╚════██║", "    ██╔╝", "   ██╔╝ ", "   ██║  ", "   ╚═╝  "),
    '8' to listOf(" █████╗ ", "██╔══██╗", "╚█████╔╝", "██╔══██╗", "╚█████╔╝", " ╚════╝ "),
    '9' to listOf(" █████╗ ", "██╔══██╗", "╚██████║", " ╚═══██║", " █████╔╝", " ╚════╝ "),
    ':' to listOf("   ", "██╗", "╚═╝", "██╗", "╚═╝", "   "),
)

@Composable
fun NookHome(s: NookHomeState, c: NookColors, a: NookHomeActions, gestures: Modifier) {
    val bars = WindowInsets.statusBars.asPaddingValues()
    val nav = WindowInsets.navigationBars.asPaddingValues()
    Box(Modifier.fillMaxSize().then(gestures)) {
        Column(
            Modifier.fillMaxSize()
                .padding(top = bars.calculateTopPadding() + 32.dp, start = 24.dp, end = 24.dp,
                    bottom = nav.calculateBottomPadding() + 16.dp)
        ) {
            BlockClock(s.time, c)
            Spacer(Modifier.height(16.dp))
            DateRow(s, c)
            s.weather?.let { Spacer(Modifier.height(10.dp)); WeatherRow(it, c, a::openWeather) }
            Spacer(Modifier.height(16.dp))
            Agenda(s, c, a::openAgenda)
            Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
            AppsAndShortcuts(s, c, a)
            Spacer(Modifier.height(20.dp))
            Handle(c, a::openDrawer)
        }
        Options(s, c, a)
    }
}

/** 6 rows of JetBrains Mono, line height 1, stretched 1.5× tall; one fire → ice hue per row with glow.
 *  The design draws it at 12px; here the font size is picked so the widest row fills the width. */
@Composable
private fun BlockClock(time: String, c: NookColors) {
    val rows = remember(time) {
        (0 until 6).map { r -> time.map { GLYPHS[it]?.get(r) ?: "" }.joinToString(" ") }
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // monospace: measure the longest row at a reference size and scale to the width
        val refPx = with(density) { 100.dp.toPx() }
        val longest = rows.maxBy { it.length }
        val refWidth = remember(longest) {
            measurer.measure(longest, TextStyle(fontFamily = NookFonts.mono, fontSize = with(density) { refPx.toSp() }),
                softWrap = false, maxLines = 1).size.width.toFloat()
        }
        val sizePx = (refPx * constraints.maxWidth / refWidth).coerceAtMost(with(density) { 40.dp.toPx() })
        val rowDp = with(density) { sizePx.toDp() }
        val size = with(density) { sizePx.toSp() }
        val glowPx = with(density) { 6.dp.toPx() }
        Column(
            Modifier.height(rowDp * 9).graphicsLayer {   // 6 rows × 1.5
                scaleY = 1.5f
                transformOrigin = TransformOrigin(0f, 0f)
            }
        ) {
            rows.forEachIndexed { i, row ->
                val hue = c.fireToIce[i]
                BasicText(
                    row,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(
                        fontFamily = NookFonts.mono, fontSize = size, lineHeight = size, color = hue,
                        shadow = Shadow(hue.copy(alpha = 0.7f), blurRadius = glowPx),   // a tight neon halo, not scaled with the font
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                    ),
                    modifier = Modifier.height(rowDp),
                )
            }
        }
    }
}

@Composable
private fun Square(color: Color, glow: Boolean = false, size: androidx.compose.ui.unit.Dp = 6.dp) {
    Box(
        Modifier.size(size)
            .then(if (glow) Modifier.shadow(6.dp, RoundedCornerShape(1.dp), ambientColor = color, spotColor = color) else Modifier)
            .background(color, RoundedCornerShape(1.dp))
    )
}

@Composable
private fun DateRow(s: NookHomeState, c: NookColors) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicText(s.date, style = nookText(15.dp, c.ink, 20.dp), modifier = Modifier.weight(1f))
        s.battery?.let {
            Square(s.batteryHue, glow = true)
            Spacer(Modifier.width(6.dp))
            BasicText("$it %", style = nookText(12.dp, c.muted, 16.dp, FontWeight.Normal))
        }
    }
}

@Composable
private fun WeatherRow(w: NookWeather, c: NookColors, onClick: () -> Unit) {
    val sky = skyOf(w.code)
    val icon = when (sky) {
        Sky.Clear -> listOf(IconPart(NookIconData.SUN_FULL, c.files))
        Sky.Partly -> listOf(IconPart(NookIconData.SUN, c.files), IconPart(NookIconData.CLOUD, c.muted))
        Sky.Cloudy -> listOf(IconPart(NookIconData.CLOUD_FULL, c.muted))
        Sky.Rain -> listOf(IconPart(NookIconData.CLOUD_FULL, c.muted), IconPart(NookIconData.RAIN_DROPS, c.net))
    }
    val small = nookText(12.dp, c.muted, 16.dp, FontWeight.Normal)
    Row(
        Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Item { NookIcon(icon); BasicText("${w.temp} ${w.unit}", style = nookText(12.dp, c.ink, 16.dp)) }
        w.rainPct?.let { Item { NookIcon(listOf(IconPart(NookIconData.UMBRELLA, c.muted), IconPart(NookIconData.UMBRELLA_TIP, c.net))); BasicText("$it %", style = small) } }
        w.windKmh?.let { Item { NookIcon(listOf(IconPart(NookIconData.WIND, c.dev))); BasicText("$it km/h", style = small) } }
        w.sunset?.let { Item { NookIcon(listOf(IconPart(NookIconData.SUNSET_GROUND, c.muted), IconPart(NookIconData.SUNSET_SUN, c.warning))); BasicText(it, style = small) } }
    }
}

@Composable
private fun Item(content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
private fun SectionHeader(label: String, c: NookColors, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(label.uppercase(), style = nookLabel(c))
        Box(Modifier.weight(1f).height(1.dp).background(c.line))
        trailing?.let { BasicText(it, style = nookText(12.dp, c.faint, 16.dp, FontWeight.Normal)) }
    }
}

@Composable
private fun Agenda(s: NookHomeState, c: NookColors, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val count = s.agenda.size
        SectionHeader("Today // Agenda", c, if (s.agendaAllowed) "$count ${if (count == 1) "event" else "events"}" else null)
        Spacer(Modifier.height(4.dp))
        when {
            !s.agendaAllowed -> AgendaNote("Tap to show your calendar", c)
            s.agenda.isEmpty() -> AgendaNote("Nothing else today", c)
            else -> s.agenda.forEach { ev ->
                Row(Modifier.height(28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Square(ev.hue, ev.glow)
                    BasicText(ev.time, style = nookText(12.dp, c.muted, 16.dp, FontWeight.Normal), modifier = Modifier.width(48.dp))
                    BasicText(ev.title, style = nookText(13.dp, c.ink, 20.dp), maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (ev.whenText.isNotEmpty()) BasicText(ev.whenText, style = nookText(12.dp, ev.whenColor, 16.dp, FontWeight.Normal))
                }
            }
        }
    }
}

@Composable
private fun AgendaNote(text: String, c: NookColors) {
    Box(Modifier.height(28.dp), contentAlignment = Alignment.CenterStart) {
        BasicText(text, style = nookText(12.dp, c.muted, 16.dp, FontWeight.Normal))
    }
}

@Composable
private fun AppsAndShortcuts(s: NookHomeState, c: NookColors, a: NookHomeActions) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            s.apps.forEachIndexed { i, app ->
                Row(
                    Modifier.height(48.dp).widthIn(max = 400.dp).combinedClickable(
                        remember { MutableInteractionSource() }, null,
                        onLongClick = { a.changeApp(i) },
                        onClick = { if (s.editing || app.empty) a.changeApp(i) else a.openApp(i) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Square(if (app.empty) c.dim else app.hue)
                    BasicText(
                        app.name,
                        style = if (app.empty) nookText(15.dp, c.faint, 20.dp)
                                else nookText(32.dp, c.ink, 36.8.dp).copy(letterSpacing = (-0.5).dp.fixedSp()),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    if (s.editing) BasicText("change", style = nookText(12.dp, c.focus, 16.dp, FontWeight.Normal), modifier = Modifier.align(Alignment.Top).padding(top = 6.dp))
                }
            }
        }
        if (s.shortcuts.isNotEmpty()) {
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                s.shortcuts.forEachIndexed { i, sc ->
                    Box(
                        Modifier.size(52.dp)
                            .background(c.glass, RoundedCornerShape(4.dp))
                            .border(1.dp, c.line, RoundedCornerShape(4.dp))
                            .clickable { a.openShortcut(i) },
                        contentAlignment = Alignment.Center,
                    ) { NookIcon(listOf(IconPart(sc.icon, sc.hue)), size = 20.dp) }
                }
            }
        }
    }
}

@Composable
private fun Handle(c: NookColors, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(220.dp).height(44.dp).clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.width(32.dp).height(4.dp).background(c.dim, RoundedCornerShape(2.dp)))
            BasicText("Swipe up · hold for options", style = nookText(12.dp, c.faint, 16.dp, FontWeight.Normal))
        }
    }
}

/** HOME // OPTIONS: a glass sheet 12px from the edges over a light scrim. */
@Composable
private fun Options(s: NookHomeState, c: NookColors, a: NookHomeActions) {
    AnimatedVisibility(s.optionsOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
        Box(Modifier.fillMaxSize().background(c.scrim).clickable(remember { MutableInteractionSource() }, null) { a.closeOptions() })
    }
    val nav = WindowInsets.navigationBars.asPaddingValues()
    Box(Modifier.fillMaxSize().padding(bottom = nav.calculateBottomPadding()), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            s.optionsOpen,
            enter = slideInVertically(tween(180)) { it + 24 },
            exit = slideOutVertically(tween(180)) { it + 24 },
        ) {
            Column(
                Modifier.padding(12.dp).fillMaxWidth()
                    .background(c.sheet, RoundedCornerShape(8.dp))
                    .border(1.dp, c.line, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                Box(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) { SectionHeader("Home // Options", c) }
                MenuItem(NookIconData.SETTINGS, c.system, "Launcher settings", c, a::openSettings)
                MenuItem(NookIconData.WALLPAPER, c.media, "Wallpaper", c, a::pickWallpaper)
                MenuItem(NookIconData.EDIT_APPS, c.session, "Edit home apps", c, a::editApps)
                if (s.showSetDefault) MenuItem(NookIconData.CHECK, c.success, "Set as default launcher", c, a::setDefault)
            }
        }
    }
}

@Composable
private fun MenuItem(icon: String, hue: Color, label: String, c: NookColors, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NookIcon(listOf(IconPart(icon, hue)))
        BasicText(label, style = nookText(13.dp, c.ink, 20.dp))
    }
}

