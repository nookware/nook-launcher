package com.github.codeworkscreativehub.mlauncher.nook.home

import android.Manifest
import android.app.SearchManager
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import com.github.codeworkscreativehub.mlauncher.data.AppListItem
import com.github.codeworkscreativehub.mlauncher.helper.openAppInfo
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.provider.CalendarContract
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.github.codeworkscreativehub.common.AppLogger
import com.github.codeworkscreativehub.mlauncher.MainActivity
import com.github.codeworkscreativehub.mlauncher.MainViewModel
import com.github.codeworkscreativehub.mlauncher.R
import com.github.codeworkscreativehub.mlauncher.data.Constants.AppDrawerFlag
import com.github.codeworkscreativehub.mlauncher.data.Prefs
import com.github.codeworkscreativehub.mlauncher.helper.ismlauncherDefault
import com.github.codeworkscreativehub.mlauncher.helper.openFirstWeatherApp
import com.github.codeworkscreativehub.mlauncher.helper.receivers.DeviceAdmin
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookColors
import com.github.codeworkscreativehub.mlauncher.nook.ui.nookColors
import com.github.codeworkscreativehub.mlauncher.services.ActionService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * nook's home screen (the "Home" board of the nook launcher design). Swapped in for upstream's
 * HomeFragment by NookFragmentFactory; it reuses upstream's prefs (home apps, weather location),
 * view model (launching, biometric-locked apps) and app drawer.
 */
class NookHomeFragment : Fragment(), NookHomeActions, NookDrawerActions {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel

    private var now by mutableStateOf(LocalDateTime.now())
    private var battery by mutableStateOf<Int?>(null)
    private var weather by mutableStateOf<NookWeather?>(null)
    private var agenda by mutableStateOf<List<NookEvent>>(emptyList())
    private var agendaAllowed by mutableStateOf(false)
    private var optionsOpen by mutableStateOf(false)
    private var editing by mutableStateOf(false)
    private var appsVersion by mutableIntStateOf(0)   // bump to re-read the home apps
    private var drawerOpen by mutableStateOf(false)
    private var drawerSeed = ""   // a letter typed on the home screen starts the search
    private var allApps by mutableStateOf<List<AppListItem>>(emptyList())
    private var drawerVersion by mutableIntStateOf(0)  // bump after hide / lock

