package app

import com.primeraapp.vaistudio.core.*
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class ExportFormat(val label: String, val w: Int, val h: Int) {
    VERTICAL("Vertical 1080×1920 (Reels, TikTok)", 1080, 1920), FEED("Feed 4:5 1080×1350", 1080, 1350), HORIZONTAL("Horizontal 1920×1080", 1920, 1080), SQUARE("Cuadrado 1080×1080", 1080, 1080)
}

/** Subtítulos y textos como archivo ASS (libass lo dibuja dentro de FFmpeg): forma, colores, palabras clave y animaciones. */
object AssWriter {
    private fun t(ms: Long): String { val c = ms.coerceAtLeast(0) / 10; return "%d:%02d:%02d.%02d".format(c / 360000, (c / 6000) % 60, (c / 100) % 60, c % 100) }
    private fun col(argb: Long): String = "&H00%02X%02X%02X".format((argb and 0xFF).toInt(), ((argb shr 8) and 0xFF).toInt(), ((argb shr 16) and 0xFF).toInt())
    private fun colA(argb: Long): String = "&H%02X%02X%02X%02X".format(255 - ((argb shr 24) and 0xFF).toInt(), (argb and 0xFF).toInt(), ((argb shr 8) and 0xFF).toInt(), ((argb shr 16) and 0xFF).toInt())
    private fun alpha(argb: Long): String = "&H%02X&".format(255 - ((argb shr 24) and 0xFF).toInt())
    private fun esc(s: String) = s.replace("\\", "").replace("{", "(").replace("}", ")").replace("\r", "").replace("\n", "\\N")
    private fun font(id: String) = when (id) { "podcast" -> "Segoe UI Black" to 0; "condensada" -> "Arial Narrow" to 1; "elegante" -> "Georgia" to 1; else -> "Segoe UI Semibold" to 0 }

