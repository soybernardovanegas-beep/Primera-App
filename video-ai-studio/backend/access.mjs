// Códigos de acceso por persona con límite diario por tipo de uso. Los contadores viven en memoria:
// se reinician si el servidor se reinicia (suficiente para uso personal/de equipo; para vender hace falta una base de datos).
import { timingSafeEqual } from 'node:crypto';

export const KINDS = ['transcribe', 'assistant', 'generate', 'image'];
// 'image' cuesta dinero por imagen (≈ US$0,03–0,07): por eso tiene tope diario también para el propietario.
export const DEFAULT_LIMITS = { transcribe: 30, assistant: 100, generate: 100, image: 40 };

export function same(a, b) {
  const x = Buffer.from(String(a)), y = Buffer.from(String(b));
  return x.length === y.length && timingSafeEqual(x, y);
}

/** config: { "<codigo>": { name, limits?: {transcribe, assistant, generate} } }  (límite 0 = bloqueado, null = sin límite) */
export function createAccess(config, now = () => new Date()) {
  const entries = Object.entries(config);
  const used = new Map(); // `${codigo}|${día}|${tipo}` -> n
  const day = () => now().toISOString().slice(0, 10);
  return {
    check(code, kind) {
      if (typeof code !== 'string' || !code) return { ok: false, status: 401, error: 'no autorizado' };
      const hit = entries.find(([c]) => same(c, code));
      if (!hit) return { ok: false, status: 401, error: 'no autorizado' };
      const [c, cfg] = hit;
      const limit = (cfg.limits && kind in cfg.limits) ? cfg.limits[kind] : DEFAULT_LIMITS[kind];
      const key = `${c}|${day()}|${kind}`;
      const n = used.get(key) ?? 0;
      if (limit !== null && n >= limit) return { ok: false, status: 429, error: `Llegaste al límite diario (${limit}) de este tipo de uso. Se renueva mañana (hora UTC).` };
      used.set(key, n + 1);
      return { ok: true, name: cfg.name || 'sin nombre', remaining: limit === null ? null : limit - n - 1 };
    },
    /** Consulta cuánto le queda a una persona hoy, sin gastar nada. */
    peek(code) {
      if (typeof code !== 'string' || !code) return null;
      const hit = entries.find(([c]) => same(c, code));
      if (!hit) return null;
      const [c, cfg] = hit;
      const out = { name: cfg.name || 'sin nombre', day: day(), kinds: {} };
      for (const kind of KINDS) {
        const limit = (cfg.limits && kind in cfg.limits) ? cfg.limits[kind] : DEFAULT_LIMITS[kind];
        const n = used.get(`${c}|${day()}|${kind}`) ?? 0;
        out.kinds[kind] = { limit, used: n, remaining: limit === null ? null : Math.max(0, limit - n) };
      }
      return out;
    },
    /** Resumen de todo el equipo para el administrador: nombre, uso de hoy y límites. NUNCA incluye los códigos. */
    team() {
      return entries.map(([c, cfg]) => {
        const kinds = {};
        for (const kind of KINDS) {
          const limit = (cfg.limits && kind in cfg.limits) ? cfg.limits[kind] : DEFAULT_LIMITS[kind];
          const n = used.get(`${c}|${day()}|${kind}`) ?? 0;
          kinds[kind] = { limit, used: n };
        }
        return { name: cfg.name || 'sin nombre', kinds };
      });
    },
    /** Devuelve el uso si el servicio falla (no cobra intentos que no dieron resultado). */
    refund(code, kind) {
      const hit = entries.find(([c]) => same(c, code));
      if (!hit) return;
      const key = `${hit[0]}|${day()}|${kind}`;
      if ((used.get(key) ?? 0) > 0) used.set(key, used.get(key) - 1);
    },
  };
}

/** ACCESS_CODES (JSON) tiene prioridad; si no, APP_TOKEN funciona como un solo usuario "propietario" sin límites. */
export function loadConfig(env) {
  if (env.ACCESS_CODES) {
    let cfg;
    try { cfg = JSON.parse(env.ACCESS_CODES); } catch { throw new Error('ACCESS_CODES no es JSON válido'); }
    if (!cfg || typeof cfg !== 'object' || Array.isArray(cfg) || !Object.keys(cfg).length) throw new Error('ACCESS_CODES debe ser un objeto con al menos un código');
    for (const [c, v] of Object.entries(cfg)) if (c.length < 8) throw new Error('Cada código debe tener al menos 8 caracteres');
    return cfg;
  }
  if (env.APP_TOKEN) return { [env.APP_TOKEN]: { name: 'propietario', limits: { transcribe: null, assistant: null, generate: null, image: Number(env.IMAGE_DAILY_LIMIT) || 80 } } };
  throw new Error('Falta ACCESS_CODES o APP_TOKEN');
}
