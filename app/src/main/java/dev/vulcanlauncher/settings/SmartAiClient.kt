package dev.vulcanlauncher.settings

import android.content.Context
import android.net.ConnectivityManager
import dev.vulcanlauncher.model.AI_MAX_REPLY
import dev.vulcanlauncher.model.AI_MODEL_LLAMA
import dev.vulcanlauncher.model.aiBearer
import dev.vulcanlauncher.model.aiFits
import dev.vulcanlauncher.model.aiHeaderOk
import dev.vulcanlauncher.model.aiTarget
import dev.vulcanlauncher.model.detectTarget
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

// The launcher's only network code: one HTTPS POST to the Cloudflare address the owner entered, on a tap. Smart
// folders send app names; weather on the wallpaper sends a small copy of the picture to find the object on it.

/**
 * The AI connection. Kept in its own preferences file, so the token is never in a launcher backup or export.
 */
private const val SEALED = "Sealed"

class AiPrefs(context: Context) {
    val p = context.getSharedPreferences("ai", Context.MODE_PRIVATE)

    var endpoint: String
        get() = p.getString("endpoint", "")!!
        set(v) = p.edit().putString("endpoint", v.trim()).apply()
    var token: String
        get() = secret("token")
        set(v) = keep("token", v.trim())
    var header: String
        get() = p.getString("header", "")!!
        set(v) = p.edit().putString("header", v.trim()).apply()
    var value: String
        get() = secret("value")
        set(v) = keep("value", v.trim())
    var model: String
        get() = p.getString("model", AI_MODEL_LLAMA)!!
        set(v) = p.edit().putString("model", v.trim()).apply()
    var offline: Boolean
        get() = p.getBoolean("offline", false)
        set(v) = p.edit().putBoolean("offline", v).apply()
    var unmeteredOnly: Boolean
        get() = p.getBoolean("unmetered", false)
        set(v) = p.edit().putBoolean("unmetered", v).apply()
    var limitKb: Int
        get() = p.getInt("limitKb", 256)
        set(v) = p.edit().putInt("limitKb", v).apply()

    private val opened = HashMap<String, String>()

    /** A secret kept sealed; one an earlier build left in the clear is sealed the first time it is read. */
    private fun secret(name: String): String =
        opened.getOrPut(name) {
            val plain = p.getString(name, null)
            if (plain != null) {
                keep(name, plain)
                plain
            } else p.getString(name + SEALED, null)?.let(::unseal).orEmpty()
        }

    private fun keep(name: String, v: String) {
        val sealed = if (v.isEmpty()) null else seal(v)
        val edit = p.edit().remove(name).remove(name + SEALED)
        // ponytail: a phone whose keystore fails keeps it as before, in the app's private preferences.
        if (sealed != null) edit.putString(name + SEALED, sealed) else if (v.isNotEmpty()) edit.putString(name, v)
        edit.apply()
        opened[name] = v
    }

    val ready
        get() = aiTarget(endpoint) != null && token.isNotEmpty()

    /** Bytes sent and received today (the request and answer bodies, not what the operator bills). */
    fun used(): Pair<Long, Long> =
        if (p.getString("day", "") != LocalDate.now().toString()) 0L to 0L
        else p.getLong("sent", 0) to p.getLong("received", 0)

    fun count(sent: Int, received: Int) {
        val (s, r) = used()
        p.edit()
            .putString("day", LocalDate.now().toString())
            .putLong("sent", s + sent)
            .putLong("received", r + received)
            .apply()
    }
}

/** Why a request may not go out now. */
enum class AiBlock {
    OFFLINE,
    SETUP,
    NO_NETWORK,
    METERED,
    LIMIT,
}

fun aiBlock(context: Context, prefs: AiPrefs, sent: Int = 0): AiBlock? {
    if (prefs.offline) return AiBlock.OFFLINE
    if (!prefs.ready) return AiBlock.SETUP
    val net = context.getSystemService(ConnectivityManager::class.java)
    if (net.activeNetwork == null) return AiBlock.NO_NETWORK
    if (prefs.unmeteredOnly && net.isActiveNetworkMetered) return AiBlock.METERED
    val (s, r) = prefs.used()
    if (!aiFits(s + r, sent, prefs.limitKb)) return AiBlock.LIMIT
    return null
}

/** Sends [body] and returns the answer's text; throws with a short reason. Call off the main thread. */
fun aiPost(prefs: AiPrefs, body: String): String =
    send(prefs, aiTarget(prefs.endpoint) ?: error("URL"), body.toByteArray(), "application/json")

/** The objects on [jpeg], as the detector's JSON. */
fun aiDetect(prefs: AiPrefs, jpeg: ByteArray): String =
    send(prefs, detectTarget(prefs.endpoint) ?: error("URL"), jpeg, "application/octet-stream")

private fun send(prefs: AiPrefs, url: String, bytes: ByteArray, type: String): String {
    check(aiHeaderOk(prefs.header, prefs.value) && prefs.token.all { it.code in 32..126 }) { "header/token" }
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.instanceFollowRedirects = false
        c.connectTimeout = 10_000
        c.readTimeout = 30_000
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Authorization", aiBearer(prefs.token))
        c.setRequestProperty("Content-Type", type)
        if (prefs.header.isNotEmpty())
            c.setRequestProperty(
                prefs.header,
                if (prefs.header.equals("cf-aig-authorization", true)) aiBearer(prefs.value) else prefs.value,
            )
        prefs.count(bytes.size, 0)
        c.outputStream.use { it.write(bytes) }
        val code = c.responseCode
        check(code in 200..299) { "HTTP $code" }
        val out = ByteArrayOutputStream()
        c.inputStream.use { input ->
            val chunk = ByteArray(4096)
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                out.write(chunk, 0, n)
                check(out.size() <= AI_MAX_REPLY) { "too large" }
            }
        }
        prefs.count(0, out.size())
        return String(out.toByteArray())
    } finally {
        c.disconnect()
    }
}
