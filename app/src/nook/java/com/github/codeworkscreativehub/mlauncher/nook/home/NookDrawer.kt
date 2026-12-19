package com.github.codeworkscreativehub.mlauncher.nook.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.codeworkscreativehub.mlauncher.nook.ui.IconPart
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookColors
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookIcon
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookIconData
import com.github.codeworkscreativehub.mlauncher.nook.ui.nookLabel
import com.github.codeworkscreativehub.mlauncher.nook.ui.nookText
import java.text.Normalizer

/** One drawer row. [key] is unique per activity and profile (work apps appear next to personal ones). */
data class DrawerApp(
    val key: String,
    val name: String,
    val category: NookCategory,
    val work: Boolean,
    val locked: Boolean,
    val canUninstall: Boolean,
)

interface NookDrawerActions {
    fun launch(app: DrawerApp)
    fun webSearch(query: String)
    fun appInfo(app: DrawerApp)
    fun toggleLock(app: DrawerApp)
    fun hide(app: DrawerApp)
    fun uninstall(app: DrawerApp)
    fun addToHome(app: DrawerApp)
    fun closeDrawer()
}

private fun fold(s: String) =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

/** Matches: names starting with the query first, then names with a word starting with it, then anywhere. */
fun filterApps(apps: List<DrawerApp>, query: String): List<DrawerApp> {
    val q = fold(query)
    if (q.isEmpty()) return apps
    return apps.mapNotNull { a ->
        val n = fold(a.name)
        when {
            n.startsWith(q) -> 0 to a
            n.split(' ', '-', '.', '_').any { it.startsWith(q) } -> 1 to a
            n.contains(q) || a.category.label == q -> 2 to a
            else -> null
        }
    }.sortedBy { it.first }.map { it.second }
}

/**
 * ALL APPS: the design's sheet, 64dp short of the top, over the home's scrim. Handle, APPS // SEARCH,
 * the search field (focused on open), result count, 44dp rows with a category square. While typing,
 * the first hit is highlighted cyan and ⏎ opens it; nothing found → ⏎ searches the web.
 * With upstream's "auto open app" on, a single match opens by itself. Hold a row for its options.
 */
@Composable
fun NookDrawer(open: Boolean, seed: String, apps: List<DrawerApp>, autoOpen: Boolean, c: NookColors, a: NookDrawerActions) {
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<DrawerApp?>(null) }
    LaunchedEffect(open) { if (open) query = seed else { query = ""; menuFor = null } }
    BackHandler(open) { if (menuFor != null) menuFor = null else a.closeDrawer() }
    // the hold menu sits at the bottom: get the keyboard out of its way
    val focusManager = LocalFocusManager.current
    LaunchedEffect(menuFor) { if (menuFor != null) focusManager.clearFocus() }

    AnimatedVisibility(open, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
        Box(Modifier.fillMaxSize().background(c.scrim).clickable(remember { MutableInteractionSource() }, null) { a.closeDrawer() })
    }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    AnimatedVisibility(
        open,
        enter = slideInVertically(tween(180)) { it },
        exit = slideOutVertically(tween(180)) { it },
    ) {
        val hits = remember(apps, query) { filterApps(apps, query) }
        // upstream's "auto open app": typing down to a single match opens it
        LaunchedEffect(hits, query) {
            if (autoOpen && query.isNotBlank() && hits.size == 1) a.launch(hits[0])
        }
        Box(Modifier.fillMaxSize().padding(top = top + 16.dp)) {
            Column(
                Modifier.fillMaxSize()
                    .background(c.bg000.copy(alpha = 0.97f), RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .border(1.dp, c.line, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .clickable(remember { MutableInteractionSource() }, null) {}   // eat taps, don't close
                    .imePadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            ) {
                SheetHandle(c, a::closeDrawer)
                Spacer(Modifier.height(4.dp))
                BasicText("APPS // SEARCH", style = nookLabel(c))
                Spacer(Modifier.height(8.dp))
                SearchField(query, { query = it }, hits.size, open, c) {
                    hits.firstOrNull()?.let(a::launch) ?: a.webSearch(query)
                }
                Spacer(Modifier.height(12.dp))
                val list = rememberLazyListState()
                LaunchedEffect(query) { list.scrollToItem(0) }
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    state = list,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp),
                ) {
                    itemsIndexed(hits, key = { _, it -> it.key }) { i, app ->
                        AppRow(app, current = query.isNotBlank() && i == 0, c, { a.launch(app) }, { menuFor = app })
                    }
                    if (hits.isEmpty() && query.isNotBlank()) item {
                        BasicText(
                            "No app matches “${query.trim()}”. Press ⏎ to search the web.",
                            Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                            style = nookText(13.dp, c.muted, 20.dp, FontWeight.Normal),
                        )
                    }
                }
            }
        }
    }
    AppMenu(menuFor, c, a) { menuFor = null }
}

