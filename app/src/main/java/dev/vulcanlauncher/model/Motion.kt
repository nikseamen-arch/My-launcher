package dev.vulcanlauncher.model

/** The "effects" setting, read by the animations; set whenever home reads its settings. */
object Motion {
    var level = "full"

    val full
        get() = level == "full"

    val off
        get() = level == "off"

    fun ms(full: Long): Long = motionMs(level, full)
}

/** [full] ms under [level]. "off" is 1 ms, not 0: an animator still ends on a frame, after it was stored. */
fun motionMs(level: String, full: Long): Long =
    when (level) {
        "saver" -> full * 3 / 4
        "off" -> 1
        else -> full
    }
