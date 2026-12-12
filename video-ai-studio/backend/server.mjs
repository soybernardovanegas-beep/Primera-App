// Servicio de transcripción para Video AI Studio. La clave de Gemini vive SOLO aquí (variable de entorno),
// nunca en la app. Uso:  GEMINI_API_KEY=... APP_TOKEN=secreto node server.mjs
import http from 'node:http';
import { normalizeCues, PROMPT } from './cues.mjs';

const PORT = process.env.PORT || 8787;
const KEY = process.env.GEMINI_API_KEY;
const TOKEN = process.env.APP_TOKEN;
const MODEL = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
const MAX_BYTES = 14 * 1024 * 1024; // el límite de Gemini inline es 20 MB en total (base64 crece 33 %)
const LANGS = { es: 'español', en: 'inglés', pt: 'portugués', fr: 'francés' };

if (!KEY || !TOKEN) { console.error('Faltan GEMINI_API_KEY y/o APP_TOKEN'); process.exit(1); }

async function readBody(req) {
  const chunks = []; let n = 0;
  for await (const c of req) { n += c.length; if (n > MAX_BYTES) throw Object.assign(new Error('Audio demasiado grande'), { status: 413 }); chunks.push(c); }
  return Buffer.concat(chunks);
}

async function transcribe(audio, mime, lang, durationMs) {
  const r = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${MODEL}:generateContent`, {
    method: 'POST',
    headers: { 'content-type': 'application/json', 'x-goog-api-key': KEY },
    body: JSON.stringify({
      contents: [{ parts: [{ text: PROMPT(LANGS[lang] || LANGS.es) }, { inline_data: { mime_type: mime, data: audio.toString('base64') } }] }],
      generationConfig: {
        temperature: 0, responseMimeType: 'application/json',
        responseSchema: { type: 'ARRAY', items: { type: 'OBJECT', properties: { start: { type: 'NUMBER' }, end: { type: 'NUMBER' }, text: { type: 'STRING' } }, required: ['start', 'end', 'text'] } },
      },
    }),
  });
  if (!r.ok) throw Object.assign(new Error(`Gemini respondió ${r.status}`), { status: 502, detail: (await r.text()).slice(0, 300) });
  const j = await r.json();
  const text = j.candidates?.[0]?.content?.parts?.map((p) => p.text).join('') ?? '[]';
  let raw; try { raw = JSON.parse(text); } catch { throw Object.assign(new Error('Respuesta inválida del modelo'), { status: 502 }); }
  return { cues: normalizeCues(raw, durationMs), usage: j.usageMetadata };
}

http.createServer(async (req, res) => {
  const send = (code, obj) => { res.writeHead(code, { 'content-type': 'application/json' }); res.end(JSON.stringify(obj)); };
  try {
    const url = new URL(req.url, 'http://x');
    if (req.method === 'GET' && url.pathname === '/health') return send(200, { ok: true });
    if (req.method !== 'POST' || url.pathname !== '/transcribe') return send(404, { error: 'no encontrado' });
    if (req.headers['x-app-token'] !== TOKEN) return send(401, { error: 'no autorizado' });
    const mime = (req.headers['content-type'] || '').split(';')[0];
    if (!/^audio\//.test(mime)) return send(415, { error: 'se espera audio/*' });
    const durationMs = Number(url.searchParams.get('durationMs')) || Infinity;
    const audio = await readBody(req);
    const { cues, usage } = await transcribe(audio, mime, url.searchParams.get('lang') || 'es', durationMs);
    console.log(`transcribe ${audio.length}B -> ${cues.length} cues`, usage ? JSON.stringify(usage) : '');
    send(200, { cues, model: MODEL });
  } catch (e) {
    console.error(e.message, e.detail ?? '');
    send(e.status || 500, { error: e.message });
  }
}).listen(PORT, () => console.log(`transcribe-server en :${PORT}`));
