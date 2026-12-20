package com.github.codeworkscreativehub.mlauncher.nook.home

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.location.LocationManager
import android.provider.CalendarContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.github.codeworkscreativehub.common.AppLogger
import com.github.codeworkscreativehub.mlauncher.data.Constants
import com.github.codeworkscreativehub.mlauncher.data.Prefs
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookColors
import com.github.codeworkscreativehub.mlauncher.nook.ui.NookIconData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

// ── weather: Open-Meteo (no key), at upstream's saved location or the last known one ──

data class NookWeather(
    val temp: Int,
    val unit: String,
    val code: Int,
    val rainPct: Int?,
    val windKmh: Int?,
    val sunset: String?,
)

object NookWeatherSource {
    private const val TAG = "NookWeather"
    private var cache: Pair<Long, NookWeather>? = null
    private const val MAX_AGE_MS = 30 * 60 * 1000L

    suspend fun get(context: Context): NookWeather? {
        cache?.let { (at, w) -> if (System.currentTimeMillis() - at < MAX_AGE_MS) return w }
        val (lat, lon) = location(context) ?: return null
        return withContext(Dispatchers.IO) {
            try {
                val fahrenheit = Prefs(context).tempUnit == Constants.TempUnits.Fahrenheit
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,weather_code,wind_speed_10m" +
                    "&hourly=precipitation_probability&daily=sunset&forecast_days=1&timezone=auto" +
                    if (fahrenheit) "&temperature_unit=fahrenheit" else ""
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val cur = json.getJSONObject("current")
                val hourly = json.optJSONObject("hourly")
                // rain chance for the current hour
                val rain = hourly?.let { h ->
                    val times = h.getJSONArray("time")
                    val probs = h.getJSONArray("precipitation_probability")
                    val now = cur.getString("time").take(13) // yyyy-MM-ddTHH
                    (0 until times.length()).firstOrNull { times.getString(it).startsWith(now) }
                        ?.let { probs.optInt(it) }
                }
                val sunset = json.optJSONObject("daily")?.optJSONArray("sunset")?.optString(0)
                    ?.substringAfter('T')?.take(5)
                NookWeather(
                    temp = cur.getDouble("temperature_2m").roundToInt(),
                    unit = if (fahrenheit) "°F" else "°C",
                    code = cur.optInt("weather_code", -1),
                    rainPct = rain,
                    windKmh = cur.optDouble("wind_speed_10m").takeIf { !it.isNaN() }?.roundToInt(),
                    sunset = sunset,
                ).also { cache = System.currentTimeMillis() to it }
            } catch (e: Exception) {
                AppLogger.e(TAG, "weather fetch failed", e)
                null
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun location(context: Context): Pair<Double, Double>? {
        val prefs = Prefs(context)
        if (!prefs.gpsLocation) return prefs.loadLocation()
        val granted = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (!granted) return prefs.loadLocation()
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        return loc?.let { it.latitude to it.longitude } ?: prefs.loadLocation()
    }
}

/** WMO weather code → which of the design's icons, and whether it rains. */
enum class Sky { Clear, Partly, Cloudy, Rain }

fun skyOf(code: Int): Sky = when (code) {
    0, 1 -> Sky.Clear
    2 -> Sky.Partly
    3, 45, 48 -> Sky.Cloudy
    in 51..67, in 80..82, in 95..99 -> Sky.Rain
    in 71..77, 85, 86 -> Sky.Cloudy
    else -> Sky.Partly
}

// ── agenda: today's remaining events from the calendar provider ──

data class NookEvent(val begin: Long, val end: Long, val title: String, val calendarId: Long, val allDay: Boolean)

object NookAgenda {
    fun granted(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Events still to come (or running) until midnight, earliest first. */
    fun today(context: Context, includeAllDay: Boolean = false): List<NookEvent> {
        if (!granted(context)) return emptyList()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(now.toString()).appendPath(midnight.toString()).build()
        val cols = arrayOf(
            CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
            CalendarContract.Instances.TITLE, CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.ALL_DAY,
        )
        val out = mutableListOf<NookEvent>()
        try {
            context.contentResolver.query(uri, cols, null, null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext()) {
                    val e = NookEvent(c.getLong(0), c.getLong(1), c.getString(2) ?: "", c.getLong(3), c.getInt(4) == 1)
                    if (e.end < now) continue
                    if (e.allDay && !includeAllDay) continue
                    out += e
                }
            }
        } catch (e: Exception) {
            AppLogger.e("NookAgenda", "calendar query failed", e)
        }
        return out
    }
}

// ── categories: one Ramen hue per kind of app (the design's 6px squares) ──

enum class NookCategory(val label: String) {
    Media("media"), Time("time"), Security("security"), Files("files"), Dev("dev"),
    Comms("comms"), Net("net"), System("system"), Session("session");

    fun hue(c: NookColors): androidx.compose.ui.graphics.Color = when (this) {
        Media -> c.media; Time -> c.time; Security -> c.warning; Files -> c.files; Dev -> c.dev
        Comms -> c.comms; Net -> c.net; System -> c.system; Session -> c.session
    }
}

object NookCategories {
    // package-name hints first (they know more than Android's few categories), then Android's
    private val hints: List<Pair<Regex, NookCategory>> = listOf(
        Regex("pass|auth|2fa|twofa|keepass|bitwarden|vpn|securego|pushtan|otp") to NookCategory.Security,
        Regex("calendar|clock|alarm|timer|deskclock") to NookCategory.Time,
        Regex("dialer|phone|contacts|messag|mail|thunderbird|whatsapp|signal|securesms|threema|telegram|discord|element|vector|matrix|snapchat|instagram|chat|slack|teams") to NookCategory.Comms,
        Regex("browser|chrome|firefox|brave|vivaldi|maps|komoot|navigation|weather|hafas|db\\b") to NookCategory.Net,
        Regex("terminal|termux|git|code|opencode|ssh|homeassistant") to NookCategory.Dev,
        Regex("notes|files|filemanager|documents|docs|office|nextcloud|seafile|obsidian|paperless|scan|keep") to NookCategory.Files,
        Regex("camera|photo|gallery|immich|music|spotify|soundcloud|audible|podcast|player|youtube|netflix|twitch|jellyfin|video") to NookCategory.Media,
        Regex("settings|launcher|calculator|android\\.vending|playstore") to NookCategory.System,
    )

    private val cache = HashMap<String, NookCategory>()

    fun of(context: Context, pkg: String): NookCategory = cache.getOrPut(pkg) {
        hints.firstOrNull { it.first.containsMatchIn(pkg.lowercase()) }?.second ?: fromAndroid(context, pkg)
    }

    private fun fromAndroid(context: Context, pkg: String): NookCategory {
        val cat = runCatching { context.packageManager.getApplicationInfo(pkg, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
        return when (cat) {
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_IMAGE, ApplicationInfo.CATEGORY_GAME -> NookCategory.Media
            ApplicationInfo.CATEGORY_SOCIAL -> NookCategory.Comms
            ApplicationInfo.CATEGORY_MAPS, ApplicationInfo.CATEGORY_NEWS -> NookCategory.Net
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> NookCategory.Files
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> NookCategory.System
            else -> NookCategory.Session
        }
    }
}

// ── the shortcut column: the design's four defaults, resolved to apps on this phone ──

data class NookShortcut(val name: String, val icon: String, val category: NookCategory, val intent: (Context) -> Intent?)

object NookShortcuts {
    /** Home gestures: swipe left = camera, swipe right = Kagi News. */
    fun camera(): Intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
    fun news(context: Context): Intent? = firstInstalled(context, "com.kagi.news")

    private fun firstInstalled(context: Context, vararg pkgs: String): Intent? =
        pkgs.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }

    private const val GOOGLE_CALENDAR = "com.google.android.calendar"

    /** The user's calendar app: known non-Google calendars first, then any app in the
     *  calendar category that isn't Google's, and Google Calendar only as the last resort. */
    fun calendar(context: Context): Intent? {
        firstInstalled(context, "org.fossify.calendar", "ws.xsoh.etar", "com.simplemobiletools.calendar.pro",
            "me.proton.android.calendar", "com.appgenix.bizcal", "org.withouthat.acalendar",
            "com.fairphone.calendar")?.let { return it }
        val probe = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
        val pkgs = context.packageManager.queryIntentActivities(probe, 0).map { it.activityInfo.packageName }.distinct()
        return pkgs.filter { it != GOOGLE_CALENDAR }.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
            ?: firstInstalled(context, GOOGLE_CALENDAR)
    }

    val defaults = listOf(
        NookShortcut("Calendar", NookIconData.CALENDAR, NookCategory.Time) { calendar(it) },
        NookShortcut("Home Assistant", NookIconData.HOUSE, NookCategory.Dev) {
            firstInstalled(it, "io.homeassistant.companion.android", "io.homeassistant.companion.android.minimal")
        },
        NookShortcut("Passwords", NookIconData.PASSWORDS, NookCategory.Security) {
            firstInstalled(it, "com.nordpass.android.app.password.manager", "com.x8bit.bitwarden",
                "proton.android.pass", "com.kunzisoft.keepass.free", "com.kunzisoft.keepass.libre", "com.onepassword.android")
        },
        NookShortcut("Phone", NookIconData.PHONE, NookCategory.Comms) {
            Intent(Intent.ACTION_DIAL)
        },
    )
}
