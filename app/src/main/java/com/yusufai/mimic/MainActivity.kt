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
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.Base64
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MainActivity : Activity() {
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
    private val prefs by lazy { getSharedPreferences("mimic_secure_store", MODE_PRIVATE) }
    private val history = JSONArray()
    private val bg = Color.rgb(9, 9, 14)
    private val panel = Color.rgb(25, 24, 35)
    private val purple = Color.rgb(145, 100, 245)
    private val muted = Color.rgb(163, 158, 181)
    private val alias = "yusuf_mimic_api_key_v1"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        loadHistory()
        buildUi()
        if (messages.childCount == 0) addMessage("assistant",
            "Merhaba! Ben Mimic. Groq veya OpenRouter ve Fish Audio anahtarlarını Ayarlar bölümünden kendin ekleyebilirsin. Anahtarlar bu cihazda Android Keystore ile şifrelenerek saklanır; Render/backend gerekmez.")
        updateStatus()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
    private fun rounded(color: Int, radius: Int = 18, stroke: Int = 0) =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != 0) setStroke(dp(1), stroke) }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(10))
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(TextView(this).apply {
            text = "YUSUF AI"; textSize = 23f; letterSpacing = .1f
            setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        brand.addView(TextView(this).apply {
            text = "M I M I C   •   PRIVATE AI"; textSize = 10f; letterSpacing = .12f; setTextColor(purple)
        })
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(TextView(this).apply {
            text = "SEFA"; textSize = 12f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(Color.rgb(75, 57, 112), 14); setPadding(dp(12), dp(11), dp(12), dp(11))
            setOnClickListener { startActivity(android.content.Intent(this@MainActivity, SefaActivity::class.java)) }
        }, LinearLayout.LayoutParams(-2, dp(42)).apply { rightMargin = dp(7) })
        top.addView(TextView(this).apply {
            text = "⚙"; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(panel, 15); setPadding(dp(13), dp(7), dp(13), dp(7))
            setOnClickListener { showSettings() }
        })
        root.addView(top, LinearLayout.LayoutParams(-1, dp(62)))
        statusText = TextView(this).apply { textSize = 11f; setTextColor(muted); setPadding(dp(2), dp(8), 0, dp(8)) }
        root.addView(statusText)
        scroll = ScrollView(this).apply { clipToPadding = false }
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(14)) }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(panel, 22, Color.rgb(48, 43, 65))
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        input = EditText(this).apply {
            hint = "Mimic'e mesaj yaz..."; setHintTextColor(muted); setTextColor(Color.WHITE)
            textSize = 15f; minHeight = dp(48); maxLines = 5; setPadding(dp(8), dp(8), dp(8), dp(8)); background = null
        }
        composer.addView(input, LinearLayout.LayoutParams(-1, -2))
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        controls.addView(actionButton("＋", 42) {
            addMessage("assistant", "Dosya ekleme özelliği henüz bu sürüme eklenmedi.")
        })
        voiceButton = actionButton("🎙", 46) { toggleRecording() }
        controls.addView(voiceButton)
        controls.addView(Space(this), LinearLayout.LayoutParams(0, 1, 1f))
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

    private fun actionButton(label: String, width: Int, action: () -> Unit) = TextView(this).apply {
        text = label; textSize = 19f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        background = rounded(Color.rgb(39, 36, 54), 14); setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(dp(width), dp(42)).apply { rightMargin = dp(6) }
    }

    private fun showSettings() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(12))
        }
        fun field(hintText: String, value: String = "", secret: Boolean = false): EditText {
            val e = EditText(this).apply {
                hint = hintText
                setText(value)
                textSize = 14f
                setTextColor(Color.WHITE)
                setHintTextColor(muted)
                setSingleLine(true)
                isFocusable = true
                isFocusableInTouchMode = true
                isLongClickable = true
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = rounded(panel)
                imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                if (secret) {
                    inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
                } else inputType = android.text.InputType.TYPE_CLASS_TEXT
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(e, LinearLayout.LayoutParams(0, dp(50), 1f).apply { rightMargin = dp(6) })
            if (secret) {
                val paste = TextView(this).apply {
                    text = "YAPIŞTIR"; textSize = 10f; gravity = Gravity.CENTER
                    setTextColor(Color.WHITE); background = rounded(Color.rgb(75, 57, 112), 10)
                    setPadding(dp(8), 0, dp(8), 0)
                    setOnClickListener {
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = clipboard.primaryClip
                        if (clip != null && clip.itemCount > 0) {
                            e.setText(clip.getItemAt(0).coerceToText(this@MainActivity).toString())
                            e.setSelection(e.text.length)
                            Toast.makeText(this@MainActivity, "Anahtar yapıştırıldı", Toast.LENGTH_SHORT).show()
                        } else Toast.makeText(this@MainActivity, "Panoda metin yok", Toast.LENGTH_SHORT).show()
                    }
                }
                row.addView(paste, LinearLayout.LayoutParams(dp(76), dp(44)).apply { rightMargin = dp(5) })
                val toggle = TextView(this).apply {
                    text = "GÖSTER"; textSize = 10f; gravity = Gravity.CENTER
                    setTextColor(Color.WHITE); background = rounded(Color.rgb(55, 50, 70), 10)
                    setPadding(dp(7), 0, dp(7), 0)
                    setOnClickListener {
                        val currentlyMasked = e.transformationMethod != null
                        e.transformationMethod = if (currentlyMasked) null else android.text.method.PasswordTransformationMethod.getInstance()
                        text = if (currentlyMasked) "GİZLE" else "GÖSTER"
                        e.setSelection(e.text.length)
                    }
                }
                row.addView(toggle, LinearLayout.LayoutParams(dp(67), dp(44)))
            }
            box.addView(row, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(7) })
            return e
        }

        box.addView(TextView(this).apply { text = "Yapay zekâ sağlayıcısı"; setTextColor(Color.WHITE); textSize = 13f })
        val provider = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Groq", "OpenRouter"))
            setSelection(if (getValue("provider") == "openrouter") 1 else 0)
        }
        box.addView(provider, LinearLayout.LayoutParams(-1, dp(46)).apply { bottomMargin = dp(8) })
        val groq = field("Groq API anahtarı", getValue("groq_key"), true)
        val openrouter = field("OpenRouter API anahtarı", getValue("openrouter_key"), true)
        val model = field("Model adı (ör. openai/gpt-oss-20b)", getValue("model").ifBlank {
            if (provider.selectedItemPosition == 1) "openai/gpt-oss-20b:free" else "openai/gpt-oss-20b"
        })
        val fish = field("Fish Audio API anahtarı", getValue("fish_key"), true)
        box.addView(TextView(this).apply {
            text = "Anahtarlar bu telefonda şifreli saklanır. YAPIŞTIR panodaki metni ekler; GÖSTER anahtarını kontrol etmeni sağlar. API kullanımı ücret doğurabilir."
            textSize = 11f; setTextColor(muted); setPadding(0, dp(4), 0, dp(8))
        })
        val scrollable = ScrollView(this).apply { isFillViewport = true; addView(box) }
        val dialog = AlertDialog.Builder(this).setTitle("API bağlantıları")
            .setView(scrollable)
            .setNegativeButton("İptal", null)
            .setNeutralButton("Anahtarları sil") { _, _ ->
                listOf("groq_key", "openrouter_key", "fish_key").forEach { prefs.edit().remove(it).apply() }
                updateStatus()
                addMessage("assistant", "API anahtarları bu cihazdan silindi.")
            }
            .setPositiveButton("Kaydet") { _, _ ->
                val selected = if (provider.selectedItemPosition == 1) "openrouter" else "groq"
                saveValue("provider", selected)
                saveValue("groq_key", groq.text.toString().trim())
                saveValue("openrouter_key", openrouter.text.toString().trim())
                saveValue("model", model.text.toString().trim())
                saveValue("fish_key", fish.text.toString().trim())
                updateStatus()
                addMessage("assistant", "API ayarları bu cihaza şifreli olarak kaydedildi.")
            }.create()
        dialog.setOnShowListener {
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.94f).toInt(), -2)
        }
        dialog.show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    }

    private fun updateStatus() {
        val p = getValue("provider").ifBlank { "groq" }
        val ai = getValue(if (p == "openrouter") "openrouter_key" else "groq_key").isNotBlank()
        val fish = getValue("fish_key").isNotBlank()
        statusText.text = "● ${p.uppercase()} ${if (ai) "hazır" else "anahtar eksik"}   •   Fish Audio ${if (fish) "hazır" else "anahtar eksik"}"
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty() || busy) return
        val provider = getValue("provider").ifBlank { "groq" }
        val key = getValue(if (provider == "openrouter") "openrouter_key" else "groq_key")
        if (key.isBlank()) { addMessage("assistant", "Önce ⚙ Ayarlar bölümüne ${provider.uppercase()} API anahtarını ekle."); return }
        addMessage("user", text); input.text.clear()
        val context = JSONArray()
        for (i in 0 until (history.length() - 1).coerceAtLeast(0)) context.put(history.getJSONObject(i))
        busy = true; sendButton.text = "Yanıtlanıyor…"
        worker.execute {
            val base = if (provider == "openrouter") "https://openrouter.ai/api/v1/chat/completions" else "https://api.groq.com/openai/v1/chat/completions"
            val model = getValue("model").ifBlank { if (provider == "openrouter") "openai/gpt-oss-20b:free" else "openai/gpt-oss-20b" }
            val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", "Sen Yusuf AI Mimic adlı Türkçe konuşan yardımcı asistansın. Doğal, kısa ve yararlı yanıt ver. Bilmediğin bilgileri uydurma."))
            for (i in 0 until context.length()) msgs.put(context.getJSONObject(i))
            msgs.put(JSONObject().put("role", "user").put("content", text))
            val headers = HashMap<String, String>()
            headers["Authorization"] = "Bearer $key"
            headers["Content-Type"] = "application/json"
            if (provider == "openrouter") {
                headers["HTTP-Referer"] = "https://github.com/yusuferdemkarakum2-stack/Yusuf-Ai"
                headers["X-Title"] = "Yusuf AI Mimic"
            }
            val result = httpJson(base, JSONObject().put("model", model).put("messages", msgs).put("temperature", .7).toString(), headers)
            runOnUiThread {
                busy = false; sendButton.text = "Gönder  ➤"
                if (result.first in 200..299) {
                    val reply = try { JSONObject(result.second).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content") } catch (_: Exception) { "AI yanıtı okunamadı." }
                    addMessage("assistant", reply)
                    speakWithFish(reply)
                } else addMessage("assistant", "AI isteği başarısız (${result.first}): ${safeError(result.second)}")
            }
        }
    }

    private fun addMessage(role: String, text: String) {
        val user = role == "user"
        val bubble = TextView(this).apply {
            this.text = text; textSize = 15f; setTextColor(Color.WHITE); setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(if (user) Color.rgb(78, 55, 124) else panel, 18)
        }
        val row = LinearLayout(this).apply {
            gravity = if (user) Gravity.END else Gravity.START
            setPadding(0, dp(4), 0, dp(4))
        }
        row.addView(bubble, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * .82f).toInt(), -2))
        messages.addView(row)
        if (role == "user" || role == "assistant") {
            history.put(JSONObject().put("role", role).put("content", text))
            while (history.length() > 20) history.remove(0)
            prefs.edit().putString("chat_history", history.toString()).apply()
        }
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun loadHistory() {
        try {
            val saved = JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
            for (i in 0 until saved.length()) {
                val item = saved.getJSONObject(i); history.put(item)
                val role = item.optString("role")
                if (role == "user" || role == "assistant") {
                    val bubble = TextView(this).apply {
                        text = item.optString("content"); textSize = 15f; setTextColor(Color.WHITE)
                        setPadding(dp(15), dp(12), dp(15), dp(12))
                        background = rounded(if (role == "user") Color.rgb(78,55,124) else panel, 18)
                    }
                    val row = LinearLayout(this).apply { gravity = if (role == "user") Gravity.END else Gravity.START; setPadding(0,dp(4),0,dp(4)) }
                    row.addView(bubble, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * .82f).toInt(), -2))
                    messages.addView(row)
                }
            }
        } catch (_: Exception) {}
    }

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
            recording = true; voiceButton.text = "■"
            addMessage("assistant", "Ses kaydı başladı. Bitirmek için mikrofon düğmesine tekrar dokun.")
        } catch (e: Exception) {
            recording = false; addMessage("assistant", "Mikrofon başlatılamadı: ${e.localizedMessage}")
        }
    }

    private fun stopRecording() {
        val file = recordingFile
        try { recorder?.stop() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        recorder = null; recording = false; voiceButton.text = "🎙"
        if (file == null || !file.exists() || file.length() < 1000) {
            addMessage("assistant", "Kayıt çok kısa. Birkaç saniyelik net bir ses örneği kaydet."); return
        }
        AlertDialog.Builder(this).setTitle("Ses klonlama onayı")
            .setMessage("Bu sesin sana ait olduğunu veya sahibinden açık izin aldığını onaylıyor musun? Ses örneği doğrudan Fish Audio'ya gönderilecek.")
            .setNegativeButton("Vazgeç", null)
            .setPositiveButton("Evet, Fish Audio'ya gönder") { _, _ -> uploadVoice(file) }.show()
    }

    private fun uploadVoice(file: File) {
        val key = getValue("fish_key")
        if (key.isBlank()) { addMessage("assistant", "Önce Ayarlar'dan Fish Audio API anahtarını ekle."); return }
        addMessage("assistant", "Ses örneği Fish Audio'ya gönderiliyor…")
        worker.execute {
            val boundary = "----Mimic${System.currentTimeMillis()}"
            val conn = URL("https://api.fish.audio/model").openConnection() as HttpURLConnection
            val result = try {
                conn.requestMethod = "POST"; conn.connectTimeout = 25000; conn.readTimeout = 120000
                conn.doOutput = true
                conn.setRequestProperty("Authorization", "Bearer $key")
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                conn.outputStream.use { out ->
                    fun part(name: String, value: String) {
                        out.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
                    }
                    part("type", "tts"); part("title", "Yusuf AI Mimic private voice")
                    part("visibility", "private"); part("train_mode", "fast")
                    out.write("--$boundary\r\nContent-Disposition: form-data; name=\"voices\"; filename=\"voice.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n".toByteArray())
                    file.inputStream().use { it.copyTo(out) }
                    out.write("\r\n--$boundary--\r\n".toByteArray())
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                Pair(code, body)
            } catch (e: Exception) { Pair(0, e.message ?: "Upload failed") } finally { conn.disconnect() }
            runOnUiThread {
                if (result.first in 200..299) {
                    val id = try { JSONObject(result.second).optString("_id").ifBlank { JSONObject(result.second).optString("id") } } catch (_: Exception) { "" }
                    if (id.isNotBlank()) { saveValue("fish_voice_id", id); addMessage("assistant", "Özel ses modelin oluşturuldu. Durum: Fish Audio model işleme sürecini tamamlıyor olabilir.") }
                    else addMessage("assistant", "Fish Audio yanıtında model kimliği bulunamadı: ${safeError(result.second)}")
                } else addMessage("assistant", "Fish Audio hatası (${result.first}): ${safeError(result.second)}")
            }
        }
    }

    private fun speakWithFish(text: String) {
        val key = getValue("fish_key")
        val voiceId = getValue("fish_voice_id")
        if (key.isBlank()) return
        worker.execute {
            val body = JSONObject().put("text", text.take(3000)).put("format", "mp3")
            if (voiceId.isNotBlank()) body.put("reference_id", voiceId)
            val conn = URL("https://api.fish.audio/v1/tts").openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"; conn.connectTimeout = 25000; conn.readTimeout = 120000
                conn.doOutput = true
                conn.setRequestProperty("Authorization", "Bearer $key")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("model", "s3-pro")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code in 200..299) {
                    val audio = File(cacheDir, "mimic_reply.mp3")
                    conn.inputStream.use { src -> audio.outputStream().use { src.copyTo(it) } }
                    runOnUiThread {
                        try {
                            MediaPlayer().apply {
                                setDataSource(audio.absolutePath)
                                setOnCompletionListener { it.release() }
                                setOnErrorListener { player, _, _ -> player.release(); true }
                                prepare(); start()
                            }
                        } catch (_: Exception) { addMessage("assistant", "Ses oynatılamadı.") }
                    }
                } else {
                    val detail = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $code"
                    runOnUiThread { addMessage("assistant", "Fish Audio ses hatası ($code): ${safeError(detail)}") }
                }
            } catch (e: Exception) {
                runOnUiThread { addMessage("assistant", "Fish Audio bağlantı hatası: ${e.localizedMessage}") }
            } finally { conn.disconnect() }
        }
    }

    private fun httpJson(url: String, body: String, headers: Map<String, String>): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "POST"; conn.connectTimeout = 25000; conn.readTimeout = 120000
            conn.doOutput = true
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val response = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            Pair(code, response)
        } catch (e: Exception) { Pair(0, e.localizedMessage ?: "Network error") }
        finally { conn.disconnect() }
    }

    private fun safeError(value: String): String = try {
        JSONObject(value).optJSONObject("error")?.optString("message")
            ?: JSONObject(value).optString("message").ifBlank { value.take(350) }
    } catch (_: Exception) { value.take(350) }

    private fun getValue(name: String): String {
        val encrypted = prefs.getString(name, null) ?: return ""
        return try { decrypt(encrypted) } catch (_: Exception) { "" }
    }

    private fun saveValue(name: String, value: String) {
        if (value.isBlank()) { prefs.edit().remove(name).apply(); return }
        prefs.edit().putString(name, encrypt(value)).apply()
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv + encrypted)
    }

    private fun decrypt(value: String): String {
        val packed = Base64.getDecoder().decode(value)
        val iv = packed.copyOfRange(0, 12)
        val data = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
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
