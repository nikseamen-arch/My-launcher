package dev.vulcanlauncher.settings

import android.graphics.drawable.GradientDrawable
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.home.WeatherPrefs
import dev.vulcanlauncher.home.WeatherView
import dev.vulcanlauncher.home.readWeather
import dev.vulcanlauncher.model.Fx
import dev.vulcanlauncher.model.fxFor
import dev.vulcanlauncher.panel
import dev.vulcanlauncher.ui.Toggle
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.readAsSwitch
import dev.vulcanlauncher.ui.text

private val SECONDS = listOf(5, 15, 30, 60, 0)

/** The effect on the preview, kept while the page redraws; null: today's weather. */
private var trying: Int? = null

private val SAMPLES =
    listOf(
        R.string.weather_fx_rain to setOf(Fx.RAIN, Fx.DROPS),
        R.string.weather_fx_drops to setOf(Fx.DROPS),
        R.string.weather_fx_sun to setOf(Fx.SUN),
        R.string.weather_fx_snow to setOf(Fx.SNOW),
        R.string.weather_fx_clouds to setOf(Fx.CLOUDS),
        R.string.weather_fx_fog to setOf(Fx.FOG),
        R.string.weather_fx_storm to setOf(Fx.STORM, Fx.RAIN),
        R.string.weather_fx_night to setOf(Fx.NIGHT),
    )

private fun SettingsActivity.toggle(title: Int, info: Int, on: Boolean, change: (Boolean) -> Unit) =
    Toggle(this, on).let { toggle ->
        listItem(null, getString(title), getString(info), trailing = toggle) {
                toggle.checked = !toggle.checked
                change(toggle.checked)
            }
            .apply { readAsSwitch(toggle) }
    }

/** Settings > Weather on home: shown only while the clock app is installed. */
fun SettingsActivity.weatherPage(list: LinearLayout) {
    val prefs = WeatherPrefs(this)
    val preview = WeatherView(this)
    fun show() {
        val sample = trying
        if (sample != null) return preview.play(SAMPLES[sample].second, prefs.intensity, 0, prefs.eco)
        Thread {
                val now = applicationContext.readWeather()
                runOnUiThread {
                    if (now != null && now.known) preview.play(fxFor(now.code, now.day), prefs.intensity, 0, prefs.eco)
                }
            }
            .start()
    }
    val state = text("", 14f, m3.onSurfaceVariant).apply { setPadding((32 * dp).toInt(), (8 * dp).toInt(), (32 * dp).toInt(), 0) }
    list.addView(state)
    Thread {
            val now = applicationContext.readWeather()
            runOnUiThread {
                state.text =
                    when {
                        now == null -> getString(R.string.weather_old_app)
                        !now.known -> getString(R.string.weather_no_data)
                        else -> getString(R.string.weather_city, now.city)
                    }
            }
        }
        .start()
    // A dark stage: the effects are light and need it, whatever the theme.
    val stage =
        FrameLayout(this).apply {
            background =
                GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF14233D.toInt(), 0xFF35496A.toInt()))
                    .apply { cornerRadius = 24 * dp }
            clipToOutline = true
            addView(preview, FrameLayout.LayoutParams(-1, -1))
        }
    list.addView(
        stage,
        LinearLayout.LayoutParams(-1, (260 * dp).toInt()).apply {
            setMargins((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), 0)
        },
    )
    stage.post { show() }
    panel(
        list,
        null,
        listOf(
            wrappingChipsRow(
                getString(R.string.weather_try),
                listOf(getString(R.string.weather_now)) + SAMPLES.map { getString(it.first) },
                (trying ?: -1) + 1,
            ) {
                trying = if (it == 0) null else it - 1
                refresh()
            },
        ),
    )
    panel(
        list,
        null,
        listOf(
            toggle(R.string.weather_on, R.string.weather_on_info, prefs.on) { prefs.on = it },
            wrappingChipsRow(
                getString(R.string.weather_intensity),
                listOf(R.string.weather_low, R.string.weather_medium, R.string.weather_high).map(::getString),
                prefs.intensity,
            ) {
                prefs.intensity = it
                refresh()
            },
            wrappingChipsRow(
                getString(R.string.weather_time),
                SECONDS.map { if (it == 0) getString(R.string.weather_always) else getString(R.string.weather_seconds, it) },
                SECONDS.indexOf(prefs.seconds),
            ) {
                prefs.seconds = SECONDS[it]
                refresh()
            },
            toggle(R.string.weather_eco, R.string.weather_eco_info, prefs.eco) {
                prefs.eco = it
                show()
            },
        ),
    )
}
