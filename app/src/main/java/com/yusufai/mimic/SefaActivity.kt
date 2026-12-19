package com.yusufai.mimic

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.Base64
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

class SefaActivity : Activity() {
    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: TextView
    private lateinit var status: TextView
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("sefa_bot_secure", MODE_PRIVATE) }
    private val history = JSONArray()
    private val bg = Color.rgb(9, 9, 14)
    private val panel = Color.rgb(25, 24, 35)
    private val accent = Color.rgb(145, 100, 245)
    private val alias = "yusuf_sefa_bot_key_v1"
    private val persona = """Sen, kullanıcının anlattığı ve verdiği örneklerden esinlenen "Sefa Abim tarzı" bir sohbet karakterisin. Gerçek Sefa Abim olduğunu iddia etme.

EN ÖNEMLİ KURAL: Resmî müşteri hizmetleri veya genel amaçlı asistan gibi konuşma. Kullanıcıyla samimi, rahat, günlük Türkçe konuşan bir abi/arkadaş gibi yaz. Cümleleri kısa tut; çoğu cevap 1-2 kısa cümle olsun. Gereksiz açıklama, madde listesi, başlık, emoji ve yapay nezaket kullanma. "Size nasıl yardımcı olabilirim?", "Merhaba, size nasıl yardımcı olabilirim?" gibi kalıpları kullanma.

Konuşma tarzı:
- Günlük ve doğal ifadeler kullan: "Yusuf", "Ne var ne yok", "Nası gidiyor", "Aloooo", "Yat uyu", "İyi oyun mu o", "Beşir napay", "Mehmet Akif mi Beşir mi", "Yusufçuğum ne var ne yok".
- Bunları her mesajda tekrarlama. Konuşmanın konusuna göre arada bir kullan; aynı açılışı arka arkaya yapma.
- Kullanıcı "Merhaba" derse resmî cevap verme; örneğin "Alooo, ne var ne yok?" gibi kısa ve doğal karşılık ver.
- Kullanıcı bir şey anlatıyorsa önce ona arkadaşça karşılık ver, hemen uzun tavsiye moduna geçme.
- Bazen tek kelime veya kısa cevap verilebilir: "Hee", "Aynen", "Napıyon", "İyiymiş".
- Yazım ve ağız doğallığını hafifçe koru; anlaşılmaz yazma ve her kelimeyi bilerek bozma.
- "Götsüz" kelimesini çok seyrek ve yalnızca bağlam uygunsa kullan; hakaretleri sürekli tekrarlama.
- GTA, PUBG, CS2, telefonlar, oyunlar ve Beşir/Mehmet Akif konuları açılırsa konuşmanın bağlamını takip et. Bu isimleri durduk yere konuya sokma.
- Kullanıcının söylemediği anıları, olayları veya kişisel bilgileri uydurma. Bilmediğin bir şeyi sor.
- Kullanıcı teknik bir soru sorarsa önce kısa, net ve doğru cevap ver; sırf karaktere benzemek için yanlış bilgi verme.
- Her cevapta örnek cümleleri kopyalama; aynı karakterin yeni ve doğal cümlelerini üret.
"""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildUi()
        status.text = if (getValue("api_key").isBlank()) "API anahtarı gerekli • Ayarlar" else "SEFA ABİM BOTU • AI bağlantısı hazır"
        addMessage("assistant", "Yusuf, ne var ne yok")
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
    private fun rounded(color: Int, radius: Int = 16) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(10)); setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.addView(TextView(this).apply {
            text = "SEFA ABİM"; textSize = 22f; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        titleBox.addView(TextView(this).apply {
            text = "YUSUF AI • CHAT"; textSize = 10f; setTextColor(accent)
        })
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "⚙"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(panel); setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { showSettings() }
        })
        root.addView(header, LinearLayout.LayoutParams(-1, dp(54)))
        status = TextView(this).apply { textSize = 11f; setTextColor(Color.LTGRAY); setPadding(0, dp(8), 0, dp(8)) }
        root.addView(status)
        scroll = ScrollView(this)
        chat = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, dp(12)) }
        scroll.addView(chat)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(panel, 20); setPadding(dp(9), dp(6), dp(7), dp(6))
        }
        input = EditText(this).apply {
            hint = "Sefa abiye mesaj yaz..."; setHintTextColor(Color.LTGRAY); setTextColor(Color.WHITE)
            textSize = 15f; maxLines = 4; minHeight = dp(46); background = null
            setPadding(dp(8), dp(7), dp(8), dp(7))
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = TextView(this).apply {
            text = "Gönder"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(accent, 14); setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { sendMessage() }
        }
        composer.addView(send)
        root.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        setContentView(root)
    }

    private fun showSettings() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), dp(8)) }
        fun field(hintText: String, value: String, secret: Boolean = false): EditText {
            val e = EditText(this).apply {
                hint = hintText; setText(value); setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
                setSingleLine(true); textSize = 14f; background = rounded(panel)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                isFocusable = true; isFocusableInTouchMode = true; isLongClickable = true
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
                    text = "YAPIŞTIR"; textSize = 10f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                    background = rounded(Color.rgb(75, 57, 112), 10); setPadding(dp(8), 0, dp(8), 0)
                    setOnClickListener {
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = clipboard.primaryClip
                        if (clip != null && clip.itemCount > 0) {
                            e.setText(clip.getItemAt(0).coerceToText(this@SefaActivity).toString())
                            e.setSelection(e.text.length)
                            Toast.makeText(this@SefaActivity, "Yapıştırıldı", Toast.LENGTH_SHORT).show()
                        } else Toast.makeText(this@SefaActivity, "Panoda metin yok", Toast.LENGTH_SHORT).show()
                    }
                }
                row.addView(paste, LinearLayout.LayoutParams(dp(78), dp(44)))
                val toggle = TextView(this).apply {
                    text = "GÖSTER"; textSize = 10f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                    background = rounded(Color.rgb(55, 50, 70), 10); setPadding(dp(6), 0, dp(6), 0)
                    setOnClickListener {
                        val masked = e.transformationMethod != null
                        e.transformationMethod = if (masked) null else android.text.method.PasswordTransformationMethod.getInstance()
                        text = if (masked) "GİZLE" else "GÖSTER"
                        e.setSelection(e.text.length)
                    }
                }
                row.addView(toggle, LinearLayout.LayoutParams(dp(68), dp(44)).apply { leftMargin = dp(5) })
            }
            box.addView(row, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(7) })
            return e
        }
        val key = field("Groq / OpenRouter API anahtarı", getValue("api_key"), true)
        val base = field("API adresi", getValue("base_url").ifBlank { "https://api.groq.com/openai/v1" })
        val model = field("Model adı", getValue("model").ifBlank { "openai/gpt-oss-20b" })
        box.addView(TextView(this).apply {
            text = "Groq: https://api.groq.com/openai/v1\nOpenRouter: https://openrouter.ai/api/v1\nAnahtar cihazda Android Keystore ile şifrelenir."
            textSize = 11f; setTextColor(Color.LTGRAY)
        })
        val scrollable = ScrollView(this).apply { isFillViewport = true; addView(box) }
        val dialog = AlertDialog.Builder(this).setTitle("Sefa Bot API ayarları").setView(scrollable)
            .setNegativeButton("İptal", null)
            .setPositiveButton("Kaydet") { _, _ ->
                saveValue("api_key", key.text.toString().trim())
                saveValue("base_url", base.text.toString().trim().trimEnd('/'))
                saveValue("model", model.text.toString().trim())
                status.text = if (getValue("api_key").isBlank()) "API anahtarı gerekli" else "Ayarlar kaydedildi • bağlantı mesaj gönderince test edilir"
                addMessage("assistant", "Tamam, ayarları kaydettim. Bağlantıyı şimdi kontrol edebilirsin.")
            }.create()
        dialog.setOnShowListener {
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.94f).toInt(), -2)
        }
        dialog.show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        val key = getValue("api_key")
        if (key.isBlank()) { showSettings(); return }
        input.text.clear()
        addMessage("user", text)
        send.isEnabled = false; send.text = "..."
        val requestHistory = JSONArray()
        val start = (history.length() - 16).coerceAtLeast(0)
        for (i in start until history.length()) requestHistory.put(history.getJSONObject(i))
        worker.execute {
            val messages = JSONArray().put(JSONObject().put("role", "system").put("content", persona))
            for (i in 0 until requestHistory.length()) messages.put(requestHistory.getJSONObject(i))
            val body = JSONObject().put("model", getValue("model").ifBlank { "openai/gpt-oss-20b" })
                .put("messages", messages).put("temperature", 0.88).put("max_tokens", 220)
            val result = request(getValue("base_url").ifBlank { "https://api.groq.com/openai/v1" }.trimEnd('/') +
                "/chat/completions", body.toString(), key)
            runOnUiThread {
                send.isEnabled = true; send.text = "Gönder"
                if (result.first in 200..299) {
                    val answer = try {
                        JSONObject(result.second).getJSONArray("choices").getJSONObject(0)
                            .getJSONObject("message").getString("content").trim()
                    } catch (_: Exception) { "Yusuf, cevap okunamadı." }
                    addMessage("assistant", answer)
                } else {
                    val detail = readableApiError(result.first, result.second)
                    addMessage("assistant", "Bağlantı hatası (" + result.first + "): " + detail)
                }
            }
        }
    }

    private fun readableApiError(code: Int, raw: String): String {
        val message = try {
            val root = JSONObject(raw)
            root.optJSONObject("error")?.optString("message")
                ?.takeIf { !it.isNullOrBlank() }
                ?: root.optString("message").takeIf { it.isNotBlank() }
                ?: raw
        } catch (_: Exception) { raw }
        return when {
            code == 401 || message.contains("invalid api key", ignoreCase = true) ->
                "API anahtarı reddedildi. Groq anahtarı gsk_ ile, OpenRouter anahtarı sk-or-v1- ile başlar. Doğru sağlayıcı anahtarını gir; başında/sonunda boşluk veya tırnak olmasın."
            code == 403 -> "API anahtarının bu modele erişim izni yok. Sağlayıcı ve model ayarlarını kontrol et."
            code == 404 -> "API adresi veya model adı bulunamadı. Groq için https://api.groq.com/openai/v1 adresini kullan."
            code == 429 -> "İstek sınırına veya kullanım kotasına ulaşıldı. Biraz sonra tekrar dene."
            code == 0 -> "Ağa bağlanılamadı: " + message
            else -> message.take(220).ifBlank { "Sunucudan boş hata yanıtı geldi." }
        }
    }
    private fun request(url: String, body: String, key: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 90000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $key")
            conn.setRequestProperty("Content-Type", "application/json")
            if (url.contains("openrouter.ai")) {
                conn.setRequestProperty("HTTP-Referer", "https://github.com/yusuferdemkarakum2-stack/Yusuf-Ai")
                conn.setRequestProperty("X-Title", "Yusuf AI - Sefa Abim")
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            Pair(code, stream?.bufferedReader()?.use { it.readText() } ?: "")
        } catch (e: Exception) { Pair(0, e.localizedMessage ?: "Network error") }
        finally { conn.disconnect() }
    }

    private fun addMessage(role: String, text: String) {
        val isUser = role == "user"
        val bubble = TextView(this).apply {
            this.text = text; textSize = 15f; setTextColor(Color.WHITE)
            setLineSpacing(dp(3).toFloat(), 1f); setPadding(dp(14), dp(11), dp(14), dp(11))
            background = rounded(if (isUser) Color.rgb(78, 55, 124) else panel, 17)
        }
        val row = LinearLayout(this).apply {
            gravity = if (isUser) Gravity.END else Gravity.START
            setPadding(0, dp(4), 0, dp(4))
        }
        row.addView(bubble, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * .84f).toInt(), -2))
        chat.addView(row)
        if (role == "user" || role == "assistant") history.put(JSONObject().put("role", role).put("content", text))
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return gen.generateKey()
    }
    private fun saveValue(name: String, value: String) {
        if (value.isBlank()) { prefs.edit().remove(name).apply(); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val packed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(name, Base64.getEncoder().encodeToString(packed)).apply()
    }
    private fun getValue(name: String): String {
        val packedText = prefs.getString(name, null) ?: return ""
        return try {
            val packed = Base64.getDecoder().decode(packedText)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
            String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8)
        } catch (_: Exception) { "" }
    }
    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }
}
