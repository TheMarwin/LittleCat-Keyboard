package com.marwin.littlecatkeyboard.ime

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.marwin.littlecatkeyboard.Store
import com.marwin.littlecatkeyboard.core.KeyKind
import java.io.File

/** Short effects. Never takes audio focus, and stays silent when the phone is on silent or vibrate. */
class Sounds(private val context: Context, private val store: Store) {
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val ids = (KEY_SOUNDS + listOf("meow", "purr")).associateWith {
        pool.load(context, context.resources.getIdentifier(it, "raw", context.packageName), 1)
    }
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var lastCat = 0L
    private var custom = 0
    private var customStamp = 0L

    init { reload() }

    /** picks up a newly imported key sound */
    fun reload() {
        val f = customFile(context)
        if (!f.exists() || f.lastModified() == customStamp) return
        if (custom != 0) pool.unload(custom)
        customStamp = f.lastModified()
        custom = pool.load(f.path, 1)
    }

    private fun play(id: Int, volume: Int, rate: Float) {
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val v = volume / 100f * store.int("volMaster", 70) / 100f
        if (v > 0) pool.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun key(kind: KeyKind) {
        if (!store.bool("sound", false)) return
        val chosen = store.str("keySoundName", "click_soft")
        val id = if (chosen == "custom" && custom != 0) custom else ids[chosen] ?: ids.getValue("click_soft")
        val deeper = if (store.bool("specialPitch", true) && (kind == KeyKind.SPACE || kind == KeyKind.BACKSPACE || kind == KeyKind.ENTER)) 0.75f else 1f
        play(id, store.int("volKeys", 60), store.int("soundPitch", 100) / 100f * deeper)
    }

    fun cat(purr: Boolean) {
        val now = System.currentTimeMillis()
        if (!store.bool("catSound", true) || !store.bool("sound", false) || now - lastCat < 1200) return
        lastCat = now
        play(ids.getValue(if (purr) "purr" else "meow"), store.int("volCat", 60), 1f)
    }

    fun release() = pool.release()

    companion object {
        val KEY_SOUNDS = listOf("click_mech", "click_soft", "click_classic", "pop", "wood", "typewriter", "bubble")
        fun customFile(context: Context) = File(context.filesDir, "custom_key_sound")
    }
}
