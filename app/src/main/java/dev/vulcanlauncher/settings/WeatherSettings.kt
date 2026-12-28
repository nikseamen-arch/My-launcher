package dev.vulcanlauncher.settings

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.home.WeatherPrefs
import dev.vulcanlauncher.home.WeatherView
import dev.vulcanlauncher.home.phaseNow
import dev.vulcanlauncher.home.pictureBitmap
import dev.vulcanlauncher.home.readWeather
import dev.vulcanlauncher.home.weatherInstalled
import dev.vulcanlauncher.home.weatherPicture
import dev.vulcanlauncher.model.Fx
import dev.vulcanlauncher.model.Mode
import dev.vulcanlauncher.model.Phase
import dev.vulcanlauncher.model.SWITCHABLE
import dev.vulcanlauncher.model.boxOutline
import dev.vulcanlauncher.model.cutOut
import dev.vulcanlauncher.model.fxFor
import dev.vulcanlauncher.model.pickBox
import dev.vulcanlauncher.panel
import dev.vulcanlauncher.ui.Toggle
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.readAsSwitch
import dev.vulcanlauncher.ui.text
import java.io.ByteArrayOutputStream
import kotlin.math.hypot
import kotlin.math.roundToInt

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

/** Where each of [SWITCHABLE] has its name in [SAMPLES]. */
private val SAMPLE_OF = SWITCHABLE.map { fx -> SAMPLES.indexOfFirst { it.second.first() == fx } }

