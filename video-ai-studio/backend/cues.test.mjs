import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeCues, PROMPT } from './cues.mjs';

test('convierte a ms, ordena y quita solapes', () => {
  const c = normalizeCues([{ start: 3, end: 5, text: 'b' }, { start: 0.5, end: 3.5, text: ' a ' }]);
  assert.deepEqual(c, [{ startMs: 500, endMs: 3000, text: 'a' }, { startMs: 3000, endMs: 5000, text: 'b' }]);
});
test('descarta basura y corrige tiempos inválidos', () => {
  const c = normalizeCues([{ start: 'x', end: 1, text: 'no' }, { start: 1, end: 1, text: 'sin fin' }, { start: 2, end: 3, text: '' }, null, { start: -1, end: 2, text: 'neg' }]);
  assert.deepEqual(c, [{ startMs: 1000, endMs: 2500, text: 'sin fin' }]);
});
test('recorta a la duración y no es arreglo', () => {
  assert.deepEqual(normalizeCues([{ start: 1, end: 99, text: 'a' }, { start: 50, end: 51, text: 'fuera' }], 10_000), [{ startMs: 1000, endMs: 10000, text: 'a' }]);
  assert.deepEqual(normalizeCues({ a: 1 }), []);
});

test('PROMPT: idioma fijo o detección automática', () => {
  assert.match(PROMPT('inglés'), /en inglés/);
  assert.match(PROMPT(null), /MISMO idioma/);
});

test('PROMPT literal pide conservar muletillas solo cuando se activa', async () => {
  const { PROMPT } = await import('./cues.mjs');
  assert.match(PROMPT('español', true), /muletillas/);
  assert.doesNotMatch(PROMPT('español'), /TRANSCRIPCIÓN LITERAL/);
});
