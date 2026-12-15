// Acciones que el asistente puede proponer. LISTA CERRADA: lo que el modelo invente fuera de ella se descarta.
// Cada acción corresponde a algo que la app ya sabe hacer y se puede revisar antes de ejecutar.
const clamp = (v, lo, hi, d) => { const n = Number(v); return Number.isFinite(n) ? Math.min(hi, Math.max(lo, n)) : d; };
const POS = { top: 0.2, center: 0.4, bottom: 0.6 };
const FORMATS = ['vertical_720', 'vertical_1080', 'horizontal_1080'];
const STYLES = ['amarillo', 'rojo', 'negro', 'blanco'];
const SIZES = ['pequeño', 'medio', 'grande'];
export const MAX_ACTIONS = 8;

const NORMALIZERS = {
  remove_silences: (a) => ({ type: 'remove_silences', sensitivity: clamp(a.sensitivity, 0, 1, 0.5), minSilenceMs: Math.round(clamp(a.minSilenceMs, 300, 3000, 600)) }),
  add_subtitles: () => ({ type: 'add_subtitles' }),
  set_speed: (a) => ({ type: 'set_speed', speed: clamp(a.speed, 0.25, 4, 1) }),
  set_volume: (a) => ({ type: 'set_volume', volume: clamp(a.volume, 0, 2, 1) }),
  mute_original: () => ({ type: 'mute_original' }),
  trim_to_duration: (a) => ({ type: 'trim_to_duration', seconds: Math.round(clamp(a.seconds, 1, 600, 30)) }),
  set_format: (a) => FORMATS.includes(a.format) ? { type: 'set_format', format: a.format } : null,
  subtitle_style: (a) => ({ type: 'subtitle_style', style: STYLES.includes(a.style) ? a.style : null, size: SIZES.includes(a.size) ? a.size : null }),
  add_text: (a) => {
    const text = String(a.text ?? '').trim().slice(0, 60);
    if (!text) return null;
    const start = clamp(a.startSec, 0, 36000, 0);
    const end = Math.max(clamp(a.endSec, 0, 36000, start + 3), start + 0.5);
    return { type: 'add_text', text, startSec: start, endSec: end, position: POS[a.position] ? a.position : 'center' };
  },
};
export const ACTION_TYPES = Object.keys(NORMALIZERS);

export function normalizePlan(raw) {
  const actions = [];
  const unsupported = [];
  for (const a of Array.isArray(raw?.actions) ? raw.actions : []) {
    const n = NORMALIZERS[a?.type]?.(a);
    if (n && (n.type !== 'subtitle_style' || n.style || n.size)) actions.push(n);
    else if (a?.type && !NORMALIZERS[a.type]) unsupported.push(`Acción desconocida descartada: ${String(a.type).slice(0, 40)}`);
  }
  for (const u of Array.isArray(raw?.unsupported) ? raw.unsupported : []) {
    const t = String(u ?? '').trim().slice(0, 160); if (t) unsupported.push(t);
  }
  return { actions: actions.slice(0, MAX_ACTIONS), unsupported: unsupported.slice(0, 6) };
}

export const ASSISTANT_PROMPT = (instruction, ctx) => `Eres el asistente de una app de edición de video. Convierte la instrucción del usuario en acciones de la lista. Responde SOLO JSON {"actions":[...],"unsupported":[...]}.

Acciones permitidas (usa exactamente estos nombres y campos):
- remove_silences {sensitivity 0-1, minSilenceMs 300-3000}: quita pausas largas.
- add_subtitles {}: genera subtítulos automáticos con la voz.
- subtitle_style {style: amarillo|rojo|negro|blanco, size: pequeño|medio|grande}
- set_speed {speed 0.25-4}: velocidad de todos los clips.
- set_volume {volume 0-2}: volumen de todos los clips.
- mute_original {}: silencia el audio original.
- trim_to_duration {seconds}: deja el video con esa duración máxima, recortando el final.
- set_format {format: vertical_720|vertical_1080|horizontal_1080}: TikTok/Reels/Shorts = vertical_1080; YouTube horizontal = horizontal_1080.
- add_text {text (máx 60 caracteres), startSec, endSec, position: top|center|bottom}

Reglas: no inventes acciones. Todo lo que pida el usuario y no se pueda con esa lista (looks cinematográficos, color, iluminación, música, transiciones, estabilización, cortes por contenido...) va en "unsupported" con una frase corta en español explicando que todavía no está disponible; no lo simules con otra acción. Ordena las acciones en el orden en que deben ejecutarse. Si la instrucción no pide nada de esto, devuelve actions vacío.
Contexto del proyecto: duración ${Math.round((ctx?.durationMs ?? 0) / 1000)} s, ${ctx?.clipCount ?? 0} clip(s), subtítulos: ${ctx?.hasSubtitles ? 'sí' : 'no'}.
Instrucción del usuario: """${String(instruction).slice(0, 500)}"""`;

