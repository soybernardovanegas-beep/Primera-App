// Normaliza lo que devuelve el modelo: nunca confiamos en su formato ni en sus tiempos.
export function normalizeCues(raw, durationMs = Infinity) {
  if (!Array.isArray(raw)) return [];
  const cues = [];
  for (const c of raw) {
    const text = String(c?.text ?? '').trim().replace(/\s*\n\s*/g, '\n');
    const start = Math.round(Number(c?.start) * 1000);
    let end = Math.round(Number(c?.end) * 1000);
    if (!text || !Number.isFinite(start) || start < 0 || start >= durationMs) continue;
    if (!Number.isFinite(end) || end <= start) end = start + 1500;
    cues.push({ startMs: start, endMs: Math.min(end, durationMs), text });
  }
  cues.sort((a, b) => a.startMs - b.startMs);
  // sin solapes: cada subtítulo termina cuando empieza el siguiente
  for (let i = 0; i + 1 < cues.length; i++) if (cues[i].endMs > cues[i + 1].startMs) cues[i].endMs = cues[i + 1].startMs;
  return cues.filter((c) => c.endMs - c.startMs >= 100);
}

export const PROMPT = (lang, verbatim = false) => `Transcribe el audio ${lang ? `en ${lang}` : 'en el MISMO idioma en que se habla (detéctalo tú; si cambia de idioma, sigue cada tramo en su idioma)'}. Devuelve SOLO un arreglo JSON de subtítulos con "start" y "end" en segundos (decimales) y "text".
Reglas: cada subtítulo dura máximo 6 segundos y tiene máximo 2 líneas de ~32 caracteres; los tiempos deben coincidir con cuando se dice cada frase; usa puntuación y mayúsculas correctas; no inventes ni traduzcas nada; si algo no se entiende, omítelo; si no hay voz devuelve [].${verbatim ? '\nTRANSCRIPCIÓN LITERAL: conserva las muletillas y titubeos tal como se dicen (eh, mm, este, o sea, ah) como subtítulos propios y cortos si están solos; no los quites ni los limpies.' : ''}`;
