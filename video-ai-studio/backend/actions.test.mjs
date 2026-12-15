import test from 'node:test';
import assert from 'node:assert/strict';
import { CALLOUTS_PROMPT, normalizeCallouts, MUSIC_PROMPT, energyWord, normalizePlan, normalizeContent, normalizeReels, normalizeMusic, MAX_ACTIONS } from './actions.mjs';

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

const cues = Array.from({ length: 40 }, (_, i) => ({ start: i * 3000, end: i * 3000 + 2800, text: 'frase ' + i })); // 120 s
test('reels: ajusta a ~reelSec, descarta índices inválidos y solapes', () => {
  const r = normalizeReels({ reels: [
    { startIndex: 2, endIndex: 3, title: 'corto', reason: 'x' },            // 5,8 s -> se alarga hacia 30 s
    { startIndex: 5, endIndex: 9, title: 'solapa', reason: 'y' },           // solapa con el primero (6000..) tras alargar
    { startIndex: 999, endIndex: 1000, title: 'inventado', reason: 'z' },   // índice inexistente
    { startIndex: 20, endIndex: 39, title: 'largo', reason: 'w' },          // 56 s -> se recorta a <=45 s
    { startIndex: 'a', endIndex: 2 },
  ] }, cues, 3, 30);
  assert.equal(r.length, 2);
  assert.equal(r[0].title, 'corto');
  for (const x of r) { const d = x.endMs - x.startMs; assert.ok(d >= 15000 && d <= 45000, String(d)); }
  assert.ok(r[1].startMs >= r[0].endMs);
  assert.equal(r[1].title, 'largo');
});
test('reels: respeta el máximo pedido y no revienta con basura', () => {
  assert.deepEqual(normalizeReels(null, cues, 3, 30), []);
  const many = { reels: [0, 12, 24, 30].map((i) => ({ startIndex: i, endIndex: i + 9, title: 't' + i, reason: '' })) };
  assert.equal(normalizeReels(many, cues, 2, 30).length, 2);
});

const lib = [{ id: 'a' }, { id: 'b' }, { id: 'c' }];
test('música: solo ids de la biblioteca, uno por reel, sin repetir si alcanzan', () => {
  const p = normalizeMusic({ picks: [
    { reelIndex: 0, trackId: 'a', why: 'x' }, { reelIndex: 1, trackId: 'zzz', why: 'inventada' }, { reelIndex: 1, trackId: 'a', why: 'repite' },
    { reelIndex: 1, trackId: 'b', why: 'ok' }, { reelIndex: 1, trackId: 'c', why: 'dup reel' }, { reelIndex: 9, trackId: 'c', why: 'fuera' } ] }, 2, lib);
  assert.deepEqual(p.map((x) => [x.reelIndex, x.trackId]), [[0, 'a'], [1, 'b']]);
});
test('música: con pocas canciones sí puede repetir; basura no revienta', () => {
  const p = normalizeMusic({ picks: [{ reelIndex: 0, trackId: 'a', why: '' }, { reelIndex: 1, trackId: 'a', why: '' }] }, 2, [{ id: 'a' }]);
  assert.equal(p.length, 2);
  assert.deepEqual(normalizeMusic(undefined, 3, lib), []);
});

test('el prompt de música incluye energía y ritmo medidos de cada canción', () => {
  const p = MUSIC_PROMPT([{ title: 'a', reason: 'b', text: 'c' }], [{ id: 'x1', name: 'Rápida', tags: ['energética'], durationMs: 120000, energy: 0.8, bpm: 128 }, { id: 'x2', name: 'Vieja', tags: [], durationMs: 90000, energy: -1, bpm: 0 }], 'español');
  assert.match(p, /x1 \| Rápida \| energética \| 120 \| energía alta \| 128 bpm/);
  assert.match(p, /x2 \| Vieja \| sin estilos \| 90 \| energía sin medir \| ritmo no medido/);
  assert.equal(energyWord(0.2), 'energía baja'); assert.equal(energyWord(0.5), 'energía media');
});

test('textos animados: solo índices válidos, texto corto, separados y sin inventar tipos', () => {
  const cues = Array.from({ length: 12 }, (_, i) => ({ start: i * 5000, end: i * 5000 + 4000, text: 'frase ' + i }));
  const raw = { callouts: [
    { index: 0, text: 'Muy temprano', kind: 'idea' },          // antes del segundo 2: se descarta
    { index: 2, text: '$94.900', kind: 'dato' },
    { index: 3, text: 'Otro muy cerca', kind: 'idea' },        // a 5 s del anterior: se descarta
    { index: 99, text: 'No existe', kind: 'idea' },
    { index: 5, text: 'una frase demasiado larga para mostrar', kind: 'idea' },
    { index: 6, text: 'Envío gratis', kind: 'raro' },
    { index: 10, text: 'Garantía 10 días', kind: 'seccion' },
  ] };
  const r = normalizeCallouts(raw, cues, 5);
  assert.deepEqual(r.map((c) => [c.text, c.kind]), [['$94.900', 'dato'], ['Envío gratis', 'idea'], ['Garantía 10 días', 'seccion']]);
  assert.ok(r.every((c) => c.endMs - c.startMs >= 1800 && c.endMs - c.startMs <= 3500));
  assert.equal(normalizeCallouts(raw, cues, 2).length, 2);
  assert.match(CALLOUTS_PROMPT(cues, 4, 'español'), /NO inventes cifras/);
});
