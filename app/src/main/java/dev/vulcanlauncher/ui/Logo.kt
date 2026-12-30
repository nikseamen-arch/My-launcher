package dev.vulcanlauncher.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** The logo's lime, for the light it gives off. */
const val LOGO_LIME = 0xFFA3DC4D.toInt()

/**
 * My Launcher's mark, an M of four panels like an opening foldable, in the 108-unit space of ic_launcher_foreground.xml
 * and centred on 54, 54. The left half is always lime; the right half takes [right], to read on any ground.
 */
class LogoMark(right: Int) {
    private val panels =
        listOf(
            panel(0xFF75B52E.toInt(), 42.72f, 31.44f, 54f, 46.48f, 54f, 65.28f, 42.72f, 50.24f),
            panel(right.withAlpha(0xD0), 54f, 46.48f, 65.28f, 31.44f, 65.28f, 50.24f, 54f, 65.28f),
            panel(LOGO_LIME, 31.44f, 37.08f, 42.72f, 31.44f, 42.72f, 70.92f, 31.44f, 76.56f),
            panel(right, 65.28f, 31.44f, 76.56f, 37.08f, 76.56f, 76.56f, 65.28f, 70.92f),
        )

    private fun panel(color: Int, vararg at: Float): Pair<Path, Paint> {
        val path = Path()
        path.moveTo(at[0], at[1])
        for (i in 2 until at.size step 2) path.lineTo(at[i], at[i + 1])
        path.close()
        return path to Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    }

    /** Draws it around [cx], [cy] at [scale] pixels a unit; [open] below 1 folds the panels towards the middle. */
    fun draw(c: Canvas, cx: Float, cy: Float, scale: Float, open: Float = 1f) {
        c.save()
        c.translate(cx, cy)
        c.scale(scale * open, scale)
        c.translate(-54f, -54f)
        for ((path, paint) in panels) c.drawPath(path, paint)
        c.restore()
    }
}
