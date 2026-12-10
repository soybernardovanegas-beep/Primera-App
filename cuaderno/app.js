'use strict';
/* ===== utilidades ===== */
const $ = (s, r = document) => r.querySelector(s);
const uid = () => Math.random().toString(36).slice(2, 10);
const pad = n => String(n).padStart(2, '0');
const ymd = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const parse = s => { const [a, b, c] = s.split('-').map(Number); return new Date(a, b - 1, c); };
const addDays = (d, n) => { const x = new Date(d); x.setDate(x.getDate() + n); return x; };
const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const norm = s => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
const todayStr = () => ymd(new Date());

/* ===== textos ===== */
const I18N = {
  es: { today: 'Hoy', week: 'Semana', notes: 'Notas', search: 'Buscar texto', cancel: 'Cancelar', done: 'Listo', settings: 'Ajustes', calendar: 'Calendario',
    text: 'Texto', todo: 'Tarea (to-do)', event: 'Evento', bullet: 'Lista con viñetas', move: 'Mover', copy: 'Copiar', moveTo: 'Mover o copiar a…', font: 'Fuente', size: 'Tamaño del texto',
    weekStart: 'Inicio de semana', mon: 'Lunes', sun: 'Domingo', language: 'Idioma', theme: 'Tema', light: 'Claro', dark: 'Oscuro', backup: 'Copia de seguridad',
    export: 'Exportar copia (.json)', import: 'Importar copia', install: 'Instalar app', clearAll: 'Borrar todos los datos', confirmClear: '¿Borrar TODO el cuaderno? Esto no se puede deshacer.',
    confirmImport: 'Esto reemplazará los datos actuales. ¿Continuar?', imported: 'Copia importada', exported: 'Copia guardada', badFile: 'Archivo no válido', noRes: 'Sin resultados',
    moved: 'Movido al', copied: 'Copiado al', pickLine: 'Toca una línea primero', deleted: 'Línea borrada', placeholder: 'Escribe aquí…', roadmapT: 'Próximamente',
    roadmap: 'Fase 2: alarmas y notificaciones, eventos recurrentes, bloqueo con código.\nFase 3: PDF, importar .ics, vista de mes y por horas, hábitos, etiquetas, prioridades, plantillas, resumen semanal, Pomodoro, adjuntos y voz.\nFase 4: sincronización en la nube y Play Store.',
    prevW: 'Semana anterior', nextW: 'Semana siguiente', dayOf: 'Semana actual', fontSans: 'Sans', fontSerif: 'Serif', fontHand: 'Manuscrita', fontMono: 'Mono', onlyHere: 'Los datos se guardan solo en este dispositivo.' },
  en: { today: 'Today', week: 'Week', notes: 'Notes', search: 'Search for text', cancel: 'Cancel', done: 'Done', settings: 'Settings', calendar: 'Calendar',
    text: 'Text', todo: 'To-do', event: 'Event', bullet: 'Bullet list', move: 'Move', copy: 'Copy', moveTo: 'Move or copy to…', font: 'Font', size: 'Text size',
    weekStart: 'Week start', mon: 'Monday', sun: 'Sunday', language: 'Language', theme: 'Theme', light: 'Light', dark: 'Dark', backup: 'Backup',
    export: 'Export backup (.json)', import: 'Import backup', install: 'Install app', clearAll: 'Delete all data', confirmClear: 'Delete the WHOLE notebook? This cannot be undone.',
    confirmImport: 'This will replace current data. Continue?', imported: 'Backup imported', exported: 'Backup saved', badFile: 'Invalid file', noRes: 'No results',
    moved: 'Moved to', copied: 'Copied to', pickLine: 'Tap a line first', deleted: 'Line deleted', placeholder: 'Write here…', roadmapT: 'Coming soon',
    roadmap: 'Phase 2: alarms & notifications, recurring events, passcode lock.\nPhase 3: PDF, .ics import, month & hourly views, habits, labels, priorities, templates, weekly summary, Pomodoro, attachments & voice.\nPhase 4: cloud sync and Play Store.',
    prevW: 'Previous week', nextW: 'Next week', dayOf: 'Current week', fontSans: 'Sans', fontSerif: 'Serif', fontHand: 'Handwriting', fontMono: 'Mono', onlyHere: 'Data is stored only on this device.' }
};
const FONTS = {
  sans: 'system-ui,-apple-system,"Segoe UI",Roboto,sans-serif',
  serif: 'Georgia,"Times New Roman",serif',
  hand: '"Segoe Print","Bradley Hand","Comic Sans MS","Chalkboard SE",cursive',
  mono: 'ui-monospace,Menlo,Consolas,monospace'
};

