package com.marwin.littlecatkeyboard.core

import kotlin.math.*

enum class KeyKind { LETTER, SPACE, BACKSPACE, ENTER, SHIFT, LANGUAGE, OTHER }

/**
 * The LittleCat rig in its original 420 x 440 viewBox, placed above the keyboard.
 * All public coordinates are screen pixels.
 */
class CatRig(private val load: (String) -> String) {
    var coat: Coat = Coat.PRESETS.getValue("black")
    var outfit = Outfit()
    var animate = true
    /** long arms reaching the keys; 1 = opaque */
    var armAlpha = 1f
    val companion = Companion()
    /** reference style: just the head peeking over the strip, with two thin arms */
    var mini = false
    /** 0 = left edge, 1 = right edge */
    var posX = 0.5f

    private val art = HashMap<String, SvgArt>()
    private fun svg(name: String) = art.getOrPut(name) { SvgArt(load(name)) }

    private var width = 1f
    private var floor = 1f
    private var scale = 1f

    private class Paw(val restX: Float) {
        var x = Spring(); var y = Spring()
        var tx = 0f; var ty = 0f; var hold = 0f; var press = 0f
        var reaching = false
    }
    private val paws = arrayOf(Paw(185f), Paw(235f))
    private var lastArm = 1
    private var time = 0f
    private var blink = 3f
    private var earTwitch = 0f
    private var jump = 0f
    private var turn = 0f
    private var lie = 0f
    private var hearts = 0f
    private var walkX = 0f
    private val tmp = PathData()

    /** floor = screen y of the top of the suggestion strip; heightPx = height of the whole cat (classic) or of the head (mini). */
    fun layout(widthPx: Float, floorPx: Float, heightPx: Float) {
        width = widthPx; floor = floorPx
        scale = heightPx / if (mini) 148f else 290f
        for (p in paws) { p.x.reset(sx(p.restX)); p.y.reset(restY()); p.reaching = false; p.hold = 0f }
    }

    /** screen x of the cat's centre line, without the walking offset */
    fun centre(): Float {
        val half = minOf((if (mini) 66f else 100f) * scale, width / 2)
        return (posX * width).coerceIn(half, width - half)
    }
    /** horizontal space the reference head takes out of the suggestion strip */
    fun headSpan(): Pair<Float, Float> = (centre() - 66 * scale) to (centre() + 66 * scale)
    /** in the reference style the head hangs this far below the floor, over the strip */
    var dip = 0f

    private fun sx(vx: Float) = centre() + walkX + (vx - 210) * scale
    private fun sy(vy: Float) = if (mini) floor + dip + (vy - 164) * scale else floor + (vy - 290) * scale
    private fun restY() = if (mini) sy(150f) else floor - 6 * scale

    fun hit(x: Float, y: Float) = abs(x - sx(210f)) < (if (mini) 70f else 90f) * scale && y < sy(if (mini) 164f else 290f) && y > sy(if (mini) 20f else 0f)

    fun pawX(i: Int) = paws[i].x.value
    fun pawY(i: Int) = paws[i].y.value

    fun press(x: Float, y: Float, kind: KeyKind) {
        companion.key()
        if (!animate) return
        val near = if (x < sx(210f)) 0 else 1
        // rapid typing alternates so both paws stay busy
        // the peeking head sits to one side of most keys, so its two arms simply take turns
        val arm = if (mini) 1 - lastArm else if (companion.rapid && near == lastArm && abs(x - sx(210f)) < width * 0.18f) 1 - near else near
        lastArm = arm
        when (kind) {
            KeyKind.SPACE -> { reach(0, x - 30 * scale, y); reach(1, x + 30 * scale, y) }
            KeyKind.BACKSPACE -> { reach(arm, x, y); paws[arm].hold = 0.09f; paws[arm].x.velocity += 500 * scale }
            KeyKind.ENTER -> { reach(arm, x, y); jump = 1f }
            KeyKind.SHIFT -> reach(arm, sx(if (arm == 0) 110f else 310f), sy(120f))
            KeyKind.LANGUAGE -> { turn = 1f; companion.languageChanged(); reach(arm, x, y) }
            else -> reach(arm, x, y)
        }
    }

