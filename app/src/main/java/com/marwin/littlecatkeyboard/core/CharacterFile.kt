package com.marwin.littlecatkeyboard.core

/** Validation of looks coming from a file or the clipboard. The JSON field names match the desktop app. */
object CharacterFile {
    const val FORMAT = "littlecat-character"
    const val MAX_CHARS = 20_000
    val COLOR_KEYS = listOf("fur", "belly", "earInner", "tailTip", "points", "eye", "keyboard", "keyAccent", "mouse", "nose")

    fun cleanName(n: String?): String = (n ?: "").filter { it >= ' ' && it != '<' && it != '>' }.trim().take(24).ifEmpty { "Custom" }

    /** null when any colour the phone draws is missing or not #rrggbb */
    fun coat(colors: Map<String, String?>, patches: List<String>?): Coat? {
        fun c(k: String) = colors[k]?.takeIf { Colors.isHex(it) }?.let { Colors.parse(it) }
        val p = patches?.takeIf { it.size == 2 && it.all(Colors::isHex) }?.let { Colors.parse(it[0]) to Colors.parse(it[1]) }
        return Coat(c("fur") ?: return null, c("belly") ?: return null, c("earInner") ?: return null, c("tailTip") ?: return null,
            c("points") ?: return null, c("eye") ?: return null, c("nose") ?: return null, p)
    }
}
