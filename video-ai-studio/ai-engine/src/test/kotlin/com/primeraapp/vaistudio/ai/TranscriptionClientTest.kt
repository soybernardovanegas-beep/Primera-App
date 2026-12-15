package com.primeraapp.vaistudio.ai

import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** Servidor HTTP mínimo con ServerSocket (el de com.sun no está visible en pruebas de Android). */
class TranscriptionClientTest {
    private lateinit var server: ServerSocket
    private lateinit var base: String
    private var lastToken: String? = null
    private var lastType: String? = null
    private var lastBytes = 0
    private var lastQuery: String? = null
    private var lastBody: String? = null
    private var status = 200
    @Volatile private var dropNext = 0   // cuántas conexiones cortar de golpe antes de responder bien
    @Volatile private var accepted = 0
    private var reply = """{"cues":[{"startMs":0,"endMs":1500,"text":"Hola"},{"startMs":1500,"endMs":1500,"text":"vacío"},{"startMs":2000,"endMs":3000,"text":"  "}]}"""
    private val audio = File.createTempFile("audio_test", ".m4a").apply { writeBytes(ByteArray(1000) { it.toByte() }); deleteOnExit() }

    @Before fun up() {
        server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        base = "http://127.0.0.1:${server.localPort}"
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val sock = try { server.accept() } catch (e: Exception) { return@thread }
                accepted++
                if (dropNext > 0) { dropNext--; sock.close(); continue }
                sock.use {
                    val inp = it.getInputStream().buffered()
                    fun line(): String { val sb = StringBuilder(); while (true) { val c = inp.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) sb.append(c.toChar()) }; return sb.toString() }
                    val reqLine = line()
                    lastQuery = reqLine.substringAfter('?').substringBefore(' ')
                    val h = mutableMapOf<String, String>()
                    while (true) { val l = line(); if (l.isEmpty()) break; h[l.substringBefore(':').lowercase()] = l.substringAfter(':').trim() }
                    lastToken = h["x-app-token"]; lastType = h["content-type"]
                    val len = h["content-length"]?.toInt() ?: 0
                    val bodyBytes = inp.readNBytes(len); lastBytes = bodyBytes.size; lastBody = String(bodyBytes)
                    val b = reply.toByteArray()
                    it.getOutputStream().write("HTTP/1.1 $status X\r\ncontent-type: application/json\r\ncontent-length: ${b.size}\r\nconnection: close\r\n\r\n".toByteArray() + b)
                    it.getOutputStream().flush()
                }
            }
        }
    }
    @After fun down() { server.close() }

    private fun client(token: String = "t", https: Boolean = false, url: String = base) = TranscriptionClient(url, token, requireHttps = https)

    @Test fun sendsAudioAndParsesCuesDroppingInvalid() {
        val cues = client("secreto").transcribe(audio, "audio/mp4", "es", 5000)
        assertEquals(1, cues.size); assertEquals("Hola", cues[0].text)
        assertEquals("secreto", lastToken); assertEquals("audio/mp4", lastType); assertEquals(1000, lastBytes)
        assertEquals("lang=es&durationMs=5000", lastQuery)
    }

    @Test fun unauthorizedIsExplained() {
        status = 401; reply = """{"error":"no autorizado"}"""
        val e = assertThrows(TranscriptionException::class.java) { client().transcribe(audio, "audio/mp4", "es", 1) }
        assertTrue(e.message!!.contains("código"))
    }

    @Test fun serverErrorIncludesReason() {
        status = 502; reply = """{"error":"Gemini respondió 429"}"""
        val e = assertThrows(TranscriptionException::class.java) { client().transcribe(audio, "audio/mp4", "es", 1) }
        assertTrue(e.message!!.contains("429"))
    }

    @Test fun busyServerIsFlaggedForRetryAndExplained() {
        status = 502; reply = """{"error":"Gemini respondió 503"}"""
        val e = assertThrows(TranscriptionException::class.java) { client().transcribe(audio, "audio/mp4", "es", 1) }
        assertTrue(e.busy); assertTrue(e.message!!.contains("saturado")); assertTrue(e.message!!.contains("503"))
    }

    @Test fun unreachableServiceIsFlaggedForRetry() {
        val c = TranscriptionClient("http://no-existe.invalid", "t", requireHttps = false, netRetryDelaysMs = emptyList())
        val e = assertThrows(TranscriptionException::class.java) { c.transcribe(audio, "audio/mp4", "es", 1) }
        assertTrue(e.busy); assertTrue(e.message!!.contains("conectar") || e.message!!.contains("encontrar"))
    }

    @Test fun cutConnectionIsRetriedWithFreshConnectionAndRecovers() {
        dropNext = 2
        val c = TranscriptionClient(base, "t", requireHttps = false, netRetryDelaysMs = listOf(5, 5))
        assertEquals("Hola", c.transcribe(audio, "audio/mp4", "es", 5000)[0].text)
        assertEquals(3, accepted)
    }

    @Test fun cutConnectionGivesUpAfterTheRetries() {
        dropNext = 10
        val c = TranscriptionClient(base, "t", requireHttps = false, netRetryDelaysMs = listOf(5, 5))
        val e = assertThrows(TranscriptionException::class.java) { c.transcribe(audio, "audio/mp4", "es", 5000) }
        assertTrue(e is NetworkException && e.busy); assertEquals(3, accepted)
    }

    @Test fun httpErrorsAreNotRetriedByTheNetworkLayer() {
        status = 502; reply = "{\"error\":\"Gemini respondió 503\"}"
        val c = TranscriptionClient(base, "t", requireHttps = false, netRetryDelaysMs = listOf(5, 5))
        assertThrows(TranscriptionException::class.java) { c.transcribe(audio, "audio/mp4", "es", 1) }
        assertEquals(1, accepted)
    }

    @Test fun redirectMeansWrongAddressAndIsExplained() {
        status = 302; reply = ""
        val e = assertThrows(TranscriptionException::class.java) { client().transcribe(audio, "audio/mp4", "es", 1) }
        assertTrue(e.message!!.contains("dirección")); assertFalse(e.busy)
    }

    @Test fun badCodeIsNotRetried() {
        status = 401; reply = """{"error":"no autorizado"}"""
        assertFalse(assertThrows(TranscriptionException::class.java) { client().transcribe(audio, "audio/mp4", "es", 1) }.busy)
    }

    @Test fun garbageResponseIsHandled() {
        reply = "no json"
        assertThrows(TranscriptionException::class.java) { client().transcribe(audio, "audio/mp4", "es", 1) }
    }

    @Test fun httpIsRejectedByDefaultAndMissingConfigToo() {
        assertThrows(TranscriptionException::class.java) { client(https = true).transcribe(audio, "audio/mp4", "es", 1) }
        assertThrows(TranscriptionException::class.java) { client(token = " ").transcribe(audio, "audio/mp4", "es", 1) }
        assertThrows(TranscriptionException::class.java) { client(url = "").transcribe(audio, "audio/mp4", "es", 1) }
    }

    @Test fun unreachableServerIsHandled() {
        server.close()
        assertThrows(TranscriptionException::class.java) { client().transcribe(audio, "audio/mp4", "es", 1) }
    }

    // ---- asistente y generador ----
    @Test fun assistantParsesAndSendsContext() {
        reply = """{"actions":[{"type":"remove_silences","sensitivity":0.8,"minSilenceMs":900},{"type":"subtitle_style","style":"amarillo","size":null}],"unsupported":["Música"]}"""
        val p = client().assistant("quita silencios", 58_000, 3, false)
        assertEquals(2, p.actions.size); assertEquals(listOf("Música"), p.unsupported)
        assertTrue(lastBody!!.contains("quita silencios") && lastBody!!.contains("58000") && lastBody!!.contains("clipCount"))
        assertEquals("application/json", lastType)
    }

    @Test fun generateParsesContent() {
        reply = """{"hooks":["a","b"],"script":"hola","ctas":[],"onScreenTexts":["x"],"titles":["t"],"description":"d","hashtags":["#uno","dos tres"]}"""
        val c = client().generate("idea")
        assertEquals(listOf("a", "b"), c.hooks); assertEquals(listOf("uno", "dostres"), c.hashtags)
    }

    @Test fun jsonCallsShareErrorHandling() {
        status = 401; reply = "{}"
        assertTrue(assertThrows(TranscriptionException::class.java) { client().assistant("x", 1, 1, false) }.message!!.contains("código"))
        assertThrows(TranscriptionException::class.java) { client(https = true).generate("x") }
    }

    @Test fun dailyLimitShowsServerMessage() {
        status = 429; reply = """{"error":"Llegaste al límite diario (30) de este tipo de uso."}"""
        assertTrue(assertThrows(TranscriptionException::class.java) { client().generate("x") }.message!!.contains("límite diario"))
    }
}
