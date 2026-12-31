package com.marwin.littlecatkeyboard.core

/** The only drawing surface the cat and keys know about: Android Canvas on the phone, Java2D in the preview tool. Colours are ARGB; 0 = none. */
interface Painter {
    fun save()
    fun restore()
    fun translate(x: Float, y: Float)
    fun scale(sx: Float, sy: Float)
    fun rotate(deg: Float)
    fun clip(p: PathData)
    fun path(p: PathData, fill: Int, stroke: Int = 0, width: Float = 0f)
    fun roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float, fill: Int, stroke: Int = 0, width: Float = 0f)
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, fill: Int, stroke: Int = 0, width: Float = 0f)
    fun text(s: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean = false)
}

/** M/L/Q/C/Z only, which is all the original LittleCat artwork uses. */
class PathData {
    class Seg(val op: Char, val v: FloatArray)
    val segs = ArrayList<Seg>(8)
    fun m(x: Float, y: Float) = add('M', x, y)
    fun l(x: Float, y: Float) = add('L', x, y)
    fun q(a: Float, b: Float, x: Float, y: Float) = add('Q', a, b, x, y)
    fun c(a: Float, b: Float, d: Float, e: Float, x: Float, y: Float) = add('C', a, b, d, e, x, y)
    fun z() = add('Z')
    fun clear() = segs.clear()
    private fun add(op: Char, vararg v: Float): PathData { segs.add(Seg(op, v)); return this }

    companion object {
        private val TOKEN = Regex("[MLQCZ]|-?(?:\\d+\\.?\\d*|\\.\\d+)")
        fun parse(d: String): PathData {
            val out = PathData()
            var op = ' '
            val nums = ArrayList<Float>()
            for (t in TOKEN.findAll(d).map { it.value }) {
                if (t.length == 1 && t[0] in "MLQCZ") {
                    op = t[0]; nums.clear()
                    if (op == 'Z') out.z()
                    continue
                }
                nums.add(t.toFloat())
                val need = when (op) { 'M', 'L' -> 2; 'Q' -> 4; 'C' -> 6; else -> error("bad path: $d") }
                if (nums.size == need) {
                    out.segs.add(Seg(op, nums.toFloatArray())); nums.clear()
                    if (op == 'M') op = 'L'
                }
            }
            return out
        }
    }
}

object Colors {
    fun parse(s: String): Int = when {
        s.startsWith("#") -> {
            var h = s.substring(1)
            if (h.length == 3) h = h.map { "$it$it" }.joinToString("")
            (0xFF000000 or h.toLong(16)).toInt()
        }
        s.startsWith("rgba(") -> s.removePrefix("rgba(").removeSuffix(")").split(",").map { it.trim().toFloat() }
            .let { argb((it[3] * 255).toInt(), it[0].toInt(), it[1].toInt(), it[2].toInt()) }
        else -> 0
    }
    fun isHex(s: String) = Regex("#[0-9a-fA-F]{6}").matches(s)
    fun hex(c: Int) = "#%06x".format(c and 0xFFFFFF)
    fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
    fun alpha(c: Int, a: Float) = (c and 0xFFFFFF) or ((((c ushr 24) * a).toInt().coerceIn(0, 255)) shl 24)
    fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) + ((((b shr s) and 255) - ((a shr s) and 255)) * t)).toInt()
        return argb(255, ch(16), ch(8), ch(0))
    }
    /** amt < 0 darkens, > 0 lightens: same rule as the desktop colors.ts. */
    fun shade(c: Int, amt: Float) = mix(c, if (amt < 0) -0x1000000 else -1, kotlin.math.abs(amt))
    fun luma(c: Int) = (0.2126f * ((c shr 16) and 255) + 0.7152f * ((c shr 8) and 255) + 0.0722f * (c and 255)) / 255f
}
