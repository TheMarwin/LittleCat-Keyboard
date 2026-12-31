package com.marwin.littlecatkeyboard

import com.marwin.littlecatkeyboard.core.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoreTest {
    private val assets = listOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
    private val en by lazy { Suggester().apply { load(File(assets, "dict/en.txt").readLines().asSequence()) } }
    private val fa by lazy { Suggester().apply { load(File(assets, "dict/fa.txt").readLines().asSequence()) } }
    private fun rig() = CatRig { File(assets, "cat/$it.svg").readText() }.apply { layout(1080f, 300f, 300f) }
    private fun CatRig.run(s: Float) { var t = 0f; while (t < s) { tick(0.016f); t += 0.016f } }

    @Test fun completes() { assertTrue(en.complete("hel").contains("help")); assertTrue(fa.complete("سلا").contains("سلام")) }
    @Test fun corrects() { assertEquals("the", en.correct("teh")); assertNull(en.correct("hello")) }
    @Test fun learnsNextWord() {
        val s = Suggester(); s.learn("morning", "good"); s.learn("morning", "good")
        assertEquals(listOf("morning"), s.next("good"))
    }
    @Test fun swipeFindsWord() {
        val keys = Layouts.rows(Page.EN, false); Layouts.place(keys, 1080f, 0f, 150f)
        val map = keys.flatten().filter { it.label.length == 1 && it.code == Code.TEXT }.associate { it.label[0] to floatArrayOf(it.cx, it.cy) }
        assertTrue("hello" in en.gesture("helo".map { map.getValue(it) }, map, 108f))
    }
    @Test fun layoutsFitAndCoverPersian() {
        for (page in Page.values()) {
            val rows = Layouts.rows(page, false); Layouts.place(rows, 1080f, 100f, 150f)
            for (k in rows.flatten()) assertTrue("$page ${k.label}", k.x >= -0.5f && k.x + k.w <= 1080.5f)
        }
        val labels = Layouts.rows(Page.FA, false).flatten().flatMap { listOf(it.label) + it.alts }.joinToString("")
        for (c in "ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهیآئ") assertTrue("missing $c", c in labels)
    }
    @Test fun everyLayoutHasEveryLetterAndFits() {
        fun check(page: Page, id: String, letters: String) {
            val rows = Layouts.rows(page, false, en = id, fa = id); Layouts.place(rows, 1080f, 0f, 150f)
            val keys = rows.flatten()
            val all = keys.flatMap { listOf(it.label) + it.alts }.joinToString("")
            for (c in letters) assertTrue("$id missing $c", c in all)
            for (k in keys) assertTrue("$id overflow", k.x >= -0.5f && k.x + k.w <= 1080.5f)
        }
        for (id in Layouts.EN_LAYOUTS.keys) check(Page.EN, id, "abcdefghijklmnopqrstuvwxyz1234567890")
        for (id in Layouts.FA_LAYOUTS.keys) check(Page.FA, id, "ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهیآئ۱۲۳۴۵۶۷۸۹۰")
    }
    @Test fun peekingCatUsesBothArms() {
        val r = rig(); r.mini = true; r.posX = 0.85f; r.layout(1080f, 100f, 150f)
        r.press(150f, 500f, KeyKind.LETTER); r.press(600f, 500f, KeyKind.LETTER); r.run(0.12f)
        assertTrue(r.pawY(0) > 350f && r.pawY(1) > 350f)
    }
    @Test fun persianLayoutMatchesGboard() {
        val rows = Layouts.rows(Page.FA, false)
        assertEquals("ضصثقفغعهخحجچ", rows[0].joinToString("") { it.label })
        assertEquals("ظطژزرذدپو", rows[2].joinToString("") { it.label })
        assertEquals(listOf(Code.SYM, Code.TEXT, Code.EMOJI, Code.LANG, Code.SPACE, Code.ZWNJ, Code.TEXT, Code.ENTER), rows[3].map { it.code })
    }
    @Test fun springSettlesAndSurvivesSlowFrames() {
        val s = Spring(); repeat(20) { s.step(100f, 0.5f) }
        assertEquals(100f, s.value, 1f)
    }
    @Test fun pawReachesKeyAndReturns() {
        val r = rig(); val restY = r.pawY(0)
        r.press(120f, 700f, KeyKind.LETTER); r.run(0.15f)
        assertEquals(700f, r.pawY(0), 40f); assertEquals(120f, r.pawX(0), 40f)
        r.run(1.5f); assertEquals(restY, r.pawY(0), 5f)
    }
    @Test fun spaceUsesBothPaws() {
        val r = rig(); r.press(540f, 800f, KeyKind.SPACE); r.run(0.12f)
        assertTrue(r.pawY(0) > 600f && r.pawY(1) > 600f)
    }
    @Test fun sleepsThenWakes() {
        val c = Companion { 0.5f }.apply { sleepAfter = 5f; frequency = 0 }
        repeat(100) { c.tick(0.1f) }; assertEquals(Activity.SLEEP, c.activity)
        c.key(); assertEquals(Activity.NONE, c.activity)
    }
    @Test fun pettingTooMuchAnnoys() {
        val c = Companion(); c.pet(); c.tick(0.1f); assertEquals(Mood.HAPPY, c.mood)
        repeat(10) { c.pet() }; c.tick(0.1f); assertEquals(Mood.ANNOYED, c.mood)
    }
    @Test fun rejectsBadCharacterColours() {
        val good = CharacterFile.COLOR_KEYS.associateWith { "#112233" }
        assertTrue(CharacterFile.coat(good, null) != null)
        assertNull(CharacterFile.coat(good + ("fur" to "red"), null))
    }
    @Test fun everyAccessoryDraws() {
        val none = object : Painter {
            override fun save() {}; override fun restore() {}; override fun translate(x: Float, y: Float) {}
            override fun scale(sx: Float, sy: Float) {}; override fun rotate(deg: Float) {}; override fun clip(p: PathData) {}
            override fun path(p: PathData, fill: Int, stroke: Int, width: Float) {}
            override fun roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float, fill: Int, stroke: Int, width: Float) {}
            override fun oval(cx: Float, cy: Float, rx: Float, ry: Float, fill: Int, stroke: Int, width: Float) {}
            override fun text(s: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean) {}
        }
        for (f in File(assets, "cat").listFiles()!!) SvgArt(f.readText()).draw(none, Coat.PRESETS.getValue("black"), { if (it.startsWith("{")) "#000000" else it })
        val r = rig(); for (h in Outfit.HATS) { r.outfit = Outfit(h); r.draw(none) }
        for (a in Activity.values()) { r.companion.start(a); r.run(0.3f); r.draw(none) }
    }
}
