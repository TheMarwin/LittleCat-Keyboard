package com.marwin.littlecatkeyboard.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import com.marwin.littlecatkeyboard.Store
import com.marwin.littlecatkeyboard.core.*
import com.marwin.littlecatkeyboard.ime.KeyboardView
import com.marwin.littlecatkeyboard.ime.Sounds
import java.io.File

/**
 * One screen: setup status on top, a tab per section, that section's options, and a live keyboard preview.
 * Colours are fixed so the selected option is always visible, whatever the phone's dark mode does.
 */
class SettingsActivity : Activity(), KeyboardView.Actions {
    private val ink = 0xFF201C2B.toInt()
    private val soft = 0xFF6B6680.toInt()
    private val accent = 0xFF6C4CF1.toInt()
    private val card = 0xFFECE9F6.toInt()
    private val paper = 0xFFFAF9FD.toInt()

    private lateinit var store: Store
    private lateinit var sounds: Sounds
    private lateinit var setup: LinearLayout
    private lateinit var tabs: LinearLayout
    private lateinit var body: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var preview: KeyboardView
    private var section = "keyboard"

    private val fa get() = @Suppress("DEPRECATION") resources.configuration.locale.language == "fa"
    private fun tr(en: String, persian: String) = if (fa) persian else en
    private val d get() = resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private val font by lazy { Typeface.createFromAsset(assets, "fonts/Vazirmatn-Regular.ttf") }
    private val bold by lazy { Typeface.createFromAsset(assets, "fonts/Vazirmatn-Bold.ttf") }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        store = Store(this)
        sounds = Sounds(this, store)
        if (!store.p.contains("firstDay")) store.put("firstDay", (System.currentTimeMillis() / 86_400_000).toInt())
        section = saved?.getString("section") ?: "keyboard"
        window.statusBarColor = 0xFF2A2733.toInt()

        setup = column()
        tabs = LinearLayout(this)
        body = column().apply { setPadding(dp(16), dp(4), dp(16), dp(24)) }
        scroll = ScrollView(this).apply { addView(body) }
        preview = KeyboardView(this, store, this)
        preview.sound = { sounds.key(it) }
        preview.onPet = { sounds.cat(true) }
        preview.strip = listOf("سلام", "LittleCat", "hello")

