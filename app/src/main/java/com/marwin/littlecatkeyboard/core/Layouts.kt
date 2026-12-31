package com.marwin.littlecatkeyboard.core

enum class Page { EN, FA, SYMBOLS, SYMBOLS2, EMOJI }
enum class Code { TEXT, ZWNJ, SHIFT, BACKSPACE, ENTER, SPACE, LANG, SYM, SYM2, ABC, EMOJI }

class Key(val code: Code, val label: String, val weight: Float = 1f, val alts: List<String> = emptyList()) {
    var x = 0f; var y = 0f; var w = 0f; var h = 0f
    val cx get() = x + w / 2
    val cy get() = y + h / 2
    fun contains(px: Float, py: Float) = px >= x && px < x + w && py >= y && py < y + h
    val kind get() = when (code) {
        Code.TEXT, Code.ZWNJ -> KeyKind.LETTER; Code.SPACE -> KeyKind.SPACE; Code.BACKSPACE -> KeyKind.BACKSPACE
        Code.ENTER -> KeyKind.ENTER; Code.SHIFT -> KeyKind.SHIFT; Code.LANG -> KeyKind.LANGUAGE; else -> KeyKind.OTHER
    }
}

object Layouts {
    const val ZWNJ = "\u200c"
    private val ALTS = mapOf(
        "e" to "é è ê ë", "u" to "ú ü û", "i" to "í î ï", "o" to "ó ö ô",
        "a" to "@ á à ä â", "s" to "# ß ś", "n" to "ñ !", "c" to "ç '", "d" to "$", "f" to "%", "g" to "&", "h" to "-", "j" to "+", "k" to "(", "l" to ")",
        "z" to "*", "x" to "\"", "v" to ":", "b" to ";", "m" to "?",
        "ا" to "آ أ إ ء", "ی" to "ئ ي ى", "و" to "ؤ", "ه" to "ة ۀ هٔ", "ک" to "ك", "ت" to "ة", "ز" to "ژ ذ ض ظ", "س" to "ص ث", "ر" to "ٔ",
        "." to ", ! ? : ؛ … -", "،" to "؛ : ! ؟ « » ﷼", "," to "; : ' \""
    )

    /** id -> (title, three letter rows) */
    val EN_LAYOUTS = linkedMapOf(
        "qwerty" to ("QWERTY" to listOf("q w e r t y u i o p", "a s d f g h j k l", "z x c v b n m")),
        "qwertz" to ("QWERTZ" to listOf("q w e r t z u i o p", "a s d f g h j k l", "y x c v b n m")),
        "azerty" to ("AZERTY" to listOf("a z e r t y u i o p", "q s d f g h j k l m", "w x c v b n '")),
        "dvorak" to ("Dvorak" to listOf("' , . p y f g c r l", "a o e u i d h t n s", "; q j k x b m w v z")),
        "colemak" to ("Colemak" to listOf("q w f p g j l u y ;", "a r s t d h n e i o", "z x c v b k m"))
    )
    val FA_LAYOUTS = linkedMapOf(
        "standard" to ("Gboard" to listOf("ض ص ث ق ف غ ع ه خ ح ج چ", "ش س ی ب ل ا ت ن م ک گ", "ظ ط ژ ز ر ذ د پ و")),
        "classic" to ("کلاسیک (چ پایین)" to listOf("ض ص ث ق ف غ ع ه خ ح ج", "ش س ی ب ل ا ت ن م ک گ", "ظ ط ز ر ذ د پ و چ")),
        "phonetic" to ("فونتیک" to listOf("ق و ع ر ت ی غ ح خ پ", "ا س د ف گ ه ج ک ل", "ز ش چ ط ب ن م")),
        "alphabet" to ("الفبایی" to listOf("ا ب پ ت ث ج چ ح خ د ذ", "ر ز ژ س ش ص ض ط ظ ع غ", "ف ق ک گ ل م ن و ه ی"))
    )

    private fun t(s: String, w: Float = 1f) = Key(Code.TEXT, s, w, ALTS[s]?.split(' ') ?: emptyList())
    private fun row(s: String) = s.split(' ').map { t(it) }

