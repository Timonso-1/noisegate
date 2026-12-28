package dev.timonso.noisegate.core

import kotlin.math.abs
import kotlin.math.exp

/**
 * Lets values glide to their target instead of jumping there. The values are kept by key,
 * so they survive widgets that are built anew.
 */
class Motion(private val millis: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private class State(var value: Float, var seen: Long)

    private val states = HashMap<String, State>()

    /**
     * The value for this frame, somewhere between the one of the last frame and [target].
     * A value that was not asked for in a while starts at its target.
     */
    fun towards(key: String, target: Float, speed: Float = 45f): Float {
        val now = millis()
        val state = states.getOrPut(key) { State(target, now) }
        val passed = now - state.seen
        state.seen = now
        if (passed > FORGOTTEN) {
            state.value = target
        } else {
            state.value += (target - state.value) * (1f - exp(-passed / speed))
            if (abs(target - state.value) < 0.01f) state.value = target
        }
        return state.value
    }

    private companion object {
        const val FORGOTTEN = 300L
    }
}

/** A colour with alpha between [from] and [to]; [part] goes from 0 to 1. */
fun mixColors(from: Int, to: Int, part: Float): Int {
    var result = 0
    for (shift in 0..24 step 8) {
        val start = from ushr shift and 0xFF
        val end = to ushr shift and 0xFF
        result = result or ((start + (end - start) * part.coerceIn(0f, 1f) + 0.5f).toInt() shl shift)
    }
    return result
}
