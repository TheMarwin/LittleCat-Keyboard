package com.marwin.littlecatkeyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.graphics.Rect
import android.os.Vibrator
import com.marwin.littlecatkeyboard.Store
import com.marwin.littlecatkeyboard.core.*
import kotlin.math.hypot

/** The whole keyboard: static keys underneath, the animated cat and popups in a touch-transparent layer above. */
@SuppressLint("ViewConstructor")
class KeyboardView(context: Context, private val store: Store, private val actions: Actions) : FrameLayout(context) {
    interface Actions {
        fun key(key: Key)
        fun text(s: String)
        fun strip(index: Int)
        fun gesture(path: List<FloatArray>, keys: Map<Char, FloatArray>, keyWidth: Float)
        fun emoji(s: String)
        fun settings()
        fun cursor(direction: Int)
    }

    private val d = resources.displayMetrics.density
    val rig = CatRig { context.assets.open("cat/$it.svg").bufferedReader().use { r -> r.readText() } }

    var page = Page.EN
        set(v) { field = v; relayout() }
    var shift = 0
        set(v) { if (field != v) { field = v; base.invalidate() } }
    var strip: List<String> = emptyList()
        set(v) { field = v; base.invalidate() }
    var privateField = false

    private var keys: List<Key> = emptyList()
    private var catH = 0f
    private var stripH = 44 * d
    private var rowH = 52 * d
    private var theme = store.theme
    private var showCat = true
    private var transparent = true
    private var dip = 0f
    private var headPx = 0f

    private class Press(var key: Key, val x0: Float, val y0: Float, val inStrip: Boolean) {
        var done = false
        var cursorX = x0
        var sliding = false
        var path: ArrayList<FloatArray>? = null
        var alts: List<String>? = null
        var alt = 0
        var repeat: Runnable? = null
        var long: Runnable? = null
    }
    private val presses = LinkedHashMap<Int, Press>()
    private val handler = Handler(Looper.getMainLooper())

    private val base = object : View(context) {
        private val painter = AndroidPainter(context.assets)
        override fun onDraw(canvas: Canvas) {
            painter.canvas = canvas
            if (!transparent) painter.roundRect(0f, 0f, width.toFloat(), catH, 0f, theme.sky)
            val look = Renderer.Look(theme, if (store.int("shape", 1) == 0) 3 * d else if (store.int("shape", 1) == 1) 9 * d else 22 * d,
                store.int("spacing", 3) * d, store.int("textSize", 21) * d, store.bool("borders", true))
            Renderer.draw(painter, look, keys, presses.values.filter { !it.inStrip && !it.done }.map { it.key }, shift,
                width.toFloat(), catH, height.toFloat(), strip, stripH, stripRange())
        }
    }