export const ASSISTANT_SCHEMA = {
  type: 'OBJECT',
  properties: {
    actions: { type: 'ARRAY', items: { type: 'OBJECT', properties: {
      type: { type: 'STRING', enum: ACTION_TYPES },
      sensitivity: { type: 'NUMBER' }, minSilenceMs: { type: 'NUMBER' }, speed: { type: 'NUMBER' }, volume: { type: 'NUMBER' },
      seconds: { type: 'NUMBER' }, format: { type: 'STRING' }, style: { type: 'STRING' }, size: { type: 'STRING' },
      text: { type: 'STRING' }, startSec: { type: 'NUMBER' }, endSec: { type: 'NUMBER' }, position: { type: 'STRING' },
    }, required: ['type'] } },
    unsupported: { type: 'ARRAY', items: { type: 'STRING' } },
  },
  required: ['actions', 'unsupported'],
};

// ---- generador de contenido ----
export const GENERATE_PROMPT = (idea, lang) => `Eres guionista de videos cortos para redes sociales (TikTok, Reels, Shorts) en ${lang}, tono directo y natural.
Idea del usuario: """${String(idea).slice(0, 800)}"""
Devuelve SOLO JSON con: hooks (3 ganchos de máx 12 palabras para los primeros 3 segundos), script (guion de 20-30 s, frases cortas), ctas (3 llamados a la acción), onScreenTexts (4 textos cortos de máx 6 palabras), titles (3), description (máx 300 caracteres), hashtags (8, sin #).
Reglas estrictas: NO inventes testimonios, reseñas, cifras de clientes, estadísticas, precios, descuentos ni urgencia falsa; si el usuario no dio un dato, no lo uses. No prometas resultados garantizados.`;

export const GENERATE_SCHEMA = {
  type: 'OBJECT',
  properties: Object.fromEntries(['hooks', 'ctas', 'onScreenTexts', 'titles', 'hashtags'].map((k) => [k, { type: 'ARRAY', items: { type: 'STRING' } }]).concat([['script', { type: 'STRING' }], ['description', { type: 'STRING' }]])),
  required: ['hooks', 'script', 'ctas', 'onScreenTexts', 'titles', 'description', 'hashtags'],
};

