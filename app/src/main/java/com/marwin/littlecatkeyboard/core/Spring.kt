package com.marwin.littlecatkeyboard.core

/** Sub-stepped damped spring, the same integration as the desktop stretch.ts. */
class Spring(var value: Float = 0f, private val stiffness: Float = 420f, private val damping: Float = 30f) {
    var velocity = 0f
    fun step(target: Float, dt: Float): Float {
        val d = dt.coerceIn(0f, 0.1f)
        val n = maxOf(1, kotlin.math.ceil(d / 0.008f).toInt())
        val h = d / n
        repeat(n) {
            velocity += (stiffness * (target - value) - damping * velocity) * h
            value += velocity * h
        }
        return value
    }
    fun reset(v: Float) { value = v; velocity = 0f }
}