    /** gesture typing: the nearest paw rides along the finger */
    fun follow(x: Float, y: Float) { if (animate) reach(if (x < sx(210f)) 0 else 1, x, y) }

    fun pet() { companion.pet(); hearts = 1.6f }

    private fun reach(i: Int, x: Float, y: Float) {
        val p = paws[i]
        p.tx = x; p.ty = y; p.hold = 0.16f; p.reaching = true; p.press = 0f
    }

    /** true while something moves quickly enough to deserve full frame rate */
    fun busy() = paws.any { it.reaching || abs(it.y.velocity) > 20 } || jump > 0 || hearts > 0 ||
        companion.activity == Activity.WALK || companion.activity == Activity.YARN || companion.activity == Activity.BUTTERFLY

    fun tick(dt: Float) {
        companion.tick(dt)
        if (!animate) return
        time += dt
        blink -= dt; if (blink < -0.14f) blink = 2f + Math.random().toFloat() * 4
        earTwitch = if (earTwitch > 0) earTwitch - dt else if (Math.random() < dt * 0.15) 0.3f else 0f
        jump = maxOf(0f, jump - dt * 3.2f)
        turn = maxOf(0f, turn - dt * 1.4f)
        hearts = maxOf(0f, hearts - dt)
        val asleep = companion.activity == Activity.SLEEP
        lie += ((if (asleep) 1f else 0f) - lie) * (1 - exp(-6 * dt))
        val room = if (mini) 0f else maxOf(0f, minOf(centre(), width - centre()) - 120 * scale)
        val goal = if (companion.activity == Activity.WALK) sin(companion.activityTime / 6f * 2 * PI).toFloat() * room else 0f
        walkX += (goal - walkX) * (1 - exp(-4 * dt))

        for ((i, p) in paws.withIndex()) {
            var gx = sx(p.restX); var gy = restY()
            if (p.reaching) {
                gx = p.tx; gy = p.ty
                p.hold -= dt
                if (hypot(p.x.value - gx, p.y.value - gy) < 26 * scale) p.press = 1f
                if (p.hold <= 0) p.reaching = false
            } else when (companion.activity) {
                Activity.WALK -> gy -= maxOf(0f, sin(time * 11 + i * PI.toFloat())) * 26 * scale
                Activity.YARN -> if (i == 1) { gx = yarnX() - 6 * scale; gy = restY() - maxOf(0f, sin(time * 7)) * 40 * scale }
                Activity.STRETCH -> { gx = sx(if (i == 0) 70f else 350f); gy = sy(210f) }
                Activity.YAWN -> if (i == 0) { gx = sx(185f); gy = sy(165f) }
                else -> {}
            }
            val k = companion.personality.speed
            val xs = p.x; val ys = p.y
            // stiffer while reaching so the tap lands during the key press
            val boost = if (p.reaching) 1.9f else 1f
            xs.step(gx, dt * sqrt(k / 420f * boost)); ys.step(gy, dt * sqrt(k / 420f * boost))
            p.press = maxOf(0f, p.press - dt * 7)
        }
    }

    private fun yarnX() = sx(275f) + sin(time * 2.2f) * 22 * scale