    fun build(tl: Timeline, w: Int, h: Int): String {
        val st = tl.subtitleStyle
        val sb = StringBuilder()
        sb.append("[Script Info]\nScriptType: v4.00+\nPlayResX: $w\nPlayResY: $h\nWrapStyle: 0\nScaledBorderAndShadow: yes\n\n[V4+ Styles]\n")
        sb.append("Format: Name,Fontname,Fontsize,PrimaryColour,SecondaryColour,OutlineColour,BackColour,Bold,Italic,Underline,StrikeOut,ScaleX,ScaleY,Spacing,Angle,BorderStyle,Outline,Shadow,Alignment,MarginL,MarginR,MarginV,Encoding\n")
        val (fn, bold) = font(st.font)
        val size = st.sizePx * w / 1080
        val box = st.shape != SubtitleShape.NONE
        sb.append("Style: Sub,$fn,$size,${col(st.textColor)},${col(st.textColor)},${if (box) colA(st.bgColor) else "&H00000000"},&H80000000,$bold,0,0,0,100,100,0,0,${if (box) 3 else 1},${if (box) size / 4 else 3},${if (box) 0 else 2},5,${w / 20},${w / 20},0,1\n")
        sb.append("Style: Txt,Segoe UI Semibold,1,&H00000000,&H00000000,&H00000000,&H00000000,1,0,0,0,100,100,0,0,3,10,0,5,${w / 20},${w / 20},0,1\n\n")
        sb.append("[Events]\nFormat: Layer,Start,End,Style,Name,MarginL,MarginR,MarginV,Effect,Text\n")
        if (!tl.subtitlesHidden) tl.subtitles.forEach { c ->
            val y = (st.yFraction * h).toInt(); val x = w / 2
            val dur = c.endMs - c.startMs
            val words = c.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val keys = if (st.keywords) KeyWords.pick(c.text) else emptySet()
            var pos = "\\pos($x,$y)"
            var anim = ""
            when (st.anim) {
                SubtitleAnim.FADE -> anim = "\\fad(250,200)"
                SubtitleAnim.POP -> anim = "\\fad(80,120)\\fscx70\\fscy70\\t(0,180,\\fscx100\\fscy100)"
                SubtitleAnim.RISE -> { pos = "\\move($x,${y + h / 25},$x,$y,0,300)"; anim = "\\fad(250,150)" }
                SubtitleAnim.ZOOM -> anim = "\\fad(150,150)\\fscx115\\fscy115\\t(0,${dur.coerceAtLeast(200)},\\fscx100\\fscy100)"
                SubtitleAnim.BOUNCE -> anim = "\\fad(60,100)\\fscx60\\fscy60\\t(0,140,\\fscx118\\fscy118)\\t(140,260,\\fscx100\\fscy100)"
                else -> {}
            }
            val body = buildString {
                var acc = 0
                val total = words.sumOf { it.length + 1 }.coerceAtLeast(1)
                words.forEachIndexed { i, wd ->
                    if (i > 0) append(' ')
                    val tags = StringBuilder()
                    if (st.anim == SubtitleAnim.WORDS) { val at = (dur * 0.7 * acc / total).toLong(); tags.append("\\alpha&HFF&\\t($at,$at,\\alpha${alpha(0xFF000000)})") }
                    if (i in keys) tags.append("\\c${col(st.keywordColor)}")
                    if (tags.isNotEmpty()) append("{$tags}")
                    append(esc(wd))
                    if (i in keys) append("{\\c${col(st.textColor)}}")
                    acc += wd.length + 1
                }
            }
            sb.append("Dialogue: 1,${t(c.startMs)},${t(c.endMs)},Sub,,0,0,0,,{\\an5$pos$anim}$body\n")
        }
        tl.texts.forEach { o ->
            val y = (o.yFraction * h).toInt()
            val fade = when (o.anim) { TextAnim.FADE -> "\\fad(300,250)"; TextAnim.POP -> "\\fad(60,100)\\fscx70\\fscy70\\t(0,200,\\fscx100\\fscy100)"; TextAnim.SLIDE -> "\\move(${w / 2},${y + h / 25},${w / 2},$y,0,300)\\fad(250,150)"; else -> "" }
            val pos = if (o.anim == TextAnim.SLIDE) "" else "\\pos(${w / 2},$y)"
            sb.append("Dialogue: 2,${t(o.startMs)},${t(o.endMs)},Txt,,0,0,0,,{\\an5$pos$fade\\fs${o.sizePx * w / 1080}\\c${col(o.textColor)}\\3c${col(o.bgColor)}\\bord${o.sizePx * w / 1080 / 4}}${esc(o.text)}\n")
        }
        return sb.toString()
    }
}

/** Marca de agua: [corner] 0=arriba izq., 1=arriba der., 2=abajo izq., 3=abajo der.; [size] = ancho respecto al video; [opacity] 0..1. */
data class LogoSpec(val file: File, val corner: Int = 1, val size: Float = 0.16f, val opacity: Float = 0.85f)

class ExportRequest(val tl: Timeline, val format: ExportFormat, val out: File, val resolve: (TimelineClip) -> File?, val hasAudio: (File) -> Boolean, val draft: Boolean = false, val blurFit: Boolean = false, val logo: LogoSpec? = null) {
    val w get() = if (draft) format.w / 2 else format.w
    val h get() = if (draft) format.h / 2 else format.h
}

object Exporter {
    private fun f(x: Double) = String.format(Locale.US, "%.3f", x)

    private fun imgInputs(tl: Timeline, r: ExportRequest): Int = tl.images.count { im -> runCatching { if (im.uri.startsWith("file:")) File(java.net.URI(im.uri)) else File(im.uri) }.getOrNull()?.isFile == true }

