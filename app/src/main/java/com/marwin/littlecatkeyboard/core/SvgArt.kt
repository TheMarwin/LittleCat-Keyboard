package com.marwin.littlecatkeyboard.core

/** Draws the SVG fragments lifted from the desktop cat (only the elements and attributes they use). */
class SvgArt(markup: String) {
    class Node(val tag: String, val a: Map<String, String>, val kids: ArrayList<Node> = ArrayList()) {
        var path: PathData? = null
    }
    private val root = Node("g", emptyMap())

    init {
        val stack = arrayListOf(root)
        for (m in TAG.findAll(markup)) {
            val (close, tag, attrs, self) = m.destructured
            if (close == "/") { if (tag == "g" || tag == "clipPath") stack.removeAt(stack.size - 1); continue }
            val n = Node(tag, ATTR.findAll(attrs).associate { it.groupValues[1] to it.groupValues[2] })
            n.a["d"]?.let { n.path = PathData.parse(it) }
            stack.last().kids.add(n)
            if (self != "/" && (tag == "g" || tag == "clipPath")) stack.add(n)
        }
    }

    private class Style(val fill: Int, val stroke: Int, val width: Float)

    fun draw(p: Painter, coat: Coat, shades: (String) -> String = { it }, clips: Map<String, () -> PathData> = emptyMap()) =
        node(p, root, coat, Style(-0x1000000, 0, 1f), shades, clips)

    private fun node(p: Painter, n: Node, coat: Coat, inherit: Style, shades: (String) -> String, clips: Map<String, () -> PathData>) {
        val a = n.a
        if (a["style"]?.contains("display:none") == true || n.tag == "clipPath" || a["id"] == "clothG" || a["id"] == "neckG") return
        var fill = inherit.fill
        var stroke = inherit.stroke
        var width = inherit.width
        for (cls in (a["class"] ?: "").split(' ')) when (cls) {
            "fur" -> fill = coat.fur
            "belly" -> fill = coat.belly
            "pts" -> fill = coat.points
            "ear-in" -> fill = coat.earInner
            "nose" -> fill = coat.nose
            "outline" -> { stroke = coat.outline; width = 1.8f }
            "outline-s" -> stroke = coat.outline
            "pts-s" -> { stroke = coat.points; fill = 0 }
            "tip-s" -> { stroke = 0; fill = 0 }
            "whisk" -> stroke = coat.whisker
            "eye-s" -> { fill = 0; stroke = coat.eye; width = 4.6f }
            "rim" -> { fill = 0; stroke = Colors.alpha(-1, coat.rim); width = 1.8f }
        }
        fun paint(v: String) = if (v == "var(--whisker)") coat.whisker else Colors.parse(shades(v))
        a["fill"]?.let { fill = paint(it) }
        a["stroke"]?.let { stroke = paint(it) }
        a["stroke-width"]?.let { width = it.toFloat() }
        a["fill-opacity"]?.let { fill = Colors.alpha(fill, it.toFloat()) }
        a["stroke-opacity"]?.let { stroke = Colors.alpha(stroke, it.toFloat()) }
        fun f(k: String) = a[k]?.toFloat() ?: 0f
        p.save()
        a["transform"]?.let { t ->
            for (m in TRANSFORM.findAll(t)) {
                val v = m.groupValues[2].split(' ', ',').filter { it.isNotBlank() }.map { it.toFloat() }
                when (m.groupValues[1]) {
                    "translate" -> p.translate(v[0], v.getOrElse(1) { 0f })
                    "scale" -> p.scale(v[0], v.getOrElse(1) { v[0] })
                    "rotate" -> p.rotate(v[0])
                }
            }
        }
        a["clip-path"]?.let { ref -> clips[ref.substringAfter('#').substringBefore(')')]?.let { p.clip(it()) } }
        when (n.tag) {
            "path" -> n.path?.let { p.path(it, fill, stroke, width) } // the lying tail has no static shape
            "circle" -> p.oval(f("cx"), f("cy"), f("r"), f("r"), fill, stroke, width)
            "ellipse" -> {
                var c = fill
                val id = a["id"] ?: ""
                val patch = if (id == "patchA" || id == "patchH1" || id == "lieP1") coat.patches?.first else if (id.startsWith("patch") || id == "lieP2") coat.patches?.second else null
                if (id.startsWith("patch") || id.startsWith("lieP")) c = patch ?: 0
                p.oval(f("cx"), f("cy"), f("rx"), f("ry"), c, stroke, width)
            }
            "rect" -> p.roundRect(f("x"), f("y"), f("x") + f("width"), f("y") + f("height"), f("rx"), fill, stroke, width)
        }
        for (k in n.kids) node(p, k, coat, Style(fill, stroke, width), shades, clips)
        p.restore()
    }

    companion object {
        private val TAG = Regex("<(/?)([a-zA-Z]+)((?:\\s+[\\w-]+=\"[^\"]*\")*)\\s*(/?)>")
        private val ATTR = Regex("([\\w-]+)=\"([^\"]*)\"")
        private val TRANSFORM = Regex("(translate|scale|rotate)\\(([^)]*)\\)")
    }
}
