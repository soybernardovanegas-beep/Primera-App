// Respaldo de transcripción con Whisper en Groq, solo se usa si Gemini sigue saturado y existe GROQ_API_KEY (variable de Render).
const URL = 'https://api.groq.com/openai/v1/audio/transcriptions';
const EXT = { 'audio/wav': 'wav', 'audio/x-wav': 'wav', 'audio/wave': 'wav', 'audio/mpeg': 'mp3', 'audio/mp3': 'mp3', 'audio/mp4': 'm4a', 'audio/m4a': 'm4a', 'audio/x-m4a': 'm4a', 'audio/aac': 'm4a', 'audio/ogg': 'ogg', 'audio/webm': 'webm', 'audio/flac': 'flac' };
const MAX_CUE_S = 6;

/** Parte segmentos largos en trozos de ≤6 s repartiendo el texto por palabras (los subtítulos largos no caben en pantalla). */
export function splitSegments(segments) {
  const out = [];
  for (const s of segments ?? []) {
    const text = String(s?.text ?? '').trim(); const start = Number(s?.start); const end = Number(s?.end);
    if (!text || !Number.isFinite(start) || !Number.isFinite(end)) continue;
    const n = Math.max(1, Math.ceil((end - start) / MAX_CUE_S));
    const words = text.split(/\s+/); const per = Math.ceil(words.length / n);
    for (let i = 0; i < n; i++) {
      const part = words.slice(i * per, (i + 1) * per).join(' '); if (!part) continue;
      const a = start + ((end - start) * i) / n; const b = start + ((end - start) * (i + 1)) / n;
      out.push({ start: a, end: b, text: part });
    }
  }
  return out;
}

export async function transcribeGroq({ key, audio, mime, lang, model = 'whisper-large-v3-turbo', fetchImpl = fetch }) {
  const form = new FormData();
  form.append('file', new Blob([audio], { type: mime }), `audio.${EXT[mime] ?? 'm4a'}`);
  form.append('model', model);
  form.append('response_format', 'verbose_json');
  form.append('temperature', '0');
  if (lang && lang !== 'auto') form.append('language', lang);
  const r = await fetchImpl(URL, { method: 'POST', headers: { authorization: `Bearer ${key}` }, body: form });
  if (!r.ok) throw Object.assign(new Error(`Groq respondió ${r.status}`), { status: r.status === 429 || r.status >= 500 ? 503 : 502, detail: (await r.text()).slice(0, 300) });
  const j = await r.json();
  return splitSegments(j.segments);
}
