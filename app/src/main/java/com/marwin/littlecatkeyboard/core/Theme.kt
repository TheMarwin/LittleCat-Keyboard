package com.marwin.littlecatkeyboard.core

data class Theme(val id: String, val title: String, val bg: Int, val key: Int, val special: Int, val text: Int, val border: Int, val accent: Int, val sky: Int) {
    companion object {
        private fun t(id: String, title: String, vararg c: String) = c.map(Colors::parse).let { Theme(id, title, it[0], it[1], it[2], it[3], it[4], it[5], it[6]) }
        /** sky (behind the cat) is kept mid-to-light so a black cat stays visible on every theme */
        val ALL = listOf(
            t("signature", "LittleCat", "#2a2733", "#3a3646", "#4a4459", "#f7f3ff", "#4a4459", "#c9e834", "#b9b0d6"),
            t("white", "Classic White", "#e9eaee", "#ffffff", "#ccd0d8", "#1c1c22", "#d5d8df", "#3b7ded", "#f6f7f9"),
            t("dark", "Midnight Dark", "#101114", "#24262c", "#32353d", "#eceef2", "#2b2e35", "#6ea8ff", "#8b93a7"),
            t("cream", "Cozy Cream", "#f1e6d2", "#fffaf0", "#e2d1b3", "#4a3728", "#d9c7a7", "#d9822b", "#f8f0e0"),
            t("neon", "Cyberpunk Neon", "#0d0221", "#1a0b3b", "#2b1055", "#2ff3e0", "#ff2a9d", "#ff2a9d", "#8f6bd8"),
            t("retro", "Retro", "#8a8577", "#e9e3cf", "#b8a98a", "#33302a", "#6f6a5d", "#c4492f", "#d8d2bd"),
            t("grey", "Minimal Gray", "#b9bcc2", "#d9dbe0", "#a4a8b0", "#22252b", "#a4a8b0", "#4d5564", "#cfd2d7"),
            t("pastel", "Pastel", "#f6dfeb", "#fff7fb", "#cfe3fb", "#5a4a6a", "#eccfe0", "#b57edc", "#e3f0ff")
        )
        fun by(id: String) = ALL.firstOrNull { it.id == id } ?: ALL[0]
        fun custom(bg: Int, key: Int, text: Int): Theme {
            val light = Colors.luma(bg) > 0.5f
            val special = Colors.shade(key, if (Colors.luma(key) > 0.5f) -0.15f else 0.15f)
            return Theme("custom", "Custom", bg, key, special, text, special, text, if (light) Colors.shade(bg, 0.4f) else Colors.shade(bg, 0.55f))
        }
    }
}
