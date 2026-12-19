package com.github.codeworkscreativehub.mlauncher.nook

import android.content.Context
import android.os.Process
import androidx.core.content.edit
import com.github.codeworkscreativehub.common.AppLogger
import com.github.codeworkscreativehub.mlauncher.data.AppListItem
import com.github.codeworkscreativehub.mlauncher.data.Prefs

/**
 * The design's home line-up on a fresh install: six apps, one per kind (terminal, browser,
 * messages, music, files, mail), each the first of its candidates that is installed.
 * Runs once, and only when every home slot is still empty, so it never replaces a pick.
 */
object NookDefaults {
    private const val KEY = "home_defaults_applied"
    private const val KEY_ORIENTATION = "portrait_lock_applied"
    private const val KEY_AUTO_OPEN = "auto_open_applied"
    private const val KEY_STATUS_BAR = "status_bar_hidden_applied"

    private val lineUp: List<List<String>> = listOf(
        listOf("com.termux", "md.obsidian", "ai.opencode.mobilecode", "com.github.android"),           // terminal / dev
        listOf("com.brave.browser", "org.mozilla.firefox", "com.android.chrome"),                      // browser
        listOf("org.thoughtcrime.securesms", "com.whatsapp", "ch.threema.app", "com.google.android.apps.messaging"), // messages
        listOf("com.spotify.music", "app.symfonik.music.player", "com.soundcloud.android"),            // music
        listOf("org.fossify.filemanager", "com.nextcloud.client", "com.google.android.documentsui"),    // files
        listOf("net.thunderbird.android", "com.fsck.k9", "com.google.android.gm"),                      // mail
    )

    fun applyOnFirstRun(context: Context) {
        val nook = context.getSharedPreferences("nook", Context.MODE_PRIVATE)
        // The home is designed for portrait: switch on upstream's own "lock orientation" once.
        // Its own key, so phones that already ran the home defaults get it too; turning it off
        // in settings sticks.
        if (!nook.getBoolean(KEY_ORIENTATION, false)) {
            Prefs(context).apply { lockOrientation = true; lockOrientationPortrait = true }
            nook.edit { putBoolean(KEY_ORIENTATION, true) }
        }
        // Search opens the app once only one matches (upstream's "auto open app"), once; can be turned off.
        if (!nook.getBoolean(KEY_AUTO_OPEN, false)) {
            Prefs(context).autoOpenApp = true
            nook.edit { putBoolean(KEY_AUTO_OPEN, true) }
        }
        // No status bar over the launcher (upstream's setting, applied on every resume); once, can be turned back on.
        if (!nook.getBoolean(KEY_STATUS_BAR, false)) {
            Prefs(context).showStatusBar = false
            nook.edit { putBoolean(KEY_STATUS_BAR, true) }
        }
        if (nook.getBoolean(KEY, false)) return
        try {
            val prefs = Prefs(context)
            val anySet = (0 until 8).any { prefs.getHomeAppModel(it).activityPackage.isNotEmpty() }
            if (!anySet) {
                val picks = lineUp.mapNotNull { candidates -> candidates.firstNotNullOfOrNull { item(context, it) } }
                picks.forEachIndexed { i, app -> prefs.setHomeAppModel(i, app) }
                if (picks.isNotEmpty()) prefs.homeAppsNum = picks.size
            }
            nook.edit { putBoolean(KEY, true) }
        } catch (e: Exception) {
            AppLogger.e("NookDefaults", "home defaults failed", e)
        }
    }

    private fun item(context: Context, pkg: String): AppListItem? {
        val pm = context.packageManager
        val component = pm.getLaunchIntentForPackage(pkg)?.component ?: return null
        val label = runCatching { pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString() }.getOrDefault(pkg)
        return AppListItem(
            activityLabel = label,
            activityPackage = pkg,
            activityClass = component.className,
            user = Process.myUserHandle(),
            customTag = "",
        )
    }
}