    fun draw(p: Painter) {
        val breathe = if (animate) sin(time * 2.1f) else 0f
        val bounce = sin(jump * PI.toFloat()) * 28
        val arms = paws.any { it.reaching || abs(it.y.value - restY()) > 6 * scale }
        p.save()
        // the cat sits behind the suggestion strip and never covers it
        val edgeY = if (mini) floor + dip + 4 * scale else floor
        p.clip(PathData().m(0f, 0f).l(width, 0f).l(width, edgeY).l(0f, edgeY).z())
        p.translate(sx(210f), sy(0f)); p.scale(scale, scale); p.translate(-210f, 0f)
        if (mini) {
            if (arms) { p.restore(); arms(p, bounce); p.save(); p.translate(sx(210f), sy(0f)); p.scale(scale, scale); p.translate(-210f, 0f) }
            p.translate(0f, -bounce * 0.5f)
            head(p, breathe)
        } else if (lie > 0.5f) sleeping(p) else {
            p.save()
            p.translate(0f, -bounce)
            tail(p)
            p.save(); p.translate(210f, 347f); p.scale(1 + 0.012f * breathe, 1 - 0.008f * breathe); p.translate(-210f, -347f)
            svg("bodyG").draw(p, coat, clips = mapOf("bodyClip" to { PathData.parse(BODY_D) }))
            clothes(p)
            p.restore()
            head(p, breathe)
            p.restore()
        }
        extras(p)
        p.restore()
        if (!mini && lie <= 0.5f) arms(p, bounce)
    }

    private fun shades(v: String): String =
        if (v.startsWith("{s")) Colors.hex(Colors.shade(outfit.color, -v.substring(2, v.length - 1).toInt() / 100f)) else v

    private fun clothes(p: Painter) {
        if (outfit.cloth != "none") { p.save(); p.clip(PathData.parse(BODY_D)); svg("cloth_${outfit.cloth}").draw(p, coat, ::shades); p.restore() }
        if (outfit.neck != "none") svg("neck_${outfit.neck}").draw(p, coat, ::shades)
    }

    private fun tail(p: Painter) {
        val wag = when (companion.mood) { Mood.EXCITED -> 2.4f; Mood.PLAYFUL -> 1.4f; Mood.ANNOYED -> 3f; Mood.SLEEPY -> 0.3f; else -> 0.5f }
        val a = if (animate) sin(time * 2 * PI.toFloat() * wag) else 0f
        tmp.clear()
        tmp.m(268f, 331f).c(304f, 349 + a * 3, 342 + a * 5, 336 + a * 5, 349 + a * 7, 302 + a * 8)
            .q(352 + a * 8, 284 + a * 6, 368 + a * 5, 283 + a * 4)
        if (coat.outline != 0) p.path(tmp, 0, coat.outline, 23f)
        p.path(tmp, 0, coat.points, 20f)
        p.oval(368 + a * 5, 283 + a * 4, 10f, 10f, coat.tailTip)
    }