/* ===== almacenamiento local ===== */
const KEY = 'cuaderno.v1';
const defaults = () => ({ v: 1, settings: { weekStart: 1, theme: 'light', lang: (navigator.language || 'es').startsWith('en') ? 'en' : 'es', font: 'sans', size: 16 }, days: {}, notes: [] });
let db = (() => {
  try { const r = JSON.parse(localStorage.getItem(KEY)); if (r && r.days) { const d = defaults(); return { ...d, ...r, settings: { ...d.settings, ...(r.settings || {}) } }; } } catch (e) {}
  return defaults();
})();
let saveT;
function save() { clearTimeout(saveT); saveT = setTimeout(flush, 200); }
function flush() { clearTimeout(saveT); try { localStorage.setItem(KEY, JSON.stringify(db)); } catch (e) { toast('⚠ Almacenamiento lleno'); } }
addEventListener('pagehide', flush);
document.addEventListener('visibilitychange', () => { if (document.hidden) flush(); });
const t = k => (I18N[db.settings.lang] || I18N.es)[k] || k;

/* ===== estado ===== */
let view = todayStr();       // cualquier día de la semana visible
let ed = null;               // {key, fid}
const loc = () => db.settings.lang === 'en' ? 'en-US' : 'es-CO';

function weekStartOf(dateStr) {
  const d = parse(dateStr); const diff = (d.getDay() - db.settings.weekStart + 7) % 7; return addDays(d, -diff);
}
function isoWeek(d) {
  const x = new Date(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate())); const day = x.getUTCDay() || 7;
  x.setUTCDate(x.getUTCDate() + 4 - day); const y0 = new Date(Date.UTC(x.getUTCFullYear(), 0, 1));
  return Math.ceil(((x - y0) / 864e5 + 1) / 7);
}
const blocksOf = key => key === 'notes' ? db.notes : db.days[key];
const hasContent = key => (blocksOf(key) || []).some(b => b.x.trim() || b.tm);

/* ===== aplicar ajustes ===== */
function applySettings() {
  const s = db.settings;
  document.body.classList.toggle('dark', s.theme === 'dark');
  document.documentElement.style.setProperty('--font', FONTS[s.font] || FONTS.sans);
  document.documentElement.style.setProperty('--fs', s.size + 'px');
  document.documentElement.lang = s.lang;
  document.querySelector('meta[name=theme-color]').content = s.theme === 'dark' ? '#4a3a29' : '#d9b98a';
  $('#sInput').placeholder = t('search'); $('#sCancel').textContent = t('cancel');
  $('#calCancel').textContent = t('cancel'); $('#calDone').textContent = t('done'); $('#calTitle').textContent = t('calendar');
  $('#setTitle').textContent = t('settings'); $('#todayW').textContent = t('today');
  $('#prevW').setAttribute('aria-label', t('prevW')); $('#nextW').setAttribute('aria-label', t('nextW'));
  $('#btnSettings').setAttribute('aria-label', t('settings')); $('#btnNotes').setAttribute('aria-label', t('notes')); $('#btnSearch').setAttribute('aria-label', t('search'));
}

