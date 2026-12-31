package com.marwin.littlecatkeyboard.core

/** Keys and suggestion strip. Strip entries starting with [ICON] are drawn as icons. */
object Renderer {
    const val ICON = '\u0001'
    class Look(val theme: Theme, val radius: Float, val gap: Float, val textSize: Float, val borders: Boolean = true)

    /** x range left for suggestions when the cat's head occupies [from, to] on one side */
    fun stripRange(width: Float, from: Float, to: Float): Pair<Float, Float> = when {
        to <= from -> 0f to width
        from + to > width -> 0f to from
        else -> to to width
    }

    fun draw(p: Painter, look: Look, keys: List<Key>, pressed: Collection<Key>, shift: Int, width: Float, stripTop: Float, height: Float,
             strip: List<String>, stripH: Float, range: Pair<Float, Float> = 0f to width) {
        val t = look.theme
        p.roundRect(0f, stripTop, width, height, 0f, t.bg)
        p.roundRect(0f, stripTop, width, stripTop + stripH, 0f, t.special)
        if (strip.isNotEmpty()) {
            val w = (range.second - range.first) / strip.size
            strip.forEachIndexed { i, s ->
                val cx = range.first + w * i + w / 2
                if (s.firstOrNull() == ICON) Icons.draw(p, s.substring(1), cx, stripTop + stripH / 2, stripH * 0.55f, t.text)
                else p.text(s, cx, stripTop + stripH / 2, look.textSize * 0.8f, t.text)
                if (i > 0) p.roundRect(range.first + w * i, stripTop + stripH * 0.25f, range.first + w * i + 2, stripTop + stripH * 0.75f, 0f, t.border)
            }
        }
        for (k in keys) {
            val down = k in pressed
            val special = k.code != Code.TEXT && k.code != Code.SPACE && k.code != Code.ZWNJ
            var fill = if (special) t.special else t.key
            if (k.code == Code.ENTER || (k.code == Code.SHIFT && shift == 2)) fill = t.accent
            if (down) fill = Colors.mix(fill, t.accent, 0.5f)
            p.roundRect(k.x + look.gap, k.y + look.gap, k.x + k.w - look.gap, k.y + k.h - look.gap, look.radius, fill, if (look.borders) t.border else 0, 1.5f)
            val ink = if (fill == t.accent) (if (Colors.luma(t.accent) > 0.5f) -0x1000000 else -1) else t.text
            val icon = when (k.code) {
                Code.BACKSPACE -> "backspace"; Code.ENTER -> "enter"; Code.EMOJI -> "emoji"; Code.LANG -> "globe"; Code.ZWNJ -> "zwnj"
                Code.SHIFT -> if (shift == 2) "shift_lock" else if (shift == 1) "shift_on" else "shift"
                else -> null
            }
            if (icon != null) { Icons.draw(p, icon, k.cx, k.cy, look.textSize * 1.15f, ink); continue }
            var label = k.label
            if (shift > 0 && k.code == Code.TEXT && label.length == 1) label = label.uppercase()
            val size = look.textSize * if (label.length > 2 || k.code == Code.SPACE) 0.7f else 1f
            p.text(label, k.cx, k.cy, size, ink)
            val alt = k.alts.firstOrNull()
            if (alt != null && k.code == Code.TEXT && k.label != ".") p.text(alt, k.x + k.w - look.gap - look.textSize * 0.32f, k.y + look.gap + look.textSize * 0.34f, look.textSize * 0.45f, Colors.alpha(t.text, 0.55f))
        }
    }
}
