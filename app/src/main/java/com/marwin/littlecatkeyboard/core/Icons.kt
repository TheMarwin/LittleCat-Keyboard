package com.marwin.littlecatkeyboard.core

import kotlin.math.cos
import kotlin.math.sin

/** Line icons drawn in a 24 x 24 box, so keys look the same on every phone. */
object Icons {
    private fun d(s: String) = PathData.parse(s)
    private val backspace = d("M9 6 L20 6 Q21 6 21 7 L21 17 Q21 18 20 18 L9 18 L3 12 Z")
    private val cross = d("M11.5 9.5 L16.5 14.5 M16.5 9.5 L11.5 14.5")
    private val enter = d("M19 7 L19 13 L6 13 M10 9 L6 13 L10 17")
    private val shift = d("M12 4 L20 12 L16 12 L16 18 L8 18 L8 12 L4 12 Z")
    private val lockBar = d("M8 21 L16 21")
    private val zwnj = d("M12 5 L12 19 M9 5 L15 5 M3 12 L8 12 M6 9.5 L8.5 12 L6 14.5 M21 12 L16 12 M18 9.5 L15.5 12 L18 14.5")
    private val meridian = d("M12 3 C6.5 8 6.5 16 12 21 C17.5 16 17.5 8 12 3 M3.5 12 L20.5 12")
    private val smile = d("M8 14 Q12 18.5 16 14")
    private val board = d("M8 5 L6 5 Q5 5 5 6 L5 20 Q5 21 6 21 L18 21 Q19 21 19 20 L19 6 Q19 5 18 5 L16 5 M9 3.5 L15 3.5 L15 7 L9 7 Z M9 12 L15 12 M9 16 L15 16")
    private val gear = PathData().also { p ->
        for (i in 0 until 32) {
            val a = Math.PI * 2 * i / 32
            val r = if (i % 4 < 2) 9.5 else 7.2
            val x = (12 + r * cos(a)).toFloat(); val y = (12 + r * sin(a)).toFloat()
            if (i == 0) p.m(x, y) else p.l(x, y)
        }
        p.z()
    }

    fun draw(p: Painter, name: String, cx: Float, cy: Float, size: Float, color: Int) {
        p.save(); p.translate(cx - size / 2, cy - size / 2); p.scale(size / 24, size / 24)
        fun line(path: PathData) = p.path(path, 0, color, 1.8f)
        when (name) {
            "backspace" -> { line(backspace); line(cross) }
            "enter" -> line(enter)
            "shift" -> line(shift)
            "shift_on" -> p.path(shift, color, color, 1.8f)
            "shift_lock" -> { p.path(shift, color, color, 1.8f); line(lockBar) }
            "zwnj" -> line(zwnj)
            "globe" -> { p.oval(12f, 12f, 9f, 9f, 0, color, 1.8f); line(meridian) }
            "emoji" -> { p.oval(12f, 12f, 9f, 9f, 0, color, 1.8f); p.oval(9f, 10f, 1.3f, 1.3f, color); p.oval(15f, 10f, 1.3f, 1.3f, color); line(smile) }
            "clipboard" -> line(board)
            "gear" -> { line(gear); p.oval(12f, 12f, 3f, 3f, 0, color, 1.8f) }
            "paw" -> {
                p.oval(12f, 15f, 6f, 5f, color)
                p.oval(5.5f, 9.5f, 2.4f, 3f, color); p.oval(10f, 6f, 2.4f, 3f, color); p.oval(14.5f, 6f, 2.4f, 3f, color); p.oval(18.8f, 9.5f, 2.4f, 3f, color)
            }
        }
        p.restore()
    }
}
