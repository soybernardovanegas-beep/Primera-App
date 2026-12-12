package com.primeraapp.vaistudio.core

/** Un video importado. Solo guarda referencias (Uri) y metadatos: nunca el video en memoria. */
data class MediaAsset(
    val id: String,
    val uri: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
) {
    val isPortrait: Boolean get() = height > width
    val resolutionLabel: String get() = "${width}x$height"
}

fun Long.formatDuration(): String {
    val totalSeconds = this / 1000
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    val tenths = (this % 1000) / 100
    return "%d:%02d.%d".format(m, s, tenths)
}