private fun SettingsActivity.chooseEffects(prefs: WeatherPrefs) {
    val on = BooleanArray(SWITCHABLE.size) { SWITCHABLE[it] !in prefs.off }
    dialog()
        .setTitle(R.string.weather_effects)
        .setMultiChoiceItems(SAMPLE_OF.map { getString(SAMPLES[it].first) }.toTypedArray(), on) { _, i, checked ->
            on[i] = checked
        }
        .setPositiveButton(R.string.ok) { _, _ ->
            prefs.off = SWITCHABLE.filterIndexed { i, _ -> !on[i] }.toSet()
            refresh()
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

/** The preview's wind, m/s; null: as it is outside. */
private val WINDS = listOf(null, 0f, 7f, 14f)
private var tryingWind = 0

/** The preview's time of day; 0: as it is now. */
private var tryingPhase = 0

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
    // The clock app may have been removed while settings were open.
    if (!weatherInstalled()) {
        list.addView(text(getString(R.string.weather_no_clock), 14f, m3.onSurfaceVariant).apply {
            setPadding((32 * dp).toInt(), (8 * dp).toInt(), (32 * dp).toInt(), 0)
        })
        return
    }
    val prefs = WeatherPrefs(this)
    val preview = WeatherView(this)
    fun show() {
        val sample = trying
        val wind = WINDS[tryingWind]
        val phase = if (tryingPhase == 0) phaseNow() else Phase.entries[tryingPhase - 1]
        Thread {
                val now = applicationContext.readWeather()?.takeIf { it.known }
                runOnUiThread {
                    // A chosen wind blows from the west, to the right.
                    if (wind != null) preview.blow(wind, 270)
                    else preview.blow(now?.wind ?: 0f, now?.windFrom ?: -1)
                    val day = if (tryingPhase == 0) now?.day ?: true else phase != Phase.NIGHT
                    var fx = if (sample != null) SAMPLES[sample].second else now?.let { fxFor(it.code, day) }
                    // The sun sample at night is a clear night.
                    if (fx != null && Fx.SUN in fx && phase == Phase.NIGHT) fx = fx - Fx.SUN + Fx.NIGHT
                    // A chosen sample shows even when it is turned off.
                    preview.hidden = if (sample == null) prefs.off else emptySet()
                    preview.graded = prefs.grade
                    if (fx != null) preview.play(fx, prefs.intensity, 0, prefs.eco, prefs.mode, phase)
                }
            }
            .start()
    }
    val state = text("", 14f, m3.onSurfaceVariant).apply { setPadding((32 * dp).toInt(), (8 * dp).toInt(), (32 * dp).toInt(), 0) }
    list.addView(state)
    Thread {
            val now = applicationContext.readWeather()
            runOnUiThread {
                val words =
                    when {
                        now == null -> getString(R.string.weather_old_app)
                        !now.known -> getString(R.string.weather_no_data)
                        else -> getString(R.string.weather_city, now.city) + " · " +
                                getString(R.string.weather_wind_now, now.wind.roundToInt())
                    }
                val saving = getSystemService(android.os.PowerManager::class.java).isPowerSaveMode
                state.text = if (saving) words + "\n" + getString(R.string.weather_saving) else words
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
        LinearLayout.LayoutParams(-1, ((if (prefs.picture > 0 && ownWallpaper()) 480 else 260) * dp).toInt()).apply {
            setMargins((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), 0)
        },
    )
    preview.paintPicture = true
    Thread {
            val picture = applicationContext.weatherPicture()
            runOnUiThread {
                preview.picture = picture
                show()
            }
        }
        .start()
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
            wrappingChipsRow(
                getString(R.string.weather_wind),
                listOf(R.string.weather_now, R.string.weather_calm, R.string.weather_windy, R.string.weather_strong)
                    .map(::getString),
                tryingWind,
            ) {
                tryingWind = it
                refresh()
            },
            wrappingChipsRow(
                getString(R.string.weather_phase),
                listOf(
                        R.string.weather_now,
                        R.string.weather_morning,
                        R.string.weather_day,
                        R.string.weather_evening,
                        R.string.weather_night,
                    )
                    .map(::getString),
                tryingPhase,
            ) {
                tryingPhase = it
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
                getString(R.string.weather_when),
                listOf(R.string.weather_when_unlock, R.string.weather_when_every).map(::getString),
                if (prefs.everyReturn) 1 else 0,
            ) {
                prefs.everyReturn = it == 1
                refresh()
            },
            wrappingChipsRow(
                getString(R.string.weather_mode),
                listOf(R.string.weather_realistic, R.string.weather_cinematic, R.string.weather_minimal).map(::getString),
                prefs.mode.ordinal,
            ) {
                prefs.mode = Mode.entries[it]
                refresh()
            },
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
            listItem(
                null,
                getString(R.string.weather_effects),
                SWITCHABLE.indices.filter { SWITCHABLE[it] !in prefs.off }
                    .joinToString { getString(SAMPLES[SAMPLE_OF[it]].first) }
                    .ifEmpty { getString(R.string.weather_effects_none) },
            ) {
                chooseEffects(prefs)
            },
            toggle(R.string.weather_grade, R.string.weather_grade_info, prefs.grade) {
                prefs.grade = it
                show()
            },
            toggle(R.string.weather_light, R.string.weather_light_info, prefs.light) { prefs.light = it },
            toggle(R.string.weather_eco, R.string.weather_eco_info, prefs.eco) {
                prefs.eco = it
                show()
            },
        ),
    )
    picturePanel(list, prefs)
}

/** Weather falling on our own wallpaper: all of it, or an object outlined by hand or found by AI. */
private fun SettingsActivity.picturePanel(list: LinearLayout, prefs: WeatherPrefs) {
    val rows = ArrayList<View>()
    rows.add(
        wrappingChipsRow(
            getString(R.string.weather_picture),
            listOf(R.string.weather_pic_off, R.string.weather_pic_all, R.string.weather_pic_object).map(::getString),
            prefs.picture,
        ) {
            prefs.picture = it
            refresh()
        },
    )
    if (!ownWallpaper())
        rows.add(
            listItem(null, getString(R.string.weather_set_wallpaper), getString(R.string.weather_set_wallpaper_info)) {
                chooseWallpaper()
            },
        )
    else if (prefs.picture == 2) {
        rows.add(
            listItem(
                null,
                getString(R.string.weather_draw),
                getString(if (prefs.outline == null) R.string.weather_no_outline else R.string.weather_has_outline),
            ) {
                drawOutline(prefs)
            },
        )
        rows.add(
            listItem(null, getString(R.string.weather_find), findState ?: getString(R.string.weather_find_info)) {
                findObject(prefs)
            },
        )
    }
    panel(list, null, rows)
}

private var findState: String? = null
private var finding = false

