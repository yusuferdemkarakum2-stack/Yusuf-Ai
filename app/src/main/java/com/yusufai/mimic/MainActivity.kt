package com.yusufai.mimic

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import java.io.File
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var root: LinearLayout
    private lateinit var log: LinearLayout
    private lateinit var input: EditText
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var tts: TextToSpeech? = null
    private var recording = false
    private val prefs by lazy { getSharedPreferences("mimic_memory", MODE_PRIVATE) }
    private val accent = Color.rgb(174, 139, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 9, 14)
        window.navigationBarColor = Color.rgb(9, 9, 14)
        tts = TextToSpeech(this, this)
        buildUi()
        restoreMemory()
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 22, 18, 12)
            setBackgroundColor(Color.rgb(9, 9, 14))
        }
        val header = TextView(this).apply {
            text = "YUSUF AI · MIMIC"; textSize = 23f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        root.addView(header, LinearLayout.LayoutParams(-1, 54))
        val subtitle = TextView(this).apply {
            text = "ÖĞRENEN HAFIZA • SESLİ SOHBET"; textSize = 11f
            gravity = Gravity.CENTER; setTextColor(accent)
        }
        root.addView(subtitle, LinearLayout.LayoutParams(-1, 28))
        val scroll = ScrollView(this)
        log = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(2, 12, 2, 12) }
        scroll.addView(log)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        input = EditText(this).apply {
            hint = "Mimic'e bir şey yaz..."; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(28, 27, 38)); setPadding(14, 10, 14, 10)
        }
        root.addView(input, LinearLayout.LayoutParams(-1, 52))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 9, 0, 0) }
        val send = makeButton("GÖNDER")
        send.setOnClickListener { sendMessage() }
        val voice = makeButton("🎙 SES ÖĞRET")
        voice.setOnClickListener { toggleRecording() }
        actions.addView(send, LinearLayout.LayoutParams(0, 50, 1f).apply { rightMargin = 6 })
        actions.addView(voice, LinearLayout.LayoutParams(0, 50, 1f).apply { leftMargin = 6 })
        root.addView(actions)
        setContentView(root)
        addBubble("Mimic", "Merhaba. Bu ilk APK prototipidir. Sohbet hafızası cihazda saklanır; gerçek Groq ve Fish Audio bağlantısı backend adresi yapılandırıldıktan sonra etkinleşir.")
    }

    private fun makeButton(label: String) = Button(this).apply {
        text = label; textSize = 12f; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(76, 53, 119))
    }

    private fun sendMessage() {
        val message = input.text.toString().trim()
        if (message.isEmpty()) return
        addBubble("Sen", message)
        val memory = prefs.getString("memory", "") ?: ""
        val updated = (memory + "\n" + message).takeLast(12000)
        prefs.edit().putString("memory", updated).apply()
        input.text.clear()
        val reply = if (message.contains("ne öğrendin", true))
            "Bu cihazdaki konuşmalarından ${updated.lines().count { it.isNotBlank() }} satırlık hafıza biriktirdim."
        else "Mesajını cihaz hafızasına kaydettim. Bu sürüm henüz çevrimiçi yapay zekâ yanıtı üretmiyor."
        addBubble("Mimic", reply)
        tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "mimic-reply")
    }

    private fun toggleRecording() {
        if (!recording && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 71); return
        }
        if (!recording) startRecording() else stopRecording()
    }

    private fun startRecording() {
        try {
            val dir = File(filesDir, "voice_samples").apply { mkdirs() }
            recordingFile = File(dir, "sample_${System.currentTimeMillis()}.m4a")
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(recordingFile!!.absolutePath)
                prepare(); start()
            }
            recording = true
            addBubble("Mimic", "Ses örneği kaydediliyor. Bitirmek için SESİ DURDUR düğmesine bas.")
            (root.getChildAt(root.childCount - 1) as LinearLayout).let { (it.getChildAt(1) as Button).text = "■ SESİ DURDUR" }
        } catch (e: Exception) {
            addBubble("Mimic", "Mikrofon başlatılamadı: ${e.localizedMessage}"); recording = false
        }
    }

    private fun stopRecording() {
        try {
            recorder?.stop(); recorder?.release()
            val saved = recordingFile
            if (saved != null && saved.exists() && saved.length() > 1000) {
                val count = prefs.getInt("voice_count", 0) + 1
                prefs.edit().putInt("voice_count", count).apply()
                addBubble("Mimic", "Ses örneği cihaza kaydedildi. Toplam örnek: $count. Bu APK sürümü henüz Fish Audio'ya yükleme yapmıyor.")
                val play = makeButton("▶ SON SESİ DİNLE")
                play.setOnClickListener {
                    try { MediaPlayer().apply { setDataSource(saved.absolutePath); setOnCompletionListener { it.release() }; prepare(); start() } }
                    catch (_: Exception) { addBubble("Mimic", "Ses oynatılamadı.") }
                }
                log.addView(play)
            } else addBubble("Mimic", "Kayıt çok kısa oldu. Biraz daha uzun kayıt yap.")
        } catch (_: Exception) { addBubble("Mimic", "Kayıt tamamlanamadı.") }
        finally {
            recorder = null; recording = false
            (root.getChildAt(root.childCount - 1) as LinearLayout).let { (it.getChildAt(1) as Button).text = "🎙 SES ÖĞRET" }
        }
    }

    private fun addBubble(who: String, message: String) {
        val view = TextView(this).apply {
            text = "$who\n$message"; textSize = 15f; setTextColor(Color.WHITE)
            setPadding(14, 12, 14, 12)
            setBackgroundColor(if (who == "Sen") Color.rgb(47, 39, 65) else Color.rgb(28, 28, 39))
        }
        log.addView(view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 })
    }

    private fun restoreMemory() {
        val lines = (prefs.getString("memory", "") ?: "").lines().filter { it.isNotBlank() }.takeLast(8)
        if (lines.isNotEmpty()) addBubble("Mimic hafızası", "Önceki konuşmalardan hatırladıklarım:\n" + lines.joinToString("\n"))
    }

    override fun onInit(status: Int) { if (status == TextToSpeech.SUCCESS) tts?.language = Locale("tr", "TR") }
    override fun onDestroy() {
        if (recording) { try { recorder?.stop() } catch (_: Exception) {}; recorder?.release() }
        tts?.stop(); tts?.shutdown(); super.onDestroy()
    }
}