    fun rows(page: Page, numberRow: Boolean, en: String = "qwerty", fa: String = "standard"): List<List<Key>> {
        val e = (EN_LAYOUTS[en] ?: EN_LAYOUTS.getValue("qwerty")).second
        val f = (FA_LAYOUTS[fa] ?: FA_LAYOUTS.getValue("standard")).second
        /** the first ten keys of the top row carry the digits on long press */
        fun top(letters: String, digits: String) = row(letters).mapIndexed { i, k ->
            if (i < 10) Key(k.code, k.label, k.weight, listOf(digits[i].toString()) + k.alts) else k
        }
        val back = Key(Code.BACKSPACE, "", 1.5f)
        /** same order as Gboard: symbols, comma, emoji, globe, space, half-space (Persian), period, enter */
        fun bottom(sym: Key): List<Key> {
            val persian = page == Page.FA
            val keys = arrayListOf(sym, Key(Code.TEXT, if (persian) "،" else ",", 1f), Key(Code.EMOJI, "", 1f), Key(Code.LANG, "", 1f),
                Key(Code.SPACE, if (persian) "فارسی" else if (page == Page.EN) "English" else "", if (persian) 3f else 4f))
            if (persian) keys.add(Key(Code.ZWNJ, "", 1.1f))
            keys.add(Key(Code.TEXT, ".", 1f, ALTS.getValue(".").split(' ')))
            keys.add(Key(Code.ENTER, "", 1.5f))
            return keys
        }
        val rows: MutableList<List<Key>> = when (page) {
            Page.EN -> mutableListOf(top(e[0], "1234567890"), row(e[1]),
                listOf(Key(Code.SHIFT, "", 1.5f)) + row(e[2]) + back, bottom(Key(Code.SYM, "?123", 1.5f)))
            Page.FA -> mutableListOf(top(f[0], "۱۲۳۴۵۶۷۸۹۰"), row(f[1]),
                row(f[2]) + Key(Code.BACKSPACE, "", if (f[2].length > 17) 1.3f else 2f), bottom(Key(Code.SYM, "۱۲۳؟", 1.5f)))
            Page.SYMBOLS -> mutableListOf(row("1 2 3 4 5 6 7 8 9 0"), row("@ # \$ _ & - + ( ) /"),
                listOf(Key(Code.SYM2, "=\\<", 1.5f)) + row("* \" ' : ; ! ?") + back, bottom(Key(Code.ABC, "ABC", 1.5f)))
            Page.SYMBOLS2 -> mutableListOf(row("۱ ۲ ۳ ۴ ۵ ۶ ۷ ۸ ۹ ۰"), row("~ ` | • √ π ÷ × { }"),
                listOf(Key(Code.SYM, "?123", 1.5f)) + row("% ^ = [ ] « » ؟ ؛ < >") + back, bottom(Key(Code.ABC, "ABC", 1.5f)))
            Page.EMOJI -> mutableListOf()
        }
        if (numberRow && (page == Page.EN || page == Page.FA)) rows.add(0, row(if (page == Page.FA) "۱ ۲ ۳ ۴ ۵ ۶ ۷ ۸ ۹ ۰" else "1 2 3 4 5 6 7 8 9 0"))
        return rows
    }

    /** Rows fill the width; shorter rows are centred. Letter keys are never mirrored for Persian. */
    fun place(rows: List<List<Key>>, width: Float, top: Float, rowHeight: Float) {
        if (rows.isEmpty()) return
        val unit = maxOf(10f, rows.maxOf { r -> r.fold(0f) { s, k -> s + k.weight } })
        rows.forEachIndexed { i, row ->
            val total = row.fold(0f) { s, k -> s + k.weight }
            val u = width / (if (total > 9.5f) total else unit)
            var x = (width - total * u) / 2
            for (k in row) { k.x = x; k.y = top + i * rowHeight; k.w = k.weight * u; k.h = rowHeight; x += k.w }
        }
    }

    fun nearest(keys: List<Key>, x: Float, y: Float): Key? =
        keys.firstOrNull { it.contains(x, y) } ?: keys.minByOrNull { (it.cx - x) * (it.cx - x) + (it.cy - y) * (it.cy - y) }
}
