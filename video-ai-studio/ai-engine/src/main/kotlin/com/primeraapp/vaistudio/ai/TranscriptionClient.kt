package com.primeraapp.vaistudio.ai

import com.primeraapp.vaistudio.core.SubtitleCue
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** [busy] = el servicio o Gemini están saturados un momento (502/503/504): vale la pena reintentar en unos segundos. */
open class TranscriptionException(message: String, val busy: Boolean = false) : Exception(message)

/** La conexión se cortó o no se pudo abrir (antes de recibir respuesta del servicio): se reintenta enseguida con una conexión nueva. */
class NetworkException(message: String) : TranscriptionException(message, busy = true)

/**
 * Cliente del servicio de transcripción propio (ver /backend). La app no habla nunca con Gemini
 * directamente: así la clave API no está en el APK.
 */
class TranscriptionClient(
    private val baseUrl: String,
    private val token: String,
    private val requireHttps: Boolean = true,
    /** Pausas entre reintentos inmediatos cuando la conexión se corta a mitad de envío (poca señal, cambio de Wi-Fi). */
    private val netRetryDelaysMs: List<Long> = listOf(1_500, 4_000),
) {
    fun transcribe(audio: File, mime: String, lang: String, durationMs: Long, verbatim: Boolean = false): List<SubtitleCue> {
        var attempt = 0
        while (true) {
            try { return transcribeOnce(audio, mime, lang, durationMs, verbatim) }
            catch (e: NetworkException) {
                if (attempt >= netRetryDelaysMs.size) throw e
                Thread.sleep(netRetryDelaysMs[attempt++])
            }
        }
    }

    private fun transcribeOnce(audio: File, mime: String, lang: String, durationMs: Long, verbatim: Boolean): List<SubtitleCue> {
        val base = baseUrl.trim().trimEnd('/')
        if (base.isEmpty() || token.isBlank()) throw TranscriptionException("Configura la dirección y el código del servicio de transcripción.")
        if (requireHttps && !base.startsWith("https://")) throw TranscriptionException("La dirección debe empezar con https:// (el audio viaja cifrado).")
        if (audio.length() > MAX_BYTES) throw TranscriptionException("El audio pesa ${audio.length() / 1_048_576} MB; el máximo es ${MAX_BYTES / 1_048_576} MB (~14 min).")

        val conn = URL("$base/transcribe?lang=$lang&durationMs=$durationMs" + if (verbatim) "&verbatim=1" else "").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 180_000
            conn.setRequestProperty("content-type", mime)
            conn.setRequestProperty("x-app-token", token); conn.setRequestProperty("Connection", "close")   // sin reutilizar conexiones viejas (daban "Broken pipe")
            conn.setFixedLengthStreamingMode(audio.length())
            audio.inputStream().use { i -> conn.outputStream.use { o -> i.copyTo(o) } }

            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) throw failure(code, body)
            val arr = JSONObject(body).getJSONArray("cues")
            return (0 until arr.length()).map { arr.getJSONObject(it) }.map {
                SubtitleCue(startMs = it.getLong("startMs"), endMs = it.getLong("endMs"), text = it.getString("text"))
            }.filter { it.endMs > it.startMs && it.text.isNotBlank() }
        } catch (e: TranscriptionException) {
            throw e
        } catch (e: java.io.IOException) {
            throw connectFailure(e)
        } catch (e: org.json.JSONException) {
            throw TranscriptionException("El servicio respondió algo inesperado.")
        } finally {
            conn.disconnect()
        }
    }

    /** Pide al servicio un plan de acciones para una instrucción en lenguaje natural. Solo viaja texto y metadatos. */
    fun assistant(instruction: String, durationMs: Long, clipCount: Int, hasSubtitles: Boolean): AssistantPlan =
        AssistantParser.parse(postJson("/assistant", JSONObject().put("instruction", instruction).put("context",
            JSONObject().put("durationMs", durationMs).put("clipCount", clipCount).put("hasSubtitles", hasSubtitles))))

    /** La IA elige los mejores reels por lo que se dice. Solo viaja el TEXTO de los subtítulos (no audio ni video). */
    fun reels(cues: List<SubtitleCue>, count: Int, reelSec: Int, durationMs: Long, lang: String = "es"): List<ReelPick> {
        val arr = org.json.JSONArray()
        cues.forEach { arr.put(JSONObject().put("start", it.startMs).put("end", it.endMs).put("text", it.text)) }
        return ReelParser.parse(postJson("/reels", JSONObject().put("cues", arr).put("count", count).put("reelSec", reelSec).put("lang", lang)), durationMs, count)
    }

    /** La IA elige la música de cada reel entre las canciones de la biblioteca. Viajan nombres, estilos y duraciones; nunca audio. */
    fun music(reels: List<Triple<String, String, String>>, tracks: List<com.primeraapp.vaistudio.core.MusicTrack>, lang: String = "es"): List<MusicChoice> {
        val r = org.json.JSONArray(); reels.forEach { (title, reason, text) -> r.put(JSONObject().put("title", title).put("reason", reason).put("text", text)) }
        val t = org.json.JSONArray(); tracks.forEach { t.put(JSONObject().put("id", it.id).put("name", it.name).put("durationMs", it.durationMs).put("tags", org.json.JSONArray(it.tags)).put("energy", it.energy.toDouble()).put("bpm", it.bpm)) }
        return MusicParser.parse(postJson("/music", JSONObject().put("reels", r).put("tracks", t).put("lang", lang)), reels.size, tracks.map { it.id }.toSet())
    }

    /** La IA propone textos animados cortos para los momentos importantes. Solo viaja el TEXTO de los subtítulos (no audio ni video). */
    fun callouts(cues: List<SubtitleCue>, max: Int, durationMs: Long, lang: String = "es"): List<com.primeraapp.vaistudio.core.Callout> {
        val arr = org.json.JSONArray()
        cues.forEach { arr.put(JSONObject().put("start", it.startMs).put("end", it.endMs).put("text", it.text)) }
        return CalloutParser.parse(postJson("/callouts", JSONObject().put("cues", arr).put("max", max).put("lang", lang)), durationMs, max)
    }

    /** La IA propone qué imágenes ilustrar y cuándo. Solo viaja el TEXTO de los subtítulos. */
    fun visuals(cues: List<SubtitleCue>, max: Int, durationMs: Long, lang: String = "es"): List<com.primeraapp.vaistudio.core.VisualPlan> {
        val arr = org.json.JSONArray()
        cues.forEach { arr.put(JSONObject().put("start", it.startMs).put("end", it.endMs).put("text", it.text)) }
        return VisualParser.parse(postJson("/visuals", JSONObject().put("cues", arr).put("max", max).put("lang", lang)), durationMs, max)
    }

    /** Genera UNA imagen a partir de una descripción (cuesta dinero en Gemini). Devuelve los bytes (PNG/JPEG). Solo viaja la descripción. */
    fun image(prompt: String, aspect: String = "1:1"): ByteArray = VisualParser.decodeImage(postJson("/image", JSONObject().put("prompt", prompt).put("aspect", aspect)))

    fun generate(idea: String, lang: String = "es"): GeneratedContent =
        ContentParser.parse(postJson("/generate", JSONObject().put("idea", idea).put("lang", lang)))

    /** Uso de hoy de todo el equipo. Solo funciona con el código de administrador. */
    fun teamUsage(): String {
        val base = checkConfig()
        val conn = URL("$base/admin/usage").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000; conn.readTimeout = 20_000
            conn.setRequestProperty("x-app-token", token); conn.setRequestProperty("Connection", "close")   // sin reutilizar conexiones viejas (daban "Broken pipe")
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
            if (code == 401) throw TranscriptionException("Este código no es de administrador (define ADMIN_CODE en el servicio).")
            if (code !in 200..299) throw failure(code, text)
            val team = JSONObject(text).getJSONArray("team")
            val labels = listOf("transcribe" to "subtítulos", "assistant" to "asistente/reels/música", "generate" to "generador", "image" to "imágenes")
            return (0 until team.length()).joinToString("\n") { i ->
                val p = team.getJSONObject(i); val k = p.getJSONObject("kinds")
                p.optString("name", "?") + ": " + labels.joinToString(", ") { (key, l) -> k.optJSONObject(key)?.let { x -> (if (Usage.isNearLimit(x.optInt("used"), if (x.isNull("limit")) null else x.optInt("limit"))) "⚠ " else "") + "$l ${x.optInt("used")}" + (if (x.isNull("limit")) "" else "/${x.optInt("limit")}") } ?: "$l -" }
            }
        } catch (e: TranscriptionException) { throw e
        } catch (e: java.io.IOException) { throw connectFailure(e)
        } catch (e: org.json.JSONException) { throw TranscriptionException("El servicio respondió algo inesperado.")
        } finally { conn.disconnect() }
    }

    /** Uso de hoy de esta persona (no gasta nada). */
    fun usage(): Usage {
        val base = checkConfig()
        val conn = URL("$base/usage").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000; conn.readTimeout = 20_000
            conn.setRequestProperty("x-app-token", token); conn.setRequestProperty("Connection", "close")   // sin reutilizar conexiones viejas (daban "Broken pipe")
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) throw failure(code, text)
            return Usage.parse(JSONObject(text))
        } catch (e: TranscriptionException) { throw e
        } catch (e: java.io.IOException) { throw connectFailure(e)
        } catch (e: org.json.JSONException) { throw TranscriptionException("El servicio respondió algo inesperado.")
        } finally { conn.disconnect() }
    }

    private fun postJson(path: String, body: JSONObject): JSONObject {
        val base = checkConfig()
        val bytes = body.toString().toByteArray()
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"; conn.doOutput = true
            conn.connectTimeout = 15_000; conn.readTimeout = 90_000
            conn.setRequestProperty("content-type", "application/json"); conn.setRequestProperty("x-app-token", token); conn.setRequestProperty("Connection", "close")   // sin reutilizar conexiones viejas (daban "Broken pipe")
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) throw failure(code, text)
            return JSONObject(text)
        } catch (e: TranscriptionException) { throw e
        } catch (e: java.io.IOException) { throw connectFailure(e)
        } catch (e: org.json.JSONException) { throw TranscriptionException("El servicio respondió algo inesperado.")
        } finally { conn.disconnect() }
    }

    private fun checkConfig(): String {
        val base = baseUrl.trim().trimEnd('/')
        if (base.isEmpty() || token.isBlank()) throw TranscriptionException("Configura la dirección y el código del servicio de transcripción.")
        if (requireHttps && !base.startsWith("https://")) throw TranscriptionException("La dirección debe empezar con https:// (los datos viajan cifrados).")
        return base
    }

    /** Sin internet, DNS caído o corte a mitad de envío: casi siempre pasajero (cambio de Wi-Fi a datos, poca señal), así que se marca para reintentar. */
    private fun connectFailure(e: java.io.IOException) = NetworkException(
        if (e is java.net.UnknownHostException) "El teléfono no pudo encontrar el servicio (sin internet o DNS caído un momento). Revisa tu conexión y vuelve a intentar."
        else "No pude conectar con el servicio: ${e.message}")

    private fun failure(code: Int, body: String) = TranscriptionException(describeError(code, body), busy = code in BUSY_CODES)

    private fun describeError(code: Int, body: String): String {
        val reason = runCatching { JSONObject(body).getString("error") }.getOrNull()
        return when (code) {
            401 -> "El código del servicio no es correcto."
            413 -> "El audio es demasiado grande para el servicio."
            429 -> reason ?: "Llegaste al límite diario de uso."
            in BUSY_CODES -> "Gemini (la IA de Google) está saturado en este momento (código $code" + (reason?.let { ": $it" }.orEmpty()) +
                "). Es pasajero: espera un minuto y vuelve a intentar. Este intento no gastó tu límite diario."
            301, 302, 303, 307, 308 -> "La dirección del servicio está mal: redirige a otra página (código $code). Debe ser solo la dirección del backend, por ejemplo https://video-ai-backend-6nc8.onrender.com, sin nada después."
            404 -> "No encontré el servicio en esa dirección (código 404). Revisa que sea solo la dirección del backend, sin nada después."
            else -> "El servicio respondió $code" + (reason?.let { ": $it" }.orEmpty())
        }
    }

    companion object { const val MAX_BYTES = 14L * 1024 * 1024; val BUSY_CODES = setOf(502, 503, 504) }
}
