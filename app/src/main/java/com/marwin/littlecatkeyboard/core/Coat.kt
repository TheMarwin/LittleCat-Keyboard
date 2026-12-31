package com.marwin.littlecatkeyboard.core

/** Colours of one cat. Field names match the desktop app's share files. */
data class Coat(
    val fur: Int, val belly: Int, val earInner: Int, val tailTip: Int, val points: Int,
    val eye: Int, val nose: Int, val patches: Pair<Int, Int>? = null, val edge: Int = 0
) {
    val dark get() = Colors.luma(fur) < 0.2f
    val outline get() = if (edge != 0) edge else if (dark) 0 else Colors.shade(fur, -0.5f)
    val whisker get() = if (dark) Colors.argb(217, 235, 235, 240) else Colors.argb(204, 70, 70, 80)
    val rim get() = if (dark) 0.55f else 0f

    companion object {
        private fun c(h: String) = Colors.parse(h)
        private fun of(fur: String, belly: String, ear: String, tip: String, pts: String, eye: String, nose: String, p: Pair<Int, Int>? = null) =
            Coat(c(fur), c(belly), c(ear), c(tip), c(pts), c(eye), c(nose), p)
        val PRESETS: LinkedHashMap<String, Coat> = linkedMapOf(
            "black" to of("#0b0b0d", "#0b0b0d", "#17171b", "#0b0b0d", "#0b0b0d", "#c9e834", "#1a1a1d"),
            "siamese" to of("#eadcc6", "#f6eddf", "#7a5b50", "#4b3a34", "#4b3a34", "#69b4ee", "#8a6a62"),
            "orange" to of("#e8913a", "#f7d7ab", "#f4b592", "#c96d1f", "#e8913a", "#9fd65a", "#d77f80"),
            "white" to of("#f7f7f5", "#ffffff", "#f6b9c1", "#f7f7f5", "#f7f7f5", "#55aee9", "#f0a0aa"),
            "grey" to of("#8d9099", "#b9bcc4", "#c9a0a8", "#6f727b", "#8d9099", "#e8c630", "#b87f88"),
            "calico" to of("#f5f2eb", "#ffffff", "#f2b0b0", "#1c1c1f", "#f5f2eb", "#d9a030", "#eba0a4", c("#e08a2c") to c("#1c1c1f"))
        )
    }
}

data class Outfit(val hat: String = "none", val glasses: String = "none", val neck: String = "none", val cloth: String = "none", val color: Int = -0x1aab92) {
    companion object {
        val HATS = listOf("none", "party", "beanie", "crown", "santa", "bow")
        val GLASSES = listOf("none", "round", "sun", "heart")
        val NECKS = listOf("none", "scarf", "bowtie", "collar")
        val CLOTHES = listOf("none", "tee", "stripes", "hoodie")
    }
}
