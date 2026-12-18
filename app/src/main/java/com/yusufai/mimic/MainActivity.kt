package com.yusufai.mimic

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendButton: TextView
    private lateinit var voiceButton: TextView
    private lateinit var statusText: TextView
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recording = false
    private var busy = false
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("mimic_memory", MODE_PRIVATE) }
    private val history = JSONArray()
    private val bg = Color.rgb(10, 10, 16)
    private val panel = Color.rgb(24, 24, 35)
    private val purple = Color.rgb(151, 105, 255)
    private val muted = Color.rgb(157, 154, 174)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        loadHistory()
        buildUi()
        if (messages.childCount == 0) addMessage("assistant", "Merhaba! Ben Mimic. Mesajlarını yanıtlamak için önce sunucu adresini Ayarlar'dan ekle. Ses klonlama için yalnızca kendi sesini veya açık izin aldığın bir sesi kullan.")
        updateStatus()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
    private fun rounded(color: Int, radius: Int = 18, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != 0) setStroke(dp(1), stroke) }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(10))
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(this).apply {
            text = "YUSUF AI"; textSize = 22f; letterSpacing = .08f
            setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val sub = TextView(this).apply { text = "M I M I C   •   SESLİ YAPAY ZEKÂ"; textSize = 10f; letterSpacing = .08f; setTextColor(purple) }
        brand.addView(title); brand.addView(sub)
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val settings = TextView(this).apply {
            text = "⚙"; textSize = 24f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(panel, 15); setPadding(dp(12), dp(7), dp(12), dp(7))
            setOnClickListener { showSettings() }
        }
        top.addView(settings)
        root.addView(top, LinearLayout.LayoutParams(-1, dp(62)))
        statusText = TextView(this).apply { textSize = 11f; setTextColor(muted); setPadding(dp(2), dp(8), 0, dp(8)) }
        root.addView(statusText)

        scroll = ScrollView(this).apply { clipToPadding = false; isFillViewport = false }
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(14)) }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(panel, 22, Color.rgb(48, 43, 65))
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        input = EditText(this).apply {
            hint = "Mimic'e mesaj yaz..."; setHintTextColor(muted); setTextColor(Color.WHITE)
            textSize = 15f; minHeight = dp(48); maxLines = 5; setPadding(dp(8), dp(8), dp(8), dp(8))
            background = null
        }
        composer.addView(input, LinearLayout.LayoutParams(-1, -2))
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        val attach = smallAction("＋") { addMessage("assistant", "Dosya ekleme özelliğini sonraki sürümde bağlayacağım.") }
        controls.addView(attach, LinearLayout.LayoutParams(dp(42), dp(42)))
        voiceButton = smallAction("🎙") { toggleRecording() }
        controls.addView(voiceButton, LinearLayout.LayoutParams(dp(46), dp(42)))
        val spacer = Space(this)
        controls.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        sendButton = TextView(this).apply {
            text = "Gönder  ➤"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); background = rounded(purple, 15)
            setPadding(dp(18), 0, dp(18), 0); setOnClickListener { sendMessage() }
        }
        controls.addView(sendButton, LinearLayout.LayoutParams(-2, dp(42)))
        composer.addView(controls)
        root.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        setContentView(root)
    }

    private fun smallAction(label: String, action: () -> Unit): TextView = TextView(this).apply {
        text = label; textSize = 19f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        background = rounded(Color.rgb(39, 36, 54), 14); setOnClickListener { action() }
    }

    private fun showSettings() {
        val field = EditText(this).apply {
            setText(prefs.getString("server_url", "") ?: "")
            hint = "https://sunucu-adresin.onrender.com"
            setTextColor(Color.WHITE); setHintTextColor(muted); textSize = 14f
            setPadding(dp(12), dp(10), dp(12), dp(10)); background = rounded(panel)
        }
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0); addView(field) }
        AlertDialog.Builder(this).setTitle("Sunucu bağlantısı")
            .setMessage("Render backend adresini https:// ile gir. API anahtarlarını uygulamaya yazma; Render ortam değişkenlerinde sakla.")
            .setView(wrap)
            .setNegativeButton("İptal", null)
            .setNeutralButton("Bağlantıyı test et") { _, _ ->
                val value = field.text.toString().trim().trimEnd('/')
                if (value.isNotBlank()) { prefs.edit().putString("server_url", value).apply(); testServer() }
            }
            .setPositiveButton("Kaydet") { _, _ ->
                val value = field.text.toString().trim().trimEnd('/')
                prefs.edit().putString("server_url", value).apply(); updateStatus()
            }.show()
    }

    private fun serverUrl(): String = (prefs.getString("server_url", "") ?: "").trim().trimEnd('/')

    private fun updateStatus() {
        statusText.text = if (serverUrl().isBlank()) "● Sunucu ayarlanmamış  ·  Ayarlar'dan backend adresini ekle"
        else "● Sunucu adresi kayıtlı  ·  Bağlantı kontrol edilebilir"
    }

    private fun testServer() {
        val base = serverUrl()
        if (base.isBlank()) return
        statusText.text = "● Sunucu kontrol ediliyor…"
        worker.execute {
            val result = request("$base/health", "GET")
            runOnUiThread {
                statusText.text = if (result.first in 200..299) "● Sunucu çevrimiçi" else "● Bağlantı başarısız: ${result.second}"
            }
        }
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty() || busy) return
        val base = serverUrl()
        if (base.isBlank()) { addMessage("assistant", "Önce sağ üstteki ⚙ Ayarlar bölümüne Render backend adresini kaydet."); return }
        addMessage("user", text)
        input.text.clear()
        busy = true; sendButton.text = "Yanıtlanıyor…"
        val context = JSONArray()
        for (i in 0 until (history.length() - 1).coerceAtLeast(0)) context.put(history.getJSONObject(i))
        val payload = JSONObject().put("message", text).put("history", context)
        worker.execute {
            val result = request("$base/chat", "POST", payload.toString())
            runOnUiThread {
                busy = false; sendButton.text = "Gönder  ➤"
                if (result.first in 200..299) {
                    val reply = try { JSONObject(result.second).optString("reply", "Yanıt alınamadı.") } catch (_: Exception) { "Sunucudan geçersiz yanıt geldi." }
                    addMessage("assistant", reply)
                    speakWithFish(reply)
                } else addMessage("assistant", "Bağlantı/AI hatası (${result.first}): ${result.second}")
            }
        }
    }

    private fun addMessage(role: String, text: String) {
        val user = role == "user"
        val bubble = TextView(this).apply {
            this.text = text; textSize = 15f; setTextColor(Color.WHITE); setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(if (user) Color.rgb(76, 54, 119) else panel, 18)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (user) Gravity.END else Gravity.START
            setPadding(0, dp(4), 0, dp(4))
        }
        row.addView(bubble, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * .82f).toInt(), -2))
        messages.addView(row)
        if (role == "user" || role == "assistant") {
            history.put(JSONObject().put("role", role).put("content", text))
            while (history.length() > 20) history.remove(0)
            saveHistory()
        }
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun loadHistory() {
        val raw = prefs.getString("chat_history", "[]") ?: "[]"
        try {
            val saved = JSONArray(raw)
            for (i in 0 until saved.length()) {
                val item = saved.getJSONObject(i)
                history.put(item)
            }
        } catch (_: Exception) {}
    }

    private fun saveHistory() { prefs.edit().putString("chat_history", history.toString()).apply() }

    private fun toggleRecording() {
        if (recording) { stopRecording(); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 71); return
        }
        startRecording()
    }

    private fun startRecording() {
        try {
            val dir = File(filesDir, "voice_samples").apply { mkdirs() }
            recordingFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(recordingFile!!.absolutePath); prepare(); start()
            }
            recording = true; voiceButton.text = "■"; addMessage("assistant", "Ses kaydı başladı. Bitirmek için mikrofon düğmesine tekrar dokun.")
        } catch (e: Exception) {
            recording = false; addMessage("assistant", "Mikrofon başlatılamadı: ${e.localizedMessage}")
        }
    }

    private fun stopRecording() {
        val file = recordingFile
        try { recorder?.stop() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        recorder = null; recording = false; voiceButton.text = "🎙"
        if (file == null || !file.exists() || file.length() < 1000) { addMessage("assistant", "Kayıt çok kısa. Birkaç saniyelik net bir örnek kaydet."); return }
        AlertDialog.Builder(this)
            .setTitle("Ses klonlama izni")
            .setMessage("Bu sesin sana ait olduğunu veya sahibinden açık izin aldığını onaylıyor musun? Örnek yalnızca özel ses modelini oluşturmak için Fish Audio'ya gönderilecek.")
            .setNegativeButton("Vazgeç", null)
            .setPositiveButton("Evet, yükle") { _, _ -> uploadVoice(file) }
            .show()
    }

    private fun uploadVoice(file: File) {
        val base = serverUrl()
        if (base.isBlank()) { addMessage("assistant", "Ses klonlamak için önce Ayarlar'dan backend adresini kaydet."); return }
        addMessage("assistant", "Ses örneği güvenli bağlantıyla Fish Audio'ya gönderiliyor…")
        worker.execute {
            val boundary = "----YusufMimic${System.currentTimeMillis()}"
            val conn = (URL("$base/voice/clone").openConnection() as HttpURLConnection)
            val response = try {
                conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 120000
                conn.doOutput = true; conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                conn.outputStream.use { out ->
                    out.write("--$boundary\r\nContent-Disposition: form-data; name=\"consent\"\r\n\r\ntrue\r\n".toByteArray())
                    out.write("--$boundary\r\nContent-Disposition: form-data; name=\"audio\"; filename=\"voice.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n".toByteArray())
                    file.inputStream().use { it.copyTo(out) }
                    out.write("\r\n--$boundary--\r\n".toByteArray())
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                Pair(code, body)
            } catch (e: Exception) { Pair(0, e.message ?: "Upload başarısız") }
            finally { conn.disconnect() }
            runOnUiThread {
                if (response.first in 200..299) {
                    val id = try { JSONObject(response.second).optString("voice_id") } catch (_: Exception) { "" }
                    if (id.isNotBlank()) { prefs.edit().putString("fish_voice_id", id).apply(); addMessage("assistant", "Ses modelin oluşturuldu ve özel olarak kaydedildi. Artık yanıtlar bu sesle okunabilir.") }
                    else addMessage("assistant", "Fish Audio yanıtında ses kimliği bulunamadı.")
                } else addMessage("assistant", "Fish Audio yükleme hatası (${response.first}): ${response.second}")
            }
        }
    }

    private fun speakWithFish(text: String) {
        val id = prefs.getString("fish_voice_id", null) ?: return
        val base = serverUrl()
        worker.execute {
            val conn = (URL("$base/voice/speak").openConnection() as HttpURLConnection)
            try {
                conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 120000
                conn.doOutput = true; conn.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject().put("text", text.take(3000)).put("voice_id", id).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode in 200..299) {
                    val audio = File(cacheDir, "mimic_reply.mp3")
                    conn.inputStream.use { input -> audio.outputStream().use { input.copyTo(it) } }
                    runOnUiThread {
                        try { MediaPlayer().apply { setDataSource(audio.absolutePath); setOnCompletionListener { it.release() }; setOnErrorListener { p, _, _ -> p.release(); true }; prepare(); start() } }
                        catch (_: Exception) { addMessage("assistant", "Ses dosyası oynatılamadı.") }
                    }
                }
            } catch (_: Exception) {
                runOnUiThread { addMessage("assistant", "Fish Audio ses üretimi başarısız oldu.") }
            } finally { conn.disconnect() }
        }
    }

    private fun request(url: String, method: String, body: String? = null): Pair<Int, String> {
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = method; conn.connectTimeout = 20000; conn.readTimeout = 120000
            if (body != null) {
                conn.doOutput = true; conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val response = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            conn.disconnect(); Pair(code, response)
        } catch (e: Exception) { Pair(0, e.message ?: "Bağlantı kurulamadı") }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 71 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) startRecording()
    }

    override fun onDestroy() {
        if (recording) { try { recorder?.stop() } catch (_: Exception) {}; recorder?.release() }
        worker.shutdownNow()
        super.onDestroy()
    }
}