/* ===== vista semanal ===== */
function previewHTML(key) {
  const bl = (db.days[key] || []).filter(b => b.x.trim() || b.tm);
  return bl.map(b => {
    const cls = ['pv-' + b.t, b.d ? 'done' : '', b.h ? 'hlb' : ''].join(' ');
    const tm = b.t === 'event' && b.tm ? `<span class="tm">${esc(b.tm)}</span>` : '';
    const tick = b.d && b.t !== 'todo' ? '<span class="tickm">✓</span>' : '';
    return `<div class="${cls}">${tm}${esc(b.x)}${tick}</div>`;
  }).join('');
}
function renderWeek() {
  const start = weekStartOf(view); const days = [...Array(7)].map((_, i) => addDays(start, i));
  const mid = days[3];
  $('#hdMonth').textContent = new Intl.DateTimeFormat(loc(), { month: 'short', year: 'numeric' }).format(mid).replace('.', '').replace(/^./, c => c.toUpperCase());
  $('#hdWeek').textContent = `${t('week')} ${isoWeek(days[db.settings.weekStart === 1 ? 0 : 1])}`;
  const wk = new Intl.DateTimeFormat(loc(), { weekday: 'short' });
  const today = todayStr();
  const cell = (d, cls) => {
    const k = ymd(d);
    return `<div class="cell ${cls} ${k === today ? 'today' : ''}" data-k="${k}">
      <div class="card"><div class="lines">${previewHTML(k)}</div></div>
      <button class="tab" data-k="${k}"><small>${esc(wk.format(d).replace('.', ''))}</small><b>${d.getDate()}</b><i>⤢</i></button></div>`;
  };
  const left = [0, 1, 2].map(i => cell(days[i], 'big')).join('');
  const right = cell(days[3], 'big') + cell(days[4], 'big') + cell(days[5], 'small') + cell(days[6], 'small');
  $('#spread').innerHTML = `<div class="col l">${left}</div><div class="spine"></div><div class="col r">${right}</div>`;
}
function setWeek(delta, absolute) {
  const sp = $('#spread');
  const apply = () => { view = absolute || ymd(addDays(parse(view), delta * 7)); renderWeek(); };
  if (!delta) { apply(); return; }
  sp.classList.add(delta > 0 ? 'out-l' : 'out-r');
  setTimeout(() => { apply(); sp.classList.remove('out-l', 'out-r'); }, 140);
}
$('#spread').addEventListener('click', e => {
  const c = e.target.closest('.cell'); if (c) openEditor(c.dataset.k);
});
let tx = 0, ty = 0;
$('#spread').addEventListener('touchstart', e => { tx = e.touches[0].clientX; ty = e.touches[0].clientY; }, { passive: true });
$('#spread').addEventListener('touchend', e => {
  const dx = e.changedTouches[0].clientX - tx, dy = e.changedTouches[0].clientY - ty;
  if (Math.abs(dx) > 70 && Math.abs(dy) < 60) setWeek(dx < 0 ? 1 : -1);
}, { passive: true });
$('#prevW').onclick = () => setWeek(-1);
$('#nextW').onclick = () => setWeek(1);
$('#todayW').onclick = () => { view = todayStr(); renderWeek(); };
addEventListener('keydown', e => {
  if (ed || /INPUT|TEXTAREA/.test(document.activeElement.tagName)) return;
  if (e.key === 'ArrowLeft') setWeek(-1); if (e.key === 'ArrowRight') setWeek(1);
});

/* ===== toast ===== */
let toastT;
function toast(msg) { const el = $('#toast'); el.textContent = msg; el.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => el.hidden = true, 2200); }

/* ===== editor ===== */
const TYPES = ['text', 'todo', 'event', 'bullet'];
function newBlock(type = 'text', x = '') { return { id: uid(), t: type, x, d: false, h: false, tm: '' }; }
function edTitle(key) {
  if (key === 'notes') return `<b>${esc(t('notes'))}</b>`;
  const parts = new Intl.DateTimeFormat(loc(), { weekday: 'long', day: 'numeric', month: 'short' }).formatToParts(parse(key));
  return parts.map(p => p.type === 'day' ? `<b>${p.value}</b>` : esc(p.value.replace('.', ''))).join('');
}
function openEditor(key) {
  if (key === 'notes') { if (!db.notes.length) db.notes.push(newBlock()); }
  else if (!db.days[key] || !db.days[key].length) db.days[key] = [newBlock()];
  ed = { key, fid: null };
  $('#edTitle').innerHTML = edTitle(key);
  renderRows();
  $('#editor').hidden = false; closePop(); fitViewport();
  const rows = blocksOf(key); const last = rows[rows.length - 1];
  if (!hasContent(key)) focusRow(last.id);
}
function closeEditor() {
  if (!ed) return;
  const key = ed.key; const bl = blocksOf(key);
  const clean = bl.filter(b => b.x.trim() || b.tm || b.t !== 'text' && false);
  if (key === 'notes') db.notes = clean; else if (clean.length) db.days[key] = clean; else delete db.days[key];
  flush(); ed = null; $('#editor').hidden = true; closePop(); document.activeElement && document.activeElement.blur();
  renderWeek();
}
$('#edClose').onclick = closeEditor; $('#tbOk').onclick = closeEditor;