export function normalizeContent(raw) {
  const list = (v, n, max) => (Array.isArray(v) ? v : []).map((x) => String(x ?? '').trim().slice(0, max)).filter(Boolean).slice(0, n);
  return {
    hooks: list(raw?.hooks, 5, 140), script: String(raw?.script ?? '').trim().slice(0, 2000), ctas: list(raw?.ctas, 5, 140),
    onScreenTexts: list(raw?.onScreenTexts, 8, 60), titles: list(raw?.titles, 5, 120),
    description: String(raw?.description ?? '').trim().slice(0, 400), hashtags: list(raw?.hashtags, 12, 40).map((h) => h.replace(/^#+/, '').replace(/\s+/g, '')),
  };
}

// ---------- Reels: la IA elige tramos por lo que se dice (recibe solo el texto de los subtítulos) ----------
export const MAX_CALLOUTS = 12;
export const CALLOUTS_PROMPT = (cues, max, lang) => `Eres editor de video en ${lang}. Abajo está la transcripción de un video, una línea por subtítulo con formato "índice [segundo de inicio] texto".
Elige hasta ${max} momentos en los que conviene mostrar un TEXTO ANIMADO muy corto en pantalla que resalte lo que se dice. Para cada uno da: index (índice del subtítulo), text (máximo 4 palabras y 24 caracteres) y kind: "dato" (cifra, precio, porcentaje o plazo que se dice), "idea" (concepto clave) o "seccion" (cambio de tema, funciona como título).
Reglas estrictas: usa SOLO índices que existan; el texto debe salir de lo que se dice en ese momento: NO inventes cifras, precios, promesas, resultados ni testimonios; no copies el subtítulo entero; deja al menos 8 segundos entre un texto y otro; el primero no antes del segundo 3. Si hay pocos momentos buenos, devuelve menos.
Transcripción:
${cues.map((c, i) => `${i} [${Math.round(c.start / 1000)}] ${String(c.text).slice(0, 240)}`).join('\n')}`;

export const CALLOUTS_SCHEMA = {
  type: 'OBJECT',
  properties: { callouts: { type: 'ARRAY', items: { type: 'OBJECT', properties: { index: { type: 'INTEGER' }, text: { type: 'STRING' }, kind: { type: 'STRING' } }, required: ['index', 'text', 'kind'] } } },
  required: ['callouts'],
};

/** No se confía en el modelo: índices válidos, texto corto, tipos conocidos, separación mínima y a lo sumo [max]. */
export function normalizeCallouts(raw, cues, max) {
  const want = Math.min(Math.max(1, Number(max) || 1), MAX_CALLOUTS);
  const out = [];
  for (const c of Array.isArray(raw?.callouts) ? raw.callouts : []) {
    const i = Math.trunc(Number(c?.index));
    if (!Number.isFinite(i) || i < 0 || i >= cues.length) continue;
    const text = String(c?.text ?? '').trim().replace(/\s+/g, ' ');
    if (!text || text.length > 24 || text.split(' ').length > 4) continue;
    const startMs = cues[i].start;
    if (startMs < 3000 && out.length === 0 && startMs < 2000) continue;
    if (out.some((o) => Math.abs(o.startMs - startMs) < 8000)) continue;
    const kind = ['dato', 'idea', 'seccion'].includes(c?.kind) ? c.kind : 'idea';
    out.push({ startMs, endMs: Math.max(startMs + 1800, Math.min(cues[i].end, startMs + 3500)), text, kind });
    if (out.length >= want) break;
  }
  return out.sort((a, b) => a.startMs - b.startMs);
}

export const MAX_REELS = 8;
export const REELS_PROMPT = (cues, count, reelSec, lang) => `Eres editor de reels (TikTok, Reels, Shorts) en ${lang}. Abajo está la transcripción de un video, una línea por subtítulo con formato "índice [segundo de inicio] texto".
Elige ${count} momentos para reels de unos ${reelSec} segundos cada uno. Cada reel es un tramo CONTINUO que empieza en un subtítulo (startIndex) y termina en otro (endIndex), sin cortar frases a la mitad.
Criterios: empieza con una frase que enganche en los primeros 3 segundos (pregunta, afirmación fuerte, dato o problema), que se entienda sin ver el resto del video, que tenga una idea completa y un cierre natural, y con valor real para el espectador. Los reels no deben solaparse y deben ser distintos entre sí. Ordénalos del mejor al peor.
Para cada uno da: startIndex, endIndex, title (máx 60 caracteres, describe de qué trata, sin exagerar) y reason (una frase de por qué funciona).
Reglas estrictas: usa SOLO índices que existan en la transcripción; NO inventes contenido, datos ni promesas que no estén en el texto; si no hay ${count} momentos buenos, devuelve menos.
Transcripción:
${cues.map((c, i) => `${i} [${Math.round(c.start / 1000)}] ${String(c.text).slice(0, 240)}`).join('\n')}`;

export const REELS_SCHEMA = {
  type: 'OBJECT',
  properties: { reels: { type: 'ARRAY', items: { type: 'OBJECT', properties: { startIndex: { type: 'INTEGER' }, endIndex: { type: 'INTEGER' }, title: { type: 'STRING' }, reason: { type: 'STRING' } }, required: ['startIndex', 'endIndex', 'title', 'reason'] } } },
  required: ['reels'],
};

/** No se confía en el modelo: índices acotados, duración llevada a ~reelSec, sin solapes. cues: [{start,end,text}] en ms. */
export function normalizeReels(raw, cues, count, reelSec) {
  const n = cues.length; const want = Math.min(Math.max(1, Number(count) || 1), MAX_REELS);
  const target = reelSec * 1000; const max = target * 1.5; const min = target * 0.5;
  const out = [];
  for (const r of Array.isArray(raw?.reels) ? raw.reels : []) {
    if (out.length >= want) break;
    let a = Math.trunc(Number(r?.startIndex)), b = Math.trunc(Number(r?.endIndex));
    if (!Number.isFinite(a) || !Number.isFinite(b) || a < 0 || b < 0 || a >= n) continue;
    b = Math.min(Math.max(a, b), n - 1);
    while (b > a && cues[b].end - cues[a].start > max) b--;
    while (b < n - 1 && cues[b].end - cues[a].start < min && cues[b + 1].end - cues[a].start <= max) b++;
    const startMs = cues[a].start, endMs = cues[b].end;
    if (endMs - startMs < min || endMs - startMs > max * 1.0001) continue;
    if (out.some((o) => startMs < o.endMs && endMs > o.startMs)) continue;
    out.push({ startMs, endMs, title: String(r?.title ?? '').trim().slice(0, 80) || `Reel ${out.length + 1}`, reason: String(r?.reason ?? '').trim().slice(0, 200) });
  }
  return out;
}

// ---------- Música para reels: la IA elige de la biblioteca del usuario (solo nombres, estilos y duraciones; nunca audio) ----------
/** Energía medida en el teléfono (0–1, o -1 si aún no se analizó) en palabras para el prompt. */
export const energyWord = (e) => { const n = Number(e); return !Number.isFinite(n) || n < 0 ? 'energía sin medir' : n >= 0.62 ? 'energía alta' : n >= 0.35 ? 'energía media' : 'energía baja'; };

export const MUSIC_PROMPT = (reels, tracks, lang) => `Eres editor de reels (TikTok, Reels, Shorts) en ${lang}. Debes elegir la música de fondo de cada reel usando SOLO las canciones de la biblioteca del usuario.
Biblioteca (id | nombre | estilos | duración en segundos | energía medida al escuchar la canción | ritmo):
${tracks.map((t) => `${t.id} | ${t.name} | ${t.tags.join(', ') || 'sin estilos'} | ${Math.round(t.durationMs / 1000)} | ${energyWord(t.energy)} | ${Number(t.bpm) > 0 ? `${Math.round(t.bpm)} bpm` : 'ritmo no medido'}`).join('\n')}
Reels (índice | título | por qué funciona | texto que se dice):
${reels.map((r, i) => `${i} | ${r.title} | ${r.reason} | ${r.text.slice(0, 500)}`).join('\n')}
Para cada reel elige la canción cuyo estilo y nombre mejor acompañen el tono de lo que se dice (ritmo, emoción, energía). Usa la energía y el ritmo medidos: una idea urgente o motivadora pide energía alta y más bpm; una reflexión, historia o despedida pide energía baja o media y menos bpm; una intro debe invitar a escuchar sin tapar la voz. Si dos canciones sirven igual, prefiere la que tenga energía medida. Prefiere canciones que duren al menos lo que dura el reel. Si hay suficientes canciones, no repitas la misma en dos reels.
Devuelve SOLO JSON: picks = lista con reelIndex, trackId (exactamente un id de la biblioteca) y why (una frase). NO inventes ids.`;

export const MUSIC_SCHEMA = {
  type: 'OBJECT',
  properties: { picks: { type: 'ARRAY', items: { type: 'OBJECT', properties: { reelIndex: { type: 'INTEGER' }, trackId: { type: 'STRING' }, why: { type: 'STRING' } }, required: ['reelIndex', 'trackId', 'why'] } } },
  required: ['picks'],
};

/** No se confía en el modelo: solo ids de la biblioteca, un máximo de una canción por reel, y sin repetir mientras alcancen las canciones. */
export function normalizeMusic(raw, reelCount, tracks) {
  const ids = new Set(tracks.map((t) => t.id));
  const noRepeat = tracks.length >= reelCount;
  const used = new Set(); const seen = new Set(); const out = [];
  for (const p of Array.isArray(raw?.picks) ? raw.picks : []) {
    const i = Math.trunc(Number(p?.reelIndex)); const id = String(p?.trackId ?? '');
    if (!Number.isFinite(i) || i < 0 || i >= reelCount || seen.has(i) || !ids.has(id)) continue;
    if (noRepeat && used.has(id)) continue;
    seen.add(i); used.add(id);
    out.push({ reelIndex: i, trackId: id, why: String(p?.why ?? '').trim().slice(0, 160) });
  }
  return out.sort((a, b) => a.reelIndex - b.reelIndex);
}

// ---------- Imágenes de apoyo: la IA propone QUÉ ilustrar y CUÁNDO (recibe solo el texto de los subtítulos) ----------
export const MAX_VISUALS = 6;
export const VISUALS_PROMPT = (cues, max, lang) => `Eres editor de reels en ${lang}. Abajo está la transcripción de un video, una línea por subtítulo con formato "índice [segundo de inicio] texto".
Elige hasta ${max} momentos en los que una IMAGEN ILUSTRATIVA pequeña en pantalla ayude a entender lo que se dice (un objeto, una metáfora visual simple, un concepto concreto). Para cada uno da: index (índice del subtítulo) y prompt: descripción en INGLÉS, de 30 a 70 palabras, de UNA escena completa y rica: el sujeto principal, 2 o 3 elementos de apoyo que cuenten la idea, el entorno o fondo con profundidad, la iluminación (por ejemplo luz cálida lateral, contraluz suave), la paleta de colores y el ángulo de cámara. Que se vea como una ilustración profesional de anuncio, no como un icono simple.
Reglas estrictas: usa SOLO índices que existan; la imagen debe ilustrar lo que se dice, sin inventar cifras, promesas ni resultados; sin texto, letras ni números dentro de la imagen; sin marcas, logos ni personas reales o famosas; deja al menos 10 segundos entre una imagen y otra; la primera no antes del segundo 3. Si hay pocos momentos buenos, devuelve menos.
Transcripción:
${cues.map((c, i) => `${i} [${Math.round(c.start / 1000)}] ${String(c.text).slice(0, 240)}`).join('\n')}`;

export const VISUALS_SCHEMA = {
  type: 'OBJECT',
  properties: { visuals: { type: 'ARRAY', items: { type: 'OBJECT', properties: { index: { type: 'INTEGER' }, prompt: { type: 'STRING' } }, required: ['index', 'prompt'] } } },
  required: ['visuals'],
};

/** No se confía en el modelo: índices válidos, descripción de tamaño razonable, separación mínima y a lo sumo [max]. */
export function normalizeVisuals(raw, cues, max) {
  const want = Math.min(Math.max(1, Number(max) || 1), MAX_VISUALS);
  const out = [];
  for (const v of Array.isArray(raw?.visuals) ? raw.visuals : []) {
    const i = Math.trunc(Number(v?.index));
    if (!Number.isFinite(i) || i < 0 || i >= cues.length) continue;
    const prompt = String(v?.prompt ?? '').replace(/\s+/g, ' ').trim();
    if (prompt.length < 8 || prompt.length > 800) continue;
    const startMs = cues[i].start;
    if (startMs < 2000) continue;
    if (out.some((o) => Math.abs(o.startMs - startMs) < 10000)) continue;
    out.push({ startMs, endMs: Math.max(startMs + 2500, Math.min(cues[i].end + 1500, startMs + 4500)), prompt });
    if (out.length >= want) break;
  }
  return out.sort((a, b) => a.startMs - b.startMs);
}
