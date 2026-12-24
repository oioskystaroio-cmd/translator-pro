package com.mortada.translatorpro

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Space
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val pool = Executors.newSingleThreadExecutor()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var rate = 1f
    private var pitch = 1f
    private var fontSize = 17f
    private lateinit var inp: EditText
    private lateinit var out: TextView
    private lateinit var status: TextView
    private lateinit var fromSp: Spinner
    private lateinit var toSp: Spinner
    private lateinit var mainPage: ScrollView
    private lateinit var setPage: ScrollView
    private lateinit var counters: TextView
    private lateinit var preview: ImageView
    private val langCodes = listOf("ar","en","fr","de","es","tr","fa","ur","ru","zh","ja","hi")
    private val langNames = listOf("العربية","English","Français","Deutsch","Español","Türkçe","فارسی","اردو","Русский","中文","日本語","हिन्दी")
    private val blue = Color.parseColor("#1673E6")
    private val dark = Color.parseColor("#111827")

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }
    private fun TextView.size(v: Float) {
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, v)
    }
    private fun bg(c1: String, c2: String, r: Int): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(c1), Color.parseColor(c2))
        )
        g.cornerRadius = dp(r).toFloat()
        return g
    }
    private fun label(t: String, s: Float, c: Int): TextView {
        val v = TextView(this)
        v.text = t
        v.size(s)
        v.setTextColor(c)
        v.setTypeface(v.typeface, Typeface.BOLD)
        return v
    }
    private fun pill(t: String, click: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.size(14f)
        b.setTextColor(dark)
        b.isAllCaps = false
        b.setTypeface(b.typeface, Typeface.BOLD)
        b.background = bg("#FFFFFF", "#FFFFFF", 99)
        b.stateListAnimator = null
        val lp = LinearLayout.LayoutParams(0, dp(48), 1f)
        lp.setMargins(dp(4), dp(4), dp(4), dp(4))
        b.layoutParams = lp
        b.setOnClickListener { click() }
        return b
    }
    private fun row(vararg b: Button): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        for (x in b) r.addView(x)
        return r
    }
    private fun card(title: String): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = bg("#FFFFFF", "#FFFFFF", 18)
        c.setPadding(dp(14), dp(12), dp(14), dp(12))
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(0, 0, 0, dp(10))
        c.layoutParams = lp
        c.addView(label(title, 15f, blue))
        return c
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        tts = TextToSpeech(this, this)
        PDFBoxResourceLoader.init(this)
        val root = FrameLayout(this)
        root.background = bg("#FBFDFF", "#EEF6FF", 0)
        mainPage = buildMain()
        setPage = buildSettings()
        setPage.visibility = View.GONE
        root.addView(mainPage)
        root.addView(setPage)
        setContentView(root)
    }

    private fun buildMain(): ScrollView {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(10), dp(16), dp(18))
        val top = FrameLayout(this)
        val title = label("مترجم برو", 36f, blue)
        title.gravity = Gravity.CENTER
        title.layoutParams = FrameLayout.LayoutParams(-1, -2)
        top.addView(title)
        val gear = Button(this)
        gear.text = "⚙️"
        gear.size(15f)
        gear.background = bg("#FFFFFF", "#DBEAFE", 99)
        gear.stateListAnimator = null
        gear.layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.START)
        gear.setOnClickListener {
            updateCounters()
            mainPage.visibility = View.GONE
            setPage.visibility = View.VISIBLE
        }
        top.addView(gear)
        col.addView(top)
        val sub = label("ترجمة • قاموس • صوت • صورة • ملف", 12f, Color.GRAY)
        sub.gravity = Gravity.CENTER
        sub.setPadding(0, 0, 0, dp(12))
        col.addView(sub)
        val langRow = LinearLayout(this)
        langRow.orientation = LinearLayout.HORIZONTAL
        langRow.gravity = Gravity.CENTER_VERTICAL
        langRow.background = bg("#FFFFFF", "#FFFFFF", 18)
        langRow.setPadding(dp(6), dp(4), dp(6), dp(4))
        fromSp = Spinner(this)
        fromSp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, langNames)
        fromSp.layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
        toSp = Spinner(this)
        toSp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, langNames)
        toSp.layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
        toSp.setSelection(1)
        langRow.addView(fromSp)
        val swapBtn = Button(this)
        swapBtn.text = "⇄"
        swapBtn.size(19f)
        swapBtn.setTextColor(blue)
        swapBtn.background = bg("#FFFFFF", "#BFDBFE", 99)
        swapBtn.stateListAnimator = null
        swapBtn.layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
        swapBtn.setOnClickListener { swap() }
        langRow.addView(swapBtn)
        langRow.addView(toSp)
        col.addView(langRow)
        inp = EditText(this)
        inp.setText("كيف الحال")
        inp.hint = "اكتب النص هنا..."
        inp.size(fontSize)
        inp.setTextColor(dark)
        inp.gravity = Gravity.TOP or Gravity.START
        inp.background = bg("#FFFFFF", "#EEF6FF", 20)
        inp.setPadding(dp(16), dp(14), dp(16), dp(14))
        val inpLp = LinearLayout.LayoutParams(-1, dp(150))
        inpLp.setMargins(0, dp(10), 0, 0)
        inp.layoutParams = inpLp
        col.addView(inp)
        col.addView(row(
            pill("مسح ✕") { inp.setText(""); out.text = "" },
            pill("لصق 📋") { paste() },
            pill("صوت 🎤") { voice() }
        ))
        col.addView(row(
            pill("قاموس 📖") { dictionary() },
            pill("ملف 📄") { pick("*/*", 2) },
            pill("صورة 🖼️") { pick("image/*", 3) }
        ))
        preview = ImageView(this)
        preview.visibility = View.GONE
        preview.adjustViewBounds = true
        preview.layoutParams = LinearLayout.LayoutParams(-1, dp(180))
        col.addView(preview)
        status = label("", 12f, blue)
        status.gravity = Gravity.CENTER
        status.setPadding(0, dp(5), 0, dp(5))
        col.addView(status)
        val trBtn = Button(this)
        trBtn.text = "ترجمة"
        trBtn.size(20f)
        trBtn.setTextColor(Color.WHITE)
        trBtn.isAllCaps = false
        trBtn.setTypeface(trBtn.typeface, Typeface.BOLD)
        val trBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#1A86FF"), Color.parseColor("#075FE0"))
        )
        trBg.cornerRadius = dp(99).toFloat()
        trBtn.background = trBg
        trBtn.stateListAnimator = null
        trBtn.layoutParams = LinearLayout.LayoutParams(-1, dp(56))
        trBtn.setOnClickListener { translate() }
        col.addView(trBtn)
        out = label("", fontSize, dark)
        out.background = bg("#DCECFF", "#BFDBFE", 20)
        out.setPadding(dp(16), dp(14), dp(16), dp(14))
        out.setTextIsSelectable(true)
        val outLp = LinearLayout.LayoutParams(-1, dp(150))
        outLp.setMargins(0, dp(10), 0, 0)
        out.layoutParams = outLp
        col.addView(out)
        col.addView(row(
            pill("مشاركة 🔗") { share() },
            pill("نسخ 📄") { copy() },
            pill("نطق 🔊") { speak() }
        ))
        val foot = label("مرتضى العصفور", 13f, Color.GRAY)
        foot.gravity = Gravity.CENTER
        foot.setPadding(0, dp(12), 0, 0)
        col.addView(foot)
        val sv = ScrollView(this)
        sv.addView(col)
        return sv
    }

    private fun seek(min: Int, max: Int, start: Int, change: (Int) -> Unit): SeekBar {
        val bar = SeekBar(this)
        bar.max = max - min
        bar.progress = start - min
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b: SeekBar?, p: Int, u: Boolean) {
                change(p + min)
            }
            override fun onStartTrackingTouch(b: SeekBar?) {}
            override fun onStopTrackingTouch(b: SeekBar?) {}
        })
        return bar
    }

    private fun buildSettings(): ScrollView {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(12), dp(16), dp(18))
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val back = Button(this)
        back.text = "➜"
        back.size(17f)
        back.setTextColor(blue)
        back.background = bg("#FFFFFF", "#DBEAFE", 99)
        back.stateListAnimator = null
        back.layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        back.setOnClickListener {
            setPage.visibility = View.GONE
            mainPage.visibility = View.VISIBLE
        }
        head.addView(back)
        head.addView(label("  ⚙️ الإعدادات", 19f, blue))
        col.addView(head)
        val sp = Space(this)
        sp.layoutParams = LinearLayout.LayoutParams(-1, dp(12))
        col.addView(sp)
        val c1 = card("📊 عداد النص")
        counters = label("", 14f, dark)
        c1.addView(counters)
        col.addView(c1)
        val c2 = card("🔤 الخط")
        val fsLabel = label("حجم الخط: 17", 13f, dark)
        c2.addView(fsLabel)
        c2.addView(seek(13, 28, 17) {
            fontSize = it.toFloat()
            fsLabel.text = "حجم الخط: " + it
            inp.size(fontSize)
            out.size(fontSize)
        })
        col.addView(c2)
        val c3 = card("🔊 تحكم الصوت")
        val rLabel = label("السرعة: 1.0", 13f, dark)
        c3.addView(rLabel)
        c3.addView(seek(5, 20, 10) {
            rate = it / 10f
            rLabel.text = "السرعة: " + rate
        })
        val pLabel = label("الحدة: 1.0", 13f, dark)
        c3.addView(pLabel)
        c3.addView(seek(5, 20, 10) {
            pitch = it / 10f
            pLabel.text = "الحدة: " + pitch
        })
        c3.addView(row(pill("▶️ تجربة الصوت") { speak() }))
        col.addView(c3)
        val c4 = card("📁 الملفات")
        c4.addView(row(
            pill("رفع ملف") {
                setPage.visibility = View.GONE
                mainPage.visibility = View.VISIBLE
                pick("*/*", 2)
            },
            pill("رفع صورة") {
                setPage.visibility = View.GONE
                mainPage.visibility = View.VISIBLE
                pick("image/*", 3)
            }
        ))
        c4.addView(row(
            pill("نسخ النتيجة") { copy() },
            pill("مشاركة") { share() }
        ))
        col.addView(c4)
        val c5 = card("✨ مميزات")
        val hist = label("", 13f, dark)
        c5.addView(row(
            pill("🕘 السجل") {
                hist.text = getSharedPreferences("app", 0).getString("hist", "السجل فارغ")
            },
            pill("⇄ تبديل اللغات") { swap() }
        ))
        c5.addView(hist)
        col.addView(c5)
        val c6 = card("🛠️ أدوات تطوير")
        val dev = label("", 13f, dark)
        c6.addView(row(
            pill("فحص الأزرار") {
                dev.text = "النطق جاهز: " + ttsReady + "\nالإصدار: 3.3 أصلي"
            },
            pill("مسح البيانات") {
                getSharedPreferences("app", 0).edit().clear().apply()
                toast("تم المسح ✓")
            }
        ))
        c6.addView(dev)
        col.addView(c6)
        val c7 = card("ℹ️ حول التطبيق")
        c7.addView(label("مترجم برو - الإصدار 3.3\nترجمة وقاموس وصوت وصورة وملفات Word و PDF\nتطوير: مرتضى العصفور", 13f, dark))
        col.addView(c7)
        val sv = ScrollView(this)
        sv.background = bg("#FBFDFF", "#EEF6FF", 0)
        sv.addView(col)
        return sv
    }

    private fun updateCounters() {
        val t = inp.text.toString()
        val words = if (t.isBlank()) 0 else t.trim().split(Regex("\\s+")).size
        val lines = if (t.isEmpty()) 0 else t.split("\n").size
        var sents = 0
        for (ch in t) if (ch == '.' || ch == '!' || ch == '؟' || ch == '?') sents++
        counters.text = "حرف: " + t.length + "    كلمة: " + words + "\nسطر: " + lines + "    جملة: " + sents
    }
    private fun toast(t: String) {
        Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    }
    private fun msg(t: String) {
        runOnUiThread { status.text = t }
    }
    private fun fromCode(): String {
        return langCodes[fromSp.selectedItemPosition]
    }
    private fun toCode(): String {
        return langCodes[toSp.selectedItemPosition]
    }
    private fun swap() {
        val a = fromSp.selectedItemPosition
        fromSp.setSelection(toSp.selectedItemPosition)
        toSp.setSelection(a)
        val b = inp.text.toString()
        inp.setText(out.text)
        out.text = b
    }
    private fun paste() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        if (clip != null && clip.itemCount > 0) {
            inp.setText(clip.getItemAt(0).coerceToText(this))
            translate()
        }
    }
    private fun copy() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("t", out.text))
        toast("تم النسخ ✓")
    }
    private fun share() {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, out.text.toString())
        startActivity(Intent.createChooser(i, "مشاركة"))
    }
    private fun pick(type: String, code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.type = type
        i.addCategory(Intent.CATEGORY_OPENABLE)
        try {
            startActivityForResult(i, code)
        } catch (e: Exception) {
            val j = Intent(Intent.ACTION_GET_CONTENT)
            j.type = type
            j.addCategory(Intent.CATEGORY_OPENABLE)
            startActivityForResult(j, code)
        }
    }
    private fun voice() {
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (fromCode() == "ar") "ar-IQ" else "en-US")
            startActivityForResult(i, 1)
        } catch (e: Exception) {
            toast("الصوت غير متوفر بالجهاز")
        }
    }

    private fun httpGet(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        if (c.responseCode !in 200..299) throw Exception("HTTP " + c.responseCode)
        return c.inputStream.bufferedReader().readText()
    }
    private fun trGoogle(t: String, f: String, to: String): String {
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=" + f + "&tl=" + to + "&dt=t&q=" + URLEncoder.encode(t, "UTF-8")
        val parts = JSONArray(httpGet(url)).getJSONArray(0)
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            sb.append(parts.getJSONArray(i).optString(0))
        }
        return sb.toString()
    }
    private fun trLingva(t: String, f: String, to: String): String {
        val url = "https://lingva.ml/api/v1/" + f + "/" + to + "/" + URLEncoder.encode(t, "UTF-8")
        return JSONObject(httpGet(url)).getString("translation")
    }
    private fun trMyMemory(t: String, f: String, to: String): String {
        val url = "https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(t, "UTF-8") + "&langpair=" + f + "|" + to
        val j = JSONObject(httpGet(url))
        if (j.optInt("responseStatus") != 200) throw Exception("MyMemory " + j.optInt("responseStatus"))
        return j.getJSONObject("responseData").getString("translatedText")
    }
    private fun trChunk(t: String, f: String, to: String): String {
        try {
            val r = trGoogle(t, f, to)
            if (r.isNotBlank() && r.trim() != t.trim()) return r
        } catch (e: Exception) {}
        try {
            val r = trLingva(t, f, to)
            if (r.isNotBlank() && r.trim() != t.trim()) return r
        } catch (e: Exception) {}
        val r = trMyMemory(t, f, to)
        if (r.isBlank()) throw Exception("كل محركات الترجمة فشلت")
        return r
    }
    private fun isArabic(t: String): Boolean {
        for (ch in t) if (ch in '\u0600'..'\u06FF') return true
        return false
    }
    private fun translate() {
        val t = inp.text.toString().trim()
        if (t.isEmpty()) {
            toast("اكتب نص أولاً")
            return
        }
        var f = fromCode()
        var to = toCode()
        if (isArabic(t) && to == "ar") {
            f = "ar"
            to = if (fromCode() == "ar") "en" else fromCode()
        }
        if (!isArabic(t) && f == "en" && to == "en") {
            to = "ar"
        }
        if (f == to) {
            toast("اختار لغة ثانية للترجمة")
            return
        }
        msg("جاري الترجمة من " + f + " إلى " + to + "...")
        pool.execute {
            try {
                val res = t.chunked(900).joinToString(" ") { trChunk(it, f, to) }
                runOnUiThread {
                    out.text = res
                    status.text = "تمت الترجمة ✓"
                    val p = getSharedPreferences("app", 0)
                    val old = p.getString("hist", "") ?: ""
                    val h = (t + " ← " + res + "\n" + old).lines().take(20).joinToString("\n")
                    p.edit().putString("hist", h).apply()
                }
            } catch (e: Exception) {
                msg("فشلت الترجمة: " + (e.message ?: "تأكد من الإنترنت"))
            }
        }
    }
    private fun dictionary() {
        val w = inp.text.toString().trim().split(Regex("\\s+")).firstOrNull()
        if (w == null) return
        msg("جاري البحث بالقاموس...")
        pool.execute {
            try {
                val en = if (isArabic(w)) trChunk(w, "ar", "en").split(Regex("\\s+")).first() else w
                val url = "https://api.dictionaryapi.dev/api/v2/entries/en/" + URLEncoder.encode(en, "UTF-8")
                val j = JSONArray(httpGet(url)).getJSONObject(0)
                val sb = StringBuilder()
                sb.append(j.getString("word")).append("\n")
                val ms = j.getJSONArray("meanings")
                for (i in 0 until ms.length()) {
                    val m = ms.getJSONObject(i)
                    sb.append(m.getString("partOfSpeech")).append(": ")
                    val ds = m.getJSONArray("definitions")
                    for (k in 0 until minOf(3, ds.length())) {
                        sb.append(ds.getJSONObject(k).getString("definition")).append("؛ ")
                    }
                    sb.append("\n")
                }
                runOnUiThread {
                    out.text = sb.toString()
                    status.text = ""
                }
            } catch (e: Exception) {
                msg("ما لكيت تعريف لهاي الكلمة")
            }
        }
    }

    override fun onInit(s: Int) {
        ttsReady = s == TextToSpeech.SUCCESS
    }
    private fun speak() {
        var t = out.text.toString().trim()
        if (t.isEmpty()) t = inp.text.toString().trim()
        if (t.isEmpty()) {
            toast("ماكو نص للنطق")
            return
        }
        if (!ttsReady) {
            toast("النطق غير جاهز، جرّب مرة ثانية")
            return
        }
        val arabic = isArabic(t)
        val loc = if (arabic) Locale("ar") else Locale.US
        var r = tts?.setLanguage(loc)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            r = tts?.setLanguage(Locale.US)
            if (arabic) toast("صوت عربي غير مثبّت بالجهاز")
        }
        tts?.setSpeechRate(rate)
        tts?.setPitch(pitch)
        val bundle: Bundle? = null
        tts?.speak(t as CharSequence, TextToSpeech.QUEUE_FLUSH, bundle, "t1")
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        if (result != RESULT_OK) return
        if (code == 1) {
            val list = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            inp.setText(list?.firstOrNull() ?: "")
            translate()
            return
        }
        val uri = data?.data ?: return
        if (code == 3) {
            preview.setImageURI(uri)
            preview.visibility = View.VISIBLE
            ocr(uri)
        }
        if (code == 2) readFile(uri)
    }
    private fun nameOf(uri: Uri): String {
        var n = "file"
        val cursor = contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                n = it.getString(it.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME))
            }
        }
        return n
    }
    private fun readFile(uri: Uri) {
        msg("جاري قراءة الملف...")
        pool.execute {
            try {
                val name = nameOf(uri).lowercase()
                val bytes = contentResolver.openInputStream(uri)!!.readBytes()
                var text = ""
                if (name.endsWith(".txt")) {
                    text = String(bytes)
                } else if (name.endsWith(".pdf")) {
                    val doc = PDDocument.load(bytes)
                    text = PDFTextStripper().getText(doc)
                    doc.close()
                } else if (name.endsWith(".docx")) {
                    val zis = ZipInputStream(ByteArrayInputStream(bytes))
                    var e = zis.nextEntry
                    while (e != null) {
                        if (e.name == "word/document.xml") {
                            text = zis.readBytes().decodeToString()
                                .replace(Regex("</w:p>"), "\n")
                                .replace(Regex("<[^>]+>"), "")
                        }
                        e = zis.nextEntry
                    }
                } else {
                    text = String(bytes)
                }
                if (text.isBlank()) {
                    msg("الملف فارغ أو ما انقرأ")
                    return@execute
                }
                runOnUiThread {
                    inp.setText(text.trim())
                    status.text = "تم استخراج نص الملف ✓"
                    translate()
                }
            } catch (e: Exception) {
                msg("فشلت قراءة الملف: " + (e.message ?: ""))
            }
        }
    }
    private fun ocr(uri: Uri) {
        msg("جاري قراءة الصورة...")
        pool.execute {
            try {
                var bmp = BitmapFactory.decodeStream(contentResolver.openInputStream(uri))
                    ?: throw Exception("صورة غير صالحة")
                val maxSide = 1600
                if (bmp.width > maxSide || bmp.height > maxSide) {
                    val k = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
                    bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true)
                }
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                val bytes = baos.toByteArray()
                val boundary = "----b" + System.currentTimeMillis()
                val c = URL("https://api.ocr.space/parse/image").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.doOutput = true
                c.connectTimeout = 20000
                c.readTimeout = 60000
                c.setRequestProperty("apikey", "helloworld")
                c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary)
                val o = c.outputStream
                fun w(s: String) {
                    o.write(s.toByteArray())
                }
                w("--" + boundary + "\r\n")
                w("Content-Disposition: form-data; name=OCREngine\r\n\r\n2\r\n")
                w("--" + boundary + "\r\n")
                w("Content-Disposition: form-data; name=scale\r\n\r\ntrue\r\n")
                w("--" + boundary + "\r\n")
                w("Content-Disposition: form-data; name=file; filename=img.jpg\r\n")
                w("Content-Type: image/jpeg\r\n\r\n")
                o.write(bytes)
                w("\r\n--" + boundary + "--\r\n")
                o.close()
                val j = JSONObject(c.inputStream.bufferedReader().readText())
                if (j.optBoolean("IsErroredOnProcessing")) {
                    throw Exception(j.optString("ErrorMessage"))
                }
                val text = j.getJSONArray("ParsedResults").getJSONObject(0).getString("ParsedText")
                if (text.isBlank()) {
                    msg("ما لكيت نص بالصورة")
                    return@execute
                }
                runOnUiThread {
                    inp.setText(text.trim())
                    status.text = "تم استخراج النص ✓"
                    translate()
                }
            } catch (e: Exception) {
                msg("فشلت قراءة الصورة: " + (e.message ?: ""))
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (setPage.visibility == View.VISIBLE) {
            setPage.visibility = View.GONE
            mainPage.visibility = View.VISIBLE
        } else {
            super.onBackPressed()
        }
    }
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}