function rowHTML(b) {
  return `<div class="row t-${b.t} ${b.d ? 'done' : ''} ${b.h ? 'hl' : ''} ${ed.fid === b.id ? 'focus' : ''}" data-id="${b.id}">
    <button class="mk" tabindex="-1" aria-label="check"></button>
    <input class="tm" type="time" value="${esc(b.tm || '')}">
    <textarea rows="1" spellcheck="true" placeholder="${b.x ? '' : esc(t('placeholder'))}"></textarea>
    <span class="tick">✓</span></div>`;
}
function renderRows() {
  const paper = $('#paper'); paper.innerHTML = blocksOf(ed.key).map(rowHTML).join('');
  blocksOf(ed.key).forEach(b => { const ta = $(`[data-id="${b.id}"] textarea`, paper); ta.value = b.x; grow(ta); });
}
function grow(ta) { ta.style.height = '26px'; ta.style.height = Math.max(26, Math.ceil(ta.scrollHeight / 26) * 26) + 'px'; }
const findB = id => blocksOf(ed.key).find(b => b.id === id);
function focusRow(id, end = true) {
  const ta = $(`[data-id="${id}"] textarea`); if (!ta) return; ta.focus();
  if (end) ta.setSelectionRange(ta.value.length, ta.value.length);
}
function setFocused(id) {
  ed.fid = id; document.querySelectorAll('#paper .row').forEach(r => r.classList.toggle('focus', r.dataset.id === id));
}
const paper = $('#paper');
paper.addEventListener('focusin', e => { const r = e.target.closest('.row'); if (r) setFocused(r.dataset.id); });
paper.addEventListener('input', e => {
  const r = e.target.closest('.row'); if (!r) return; const b = findB(r.dataset.id); if (!b) return;
  if (e.target.tagName === 'TEXTAREA') {
    b.x = e.target.value; grow(e.target); e.target.placeholder = b.x ? '' : t('placeholder');
    // conversión rápida: "[] " / "- " / "* "
    if (b.t === 'text') {
      if (/^(\[\]|\[ \])\s/.test(b.x)) { b.t = 'todo'; b.x = b.x.replace(/^(\[\]|\[ \])\s/, ''); reRow(b, true); }
      else if (/^[-*•]\s/.test(b.x)) { b.t = 'bullet'; b.x = b.x.slice(2); reRow(b, true); }
    }
  } else if (e.target.classList.contains('tm')) b.tm = e.target.value;
  save();
});
function reRow(b, keepFocus) {
  const r = $(`[data-id="${b.id}"]`); const tmp = document.createElement('div'); tmp.innerHTML = rowHTML(b); const n = tmp.firstElementChild;
  r.replaceWith(n); const ta = $('textarea', n); ta.value = b.x; grow(ta); if (keepFocus) focusRow(b.id);
}
paper.addEventListener('keydown', e => {
  const r = e.target.closest('.row'); if (!r || e.target.tagName !== 'TEXTAREA') return; const bl = blocksOf(ed.key); const i = bl.findIndex(b => b.id === r.dataset.id); const b = bl[i];
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault();
    if (!b.x.trim() && b.t !== 'text') { b.t = 'text'; reRow(b, true); save(); return; }  // salir de lista con línea vacía
    const nb = newBlock(b.t === 'event' ? 'text' : b.t); bl.splice(i + 1, 0, nb);
    r.insertAdjacentHTML('afterend', rowHTML(nb)); focusRow(nb.id); save();
  } else if (e.key === 'Backspace' && !b.x && !b.tm && bl.length > 1) {
    e.preventDefault(); bl.splice(i, 1); r.remove(); const prev = bl[Math.max(0, i - 1)]; focusRow(prev.id); save();
  }
});
paper.addEventListener('click', e => {
  const mk = e.target.closest('.mk'); const r = e.target.closest('.row');
  if (mk && r) { const b = findB(r.dataset.id); if (b.t === 'todo') { toggleDone(b); } else focusRow(b.id); }
  else if (e.target === paper) { // toque en zona vacía: ir al final
    const bl = blocksOf(ed.key); const last = bl[bl.length - 1];
    if (last.x.trim() || last.t !== 'text') { const nb = newBlock(); bl.push(nb); paper.insertAdjacentHTML('beforeend', rowHTML(nb)); focusRow(nb.id); } else focusRow(last.id);
  }
});
function toggleDone(b) { b.d = !b.d; const r = $(`[data-id="${b.id}"]`); r.classList.toggle('done', b.d); save(); }
const curB = () => ed.fid ? findB(ed.fid) : null;

