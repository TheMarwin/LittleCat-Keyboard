package com.marwin.littlecatkeyboard.ime

import android.graphics.*
import com.marwin.littlecatkeyboard.core.PathData
import com.marwin.littlecatkeyboard.core.Painter

/** Reuses its Paint, Path and RectF so animation frames do not allocate them. */
class AndroidPainter(assets: android.content.res.AssetManager) : Painter {
    lateinit var canvas: Canvas
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val regular = Typeface.createFromAsset(assets, "fonts/Vazirmatn-Regular.ttf")
    private val bold = Typeface.createFromAsset(assets, "fonts/Vazirmatn-Bold.ttf")

    override fun save() { canvas.save() }
    override fun restore() { canvas.restore() }
    override fun translate(x: Float, y: Float) = canvas.translate(x, y)
    override fun scale(sx: Float, sy: Float) = canvas.scale(sx, sy)
    override fun rotate(deg: Float) = canvas.rotate(deg)

    private fun build(p: PathData): Path {
        path.rewind()
        for (s in p.segs) {
            val v = s.v
            when (s.op) {
                'M' -> path.moveTo(v[0], v[1]); 'L' -> path.lineTo(v[0], v[1])
                'Q' -> path.quadTo(v[0], v[1], v[2], v[3]); 'C' -> path.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5])
                else -> path.close()
            }
        }
        return path
    }

    private fun fill(c: Int) { paint.style = Paint.Style.FILL; paint.color = c }
    private fun line(c: Int, w: Float) {
        paint.style = Paint.Style.STROKE; paint.color = c; paint.strokeWidth = w
        paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
    }
    private inline fun both(f: Int, s: Int, w: Float, draw: () -> Unit) {
        if (f ushr 24 != 0) { fill(f); draw() }
        if (s ushr 24 != 0 && w > 0) { line(s, w); draw() }
    }

    override fun clip(p: PathData) { canvas.clipPath(build(p)) }
    override fun path(p: PathData, fill: Int, stroke: Int, width: Float) { val b = build(p); both(fill, stroke, width) { canvas.drawPath(b, paint) } }
    override fun roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float, fill: Int, stroke: Int, width: Float) {
        rect.set(l, t, r, b); both(fill, stroke, width) { canvas.drawRoundRect(rect, rad, rad, paint) }
    }
    override fun oval(cx: Float, cy: Float, rx: Float, ry: Float, fill: Int, stroke: Int, width: Float) {
        rect.set(cx - rx, cy - ry, cx + rx, cy + ry); both(fill, stroke, width) { canvas.drawOval(rect, paint) }
    }
    override fun text(s: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean) {
        fill(color); paint.textSize = size; paint.textAlign = Paint.Align.CENTER
        paint.typeface = if (bold) this.bold else regular
        canvas.drawText(s, cx, cy - (paint.ascent() + paint.descent()) / 2, paint)
    }
}
