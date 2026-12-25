package dev.vulcanlauncher.home

import android.content.Context
import android.net.Uri
import android.os.PowerManager
import dev.vulcanlauncher.MainActivity

private const val CLOCK = "app.flipclock"
private const val FRESH = 12 * 3_600_000L

fun Context.weatherInstalled() = runCatching { packageManager.getPackageInfo(CLOCK, 0) }.isSuccess

/** What the clock app answers: the WMO code, day or night, the city; [known] false when it gives nothing fresh. */
data class WeatherNow(val known: Boolean, val code: Int = -1, val day: Boolean = true, val city: String = "")

/** Asks the clock app; off the main thread, as it may have to start it. Null: too old a version, or refused. */
fun Context.readWeather(): WeatherNow? =
    runCatching {
            val b = contentResolver.call(Uri.parse("content://app.flipclock.weather"), "now", null, null)!!
            if (!b.containsKey("code") || System.currentTimeMillis() - b.getLong("at") > FRESH) WeatherNow(false)
            else WeatherNow(true, b.getInt("code"), b.getBoolean("day"), b.getString("city").orEmpty())
        }
        .getOrNull()

/** The weather settings, their own preferences: on, intensity (0..2), seconds shown (0: always), eco. */
class WeatherPrefs(context: Context) {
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

    var eco
        get() = p.getBoolean("eco", false)
        set(v) = p.edit().putBoolean("eco", v).apply()

    /** What weather does to our own wallpaper: nothing (0), the whole picture (1), the outlined object (2). */
    var picture
        get() = p.getInt("picture", 0)
        set(v) = p.edit().putInt("picture", v).apply()

    var outline: FloatArray?
        get() =
            p.getString("outline", null)?.split(',')?.mapNotNull(String::toFloatOrNull)?.takeIf { it.size >= 6 }
                ?.toFloatArray()
        set(v) = p.edit().putString("outline", v?.joinToString(",")).apply()
}

/** Home came to the front: ask for the weather and play it. */
fun MainActivity.playWeather() {
    val prefs = WeatherPrefs(this)
    val saving = getSystemService(PowerManager::class.java).isPowerSaveMode
    if (!prefs.on || saving || !weatherInstalled()) return stopWeather()
    val life = lifetime.token()
    Thread {
            val now = applicationContext.readWeather()
            val picture = applicationContext.weatherPicture()
            runOnUiThread {
                if (!life() || !resumed || now == null || !now.known) return@runOnUiThread
                weatherView()?.picture = picture
                weatherView()?.play(dev.vulcanlauncher.model.fxFor(now.code, now.day), prefs)
            }
        }
        .start()
}

fun MainActivity.stopWeather() {
    weatherView()?.stop()
}

const val WEATHER_TAG = "weather"

fun MainActivity.weatherView(): WeatherView? = window.decorView.findViewWithTag(WEATHER_TAG)
