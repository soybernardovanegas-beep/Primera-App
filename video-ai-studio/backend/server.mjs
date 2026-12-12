// Servicio de transcripción para Video AI Studio. La clave de Gemini vive SOLO aquí (variable de entorno),
// nunca en la app. Uso:  GEMINI_API_KEY=... APP_TOKEN=secreto node server.mjs
// o, por persona y con límites: ACCESS_CODES='{"codigo-largo-1":{"name":"Ana","limits":{"transcribe":20}}}'
import http from 'node:http';
import { createAccess, loadConfig, same } from './access.mjs';
import { normalizeCues, PROMPT } from './cues.mjs';
import { normalizePlan, normalizeContent, REELS_PROMPT, REELS_SCHEMA, normalizeReels, MUSIC_PROMPT, MUSIC_SCHEMA, normalizeMusic, ASSISTANT_PROMPT, ASSISTANT_SCHEMA, GENERATE_PROMPT, GENERATE_SCHEMA } from './actions.mjs';

const PORT = process.env.PORT || 8787;
const KEY = process.env.GEMINI_API_KEY;
const MODEL = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite'; // transcripción: dio mejores tiempos que el modelo grande
const TEXT_MODEL = process.env.TEXT_MODEL || 'gemini-3.5-flash'; // asistente y guiones: siguió mejor las instrucciones
const MAX_BYTES = 14 * 1024 * 1024; // el límite de Gemini inline es 20 MB en total (base64 crece 33 %)
const LANGS = { es: 'español', en: 'inglés', pt: 'portugués', fr: 'francés' };

let access;
try { if (!KEY) throw new Error('Falta GEMINI_API_KEY'); access = createAccess(loadConfig(process.env)); }
catch (e) { console.error(e.message); process.exit(1); }

async function readBody(req) {
  const chunks = []; let n = 0;
  for await (const c of req) { n += c.length; if (n > MAX_BYTES) throw Object.assign(new Error('Audio demasiado grande'), { status: 413 }); chunks.push(c); }
  return Buffer.concat(chunks);
}

async function transcribe(audio, mime, lang, durationMs, verbatim = false) {
  const r = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${MODEL}:generateContent`, {
    method: 'POST',
    headers: { 'content-type': 'application/json', 'x-goog-api-key': KEY },
    body: JSON.stringify({
      contents: [{ parts: [{ text: PROMPT(lang === 'auto' ? null : (LANGS[lang] || LANGS.es), verbatim) }, { inline_data: { mime_type: mime, data: audio.toString('base64') } }] }],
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

async function gemini(prompt, schema) {
  const r = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${TEXT_MODEL}:generateContent`, {
    method: 'POST',
    headers: { 'content-type': 'application/json', 'x-goog-api-key': KEY },
    body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }], generationConfig: { temperature: 0.2, responseMimeType: 'application/json', responseSchema: schema } }),
  });
  if (!r.ok) throw Object.assign(new Error(`Gemini respondió ${r.status}`), { status: 502, detail: (await r.text()).slice(0, 300) });
  const j = await r.json();
  try { return JSON.parse(j.candidates?.[0]?.content?.parts?.map((p) => p.text).join('') ?? '{}'); }
  catch { throw Object.assign(new Error('Respuesta inválida del modelo'), { status: 502 }); }
}

async function readJson(req) {
  const b = await readBody(req);
  try { return JSON.parse(b.toString('utf8')); } catch { throw Object.assign(new Error('JSON inválido'), { status: 400 }); }
}