/* barra de herramientas (mantiene el foco del teclado) */
document.querySelectorAll('#toolbar button').forEach(btn => btn.addEventListener('mousedown', e => e.preventDefault()));
function closePop() { $('#pop').hidden = true; $('#pop').dataset.k = ''; }
function openPop(kind, html) { const p = $('#pop'); if (!p.hidden && p.dataset.k === kind) { closePop(); return false; } p.innerHTML = html; p.dataset.k = kind; p.hidden = false; return true; }
$('#tbAdd').onclick = () => {
  const icons = { text: 'A', todo: '☑', event: '🕒', bullet: '◆' };
  if (!openPop('add', TYPES.map(k => `<button class="opt" data-t="${k}"><i>${icons[k]}</i>${esc(t(k === 'bullet' ? 'bullet' : k))}</button>`).join(''))) return;
  $('#pop').onclick = e => {
    const o = e.target.closest('.opt'); if (!o) return; const type = o.dataset.t; const cur = curB(); closePop();
    if (cur && !cur.x.trim() && cur.t === 'text') { cur.t = type; reRow(cur, true); }
    else { const bl = blocksOf(ed.key); const i = cur ? bl.indexOf(cur) : bl.length - 1; const nb = newBlock(type); bl.splice(i + 1, 0, nb); $(`[data-id="${(bl[i] || nb).id}"]`)?.insertAdjacentHTML('afterend', rowHTML(nb)); focusRow(nb.id); }
    save();
  };
};
$('#tbFont').onclick = () => {
  const s = db.settings;
  if (!openPop('font', `<div class="chips">${Object.keys(FONTS).map(f => `<button data-f="${f}" class="${s.font === f ? 'on' : ''}" style="font-family:${FONTS[f]}">${esc(t('font' + f[0].toUpperCase() + f.slice(1)))}</button>`).join('')}</div>
    <label>${esc(t('size'))}: <span id="szv">${s.size}</span>px</label><input type="range" id="sz" min="13" max="24" value="${s.size}">`)) return;
  $('#pop').onclick = e => { const b = e.target.closest('[data-f]'); if (b) { s.font = b.dataset.f; applySettings(); save(); document.querySelectorAll('#pop [data-f]').forEach(x => x.classList.toggle('on', x === b)); document.querySelectorAll('#paper textarea').forEach(grow); } };
  $('#sz').oninput = e => { s.size = +e.target.value; $('#szv').textContent = s.size; applySettings(); document.querySelectorAll('#paper textarea').forEach(grow); save(); };
};
$('#tbHl').onclick = () => { const b = curB(); if (!b) return toast(t('pickLine')); b.h = !b.h; $(`[data-id="${b.id}"]`).classList.toggle('hl', b.h); save(); };
$('#tbCheck').onclick = () => { const b = curB(); if (!b) return toast(t('pickLine')); toggleDone(b); };
$('#tbDel').onclick = () => {
  const b = curB(); if (!b) return toast(t('pickLine')); const bl = blocksOf(ed.key); const i = bl.indexOf(b);
  if (bl.length === 1) { b.x = ''; b.tm = ''; b.t = 'text'; b.d = b.h = false; reRow(b, true); } else { bl.splice(i, 1); $(`[data-id="${b.id}"]`).remove(); focusRow(bl[Math.max(0, i - 1)].id); }
  save(); toast(t('deleted'));
};
$('#tbMove').onclick = () => {
  const b = curB(); if (!b) return toast(t('pickLine'));
  const def = ed.key === 'notes' ? todayStr() : ymd(addDays(parse(ed.key), 1));
  if (!openPop('move', `<label>${esc(t('moveTo'))}</label><input type="date" id="mvDate" value="${def}"><div class="two"><button data-a="move">${esc(t('move'))}</button><button class="alt" data-a="copy">${esc(t('copy'))}</button></div>`)) return;
  $('#pop').onclick = e => {
    const a = e.target.dataset.a; if (!a) return; const to = $('#mvDate').value; if (!to) return;
    const copy = { ...b, id: uid(), d: a === 'move' ? b.d : false };
    (db.days[to] ||= []).push(copy);
    if (a === 'move') { const bl = blocksOf(ed.key); const i = bl.indexOf(b); if (bl.length === 1) { b.x = ''; b.tm = ''; reRow(b); } else { bl.splice(i, 1); $(`[data-id="${b.id}"]`).remove(); } }
    save(); closePop(); toast(`${t(a === 'move' ? 'moved' : 'copied')} ${new Intl.DateTimeFormat(loc(), { day: 'numeric', month: 'short' }).format(parse(to))}`);
  };
};
paper.addEventListener('pointerdown', closePop);

