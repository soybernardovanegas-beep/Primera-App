import test from 'node:test';
import assert from 'node:assert/strict';
import { callGemini } from './gemini.mjs';

const ok = (json) => ({ ok: true, status: 200, json: async () => json, text: async () => '', headers: new Map() });
const err = (status, headers = new Map()) => ({ ok: false, status, text: async () => `fallo ${status}`, headers });
const run = (responses, models = ['A', 'B']) => {
  const calls = []; const waits = [];
  const fetchImpl = async (url) => { calls.push(url.match(/models\/([^:]+):/)[1]); const r = responses.shift(); if (r instanceof Error) throw r; return r; };
  return { calls, waits, p: callGemini({ key: 'k', models, body: {}, fetchImpl, sleep: async (ms) => { waits.push(ms); }, delaysMs: [10, 20] }) };
};

test('un 503 pasajero se reintenta y responde', async () => {
  const t = run([err(503), ok({ x: 1 })]);
  const r = await t.p; assert.deepEqual(r, { json: { x: 1 }, model: 'A' }); assert.deepEqual(t.calls, ['A', 'A']); assert.deepEqual(t.waits, [10]);
});
test('si el principal sigue saturado usa el de respaldo', async () => {
  const t = run([err(503), err(503), err(503), ok({ y: 2 })]);
  const r = await t.p; assert.equal(r.model, 'B'); assert.deepEqual(t.calls, ['A', 'A', 'A', 'B']);
});
test('si todo sigue saturado, avisa con 503 y un mensaje claro', async () => {
  const t = run([err(503), err(503), err(503), err(503), err(503)]);
  await assert.rejects(t.p, (e) => e.status === 503 && /saturado/.test(e.message));
  assert.equal(t.calls.length, 5);
});
test('errores que no son pasajeros (clave mala, petición inválida) no se reintentan', async () => {
  for (const s of [400, 401, 403]) {
    const t = run([err(s), ok({})]);
    await assert.rejects(t.p, (e) => e.status === 502 && e.message === `Gemini respondió ${s} con A`); assert.equal(t.calls.length, 1);
  }
});
test('un fallo de red también se reintenta', async () => {
  const t = run([new Error('ECONNRESET'), ok({ z: 3 })]); assert.deepEqual((await t.p).json, { z: 3 });
});
test('respeta Retry-After (máximo 10 s)', async () => {
  const t = run([err(429, new Map([['retry-after', '3']])), err(429, new Map([['retry-after', '99']])), ok({})]);
  await t.p; assert.deepEqual(t.waits, [3000, 10000]);
});
test('sin modelo de respaldo funciona igual', async () => {
  const t = run([err(500), ok({ w: 4 })], ['A']); assert.equal((await t.p).model, 'A');
});

test('modelo inexistente (404) pasa al siguiente modelo', async () => {
  const t = run([err(404), ok({ z: 3 })]);
  const r = await t.p; assert.equal(r.model, 'B'); assert.deepEqual(t.calls, ['A', 'B']);
});
test('404 en el único/último modelo es un error claro', async () => {
  const t = run([err(404), err(404)]);
  await assert.rejects(t.p, (e) => e.status === 502 && /404 con B/.test(e.message));
});