    private fun head(p: Painter, breathe: Float) {
        val act = companion.activity
        var look = 0f; var down = 0f
        val typing = paws.firstOrNull { it.reaching }
        if (typing != null) { look = ((typing.tx - sx(210f)) / (width / 2)).coerceIn(-1f, 1f); down = 1f }
        else if (act == Activity.LOOK) look = sin(companion.activityTime * 2.4f)
        else if (act == Activity.BUTTERFLY) look = sin(companion.activityTime * 1.7f)
        else if (act == Activity.YARN) { look = 0.8f; down = 1f }
        else if (act == Activity.WALK) look = cos(companion.activityTime / 6f * 2 * PI.toFloat())
        if (turn > 0) look = sin(turn * PI.toFloat() * 2)
        p.save()
        p.translate(look * 5, breathe * 1.4f + down * 4)
        p.translate(210f, 160f); p.rotate(look * 4 + if (hearts > 0) sin(time * 9) * 4 else 0f); p.translate(-210f, -160f)
        val twitch = if (earTwitch > 0) sin(earTwitch * 30) * 4 else 0f
        p.save(); p.translate(176f, 70f); p.rotate(-twitch); p.translate(-176f, -70f); svg("earLg").draw(p, coat); p.restore()
        svg("earRg").draw(p, coat)
        svg("headShape").draw(p, coat, clips = mapOf("headClip" to { ellipse(210f, 112f, 64f, 52f) }))
        svg("muzzle").draw(p, coat)

        val happy = companion.mood == Mood.HAPPY
        val closed = happy || blink < 0 || act == Activity.YAWN || act == Activity.SLEEP
        val lid = if (companion.mood == Mood.SLEEPY) 0.55f else if (down > 0 || companion.mood == Mood.ANNOYED) 0.25f else 0f
        for (ex in floatArrayOf(172f, 248f)) {
            if (closed) {
                tmp.clear()
                if (happy) tmp.m(ex - 15, 111f).q(ex, 97f, ex + 15, 111f) else tmp.m(ex - 15, 106f).q(ex, 113.5f, ex + 15, 106f)
                p.path(tmp, 0, coat.eye, 4.6f)
            } else {
                val wide = if (companion.mood == Mood.EXCITED || companion.mood == Mood.CURIOUS) 1.2f else 1f
                p.oval(ex, 107f, 21f, 21f, coat.eye)
                val px = ex + look * 7; val py = 107 + down * 5
                p.oval(px, py, 11.4f * wide, 11.4f * wide, Colors.parse("#0a0a0c"))
                p.oval(px + 3.8f, py - 4.4f, 3.3f, 3.3f, -1)
                if (lid > 0) p.roundRect(ex - 22, 84f, ex + 22, 86 + 42 * lid, 0f, coat.fur)
            }
        }
        if (companion.mood == Mood.ANNOYED) {
            tmp.clear(); tmp.m(150f, 82f).l(192f, 97f).m(270f, 82f).l(228f, 97f); p.path(tmp, 0, coat.whisker, 4.4f)
        }
        if (act == Activity.YAWN) p.oval(210f, 141f, 9f, 2 + 10 * sin(companion.activityTime / 1.8f * PI.toFloat()), Colors.parse("#5a1d2a"))
        else if (happy) { tmp.clear(); tmp.m(199f, 137f).q(205f, 144f, 210f, 138f).q(215f, 144f, 221f, 137f); p.path(tmp, 0, coat.whisker, 2.2f) }
        svg("nose").draw(p, coat)
        if (outfit.glasses != "none") svg("glasses_${outfit.glasses}").draw(p, coat, ::shades)
        if (outfit.hat != "none") svg("hat_${outfit.hat}").draw(p, coat, ::shades)
        p.restore()
    }

    private fun sleeping(p: Painter) {
        // the original lying-down pose, lifted so it rests on the strip
        p.save(); p.translate(0f, -68f)
        tmp.clear(); tmp.m(322f, 330f).c(360f, 352f, 250f, 366f, 160f, 352f)
        p.path(tmp, 0, coat.points, 19f)
        svg("lieG").draw(p, coat, clips = mapOf("lieClip" to { PathData.parse(LIE_D) }))
        p.restore()
    }

    private fun extras(p: Painter) {
        val t = companion.activityTime
        if (companion.activity == Activity.SLEEP) for (i in 0..2) {
            val k = (time * 0.35f + i / 3f) % 1f
            p.text("z", 190 + i * 14 + k * 40, 200 - k * 150, 26 + k * 22, Colors.alpha(Colors.parse("#8a90b0"), 1 - k), true)
        }
        if (hearts > 0) for (i in 0..2) {
            val k = 1 - hearts / 1.6f
            heart(p, 140f + i * 70 + sin(time * 4 + i) * 8, 80 - k * 70 - i * 6, 11f, Colors.alpha(Colors.parse("#ff5d7a"), minOf(1f, hearts)))
        }
        if (companion.activity == Activity.YARN) {
            val x = 210 + (yarnX() - sx(210f)) / scale
            p.oval(x, 274f, 18f, 18f, Colors.parse("#e5546e"), Colors.parse("#a92f47"), 2f)
            p.save(); p.translate(x, 274f); p.rotate(t * 90)
            tmp.clear(); tmp.m(-13f, -6f).q(0f, -13f, 13f, -6f).m(-15f, 3f).q(0f, -4f, 15f, 4f).m(-9f, 12f).q(0f, 6f, 10f, 12f)
            p.path(tmp, 0, Colors.parse("#ffb3c1"), 2f); p.restore()
        }
        if (companion.activity == Activity.BUTTERFLY) {
            val x = 210 + sin(t * 1.7f) * 170
            val y = 70 + sin(t * 5.3f) * 30
            val w = 6 + abs(sin(t * 16)) * 11
            p.oval(x - w, y - 4, w, 12f, Colors.parse("#f1a63a")); p.oval(x + w, y - 4, w, 12f, Colors.parse("#f1a63a"))
            p.oval(x, y, 3f, 12f, Colors.parse("#4a3728"))
        }
    }

