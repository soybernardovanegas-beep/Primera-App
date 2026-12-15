// Generación de imágenes con Gemini (modelo de imágenes). Devuelve la imagen en base64.
import { callGemini } from './gemini.mjs';

/** Se añade a TODA petición: sin texto, sin logos ni marcas, sin personas reales ni rostros reconocibles. */
export const STYLE = 'Polished high-end digital illustration with a rich 3D-rendered look, highly detailed, layered composition with foreground, midground and background, supporting props that tell the story, cinematic soft lighting with gentle rim light and subtle shadows, shallow depth of field, cohesive vibrant color palette, premium advertising quality, square composition. No text, no letters, no numbers, no logos, no brands, no real or recognizable people, no watermarks.';

export const MAX_PROMPT = 900;

/** Saca la primera imagen de una respuesta de Gemini (acepta inlineData y inline_data). Devuelve { mime, data } o null. */
export function extractImage(json) {
  for (const p of json?.candidates?.[0]?.content?.parts ?? []) {
    const d = p?.inlineData ?? p?.inline_data;
    if (d?.data) return { mime: String(d.mimeType ?? d.mime_type ?? 'image/png'), data: String(d.data) };
  }
  return null;
}

export async function generateImage({ key, models, prompt, fetchImpl = fetch, log = () => {}, sleep }) {
  const text = String(prompt ?? '').replace(/\s+/g, ' ').trim().slice(0, MAX_PROMPT);
  if (text.length < 5) throw Object.assign(new Error('Falta la descripción de la imagen'), { status: 400 });
  const { json, model } = await callGemini({
    key, models, log, fetchImpl, ...(sleep ? { sleep } : {}),
    body: { contents: [{ parts: [{ text: `${text}. ${STYLE}` }] }], generationConfig: { responseModalities: ['IMAGE'] } },
  });
  const img = extractImage(json);
  if (!img) {
    const why = json?.candidates?.[0]?.finishReason || json?.promptFeedback?.blockReason || 'sin imagen';
    throw Object.assign(new Error(`Gemini no devolvió imagen (${why}). Prueba con otra descripción.`), { status: 502 });
  }
  return { ...img, model };
}