http.createServer(async (req, res) => {
  // CORS solo para los sitios que tú autorices (ALLOWED_ORIGINS="https://mi-editor.onrender.com,..."); sin la variable, ningún navegador puede llamar al servicio.
  const origin = req.headers.origin;
  if (origin && (process.env.ALLOWED_ORIGINS || '').split(',').map((x) => x.trim()).filter(Boolean).includes(origin)) {
    res.setHeader('access-control-allow-origin', origin); res.setHeader('vary', 'origin');
    res.setHeader('access-control-allow-headers', 'content-type,x-app-token'); res.setHeader('access-control-allow-methods', 'GET,POST,OPTIONS');
    res.setHeader('access-control-expose-headers', 'x-remaining');
  }
  if (req.method === 'OPTIONS') { res.writeHead(204); return res.end(); }
  const send = (code, obj) => { res.writeHead(code, { 'content-type': 'application/json' }); res.end(JSON.stringify(obj)); };
  try {
    const url = new URL(req.url, 'http://x');
    if (req.method === 'GET' && url.pathname === '/health') return send(200, { ok: true });
    if (req.method === 'GET' && url.pathname === '/usage') {
      const u = access.peek(req.headers['x-app-token']);
      return u ? send(200, u) : send(401, { error: 'no autorizado' });
    }
    if (req.method === 'GET' && url.pathname === '/admin/usage') {
      // solo el administrador (ADMIN_CODE, o APP_TOKEN si no hay ADMIN_CODE); nunca devuelve los códigos de nadie
      const admin = process.env.ADMIN_CODE || process.env.APP_TOKEN;
      const given = req.headers['x-app-token'];
      if (!admin || typeof given !== 'string' || !same(admin, given)) return send(401, { error: 'no autorizado' });
      return send(200, { day: new Date().toISOString().slice(0, 10), team: access.team() });
    }
    if (req.method !== 'POST' || !['/transcribe', '/assistant', '/generate', '/reels', '/music'].includes(url.pathname)) return send(404, { error: 'no encontrado' });
    const kind = ['/reels', '/music'].includes(url.pathname) ? 'assistant' : url.pathname.slice(1); // los reels gastan del límite del asistente
    const code = req.headers['x-app-token'];
    const gate = access.check(code, kind);
    if (!gate.ok) return send(gate.status, { error: gate.error });
    res.on('close', () => { if (res.statusCode >= 400) access.refund(code, kind); }); // un error (del servicio o de la petición) no gasta el límite
    res.setHeader('x-remaining', gate.remaining === null ? 'sin-limite' : String(gate.remaining));
    if (url.pathname === '/assistant') {
      const { instruction, context } = await readJson(req);
      if (!String(instruction ?? '').trim()) return send(400, { error: 'Falta la instrucción' });
      const plan = normalizePlan(await gemini(ASSISTANT_PROMPT(instruction, context), ASSISTANT_SCHEMA));
      console.log(`assistant -> ${plan.actions.length} acciones, ${plan.unsupported.length} no soportadas`);
      return send(200, { ...plan, model: TEXT_MODEL });
    }
    if (url.pathname === '/reels') {
      const { cues, count, reelSec, lang } = await readJson(req);
      const list = (Array.isArray(cues) ? cues : []).slice(0, 4000).map((c) => ({ start: Number(c?.start), end: Number(c?.end), text: String(c?.text ?? '') }))
        .filter((c) => Number.isFinite(c.start) && Number.isFinite(c.end) && c.end > c.start && c.text.trim());
      if (list.length < 3) return send(400, { error: 'Faltan subtítulos: genera los subtítulos primero.' });
      const sec = Math.min(Math.max(Number(reelSec) || 30, 10), 90);
      const reels = normalizeReels(await gemini(REELS_PROMPT(list, count, sec, LANGS[lang] || LANGS.es), REELS_SCHEMA), list, count, sec);
      console.log(`reels -> ${reels.length} de ${list.length} cues`);
      return send(200, { reels, model: TEXT_MODEL });
    }
    if (url.pathname === '/music') {
      const { reels, tracks, lang } = await readJson(req);
      const rs = (Array.isArray(reels) ? reels : []).slice(0, 8).map((r) => ({ title: String(r?.title ?? '').slice(0, 80), reason: String(r?.reason ?? '').slice(0, 200), text: String(r?.text ?? '') }));
      const ts = (Array.isArray(tracks) ? tracks : []).slice(0, 200).map((t) => ({ id: String(t?.id ?? ''), name: String(t?.name ?? '').slice(0, 80), durationMs: Number(t?.durationMs) || 0,
        tags: (Array.isArray(t?.tags) ? t.tags : []).map((x) => String(x).slice(0, 30)).slice(0, 8) })).filter((t) => t.id);
      if (!rs.length || !ts.length) return send(400, { error: 'Faltan reels o canciones en la biblioteca.' });
      const picks = normalizeMusic(await gemini(MUSIC_PROMPT(rs, ts, LANGS[lang] || LANGS.es), MUSIC_SCHEMA), rs.length, ts);
      console.log(`music -> ${picks.length} de ${rs.length} reels, ${ts.length} canciones`);
      return send(200, { picks, model: TEXT_MODEL });
    }
    if (url.pathname === '/generate') {
      const { idea, lang } = await readJson(req);
      if (!String(idea ?? '').trim()) return send(400, { error: 'Falta la idea' });
      return send(200, { ...normalizeContent(await gemini(GENERATE_PROMPT(idea, LANGS[lang] || LANGS.es), GENERATE_SCHEMA)), model: TEXT_MODEL });
    }
    const mime = (req.headers['content-type'] || '').split(';')[0];
    if (!/^audio\//.test(mime)) return send(415, { error: 'se espera audio/*' });
    const durationMs = Number(url.searchParams.get('durationMs')) || Infinity;
    const audio = await readBody(req);
    const { cues, usage } = await transcribe(audio, mime, url.searchParams.get('lang') || 'es', durationMs, url.searchParams.get('verbatim') === '1');
    console.log(`transcribe ${audio.length}B -> ${cues.length} cues`, usage ? JSON.stringify(usage) : '');
    send(200, { cues, model: MODEL });
  } catch (e) {
    console.error(e.message, e.detail ?? '');
    send(e.status || 500, { error: e.message });
  }
}).listen(PORT, () => console.log(`transcribe-server en :${PORT}`));