    /** Filtros de color (brillo, contraste, saturación, temperatura y filtro) o null si es neutro. */
    fun colorFilters(c: ColorAdjust): String? {
        if (c.isNeutral) return null
        val l = mutableListOf<String>()
        if (c.brightness != 0f || c.contrast != 0f || c.saturation != 0f) l += "eq=brightness=${f(c.brightness.toDouble())}:contrast=${f(1.0 + c.contrast)}:saturation=${f(1.0 + c.saturation)}"
        var t = c.temperature.toDouble()
        if (c.filter == ColorFilter.WARM) t += 0.5 else if (c.filter == ColorFilter.COOL) t -= 0.5
        if (t != 0.0) { val k = t.coerceIn(-1.0, 1.0) * 0.2; l += "colorbalance=rs=${f(k)}:gs=0:bs=${f(-k)}:rm=${f(k)}:bm=${f(-k)}" }
        if (c.filter == ColorFilter.BW) l += "hue=s=0"
        return l.joinToString(",").ifEmpty { null }
    }

    /** Arma la orden de FFmpeg. Devuelve (argumentos, nombre del .ass escrito en [workDir]). Lanza si falta algún video. */
    fun command(ff: String, r: ExportRequest, workDir: File): List<String> {
        val tl = r.tl; val w = r.w; val h = r.h
        require(tl.clips.isNotEmpty()) { "No hay clips para exportar." }
        File(workDir, "subs.ass").writeText(AssWriter.build(tl, w, h), Charsets.UTF_8)
        val args = mutableListOf(ff, "-y", "-hide_banner", "-loglevel", "error", "-progress", "pipe:1", "-nostats")
        val fg = StringBuilder()
        tl.clips.forEachIndexed { i, c ->
            val file = r.resolve(c) ?: throw IllegalStateException("No encuentro el video «${c.name}». Usa «Ubicar video» en el panel de clips.")
            args += listOf("-ss", f(c.startMs / 1000.0), "-t", f((c.endMs - c.startMs) / 1000.0), "-i", file.absolutePath)
            val sp = c.speed.toDouble()
            val dur = c.durationMs / 1000.0
            val fit = c.fitAmount >= 0.5f
            val pre = StringBuilder()
            when (((c.rotation % 360) + 360) % 360) { 90 -> pre.append("transpose=2,"); 180 -> pre.append("hflip,vflip,"); 270 -> pre.append("transpose=1,") }
            if (c.zoom > 1.001f) pre.append("crop=iw/${f(c.zoom.toDouble())}:ih/${f(c.zoom.toDouble())}:(iw-iw/${f(c.zoom.toDouble())})*(1+${f(c.panX.toDouble())})/2:(ih-ih/${f(c.zoom.toDouble())})*(1+${f(c.panY.toDouble())})/2,")
            val scale = if (fit) "scale=$w:$h:force_original_aspect_ratio=decrease,pad=$w:$h:(ow-iw)/2:(oh-ih)/2:black"
                else "scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h:(iw-$w)*(1+${f(c.reframeX.toDouble())})/2:(ih-$h)/2"
            val stab = if (c.stab != null && File(workDir, "stab_$i.trf").exists()) "vidstabtransform=input=stab_$i.trf:smoothing=12:zoom=${(((c.stab!!.zoom - 1f) * 100).coerceIn(0f, 20f)).toInt()},unsharp=5:5:0.4," else ""
            val flip = if (c.flipH) ",hflip" else ""
            val keyed = c.fx.keyColor != 0L
            val lab = if (keyed) "r$i" else "v$i"
            val fx = StringBuilder()
            colorFilters(c.color)?.let { fx.append(",").append(it) }
            if (c.fx.zoomEnd > 1.001f) { val n = (dur * 30).toInt().coerceAtLeast(1); fx.append(",zoompan=z='1+(${f(c.fx.zoomEnd - 1.0)})*on/$n':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=1:s=${w}x$h:fps=30") }
            if (c.fx.fadeInMs > 0) fx.append(",fade=t=in:st=0:d=${f(c.fx.fadeInMs / 1000.0)}")
            if (c.fx.fadeOutMs > 0) fx.append(",fade=t=out:st=${f((dur - c.fx.fadeOutMs / 1000.0).coerceAtLeast(0.0))}:d=${f(c.fx.fadeOutMs / 1000.0)}")
            if (fit && r.blurFit) {
                fg.append("[$i:v]setpts=(PTS-STARTPTS)/${f(sp)},${pre}${stab}split=2[b$i][f$i];[b$i]scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h,boxblur=24:3,eq=brightness=-0.08[bb$i];")
                fg.append("[f$i]scale=$w:$h:force_original_aspect_ratio=decrease[ff$i];[bb$i][ff$i]overlay=(W-w)/2:(H-h)/2,setsar=1,fps=30$flip$fx[$lab];")
            } else
            fg.append("[$i:v]setpts=(PTS-STARTPTS)/${f(sp)},${pre}$stab$scale,setsar=1,fps=30$flip$fx[$lab];")
            if (keyed) fg.append("[r$i]colorkey=0x%06X:${f(c.fx.keySim.toDouble())}:0.1,format=yuva420p[k$i];color=c=0x%06X:s=${w}x$h:r=30:d=${f(dur)}[bg$i];[bg$i][k$i]overlay=shortest=1,format=yuv420p[v$i];".format((c.fx.keyColor and 0xFFFFFF).toInt(), (c.fx.keyBg and 0xFFFFFF).toInt()))
            val afx = (if (c.fx.fadeInMs > 0) ",afade=t=in:st=0:d=${f(c.fx.fadeInMs / 1000.0)}" else "") + (if (c.fx.fadeOutMs > 0) ",afade=t=out:st=${f((dur - c.fx.fadeOutMs / 1000.0).coerceAtLeast(0.0))}:d=${f(c.fx.fadeOutMs / 1000.0)}" else "")
            val file2 = file
            if (!c.muted && r.hasAudio(file2)) fg.append("[$i:a]atempo=${f(sp)},volume=${f(c.volume.toDouble())},aresample=48000,aformat=channel_layouts=stereo,atrim=0:${f(dur)},asetpts=PTS-STARTPTS$afx[a$i];")
            else fg.append("anullsrc=r=48000:cl=stereo,atrim=0:${f(dur)},asetpts=PTS-STARTPTS[a$i];")
        }
        val n = tl.clips.size
        fg.append(tl.clips.indices.joinToString("") { "[v$it][a$it]" }).append("concat=n=$n:v=1:a=1[vc][ac];")
        var vlast = "vc"
        var pi = 0
        val pipAudio = mutableListOf<String>()
        tl.pips.forEach { pp ->
            val file = runCatching { if (pp.uri.startsWith("file:")) File(java.net.URI(pp.uri)) else File(pp.uri) }.getOrNull()?.takeIf { it.isFile } ?: return@forEach
            args += listOf("-ss", f(pp.startMs / 1000.0), "-t", f(pp.durationMs / 1000.0), "-i", file.absolutePath)
            val idx = n + pi
            val pw = (w * pp.widthFraction).toInt() / 2 * 2
            fg.append("[$idx:v]setpts=PTS-STARTPTS+${f(pp.atMs / 1000.0)}/TB,scale=$pw:-2,format=yuva420p[pv$pi];")
            fg.append("[$vlast][pv$pi]overlay=x=${(w * pp.xFraction).toInt()}-w/2:y=${(h * pp.yFraction).toInt()}-h/2:eof_action=pass:enable='between(t,${f(pp.atMs / 1000.0)},${f(pp.atEndMs / 1000.0)})'[vp$pi];")
            vlast = "vp$pi"
            if (pp.volume > 0.01f && r.hasAudio(file)) { fg.append("[$idx:a]aresample=48000,aformat=channel_layouts=stereo,volume=${f(pp.volume.toDouble())},adelay=${pp.atMs}|${pp.atMs}[pa$pi];"); pipAudio += "[pa$pi]" }
            pi++
        }
        val pipCount = pi
        var ii = 0
        tl.images.forEach { im ->
            val file = runCatching { if (im.uri.startsWith("file:")) File(java.net.URI(im.uri)) else File(im.uri) }.getOrNull()?.takeIf { it.isFile } ?: return@forEach
            args += listOf("-loop", "1", "-framerate", "30", "-t", f((tl.totalMs / 1000.0) + 1), "-i", file.absolutePath)
            val idx = n + pipCount + ii
            val iw = (w * im.widthFraction).toInt() / 2 * 2
            val ih = (iw / im.aspect).toInt() / 2 * 2
            fg.append("[$idx:v]scale=$iw:$ih:force_original_aspect_ratio=increase,crop=$iw:$ih,format=yuva420p[im$ii];")
            fg.append("[$vlast][im$ii]overlay=x=${(w * im.xFraction).toInt() - iw / 2}:y=${(h * im.yFraction).toInt() - ih / 2}:enable='between(t,${f(im.startMs / 1000.0)},${f(im.endMs / 1000.0)})'[vi$ii];")
            vlast = "vi$ii"; ii++
        }
        val logo = r.logo?.takeIf { it.file.isFile }
        if (logo == null) fg.append("[$vlast]ass=subs.ass[vout];")
        else {
            args += listOf("-i", logo.file.absolutePath)
            val lw = (w * logo.size).toInt() / 2 * 2; val m = (w * 0.03).toInt()
            val x = if (logo.corner % 2 == 0) "$m" else "W-w-$m"; val y = if (logo.corner < 2) "$m" else "H-h-$m"
            fg.append("[$vlast]ass=subs.ass[vs];[${n + pipCount + ii}:v]scale=$lw:-2,format=rgba,colorchannelmixer=aa=${f(logo.opacity.toDouble())}[lg];[vs][lg]overlay=x=$x:y=$y[vout];")
        }
        // Música y voces extra
        val extra = mutableListOf<String>()
        var duckUsed = false
        val ducked = tl.tracks.any { it.kind == TrackKind.MUSIC && it.duck } && tl.duckMusic
        if (ducked) fg.append("[ac]asplit=2[acm][acs];") else fg.append("[ac]anull[acm];")
        tl.tracks.forEachIndexed { k, tr ->
            val file = runCatching { if (tr.uri.startsWith("file:")) File(java.net.URI(tr.uri)) else File(tr.uri) }.getOrNull()?.takeIf { it.isFile } ?: return@forEachIndexed
            args += listOf("-ss", f(tr.trimStartMs / 1000.0), "-t", f(tr.durationMs / 1000.0), "-i", file.absolutePath)
            val idx = n + pipCount + imgInputs(tl, r) + (if (logo != null) 1 else 0) + extra.size
            val fi = if (tr.kind == TrackKind.MUSIC && tr.fadeInMs > 0) ",afade=t=in:st=0:d=${f(tr.fadeInMs / 1000.0)}" else ""
            val fo = if (tr.kind == TrackKind.MUSIC && tr.fadeOutMs > 0) ",afade=t=out:st=${f((tr.durationMs - tr.fadeOutMs) / 1000.0)}:d=${f(tr.fadeOutMs / 1000.0)}" else ""
            val duck = ducked && tr.kind == TrackKind.MUSIC && tr.duck
            if (duck) duckUsed = true
            fg.append("[$idx:a]aresample=48000,aformat=channel_layouts=stereo,volume=${f(tr.volume.toDouble())}$fi$fo,adelay=${tr.startMs}|${tr.startMs}${if (duck) "[m$k];[m$k][acs]sidechaincompress=threshold=0.04:ratio=8:attack=30:release=500:makeup=1[t$k];" else "[t$k];"}")
            extra += "[t$k]"
        }
        if (ducked && !duckUsed) fg.append("[acs]anullsink;")
        extra += pipAudio
        if (extra.isEmpty()) fg.append("[acm]anull[aout]")
        else fg.append("[acm]${extra.joinToString("")}amix=inputs=${extra.size + 1}:duration=first:normalize=0:dropout_transition=0[aout]")
        args += listOf("-filter_complex", fg.toString(), "-map", "[vout]", "-map", "[aout]", "-t", f(tl.totalMs / 1000.0), "-c:v", "libx264", "-preset", if (r.draft) "ultrafast" else "veryfast", "-crf", if (r.draft) "30" else "20", "-pix_fmt", "yuv420p",
            "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", r.out.absolutePath)
        return args
    }