    private fun heart(p: Painter, x: Float, y: Float, r: Float, c: Int) {
        tmp.clear()
        tmp.m(x, y + r).c(x - 2 * r, y - r * 0.4f, x - r, y - r * 1.8f, x, y - r * 0.6f)
            .c(x + r, y - r * 1.8f, x + 2 * r, y - r * 0.4f, x, y + r).z()
        p.path(tmp, c)
    }

    /** Arms are drawn in screen space so they can reach any key; a bowed curve that thins as it stretches. */
    private fun arms(p: Painter, bounce: Float) {
        for ((i, paw) in paws.withIndex()) {
            if (mini && !paw.reaching && abs(paw.y.value - restY()) < 6 * scale) continue
            val shx = sx(if (i == 0) (if (mini) 180f else 193f) else (if (mini) 240f else 227f)); val shy = sy(if (mini) 140f else 214f - bounce)
            val x = paw.x.value; val y = paw.y.value + paw.press * 6 * scale
            val len = hypot(x - shx, y - shy)
            val bow = minOf(46 * scale, len * if (mini) 0.04f else 0.16f) * if (i == 0) -1 else 1
            val w = if (mini) 17 * scale else (30 - ((len / scale - 130) / 260).coerceIn(0f, 1f) * 10) * scale
            tmp.clear(); tmp.m(shx, shy).q((shx + x) / 2 + bow, (shy + y) / 2, x, y)
            val alpha = if (y > floor + 4) armAlpha else 1f
            val edge = if (coat.outline != 0) coat.outline else Colors.parse("#3a3a44")
            p.path(tmp, 0, Colors.alpha(edge, alpha), w + 3.4f * scale)
            p.path(tmp, 0, Colors.alpha(coat.fur, alpha), w)
            val rx = (if (mini) 13f else 17.5f) * scale * (1 + 0.1f * paw.press); val ry = (if (mini) 11f else 14f) * scale * (1 - 0.16f * paw.press)
            p.oval(x, y, rx, ry, Colors.alpha(coat.points, alpha), Colors.alpha(edge, alpha), 1.8f * scale)
            tmp.clear(); tmp.m(x - 6 * scale, y + 3 * scale).l(x - 6 * scale, y + 11 * scale).m(x + 6 * scale, y + 3 * scale).l(x + 6 * scale, y + 11 * scale)
            p.path(tmp, 0, Colors.alpha(coat.whisker, alpha * 0.6f), 1.5f * scale)
        }
    }

    private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): PathData {
        val kx = rx * 0.5523f; val ky = ry * 0.5523f
        return PathData().m(cx - rx, cy).c(cx - rx, cy - ky, cx - kx, cy - ry, cx, cy - ry).c(cx + kx, cy - ry, cx + rx, cy - ky, cx + rx, cy)
            .c(cx + rx, cy + ky, cx + kx, cy + ry, cx, cy + ry).c(cx - kx, cy + ry, cx - rx, cy + ky, cx - rx, cy).z()
    }

    companion object {
        const val BODY_D = "M184 158 C160 200 138 268 141 322 Q142 347 170 347 L250 347 Q278 347 279 322 C282 268 260 200 236 158 Z"
        const val LIE_D = "M96 336 C88 286 150 262 214 262 C290 262 338 290 336 334 C336 354 318 354 214 354 C112 354 100 354 96 336 Z"
    }
}
