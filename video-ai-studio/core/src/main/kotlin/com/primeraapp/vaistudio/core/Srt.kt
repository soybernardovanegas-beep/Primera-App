package com.primeraapp.vaistudio.core

/** Lectura y escritura de subtítulos SRT. */
object Srt {
    fun format(cues: List<SubtitleCue>): String = cues.sortedBy { it.startMs }.withIndex().joinToString("\n") { (i, c) ->
        "${i + 1}\n${ts(c.startMs)} --> ${ts(c.endMs)}\n${c.text.trim()}\n"
    }

    fun parse(text: String): List<SubtitleCue> {
        val out = mutableListOf<SubtitleCue>()
        val re = Regex("""(\d+):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d+):(\d{2}):(\d{2})[,.](\d{1,3})""")
        text.replace("\r\n", "\n").replace('\uFEFF', ' ').split(Regex("\n\\s*\n")).forEach { block ->
            val lines = block.trim().lines()
            val i = lines.indexOfFirst { re.containsMatchIn(it) }
            if (i < 0) return@forEach
            val m = re.find(lines[i])!!.groupValues
            val body = lines.drop(i + 1).joinToString("\n").trim()
            if (body.isNotEmpty()) out += SubtitleCue(startMs = ms(m[1], m[2], m[3], m[4]), endMs = ms(m[5], m[6], m[7], m[8]), text = body)
        }
        return out.filter { it.endMs > it.startMs }.sortedBy { it.startMs }
    }

    private fun ms(h: String, m: String, s: String, f: String) =
        h.toLong() * 3_600_000 + m.toLong() * 60_000 + s.toLong() * 1000 + f.padEnd(3, '0').take(3).toLong()

    private fun ts(ms: Long): String {
        val h = ms / 3_600_000; val m = ms / 60_000 % 60; val s = ms / 1000 % 60; val f = ms % 1000
        return "%02d:%02d:%02d,%03d".format(h, m, s, f)
    }
}

/** Parte una frase larga en subtítulos cortos (máx. [maxChars] por línea, 2 líneas) repartiendo el tiempo. */
object SubtitleSplitter {
    fun split(text: String, startMs: Long, endMs: Long, maxChars: Int = 32): List<SubtitleCue> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || endMs <= startMs) return emptyList()
        val groups = mutableListOf<MutableList<String>>(mutableListOf())
        var len = 0
        for (w in words) {
            if (len + w.length + 1 > maxChars * 2 && groups.last().isNotEmpty()) { groups.add(mutableListOf()); len = 0 }
            groups.last().add(w); len += w.length + 1
        }
        val totalChars = groups.sumOf { it.joinToString(" ").length }.toDouble()
        var cursor = startMs
        return groups.mapIndexed { i, g ->
            val s = g.joinToString(" ")
            val dur = if (i == groups.lastIndex) endMs - cursor else ((endMs - startMs) * (s.length / totalChars)).toLong()
            SubtitleCue(startMs = cursor, endMs = cursor + dur, text = breakLines(s, maxChars)).also { cursor += dur }
        }
    }

    private fun breakLines(s: String, max: Int): String {
        if (s.length <= max) return s
        val mid = s.length / 2
        val cut = (s.indices).filter { s[it] == ' ' }.minByOrNull { kotlin.math.abs(it - mid) } ?: return s
        return s.substring(0, cut) + "\n" + s.substring(cut + 1)
    }
}