        val root = column().apply {
            setBackgroundColor(paper); fitsSystemWindows = true
            layoutDirection = if (fa) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(setup)
        root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(tabs) })
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(preview, LinearLayout.LayoutParams(-1, -2))
        preview.layoutDirection = View.LAYOUT_DIRECTION_LTR
        setContentView(root)
        render()
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putString("section", section) }
    override fun onResume() { super.onResume(); renderSetup(); refreshPreview() }
    override fun onPause() { preview.sleep(); super.onPause() }
    override fun onDestroy() { sounds.release(); super.onDestroy() }
    override fun onWindowFocusChanged(focus: Boolean) { super.onWindowFocusChanged(focus); if (focus) renderSetup() }

    // the preview reacts to touches but types nowhere
    override fun key(key: Key) {
        when (key.code) {
            Code.LANG -> preview.page = if (preview.page == Page.EN) Page.FA else Page.EN
            Code.SYM -> preview.page = Page.SYMBOLS
            Code.SYM2 -> preview.page = Page.SYMBOLS2
            Code.ABC -> preview.page = Page.EN
            Code.EMOJI -> preview.page = Page.EMOJI
            Code.SHIFT -> preview.shift = if (preview.shift == 0) 1 else 0
            else -> {}
        }
    }
    override fun text(s: String) {}
    override fun strip(index: Int) {}
    override fun gesture(path: List<FloatArray>, keys: Map<Char, FloatArray>, keyWidth: Float) {}
    override fun emoji(s: String) {}
    override fun settings() {}
    override fun cursor(direction: Int) {}

    private fun refreshPreview() {
        preview.configure()
        if (preview.page != Page.EN && preview.page != Page.FA) preview.page = Page.FA
        preview.visibility = if (store.bool("showPreview", true)) View.VISIBLE else View.GONE
        sounds.reload()
        preview.wake()
    }
    private fun changed() { refreshPreview(); render() }

    // ── building blocks ──
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun <T : View> add(v: T, to: ViewGroup = body): T {
        to.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        return v
    }
    private fun label(s: String, size: Float = 15f, color: Int = ink, strong: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); typeface = if (strong) bold else font
        setLineSpacing(0f, 1.15f); textDirection = View.TEXT_DIRECTION_FIRST_STRONG
    }
    private fun heading(s: String) = add(label(s, 17f, accent, true))
    private fun note(s: String) = add(label(s, 14f, soft))
    private fun shape(fill: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(fill); setCornerRadius(14 * d); if (stroke != 0) setStroke(dp(2), stroke)
    }
    private fun chip(s: String, selected: Boolean, fill: Int = card, text: Int = ink, onClick: () -> Unit) = label(s, 14f, if (selected) -1 else text, selected).apply {
        gravity = Gravity.CENTER
        background = if (selected) shape(accent) else shape(fill)
        setPadding(dp(14), dp(9), dp(14), dp(9))
        setOnClickListener { onClick() }
    }
    private fun button(s: String, to: ViewGroup = body, f: () -> Unit) = add(chip(s, false, onClick = f), to)

    /** All options visible side by side; the chosen one is filled and ticked. */
    private fun choice(title: String, options: List<String>, selected: Int, fills: List<Int>? = null, pick: (Int) -> Unit) {
        add(label(title, 15f, ink, true))
        val perRow = if (options.maxOf { it.length } > 11) 2 else 3
        options.chunked(perRow).forEachIndexed { r, chunk ->
            val row = LinearLayout(this)
            for (c in 0 until perRow) {
                val i = r * perRow + c
                val v = if (c < chunk.size) {
                    val fill = fills?.getOrNull(i) ?: card
                    val textColor = if (Colors.luma(fill) > 0.5f) ink else -1
                    chip((if (i == selected) "✓ " else "") + chunk[c], i == selected, fill, textColor) { if (i != selected) pick(i) }
                } else View(this)
                row.addView(v, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
            }
            add(row)
        }
    }
    private fun pickString(title: String, key: String, def: String, ids: List<String>, names: List<String>, fills: List<Int>? = null, after: () -> Unit = {}) =
        choice(title, names, ids.indexOf(store.str(key, def)), fills) { store.put(key, ids[it]); after(); changed() }
    private fun pickInt(title: String, key: String, def: Int, names: List<String>) =
        choice(title, names, store.int(key, def)) { store.put(key, it); changed() }

    private fun toggle(title: String, key: String, def: Boolean, after: () -> Unit = {}) = add(Switch(this).apply {
        text = title; textSize = 15f; setTextColor(ink); typeface = font
        setPadding(0, dp(6), 0, dp(6))
        textDirection = if (fa) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        isChecked = store.bool(key, def)
        setOnCheckedChangeListener { _, on -> store.put(key, on); after(); refreshPreview() }
    })
    private fun slider(title: String, key: String, def: Int, min: Int, max: Int) {
        val t = add(label("$title: ${store.int(key, def)}", 15f, ink, true))
        add(SeekBar(this).apply {
            this.max = max - min; progress = store.int(key, def) - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                    if (user) { store.put(key, p + min); t.text = "$title: ${p + min}"; refreshPreview() }
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        })
    }
    private fun ask(title: String, initial: String, multi: Boolean = false, ok: (String) -> Unit) {
        val e = EditText(this).apply { setText(initial); if (!multi) setSingleLine(true) }
        AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("OK") { _, _ -> ok(e.text.toString().trim()) }
            .setNegativeButton(tr("Cancel", "لغو"), null).show()
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ── screen ──
    private fun renderSetup() {
        setup.removeAllViews()
        setup.setPadding(dp(16), dp(10), dp(16), 0)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val selected = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith("$packageName/") == true
        if (!enabled) button(tr("① Enable LittleCat Keyboard", "① فعال‌کردن LittleCat Keyboard"), setup) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        if (enabled && !selected) button(tr("② Select it as your keyboard", "② انتخاب به‌عنوان کیبورد"), setup) { imm.showInputMethodPicker() }
    }

    private fun render() {
        val y = scroll.scrollY
        tabs.removeAllViews(); tabs.setPadding(dp(12), dp(10), dp(12), dp(6))
        listOf(
            "keyboard" to tr("Keyboard", "کیبورد"), "lang" to tr("Languages", "زبان و چینش"), "cat" to tr("Cat", "گربه"),
            "looks" to tr("Cat looks", "ظاهر گربه"), "themes" to tr("Themes", "تم"), "sound" to tr("Sound", "صدا و لرزش"),
            "privacy" to tr("Privacy", "حریم خصوصی"), "about" to tr("More", "بیشتر")
        ).forEach { (id, name) ->
            val v = chip(name, id == section) { section = id; render(); scroll.scrollTo(0, 0) }
            tabs.addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(4); marginEnd = dp(4) })
        }
        body.removeAllViews()
        toggle(tr("Live preview", "پیش‌نمایش زنده"), "showPreview", true)
        when (section) {
            "keyboard" -> keyboardSection()
            "lang" -> languageSection()
            "cat" -> catSection()
            "looks" -> looksSection()
            "themes" -> themeSection()
            "sound" -> soundSection()
            "privacy" -> privacySection()
            else -> moreSection()
        }
        add(EditText(this).apply {
            hint = tr("Type here to try the real keyboard…", "برای امتحان کیبورد اینجا بنویس…"); minLines = 2; setTextColor(ink); setHintTextColor(soft); typeface = font
            // the real keyboard replaces the preview while this field is in use
            setOnFocusChangeListener { _, focus -> preview.visibility = if (!focus && store.bool("showPreview", true)) View.VISIBLE else View.GONE }
        })
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun keyboardSection() {
        heading(tr("Size and shape", "اندازه و شکل"))
        slider(tr("Key height", "ارتفاع کلیدها"), "keyHeight", 52, 40, 70)
        slider(tr("Letter size", "اندازه‌ی حروف"), "textSize", 21, 16, 28)
        slider(tr("Key spacing", "فاصله‌ی کلیدها"), "spacing", 3, 1, 6)
        pickInt(tr("Key shape", "شکل کلید"), "shape", 1, listOf(tr("Square", "گوشه‌تیز"), tr("Rounded", "گرد"), tr("Pill", "کپسولی")))
        toggle(tr("Key borders", "حاشیه‌ی کلیدها"), "borders", true)
        toggle(tr("Number row", "ردیف اعداد"), "numberRow", false)
        heading(tr("Typing", "تایپ"))
        toggle(tr("Key preview", "پیش‌نمایش حرف"), "preview", true)
        toggle(tr("Suggestions", "پیشنهاد کلمه"), "suggest", true)
        toggle(tr("Autocorrect", "تصحیح خودکار"), "autocorrect", true)
        toggle(tr("Auto capitals", "حرف بزرگ خودکار"), "autoCap", true)
        toggle(tr("Double space types a full stop", "دو بار فاصله = نقطه"), "doubleSpace", true)
        toggle(tr("Swipe typing (experimental)", "تایپ کشیدنی (آزمایشی)"), "gesture", true)
        slider(tr("Long-press delay (ms)", "زمان نگه‌داشتن کلید (میلی‌ثانیه)"), "longPress", 320, 150, 700)
        note(tr("Slide on the space bar to move the cursor. Long-press the comma for settings.", "با کشیدن روی کلید فاصله مکان‌نما جابه‌جا می‌شه. نگه‌داشتن ویرگول تنظیمات رو باز می‌کنه."))
    }

    private fun languageSection() {
        fun keepOne(other: String) { if (!store.bool("en", true) && !store.bool("fa", true)) { store.put(other, true); render() } }
        toggle("English", "en", true) { keepOne("en") }
        toggle("فارسی", "fa", true) { keepOne("fa") }
        pickString(tr("Start with", "زبان شروع"), "lang", "en", listOf("en", "fa"), listOf("English", "فارسی"))
        pickString(tr("Persian layout", "چینش فارسی"), "layoutFa", "standard", Layouts.FA_LAYOUTS.keys.toList(), Layouts.FA_LAYOUTS.values.map { it.first }) { preview.page = Page.FA }
        pickString(tr("English layout", "چینش انگلیسی"), "layoutEn", "qwerty", Layouts.EN_LAYOUTS.keys.toList(), Layouts.EN_LAYOUTS.values.map { it.first }) { preview.page = Page.EN }
    }

    private fun catSection() {
        toggle(tr("Show the cat", "نمایش گربه"), "showCat", true)
        pickString(tr("Style", "حالت گربه"), "catStyle", "classic", listOf("classic", "mini"), listOf(tr("Full cat", "گربه‌ی کامل"), tr("Peeking head", "فقط کله (رفرنس)"))) {
            store.put("catPos", if (store.str("catStyle", "classic") == "mini") 85 else 50)
        }
        slider(tr("Size (%)", "اندازه (٪)"), "catScale", 100, 60, 150)
        slider(tr("Position (0 left – 100 right)", "جای گربه (۰ چپ تا ۱۰۰ راست)"), "catPos", if (store.str("catStyle", "classic") == "mini") 85 else 50, 0, 100)
        note(tr("You can also drag the cat with your finger.", "خود گربه رو هم می‌تونی با انگشت بکشی و جابه‌جا کنی."))
        toggle(tr("Transparent background", "پس‌زمینه‌ی شفاف پشت گربه"), "transparent", true)
        toggle(tr("Outline so a dark cat stays visible", "خط دور برای دیده‌شدن گربه‌ی تیره"), "halo", true)
        toggle(tr("Paw print on the pressed key", "رد پنجه روی کلید"), "pawPrints", true)
        slider(tr("Arm opacity over keys (%)", "پررنگی دست‌ها روی کلیدها (٪)"), "armAlpha", 100, 30, 100)
        heading(tr("Behaviour", "رفتار"))
        toggle(tr("Animations", "انیمیشن"), "animate", true)
        choice(tr("Personality", "شخصیت"), listOf(tr("Lazy", "تنبل"), tr("Playful", "بازیگوش"), tr("Curious", "کنجکاو"), tr("Professional", "حرفه‌ای"), tr("Chaotic", "آشوبگر")), store.int("personality", 1)) {
            store.put("personality", it)
            if (!store.incognito) store.put("seenPersonalities", store.int("seenPersonalities", 2) or (1 shl it))
            changed()
        }
        pickInt(tr("Plays on its own", "بازیگوشی خودش"), "frequency", 2, listOf(tr("Off", "خاموش"), tr("Rarely", "کم"), tr("Sometimes", "گاهی"), tr("Often", "زیاد")))
        slider(tr("Falls asleep after (seconds)", "خواب بعد از (ثانیه)"), "sleepAfter", 45, 10, 180)
    }

    private fun looksSection() {
        val coats = Coat.PRESETS.keys.toList() + "custom"
        val names = listOf(tr("Black", "مشکی"), tr("Siamese", "سیامی"), tr("Orange", "نارنجی"), tr("White", "سفید"), tr("Grey", "خاکستری"), tr("Calico", "سه‌رنگ"), tr("Custom", "دلخواه"))
        choice(tr("Coat", "رنگ گربه"), names, coats.indexOf(store.str("coat", "black")), Coat.PRESETS.values.map { it.fur } + card) {
            if (coats[it] == "custom") store.setCustomCoat(store.coat) else store.put("coat", coats[it])
            store.count("custom"); changed()
        }
        heading(tr("Colour by colour", "رنگ هر قسمت"))
        val parts = listOf(tr("Fur", "مو"), tr("Belly", "شکم"), tr("Inner ear", "داخل گوش"), tr("Tail tip", "نوک دم"), tr("Paws and ears", "پنجه و گوش"), tr("Eyes", "چشم"), tr("Nose", "بینی"))
        val c = store.coat
        val values = intArrayOf(c.fur, c.belly, c.earInner, c.tailTip, c.points, c.eye, c.nose)
        parts.forEachIndexed { i, part ->
            swatch(part, values[i]) { v ->
                values[i] = v
                store.setCustomCoat(Coat(values[0], values[1], values[2], values[3], values[4], values[5], values[6], c.patches))
                store.count("custom")
            }
        }
        heading(tr("Accessories", "اکسسوری"))
        fun part(title: String, key: String, ids: List<String>, names: List<String>) =
            choice(title, names, ids.indexOf(store.str(key, "none"))) { store.put(key, ids[it]); store.count("custom"); changed() }
        val none = tr("None", "هیچی")
        part(tr("Hat", "کلاه"), "hat", Outfit.HATS, listOf(none, tr("Party", "تولد"), tr("Beanie", "بافتنی"), tr("Crown", "تاج"), tr("Santa", "بابانوئل"), tr("Bow", "پاپیون")))
        part(tr("Glasses", "عینک"), "glasses", Outfit.GLASSES, listOf(none, tr("Round", "گرد"), tr("Sun", "آفتابی"), tr("Heart", "قلبی")))
        part(tr("Neck", "گردن"), "neck", Outfit.NECKS, listOf(none, tr("Scarf", "شال"), tr("Bow tie", "پاپیون"), tr("Collar", "قلاده")))
        part(tr("Clothes", "لباس"), "cloth", Outfit.CLOTHES, listOf(none, tr("T-shirt", "تیشرت"), tr("Stripes", "راه‌راه"), tr("Hoodie", "هودی")))
        swatch(tr("Accessory colour", "رنگ اکسسوری"), store.outfit.color) { store.put("accColor", it) }

        heading(tr("Saved characters", "شخصیت‌های ذخیره‌شده"))
        button(tr("Save current look", "ذخیره‌ی ظاهر فعلی")) { ask(tr("Name", "نام"), "") { store.saveLook(it); render() } }
        for (name in store.lookNames()) button("🐱 $name") {
            val options = arrayOf(tr("Use", "استفاده"), tr("Rename", "تغییر نام"), tr("Delete", "حذف"))
            AlertDialog.Builder(this).setTitle(name).setItems(options) { _, i ->
                when (i) { 0 -> { store.useLook(name); changed() }; 1 -> ask(options[1], name) { store.renameLook(name, it); render() }; else -> { store.deleteLook(name); render() } }
            }.show()
        }
        button(tr("Export (copy)", "خروجی (کپی)")) {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("LittleCat", store.export("My cat")))
            toast(tr("Copied", "کپی شد"))
        }
        button(tr("Import (paste)", "ورود (پیست)")) {
            ask(tr("Paste the character file", "متن فایل شخصیت رو بچسبون"), "", multi = true) {
                if (store.apply(it)) changed() else toast(tr("Not a valid LittleCat character", "فایل معتبر نیست"))
            }
        }
    }

    /** A colour button showing the current colour; opens a palette with an optional #rrggbb field. */
    private fun swatch(title: String, current: Int, ok: (Int) -> Unit) {
        add(chip(title, false, current, if (Colors.luma(current) > 0.5f) ink else -1) {
            val palette = listOf("#0b0b0d", "#ffffff", "#8d9099", "#e8913a", "#eadcc6", "#4b3a34", "#e5546e", "#ff8fa6", "#f2c33d", "#c9e834",
                "#4caf50", "#69b4ee", "#3b7ded", "#6c4cf1", "#b57edc", "#2a2733", "#f6dfeb", "#f1e6d2", "#101114", "#d62f3a")
            val box = column().apply { setPadding(dp(16), dp(8), dp(16), dp(8)) }
            val dialog = AlertDialog.Builder(this).setTitle(title).setView(box)
                .setNeutralButton("#rrggbb") { _, _ ->
                    ask(title, Colors.hex(current)) { if (Colors.isHex(it)) { ok(Colors.parse(it)); changed() } else toast(tr("Use #rrggbb", "فرمت #rrggbb")) }
                }.create()
            for (row in palette.chunked(5)) {
                val line = LinearLayout(this)
                for (hex in row) line.addView(View(this).apply {
                    background = shape(Colors.parse(hex), 0x55888888)
                    setOnClickListener { dialog.dismiss(); ok(Colors.parse(hex)); changed() }
                }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
                box.addView(line)
            }
            dialog.show()
        })
    }

    private fun themeSection() {
        val ids = Theme.ALL.map { it.id } + "custom"
        val names = Theme.ALL.map { it.title } + tr("Custom", "دلخواه")
        choice(tr("Theme", "تم"), names, ids.indexOf(store.str("theme", "signature")), Theme.ALL.map { it.key } + card) { store.put("theme", ids[it]); store.count("themes"); changed() }
        heading(tr("Your own colours", "رنگ دلخواه"))
        listOf(Triple("themeBg", tr("Background", "پس‌زمینه"), 0xFF2A2733.toInt()), Triple("themeKey", tr("Keys", "کلیدها"), 0xFF3A3646.toInt()), Triple("themeText", tr("Text", "نوشته"), -1))
            .forEach { (key, name, def) -> swatch(name, store.int(key, def)) { store.put(key, it); store.put("theme", "custom"); store.count("themes") } }
    }

    private fun soundSection() {
        heading(tr("Key sound", "صدای کلید"))
        toggle(tr("Sounds", "صدا"), "sound", false)
        note(tr("Silent while the phone is on silent or vibrate.", "وقتی گوشی روی سایلنت یا ویبره باشه صدایی پخش نمی‌شه."))
        val ids = Sounds.KEY_SOUNDS + "custom"
        val names = listOf(tr("Mechanical", "مکانیکی"), tr("Soft", "نرم"), tr("Classic", "کلاسیک"), tr("Pop", "پاپ"), tr("Wood", "چوبی"), tr("Typewriter", "ماشین تحریر"), tr("Bubble", "حباب"), tr("My file", "فایل خودم"))
        choice(tr("Sound", "نوع صدا"), names, ids.indexOf(store.str("keySoundName", "click_soft"))) {
            if (ids[it] == "custom" && !Sounds.customFile(this).exists()) importSound()
            else { store.put("keySoundName", ids[it]); render(); sounds.key(KeyKind.LETTER) }
        }
        button(tr("Choose my own sound file", "انتخاب فایل صدای خودم")) { importSound() }
        slider(tr("Pitch (%)", "زیر و بمی (٪)"), "soundPitch", 100, 50, 200)
        slider(tr("Keyboard volume", "صدای کیبورد"), "volKeys", 60, 0, 100)
        slider(tr("Master volume", "صدای کلی"), "volMaster", 70, 0, 100)
        toggle(tr("Deeper sound for space, delete, enter", "صدای بم‌تر برای فاصله، پاک‌کن و اینتر"), "specialPitch", true)
        button(tr("▶ Test", "▶ امتحان صدا")) { if (!store.bool("sound", false)) toast(tr("Turn sounds on first", "اول صدا رو روشن کن")) else sounds.key(KeyKind.LETTER) }
        heading(tr("Cat", "گربه"))
        toggle(tr("Purr when petted", "خُرخُر موقع نوازش"), "catSound", true)
        slider(tr("Cat volume", "صدای گربه"), "volCat", 60, 0, 100)
        heading(tr("Vibration", "لرزش"))
        toggle(tr("Vibrate on key press", "لرزش هنگام تایپ"), "vibrate", true)
        slider(tr("Vibration length in ms (0 = phone default)", "طول لرزش به میلی‌ثانیه (۰ = پیش‌فرض گوشی)"), "vibrationMs", 0, 0, 60)
    }

    private fun importSound() {
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*")
        runCatching { startActivityForResult(pick, 1) }.onFailure { toast(tr("No file picker found", "انتخابگر فایل پیدا نشد")) }
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        val uri = data?.data ?: return
        if (request != 1 || result != RESULT_OK) return
        val bytes = runCatching {
            contentResolver.openInputStream(uri)!!.use { input ->
                val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
                while (out.size() <= 500_000) { val n = input.read(buffer); if (n < 0) break; out.write(buffer, 0, n) }
                out.toByteArray()
            }
        }.getOrNull()
        if (bytes == null || bytes.isEmpty() || bytes.size > 500_000) { toast(tr("Pick a short sound under 500 KB", "یک صدای کوتاه زیر ۵۰۰ کیلوبایت انتخاب کن")); return }
        Sounds.customFile(this).writeBytes(bytes)
        store.put("keySoundName", "custom"); store.put("sound", true)
        changed()
    }

    private fun privacySection() {
        note(tr(
            "• No internet permission: nothing you type can leave through this app. The only permission is vibration.\n• Typed text is never logged or saved.\n• Password fields: no suggestions, correction, learning or key preview.\n• Word learning is off unless you turn it on.\n• The clipboard is read only when you tap its button.\n• Recent emoji are kept on this phone (not in password fields or incognito).",
            "• دسترسی اینترنت نداره: هیچ‌چیزی که تایپ می‌کنی از این برنامه بیرون نمی‌ره. تنها مجوزش لرزشه.\n• متن تایپ‌شده لاگ یا ذخیره نمی‌شه.\n• فیلد رمز: بدون پیشنهاد، تصحیح، یادگیری و پیش‌نمایش.\n• یادگیری کلمه خاموشه مگر خودت روشنش کنی.\n• کلیپ‌بورد فقط وقتی دکمه‌اش رو بزنی خونده می‌شه.\n• ایموجی‌های اخیر روی همین گوشی می‌مونن (نه در فیلد رمز و حالت ناشناس)."
        ))
        toggle(tr("Incognito mode", "حالت ناشناس"), "incognito", false)
        toggle(tr("Learn my words (on this phone only)", "یادگیری کلمه‌هام (فقط روی همین گوشی)"), "learn", false)
        button(tr("Delete learned words", "پاک‌کردن کلمه‌های یادگرفته")) { File(filesDir, "learned.tsv").delete(); toast(tr("Deleted", "پاک شد")) }
        button(tr("Delete recent emoji", "پاک‌کردن ایموجی‌های اخیر")) { store.put("recentEmoji", ""); toast(tr("Deleted", "پاک شد")) }
    }

    private fun moreSection() {
        heading(tr("Achievements", "دستاوردها"))
        val keys = store.int("n_keys", 0)
        val days = (System.currentTimeMillis() / 86_400_000).toInt() - store.int("firstDay", 0)
        listOf(
            tr("First day together", "اولین روز با هم") to (days >= 1),
            tr("First 100 key presses", "۱۰۰ کلید اول") to (keys >= 100),
            tr("First 1,000 key presses", "۱۰۰۰ کلید اول") to (keys >= 1000),
            tr("First customization", "اولین شخصی‌سازی") to (store.int("n_custom", 0) > 0),
            tr("First petting", "اولین نوازش") to (store.int("n_pets", 0) > 0),
            tr("First theme change", "اولین تغییر تم") to (store.int("n_themes", 0) > 0),
            tr("Met every personality", "همه‌ی شخصیت‌ها") to (store.int("seenPersonalities", 2) == 31)
        ).forEach { (name, done) -> note((if (done) "✅  " else "⬜  ") + name) }
        heading(tr("About", "درباره"))
        note("LittleCat Keyboard 0.2.0\n© 2026 MarwinVPN (TheMarwin) · MIT\nCharacter art: github.com/TheMarwin/LittleCat\nWord frequencies: wordfreq by Robyn Speer (CC BY-SA 4.0)\nEmoji list: unicode-emoji-json (MIT)\nFont: Vazirmatn by Saber Rastikerdar (SIL OFL 1.1)\n@MarwinVPN")
    }
}
