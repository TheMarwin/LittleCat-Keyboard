package com.marwin.littlecatkeyboard.core

/** Offline suggestions from a frequency list plus an optional local store of word counts. */
class Suggester {
    private var words = emptyArray<String>()
    private var freq = IntArray(0)
    /** word -> times typed, "previous next" -> times seen. Only filled when the user turns learning on. */
    val learned = HashMap<String, Int>()

    fun load(lines: Sequence<String>) {
        val list = lines.mapNotNull { val i = it.indexOf('\t'); if (i > 0) it.substring(0, i) to it.substring(i + 1).toInt() else null }.toMutableList()
        list.sortBy { it.first }
        words = Array(list.size) { list[it].first }
        freq = IntArray(list.size) { list[it].second }
    }

    fun known(w: String) = words.binarySearch(w) >= 0 || (learned[w] ?: 0) >= 2
    fun frequency(w: String): Int { val i = words.binarySearch(w); return if (i >= 0) freq[i] else 0 }
    private fun score(w: String, f: Int) = f + (learned[w] ?: 0) * 60

    fun complete(prefix: String, n: Int = 3): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val at = words.binarySearch(prefix)
        var i = if (at >= 0) at else -at - 1
        val found = HashMap<String, Int>()
        while (i < words.size && words[i].startsWith(prefix)) { found[words[i]] = score(words[i], freq[i]); i++ }
        for ((w, c) in learned) if (' ' !in w && w.startsWith(prefix) && c >= 2) found[w] = score(w, frequency(w))
        found.remove(prefix)
        return found.entries.sortedByDescending { it.value }.take(n).map { it.key }
    }

    /** Best word one edit away from an unknown word, or null. */
    fun correct(word: String): String? {
        val own = frequency(word)
        // the big list contains common typos, so a rare "known" word may still be corrected to a far commoner one
        if (word.length < 3 || (learned[word] ?: 0) >= 2 || own >= 350) return null
        val alphabet = if (word[0] < '\u0600') "abcdefghijklmnopqrstuvwxyz'" else "ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهیآئ"
        var best: String? = null; var top = maxOf(299, if (own > 0) own + 200 else 0) // only correct to reasonably common words
        fun test(c: String, bonus: Int) { val f = frequency(c); if (f > 0 && f + bonus > top) { top = f + bonus; best = c } }
        for (i in word.indices) {
            test(word.removeRange(i, i + 1), 0)
            for (ch in alphabet) test(word.substring(0, i) + ch + word.substring(i + 1), 0)
            if (i + 1 < word.length) test(word.substring(0, i) + word[i + 1] + word[i] + word.substring(i + 2), 80)
        }
        for (i in 0..word.length) for (ch in alphabet) test(word.substring(0, i) + ch + word.substring(i), 0)
        return best
    }

    fun next(previous: String, n: Int = 3) = learned.entries.filter { it.key.startsWith("$previous ") }
        .sortedByDescending { it.value }.take(n).map { it.key.substringAfter(' ') }

    fun learn(word: String, previous: String?) {
        if (word.length < 2 || word.length > 24 || !word.all { it.isLetter() || it == '\'' || it == '\u200c' }) return
        learned[word] = (learned[word] ?: 0) + 1
        if (previous != null) learned["$previous $word"] = (learned["$previous $word"] ?: 0) + 1
    }

    /** Gesture typing: compare the finger path with the ideal path through each candidate's keys. */
    fun gesture(path: List<FloatArray>, keys: Map<Char, FloatArray>, keyWidth: Float, n: Int = 3): List<String> {
        if (path.size < 2) return emptyList()
        val input = resample(path)
        val scored = ArrayList<Pair<String, Float>>()
        val first = path.first(); val last = path.last()
        fun near(c: Char, p: FloatArray) = keys[c]?.let { dist(it, p) < keyWidth * 1.3f } == true
        for (i in words.indices) {
            val w = words[i]
            if (w.length < 2 || !near(w.first(), first) || !near(w.last(), last)) continue
            val ideal = w.map { keys[it] ?: keys[base(it)] }
            if (ideal.any { it == null }) continue
            val other = resample(ideal.map { it!! })
            var d = 0f
            for (j in input.indices) d += dist(input[j], other[j])
            scored.add(w to d / input.size / keyWidth - freq[i] / 1000f)
        }
        return scored.sortedBy { it.second }.filter { it.second < 1.2f }.take(n).map { it.first }
    }

    private fun base(c: Char) = when (c) { 'آ' -> 'ا'; 'ئ' -> 'ی'; else -> c }
    private fun dist(a: FloatArray, b: FloatArray) = kotlin.math.hypot(a[0] - b[0], a[1] - b[1])
    private fun resample(p: List<FloatArray>, n: Int = 32): List<FloatArray> {
        val total = (1 until p.size).fold(0f) { s, i -> s + dist(p[i - 1], p[i]) }
        val out = ArrayList<FloatArray>(n)
        var seg = 1; var done = 0f
        for (k in 0 until n) {
            val at = total * k / (n - 1)
            while (seg < p.size - 1 && done + dist(p[seg - 1], p[seg]) < at) { done += dist(p[seg - 1], p[seg]); seg++ }
            val len = dist(p[seg - 1], p[seg])
            val t = if (len > 0) ((at - done) / len).coerceIn(0f, 1f) else 0f
            out.add(floatArrayOf(p[seg - 1][0] + (p[seg][0] - p[seg - 1][0]) * t, p[seg - 1][1] + (p[seg][1] - p[seg - 1][1]) * t))
        }
        return out
    }
}
