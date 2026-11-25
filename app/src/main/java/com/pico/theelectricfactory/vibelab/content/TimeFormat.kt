package com.pico.theelectricfactory.vibelab.content

import java.util.Locale

/** Milliseconds as `mm:ss`, dropping the fraction of a second. Minutes keep counting past 59. */
internal fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(Locale.US, totalSeconds / 60, totalSeconds % 60)
}
