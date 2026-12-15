import test from 'node:test';
import assert from 'node:assert/strict';
import { extractImage, generateImage, STYLE, ASPECTS, normalizeAspect } from './images.mjs';
import { normalizeVisuals } from './actions.mjs';

const cues = [0, 5, 12, 25, 40].map((s, i) => ({ start: s * 1000, end: s * 1000 + 4000, text: `frase ${i}` }));

test('extractImage acepta inlineData y inline_data, y devuelve null sin imagen', () => {
  assert.deepEqual(extractImage({ candidates: [{ content: { parts: [{ text: 'x' }, { inlineData: { mimeType: 'image/png', data: 'AAA' } }] } }] }), { mime: 'image/png', data: 'AAA' });
  assert.equal(extractImage({ candidates: [{ content: { parts: [{ inline_data: { mime_type: 'image/jpeg', data: 'BBB' } }] } }] }).mime, 'image/jpeg');
  assert.equal(extractImage({ candidates: [{ content: { parts: [{ text: 'solo texto' }] } }] }), null);
});
test('generateImage envía el estilo sin texto/logos y pide IMAGE', async () => {
  let body;
  const fetchImpl = async (u, o) => { body = JSON.parse(o.body); return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ inlineData: { mimeType: 'image/png', data: 'ZZZ' } }] } }] }) }; };
  const r = await generateImage({ key: 'k', models: ['m'], prompt: '  a red toolbox on a table ', fetchImpl });
  assert.equal(r.data, 'ZZZ'); assert.equal(r.model, 'm');
  assert.deepEqual(body.generationConfig.responseModalities, ['IMAGE']);
  assert.ok(body.contents[0].parts[0].text.startsWith('a red toolbox on a table.')); assert.ok(body.contents[0].parts[0].text.includes(STYLE));
});
test('generateImage: sin imagen en la respuesta → 502 con motivo; prompt vacío → 400', async () => {
  const fetchImpl = async () => ({ ok: true, json: async () => ({ candidates: [{ finishReason: 'SAFETY', content: { parts: [] } }] }) });
  await assert.rejects(generateImage({ key: 'k', models: ['m'], prompt: 'something nice here', fetchImpl }), (e) => e.status === 502 && /SAFETY/.test(e.message));
  await assert.rejects(generateImage({ key: 'k', models: ['m'], prompt: ' ', fetchImpl }), (e) => e.status === 400);
});
test('normalizeVisuals: índices válidos, separación de 10 s, nada antes del segundo 2, máximo pedido', () => {
  const raw = { visuals: [
    { index: 0, prompt: 'a lightbulb glowing over a desk' },     // empieza en 0 s: se descarta
    { index: 1, prompt: 'a lightbulb glowing over a desk' },
    { index: 2, prompt: 'a handshake between two hands' },       // a 7 s del anterior: se descarta
    { index: 3, prompt: 'a growing green plant in a pot' },
    { index: 99, prompt: 'índice que no existe en la lista' },
    { index: 4, prompt: 'corta' },
  ] };
  const r = normalizeVisuals(raw, cues, 5);
  assert.deepEqual(r.map((v) => v.startMs), [5000, 25000]);
  assert.ok(r.every((v) => v.endMs - v.startMs >= 2500 && v.endMs - v.startMs <= 4500));
  assert.equal(normalizeVisuals(raw, cues, 1).length, 1);
  assert.deepEqual(normalizeVisuals({}, cues, 3), []);
});

test('estilo de imagen: pide escena rica y mantiene las prohibiciones (sin texto, marcas ni personas reales)', () => {
  assert.ok(/detailed/i.test(STYLE) && /depth/i.test(STYLE) && /lighting/i.test(STYLE));
  assert.ok(/no text/i.test(STYLE) && /no logos/i.test(STYLE) && /no real or recognizable people/i.test(STYLE));
});

test('generateImage con forma: pide imageConfig y la describe en el texto; solo acepta formas conocidas', async () => {
  let body;
  const ok = { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ inlineData: { mimeType: 'image/png', data: 'Q' } }] } }] }) };
  await generateImage({ key: 'k', models: ['m'], prompt: 'a workshop scene with tools', aspect: '21:9', fetchImpl: async (u, o) => { body = JSON.parse(o.body); return ok; } });
  assert.equal(body.generationConfig.imageConfig.aspectRatio, '21:9');
  assert.ok(body.contents[0].parts[0].text.includes(ASPECTS['21:9']));
  assert.equal(normalizeAspect('99:1'), '1:1'); assert.equal(normalizeAspect(undefined), '1:1');
  await generateImage({ key: 'k', models: ['m'], prompt: 'a workshop scene with tools', aspect: 'raro', fetchImpl: async (u, o) => { body = JSON.parse(o.body); return ok; } });
  assert.equal(body.generationConfig.imageConfig, undefined);
});
test('generateImage: si Gemini rechaza la forma (400) reintenta sin imageConfig', async () => {
  const bodies = [];
  const fetchImpl = async (u, o) => {
    const b = JSON.parse(o.body); bodies.push(b);
    if (b.generationConfig.imageConfig) return { ok: false, status: 400, text: async () => 'Unknown field imageConfig', headers: new Map() };
    return { ok: true, json: async () => ({ candidates: [{ content: { parts: [{ inlineData: { mimeType: 'image/png', data: 'R' } }] } }] }) };
  };
  const r = await generateImage({ key: 'k', models: ['m'], prompt: 'a workshop scene with tools', aspect: '16:9', fetchImpl });
  assert.equal(r.data, 'R'); assert.equal(bodies.length, 2); assert.equal(bodies[1].generationConfig.imageConfig, undefined);
});
