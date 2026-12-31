package com.marwin.littlecatkeyboard

import android.content.Context
import com.marwin.littlecatkeyboard.core.*
import org.json.JSONArray
import org.json.JSONObject

/** All preferences. Local only; never holds typed text except the opt-in learned word counts. */
class Store(context: Context) {
    val p = context.getSharedPreferences("littlecat", Context.MODE_PRIVATE)

    fun bool(k: String, d: Boolean) = p.getBoolean(k, d)
    fun int(k: String, d: Int) = p.getInt(k, d)
    fun str(k: String, d: String) = p.getString(k, d) ?: d
    fun put(k: String, v: Any) {
        val e = p.edit()
        when (v) { is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is String -> e.putString(k, v) }
        e.apply()
    }

    val incognito get() = bool("incognito", false)

    val coat: Coat get() = str("coat", "black").let { id ->
        if (id == "custom") parseCoat(str("customCoat", "")) ?: Coat.PRESETS.getValue("black")
        else Coat.PRESETS[id] ?: Coat.PRESETS.getValue("black")
    }
    val outfit get() = Outfit(str("hat", "none"), str("glasses", "none"), str("neck", "none"), str("cloth", "none"), int("accColor", -0x1aab92))
    val theme: Theme get() = if (str("theme", "signature") == "custom")
        Theme.custom(int("themeBg", -0xd5d8cd), int("themeKey", -0xc5c9ba), int("themeText", -1))
    else Theme.by(str("theme", "signature"))
    val personality get() = Personality.values().getOrElse(int("personality", 1)) { Personality.PLAYFUL }

    private fun coatJson(c: Coat, name: String) = JSONObject().apply {
        put("name", name)
        val map = mapOf("fur" to c.fur, "belly" to c.belly, "earInner" to c.earInner, "tailTip" to c.tailTip, "points" to c.points,
            "eye" to c.eye, "nose" to c.nose, "keyboard" to -0x0c0d12, "keyAccent" to -0x0e59c6, "mouse" to -0x0a0a0d)
        for ((k, v) in map) put(k, Colors.hex(v))
        put("patches", c.patches?.let { JSONArray().put(Colors.hex(it.first)).put(Colors.hex(it.second)) } ?: JSONObject.NULL)
    }

    private fun parseCoat(json: String): Coat? = runCatching { coatFrom(JSONObject(json)) }.getOrNull()
    private fun coatFrom(o: JSONObject): Coat? {
        val patches = o.optJSONArray("patches")?.let { a -> List(a.length()) { a.optString(it) } }
        return CharacterFile.coat(CharacterFile.COLOR_KEYS.associateWith { o.optString(it) }, patches)
    }

    fun setCustomCoat(c: Coat) { put("customCoat", coatJson(c, "Custom").toString()); put("coat", "custom") }

    /** Same shape as the desktop app's export, so looks move between the two. */
    fun export(name: String): String {
        val o = outfit
        val ch = JSONObject().put("name", name).put("coat", coatJson(coat, name)).put("hat", o.hat).put("glasses", o.glasses)
            .put("neck", o.neck).put("cloth", o.cloth).put("accColor", Colors.hex(o.color)).put("kbStyle", "compact").put("mouseStyle", "modern")
        return JSONObject().put("format", CharacterFile.FORMAT).put("version", 1).put("character", ch).toString()
    }

    private fun looks(): JSONObject = runCatching { JSONObject(str("looks", "{}")) }.getOrElse { JSONObject() }
    fun lookNames(): List<String> = looks().keys().asSequence().toList().sorted()
    fun saveLook(name: String) = put("looks", looks().put(CharacterFile.cleanName(name), export(CharacterFile.cleanName(name))).toString())
    fun deleteLook(name: String) = put("looks", looks().apply { remove(name) }.toString())
    fun renameLook(old: String, new: String) {
        val o = looks(); val text = o.optString(old); val clean = CharacterFile.cleanName(new)
        if (text.isEmpty() || clean == old) return
        o.remove(old); o.put(clean, text); put("looks", o.toString())
    }
    fun useLook(name: String) { apply(looks().optString(name)) }

    /** Validates untrusted text and applies it. */
    fun apply(text: String): Boolean = runCatching {
        require(text.length <= CharacterFile.MAX_CHARS)
        val j = JSONObject(text)
        require(j.getString("format") == CharacterFile.FORMAT)
        val ch = j.getJSONObject("character")
        val c = coatFrom(ch.getJSONObject("coat"))!!
        setCustomCoat(c)
        fun one(k: String, list: List<String>) = put(k, ch.optString(k).takeIf { it in list } ?: "none")
        one("hat", Outfit.HATS); one("glasses", Outfit.GLASSES); one("neck", Outfit.NECKS); one("cloth", Outfit.CLOTHES)
        ch.optString("accColor").takeIf(Colors::isHex)?.let { put("accColor", Colors.parse(it)) }
        true
    }.getOrDefault(false)

    fun recentEmoji(): List<String> = str("recentEmoji", "").split(' ').filter { it.isNotEmpty() }
    fun addRecentEmoji(s: String) { if (!incognito) put("recentEmoji", (listOf(s) + (recentEmoji() - s)).take(40).joinToString(" ")) }

    /** Achievement counters are plain numbers. Skipped in incognito. */
    fun count(k: String, by: Int = 1) { if (!incognito && by > 0) put("n_$k", int("n_$k", 0) + by) }
}
