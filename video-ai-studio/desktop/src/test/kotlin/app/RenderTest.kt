package app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.primeraapp.vaistudio.core.*
import kotlinx.coroutines.GlobalScope
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

@OptIn(ExperimentalComposeUiApi::class)
class RenderTest {
    private fun shot(name: String, w: Int, h: Int, st: AppState) {
        val scene = ImageComposeScene(w, h, Density(1f)) { FluentTheme(st.settings.dark) { Shell(st) } }
        scene.render(0); scene.render(100_000_000)
        val img = scene.render(200_000_000)
        File("build/shots").mkdirs()
        File("build/shots/$name.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
    @Test fun screens() {
        val st = AppState(GlobalScope)
        shot("home", 1366, 768, st)
        st.page = Page.EDITOR
        st.edit("x") { it.copy(clips = listOf(TimelineClip(assetId = "a", uri = "file:///no.mp4", name = "video1.mp4", sourceDurationMs = 20000), TimelineClip(assetId = "b", uri = "file:///no2.mp4", name = "video2.mp4", sourceDurationMs = 10000)),
            subtitles = listOf(SubtitleCue(startMs = 0, endMs = 3000, text = "Hola, este es un subtítulo de prueba")), subtitleStyle = SubtitleStyle(anim = SubtitleAnim.POP, keywords = true)) }
        st.projectName = "Prueba"; st.playheadMs = 1000
        shot("editor", 1366, 768, st)
        shot("editor_small", 1000, 640, st)
        st.page = Page.SETTINGS; shot("settings", 1366, 768, st)
    }
}
