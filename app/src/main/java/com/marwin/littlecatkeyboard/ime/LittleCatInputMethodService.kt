package com.marwin.littlecatkeyboard.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Region
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.marwin.littlecatkeyboard.Store
import com.marwin.littlecatkeyboard.core.*
import com.marwin.littlecatkeyboard.ui.SettingsActivity
import kotlin.concurrent.thread

class LittleCatInputMethodService : InputMethodService(), KeyboardView.Actions {
    private lateinit var store: Store
    private var view: KeyboardView? = null
    private var sounds: Sounds? = null
    private val suggesters = mapOf(Page.EN to Suggester(), Page.FA to Suggester())
    @Volatile private var loaded = false
    private var language = Page.EN
    private var private = false
    private var noSuggest = false
    private var lastShift = 0L
    private var lastSpace = 0L
    private var keyCount = 0

    /** what the tapped strip entry does */
    private var stripActions: List<() -> Unit> = emptyList()
    /** original word of the last autocorrection, so backspace can undo it */
    private var undo: Pair<String, String>? = null
    private var gestureWord: String? = null

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        sounds = Sounds(this, store)
        thread(name = "dictionaries") {
            for ((page, s) in suggesters) assets.open("dict/${if (page == Page.EN) "en" else "fa"}.txt").bufferedReader().use { s.load(it.lineSequence()) }
            loaded = true
        }
    }

    override fun onCreateInputView(): View = KeyboardView(this, store, this).also {
        view = it
        it.sound = { kind -> sounds?.key(kind) }
        it.onPet = { store.count("pets"); sounds?.cat(true) }
    }

    override fun onEvaluateFullscreenMode() = false

    /** The strip is where the keyboard "starts": the app keeps the space above it and shows through behind the cat. */
    override fun onComputeInsets(out: Insets) {
        super.onComputeInsets(out)
        val v = view ?: return
        if (!isInputViewShown || v.height == 0) return
        val at = IntArray(2); v.getLocationInWindow(at)
        val top = at[1] + v.keyboardTop()
        out.contentTopInsets = top; out.visibleTopInsets = top
        out.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        val bottom = maxOf(at[1] + v.height, window?.window?.decorView?.height ?: 0)
        out.touchableRegion.set(at[0], top, at[0] + v.width, bottom)
        v.catRect()?.let { out.touchableRegion.op(it.left + at[0], it.top + at[1], it.right + at[0], it.bottom + at[1], Region.Op.UNION) }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val v = view ?: return
        window?.window?.setBackgroundDrawable(ColorDrawable(0))
        sounds?.reload()
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val password = (cls == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) ||
            (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        // 0x1000000 = IME_FLAG_NO_PERSONALIZED_LEARNING (API 26)
        private = password || info.imeOptions and 0x1000000 != 0 || store.incognito
        noSuggest = password || info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 ||
            (cls == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || variation == InputType.TYPE_TEXT_VARIATION_URI))
        v.privateField = password
        language = if (store.str("lang", "en") == "fa" && store.bool("fa", true)) Page.FA else if (store.bool("en", true)) Page.EN else Page.FA
        loadLearned()
        v.configure()
        v.page = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) Page.SYMBOLS else language
        undo = null; gestureWord = null
        autoShift(); refresh(); v.wake()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        view?.sleep()
        store.count("keys", keyCount); keyCount = 0
        saveLearned()
        super.onFinishInputView(finishingInput)
    }

    // stop the animation loop whenever the window is not visible
    override fun onWindowShown() { super.onWindowShown(); view?.wake() }
    override fun onWindowHidden() { view?.sleep(); super.onWindowHidden() }

    override fun onDestroy() { view?.sleep(); sounds?.release(); super.onDestroy() }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, cStart: Int, cEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, cStart, cEnd)
        autoShift(); refresh()
    }

    // ── learned words: opt-in, counts only ──
    private val learnFile get() = java.io.File(filesDir, "learned.tsv")
    private var learnedDirty = false
    private fun loadLearned() {
        for (s in suggesters.values) s.learned.clear()
        if (!store.bool("learn", false) || !learnFile.exists()) return
        learnFile.forEachLine { line ->
            val p = line.split('\t')
            if (p.size == 3) suggesters[if (p[0] == "fa") Page.FA else Page.EN]!!.learned[p[1]] = p[2].toIntOrNull() ?: 0
        }
    }
    private fun saveLearned() {
        if (!learnedDirty || !store.bool("learn", false)) return
        learnFile.writeText(suggesters.entries.joinToString("") { (page, s) ->
            s.learned.entries.sortedByDescending { it.value }.take(4000).joinToString("") { "${if (page == Page.FA) "fa" else "en"}\t${it.key}\t${it.value}\n" }
        })
        learnedDirty = false
    }

    // ── text helpers: the text around the cursor is read, used and dropped ──
    private fun isWord(c: Char) = c.isLetter() || c == '\'' || c == '\u200c' || Character.getType(c) == Character.NON_SPACING_MARK.toInt()
    private fun before(ic: InputConnection) = ic.getTextBeforeCursor(64, 0)?.toString() ?: ""
    private fun currentWord(ic: InputConnection) = before(ic).takeLastWhile(::isWord)
    private fun previousWord(ic: InputConnection): String? {
        val t = before(ic).dropLastWhile(::isWord)
        if (!t.endsWith(" ")) return null
        return t.trimEnd().takeLastWhile(::isWord).lowercase().ifEmpty { null }
    }
    private fun suggester(word: String): Suggester? = if (!loaded) null else
        suggesters[if (word.isEmpty()) language else if (word[0] >= '\u0600') Page.FA else Page.EN]

    private fun matchCase(model: String, w: String) = when {
        model.length > 1 && model.all { it.isUpperCase() } -> w.uppercase()
        model.firstOrNull()?.isUpperCase() == true -> w.replaceFirstChar { it.uppercase() }
        else -> w
    }

    private fun autoShift() {
        val v = view ?: return
        val info = currentInputEditorInfo ?: return
        if (v.shift == 2 || v.page != Page.EN) return
        v.shift = if (!private && store.bool("autoCap", true) && (currentInputConnection?.getCursorCapsMode(info.inputType) ?: 0) != 0) 1 else 0
    }

    private fun refresh() {
        val v = view ?: return
        val ic = currentInputConnection ?: return
        val words = ArrayList<String>(); val acts = ArrayList<() -> Unit>()
        fun add(label: String, f: () -> Unit) { words.add(label); acts.add(f) }
        fun tool(icon: String, f: () -> Unit) = add(Renderer.ICON + icon, f)
        if (noSuggest) {
            tool("clipboard") { paste() }; tool("gear") { settings() }
        } else {
            val word = currentWord(ic)
            val s = suggester(word)
            if (word.isNotEmpty() && s != null && store.bool("suggest", true)) {
                // the literal word comes first: tapping it keeps it and skips autocorrection
                add("“$word”") { replaceWord(word, "$word ", learn = true) }
                for (c in s.complete(word.lowercase()).let { list -> s.correct(word.lowercase())?.let { listOf(it) + list } ?: list }.distinct().take(2))
                    add(matchCase(word, c)) { replaceWord(word, matchCase(word, c) + " ", learn = true) }
            } else {
                val prev = previousWord(ic)
                val next = if (prev != null && s != null && !private) s.next(prev) else emptyList()
                for (n in next) add(n) { commit("$n ") }
                if (next.isEmpty()) {
                    tool("gear") { settings() }
                    tool("emoji") { view?.page = Page.EMOJI }
                }
                tool("clipboard") { paste() }
            }
        }
        stripActions = acts
        v.strip = words
    }

    override fun settings() = startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** Only on an explicit tap; nothing from the clipboard is kept. */
    private fun paste() {
        val clip = (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip ?: return
        if (clip.itemCount > 0) clip.getItemAt(0).coerceToText(this)?.let { commit(it.toString()) }
    }

    private fun commit(s: String) { currentInputConnection?.commitText(s, 1) }

    private fun replaceWord(old: String, new: String, learn: Boolean) {
        val ic = currentInputConnection ?: return
        if (learn) learn(new.trim(), previousWord(ic))
        ic.beginBatchEdit(); ic.deleteSurroundingText(old.length, 0); ic.commitText(new, 1); ic.endBatchEdit()
    }

    private fun learn(word: String, previous: String?) {
        if (private || noSuggest || !store.bool("learn", false)) return
        suggester(word)?.learn(word.lowercase(), previous); learnedDirty = true
    }

    /** A space or punctuation ends the word: autocorrect it (if allowed), then add the mark. */
    private fun separator(mark: String) {
        val ic = currentInputConnection ?: return
        val word = currentWord(ic)
        val fix = if (word.isNotEmpty() && !noSuggest && store.bool("autocorrect", true)) suggester(word)?.correct(word.lowercase()) else null
        ic.beginBatchEdit()
        if (word.isNotEmpty()) learn(fix ?: word, previousWord(ic))
        if (fix != null) {
            val out = matchCase(word, fix)
            ic.deleteSurroundingText(word.length, 0); ic.commitText(out + mark, 1)
            undo = word + mark to out + mark
        } else ic.commitText(mark, 1)
        ic.endBatchEdit()
    }

    override fun cursor(direction: Int) {
        undo = null; gestureWord = null
        sendDownUpKeyEvents(if (direction > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT)
    }

    override fun emoji(s: String) {
        undo = null; gestureWord = null; keyCount++
        commit(s)
        if (!private) store.addRecentEmoji(s)
    }

    override fun strip(index: Int) { stripActions.getOrNull(index)?.invoke(); undo = null; refresh() }

    override fun text(s: String) {
        val v = view ?: return
        val ic = currentInputConnection ?: return
        keyCount++
        val out = if (v.shift > 0 && s.length == 1) s.uppercase() else s
        undo = null; gestureWord = null
        if (out.length == 1 && out[0] in ".,!?;:،؛؟") separator(out) else ic.commitText(out, 1)
        if (v.shift == 1) v.shift = 0
        autoShift(); refresh()
    }

    override fun key(key: Key) {
        val v = view ?: return
        val ic = currentInputConnection ?: return
        when (key.code) {
            Code.TEXT -> { text(key.label); return }
            Code.ZWNJ -> { text(Layouts.ZWNJ); return }
            Code.SPACE -> {
                keyCount++; gestureWord = null
                val now = System.currentTimeMillis()
                val t = before(ic)
                // two quick spaces after a word make a full stop
                if (store.bool("doubleSpace", true) && !noSuggest && now - lastSpace < 500 && t.length > 1 && t.endsWith(" ") && t[t.length - 2].isLetterOrDigit()) {
                    ic.deleteSurroundingText(1, 0); ic.commitText(". ", 1); undo = null
                } else separator(" ")
                lastSpace = now
            }
            Code.BACKSPACE -> {
                val u = undo; val g = gestureWord
                if (u != null && before(ic).endsWith(u.second)) { ic.deleteSurroundingText(u.second.length, 0); ic.commitText(u.first, 1) }
                else if (g != null && before(ic).endsWith(g)) ic.deleteSurroundingText(g.length, 0)
                else if (!ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1)
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                undo = null; gestureWord = null
            }
            Code.ENTER -> {
                val opts = currentInputEditorInfo.imeOptions
                val action = opts and EditorInfo.IME_MASK_ACTION
                if (opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED)
                    ic.performEditorAction(action)
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                undo = null; gestureWord = null
            }
            Code.SHIFT -> {
                val now = System.currentTimeMillis()
                v.shift = if (v.shift == 2) 0 else if (now - lastShift < 350) 2 else if (v.shift == 1) 0 else 1
                lastShift = now
                return
            }
            Code.LANG -> {
                language = if (language == Page.EN && store.bool("fa", true)) Page.FA else if (store.bool("en", true)) Page.EN else Page.FA
                store.put("lang", if (language == Page.FA) "fa" else "en")
                v.shift = 0; v.page = language
            }
            Code.SYM -> v.page = Page.SYMBOLS
            Code.SYM2 -> v.page = Page.SYMBOLS2
            Code.ABC -> v.page = language
            Code.EMOJI -> v.page = Page.EMOJI
        }
        autoShift(); refresh()
    }

    override fun gesture(path: List<FloatArray>, keys: Map<Char, FloatArray>, keyWidth: Float) {
        val v = view ?: return
        val ic = currentInputConnection ?: return
        if (noSuggest || !loaded) return
        val found = suggesters.getValue(language).gesture(path, keys, keyWidth)
        val best = found.firstOrNull() ?: return
        fun cased(w: String) = if (v.shift == 2) w.uppercase() else if (v.shift == 1) w.replaceFirstChar { it.uppercase() } else w
        val lead = before(ic).let { if (it.isEmpty() || it.last().isWhitespace()) "" else " " }
        val out = lead + cased(best)
        ic.commitText(out, 1)
        keyCount++; undo = null; gestureWord = out
        if (v.shift == 1) v.shift = 0
        stripActions = found.map { w -> val c = cased(w); { replaceWord(cased(best), "$c ", learn = true); gestureWord = null } }
        v.strip = found.map(::cased)
    }
}
