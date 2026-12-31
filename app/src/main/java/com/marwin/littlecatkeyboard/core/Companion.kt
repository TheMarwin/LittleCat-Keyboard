package com.marwin.littlecatkeyboard.core

enum class Mood { HAPPY, SLEEPY, CURIOUS, PLAYFUL, RELAXED, EXCITED, ANNOYED }
enum class Activity { NONE, LOOK, YAWN, STRETCH, YARN, BUTTERFLY, WALK, SLEEP }

/** walk/play = relative eagerness, speed = paw spring stiffness, sleepFactor multiplies the sleep delay. */
enum class Personality(val idleGap: Float, val walk: Int, val play: Int, val speed: Float, val sleepFactor: Float) {
    LAZY(16f, 1, 1, 300f, 0.5f),
    PLAYFUL(7f, 2, 5, 520f, 1.2f),
    CURIOUS(9f, 4, 2, 430f, 1f),
    PROFESSIONAL(24f, 0, 0, 420f, 1f),
    CHAOTIC(4f, 4, 4, 640f, 1.4f)
}

/** Decides what the cat does. It only ever sees timestamps and the kind of key, never text. */
class Companion(private val random: () -> Float = { Math.random().toFloat() }) {
    var personality = Personality.PLAYFUL
    /** 0 = off, 1 rarely, 2 sometimes, 3 often */
    var frequency = 2
    var sleepAfter = 45f
    var activity = Activity.NONE; private set
    var activityTime = 0f; private set
    var mood = Mood.RELAXED; private set
    var idle = 0f; private set
    /** key presses per second, decaying */
    var rate = 0f; private set
    private var nextAct = 6f
    private var pets = 0f
    private var happy = 0f
    private var curious = 0f

    val rapid get() = rate > 4f

    fun key() {
        if (activity == Activity.SLEEP) curious = 1f
        activity = Activity.NONE; idle = 0f; rate += 1f
        nextAct = gap()
    }
    fun languageChanged() { curious = 2.5f }
    fun pet() {
        idle = 0f; activity = Activity.NONE
        pets += 1f; happy = 3f
    }

    fun duration(a: Activity) = when (a) {
        Activity.LOOK -> 3f; Activity.YAWN -> 1.8f; Activity.STRETCH -> 2f
        Activity.YARN -> 5f; Activity.BUTTERFLY -> 6f; Activity.WALK -> 6f
        else -> Float.MAX_VALUE
    }

    fun tick(dt: Float) {
        idle += dt
        rate *= Math.exp(-dt / 1.0).toFloat()
        pets = maxOf(0f, pets - dt * 0.6f)
        happy -= dt; curious -= dt
        if (activity != Activity.NONE) {
            activityTime += dt
            if (activityTime >= duration(activity)) { activity = Activity.NONE; nextAct = idle + gap() }
        }
        if (activity != Activity.SLEEP && idle >= sleepAfter * personality.sleepFactor) start(Activity.SLEEP)
        else if (activity == Activity.NONE && frequency > 0 && idle >= nextAct) start(pick())
        mood = when {
            pets > 6f -> Mood.ANNOYED
            happy > 0 -> Mood.HAPPY
            activity == Activity.SLEEP || idle > sleepAfter * personality.sleepFactor * 0.7f -> Mood.SLEEPY
            curious > 0 -> Mood.CURIOUS
            rapid -> Mood.EXCITED
            activity == Activity.YARN || activity == Activity.BUTTERFLY -> Mood.PLAYFUL
            else -> Mood.RELAXED
        }
    }

    fun start(a: Activity) { activity = a; activityTime = 0f }
    private fun gap() = personality.idleGap * (if (frequency == 1) 2.5f else if (frequency == 3) 0.6f else 1f) * (0.7f + random() * 0.6f)
    private fun pick(): Activity {
        val bag = ArrayList<Activity>()
        repeat(3) { bag.add(Activity.LOOK) }
        bag.add(Activity.YAWN); bag.add(Activity.STRETCH)
        repeat(personality.walk) { bag.add(Activity.WALK) }
        repeat(personality.play) { bag.add(Activity.YARN); bag.add(Activity.BUTTERFLY) }
        return bag[(random() * bag.size).toInt().coerceIn(0, bag.size - 1)]
    }
}