    private val calendarPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        agendaAllowed = ok
        if (ok) refreshAgenda()
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0) battery = level * 100 / scale
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        prefs = Prefs(requireContext())
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            // Hardware keys typed on the home screen open the nook drawer with that letter, before
            // upstream's MainActivity.onKeyDown would open its own drawer for them.
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, event ->
                val ch = event.unicodeChar.toChar()
                if (event.action != KeyEvent.ACTION_DOWN || drawerOpen || !ch.isLetterOrDigit()) return@setOnKeyListener false
                openDrawer(ch.toString()); true
            }
            setContent {
                val c = nookColors()
                Box {
                    NookHome(state(c), c, this@NookHomeFragment, gestures())
                    val rows = remember(allApps, drawerVersion) { drawerApps() }
                    NookDrawer(drawerOpen, drawerSeed, rows, remember(drawerOpen) { prefs.autoOpenApp }, c, this@NookHomeFragment)
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // back closes the options sheet / edit mode; on a bare home screen it does nothing
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                drawerOpen = false
                optionsOpen = false
                editing = false
            }
        })
        viewModel.appList.observe(viewLifecycleOwner) { allApps = it.orEmpty() }
        viewModel.getAppList(includeHiddenApps = true, includeRecentApps = false)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                appsVersion++
                refreshAgenda()
                launch { weather = NookWeatherSource.get(requireContext()) }
                while (true) {
                    now = LocalDateTime.now()
                    // wake on the next minute
                    delay(60_000L - System.currentTimeMillis() % 60_000L + 50)
                    if (now.minute % 15 == 0) refreshAgenda()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!drawerOpen) view?.requestFocus()   // so typed letters reach the key listener
    }

    override fun onStart() {
        super.onStart()
        val sticky = requireContext().registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        sticky?.let { batteryReceiver.onReceive(requireContext(), it) }
    }

    override fun onStop() {
        drawerOpen = false
        super.onStop()
        runCatching { requireContext().unregisterReceiver(batteryReceiver) }
        optionsOpen = false
        editing = false
    }

    private fun refreshAgenda() {
        val ctx = context ?: return
        agendaAllowed = NookAgenda.granted(ctx)
        agenda = NookAgenda.today(ctx).take(3)
    }

    // ── state for the composable ──

    private fun state(c: NookColors): NookHomeState {
        @Suppress("UNUSED_EXPRESSION") appsVersion // read, so a bump recomposes
        val ctx = requireContext()
        val apps = (0 until prefs.homeAppsNum.coerceIn(1, 8)).map { i ->
            val app = prefs.getHomeAppModel(i)
            val name = prefs.getAppDisplayName(app)
            if (app.activityPackage.isEmpty() || name.isEmpty()) HomeApp("+ pick an app", c.dim, empty = true)
            else HomeApp(name, NookCategories.of(ctx, app.activityPackage).hue(c), empty = false)
        }
        val b = battery
        return NookHomeState(
            time = now.format(DateTimeFormatter.ofPattern("HH:mm")),
            date = now.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault())).lowercase(),
            battery = b,
            batteryHue = when { b == null -> c.success; b <= 15 -> c.error; b <= 30 -> c.warning; else -> c.success },
            weather = weather,
            agendaAllowed = agendaAllowed,
            agenda = agenda.map { agendaRow(it, c) },
            apps = apps,
            editing = editing,
            shortcuts = NookShortcuts.defaults.map { ShortcutTile(it.name, it.icon, it.category.hue(c)) },
            optionsOpen = optionsOpen,
            showSetDefault = !ismlauncherDefault(ctx),
        )
    }

    private fun agendaRow(e: NookEvent, c: NookColors): AgendaRow {
        val nowMs = System.currentTimeMillis()
        val mins = ((e.begin - nowMs) / 60_000L).toInt()
        val (whenText, soon) = when {
            e.begin <= nowMs -> "now" to true
            mins < 60 -> "in $mins min" to true
            else -> "" to false
        }
        // soon = orange with a glow; the rest take a hue per calendar
        val calHues = listOf(c.time, c.session, c.files, c.net, c.dev)
        val hue = if (soon) c.warning else calHues[(e.calendarId % calHues.size).toInt()]
        val time = if (e.allDay) "all day" else
            java.time.Instant.ofEpochMilli(e.begin).atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
        return AgendaRow(time, e.title, hue, soon, whenText, if (soon) c.warning else c.faint)
    }

    // ── gestures: swipe up = all apps, hold = options, left = camera, right = phone, double tap = lock ──

    private fun gestures(): Modifier = Modifier
        .pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = { lockPhone() },
                onLongPress = { if (!editing) optionsOpen = true },
                onTap = { if (optionsOpen) optionsOpen = false else if (editing) editing = false },
            )
        }
        .pointerInput(Unit) {
            var dx = 0f
            var dy = 0f
            detectDragGestures(
                onDragStart = { dx = 0f; dy = 0f },
                onDrag = { change, amount -> change.consume(); dx += amount.x; dy += amount.y },
                onDragEnd = {
                    val t = 60 * density
                    when {
                        dy < -t && abs(dy) > abs(dx) -> openDrawer()
                        dy > t && abs(dy) > abs(dx) -> expandNotifications()
                        dx < -80 * density && abs(dx) > abs(dy) -> start(NookShortcuts.camera(), "camera")
                        dx > 80 * density && abs(dx) > abs(dy) -> start(NookShortcuts.news(requireContext()), "Kagi News")
                    }
                },
            )
        }

    // ── actions ──

    override fun openApp(i: Int) {
        val app = prefs.getHomeAppModel(i)
        if (app.activityPackage.isEmpty()) changeApp(i) else viewModel.launchApp(app, this)
    }

    override fun changeApp(i: Int) {
        editing = false
        showAppList(AppDrawerFlag.SetHomeApp, n = i)
    }

    override fun openShortcut(i: Int) {
        val sc = NookShortcuts.defaults.getOrNull(i) ?: return
        val intent = sc.intent(requireContext())
        if (intent == null) {
            // nothing installed for this slot yet: let the drawer find something
            openDrawer()
            return
        }
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { AppLogger.e("NookHome", "shortcut ${sc.name} failed", it) }
    }

    private fun start(intent: Intent?, what: String) {
        if (intent == null) {
            Toast.makeText(requireContext(), "$what isn't installed", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { AppLogger.e("NookHome", "opening $what failed", it) }
    }

    override fun openWeather() = requireContext().openFirstWeatherApp()

    override fun openAgenda() {
        if (!NookAgenda.granted(requireContext())) {
            calendarPermission.launch(Manifest.permission.READ_CALENDAR)
            return
        }
        val intent = NookShortcuts.calendar(requireContext()) ?: run {
            val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").let {
                ContentUris.appendId(it, System.currentTimeMillis()); it.build()
            }
            Intent(Intent.ACTION_VIEW, uri)
        }
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    override fun openDrawer() = openDrawer("")

    private fun openDrawer(seed: String) {
        drawerSeed = seed
        optionsOpen = false
        editing = false
        viewModel.getAppList(includeHiddenApps = true, includeRecentApps = false)
        drawerOpen = true
    }

    // ── drawer ──

    private fun keyOf(app: AppListItem) = "${app.activityPackage}|${app.activityClass}|${app.user.hashCode()}"
    private fun itemOf(app: DrawerApp) = allApps.firstOrNull { keyOf(it) == app.key }

    /** Upstream's app list → drawer rows: hidden apps out, one row per activity and profile, A → Z. */
    private fun drawerApps(): List<DrawerApp> {
        val ctx = context ?: return emptyList()
        val hidden = prefs.hiddenApps
        val locked = prefs.lockedApps
        val me = requireContext().packageName
        return allApps.asSequence()
            .filter { it.activityPackage != me }
            .filterNot { a ->
                listOf(a.activityPackage, keyOf(a), "${a.activityPackage}|${a.user.hashCode()}").any { it in hidden }
            }
            .distinctBy { keyOf(it) }
            .map { a ->
                val work = a.profileType != "SYSTEM"
                DrawerApp(
                    key = keyOf(a),
                    name = prefs.getAppAlias(a.activityPackage).ifEmpty { a.activityLabel },
                    category = NookCategories.of(ctx, a.activityPackage),
                    work = work,
                    locked = a.settingsKey in locked,
                    canUninstall = !work && !a.isShortcut && !isSystemApp(a.activityPackage),
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .toList()
    }

    private fun isSystemApp(pkg: String) = runCatching {
        requireContext().packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0
    }.getOrDefault(true)

    override fun launch(app: DrawerApp) {
        val item = itemOf(app) ?: return
        viewModel.launchApp(item, this)
        drawerOpen = false
    }

    override fun webSearch(query: String) {
        val q = query.trim().ifEmpty { return }
        val search = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q)
        val browse = Intent(Intent.ACTION_VIEW, "https://duckduckgo.com/?q=${Uri.encode(q)}".toUri())
        runCatching { startActivity(search) }.recoverCatching { startActivity(browse) }
            .onFailure { AppLogger.e("NookDrawer", "web search failed", it) }
        drawerOpen = false
    }

    override fun appInfo(app: DrawerApp) {
        val item = itemOf(app) ?: return
        openAppInfo(requireContext(), item.user, item.activityPackage)
    }

    override fun toggleLock(app: DrawerApp) {
        val item = itemOf(app) ?: return
        val set = prefs.lockedApps.toMutableSet()
        if (!set.remove(item.settingsKey)) set.add(item.settingsKey)
        prefs.lockedApps = set
        drawerVersion++
    }

    override fun hide(app: DrawerApp) {
        prefs.hiddenApps = prefs.hiddenApps.toMutableSet().apply { add(app.key) }
        drawerVersion++
    }

    override fun uninstall(app: DrawerApp) {
        val item = itemOf(app) ?: return
        runCatching { startActivity(Intent(Intent.ACTION_DELETE, "package:${item.activityPackage}".toUri())) }
    }

    override fun addToHome(app: DrawerApp) {
        val item = itemOf(app) ?: return
        val n = prefs.homeAppsNum
        val free = (0 until n).firstOrNull { prefs.getHomeAppModel(it).activityPackage.isEmpty() }
        val slot = free ?: if (n < 8) n.also { prefs.homeAppsNum = n + 1 } else null
        if (slot == null) {
            Toast.makeText(requireContext(), "Home is full, hold an app there to change it", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.setHomeAppModel(slot, item)
        appsVersion++
        drawerOpen = false
    }

    override fun closeDrawer() { drawerOpen = false; view?.requestFocus() }

    override fun openOptions() { optionsOpen = true }
    override fun closeOptions() { optionsOpen = false }

    override fun openSettings() {
        optionsOpen = false
        runCatching { findNavController().navigate(R.id.action_mainFragment_to_settingsFragment) }
    }

    override fun pickWallpaper() {
        optionsOpen = false
        runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }
    }

    override fun editApps() {
        optionsOpen = false
        editing = true
    }

    override fun setDefault() {
        optionsOpen = false
        (activity as? MainActivity)?.setDefaultHomeScreen(requireContext())
    }

    /** Upstream's drawer, in the mode the flag asks for (launch, or pick the app for slot n). */
    private fun showAppList(flag: AppDrawerFlag, n: Int = 0) {
        viewModel.getAppList(false, true)
        try {
            if (findNavController().currentDestination?.id == R.id.mainFragment) {
                findNavController().navigate(
                    R.id.action_mainFragment_to_appListFragment,
                    Bundle().apply {
                        putString("flag", flag.toString())
                        putInt("n", n)
                        putString("profileType", "SYSTEM")
                    },
                )
            }
        } catch (e: Exception) {
            AppLogger.e("NookHome", "opening the drawer failed", e)
        }
    }

    private fun expandNotifications() {
        try {
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel")
                .invoke(requireContext().getSystemService("statusbar"))
        } catch (e: Exception) {
            ActionService.instance()?.openNotifications()
        }
    }

    /** Same order as upstream: device admin, then the accessibility service, else ask for admin. */
    private fun lockPhone() {
        val ctx = requireContext()
        val admin = ComponentName(ctx, DeviceAdmin::class.java)
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        when {
            dpm.isAdminActive(admin) -> dpm.lockNow()
            ActionService.instance() != null -> ActionService.instance()?.lockScreen()
            else -> startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin))
        }
    }
}