    /** Exporta y avisa del avance (0..1). Devuelve null si salió bien o el mensaje de error. Si [cancelled] devuelve true, detiene FFmpeg. */
    fun run(ff: Ffmpeg, r: ExportRequest, onProgress: (Float) -> Unit, cancelled: () -> Boolean): String? {
        val work = java.nio.file.Files.createTempDirectory("vais_export").toFile()
        try {
            r.tl.clips.forEachIndexed { i, c -> if (c.stab != null) {
                val file = r.resolve(c) ?: return@forEachIndexed
                val q = ProcessBuilder(ff.ffmpegPath, "-y", "-hide_banner", "-loglevel", "error", "-ss", f(c.startMs / 1000.0), "-t", f((c.endMs - c.startMs) / 1000.0), "-i", file.absolutePath,
                    "-vf", "vidstabdetect=result=stab_$i.trf:shakiness=5", "-an", "-f", "null", "-").directory(work).redirectErrorStream(true).start()
                q.inputStream.readBytes(); q.waitFor(20, TimeUnit.MINUTES)   // si el FFmpeg no trae vidstab no se crea el .trf y ese clip sale sin estabilizar
                if (cancelled()) return "Exportación cancelada."
            } }
            val cmd = try { command(ff.ffmpegPath, r, work) } catch (e: IllegalStateException) { return e.message } catch (e: IllegalArgumentException) { return e.message }
            val total = r.tl.totalMs.coerceAtLeast(1)
            val p = ProcessBuilder(cmd).directory(work).redirectErrorStream(false).start()
            val err = StringBuilder()
            val t = Thread { p.errorStream.bufferedReader().forEachLine { if (err.length < 4000) err.appendLine(it) } }.apply { isDaemon = true; start() }
            p.inputStream.bufferedReader().forEachLine { l ->
                if (cancelled()) { p.destroyForcibly(); return@forEachLine }
                if (l.startsWith("out_time_us=")) l.substringAfter('=').toLongOrNull()?.let { onProgress((it / 1000f / total).coerceIn(0f, 1f)) }
            }
            p.waitFor(30, TimeUnit.SECONDS); t.join(2000)
            if (cancelled()) { r.out.delete(); return "Exportación cancelada." }
            return if (p.exitValue() == 0 && r.out.length() > 0) null else (err.toString().trim().ifBlank { "FFmpeg terminó con error ${p.exitValue()}." })
        } finally { work.deleteRecursively() }
    }

