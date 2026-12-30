package dev.vulcanlauncher.home

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.view.ViewGroup
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.model.Fx
import dev.vulcanlauncher.model.Mode
import dev.vulcanlauncher.model.phaseOf
import dev.vulcanlauncher.settings.outlineKey
import java.lang.ref.WeakReference
import java.util.Calendar

private const val CLOCK = "app.flipclock"
private const val FRESH = 12 * 3_600_000L

fun Context.weatherInstalled() =
    packageName == "com.premiumnews.launcher" && runCatching { packageManager.getPackageInfo(CLOCK, 0) }.isSuccess

/** What the clock app answers: the WMO code, day or night, the city; [known] false when it gives nothing fresh. */
data class WeatherNow(
    val known: Boolean,
    val code: Int = -1,
    val day: Boolean = true,
    val city: String = "",
    /** m/s and degrees the wind comes from; an older clock gives neither. */
    val wind: Float = 0f,
    val windFrom: Int = -1,
)

/** Asks the clock app; off the main thread, as it may have to start it. Null: too old a version, or refused. */
fun Context.readWeather(): WeatherNow? =
    runCatching {
            val b = contentResolver.call(Uri.parse("content://app.flipclock.weather"), "now", null, null)!!
            if (!b.containsKey("code") || System.currentTimeMillis() - b.getLong("at") > FRESH) WeatherNow(false)
            else
                WeatherNow(
                    true,
                    b.getInt("code"),
                    b.getBoolean("day"),
                    b.getString("city").orEmpty(),
                    b.getFloat("wind"),
                    b.getInt("wdir", -1),
                )
        }
        .getOrNull()

/** The weather settings, their own preferences: on, intensity (0..2), seconds shown (0: always), eco. */
class WeatherPrefs(private val context: Context) {
    private val p = context.getSharedPreferences("weather", Context.MODE_PRIVATE)
    var on
        get() = p.getBoolean("on", true)
        set(v) = p.edit().putBoolean("on", v).apply()

    var intensity
        get() = p.getInt("intensity", 1)
        set(v) = p.edit().putInt("intensity", v).apply()

    var seconds
        get() = p.getInt("seconds", 15)
        set(v) = p.edit().putInt("seconds", v).apply()

    /** Play on every return to home, not only after unlocking. */
    var everyReturn
        get() = p.getBoolean("every", false)
        set(v) = p.edit().putBoolean("every", v).apply()

    var mode
        get() = Mode.entries.getOrElse(p.getInt("mode", 0)) { Mode.REALISTIC }
        set(v) = p.edit().putInt("mode", v.ordinal).apply()

    /** Effects the user turned off. */
    var off: Set<Fx>
        get() = p.getStringSet("off", null).orEmpty().mapNotNull { n -> Fx.entries.find { it.name == n } }.toSet()
        set(v) = p.edit().putStringSet("off", v.map { it.name }.toSet()).apply()

    /** A colour over the screen to match the weather. */
    var grade
        get() = p.getBoolean("grade", false)
        set(v) = p.edit().putBoolean("grade", v).apply()

    /** Softer effects in the dark, by the light sensor. */
    var light
        get() = p.getBoolean("light", false)
        set(v) = p.edit().putBoolean("light", v).apply()

    var eco
        get() = p.getBoolean("eco", false)
        set(v) = p.edit().putBoolean("eco", v).apply()

    /** What weather does to our own wallpaper: nothing (0), the whole picture (1), the outlined object (2). */
    var picture
        get() = p.getInt("picture", 0)
        set(v) = p.edit().putInt("picture", v).apply()

    var outline: FloatArray?
        get() =
            p.getString(context.outlineKey(), null)?.split(',')?.mapNotNull(String::toFloatOrNull)?.takeIf { it.size >= 6 }
                ?.toFloatArray()
        set(v) = p.edit().putString(context.outlineKey(), v?.joinToString(",")).apply()
}

/** An unlock still waiting for its show: home may come up a moment before or after the lock screen goes. */
private object Unlock : BroadcastReceiver() {
    private const val WINDOW = 5_000L
    private var pending = false
    private var at = 0L
    private var home = WeakReference<MainActivity>(null)

    fun watch(activity: MainActivity) {
        if (home.get() == null && at == 0L) {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            filter.addAction(Intent.ACTION_SCREEN_ON)
            filter.addAction(Intent.ACTION_USER_PRESENT)
            activity.applicationContext.registerReceiver(this, filter)
            // A fresh process: home after a restart counts as an unlock.
            pending = true
            at = SystemClock.elapsedRealtime()
        }
        home = WeakReference(activity)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_SCREEN_OFF) {
            pending = true
            home.get()?.stopWeather()
            return
        }
        at = SystemClock.elapsedRealtime()
        val activity = home.get() ?: return
        if (activity.resumed) activity.unlockWeather()
    }

    /** True once per unlock, when home is what the unlock showed. */
    fun take(context: Context): Boolean {
        if (!pending || context.getSystemService(KeyguardManager::class.java).isKeyguardLocked) return false
        pending = false
        return SystemClock.elapsedRealtime() - at < WINDOW
    }
}

/** Home came to the front: play the weather if this is a moment for it. */
fun MainActivity.playWeather() {
    Unlock.watch(this)
    if (WeatherPrefs(this).everyReturn) showWeather() else unlockWeather()
}

/** Plays if an unlock is waiting; also asked when the window regains focus as the lock screen leaves. */
fun MainActivity.unlockWeather() {
    if (!WeatherPrefs(this).everyReturn && Unlock.take(this)) showWeather()
}

/** Counts the shows asked for: one the screen was touched or left before, or a newer one replaced, isn't played. */
private object Shows {
    var asked = 0
}

private fun MainActivity.showWeather() {
    val prefs = WeatherPrefs(this)
    val saving = getSystemService(PowerManager::class.java).isPowerSaveMode
    if (!prefs.on || saving || !weatherInstalled()) return stopWeather()
    val life = lifetime.token()
    val turn = ++Shows.asked
    Thread {
            val now = applicationContext.readWeather()?.takeIf { it.known } ?: return@Thread
            val fx = dev.vulcanlauncher.model.fxFor(now.code, now.day)
            if (fx.isEmpty()) return@Thread // nothing to draw: the picture isn't worth reading
            val picture = applicationContext.weatherPicture()
            runOnUiThread {
                if (!life() || !resumed || turn != Shows.asked) return@runOnUiThread
                weatherView()?.picture = picture
                weatherView()?.blow(now.wind, now.windFrom)
                weatherView()?.play(fx, prefs)
            }
        }
        .start()
}

fun MainActivity.stopWeather() {
    Shows.asked++
    weatherView()?.stop()
}

fun phaseNow() = phaseOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))

/** The screen was touched: the weather goes, also one still on its way. Its layer is a direct child of the root. */
fun MainActivity.touchWeather() {
    Shows.asked++
    val parent = root as? ViewGroup ?: return
    for (i in parent.childCount - 1 downTo 0) (parent.getChildAt(i) as? WeatherView)?.let { return it.fade() }
}

const val WEATHER_TAG = "weather"

fun MainActivity.weatherView(): WeatherView? = window.decorView.findViewWithTag(WEATHER_TAG)
