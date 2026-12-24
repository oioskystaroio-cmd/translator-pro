package com.mortada.translatorpro

import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class MainActivity:AppCompatActivity(),TextToSpeech.OnInitListener{
 lateinit var input:EditText; lateinit var result:TextView
 lateinit var fromSp:Spinner; lateinit var toSp:Spinner
 lateinit var tts:TextToSpeech
 val names=arrayOf("العربية","English","Français","Türkçe","Español","Deutsch","فارسی","Русский")
 val codes=arrayOf("ar","en","fr","tr","es","de","fa","ru")
 fun bg(c:String,r:Float=45f):GradientDrawable{val d=GradientDrawable();d.setColor(Color.parseColor(c));d.cornerRadius=r;return d}
 fun btn(t:String,c:String="#F1F3F4",tc:String="#202124"):Button{val b=Button(this);b.text=t;b.textSize=15f;b.setTextColor(Color.parseColor(tc));b.background=bg(c,60f);val p=LinearLayout.LayoutParams(0,125,1f);p.setMargins(6,6,6,6);b.layoutParams=p;return b}
 fun row():LinearLayout{val l=LinearLayout(this);l.orientation=LinearLayout.HORIZONTAL;return l}
 override fun onInit(s:Int){}
 override fun onCreate(s:Bundle?){super.onCreate(s);tts=TextToSpeech(this,this)
  val scroll=ScrollView(this);val root=LinearLayout(this);root.orientation=LinearLayout.VERTICAL
  root.setBackgroundColor(Color.WHITE);root.setPadding(42,55,42,42);scroll.addView(root)
  val logo=TextView(this);logo.text="مترجم برو";logo.textSize=40f;logo.typeface=Typeface.DEFAULT_BOLD
  logo.setTextColor(Color.parseColor("#4285F4"));logo.gravity=Gravity.CENTER;root.addView(logo)
  val sub=TextView(this);sub.text="ترجمة  •  قاموس  •  صوت  •  صورة  •  ملف";sub.gravity=Gravity.CENTER
  sub.setTextColor(Color.parseColor("#5F6368"));sub.setPadding(0,8,0,35);root.addView(sub)
  val langRow=row();fromSp=Spinner(this);toSp=Spinner(this)
  val ad=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,names)
  fromSp.adapter=ad;toSp.adapter=ad;toSp.setSelection(1)
  fromSp.layoutParams=LinearLayout.LayoutParams(0,130,1f);toSp.layoutParams=LinearLayout.LayoutParams(0,130,1f)
  val swap=btn("⇄","#E8F0FE","#1A73E8");swap.layoutParams=LinearLayout.LayoutParams(130,130)
  langRow.addView(fromSp);langRow.addView(swap);langRow.addView(toSp);root.addView(langRow)
  swap.setOnClickListener{val a=fromSp.selectedItemPosition;fromSp.setSelection(toSp.selectedItemPosition);toSp.setSelection(a)
   val t=input.text.toString();input.setText(result.text);result.text=t}
  input=EditText(this);input.hint="اكتب أو الصق النص هنا...";input.textSize=20f;input.minLines=5
  input.gravity=Gravity.TOP;input.setPadding(38,35,38,35);input.background=bg("#F8F9FA");root.addView(input)
  val r1=row();val mic=btn("🎤 صوت");val paste=btn("📋 لصق");val clear=btn("✕ مسح")
  r1.addView(mic);r1.addView(paste);r1.addView(clear);root.addView(r1)
  val r2=row();val img=btn("🖼 صورة");val file=btn("📄 ملف");val dict=btn("📖 قاموس")
  r2.addView(img);r2.addView(file);r2.addView(dict);root.addView(r2)
  val go=Button(this);go.text="ترجمة";go.textSize=20f;go.setTextColor(Color.WHITE);go.background=bg("#1A73E8",65f)
  go.layoutParams=LinearLayout.LayoutParams(-1,150).apply{setMargins(0,20,0,20)};root.addView(go)
  result=TextView(this);result.textSize=21f;result.minLines=5;result.setPadding(38,38,38,38)
  result.background=bg("#E8F0FE");result.setTextColor(Color.parseColor("#202124"));root.addView(result)
  val r3=row();val speak=btn("🔊 نطق");val copy=btn("نسخ");val share=btn("مشاركة")
  r3.addView(speak);r3.addView(copy);r3.addView(share);root.addView(r3)
  val dev=TextView(this);dev.text="مرتضى العصفور";dev.gravity=Gravity.CENTER
  dev.setTextColor(Color.parseColor("#80868B"));dev.setPadding(0,40,0,0);root.addView(dev)
  go.setOnClickListener{translate()}
  clear.setOnClickListener{input.setText("");result.text=""}
  paste.setOnClickListener{val cm=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
   input.setText(cm.primaryClip?.getItemAt(0)?.text?:"")}
  copy.setOnClickListener{val cm=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
   cm.setPrimaryClip(ClipData.newPlainText("t",result.text));toast("تم النسخ")}
  share.setOnClickListener{startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND)
   .setType("text/plain").putExtra(Intent.EXTRA_TEXT,result.text),"مشاركة"))}
  speak.setOnClickListener{tts.language=Locale(codes[toSp.selectedItemPosition])
   tts.speak(result.text.toString(),TextToSpeech.QUEUE_FLUSH,null,null)}
  mic.setOnClickListener{val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,codes[fromSp.selectedItemPosition])
   try{startActivityForResult(i,1)}catch(e:Exception){toast("المايك غير متوفر")}}
  img.setOnClickListener{startActivityForResult(Intent(Intent.ACTION_PICK,
   MediaStore.Images.Media.EXTERNAL_CONTENT_URI),2)}
  file.setOnClickListener{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
   .setType("text/*").addCategory(Intent.CATEGORY_OPENABLE),3)}
  dict.setOnClickListener{dictionary()}
  setContentView(scroll)}
 fun toast(t:String)=Toast.makeText(this,t,Toast.LENGTH_SHORT).show()
 fun translate(){val text=input.text.toString().trim();if(text.isEmpty())return;result.text="جاري الترجمة..."
  val pair=codes[fromSp.selectedItemPosition]+"|"+codes[toSp.selectedItemPosition]
  Thread{try{val q=URLEncoder.encode(text,"UTF-8")
   val j=URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair").readText()
   val out=JSONObject(j).getJSONObject("responseData").getString("translatedText")
   runOnUiThread{result.text=out}}catch(e:Exception){runOnUiThread{result.text="خطأ، تأكد من النت"}}}.start()}
 fun dictionary(){val w=input.text.toString().trim().split(" ")[0];if(w.isEmpty())return;result.text="جاري البحث بالقاموس..."
  Thread{try{val j=URL("https://api.dictionaryapi.dev/api/v2/entries/en/$w").readText()
   val o=JSONArray(j).getJSONObject(0);val ph=o.optString("phonetic")
   val def=o.getJSONArray("meanings").getJSONObject(0).getJSONArray("definitions")
    .getJSONObject(0).getString("definition")
   runOnUiThread{result.text="$w  $ph\n\n$def"}}catch(e:Exception){
   runOnUiThread{result.text="القاموس للإنجليزي فقط، اكتب كلمة إنجليزية واحدة"}}}.start()}
 override fun onActivityResult(req:Int,res:Int,data:Intent?){super.onActivityResult(req,[STRIPPED]
  if(res!=Activity.RESULT_OK||data==null)return
  if(req==1)input.setText(data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0)?:"")
  if(req==3){try{input.setText(contentResolver.openInputStream(data.data!!)!!.bufferedReader().readText())}catch(e:Exception){toast("ما كدرت أقرأ الملف")}}
  if(req==2){try{val image=InputImage.fromFilePath(this,data.data!!)
   TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
    .addOnSuccessListener{input.setText(it.text);if(it.text.isBlank())toast("ما لكيت نص إنجليزي بالصورة")}
    .addOnFailureListener{toast("فشلت قراءة الصورة")}}catch(e:Exception){toast("خطأ بالصورة")}}}
}