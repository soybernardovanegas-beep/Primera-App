package app
import com.primeraapp.vaistudio.core.*
import kotlin.test.*
class ReelsTest { @Test fun reelSliceKeepsSubsAndFit() {
    val tl = Timeline(clips = listOf(TimelineClip(assetId = "a", uri = "file:///a.mp4", name = "a", sourceDurationMs = 60_000, fitAmount = 1f)), subtitles = listOf(SubtitleCue(startMs = 10_000, endMs = 12_000, text = "x"), SubtitleCue(startMs = 50_000, endMs = 52_000, text = "y")))
    val r = TimelineOps.setFitAll(TimelineOps.reel(tl, 9_000, 20_000), 0f)
    assertEquals(11_000, r.totalMs); assertEquals(1, r.subtitles.size); assertEquals(1_000, r.subtitles[0].startMs); assertEquals(0f, r.clips[0].fitAmount) } }
