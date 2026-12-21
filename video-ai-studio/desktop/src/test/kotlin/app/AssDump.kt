package app
import com.primeraapp.vaistudio.core.*
import kotlin.test.Test
class AssDump { @Test fun dump() { if (System.getenv("KEEP_EXPORT") == null) return
 java.io.File("/tmp/t.ass").writeText(AssWriter.build(Timeline(subtitles = listOf(SubtitleCue(startMs = 0, endMs = 3000, text = "Hola mundo prueba")), subtitleStyle = SubtitleStyle(keywords = true)), 1080, 1920)) } }
