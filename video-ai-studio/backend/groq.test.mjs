import test from 'node:test';
import assert from 'node:assert/strict';
import { splitSegments, transcribeGroq } from './groq.mjs';

test('segmentos largos se parten en trozos de ≤6 s sin perder palabras', () => {
  const r = splitSegments([{ start: 0, end: 14, text: 'uno dos tres cuatro cinco seis siete ocho nueve' }]);
  assert.equal(r.length, 3);
  assert.ok(r.every((c) => c.end - c.start <= 6));
  assert.equal(r.map((c) => c.text).join(' '), 'uno dos tres cuatro cinco seis siete ocho nueve');
  assert.equal(r[0].start, 0); assert.equal(r.at(-1).end, 14);
});
test('descarta segmentos vacíos o sin tiempos', () => {
  assert.deepEqual(splitSegments([{ start: 0, end: 1, text: ' ' }, { start: 'x', end: 2, text: 'a' }, null]), []);
});
test('envía el audio y el idioma a Groq y devuelve los segmentos', async () => {
  let seen;
  const fetchImpl = async (url, o) => { seen = { url, auth: o.headers.authorization, f: o.body }; return { ok: true, json: async () => ({ segments: [{ start: 1, end: 3, text: 'hola' }] }) }; };
  const r = await transcribeGroq({ key: 'k', audio: Buffer.from('abc'), mime: 'audio/wav', lang: 'es', fetchImpl });
  assert.deepEqual(r, [{ start: 1, end: 3, text: 'hola' }]);
  assert.match(seen.url, /groq\.com/); assert.equal(seen.auth, 'Bearer k');
  assert.equal(seen.f.get('language'), 'es'); assert.equal(seen.f.get('file').name, 'audio.wav');
});
test('error de Groq saturado → 503, otro error → 502', async () => {
  const mk = (s) => async () => ({ ok: false, status: s, text: async () => 'x' });
  await assert.rejects(transcribeGroq({ key: 'k', audio: Buffer.from('a'), mime: 'audio/wav', fetchImpl: mk(429) }), (e) => e.status === 503);
  await assert.rejects(transcribeGroq({ key: 'k', audio: Buffer.from('a'), mime: 'audio/wav', fetchImpl: mk(401) }), (e) => e.status === 502);
});