/* el editor sigue al teclado virtual */
function fitViewport() {
  const ov = $('#editor'); const vv = window.visualViewport; if (!vv || ov.hidden) return;
  ov.style.top = vv.offsetTop + 'px'; ov.style.height = vv.height + 'px';
}
if (window.visualViewport) { visualViewport.addEventListener('resize', fitViewport); visualViewport.addEventListener('scroll', fitViewport); }

/* ===== calendario ===== */
let calSel = null;
function openCalendar() {
  calSel = view; const today = todayStr(); const ws = db.settings.weekStart;
  $('#calHomeN').textContent = new Date().getDate();
  const base = parse(view); const out = [];
  const wdn = [...Array(7)].map((_, i) => new Intl.DateTimeFormat(loc(), { weekday: 'short' }).format(new Date(2023, 0, 1 + (i + ws) % 7)).replace('.', '').slice(0, 3).toUpperCase());
  for (let m = -12; m <= 24; m++) {
    const first = new Date(base.getFullYear(), base.getMonth() + m, 1); const dim = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();
    const lead = (first.getDay() - ws + 7) % 7;
    let cells = wdn.map(w => `<div class="wd">${w}</div>`).join('') + '<div></div>'.repeat(lead);
    for (let d = 1; d <= dim; d++) {
      const k = ymd(new Date(first.getFullYear(), first.getMonth(), d));
      cells += `<button class="d ${hasContent(k) && db.days[k] ? 'has' : ''} ${k === today ? 'today' : ''} ${k === view ? 'sel' : ''}" data-k="${k}">${d}</button>`;
    }
    const title = new Intl.DateTimeFormat(loc(), { month: 'long', year: 'numeric' }).format(first);
    out.push(`<div class="month" ${m === 0 ? 'id="curMonth"' : ''}><h3>${esc(title.replace(/^./, c => c.toUpperCase()))}</h3><div class="mgrid">${cells}</div></div>`);
  }
  $('#calBody').innerHTML = out.join(''); $('#calendar').hidden = false;
  $('#curMonth').scrollIntoView({ block: 'start' });
}
$('#btnCal').onclick = openCalendar;
$('#calCancel').onclick = () => $('#calendar').hidden = true;
$('#calDone').onclick = () => { $('#calendar').hidden = true; view = calSel || view; renderWeek(); };
$('#calHome').onclick = () => { $('#calendar').hidden = true; view = todayStr(); renderWeek(); };
$('#calBody').addEventListener('click', e => {
  const d = e.target.closest('.d'); if (!d) return; calSel = d.dataset.k;
  document.querySelectorAll('#calBody .sel').forEach(x => x.classList.remove('sel')); d.classList.add('sel');
});

