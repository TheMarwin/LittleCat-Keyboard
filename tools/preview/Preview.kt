import com.marwin.littlecatkeyboard.core.*
import java.awt.*
import java.awt.geom.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class AwtPainter(private var g: Graphics2D) : Painter {
    private val stack = ArrayList<Graphics2D>()
    override fun save() { stack.add(g); g = g.create() as Graphics2D }
    override fun restore() { g.dispose(); g = stack.removeAt(stack.size - 1) }
    override fun translate(x: Float, y: Float) = g.translate(x.toDouble(), y.toDouble())
    override fun scale(sx: Float, sy: Float) = g.scale(sx.toDouble(), sy.toDouble())
    override fun rotate(deg: Float) = g.rotate(Math.toRadians(deg.toDouble()))
    private fun shape(p: PathData) = Path2D.Float().also { o ->
        for (s in p.segs) { val v = s.v; when (s.op) { 'M' -> o.moveTo(v[0], v[1]); 'L' -> o.lineTo(v[0], v[1]); 'Q' -> o.quadTo(v[0], v[1], v[2], v[3]); 'C' -> o.curveTo(v[0], v[1], v[2], v[3], v[4], v[5]); else -> o.closePath() } }
    }
    private fun paint(s: Shape, fill: Int, stroke: Int, w: Float) {
        if (fill ushr 24 != 0) { g.color = Color(fill, true); g.fill(s) }
        if (stroke ushr 24 != 0 && w > 0) { g.color = Color(stroke, true); g.stroke = BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); g.draw(s) }
    }
    override fun clip(p: PathData) = g.clip(shape(p))
    override fun path(p: PathData, fill: Int, stroke: Int, width: Float) = paint(shape(p), fill, stroke, width)
    override fun roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float, fill: Int, stroke: Int, width: Float) = paint(RoundRectangle2D.Float(l, t, r - l, b - t, rad * 2, rad * 2), fill, stroke, width)
    override fun oval(cx: Float, cy: Float, rx: Float, ry: Float, fill: Int, stroke: Int, width: Float) = paint(Ellipse2D.Float(cx - rx, cy - ry, rx * 2, ry * 2), fill, stroke, width)
    override fun text(s: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean) {
        val vazir = Font.createFont(Font.TRUETYPE_FONT, File("app/src/main/assets/fonts/Vazirmatn-" + (if (bold) "Bold" else "Regular") + ".ttf"))
        g.font = (if (vazir.canDisplayUpTo(s) == -1) vazir else Font("DejaVu Sans", Font.PLAIN, 1)).deriveFont(size); g.color = Color(color, true)
        val m = g.fontMetrics; g.drawString(s, cx - m.stringWidth(s) / 2f, cy + (m.ascent - m.descent) / 2f)
    }
}

fun main(args: Array<String>) {
    val assets = "app/src/main/assets/cat"
    val out = File(args[0]).apply { mkdirs() }
    fun shot(name: String, page: Page, theme: String, coat: String, outfit: Outfit = Outfit(), mini: Boolean = false, pos: Float = 0.5f, setup: (CatRig, List<Key>) -> Unit) {
        val w = 1080f; val head = if (mini) 150f else 300f; val dip = if (mini && (pos < 0.28f || pos > 0.72f)) head * 0.45f else 0f
        val catH = head - dip; val stripH = 120f; val rowH = 150f; val above = 260f
        val rows = Layouts.rows(page, false); val h = catH + stripH + rowH * 4
        Layouts.place(rows, w, catH + stripH, rowH); val keys = rows.flatten()
        val rig = CatRig { File("$assets/$it.svg").readText() }
        val c = Coat.PRESETS.getValue(coat)
        rig.mini = mini; rig.posX = pos; rig.dip = dip
        rig.coat = if (c.dark) c.copy(edge = Colors.parse("#8d86a8")) else c
        rig.outfit = outfit; rig.layout(w, catH, head); rig.companion.frequency = 0
        setup(rig, keys)
        val img = BufferedImage(w.toInt(), (h + above).toInt(), BufferedImage.TYPE_INT_RGB); val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val p = AwtPainter(g); val t = Theme.by(theme)
        // stand-in for the app behind the keyboard, to show the transparency
        p.roundRect(0f, 0f, w, h + above, 0f, Colors.parse("#e7f0ea"))
        for (i in 0..3) p.roundRect(40f + i % 2 * 360f, 30f + i * 105f, 640f + i % 2 * 360f, 110f + i * 105f, 30f, -1)
        p.translate(0f, above)
        val range = if (dip > 0) rig.headSpan().let { Renderer.stripRange(w, it.first, it.second) } else 0f to w
        val words = if (page == Page.FA) listOf("سلام", "سال", "سلامت") else listOf("hello", "help", "held")
        Renderer.draw(p, Renderer.Look(t, 18f, 6f, 54f), keys, emptyList(), 0, w, catH, h, words, stripH, range)
        rig.draw(p)
        ImageIO.write(img, "png", File(out, "$name.png"))
    }
    fun run(r: CatRig, s: Float) { var t = 0f; while (t < s) { r.tick(0.016f); t += 0.016f } }
    fun typing(r: CatRig, keys: List<Key>, a: String, b: String) {
        for (l in listOf(a, b)) { val k = keys.first { it.label == l }; r.press(k.cx, k.cy, k.kind); run(r, 0.02f) }
        run(r, 0.1f)
    }
    shot("typing", Page.EN, "white", "black", mini = true, pos = 0.85f) { r, k -> typing(r, k, "a", "h") }
    shot("persian", Page.FA, "signature", "black") { r, k -> typing(r, k, "س", "ک") }
    shot("idle", Page.FA, "dark", "black", mini = true, pos = 0.85f) { r, _ -> run(r, 1f) }
    shot("sleep", Page.EN, "cream", "orange", Outfit("beanie", "round", "scarf", "hoodie")) { r, _ -> run(r, 1f) }
}
