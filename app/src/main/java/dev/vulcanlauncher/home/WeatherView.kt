package dev.vulcanlauncher.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.View
import dev.vulcanlauncher.model.Fx
import dev.vulcanlauncher.model.Mode
import dev.vulcanlauncher.model.Phase
import dev.vulcanlauncher.model.fxAlpha
import dev.vulcanlauncher.model.gradeFor
import dev.vulcanlauncher.model.lightGain
import dev.vulcanlauncher.model.scene
import dev.vulcanlauncher.model.windSlant
import dev.vulcanlauncher.model.windStrength
import dev.vulcanlauncher.model.without
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private class P(var x: Float, var y: Float, var z: Float, var phase: Float, var kind: Int = 0, var v: Float = 0f)

private const val TAU = (2 * PI).toFloat()

/** The weather drawn over home. It takes no touches and draws nothing while stopped. */
class WeatherView(context: Context) : View(context), SensorEventListener {
    /** Effects the user turned off, and whether the screen takes the weather's colour; set before [play]. */
    var hidden = emptySet<Fx>()
    var graded = false
    private var adapts = false
    private var grade = 0
    private var sensing = false
    private var gain = 1f
    private var target = 1f

    /** The light sensor runs only while something is on screen to adapt. */
    private fun sense() {
        val want = adapts && visibility == VISIBLE && windowVisibility == VISIBLE && isAttachedToWindow
        if (want == sensing) return
        val manager = context.getSystemService(SensorManager::class.java) ?: return
        sensing =
            if (want) {
                val sensor = manager.getDefaultSensor(Sensor.TYPE_LIGHT)
                sensor != null && manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            } else {
                manager.unregisterListener(this)
                false
            }
        if (!sensing) {
            gain = 1f
            target = 1f
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        target = lightGain(event.values[0])
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        sense()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        sense()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        sense()
    }

    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val matrix = Matrix()
    private val path = Path()
    private var fx = emptySet<Fx>()
    private var amount = 1f
    private var eco = false
    private var show = 0L
    private var started = 0L
    private var last = 0L
    private var t = 0f
    private var built = false
    private var flash = 0f
    private var bolt = FloatArray(0)

    private val rain = ArrayList<P>()
    private val drops = ArrayList<P>()
    private val snow = ArrayList<P>()
    private val stars = ArrayList<P>()
    private val puffs = ArrayList<P>()
    private val fog = ArrayList<P>()
    private var flakes = emptyList<Bitmap>()
    private var soft: Bitmap? = null
    private var glow: Bitmap? = null
    private var rays: List<Bitmap> = emptyList()
    private var cloud: Bitmap? = null

    private var slant = windSlant(0f, -1)
    private var strength = 0f
    private var gust = 1f

    /** The wind to draw with: [ms] metres a second, coming [from] these degrees (-1: unknown). */
    fun blow(ms: Float, from: Int) {
        slant = windSlant(ms, from)
        strength = windStrength(ms)
    }

    /** Sideways drift comes back in on the other side, so the screen stays evenly filled. */
    private fun wrap(p: P, margin: Float) {
        if (p.x < -margin) p.x += width + 2 * margin
        if (p.x > width + margin) p.x -= width + 2 * margin
    }

    /** Our wallpaper for drops to bend and light to catch; set before [play]. */
    var picture: WeatherPicture? = null
        set(v) {
            field = v
            built = false
        }

    /** Settings' preview draws the picture too; on home the system wallpaper does. */
    var paintPicture = false
    private var shader: BitmapShader? = null
    private val lens = Matrix()
    private val place = Matrix()
    private val outlinePath = Path()
    private val outlineRegion = Region()
    private val objectBounds = Rect()
    private val runners = ArrayList<P>()
    private val splashes = ArrayList<P>()

    /** The picture as the wallpaper shows it: centred and cropped to the screen. */
    private fun placePicture() {
        val pic = picture
        shader = null
        outlinePath.reset()
        outlineRegion.setEmpty()
        runners.clear()
        splashes.clear()
        if (pic == null) return
        val bw = pic.bitmap.width
        val bh = pic.bitmap.height
        val scale = maxOf(width / bw.toFloat(), height / bh.toFloat())
        place.reset()
        place.postScale(scale, scale)
        place.postTranslate((width - bw * scale) / 2, (height - bh * scale) / 2)
        shader = BitmapShader(pic.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val o = pic.outline ?: return
        for (i in o.indices step 2) {
            val at = floatArrayOf(o[i] * bw, o[i + 1] * bh)
            place.mapPoints(at)
            if (i == 0) outlinePath.moveTo(at[0], at[1]) else outlinePath.lineTo(at[0], at[1])
        }
        outlinePath.close()
        outlineRegion.setPath(outlinePath, Region(0, 0, width, height))
        outlineRegion.getBounds(objectBounds)
    }

    /** A point on the object's top edge in view pixels, or null where the picked column has none. */
    private fun onTop(): FloatArray? {
        val pic = picture ?: return null
        val top = pic.top ?: return null
        val i = Random.nextInt(top.size)
        if (top[i].isNaN()) return null
        val at = floatArrayOf((i + Random.nextFloat()) / top.size * pic.bitmap.width, top[i] * pic.bitmap.height)
        place.mapPoints(at)
        return at
    }

    init {
        visibility = GONE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun hasOverlappingRendering() = false

    private var mode = Mode.REALISTIC
    private var phase = Phase.DAY
    private var reacts = false
    private var push = 0f
    private var glide = 0f
    private var page = Float.NaN
    private val dust = ArrayList<P>()
    private var tint: Shader? = null
    private var vignette: Shader? = null
    private var moonlight: Shader? = null
    private var glowLight: Shader? = null
    private var beam: Shader? = null

    fun play(weather: Set<Fx>, prefs: WeatherPrefs) {
        val seconds = if (prefs.eco) min(prefs.seconds.takeIf { it > 0 } ?: 8, 8) else prefs.seconds
        reacts = prefs.swipe && !prefs.eco
        hidden = prefs.off
        graded = prefs.grade
        adapts = prefs.light
        play(weather, prefs.intensity, seconds, prefs.eco, prefs.mode, phaseNow())
    }

    fun play(weather: Set<Fx>, intensity: Int, seconds: Int, saving: Boolean, mode: Mode, phase: Phase) {
        // Nothing to add to unknown weather; a known one keeps its light even with no particles.
        if (weather.isEmpty()) return stop()
        fx = without(scene(weather, phase, mode), hidden)
        grade = if (graded) gradeFor(weather) else 0
        if (grade == 0 && weather.all { it in hidden }) return stop()
        this.mode = mode
        this.phase = phase
        push = 0f
        glide = 0f
        val style = when (mode) {
            Mode.REALISTIC -> 1f
            Mode.CINEMATIC -> 1.3f
            Mode.MINIMAL -> 0.35f
        }
        amount = floatArrayOf(0.45f, 1f, 1.7f)[intensity.coerceIn(0, 2)] * style * if (saving) 0.55f else 1f
        eco = saving
        show = seconds * 1000L
        started = SystemClock.uptimeMillis()
        last = started
        built = false
        flash = 0f
        alpha = 0f
        visibility = VISIBLE
        sense()
        invalidate()
    }

    /** The pages are at [position]: particles are carried the way the screen is swiped. */
    fun scrolled(position: Float) {
        val moved = position - page
        page = position
        // Not a number at first; a long jump is a page set, not a swipe.
        if (!reacts || visibility != VISIBLE || !(abs(moved) < 0.5f)) return
        push = (push - moved * width * 7).coerceIn(-1100 * dp, 1100 * dp)
    }

    fun stop() {
        visibility = GONE
        fx = emptySet()
        grade = 0
        sense()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        built = false
    }

    private fun r(from: Float, to: Float) = from + Random.nextFloat() * (to - from)

    private fun build() {
        built = true
        val w = width.toFloat()
        val h = height.toFloat()
        placePicture()
        // Particles in proportion to the area, so the unfolded screen isn't thinner.
        val area = (w * h / (dp * dp) / 320_000f).coerceIn(0.3f, 2.5f) * amount
        fun fill(list: ArrayList<P>, n: Int, make: () -> P) {
            list.clear()
            repeat((n * area).toInt()) { list.add(make()) }
        }
        fill(rain, if (Fx.RAIN in fx) 170 else 0) { P(r(0f, w), r(-h, h), r(0.35f, 1f), 0f) }
        fill(drops, if (Fx.DROPS in fx) 60 else 0) {
            drop(r(0f, h)).also { if (mode == Mode.CINEMATIC) it.z *= 1.3f }
        }
        if (Fx.DEW in fx) repeat((55 * area).toInt()) { drops.add(drop(r(0f, h)).also { it.z = r(1.2f, 3f) * dp }) }
        fill(snow, if (Fx.SNOW in fx) if (mode == Mode.MINIMAL) 70 else 150 else 0) { P(r(0f, w), r(0f, h), r(0.2f, 1f), r(0f, TAU), Random.nextInt(4)) }
        fill(stars, if (Fx.NIGHT in fx) 110 else 0) { P(r(0f, w), r(0f, h * 0.65f), r(0.4f, 1.5f), r(0f, TAU)) }
        fill(puffs, if (Fx.CLOUDS in fx) if (mode == Mode.CINEMATIC) 5 else 4 else 0) { P(r(0f, w), r(0f, h * 0.22f), r(0.6f, 1.2f), 0f, v = r(5f, 14f) * dp) }
        fill(fog, if (Fx.FOG in fx) 14 else if (Fx.MIST in fx) 7 else 0) { P(r(0f, w), r(h * 0.1f, h), r(0.25f, 0.6f), 0f, v = r(6f, 20f) * dp) }
        if (snow.isNotEmpty() && flakes.isEmpty()) flakes = List(4, ::flake)
        if (soft == null) soft = blot(64, 0xFFFFFFFF.toInt())
        if (Fx.SUN in fx && glow == null) {
            glow = sunGlow()
            rays = listOf(sunRays(1), sunRays(2))
        }
        if (puffs.isNotEmpty() && cloud == null) cloud = cloudBitmap()
        fill(dust, if (Fx.DUST in fx) 45 else 0) { P(r(0f, w), r(0f, h), r(0.6f, 1.8f), r(0f, TAU)) }
        lights(w, h)
    }

    /** The gradients of the time of day. */
    private fun lights(w: Float, h: Float) {
        val color =
            when (phase) {
                Phase.MORNING -> 0xFFD28A
                Phase.DAY -> 0xFFF4DC
                Phase.EVENING -> 0xFF8A3C
                Phase.NIGHT -> 0x22408C
            }
        val base =
            when (mode) {
                Mode.REALISTIC -> 0.08f
                Mode.CINEMATIC -> 0.16f
                Mode.MINIMAL -> 0.03f
            } * if (phase == Phase.DAY) 0.3f else 1f
        tint = LinearGradient(0f, 0f, 0f, h, white(base, color), white(base * 0.5f, color), Shader.TileMode.CLAMP)
        val reach = maxOf(w, h)
        vignette =
            if (mode != Mode.CINEMATIC) null
            else
                RadialGradient(w / 2, h / 2, reach * 0.66f, intArrayOf(0, 0, 0x66000000), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        moonlight = RadialGradient(w * 0.8f, h * 0.11f, reach * 0.8f, white(0.2f, 0xB4CDFF), 0x00B4CDFF, Shader.TileMode.CLAMP)
        glowLight = RadialGradient(w, h * 0.2f, reach * 0.85f, white(0.34f, 0xFF962D), 0x00FF962D, Shader.TileMode.CLAMP)
        beam = RadialGradient(w * 0.9f, 0f, reach, white(0.2f, 0xFFE6AA), 0x00FFE6AA, Shader.TileMode.CLAMP)
    }

    private fun wash(canvas: Canvas, shader: Shader?, opacity: Float = 1f) {
        shader ?: return
        paint.style = Paint.Style.FILL
        paint.color = white(opacity)
        paint.shader = shader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }

    /** Cinematic day: broad shafts of light slowly swaying from the upper right. */
    private fun beams(canvas: Canvas) {
        val x = width * 0.9f
        val long = maxOf(width, height) * 1.3f
        paint.style = Paint.Style.FILL
        for (i in 0 until 5) {
            val a = 1.75f + i * 0.27f + 0.04f * sin(t * 0.4f + i * 2)
            val half = 0.035f + 0.02f * (i % 2)
            path.reset()
            path.moveTo(x, -20 * dp)
            path.lineTo(x + cos(a - half) * long, sin(a - half) * long)
            path.lineTo(x + cos(a + half) * long, sin(a + half) * long)
            path.close()
            paint.color = white(0.65f + 0.35f * sin(t * 0.8f + i * 1.7f))
            paint.shader = beam
            canvas.drawPath(path, paint)
        }
        paint.shader = null
    }

    private fun dust(canvas: Canvas, dt: Float) {
        for (p in dust) {
            p.y -= 7 * p.z * dp * dt
            p.x += (sin(t * 0.6f + p.phase) * 10 * dp + push * 0.4f) * dt
            if (p.y < 0) p.y = height.toFloat()
            wrap(p, 0f)
            fill(white(0.2f + 0.35f * abs(sin(t * 0.9f + p.phase)), 0xFFE9BE))
            canvas.drawCircle(p.x, p.y, p.z * dp, paint)
        }
    }

    /** Evening: warm light from the side and two long flares. */
    private fun evening(canvas: Canvas) {
        wash(canvas, glowLight)
        for (i in 0 until 2) {
            val y = height * (0.2f + 0.34f * i)
            val x = width * (0.72f - 0.4f * i) + sin(t * 0.3f + i * 2) * 30 * dp
            val pulse = 0.35f + 0.2f * sin(t + i * 2.5f)
            stamp(canvas, soft, x, y, width * 0.45f, 3 * dp, pulse)
            stamp(canvas, soft, x, y, 16 * dp, 16 * dp, pulse)
        }
    }

    private fun drop(y: Float): P {
        val p = P(r(0f, width.toFloat()), y, if (Random.nextFloat() < 0.12f) r(7f, 12f) * dp else r(2f, 5f) * dp, 0f)
        if (!outlineRegion.isEmpty) {
            // Drops rest on the object only.
            for (tries in 0 until 20) {
                p.x = r(objectBounds.left.toFloat(), objectBounds.right.toFloat())
                p.y = r(objectBounds.top.toFloat(), objectBounds.bottom.toFloat())
                if (outlineRegion.contains(p.x.toInt(), p.y.toInt())) break
            }
        }
        return p
    }

    private fun blot(size: Int, color: Int): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            val c = size / 2f
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = RadialGradient(c, c, c, color, color and 0xFFFFFF, Shader.TileMode.CLAMP)
            Canvas(it).drawCircle(c, c, c, p)
        }

    /** A six-armed crystal with side branches, each [kind] shaped its own way, over a faint halo. */
    private fun flake(kind: Int): Bitmap {
        val size = (26 * dp).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val arm = c * 0.9f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(c, c, c, 0x44FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawCircle(c, c, c, p)
        p.shader = null
        p.color = Color.WHITE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1.1f * dp
        val branches = listOf(floatArrayOf(0.45f, 0.3f, 0.72f, 0.2f), floatArrayOf(0.55f, 0.36f), floatArrayOf(0.3f, 0.2f, 0.55f, 0.3f, 0.78f, 0.18f), floatArrayOf(0.68f, 0.3f))[kind]
        repeat(6) {
            canvas.save()
            canvas.rotate(60f * it, c, c)
            canvas.drawLine(c, c, c, c - arm, p)
            for (i in branches.indices step 2) {
                val y = c - arm * branches[i]
                val len = arm * branches[i + 1]
                canvas.drawLine(c, y, c - len * 0.8f, y - len * 0.6f, p)
                canvas.drawLine(c, y, c + len * 0.8f, y - len * 0.6f, p)
            }
            canvas.restore()
        }
        if (kind % 2 == 1) canvas.drawCircle(c, c, arm * 0.16f, p)
        return bitmap
    }

    /** A white-hot core melting into a warm corona. */
    private fun sunGlow(): Bitmap {
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = size / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader =
            RadialGradient(
                c,
                c,
                c,
                intArrayOf(-1, 0xFFFFFDF2.toInt(), 0xE6FFEDB0.toInt(), 0x80FFC864.toInt(), 0x33FFAA46, 0x00FF9632),
                floatArrayOf(0f, 0.09f, 0.14f, 0.24f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        Canvas(bitmap).drawCircle(c, c, c, p)
        return bitmap
    }

    /** Many thin rays of uneven length and strength; drawn small, so scaling up softens their edges. */
    private fun sunRays(seed: Int): Bitmap {
        val size = 256
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val random = Random(seed)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val wedge = Path()
        repeat(46) {
            val a = random.nextFloat() * TAU
            val len = c * (0.35f + 0.65f * random.nextFloat() * random.nextFloat())
            val half = 0.006f + 0.022f * random.nextFloat()
            val strength = (40 + random.nextInt(80)) shl 24
            p.shader = RadialGradient(c, c, len, strength or 0xFFE6AA, 0x00FFD28C, Shader.TileMode.CLAMP)
            wedge.reset()
            wedge.moveTo(c, c)
            wedge.lineTo(c + cos(a - half) * len, c + sin(a - half) * len)
            wedge.lineTo(c + cos(a + half) * len, c + sin(a + half) * len)
            wedge.close()
            canvas.drawPath(wedge, p)
        }
        return bitmap
    }

    private fun cloudBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val puff = blot(128, 0xCCF0F4FA.toInt())
        val random = Random(7)
        val to = RectF()
        repeat(28) {
            val x = 40 + random.nextFloat() * 320
            val middle = 1f - abs(x - 200f) / 220f
            val rad = 24 + 44 * middle * (0.6f + random.nextFloat() * 0.6f)
            val y = 130 - random.nextFloat() * 60 * middle
            to.set(x - rad, y - rad * 0.75f, x + rad, y + rad * 0.75f)
            canvas.drawBitmap(puff, null, to, paint)
        }
        return bitmap
    }

    private val box = RectF()

    private fun stamp(canvas: Canvas, bitmap: Bitmap?, x: Float, y: Float, rx: Float, ry: Float, opacity: Float) {
        bitmap ?: return
        paint.alpha = (255 * opacity.coerceIn(0f, 1f)).toInt()
        box.set(x - rx, y - ry, x + rx, y + ry)
        canvas.drawBitmap(bitmap, null, box, paint)
    }

    private fun fill(color: Int) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun white(opacity: Float, rgb: Int = 0xFFFFFF) = ((255 * opacity.coerceIn(0f, 1f)).toInt() shl 24) or rgb

    override fun onDraw(canvas: Canvas) {
        if ((fx.isEmpty() && grade == 0) || width == 0) return
        val now = SystemClock.uptimeMillis()
        if (show > 0 && now - started >= show) {
            stop()
            return
        }
        if (!built) build()
        val dt = min(0.05f, (now - last) / 1000f)
        last = now
        t += dt
        gust = 1f + 0.35f * strength * sin(t * 0.7f) * sin(t * 1.9f)
        gain += (target - gain) * min(1f, dt * 2)
        alpha = fxAlpha(now - started, show) * gain
        push *= exp(-4 * dt)
        glide += push * dt * 0.12f
        glide *= exp(-2 * dt)
        if (paintPicture) picture?.let { paint.alpha = 255; canvas.drawBitmap(it.bitmap, place, paint) }
        if (grade != 0) {
            fill(grade)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
        wash(canvas, tint)
        wash(canvas, vignette)
        // Fog and mist take some contrast out of what is behind.
        if (Fx.FOG in fx || Fx.MIST in fx) {
            val veil = if (mode == Mode.MINIMAL) 0.07f else if (Fx.FOG in fx) 0.15f else 0.06f
            fill(white(veil, 0xB4BCC8))
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
        canvas.save()
        canvas.translate(glide, 0f)
        if (Fx.MOON in fx) wash(canvas, moonlight)
        if (Fx.NIGHT in fx) night(canvas)
        if (Fx.SUN in fx) sun(canvas)
        if (Fx.RAYS in fx) beams(canvas)
        if (Fx.GLOW in fx) evening(canvas)
        if (Fx.GLINT in fx) {
            val pulse = 0.22f + 0.14f * sin(t * 1.4f)
            stamp(canvas, soft, width * 0.86f, height * 0.08f, 34 * dp, 34 * dp, pulse)
        }
        canvas.restore()
        if (Fx.DUST in fx) dust(canvas, dt)
        if (Fx.CLOUDS in fx) clouds(canvas, dt)
        if (Fx.FOG in fx || Fx.MIST in fx) fog(canvas, dt)
        if (Fx.RAIN in fx) rain(canvas, dt)
        if (Fx.STORM in fx) storm(canvas, dt)
        if (Fx.DROPS in fx || Fx.DEW in fx) drops(canvas, dt)
        if (Fx.SNOW in fx) snow(canvas, dt)
        if (Fx.RAIN in fx) runOff(canvas, dt)
        if (Fx.SUN in fx) catchLight(canvas)
        if (Fx.SNOW in fx) settleSnow(canvas)
        if (eco) postInvalidateDelayed(42) else postInvalidateOnAnimation()
    }

    /** Clouds and fog move with the wind and faster the stronger it is. */
    private fun drift(p: P, rx: Float, dt: Float) {
        p.x += p.v * dt * (1 + 5 * strength) * if (slant < 0) -1 else 1
        if (p.x - rx > width) p.x = -rx
        if (p.x + rx < 0) p.x = width + rx
    }

    private fun rain(canvas: Canvas, dt: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val lean = slant * gust
        for (p in rain) {
            val v = (900 * p.z + 300) * dp * (1 + 0.35f * strength)
            p.y += v * dt
            p.x += (v * lean + push * 0.7f) * dt
            if (p.y > height) {
                p.y = r(-80f, 0f) * dp
                p.x = r(0f, width.toFloat())
            }
            wrap(p, 0f)
            val long = 26 * p.z * dp
            paint.color = white(0.15f + 0.45f * p.z, 0xB9D7FF)
            paint.strokeWidth = p.z * 1.6f * dp
            canvas.drawLine(p.x, p.y, p.x - long * lean, p.y - long, paint)
        }
    }

    private fun storm(canvas: Canvas, dt: Float) {
        val w = width.toFloat()
        if (flash <= 0 && Random.nextFloat() < dt * if (mode == Mode.MINIMAL) 0.1f else 0.35f * amount) {
            flash = 1f
            val points = ArrayList<Float>()
            var x = r(w * 0.15f, w * 0.85f)
            var y = 0f
            val end = height * r(0.4f, 0.65f)
            while (y < end) {
                val nx = x + r(-22f, 22f) * dp
                val ny = y + r(14f, 34f) * dp
                points.add(x)
                points.add(y)
                points.add(nx)
                points.add(ny)
                x = nx
                y = ny
            }
            bolt = points.toFloatArray()
        }
        if (flash <= 0) return
        fill(white(flash * flash * if (mode == Mode.CINEMATIC) 0.55f else 0.4f, 0xC8D7FF))
        canvas.drawRect(0f, 0f, w, height.toFloat(), paint)
        if (mode == Mode.MINIMAL) {
            flash -= dt * 6
            return
        }
        paint.style = Paint.Style.STROKE
        paint.color = white(flash * 0.35f, 0x9FB8FF)
        paint.strokeWidth = 7 * dp
        canvas.drawLines(bolt, paint)
        paint.color = white(flash, 0xEBF2FF)
        paint.strokeWidth = 2 * dp
        canvas.drawLines(bolt, paint)
        flash -= dt * if (mode == Mode.MINIMAL) 6 else 3
    }

    /** Drops resting on the glass; the big ones now and then run down and leave small ones behind. */
    private fun drops(canvas: Canvas, dt: Float) {
        var trail: ArrayList<P>? = null
        val it = drops.iterator()
        while (it.hasNext()) {
            val p = it.next()
            // A swipe shakes them: they slide with it, and the heavier ones start to run.
            if (abs(push) > 60 * dp) {
                p.x += push * dt * min(1f, p.z / (10 * dp)) * 0.45f
                if (p.v == 0f && p.z > 3 * dp && mode != Mode.MINIMAL && Random.nextFloat() < dt * 2) p.v = r(40f, 90f) * dp
            }
            if (p.v == 0f && p.z > 6 * dp && mode != Mode.MINIMAL && Random.nextFloat() < dt * 0.25f) p.v = r(30f, 90f) * dp
            if (p.v > 0) {
                p.v += 60 * dp * dt
                p.y += p.v * dt
                p.x += sin(p.y / dp * 0.05f) * 12 * dp * dt
                p.phase += p.v * dt
                if (p.phase > 18 * dp) {
                    p.phase = 0f
                    val list = trail ?: ArrayList<P>().also { l -> trail = l }
                    list.add(P(p.x + r(-1f, 1f) * dp, p.y - p.z * 1.6f, r(1f, 2.4f) * dp, 0f, kind = 1))
                }
                val gone = !outlineRegion.isEmpty && !outlineRegion.contains(p.x.toInt(), p.y.toInt())
                if (p.y > height + p.z * 2 || gone) {
                    val fresh = drop(r(-20f, height * 0.4f))
                    p.x = fresh.x
                    p.y = fresh.y
                    p.z = fresh.z
                    p.v = 0f
                }
            }
            if (p.kind == 1) p.z -= dt * 0.4f * dp
            if (p.z < 0.6f * dp) it.remove() else glass(canvas, p)
        }
        trail?.let(drops::addAll)
    }

    private fun glass(canvas: Canvas, p: P) {
        val x = p.x
        val y = p.y
        val r = p.z
        fill(0x30000000)
        canvas.drawOval(x - r, y - r * 1.02f, x + r, y + r * 1.22f, paint)
        val s = shader
        if (s != null) {
            // The drop is a small lens: what is behind it, turned over and drawn smaller.
            lens.set(place)
            lens.postScale(0.45f, -0.45f, x, y)
            s.setLocalMatrix(lens)
            paint.shader = s
            paint.alpha = 255
            canvas.drawOval(x - r, y - r * 1.12f, x + r, y + r * 1.12f, paint)
        }
        fill(if (s != null) 0x1EDCEBFF else 0x26DCEBFF)
        canvas.drawOval(x - r, y - r * 1.12f, x + r, y + r * 1.12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = r * 0.14f
        paint.color = 0x99D7E8FF.toInt()
        canvas.drawArc(x - r * 0.8f, y - r * 0.9f, x + r * 0.8f, y + r * 0.9f, 20f, 130f, false, paint)
        val warm = mode == Mode.CINEMATIC && (phase == Phase.MORNING || phase == Phase.EVENING)
        fill(if (warm) 0xEEFFCD82.toInt() else 0xDDFFFFFF.toInt())
        canvas.drawCircle(x - r * 0.32f, y - r * 0.42f, r * 0.17f, paint)
    }

    /** Rain on the object: it splashes on the top edge and streams run down inside the outline. */
    private fun runOff(canvas: Canvas, dt: Float) {
        if (outlineRegion.isEmpty) return
        if (splashes.size < 60 && Random.nextFloat() < 1f) {
            repeat(if (eco) 1 else 3) { onTop()?.let { splashes.add(P(it[0], it[1], 1f, r(2f, 5f) * dp)) } }
        }
        if (runners.size < 26 * amount && Random.nextFloat() < dt * 14) {
            onTop()?.let { runners.add(P(it[0], it[1] + 2 * dp, r(1.6f, 3.4f) * dp, 0f, v = r(25f, 70f) * dp)) }
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val s = splashes.iterator()
        while (s.hasNext()) {
            val p = s.next()
            p.z -= dt * 5
            if (p.z <= 0) {
                s.remove()
                continue
            }
            val out = p.phase * (2 - p.z)
            paint.strokeWidth = dp
            paint.color = white(p.z * 0.8f, 0xE1EFFF)
            canvas.drawArc(p.x - out, p.y - out * 0.6f, p.x + out, p.y + out * 0.6f, 190f, 160f, false, paint)
        }
        val it = runners.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.v += 45 * dp * dt
            p.y += p.v * dt
            p.x += sin(p.y / dp * 0.08f + p.z) * 9 * dp * dt
            if (!outlineRegion.contains(p.x.toInt(), p.y.toInt())) {
                it.remove()
                continue
            }
            paint.strokeWidth = p.z * 0.7f
            paint.color = white(0.22f, 0xD7E8FF)
            canvas.drawLine(p.x, p.y - min(26 * dp, p.v * 0.35f), p.x, p.y, paint)
            glass(canvas, p)
            paint.style = Paint.Style.STROKE
        }
    }

    /** The sun on the picture: bright rims twinkle, and on the object a band of light slides across now and then. */
    private fun catchLight(canvas: Canvas) {
        val pic = picture ?: return
        val g = pic.glints
        for (i in g.indices step 2) {
            val pulse = sin(t * 1.7f + i * 2.3f)
            if (pulse <= 0.15f) continue
            val at = floatArrayOf(g[i] * pic.bitmap.width, g[i + 1] * pic.bitmap.height)
            place.mapPoints(at)
            val size = (5 + 9 * pulse) * dp
            stamp(canvas, soft, at[0], at[1], size * 0.6f, size * 0.6f, pulse)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp
            paint.color = white(pulse * 0.85f, 0xFFF4D6)
            canvas.drawLine(at[0] - size, at[1], at[0] + size, at[1], paint)
            canvas.drawLine(at[0], at[1] - size, at[0], at[1] + size, paint)
        }
        if (outlineRegion.isEmpty) return
        val span = objectBounds.width() + objectBounds.height()
        val x = objectBounds.right + objectBounds.height() - (t % 5f) / 5f * (span * 1.6f)
        val wide = objectBounds.width() * 0.22f
        canvas.save()
        canvas.clipPath(outlinePath)
        // Slanted as the sun's rays fall, from the upper right.
        canvas.skew(-0.5f, 0f)
        val shift = x + 0.5f * objectBounds.centerY()
        paint.style = Paint.Style.FILL
        paint.alpha = 255
        paint.shader =
            LinearGradient(shift - wide, 0f, shift + wide, 0f, intArrayOf(0x00FFF0C8, 0x55FFF0C8, 0x00FFF0C8), null, Shader.TileMode.CLAMP)
        canvas.drawRect(shift - wide, objectBounds.top.toFloat(), shift + wide, objectBounds.bottom.toFloat(), paint)
        paint.shader = null
        canvas.restore()
    }

    /** Snow lies on the object's top edge, building up while it shows. */
    private fun settleSnow(canvas: Canvas) {
        val pic = picture ?: return
        val top = pic.top ?: return
        val depth = min(1f, (SystemClock.uptimeMillis() - started) / 9000f) * 5 * dp
        val at = FloatArray(2)
        for (i in top.indices) {
            if (top[i].isNaN()) continue
            at[0] = (i + 0.5f) / top.size * pic.bitmap.width
            at[1] = top[i] * pic.bitmap.height
            place.mapPoints(at)
            stamp(canvas, soft, at[0], at[1], depth * 1.6f, depth * (0.8f + 0.3f * sin(i * 1.9f)), 0.95f)
        }
    }

    private fun snow(canvas: Canvas, dt: Float) {
        for (p in snow) {
            p.y += (16 + 60 * p.z) * dp * dt
            p.x += sin(t * 0.8f + p.phase) * 18 * p.z * dp * dt
            p.x += slant * gust * strength * 260 * (0.3f + p.z) * dp * dt
            p.x += push * (0.3f + p.z) * dt
            wrap(p, 16 * dp)
            if (p.y > height + 16 * dp) {
                p.y = -16 * dp
                p.x = r(0f, width.toFloat())
            }
            // Far ones are soft dots, near ones turning crystals.
            if (p.z < 0.55f) {
                val size = (1.5f + 4 * p.z) * dp
                stamp(canvas, soft, p.x, p.y, size, size, 0.45f + p.z)
            } else {
                val bitmap = flakes.getOrNull(p.kind) ?: continue
                val scale = 0.25f + 0.75f * p.z * p.z
                matrix.reset()
                matrix.postTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
                matrix.postScale(scale, scale)
                matrix.postRotate((t * 30 * (if (p.kind % 2 == 0) 1 else -1) + p.phase * 57) % 360)
                matrix.postTranslate(p.x, p.y)
                paint.alpha = (255 * (0.5f + 0.5f * p.z)).toInt()
                canvas.drawBitmap(bitmap, matrix, paint)
            }
        }
    }

    private fun sun(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val x = w * 0.83f
        val y = h * 0.09f
        val unit = min(w, h)
        val strength = (0.55f + 0.3f * amount).coerceAtMost(1f)
        rays.forEachIndexed { i, bitmap ->
            val size = unit * (1.15f + 0.05f * sin(t * 0.7f + i * 2))
            canvas.save()
            canvas.rotate(t * (if (i == 0) 2.2f else -1.4f), x, y)
            stamp(canvas, bitmap, x, y, size, size, strength * (0.8f + 0.2f * sin(t * 1.3f + i * 3)))
            canvas.restore()
        }
        val core = unit * 0.5f * (1 + 0.025f * sin(t * 1.6f))
        stamp(canvas, glow, x, y, core, core, 1f)
        // The lens flare: coloured spots on the line from the sun through the middle of the screen.
        val cx = w / 2 + sin(t * 0.25f) * 14 * dp
        val cy = h * 0.42f
        val spots = floatArrayOf(0.55f, 14f, 1f, 24f, 1.35f, 9f, 1.8f, 46f)
        for (i in spots.indices step 2) {
            val px = x + (cx - x) * spots[i]
            val py = y + (cy - y) * spots[i]
            val size = spots[i + 1] * dp
            val rgb = if (i % 4 == 0) 0xFFD296 else 0x96D2FF
            fill(white(0.07f + 0.03f * sin(t + i), rgb))
            canvas.drawCircle(px, py, size, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp
            paint.color = white(0.14f, rgb)
            canvas.drawCircle(px, py, size, paint)
        }
    }

    private fun clouds(canvas: Canvas, dt: Float) {
        val wide = min(width, height) * 0.5f
        for (p in puffs) {
            val rx = wide * p.z
            drift(p, rx, dt)
            stamp(canvas, cloud, p.x, p.y + height * 0.03f, rx, rx / 2, if (mode == Mode.CINEMATIC) 0.55f else 0.42f)
        }
    }

    private fun fog(canvas: Canvas, dt: Float) {
        for (p in fog) {
            val rx = width * p.z
            drift(p, rx, dt)
            val thick = if (Fx.FOG in fx && mode != Mode.MINIMAL) 0.3f else 0.14f
            stamp(canvas, soft, p.x, p.y, rx, rx * 0.45f, thick)
        }
    }

    private fun night(canvas: Canvas) {
        for (p in stars) {
            fill(white(0.3f + 0.6f * abs(sin(t * 0.7f * p.z + p.phase))))
            canvas.drawCircle(p.x, p.y, p.z * dp * 0.9f, paint)
        }
        val x = width * 0.8f
        val y = height * 0.11f
        stamp(canvas, soft, x, y, 80 * dp, 80 * dp, 0.55f)
        fill(0xFFEEF2FF.toInt())
        canvas.drawCircle(x, y, 22 * dp, paint)
        fill(0x5996A5C8)
        canvas.drawCircle(x - 7 * dp, y - 4 * dp, 5.5f * dp, paint)
        canvas.drawCircle(x + 6 * dp, y + 7 * dp, 3.5f * dp, paint)
        canvas.drawCircle(x + 4 * dp, y - 9 * dp, 3 * dp, paint)
        // A shooting star every few seconds.
        val s = (t % 6) / 0.7f
        if (s < 1) {
            val mx = width * (0.1f + s * 0.5f)
            val my = height * (0.08f + s * 0.18f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.6f * dp
            paint.color = white(1 - s)
            canvas.drawLine(mx - 50 * dp, my - 18 * dp, mx, my, paint)
        }
    }
}
