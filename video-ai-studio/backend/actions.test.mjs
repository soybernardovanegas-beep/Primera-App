import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizePlan, normalizeContent, MAX_ACTIONS } from './actions.mjs';

test('limita rangos y rellena valores por defecto', () => {
  const p = normalizePlan({ actions: [{ type: 'set_speed', speed: 99 }, { type: 'remove_silences', sensitivity: 5, minSilenceMs: 10 }, { type: 'trim_to_duration', seconds: 'x' }], unsupported: [] });
  assert.deepEqual(p.actions, [{ type: 'set_speed', speed: 4 }, { type: 'remove_silences', sensitivity: 1, minSilenceMs: 300 }, { type: 'trim_to_duration', seconds: 30 }]);
});
test('descarta acciones inventadas y lo avisa', () => {
  const p = normalizePlan({ actions: [{ type: 'delete_all_files' }, { type: 'add_subtitles' }] });
  assert.equal(p.actions.length, 1); assert.equal(p.actions[0].type, 'add_subtitles');
  assert.match(p.unsupported[0], /desconocida/);
});
test('validaciones de formato, estilo y texto', () => {
  const p = normalizePlan({ actions: [{ type: 'set_format', format: '8k' }, { type: 'subtitle_style', style: 'verde' }, { type: 'subtitle_style', style: 'rojo', size: 'grande' },
    { type: 'add_text', text: '   ' }, { type: 'add_text', text: 'x'.repeat(100), startSec: 5, endSec: 1, position: 'arriba' }] });
  assert.deepEqual(p.actions[0], { type: 'subtitle_style', style: 'rojo', size: 'grande' });
  const t = p.actions[1]; assert.equal(t.text.length, 60); assert.equal(t.endSec, 5.5); assert.equal(t.position, 'center');
  assert.equal(p.actions.length, 2);
});
test('máximo de acciones y entradas raras', () => {
  const many = Array.from({ length: 20 }, () => ({ type: 'add_subtitles' }));
  assert.equal(normalizePlan({ actions: many }).actions.length, MAX_ACTIONS);
  assert.deepEqual(normalizePlan(null), { actions: [], unsupported: [] });
  assert.deepEqual(normalizePlan({ actions: 'hola', unsupported: [null, ' no hay música ', 3] }).unsupported, ['no hay música', '3']);
});
test('contenido: limpia hashtags y recorta', () => {
  const c = normalizeContent({ hooks: ['a', '', null], hashtags: ['#Taladro', 'corte de lamina', '##x'], script: 5 });
  assert.deepEqual(c.hooks, ['a']); assert.deepEqual(c.hashtags, ['Taladro', 'cortedelamina', 'x']); assert.equal(c.script, '5');
});
