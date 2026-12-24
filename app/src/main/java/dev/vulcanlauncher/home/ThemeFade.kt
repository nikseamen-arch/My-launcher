package dev.vulcanlauncher.home

import android.view.View
import dev.vulcanlauncher.model.Motion

/** Fades home in the first time it shows after its theme changed, so the new look doesn't jump in. */
class ThemeFade {
    private var seen: String? = null
    private var due = false

    /** Home was built with this [look]. */
    fun built(look: String) {
        due = due || (seen != null && seen != look)
        seen = look
    }

    fun play(root: View) {
        if (!due) return
        due = false
        root.alpha = 0f
        root.animate().alpha(1f).setDuration(Motion.ms(300)).start()
    }
}