/* ===== búsqueda ===== */
function openSearch() { $('#search').hidden = false; $('#sInput').value = ''; $('#sRes').innerHTML = ''; setTimeout(() => $('#sInput').focus(), 50); }
$('#btnSearch').onclick = openSearch;
$('#sCancel').onclick = () => $('#search').hidden = true;
$('#sInput').addEventListener('input', () => {
  const q = norm($('#sInput').value.trim()); const res = $('#sRes'); if (!q) { res.innerHTML = ''; return; }
  const hits = [];
  Object.keys(db.days).sort().reverse().forEach(k => (db.days[k] || []).forEach(b => { if (norm(b.x).includes(q)) hits.push({ k, b }); }));
  db.notes.forEach(b => { if (norm(b.x).includes(q)) hits.push({ k: 'notes', b }); });
  const fmt = new Intl.DateTimeFormat(loc(), { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  res.innerHTML = hits.length ? hits.slice(0, 200).map(h => {
    const i = norm(h.b.x).indexOf(q); const x = h.b.x;
    return `<button class="hit" data-k="${h.k}"><small>${h.k === 'notes' ? esc(t('notes')) : esc(fmt.format(parse(h.k)))}</small>${esc(x.slice(0, i))}<mark>${esc(x.slice(i, i + q.length))}</mark>${esc(x.slice(i + q.length))}</button>`;
  }).join('') : `<div class="empty">${esc(t('noRes'))}</div>`;
});
$('#sRes').addEventListener('click', e => {
  const h = e.target.closest('.hit'); if (!h) return; $('#search').hidden = true;
  if (h.dataset.k !== 'notes') { view = h.dataset.k; renderWeek(); }
  openEditor(h.dataset.k);
});

/* ===== notas, copia, ajustes ===== */
$('#btnNotes').onclick = () => openEditor('notes');
function exportData() {
  flush(); const blob = new Blob([JSON.stringify(db, null, 1)], { type: 'application/json' }); const a = document.createElement('a');
  a.href = URL.createObjectURL(blob); a.download = `cuaderno-${todayStr()}.json`; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 2000); toast(t('exported'));
}
$('#btnSave').onclick = exportData;
$('#fileIn').addEventListener('change', async e => {
  const f = e.target.files[0]; e.target.value = ''; if (!f) return;
  try {
    const j = JSON.parse(await f.text()); if (!j || typeof j.days !== 'object') throw 0;
    if (!confirm(t('confirmImport'))) return; const d = defaults(); db = { ...d, ...j, settings: { ...d.settings, ...(j.settings || {}) } }; flush(); applySettings(); renderWeek(); renderSettings(); toast(t('imported'));
  } catch (err) { toast(t('badFile')); }
});
let installEv = null;
addEventListener('beforeinstallprompt', e => { e.preventDefault(); installEv = e; if (!$('#settings').hidden) renderSettings(); });
function renderSettings() {
  const s = db.settings; const seg = (name, opts) => `<div class="seg">${opts.map(([v, l]) => `<button data-set="${name}" data-v="${v}" class="${String(s[name]) === String(v) ? 'on' : ''}">${esc(l)}</button>`).join('')}</div>`;
  $('#setBody').innerHTML = `
   <div class="grp">
     <div class="item">${esc(t('weekStart'))}${seg('weekStart', [[1, t('mon')], [0, t('sun')]])}</div>
     <div class="item">${esc(t('language'))}${seg('lang', [['es', 'Español'], ['en', 'English']])}</div>
     <div class="item">${esc(t('theme'))}${seg('theme', [['light', t('light')], ['dark', t('dark')]])}</div>
   </div>
   <div class="grp">
     <button class="item" id="stExport">${esc(t('export'))}<span class="v">⬇</span></button>
     <button class="item" id="stImport">${esc(t('import'))}<span class="v">⬆</span></button>
     ${installEv ? `<button class="item" id="stInstall">${esc(t('install'))}<span class="v">＋</span></button>` : ''}
     <button class="item" id="stClear" style="color:#ff6b6b">${esc(t('clearAll'))}</button>
   </div>
   <div class="hint">${esc(t('onlyHere'))}</div>
   <div class="grp"><div class="road"><b>${esc(t('roadmapT'))}</b><br>${esc(t('roadmap')).replace(/\n/g, '<br>')}</div></div>`;
}
$('#btnSettings').onclick = () => { renderSettings(); $('#settings').hidden = false; };
$('#setBack').onclick = () => { $('#settings').hidden = true; renderWeek(); };
$('#setBody').addEventListener('click', async e => {
  const b = e.target.closest('[data-set]');
  if (b) { const k = b.dataset.set; db.settings[k] = k === 'weekStart' ? +b.dataset.v : b.dataset.v; flush(); applySettings(); renderSettings(); return; }
  const id = e.target.closest('.item')?.id;
  if (id === 'stExport') exportData();
  if (id === 'stImport') $('#fileIn').click();
  if (id === 'stInstall' && installEv) { installEv.prompt(); await installEv.userChoice; installEv = null; renderSettings(); }
  if (id === 'stClear' && confirm(t('confirmClear'))) { db = defaults(); flush(); applySettings(); renderSettings(); renderWeek(); }
});

/* ===== inicio ===== */
applySettings(); renderWeek();
if ('serviceWorker' in navigator && location.protocol.startsWith('http')) navigator.serviceWorker.register('sw.js').catch(() => {});
setInterval(() => { if (ed === null) renderWeek(); }, 60 * 60 * 1000);
