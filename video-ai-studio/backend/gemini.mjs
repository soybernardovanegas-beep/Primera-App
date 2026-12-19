// Llamada a Gemini con reintentos. Los errores 429/500/502/503/504 de Google casi siempre son pasajeros ("modelo saturado"):
// se reintenta con espera creciente y, si el modelo principal sigue saturado, se prueba el de respaldo.
export const RETRYABLE = new Set([429, 500, 502, 503, 504]);

const URL_OF = (model) => `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;

/**
 * @param {{key:string, models:string[], body:object, fetchImpl?:Function, sleep?:Function, delaysMs?:number[], log?:Function}} o
 * models[0] = principal (hasta 3 intentos), el resto = respaldo (hasta 2 intentos cada uno).
 * Devuelve { json, model } con el modelo que respondió. Lanza Error con .status (503 si Gemini sigue saturado, 502 si es otro error) y .detail.
 */
export async function callGemini({ key, models, body, fetchImpl = fetch, sleep = (ms) => new Promise((r) => setTimeout(r, ms)), delaysMs = [1500, 4000], log = () => {} }) {
  let last = { status: 0, detail: '' };
  for (const [mi, model] of models.entries()) {
    const attempts = mi === 0 ? 3 : 2;
    for (let a = 0; a < attempts; a++) {
      let r;
      try {
        r = await fetchImpl(URL_OF(model), { method: 'POST', headers: { 'content-type': 'application/json', 'x-goog-api-key': key }, body: JSON.stringify(body) });
      } catch (e) {
        last = { status: 0, detail: String(e.message ?? e).slice(0, 300) };   // fallo de red: también se reintenta
        if (a < attempts - 1) { await sleep(delaysMs[Math.min(a, delaysMs.length - 1)]); continue; }
        break;
      }
      if (r.ok) return { json: await r.json(), model };
      const detail = (await r.text()).slice(0, 300);
      last = { status: r.status, detail };
      // 404/400 = ese nombre de modelo no existe (o no sirve) para esta clave: se pasa al siguiente modelo en vez de abandonar.
      if ((r.status === 404 || r.status === 400) && mi < models.length - 1) { log(`Gemini ${r.status} con ${model}: modelo no válido o no disponible, pruebo el siguiente. ${detail}`); break; }
      if (!RETRYABLE.has(r.status)) throw Object.assign(new Error(`Gemini respondió ${r.status} con ${model}${r.status === 400 ? ' (revisa que el nombre del modelo en las variables de Render exista)' : ''}`), { status: 502, detail });
      log(`Gemini ${r.status} con ${model} (intento ${a + 1}/${attempts})`);
      if (a < attempts - 1) {
        const ra = Number(r.headers?.get?.('retry-after'));
        await sleep(Number.isFinite(ra) && ra > 0 ? Math.min(ra * 1000, 10_000) : delaysMs[Math.min(a, delaysMs.length - 1)]);
      }
    }
  }
  const busy = last.status === 503 || last.status === 429 || last.status === 0;
  throw Object.assign(new Error(busy ? `Gemini está saturado en este momento (respondió ${last.status || 'sin conexión'}). Espera un minuto y vuelve a intentar.` : `Gemini respondió ${last.status}`),
    { status: busy ? 503 : 502, detail: last.detail });
}
