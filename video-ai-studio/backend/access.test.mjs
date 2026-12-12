import test from 'node:test';
import assert from 'node:assert/strict';
import { createAccess, loadConfig } from './access.mjs';

const cfg = { 'codigo-ana-123': { name: 'Ana', limits: { transcribe: 2 } }, 'codigo-luis-456': { name: 'Luis' } };

test('rechaza códigos desconocidos o vacíos', () => {
  const a = createAccess(cfg);
  for (const c of [undefined, '', 'x', 'codigo-ana-12']) assert.equal(a.check(c, 'generate').status, 401);
});

test('límite diario por persona y por tipo; no se mezclan', () => {
  const a = createAccess(cfg);
  assert.equal(a.check('codigo-ana-123', 'transcribe').remaining, 1);
  assert.equal(a.check('codigo-ana-123', 'transcribe').remaining, 0);
  const r = a.check('codigo-ana-123', 'transcribe');
  assert.equal(r.status, 429); assert.match(r.error, /límite diario/);
  assert.ok(a.check('codigo-ana-123', 'generate').ok);      // otro tipo sigue disponible
  assert.ok(a.check('codigo-luis-456', 'transcribe').ok);   // otra persona no se afecta
});

test('el límite se renueva al día siguiente y refund devuelve el uso', () => {
  let d = new Date('2026-12-12T10:00:00Z');
  const a = createAccess(cfg, () => d);
  a.check('codigo-ana-123', 'transcribe'); a.check('codigo-ana-123', 'transcribe');
  assert.equal(a.check('codigo-ana-123', 'transcribe').status, 429);
  a.refund('codigo-ana-123', 'transcribe');
  assert.ok(a.check('codigo-ana-123', 'transcribe').ok);
  d = new Date('2026-12-13T00:00:01Z');
  assert.equal(a.check('codigo-ana-123', 'transcribe').remaining, 1);
});

test('límite 0 bloquea y null no limita', () => {
  const a = createAccess({ 'codigo-bloq-111': { limits: { generate: 0 } }, 'codigo-libre-22': { limits: { generate: null } } });
  assert.equal(a.check('codigo-bloq-111', 'generate').status, 429);
  for (let i = 0; i < 500; i++) assert.ok(a.check('codigo-libre-22', 'generate').ok);
});

test('config: ACCESS_CODES, APP_TOKEN y errores', () => {
  assert.equal(Object.keys(loadConfig({ ACCESS_CODES: JSON.stringify(cfg) })).length, 2);
  assert.equal(createAccess(loadConfig({ APP_TOKEN: 'secreto-largo' })).check('secreto-largo', 'transcribe').remaining, null);
  assert.throws(() => loadConfig({}), /Falta/);
  assert.throws(() => loadConfig({ ACCESS_CODES: '{no' }), /JSON/);
  assert.throws(() => loadConfig({ ACCESS_CODES: '{"corto":{}}' }), /8 caracteres/);
  assert.throws(() => loadConfig({ ACCESS_CODES: '[]' }), /objeto/);
});

test('peek informa el uso sin gastarlo y no filtra a desconocidos', () => {
  const a = createAccess(cfg);
  a.check('codigo-ana-123', 'transcribe');
  const u = a.peek('codigo-ana-123');
  assert.equal(u.name, 'Ana'); assert.deepEqual(u.kinds.transcribe, { limit: 2, used: 1, remaining: 1 });
  assert.equal(a.peek('codigo-ana-123').kinds.transcribe.used, 1);   // consultar no gasta
  assert.equal(u.kinds.generate.limit, 100);
  assert.equal(a.peek('nope'), null); assert.equal(a.peek(undefined), null);
});

test('team: lista a todos con su uso y nunca los códigos', () => {
  const a = createAccess(cfg);
  a.check('codigo-ana-123', 'transcribe');
  const t = a.team();
  assert.deepEqual(t.map((x) => x.name), ['Ana', 'Luis']);
  assert.equal(t[0].kinds.transcribe.used, 1); assert.equal(t[0].kinds.transcribe.limit, 2);
  assert.equal(JSON.stringify(t).includes('codigo-'), false);
});