    /**
     * Exporta en partes (videos largos): cada parte con sus clips completos, guardadas en [cacheRoot]/<huella>/parte_i.mp4 + .ok; si falla,
     * al volver a exportar se retoman las ya listas. Al final se unen sin recodificar. Devuelve null si salió bien o el mensaje de error.
     */
    fun runParts(ff: Ffmpeg, r: ExportRequest, cacheRoot: File, onProgress: (Float) -> Unit, cancelled: () -> Boolean,
                 longMs: Long = ExportParts.LONG_MS, targetMs: Long = ExportParts.TARGET_MS, onNote: (String) -> Unit = {}): String? {
        val parts = ExportParts.split(r.tl, longMs, targetMs)
        if (parts.size < 2) return run(ff, r, onProgress, cancelled)
        val key = java.security.MessageDigest.getInstance("SHA-256").digest((com.primeraapp.vaistudio.projects.TimelineJson.toJson(r.tl).toString() + r.format + r.draft).toByteArray()).joinToString("") { "%02x".format(it) }.take(24)
        val dir = File(cacheRoot, key).also { it.mkdirs() }
        cacheRoot.listFiles()?.filter { it.isDirectory && it.name != key && System.currentTimeMillis() - it.lastModified() > 48 * 3600_000L }?.forEach { it.deleteRecursively() }
        var reused = 0
        for ((i, p) in parts.withIndex()) {
            val file = File(dir, "parte_$i.mp4"); val ok = File(dir, "parte_$i.ok")
            if (ok.exists() && file.length() > 0) { reused++; onProgress((i + 1f) / (parts.size + 1)); continue }
            file.delete()
            val err = run(ff, ExportRequest(p.timeline, r.format, file, r.resolve, r.hasAudio, r.draft, r.blurFit, r.logo), { onProgress((i + it) / (parts.size + 1)) }, cancelled)
            if (err != null) {
                val saved = parts.indices.count { File(dir, "parte_$it.ok").exists() }
                return if (err == "Exportación cancelada.") err else "$err — Guardé el avance ($saved de ${parts.size} partes): al volver a exportar continúa desde ahí."
            }
            ok.writeText("ok")
        }
        if (reused > 0) onNote("Retomé $reused de ${parts.size} partes que ya estaban exportadas.")
        val list = File(dir, "lista.txt").also { f -> f.writeText(parts.indices.joinToString("\n") { "file 'parte_$it.mp4'" }) }
        val q = ProcessBuilder(ff.ffmpegPath, "-y", "-hide_banner", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", list.name, "-c", "copy", "-movflags", "+faststart", r.out.absolutePath)
            .directory(dir).redirectErrorStream(true).start()
        val log = q.inputStream.bufferedReader().readText()
        q.waitFor(30, TimeUnit.MINUTES)
        if (q.exitValue() != 0 || r.out.length() == 0L) return "No pude unir las ${parts.size} partes (${log.trim().lines().take(2).joinToString(" ")}). Siguen guardadas: vuelve a exportar para intentar unirlas de nuevo."
        dir.deleteRecursively(); onProgress(1f)
        return null
    }
}

/** Plataformas: formato y duración orientativa (los límites cambian: revísalos en cada plataforma antes de subir). */
enum class Platform(val label: String, val format: ExportFormat, val recSec: Int?, val url: String?) {
    META_REELS("Meta Reels / Historias (9:16)", ExportFormat.VERTICAL, 90, "https://business.facebook.com/latest/home"),
    META_FEED("Meta Feed (4:5)", ExportFormat.FEED, null, "https://business.facebook.com/latest/home"),
    TIKTOK("TikTok (9:16)", ExportFormat.VERTICAL, 60, "https://www.tiktok.com/upload"),
    SHORTS("YouTube Shorts (9:16)", ExportFormat.VERTICAL, 60, "https://studio.youtube.com/"),
    YOUTUBE("YouTube (16:9)", ExportFormat.HORIZONTAL, null, "https://studio.youtube.com/"),
    OTHER("Otro (sin ajustes)", ExportFormat.VERTICAL, null, null),
}

/** Resumen antes de exportar: duración, peso aproximado y avisos. */
object ExportSummary {
    fun lines(tl: Timeline, format: ExportFormat, platform: Platform): List<Pair<String, Boolean>> {   // (texto, es aviso)
        val out = mutableListOf<Pair<String, Boolean>>()
        val sec = tl.totalMs / 1000.0
        out += "Duración: ${"%.1f".format(sec)} s · formato ${format.w}×${format.h}" to false
        out += "Peso aproximado: ${"%.0f".format(sec * 0.9)} MB (varía con el contenido)" to false
        platform.recSec?.let { if (sec > it) out += "Dura más de ${it} s (referencia de ${platform.label.substringBefore(" (")}): verifica el límite vigente." to true }
        if (platform.format != format) out += "${platform.label.substringBefore(" (")} se ve mejor en ${platform.format.label.substringBefore(" (")}." to true
        if (format.h > format.w) {
            val bad = tl.texts.count { it.yFraction < AdTemplate.SAFE_TOP || it.yFraction > AdTemplate.SAFE_BOTTOM }
            if (bad > 0) out += "$bad texto(s) fuera de la zona segura (se pueden tapar con la interfaz de la red)." to true
            if (tl.subtitles.isNotEmpty() && !tl.subtitlesHidden && tl.subtitleStyle.yFraction > 0.72f) out += "Los subtítulos quedan muy abajo y pueden taparse." to true
        }
        if (tl.clips.all { it.muted } && tl.tracks.isEmpty()) out += "El video no tiene sonido." to true
        return out
    }
}