@Composable
private fun SheetHandle(c: NookColors, close: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.width(120.dp).height(28.dp)
                .clickable(remember { MutableInteractionSource() }, null, onClick = close)
                .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 12) close() } },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.width(32.dp).height(4.dp).background(c.dim, RoundedCornerShape(2.dp))) }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, count: Int, open: Boolean, c: NookColors, onGo: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(open) { if (open) { focus.requestFocus(); keyboard?.show() } }
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    val shape = RoundedCornerShape(4.dp)
    Row(
        Modifier.fillMaxWidth().height(48.dp)
            .then(if (focused) Modifier.shadow(10.dp, shape, ambientColor = c.focus, spotColor = c.focus) else Modifier)
            .background(c.bg200, shape)
            .border(1.dp, if (focused) c.focus else c.line, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NookIcon(listOf(IconPart(NookIconData.SEARCH, c.accent)), size = 16.dp)
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) BasicText("Type to filter", style = nookText(15.dp, c.faint, 20.dp, FontWeight.Normal))
            BasicTextField(
                query, onQuery,
                Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused },
                singleLine = true,
                textStyle = nookText(15.dp, c.ink, 20.dp),
                cursorBrush = SolidColor(c.focus),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
            )
        }
        BasicText("$count", style = nookText(12.dp, c.faint, 16.dp, FontWeight.Normal))
    }
}

@Composable
private fun AppRow(app: DrawerApp, current: Boolean, c: NookColors, onClick: () -> Unit, onHold: () -> Unit) {
    val hue = if (current) c.focus else app.category.hue(c)
    Row(
        Modifier.fillMaxWidth().height(44.dp)
            .background(if (current) c.focus.copy(alpha = 0.16f) else Color.Transparent, RoundedCornerShape(4.dp))
            .combinedClickable(onClick = onClick, onLongClick = onHold)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(6.dp)
                .then(if (current) Modifier.shadow(6.dp, RoundedCornerShape(1.dp), ambientColor = hue, spotColor = hue) else Modifier)
                .background(hue, RoundedCornerShape(1.dp))
        )
        BasicText(app.name, Modifier.weight(1f), style = nookText(15.dp, c.ink, 20.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (app.locked) NookIcon(listOf(IconPart(NookIconData.PASSWORDS, c.faint)), size = 14.dp)
        BasicText(
            if (app.work) "${app.category.label} · work" else app.category.label,
            style = nookText(12.dp, c.muted, 16.dp, FontWeight.Normal),
        )
    }
}

/** APP // NAME: what upstream's drawer offers on hold, as a sheet like HOME // OPTIONS. */
@Composable
private fun AppMenu(app: DrawerApp?, c: NookColors, a: NookDrawerActions, close: () -> Unit) {
    var last by remember { mutableStateOf(app) }
    if (app != null) last = app
    AnimatedVisibility(app != null, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
        Box(Modifier.fillMaxSize().background(c.scrim).clickable(remember { MutableInteractionSource() }, null, onClick = close))
    }
    val nav = WindowInsets.navigationBars.asPaddingValues()
    Box(Modifier.fillMaxSize().padding(bottom = nav.calculateBottomPadding()), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            app != null,
            enter = slideInVertically(tween(180)) { it + 24 },
            exit = slideOutVertically(tween(180)) { it + 24 },
        ) {
            val x = last ?: return@AnimatedVisibility
            val run = { f: (DrawerApp) -> Unit -> { close(); f(x) } }
            Column(
                Modifier.padding(12.dp).fillMaxWidth()
                    .background(c.sheet, RoundedCornerShape(8.dp))
                    .border(1.dp, c.line, RoundedCornerShape(8.dp))
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .padding(12.dp)
            ) {
                Row(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText("APP // ${x.name.uppercase()}", style = nookLabel(c), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Item(NookIconData.EDIT_APPS, c.session, "Put on home", c, run(a::addToHome))
                Item(NookIconData.PASSWORDS, c.warning, if (x.locked) "Unlock" else "Lock with fingerprint", c, run(a::toggleLock))
                Item(NookIconData.SETTINGS, c.system, "App info", c, run(a::appInfo))
                Item(NookIconData.HIDE, c.dev, "Hide from drawer", c, run(a::hide))
                if (x.canUninstall) Item(NookIconData.TRASH, c.accent, "Uninstall", c, run(a::uninstall))
            }
        }
    }
}

@Composable
private fun Item(icon: String, hue: Color, label: String, c: NookColors, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NookIcon(listOf(IconPart(icon, hue)))
        BasicText(label, style = nookText(13.dp, c.ink, 20.dp))
    }
}
