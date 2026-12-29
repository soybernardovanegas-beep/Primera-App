'use strict';
/* ===== Convertir texto multilínea en tareas / viñetas / líneas ===== */
Object.assign(I18N.es, { convT: 'Convertir en lista', convAll: 'Todas las líneas', convLine: 'Solo esta línea', convTodo: 'Tareas', convBul: 'Viñetas', convTxt: 'Texto', convRec: 'Las series repetidas no se pueden convertir', convDone: n => `${n} líneas convertidas` });
Object.assign(I18N.en, { convT: 'Convert to list', convAll: 'All lines', convLine: 'This line only', convTodo: 'To-dos', convBul: 'Bullets', convTxt: 'Text', convRec: 'Repeating series cannot be converted', convDone: n => `${n} lines converted` });

const cleanLine = s => s.replace(/^\s*(?:\[[ xX]?\]|[-*•▪◦]|\d+[.)])\s+/, '').trim();
const lineAt = ta => ta.value.slice(0, ta.selectionStart).split('\n').length - 1;

function convertBlock(b, type, scope, li) {
  const bl = blocksOf(ed.key), i = bl.indexOf(b); if (i < 0) return toast(t('convRec'));
  const raw = b.x.split('\n');
  const keep = (a, to) => { const o = newBlock(to, a); o.lb = b.lb; o.pr = b.pr; o.h = b.h; return o; };
  let out = [];
  if (scope === 'line' && raw.length > 1) {
    const before = raw.slice(0, li).join('\n'), after = raw.slice(li + 1).join('\n');
    if (before.trim()) { b.x = before; out.push(b); }
    const mid = keep(cleanLine(raw[li]), type); if (!before.trim()) { mid.d = b.d; mid.tm = b.tm; mid.al = b.al; } out.push(mid);
    if (after.trim()) out.push(keep(after, b.t));
    var focusId = mid.id;
  } else {
    const lines = raw.map(cleanLine).filter(Boolean); if (!lines.length) return;
    lines.forEach((x, k) => { if (k === 0) { b.x = x; b.t = type; out.push(b); } else { const o = keep(x, type); out.push(o); } });
    focusId = b.id;
  }
  if (out[0] !== b && out.indexOf(b) < 0) { /* b se descartó (primera línea vacía) */ }
  bl.splice(i, 1, ...out);
  const n = out.length; renderRows(); focusRow(focusId); save(); if (n > 1) toast(t('convDone')(n));
}

function openConv() {
  const b = curB(); if (!b) return toast(t('pickLine')); if (b.rid) return toast(t('convRec'));
  const ta = $(`[data-id="${b.id}"] textarea`); const li = lineAt(ta); const multi = b.x.split('\n').filter(s => s.trim()).length > 1;
  const btn = (s, ty) => `<button class="opt" data-s="${s}" data-t="${ty}"><i>${ty === 'todo' ? '☑' : ty === 'bullet' ? '◆' : 'A'}</i>${esc(t(ty === 'todo' ? 'convTodo' : ty === 'bullet' ? 'convBul' : 'convTxt'))}</button>`;
  let h = `<div class="note" style="font-size:13px;padding:4px 10px;color:#6b7280">${esc(t('convAll'))}</div>${btn('all', 'todo')}${btn('all', 'bullet')}${btn('all', 'text')}`;
  if (multi) h += `<div class="note" style="font-size:13px;padding:8px 10px 4px;color:#6b7280">${esc(t('convLine'))}</div>${btn('line', 'todo')}${btn('line', 'bullet')}${btn('line', 'text')}`;
  h += `<div class="note" style="font-size:13px;padding:8px 10px 4px;color:#6b7280">${esc(t('more5'))}</div><button class="opt" data-s="ind" data-t="1"><i>→</i>${esc(t('indentB'))}</button><button class="opt" data-s="ind" data-t="-1"><i>←</i>${esc(t('outdentB'))}</button>`;
  if (window.convExtraHTML) h += convExtraHTML(b);
  if (!openPop('conv', h)) return;
  $('#pop').onclick = e => { if (window.convExtra && convExtra(e, b)) return; const o = e.target.closest('.opt'); if (!o || o.dataset.x) return; closePop(); if (o.dataset.s === 'ind') return indentBlock(b, +o.dataset.t); convertBlock(b, o.dataset.t, o.dataset.s, li); };
}
$('#tbConv').onclick = openConv;

// Al pegar varias líneas, ofrecer convertirlas enseguida
$('#paper').addEventListener('paste', e => {
  const ta = e.target; if (ta.tagName !== 'TEXTAREA') return; const row = ta.closest('.row'); if (!row) return;
  setTimeout(() => {
    const b = findB(row.dataset.id); if (!b || b.rid) return; const ls = b.x.split('\n').filter(x => x.trim()); if (ls.length < 2) return; setFocused(b.id);
    const mk = /^\s*(?:\[[ xX]?\]|[-*•▪◦]|\d+[.)])\s+/;
    if (ls.every(x => mk.test(x))) convertBlock(b, ls.some(x => /^\s*\[/.test(x)) ? 'todo' : 'bullet', 'all', 0); else openConv();
  }, 60);
});
