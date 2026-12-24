package com.mortada.translatorpro


import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var inputEt: EditText
    private lateinit var resultTv: TextView
    private lateinit var fromSp: Spinner
    private lateinit var toSp: Spinner
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private val names = arrayOf("العربية", "English", "Français", "Türkçe", "Español", "Deutsch", "فارسی", "Русский")
    private val codes = arrayOf("ar", "en", "fr", "tr", "es", "de", "fa", "ru")

    private val speechLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                inputEt.setText(matches[0])
            }
        }
    }

    private val imageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { processImageOcr(it) }
    }

    private val fileLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { readTextFile(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tts = TextToSpeech(this, this)

        inputEt = findViewById(R.id.inputEt)
        resultTv = findViewById(R.id.resultTv)
        fromSp = findViewById(R.id.fromSpinner)
        toSp = findViewById(R.id.toSpinner)

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        fromSp.adapter = adapter
        toSp.adapter = adapter
        toSp.setSelection(1)

        val swapBtn: ImageButton = findViewById(R.id.swapBtn)
        val btnTranslate: Button = findViewById(R.id.btnTranslate)
        val btnMic: Button = findViewById(R.id.btnMic)
        val btnPaste: Button = findViewById(R.id.btnPaste)
        val btnClear: Button = findViewById(R.id.btnClear)
        val btnImage: Button = findViewById(R.id.btnImage)
        val btnFile: Button = findViewById(R.id.btnFile)
        val btnDict: Button = findViewById(R.id.btnDict)
        val btnSpeak: Button = findViewById(R.id.btnSpeak)
        val btnCopy: Button = findViewById(R.id.btnCopy)
        val btnShare: Button = findViewById(R.id.btnShare)

        swapBtn.setOnClickListener {
            val fromPos = fromSp.selectedItemPosition
            val toPos = toSp.selectedItemPosition
            fromSp.setSelection(toPos)
            toSp.setSelection(fromPos)

            val currentInput = inputEt.text.toString()
            val currentResult = resultTv.text.toString()
            inputEt.setText(currentResult)
            resultTv.text = currentInput
        }

        btnTranslate.setOnClickListener { translate() }
        btnClear.setOnClickListener {
            inputEt.setText("")
            resultTv.text = ""
        }

        btnPaste.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
            inputEt.setText(text)
        }

        btnCopy.setOnClickListener {
            val text = resultTv.text.toString()
            if (text.isNotBlank()) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("TranslatedText", text))
                toast("تم النسخ")
            }
        }

        btnShare.setOnClickListener {
            val text = resultTv.text.toString()
            if (text.isNotBlank()) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                startActivity(Intent.createChooser(intent, "مشاركة الترجمة"))
            }
        }

        btnSpeak.setOnClickListener {
            val text = resultTv.text.toString()
            if (text.isNotBlank() && isTtsReady) {
                val selectedLang = codes[toSp.selectedItemPosition]
                tts?.language = Locale(selectedLang)
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "TTS_ID")
            } else if (!isTtsReady) {
                toast("محرك النطق غير جاهز بعد")
            }
        }

        btnMic.setOnClickListener {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, codes[fromSp.selectedItemPosition])
                putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن...")
            }
            try {
                speechLauncher.launch(intent)
            } catch (e: Exception) {
                toast("خاصية الصوت غير مدعومة على هذا الجهاز")
            }
        }

        btnImage.setOnClickListener { imageLauncher.launch("image/*") }
        btnFile.setOnClickListener { fileLauncher.launch("text/*") }
        btnDict.setOnClickListener { dictionary() }
    }

    override fun onInit(status: Int) {
        isTtsReady = (status == TextToSpeech.SUCCESS)
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun translate() {
        val text = inputEt.text.toString().trim()
        if (text.isEmpty()) {
            toast("الرجاء كتابة نص للترجمة")
            return
        }
        resultTv.text = "جاري الترجمة..."
        val pair = codes[fromSp.selectedItemPosition] + "|" + codes[toSp.selectedItemPosition]

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(text, "UTF-8")
                val url = URL("https://api.mymemory.translated.net/get?q=$encoded&langpair=$pair")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                    requestMethod = "GET"
                }
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val translated = JSONObject(response).getJSONObject("responseData").getString("translatedText")
                withContext(Dispatchers.Main) {
                    resultTv.text = translated
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    resultTv.text = "تعذر إجراء الترجمة، يرجى التحقق من الاتصال بالإنترنت."
                }
            }
        }
    }

    private fun dictionary() {
        val word = inputEt.text.toString().trim().split("\\s+".toRegex())[0]
        if (word.isEmpty()) {
            toast("الرجاء كتابة كلمة للبحث عنها")
            return
        }
        resultTv.text = "جاري البحث بالقاموس..."

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val url = URL("https://api.dictionaryapi.dev/api/v2/entries/en/$word")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                val rootArray = JSONArray(jsonStr)
                val entry = rootArray.getJSONObject(0)
                val phonetic = entry.optString("phonetic", "")
                val meanings = entry.getJSONArray("meanings")
                val firstMeaning = meanings.getJSONObject(0)
                val partOfSpeech = firstMeaning.optString("partOfSpeech", "")
                val definition = firstMeaning.getJSONArray("definitions").getJSONObject(0).getString("definition")

                val formatted = "$word ($partOfSpeech) $phonetic\n\n• $definition"
                withContext(Dispatchers.Main) {
                    resultTv.text = formatted
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    resultTv.text = "القاموس يدعم الكلمات الإنجليزية فقط، يرجى كتابة كلمة إنجليزية صحيحة."
                }
            }
        }
    }

    private fun processImageOcr(uri: Uri) {
        try {
            val image = InputImage.fromFilePath(this, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            resultTv.text = "جاري استخراج النص من الصورة..."
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    if (visionText.text.isNotBlank()) {
                        inputEt.setText(visionText.text)
                        resultTv.text = ""
                    } else {
                        toast("لم يتم العثور على نص واضح في الصورة")
                        resultTv.text = ""
                    }
                }
                .addOnFailureListener {
                    toast("فشل التعرف على النص من الصورة")
                    resultTv.text = ""
                }
        } catch (e: Exception) {
            toast("حدث خطأ أثناء تحميل الصورة")
        }
    }

    private fun readTextFile(uri: Uri) {
        try {
            val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrEmpty()) {
                inputEt.setText(content)
            } else {
                toast("الملف فارغ")
            }
        } catch (e: Exception) {
            toast("فشلت قراءة محتوى الملف")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}