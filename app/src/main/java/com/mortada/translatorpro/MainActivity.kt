package com.mortada.translatorpro

import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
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
    private var rate = 1f; private var pitch = 1f; private var fontSize = 17f
    private lateinit var inp: EditText; private lateinit var out: TextView
    private lateinit var status: TextView; private lateinit var fromSp: Spinner; private lateinit var toSp: Spinner
    private lateinit var mainPage: ScrollView; private lateinit var setPage: ScrollView
    private lateinit var counters: TextView; private lateinit var preview: ImageView
    private val langs = listOf("ar" to "العربية","en" to "English","fr" to "Français","de" to "Deutsch","es" to "Español","tr" to "Türkçe","fa" to "فارسی","ur" to "اردو","ru" to "Русский","zh" to "中文","ja" to "日本語","hi" to "हिन्दी")
    private val blue = Color.parseColor("#1673E6"); private val dark = Color.parseColor("#111827")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun TextView.size(v: Float) = setTextSize(TypedValue.COMPLEX_UNIT_DIP, v)
    private fun bg(c1: String, c2: String, r: Float = 20f) = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor(c1), Color.parseColor(c2))).apply { cornerRadius = dp(r.toInt()).toFloat() }
    private fun label(t: String, s: Float, c: Int = dark) = TextView(this).apply { text = t; size(s); setTextColor(c); setTypeface(typeface, Typeface.BOLD) }
    private fun pill(t: String, click: () -> Unit) = Button(this).apply {
        text = t; size(14f); setTextColor(dark); isAllCaps = false; setTypeface(typeface, Typeface.BOLD)
        background = bg("#FFFFFF", "#FFFFFF", 99f); stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
        setOnClickListener { click() }
    }
    private fun row(vararg b: Button) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; b.forEach { addView(it) } }
    private fun card(title: String): LinearLayout {
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg("#FFFFFF", "#FFFFFF", 18f); setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) } }
        c.addView(label(title, 15f, blue)); return c
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s); tts = TextToSpeech(this, this); PDFBoxResourceLoader.init(this)
        val root = FrameLayout(this).apply { background = bg("#FBFDFF", "#EEF6FF", 0f) }
        mainPage = buildMain(); setPage = buildSettings(); setPage.visibility = View.GONE
        root.addView(mainPage); root.addView(setPage); setContentView(root)
    }

    private fun buildMain(): ScrollView {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(18)) }
        val top = FrameLayout(this)
        top.addView(label("مترجم برو", 36f, blue).apply { gravity = Gravity.CENTER; layoutParams = FrameLayout.LayoutParams(-1, -2) })
        top.addView(Button(this).apply { text = "⚙️"; size(15f); background = bg("#FFFFFF", "#DBEAFE", 99f); stateListAnimator = null
            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.START)
            setOnClickListener { updateCounters(); mainPage.visibility = View.GONE; setPage.visibility = View.VISIBLE } })
        col.addView(top)
        col.addView(label("ترجمة • قاموس • صوت • صورة • ملف", 12f, Color.GRAY).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(12)) })
        val langRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = bg("#FFFFFF", "#FFFFFF", 18f); setPadding(dp(6), dp(4), dp(6), dp(4)) }
        val names = langs.map { it.second }
        fromSp = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, names); layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f) }
        toSp = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, names); layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f); setSelection(1) }
        langRow.addView(fromSp)
        langRow.addView(Button(this).apply { text = "⇄"; size(19f); setTextColor(blue); background = bg("#FFFFFF", "#BFDBFE", 99f); stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)); setOnClickListener { swap() } })
        langRow.addView(toSp); col.addView(langRow)
        inp = EditText(this).apply { setText("السلام عليكم"); hint = "اكتب النص هنا..."; size(fontSize); setTextColor(dark); gravity = Gravity.TOP or Gravity.START
            background = bg("#FFFFFF", "#EEF6FF"); setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, dp(150)).apply { setMargins(0, dp(10), 0, 0) } }
        col.addView(inp)
        col.addView(row(pill("مسح ✕") { inp.setText(""); out.text = "" }, pill("لصق 📋") { paste() }, pill("صوت 🎤") { voice() }))
        col.addView(row(pill("قاموس 📖") { dictionary() }, pill("ملف 📄") { pick("*/*", 2) }, pill("صورة 🖼️") { pick("image/*", 3) }))
        preview = ImageView(this).apply { visibility = View.GONE; adjustViewBounds = true; layoutParams = LinearLayout.LayoutParams(-1, dp(180)) }
        col.addView(preview)
        status = label("", 12f, blue).apply { gravity = Gravity.CENTER; setPadding(0, dp(5), 0, dp(5)) }; col.addView(status)
        col.addView(Button(this).apply { text = "ترجمة"; size(20f); setTextColor(Color.WHITE); isAllCaps = false; setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#1A86FF"), Color.parseColor("#075FE0"))).apply { cornerRadius = dp(99).toFloat() }
            stateListAnimator = null; layoutParams = LinearLayout.LayoutParams(-1, dp(56)); setOnClickListener { translate() } })
        out = label("", fontSize).apply { background = bg("#DCECFF", "#BFDBFE"); setPadding(dp(16), dp(14), dp(16), dp(14)); setTextIsSelectable(true)
            layoutParams = LinearLayout.LayoutParams(-1, dp(150)).apply { setMargins(0, dp(10), 0, 0) } }
        col.addView(out)
        col.addView(row(pill("مشاركة 🔗") { share() }, pill("نسخ 📄") { copy() }, pill("نطق 🔊") { speak() }))
        col.addView(label("مرتضى العصفور", 13f, Color.GRAY).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) })
        return ScrollView(this).apply { addView(col) }
    }

    private fun seek(min: Int, max: Int, start: Int, change: (Int) -> Unit) = SeekBar(this).apply {
        this.max = max - min; progress = start - min
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b: SeekBar?, p: Int, u: Boolean) = change(p + min)
            override fun onStartTrackingTouch(b: SeekBar?) {}; override fun onStopTrackingTouch(b: SeekBar?) {}
        })
    }

    private fun buildSettings(): ScrollView {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(18)) }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(Button(this).apply { text = "➜"; size(17f); setTextColor(blue); background = bg("#FFFFFF", "#DBEAFE", 99f); stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)); setOnClickListener { setPage.visibility = View.GONE; mainPage.visibility = View.VISIBLE } })
        head.addView(label("  ⚙️ الإعدادات", 19f, blue)); col.addView(head)
        col.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(12)) })
        val c1 = card("📊 عداد النص"); counters = label("", 14f); c1.addView(counters); col.addView(c1)
        val c2 = card("🔤 الخط"); val fsLabel = label("حجم الخط: 17", 13f); c2.addView(fsLabel)
        c2.addView(seek(13, 28, 17) { fontSize = it.toFloat(); fsLabel.text = "حجم الخط: $it"; inp.size(fontSize); out.size(fontSize) }); col.addView(c2)
        val c3 = card("🔊 تحكم الصوت"); val rLabel = label("السرعة: 1.0", 13f); c3.addView(rLabel)
        c3.addView(seek(5, 20, 10) { rate = it / 10f; rLabel.text = "السرعة: $rate" })
        val pLabel = label("الحدة: 1.0", 13f); c3.addView(pLabel)
        c3.addView(seek(5, 20, 10) { pitch = it / 10f; pLabel.text = "الحدة: $pitch" })
        c3.addView(row(pill("▶️ تجربة الصوت") { speak() })); col.addView(c3)
        val c4 = card("📁 الملفات")
        c4.addView(row(pill("رفع ملف") { setPage.visibility = View.GONE; mainPage.visibility = View.VISIBLE; pick("*/*", 2) },
                       pill("رفع صورة") { setPage.visibility = View.GONE; mainPage.visibility = View.VISIBLE; pick("image/*", 3) }))
        c4.addView(row(pill("نسخ النتيجة") { copy() }, pill("مشاركة") { share() })); col.addView(c4)
        val c5 = card("✨ مميزات"); val hist = label("", 13f)
        c5.addView(row(pill("🕘 السجل") { hist.text = getSharedPreferences("app", 0).getString("hist", "السجل فارغ") }, pill("⇄ تبديل اللغات") { swap() }))
        c5.addView(hist); col.addView(c5)
        val c6 = card("🛠️ أدوات تطوير"); val dev = label("", 13f)
        c6.addView(row(pill("فحص الأزرار") { dev.text = "النطق: ${if (ttsReady) "✅" else "❌"}\nالإصدار: 3.1 أصلي" },
                       pill("مسح البيانات") { getSharedPreferences("app", 0).edit().clear().apply(); toast("تم المسح ✓") }))
        c6.addView(dev); col.addView(c6)
        val c7 = card("ℹ️ حول التطبيق")
        c7.addView(label("مترجم برو - الإصدار 3.1\nترجمة وقاموس وصوت وصورة وملفات Word و PDF\nتطوير: مرتضى العصفور", 13f)); col.addView(c7)
        return ScrollView(this).apply { background = bg("#FBFDFF", "#EEF6FF", 0f); addView(col) }
    }

    private fun updateCounters() { val t = inp.text.toString()
        counters.text = "حرف: ${t.length}    كلمة: ${if (t.isBlank()) 0 else t.trim().split(Regex("\\s+")).size}\nسطر: ${if (t.isEmpty()) 0 else t.split("\n").size}    جملة: ${t.count { it in ".!؟?" }}" }
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun msg(t: String) = runOnUiThread { status.text = t }
    private fun from() = langs[fromSp.selectedItemPosition].first
    private fun to() = langs[toSp.selectedItemPosition].first
    private fun swap() { val a = fromSp.selectedItemPosition; fromSp.setSelection(toSp.selectedItemPosition); toSp.setSelection(a)
        val b = inp.text.toString(); inp.setText(out.text); out.text = b }
    private fun paste() { val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        inp.setText(cm.primaryClip?.getItemAt(0)?.coerceToText(this) ?: ""); translate() }
    private fun copy() { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("t", out.text)); toast("تم النسخ ✓") }
    private fun share() = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, out.text.toString()) }, "مشاركة"))
    private fun pick(type: String, code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { this.type = type; addCategory(Intent.CATEGORY_OPENABLE) }
        try { startActivityForResult(i, code) } catch (e: Exception) {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply { this.type = type; addCategory(Intent.CATEGORY_OPENABLE) }, code) }
    }
    private fun voice() { try { startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (from() == "ar") "ar-IQ" else "en-US") }, 1) } catch (e: Exception) { toast("الصوت غير متوفر بالجهاز") } }

    private fun httpGet(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        return c.inputStream.bufferedReader().readText()
    }
    private fun trGoogle(t: String, f: String, to: String): String {
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=" + f + "&tl=" + to + "&dt=t&q=" + URLEncoder.encode(t, "UTF-8")
        val parts = JSONArray(httpGet(url)).getJSONArray(0); val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONArray(i).optString(0))
        return sb.toString()
    }
    private fun trChunk(t: String, f: String, to: String): String {
        try { val r = trGoogle(t, f, to); if (r.isNotBlank()) return r } catch (e: Exception) { }
        val url = "https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(t, "UTF-8") + "&langpair=" + f + "|" + to
        return JSONObject(httpGet(url)).getJSONObject("responseData").getString("translatedText")
    }
    private fun translate() {
        val t = inp.text.toString().trim(); if (t.isEmpty()) return toast("اكتب نص أولاً")
        if (from() == to()) return toast("اختار لغة ثانية للترجمة")
        msg("جاري الترجمة...")
        pool.execute { try {
            val res = t.chunked(900).joinToString(" ") { trChunk(it, from(), to()) }
            runOnUiThread { out.text = res; status.text = "تمت الترجمة ✓"
                val p = getSharedPreferences("app", 0)
                val h = (t + " ← " + res + "\n" + (p.getString("hist", "") ?: "")).lines().take(20).joinToString("\n")
                p.edit().putString("hist", h).apply() }
        } catch (e: Exception) { msg("فشلت الترجمة: " + (e.message ?: "تأكد من الإنترنت")) } }
    }
    private fun dictionary() {
        val w = inp.text.toString().trim().split(Regex("\\s+")).firstOrNull() ?: return; msg("جاري البحث بالقاموس...")
        pool.execute { try {
            val en = if (from() == "en") w else trChunk(w, from(), "en").split(Regex("\\s+")).first()
            val j = JSONArray(httpGet("https://api.dictionaryapi.dev/api/v2/entries/en/" + URLEncoder.encode(en, "UTF-8"))).getJSONObject(0)
            val sb = StringBuilder(j.getString("word") + "\n"); val ms = j.getJSONArray("meanings")
            for (i in 0 until ms.length()) { val m = ms.getJSONObject(i); sb.append(m.getString("partOfSpeech")).append(": ")
                val ds = m.getJSONArray("definitions")
                for (k in 0 until minOf(3, ds.length())) sb.append(ds.getJSONObject(k).getString("definition")).append("؛ ")
                sb.append("\n") }
            runOnUiThread { out.text = sb.toString(); status.text = "" }
        } catch (e: Exception) { msg("ما لكيت تعريف لهاي الكلمة") } }
    }

    override fun onInit(s: Int) { ttsReady = s == TextToSpeech.SUCCESS }
    private fun speak() {
        var t = out.text.toString().trim()
        if (t.isEmpty()) t = inp.text.toString().trim()
        if (t.isEmpty()) return toast("ماكو نص للنطق")
        if (!ttsReady) return toast("النطق غير جاهز، جرّب مرة ثانية")
        val arabic = t.any { it in '\u0600'..'\u06FF' }
        val loc = if (arabic) Locale("ar") else when (to()) {
            "en" -> Locale.US; "fr" -> Locale.FRENCH; "de" -> Locale.GERMAN; "es" -> Locale("es")
            "tr" -> Locale("tr"); "ru" -> Locale("ru"); "zh" -> Locale.CHINESE; "ja" -> Locale.JAPANESE
            "hi" -> Locale("hi"); else -> Locale.US }
        var r = tts?.setLanguage(loc)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            r = tts?.setLanguage(Locale.US)
            if (arabic) toast("صوت عربي غير مثبّت بالجهاز")
        }
        tts?.setSpeechRate(rate); tts?.setPitch(pitch)
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "t1")
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data); if (result != RESULT_OK) return
        if (code == 1) { inp.setText(data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: ""); translate(); return }
        val uri = data?.data ?: return
        if (code == 3) { preview.setImageURI(uri); preview.visibility = View.VISIBLE; ocr(uri) }
        if (code == 2) readFile(uri)
    }
    private fun nameOf(uri: Uri): String { var n = "file"
        contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) n = it.getString(it.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) }
        return n }
    private fun readFile(uri: Uri) { msg("جاري قراءة الملف...")
        pool.execute { try {
            val name = nameOf(uri).lowercase()
            val bytes = contentResolver.openInputStream(uri)!!.readBytes(); var text = ""
            when {
                name.endsWith(".txt") -> text = String(bytes)
                name.endsWith(".pdf") -> { val doc = PDDocument.load(bytes); text = PDFTextStripper().getText(doc); doc.close() }
                name.endsWith(".docx") -> { val zis = ZipInputStream(ByteArrayInputStream(bytes)); var e = zis.nextEntry
                    while (e != null) { if (e.name == "word/document.xml") {
                        text = zis.readBytes().decodeToString().replace(Regex("</w:p>"), "\n").replace(Regex("<[^>]+>"), "") }
                        e = zis.nextEntry } }
                else -> text = String(bytes)
            }
            if (text.isBlank()) { msg("الملف فارغ أو ما انقرأ"); return@execute }
            runOnUiThread { inp.setText(text.trim()); status.text = "تم استخراج نص الملف ✓"; translate() }
        } catch (e: Exception) { msg("فشلت قراءة الملف: " + (e.message ?: "")) } } }
    private fun ocr(uri: Uri) { msg("جاري قراءة الصورة...")
        pool.execute { try {
            var bmp = BitmapFactory.decodeStream(contentResolver.openInputStream(uri))
                ?: throw Exception("صورة غير صالحة")
            val maxSide = 1600
            if (bmp.width > maxSide || bmp.height > maxSide) {
                val k = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
                bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true)
            }
            val baos = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            val bytes = baos.toByteArray(); val boundary = "----b" + System.currentTimeMillis()
            val c = URL("https://api.ocr.space/parse/image").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = 60000
            c.setRequestProperty("apikey", "helloworld")
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary)
            c.outputStream.use { o -> fun w(s: String) = o.write(s.toByteArray())
                w("--" + boundary + "\r\nContent-Disposition: form-data; name=\"language\"\r\n\r\nara\r\n")
                w("--" + boundary + "\r\nContent-Disposition: form-data; name=\"scale\"\r\n\r\ntrue\r\n")
                w("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"img.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n")
                o.write(bytes); w("\r\n--" + boundary + "--\r\n") }
            val j = JSONObject(c.inputStream.bufferedReader().readText())
            if (j.optBoolean("IsErroredOnProcessing")) throw Exception(j.optString("ErrorMessage"))
            val text = j.getJSONArray("ParsedResults").getJSONObject(0).getString("ParsedText")
            if (text.isBlank()) { msg("ما لكيت نص بالصورة"); return@execute }
            runOnUiThread { inp.setText(text.trim()); status.text = "تم استخراج النص ✓"; translate() }
        } catch (e: Exception) { msg("فشلت قراءة الصورة: " + (e.message ?: "")) } } }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (setPage.visibility == View.VISIBLE) { setPage.visibility = View.GONE; mainPage.visibility = View.VISIBLE }
        else super.onBackPressed() }
    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}