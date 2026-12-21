package app

import org.json.JSONObject
import java.io.File

/** Carpetas del programa en Windows: %APPDATA%\\VideoAIStudio (en otros sistemas, ~/.video-ai-studio). */
object DesktopPaths {
    val root: File = (System.getenv("APPDATA")?.let { File(it, "VideoAIStudio") } ?: File(System.getProperty("user.home"), ".video-ai-studio")).also { it.mkdirs() }
    val projects = File(root, "proyectos").also { it.mkdirs() }
    val config = File(root, "config.json")
}

/** Ajustes del equipo (servicio de IA, tema, FFmpeg). El código del servicio queda solo en este archivo local; nunca se muestra en pantalla. */
data class Settings(val serviceUrl: String = "", val token: String = "", val dark: Boolean = true, val ffmpegDir: String = "", val navCollapsed: Boolean = false, val backupDir: String = "", val blurFit: Boolean = true,
    val logoPath: String = "", val logoOn: Boolean = false, val logoCorner: Int = 1, val logoSize: Float = 0.16f, val logoOpacity: Float = 0.85f, val copyDir: String = "", val proxyOn: Boolean = true) {
    companion object {
        fun load(): Settings = runCatching {
            val o = JSONObject(DesktopPaths.config.readText())
            Settings(o.optString("serviceUrl"), o.optString("token"), o.optBoolean("dark", true), o.optString("ffmpegDir"), o.optBoolean("navCollapsed", false), o.optString("backupDir"), o.optBoolean("blurFit", true),
                o.optString("logoPath"), o.optBoolean("logoOn", false), o.optInt("logoCorner", 1), o.optDouble("logoSize", 0.16).toFloat(), o.optDouble("logoOpacity", 0.85).toFloat(), o.optString("copyDir"), o.optBoolean("proxyOn", true))
        }.getOrDefault(Settings())
    }
    fun save() {
        val tmp = File(DesktopPaths.config.path + ".tmp")
        tmp.writeText(JSONObject().put("serviceUrl", serviceUrl).put("token", token).put("dark", dark).put("ffmpegDir", ffmpegDir).put("navCollapsed", navCollapsed).put("backupDir", backupDir).put("blurFit", blurFit).put("logoPath", logoPath).put("logoOn", logoOn).put("logoCorner", logoCorner).put("logoSize", logoSize.toDouble()).put("logoOpacity", logoOpacity.toDouble()).put("copyDir", copyDir).put("proxyOn", proxyOn).toString())
        if (!tmp.renameTo(DesktopPaths.config)) { DesktopPaths.config.delete(); tmp.renameTo(DesktopPaths.config) }
    }
}
