package com.marwin.littlecatkeyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.marwin.littlecatkeyboard.Store
import com.marwin.littlecatkeyboard.core.Code
import com.marwin.littlecatkeyboard.core.Theme

/** Every Unicode emoji the phone's font can draw, by category, with recents and skin tones on long press. */
@SuppressLint("ViewConstructor")
class EmojiPanel(context: Context, private val store: Store, private val pick: (String, Float, Float) -> Unit, private val key: (Code) -> Unit) : LinearLayout(context) {
    private class Emoji(val text: String, val tones: Boolean)

    private val d = resources.displayMetrics.density
    private val groups: List<List<Emoji>> by lazy {
        val glyph = Paint()
        val out = List(9) { ArrayList<Emoji>() }
        context.assets.open("emoji.txt").bufferedReader().useLines { lines ->
            for (line in lines) {
                val p = line.split('\t')
                if (p.size == 3 && glyph.hasGlyph(p[1])) out[p[0].toInt()].add(Emoji(p[1], p[2] == "1"))
            }
        }
        out
    }
    private val icons = listOf("🕘", "😀", "👋", "🐱", "🍔", "🚗", "⚽", "💡", "❤️", "🏁")
    private var group = 1
    private var shown: List<Emoji> = emptyList()
    private var theme = store.theme

    private val tabs = LinearLayout(context)
    private val grid = GridView(context)
    private val bottom = LinearLayout(context)

    private val adapter = object : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(i: Int) = shown[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val v = old as? TextView ?: TextView(context).apply {
                gravity = Gravity.CENTER; textSize = 28f; setTextColor(-0x1000000)
                layoutParams = AbsListView.LayoutParams(-1, (46 * d).toInt())
            }
            v.text = shown[i].text
            return v
        }
    }

    init {
        orientation = VERTICAL
        layoutDirection = LAYOUT_DIRECTION_LTR
        layoutParams = FrameLayout.LayoutParams(-1, -1)
        visibility = GONE
        grid.numColumns = 8
        grid.adapter = adapter
        grid.setOnItemClickListener { _, v, i, _ -> pick(shown[i].text, v.x + v.width / 2, grid.top + v.y + v.height / 2) }
        grid.setOnItemLongClickListener { _, _, i, _ -> if (shown[i].tones) { showTones(shown[i].text); true } else false }
        addView(tabs, LayoutParams(-1, (42 * d).toInt()))
        addView(grid, LayoutParams(-1, 0, 1f))
        addView(bottom, LayoutParams(-1, (46 * d).toInt()))
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (changedView === this && visibility == VISIBLE) select(if (store.recentEmoji().isEmpty()) 1 else 0)
    }

    fun style(t: Theme) { theme = t; setBackgroundColor(t.bg); buildTabs(); buildBottom() }

    private fun cell(label: String, size: Float, onClick: () -> Unit) = TextView(context).apply {
        text = label; textSize = size; gravity = Gravity.CENTER; setTextColor(theme.text)
        setOnClickListener { onClick() }
    }

    private fun buildTabs() {
        tabs.removeAllViews()
        tabs.setBackgroundColor(theme.special)
        icons.forEachIndexed { i, icon ->
            val v = cell(icon, 20f) { select(i) }
            if (i == group) v.setBackgroundColor(theme.key)
            tabs.addView(v, LayoutParams(0, -1, 1f))
        }
    }

    private fun select(i: Int) {
        group = i
        shown = if (i == 0) store.recentEmoji().map { Emoji(it, false) } else groups[i - 1]
        buildTabs()
        adapter.notifyDataSetChanged()
        grid.setSelection(0)
    }

    private fun showTones(base: String) {
        tabs.removeAllViews()
        val first = base.offsetByCodePoints(0, 1)
        val rest = base.substring(first).removePrefix("\uFE0F")
        val tones = listOf("") + (0x1F3FB..0x1F3FF).map { String(Character.toChars(it)) }
        for (tone in tones) {
            val s = if (tone.isEmpty()) base else base.substring(0, first) + tone + rest
            if (tone.isNotEmpty() && !Paint().hasGlyph(s)) continue
            tabs.addView(cell(s, 26f) { pick(s, width / 2f, 0f); buildTabs() }, LayoutParams(0, -1, 1f))
        }
        tabs.addView(cell("✕", 18f) { buildTabs() }, LayoutParams(0, -1, 1f))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildBottom() {
        bottom.removeAllViews()
        bottom.setBackgroundColor(theme.special)
        bottom.addView(cell("ABC", 16f) { key(Code.ABC) }, LayoutParams(0, -1, 1.5f))
        bottom.addView(cell("␣", 20f) { key(Code.SPACE) }, LayoutParams(0, -1, 4f))
        val back = cell("⌫", 22f) {}
        val handler = Handler(Looper.getMainLooper())
        val repeat = object : Runnable { override fun run() { key(Code.BACKSPACE); handler.postDelayed(this, 60) } }
        back.setOnClickListener(null)
        back.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { key(Code.BACKSPACE); handler.postDelayed(repeat, 380) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(repeat)
            }
            true
        }
        bottom.addView(back, LayoutParams(0, -1, 1.5f))
    }

}