/** Sends a small copy of the picture to the detector, cuts the object out of its box and shows it to be checked. */
private fun SettingsActivity.findObject(prefs: WeatherPrefs) {
    if (finding) return
    val ai = AiPrefs(this)
    when (aiBlock(this, ai, 120_000)) {
        AiBlock.OFFLINE -> return say(getString(R.string.weather_ai_offline))
        AiBlock.SETUP -> return say(getString(R.string.weather_ai_setup))
        AiBlock.NO_NETWORK,
        AiBlock.METERED,
        AiBlock.LIMIT -> return say(getString(R.string.weather_ai_blocked))
        null -> {}
    }
    finding = true
    say(getString(R.string.weather_finding))
    Thread {
            val result = runCatching {
                val full = applicationContext.pictureBitmap(1280)!!
                val scale = minOf(1f, 640f / maxOf(full.width, full.height))
                val small =
                    Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true)
                val jpeg = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 80, it) }
                val box = pickBox(aiDetect(ai, jpeg.toByteArray())) ?: return@runCatching null
                val pixels = IntArray(small.width * small.height)
                small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
                cutOut(pixels, small.width, small.height, box) ?: boxOutline(box, small.width, small.height)
            }
            runOnUiThread {
                finding = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                val outline = result.getOrNull()
                when {
                    result.isFailure ->
                        say(getString(R.string.weather_ai_error, result.exceptionOrNull()?.message.orEmpty()))
                    outline == null -> say(getString(R.string.weather_nothing))
                    else -> {
                        say(null)
                        drawOutline(prefs, outline)
                    }
                }
            }
        }
        .start()
}

private fun SettingsActivity.say(text: String?) {
    findState = text
    refresh()
}

/** The picture with the outline on it: a finger going round draws a new one. [found]: the AI's, to accept or redo. */
private fun SettingsActivity.drawOutline(prefs: WeatherPrefs, found: FloatArray? = null) {
    val picture = pictureBitmap(1280) ?: return
    val view = OutlineView(this, picture, found ?: prefs.outline)
    sheet()
        .setTitle(R.string.weather_draw)
        .setMessage(R.string.weather_draw_info)
        .setView(view)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(R.string.save) { _, _ ->
            view.outline()?.let {
                prefs.outline = it
                prefs.picture = 2
                refresh()
            }
        }
        .show()
}

private class OutlineView(context: Context, private val picture: Bitmap, first: FloatArray?) : View(context) {
    private val dp = resources.displayMetrics.density
    private val points = ArrayList<Float>().apply { first?.forEach { add(it) } }
    private val box = RectF()
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun outline() = points.takeIf { it.size >= 6 }?.toFloatArray()

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        // Most of the screen: the object is often a small part of a tall picture.
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (resources.displayMetrics.heightPixels * 0.66f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width / picture.width.toFloat(), height / picture.height.toFloat())
        box.set(0f, 0f, picture.width * scale, picture.height * scale)
        box.offset((width - box.width()) / 2, (height - box.height()) / 2)
        paint.style = Paint.Style.FILL
        paint.color = -1
        canvas.drawBitmap(picture, null, box, paint)
        if (points.size < 4) return
        path.reset()
        for (i in points.indices step 2) {
            val x = box.left + points[i] * box.width()
            val y = box.top + points[i + 1] * box.height()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        paint.color = 0x403D7BFF
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f * dp
        paint.color = 0xFF5B93FF.toInt()
        canvas.drawPath(path, paint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (box.isEmpty) return true
        // The sheet must not take the finger for a swipe away.
        parent.requestDisallowInterceptTouchEvent(true)
        val x = ((e.x - box.left) / box.width()).coerceIn(0f, 1f)
        val y = ((e.y - box.top) / box.height()).coerceIn(0f, 1f)
        if (e.actionMasked == MotionEvent.ACTION_DOWN) points.clear()
        if (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_MOVE) {
            val n = points.size
            if (n == 0 || hypot((x - points[n - 2]) * box.width(), (y - points[n - 1]) * box.height()) > 6 * dp) {
                points.add(x)
                points.add(y)
            }
        }
        invalidate()
        return true
    }
}