    private val overlay = object : View(context) {
        private val painter = AndroidPainter(context.assets)
        private var last = 0L
        override fun onDraw(canvas: Canvas) {
            painter.canvas = canvas
            if (showCat) {
                val now = System.nanoTime()
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
                rig.tick(dt); rig.draw(painter)
            }
            popups(painter)
        }

        private var downX = 0f
        private var dragging = false

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            // only the cat takes touches here; everything else falls through to the keys
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!showCat || !rig.hit(e.x, e.y)) return false
                    downX = e.x; dragging = false
                }
                MotionEvent.ACTION_MOVE -> if (dragging || kotlin.math.abs(e.x - downX) > 12 * d) {
                    dragging = true
                    rig.posX = (e.x / width).coerceIn(0f, 1f); rig.layout(width.toFloat(), catH, headPx); wake()
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) { store.put("catPos", (rig.posX * 100).toInt()); relayout() }
                    else { rig.pet(); onPet?.invoke(); wake() }
                }
            }
            return true
        }
    }
    var onPet: (() -> Unit)? = null

    private val emojiPanel = EmojiPanel(context, store, { emoji, x, y ->
        feedback(KeyKind.LETTER)
        if (showCat) rig.press(x, y + catH, KeyKind.LETTER)
        actions.emoji(emoji); wake()
    }, { code ->
        feedback(if (code == Code.BACKSPACE) KeyKind.BACKSPACE else KeyKind.SPACE)
        actions.key(Key(code, ""))
    })

    private val frame = object : Runnable {
        override fun run() {
            if (!showCat || !rig.animate) return
            overlay.invalidate()
            // full rate only while something is moving fast
            val delay = if (rig.busy() || presses.isNotEmpty()) 16L else if (rig.companion.activity == Activity.SLEEP) 100L else 50L
            handler.postDelayed(this, delay)
        }
    }

    init {
        addView(base); addView(emojiPanel); addView(overlay)
        base.setOnTouchListener { _, e -> touch(e); true }
    }

    fun wake() { handler.removeCallbacks(frame); handler.post(frame) }
    fun sleep() { handler.removeCallbacksAndMessages(null); presses.clear() }

    private fun cancelPresses() {
        for (p in presses.values) { p.long?.let(handler::removeCallbacks); p.repeat?.let(handler::removeCallbacks) }
        presses.clear()
    }

    /** Re-reads every setting. */
    fun configure() {
        theme = store.theme
        transparent = store.bool("transparent", true)
        rig.mini = store.str("catStyle", "classic") == "mini"
        rig.posX = store.int("catPos", if (rig.mini) 85 else 50) / 100f
        val coat = store.coat
        rig.coat = if (transparent && coat.dark && store.bool("halo", true)) coat.copy(edge = Colors.parse("#8d86a8")) else coat
        rig.outfit = store.outfit
        rig.animate = store.bool("animate", true) && !lowMemory()
        rig.armAlpha = store.int("armAlpha", 100) / 100f
        rig.companion.personality = store.personality
        rig.companion.frequency = store.int("frequency", 2)
        rig.companion.sleepAfter = store.int("sleepAfter", 45).toFloat()
        showCat = store.bool("showCat", true)
        emojiPanel.style(theme)
        relayout()
    }

    private fun lowMemory(): Boolean {
        val info = android.app.ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(info)
        return info.lowMemory
    }

    /** y where the opaque keyboard starts; above it the app behind stays visible */
    fun keyboardTop() = catH.toInt()

    /** the part above the keyboard that should still receive touches */
    fun catRect(): Rect? {
        if (!showCat || catH <= 0) return null
        val half = headPx * if (rig.mini) 0.48f else 0.34f
        return Rect((rig.centre() - half).toInt(), 0, (rig.centre() + half).toInt(), catH.toInt())
    }

    private fun stripRange(): Pair<Float, Float> {
        if (!showCat || !rig.mini || dip <= 0) return 0f to width.toFloat()
        val (from, to) = rig.headSpan()
        return Renderer.stripRange(width.toFloat(), from, to)
    }

    private fun relayout() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val land = if (landscape) 0.65f else 1f
        rowH = store.int("keyHeight", 52) * d * if (landscape) 0.75f else 1f
        stripH = (if (landscape) 34 else 44) * d
        val size = store.int("catScale", 100) / 100f * d * land
        dip = 0f
        if (!showCat) { catH = 0f; headPx = 0f }
        else if (rig.mini) {
            headPx = 50 * size
            // near an edge the head may hang over the strip; in the middle it sits fully above it
            if (rig.posX < 0.28f || rig.posX > 0.72f) dip = headPx * 0.45f
            catH = headPx - dip
        } else { headPx = 100 * size; catH = headPx }
        rig.dip = dip
        emojiPanel.visibility = if (page == Page.EMOJI) VISIBLE else GONE
        (emojiPanel.layoutParams as? LayoutParams)?.let { it.topMargin = catH.toInt(); emojiPanel.layoutParams = it }
        requestLayout()
        if (width > 0) { if (headPx > 0) rig.layout(width.toFloat(), catH, headPx); place(width) }
        base.invalidate(); overlay.invalidate()
    }

    private fun rowsNow() = Layouts.rows(page, store.bool("numberRow", false), store.str("layoutEn", "qwerty"), store.str("layoutFa", "standard"))

    private fun place(w: Int) {
        val rows = rowsNow()
        Layouts.place(rows, w.toFloat(), catH + stripH, rowH * baseRows() / rows.size)
        keys = rows.flatten()
        cancelPresses()
    }

    /** every page is as tall as the letter page, so the app behind never jumps */
    private fun baseRows() = if (store.bool("numberRow", false)) 5 else 4

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val h = (catH + stripH + rowH * baseRows()).toInt()
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (headPx > 0) rig.layout(w.toFloat(), catH, headPx)
        place(w)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (changed && headPx > 0) rig.layout(width.toFloat(), catH, headPx)
    }

    private fun down(id: Int, x: Float, y: Float) {
        // rolling fingers: an earlier letter is typed before the next one
        for (p in presses.values) if (!p.done && !p.inStrip && p.alts == null && p.path == null && p.key.code == Code.TEXT) commit(p)
        if (y < catH) return
        if (y < catH + stripH) { presses[id] = Press(Key(Code.TEXT, ""), x, y, true); return }
        val key = Layouts.nearest(keys, x, y) ?: return
        val p = Press(key, x, y, false)
        presses[id] = p
        feedback(key.kind)
        if (showCat) rig.press(key.cx, key.cy, key.kind)
        when {
            key.code == Code.BACKSPACE -> {
                actions.key(key)
                var wait = 380L
                p.repeat = object : Runnable { override fun run() { actions.key(key); wait = 55L; handler.postDelayed(this, wait) } }
                handler.postDelayed(p.repeat!!, wait)
            }
            key.code == Code.SHIFT -> { actions.key(key); p.done = true }
            key.label == "," || key.label == "،" -> {
                // long press on the comma opens settings, as on Gboard
                p.long = Runnable { p.done = true; actions.settings() }
                handler.postDelayed(p.long!!, store.int("longPress", 320) + 150L)
            }
            key.alts.isNotEmpty() -> {
                p.long = Runnable { p.alts = key.alts; p.alt = 0; feedback(key.kind); overlay.invalidate() }
                handler.postDelayed(p.long!!, store.int("longPress", 320).toLong())
            }
        }
        base.invalidate(); overlay.invalidate(); wake()
    }

    private fun move(id: Int, x: Float, y: Float) {
        val p = presses[id] ?: return
        if (p.done || p.inStrip) return
        if (p.key.code == Code.SPACE) {
            // slide on the space bar to move the cursor
            val step = 12 * d
            if (!p.sliding && kotlin.math.abs(x - p.x0) > 28 * d) { p.sliding = true; p.cursorX = x }
            if (p.sliding) while (kotlin.math.abs(x - p.cursorX) >= step) {
                val dir = if (x > p.cursorX) 1 else -1
                actions.cursor(dir); p.cursorX += dir * step
            }
            return
        }
        val alts = p.alts
        if (alts != null) {
            val (left, w) = popupBounds(p.key, alts.size)
            p.alt = ((x - left) / w).toInt().coerceIn(0, alts.size - 1)
            overlay.invalidate(); return
        }
        var path = p.path
        if (path == null && store.bool("gesture", true) && !privateField && (page == Page.EN || page == Page.FA) &&
            presses.size == 1 && p.key.code == Code.TEXT && p.key.label.length == 1 && hypot(x - p.x0, y - p.y0) > p.key.w * 0.9f) {
            p.long?.let(handler::removeCallbacks)
            path = arrayListOf(floatArrayOf(p.x0, p.y0)); p.path = path
        }
        if (path != null) {
            val last = path.last()
            if (hypot(x - last[0], y - last[1]) > 6 * d) {
                path.add(floatArrayOf(x, y)); if (showCat) rig.follow(x, y); overlay.invalidate()
            }
        }
    }

    private fun up(id: Int, x: Float) {
        val p = presses.remove(id) ?: return
        p.long?.let(handler::removeCallbacks); p.repeat?.let(handler::removeCallbacks)
        if (p.inStrip) {
            val (from, to) = stripRange()
            if (strip.isNotEmpty() && x >= from && x <= to) actions.strip(((x - from) / (to - from) * strip.size).toInt().coerceIn(0, strip.size - 1))
        } else if (!p.done && !p.sliding) {
            val path = p.path; val alts = p.alts
            when {
                alts != null -> actions.text(alts[p.alt])
                path != null -> {
                    val letters = keys.filter { it.code == Code.TEXT && it.label.length == 1 }
                    actions.gesture(path, letters.associate { it.label[0] to floatArrayOf(it.cx, it.cy) }, letters.firstOrNull()?.w ?: 1f)
                }
                p.key.code != Code.BACKSPACE -> actions.key(p.key)
            }
        }
        base.invalidate(); overlay.invalidate()
    }

    private fun commit(p: Press) { p.long?.let(handler::removeCallbacks); p.done = true; actions.key(p.key) }

    private fun touch(e: MotionEvent) {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> down(e.getPointerId(i), e.getX(i), e.getY(i))
            MotionEvent.ACTION_MOVE -> for (j in 0 until e.pointerCount) move(e.getPointerId(j), e.getX(j), e.getY(j))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> up(e.getPointerId(i), e.getX(i))
            MotionEvent.ACTION_CANCEL -> { cancelPresses(); base.invalidate(); overlay.invalidate() }
        }
    }

    var sound: ((KeyKind) -> Unit)? = null
    @Suppress("DEPRECATION")
    private fun feedback(kind: KeyKind) {
        if (store.bool("vibrate", true)) {
            val ms = store.int("vibrationMs", 0)
            if (ms == 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            else (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).vibrate(ms.toLong())
        }
        sound?.invoke(kind)
    }

    private fun popupBounds(k: Key, n: Int): Pair<Float, Float> {
        val w = minOf(maxOf(k.w, 40 * d), width.toFloat() / n)
        return (k.cx - w * n / 2).coerceIn(0f, maxOf(0f, width - w * n)) to w
    }

    private fun popups(p: Painter) {
        if (showCat && store.bool("pawPrints", true)) for (press in presses.values) {
            val k = press.key
            if (!press.inStrip && !press.done && press.path == null) Icons.draw(p, "paw", k.cx, k.cy - k.h * 0.28f, k.h * 0.3f, Colors.alpha(theme.accent, 0.95f))
        }
        for (press in presses.values) {
            press.path?.let { path ->
                val line = PathData().m(path[0][0], path[0][1])
                for (i in maxOf(1, path.size - 40) until path.size) line.l(path[i][0], path[i][1])
                p.path(line, 0, Colors.alpha(theme.accent, 0.6f), 6 * d)
            }
            val k = press.key
            if (press.inStrip || press.done || press.path != null || k.code != Code.TEXT || privateField) continue
            val list = press.alts ?: if (store.bool("preview", true)) listOf(if (shift > 0) k.label.uppercase() else k.label) else continue
            val (left, w) = popupBounds(k, list.size)
            val top = maxOf(0f, k.y - k.h * 1.05f)
            p.roundRect(left, top, left + w * list.size, top + k.h, 10 * d, theme.key, theme.accent, 2 * d)
            list.forEachIndexed { i, s ->
                if (press.alts != null && i == press.alt) p.roundRect(left + w * i + 3, top + 3, left + w * (i + 1) - 3, top + k.h - 3, 8 * d, Colors.alpha(theme.accent, 0.45f))
                p.text(s, left + w * i + w / 2, top + k.h / 2, 26 * d, theme.text)
            }
        }
    }
}
