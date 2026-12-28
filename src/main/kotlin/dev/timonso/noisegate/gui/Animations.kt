package dev.timonso.noisegate.gui

import dev.timonso.noisegate.core.Motion

/** The one place that remembers how far each animation of the screens is. */
internal val animations = Motion()

internal fun Boolean.asTarget(): Float = if (this) 1f else 0f
