'use strict';
/* ===== Fase 5: hoy, posponer, alarmas insistentes, compartir, subtareas, etiquetas, copias y revisión semanal ===== */
Object.assign(I18N.es, {
  today5: 'Hoy', tdOver: 'Atrasado', tdToday: 'Hoy', tdAlarms: 'Próximas alarmas', tdEmpty: 'Nada pendiente 🎉', tdNoToday: 'Nada para hoy',
  q1: '+1 día', q2: '+2 días', q7: '+1 semana', pushed: 'Pasada al', shareDay: 'Compartir este día', share5: 'Compartir', shWho: '¿Qué quieres compartir?', shTomorrow: 'Mañana', shWeek: 'Esta semana', shNext: 'Semana que viene', shWa: 'WhatsApp', shOther: 'Compartir…', shCopy: 'Copiar texto',
  labelsT: 'Etiquetas', lbPend: 'pendientes', lbNone: 'Sin etiqueta', lbEmpty: 'No hay etiquetas todavía (créalas en Ajustes → Etiquetas)',
  review: 'Revisión semanal', rvDoneW: 'hechas', rvPick: 'Pendientes de esta semana', rvCarry: 'Pasar lo marcado a la próxima semana', rvNone: 'No quedan pendientes. ¡Buena semana! 🎉', rvMoved: n => `${n} pasadas a la próxima semana`, rvAsk: 'Es domingo por la noche. ¿Hacemos la revisión semanal?', rvOpen: 'Abrir', rvLater: 'Después', rvMark: 'Marcar revisión como hecha',
  backups: 'Copias automáticas', bkInfo: 'La app guarda una copia en este dispositivo cada día (se conservan 14). Restaurar no borra la copia actual: antes se guarda una de seguridad.', bkRestore: 'Restaurar', bkConfirm: 'Se reemplazarán tus datos actuales por esta copia. ¿Continuar?', bkNone: 'Todavía no hay copias.', bkOk: 'Copia restaurada', bkStale: n => `Hace ${n} días que no sincronizas con la nube`, bkExportAsk: 'Hace más de una semana que no guardas una copia 💾', bkDl: 'Descargar copia ahora', bkItems: n => `${n} días con notas`,
  insist: 'Alarmas insistentes', insistOff: 'No', insistOn: 'Repetir 3 veces', insistHint: 'Si no la atiendes, la alarma vuelve a sonar a los 5, 10 y 15 minutos.', sunRev: 'Aviso de revisión (domingo)',
  autoRem: 'Recordatorio al escribir una hora', arAt: 'A la hora', ar10: '10 min antes', arOff: 'No', autoSet: 'Hora y recordatorio activados',
  snooze10: 'Posponer 10 min', alDone: 'Hecho ✓', alClose: 'Cerrar', indentB: 'Sangrar (subtarea) →', outdentB: '← Quitar sangría', more5: 'Más'
});
Object.assign(I18N.en, {
  today5: 'Today', tdOver: 'Overdue', tdToday: 'Today', tdAlarms: 'Upcoming alarms', tdEmpty: 'All clear 🎉', tdNoToday: 'Nothing for today',
  q1: '+1 day', q2: '+2 days', q7: '+1 week', pushed: 'Moved to', shareDay: 'Share this day', share5: 'Share', shWho: 'What do you want to share?', shTomorrow: 'Tomorrow', shWeek: 'This week', shNext: 'Next week', shWa: 'WhatsApp', shOther: 'Share…', shCopy: 'Copy text',
  labelsT: 'Labels', lbPend: 'pending', lbNone: 'No label', lbEmpty: 'No labels yet (create them in Settings → Labels)',
  review: 'Weekly review', rvDoneW: 'done', rvPick: 'Pending this week', rvCarry: 'Move checked to next week', rvNone: 'Nothing pending. Have a great week! 🎉', rvMoved: n => `${n} moved to next week`, rvAsk: "It's Sunday night. Shall we do the weekly review?", rvOpen: 'Open', rvLater: 'Later', rvMark: 'Mark review as done',
  backups: 'Automatic backups', bkInfo: 'The app saves a copy on this device every day (14 are kept). Restoring first saves a safety copy of your current data.', bkRestore: 'Restore', bkConfirm: 'Your current data will be replaced by this copy. Continue?', bkNone: 'No backups yet.', bkOk: 'Backup restored', bkStale: n => `You have not synced with the cloud for ${n} days`, bkExportAsk: 'It has been over a week since your last backup 💾', bkDl: 'Download a copy now', bkItems: n => `${n} days with notes`,
  insist: 'Insistent alarms', insistOff: 'No', insistOn: 'Repeat 3 times', insistHint: 'If you ignore it, the alarm rings again after 5, 10 and 15 minutes.', sunRev: 'Review reminder (Sunday)',
  autoRem: 'Reminder when typing a time', arAt: 'At the time', ar10: '10 min before', arOff: 'Off', autoSet: 'Time and reminder set',
  snooze10: 'Snooze 10 min', alDone: 'Done ✓', alClose: 'Close', indentB: 'Indent (subtask) →', outdentB: '← Outdent', more5: 'More'
});

const tomorrowStr = () => ymd(addDays(new Date(), 1));
const dayName = (k, o = { weekday: 'short', day: 'numeric', month: 'short' }) => cap(fmtD(k, o).replace(/\./g, ''));

/* ---------- texto para compartir ---------- */
function markLine(b) {
  const pre = b.t === 'todo' ? (b.d ? '☑ ' : '☐ ') : b.t === 'bullet' ? '◆ ' : b.t === 'event' ? '🕒 ' : '';
  return '   '.repeat(b.ind || 0) + pre + (b.tm ? b.tm + ' ' : '') + b.x.replace(/\n+/g, ' ');
}
function dayText(key) { const lines = allItems(key).map(markLine); return `📒 ${dayName(key, { weekday: 'long', day: 'numeric', month: 'long' })}\n` + (lines.join('\n') || '—'); }
const rangeText = keys => keys.map(dayText).join('\n\n');
async function sendText(text, via) {
  const SH = window.Capacitor && Capacitor.Plugins && Capacitor.Plugins.Share;
  if (via === 'copy') return navigator.clipboard && navigator.clipboard.writeText(text).then(() => toast(t('copied')));
  if (SH) return SH.share({ text }).catch(() => {});
  if (via === 'wa') return window.open('https://wa.me/?text=' + encodeURIComponent(text), '_blank');
  if (navigator.share) return navigator.share({ text }).catch(() => {});
  navigator.clipboard && navigator.clipboard.writeText(text).then(() => toast(t('copied')));
}
function shareModal(text) {
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard menu"><h3>${esc(t('share5'))}</h3><pre style="white-space:pre-wrap;max-height:30vh;overflow:auto;font:14px var(--font);background:var(--bar);border-radius:10px;padding:10px">${esc(text)}</pre>
   <button class="mi" data-v="wa"><span>💬</span>${esc(t('shWa'))}</button><button class="mi" data-v="share"><span>⤴</span>${esc(t('shOther'))}</button><button class="mi" data-v="copy"><span>📋</span>${esc(t('shCopy'))}</button></div>`;
  m.onclick = e => { if (e.target === m) m.hidden = true; const b = e.target.closest('[data-v]'); if (!b) return; m.hidden = true; sendText(text, b.dataset.v); };
}
function pickShare() {
  const m = $('#modal'); m.hidden = false; const wk = weekDays(todayStr()), nx = weekDays(ymd(addDays(new Date(), 7)));
  m.innerHTML = `<div class="mcard menu"><h3>${esc(t('shWho'))}</h3><button class="mi" data-r="t"><span>📅</span>${esc(t('tdToday'))}</button><button class="mi" data-r="m"><span>➡️</span>${esc(t('shTomorrow'))}</button><button class="mi" data-r="w"><span>🗓</span>${esc(t('shWeek'))}</button><button class="mi" data-r="n"><span>⏭</span>${esc(t('shNext'))}</button></div>`;
  m.onclick = e => { if (e.target === m) m.hidden = true; const b = e.target.closest('[data-r]'); if (!b) return; const keys = { t: [todayStr()], m: [tomorrowStr()], w: wk, n: nx }[b.dataset.r]; shareModal(rangeText(keys)); };
}

/* ---------- filas reutilizables (Hoy, etiquetas) ---------- */
function findReal(k, id) { return (db.days[k] || []).find(x => x.id === id); }
function toggleItem(k, id) {
  if (id.startsWith('r:')) { const rc = db.rec.find(r => r.id === id.slice(2)); if (rc) { (rc.done ||= {})[k] = !rc.done[k]; flush(); } return; }
  const b = findReal(k, id); if (b) { b.d = !b.d; flush(); }
}
function itemRow(k, b, extra = '') {
  const lb = labelOf(b.lb); const isTodo = b.t === 'todo';
  return `<div class="pit ${b.d ? 'dn' : ''}" style="${lb ? `border-left-color:${lb.c}` : ''}">${isTodo ? `<button class="pck ${b.d ? 'on' : ''}" data-tg="${esc(b.id)}" data-k="${k}"></button>` : '<span style="width:24px;text-align:center;flex:none;color:var(--mute)">' + (b.t === 'bullet' ? '◆' : b.t === 'event' ? '🕒' : '·') + '</span>'}
    <span class="ptx" data-open="${k}">${b.pr ? `<b class="pri p${b.pr}">${PRI[b.pr]}</b> ` : ''}${b.tm ? `<b>${esc(b.tm)}</b> ` : ''}${esc(b.x)}${extra ? `<small>${extra}</small>` : ''}</span></div>`;
}
$('#pgBody').addEventListener('click', e => { const g = e.target.closest('[data-tg]'); if (!g) return; toggleItem(g.dataset.k, g.dataset.tg); rerenderPage(); });

/* ---------- vista HOY ---------- */
function pageToday() { openPage(t('today5'), renderToday, `<button class="txt" id="tdShare">⤴</button>`); }
function renderToday(body) {
  const today = todayStr(), now = new Date(); const over = [];
  Object.keys(db.days).sort().forEach(k => { if (k < today) db.days[k].forEach(b => { if (b.t === 'todo' && !b.d && b.x.trim()) over.push({ k, b }); }); });
  const tod = allItems(today).map((b, i) => ({ b, i })).sort((a, c) => (a.b.tm ? 0 : 1) - (c.b.tm ? 0 : 1) || (a.b.tm || '').localeCompare(c.b.tm || '') || a.i - c.i).map(x => x.b);
  const up = []; for (let o = 0; o <= 3; o++) { const key = ymd(addDays(now, o)); alarmList(key).forEach(a => { const [h, m] = a.tm.split(':').map(Number); const ev = parse(key); ev.setHours(h, m, 0, 0); if (ev.getTime() - a.al * 60000 > now.getTime()) up.push({ key, a, at: ev.getTime() - a.al * 60000 }); }); }
  up.sort((x, y) => x.at - y.at);
  const sec = (title, html) => html ? `<div class="hsec">${esc(title)}</div><div class="plist">${html}</div>` : '';
  body.innerHTML = `<div class="sring"><div style="font-size:34px">📅</div><div><b>${esc(dayName(today, { weekday: 'long', day: 'numeric', month: 'long' }))}</b><br><small>${tod.filter(b => b.t === 'todo' && b.d).length}/${tod.filter(b => b.t === 'todo').length} ${esc(t('tasks'))} · ${over.length} ${esc(t('tdOver').toLowerCase())}</small></div></div>`
    + sec(t('tdOver'), over.map(({ k, b }) => itemRow(k, b, esc(dayName(k)) + ' · ⚠')).join(''))
    + sec(t('tdToday'), tod.map(b => itemRow(today, b)).join('')) + (tod.length ? '' : `<div class="empty2">${esc(t('tdNoToday'))}</div>`)
    + sec(t('tdAlarms'), up.slice(0, 6).map(({ key, a }) => `<div class="pit"><span style="flex:none">🔔</span><span class="ptx" data-open="${key}"><b>${esc(a.tm)}</b> ${esc(a.x)}<small>${esc(dayName(key))}</small></span></div>`).join(''))
    + (!over.length && !tod.length ? `<div class="empty2">${esc(t('tdEmpty'))}</div>` : '');
}
$('#pgAct').addEventListener('click', e => { if (e.target.id === 'tdShare') shareModal(dayText(todayStr())); });

/* ---------- posponer: pasar a mañana / +1 semana ---------- */
const kidsOfIn = (bl, b) => { const i = bl.indexOf(b), out = []; for (let j = i + 1; j < bl.length && (bl[j].ind || 0) > (b.ind || 0); j++) out.push(bl[j]); return out; };
function addToDay(to, item) { const tg = (db.days[to] ||= []); const i = tg.findIndex(b => b.rt); if (i < 0) tg.push(item); else tg.splice(i, 0, item); }
function moveBlock(b, to, copy) {
  const bl = blocksOf(ed.key), grp = [b, ...kidsOfIn(bl, b)];
  grp.forEach(x => addToDay(to, { ...x, id: uid(), d: copy ? false : x.d }));
  if (!copy) { grp.forEach(x => bl.splice(bl.indexOf(x), 1)); if (!bl.length) bl.push(newBlock()); renderRows(); }
  save(); closePop(); toast(`${t(copy ? 'copied' : 'pushed')} ${dayName(to, { day: 'numeric', month: 'short' })}`);
}
$('#tbMove').onclick = () => {
  const b = curB(); if (!b) return toast(t('pickLine')); if (b.rid) return toast('🔁 ' + t('series'));
  const today = todayStr(); const base = ed.key === 'notes' || ed.key < today ? today : ed.key; const def = ymd(addDays(parse(base), 1));
  if (!openPop('move', `<div class="chips">${[1, 2, 7].map(n => `<button data-q="${n}">${esc(t('q' + n))}</button>`).join('')}</div><label>${esc(t('moveTo'))}</label><input type="date" id="mvDate" value="${def}"><div class="two"><button data-a="move">${esc(t('move'))}</button><button class="alt" data-a="copy">${esc(t('copy'))}</button></div><button class="opt" data-a="share"><i>⤴</i>${esc(t('shareDay'))}</button>`)) return;
  $('#pop').onclick = e => {
    const q = e.target.dataset.q; if (q) return moveBlock(b, ymd(addDays(parse(base), +q)), false);
    const a = e.target.closest('[data-a]') && e.target.closest('[data-a]').dataset.a; if (!a) return;
    if (a === 'share') { closePop(); return shareModal(dayText(ed.key === 'notes' ? today : ed.key)); }
    const to = $('#mvDate').value; if (to) moveBlock(b, to, a === 'copy');
  };
};
// botones de posponer en la lista de Pendientes
{
  const _rp = renderPending;
  renderPending = function (body) {
    _rp(body);
    body.querySelectorAll('.pit').forEach(p => { const d = p.querySelector('[data-done]'); if (!d) return; p.insertAdjacentHTML('beforeend', `<span class="pbtns"><button data-ps="1" data-id="${d.dataset.done}" data-k="${d.dataset.k}">${esc(t('shTomorrow'))}</button><button data-ps="7" data-id="${d.dataset.done}" data-k="${d.dataset.k}">+7</button></span>`); });
  };
  $('#pgBody').addEventListener('click', e => {
    const p = e.target.closest('[data-ps]'); if (!p) return; const k = p.dataset.k, b = findReal(k, p.dataset.id); if (!b) return;
    const to = ymd(addDays(new Date(), +p.dataset.ps)); db.days[k].splice(db.days[k].indexOf(b), 1); if (!db.days[k].length) delete db.days[k]; (db.days[to] ||= []).push(b); flush(); toast(`${t('pushed')} ${dayName(to, { day: 'numeric', month: 'short' })}`); rerenderPage();
  });
}

/* ---------- subtareas con progreso ---------- */
function kidsOf(b) { return ed ? kidsOfIn(blocksOf(ed.key), b) : []; }
window.subProg = function (b) { if (!ed || b.rid) return ''; const ks = kidsOf(b).filter(k => k.t === 'todo'); return ks.length ? `<b class="sprog">${ks.filter(k => k.d).length}/${ks.length}</b>` : ''; };
function refreshProg() {
  if (!ed) return;
  blocksOf(ed.key).forEach(b => { const r = $(`[data-id="${b.id}"]`); if (!r) return; const bd = $('.bd', r), s = $('.sprog', bd), h = subProg(b); if (!h) { s && s.remove(); return; } if (s) s.outerHTML = h; else bd.insertAdjacentHTML('afterbegin', h); });
}
function indentBlock(b, delta) {
  if (!b || b.rid || !ed) return; const bl = blocksOf(ed.key), i = bl.indexOf(b); const maxI = i > 0 ? Math.min(2, (bl[i - 1].ind || 0) + 1) : 0;
  const n = Math.max(0, Math.min(maxI, (b.ind || 0) + delta)); if (n === (b.ind || 0)) return; const d = n - (b.ind || 0);
  [b, ...kidsOfIn(bl, b)].forEach(x => { x.ind = Math.max(0, Math.min(2, (x.ind || 0) + d)); }); renderRows(); focusRow(b.id); save();
}
paper.addEventListener('keydown', e => { if (e.key !== 'Tab' || e.target.tagName !== 'TEXTAREA') return; const r = e.target.closest('.row'); if (!r) return; e.preventDefault(); indentBlock(findB(r.dataset.id), e.shiftKey ? -1 : 1); });
{
  const _td = toggleDone;
  toggleDone = function (b) {
    _td(b);
    if (ed && !b.rid) {
      const bl = blocksOf(ed.key), i = bl.indexOf(b);
      kidsOf(b).filter(k => k.t === 'todo').forEach(k => { k.d = b.d; const r = $(`[data-id="${k.id}"]`); r && r.classList.toggle('done', k.d); });
      for (let j = i - 1; j >= 0; j--) if ((bl[j].ind || 0) < (b.ind || 0)) { const p = bl[j]; if (p.t === 'todo') { const ks = kidsOf(p).filter(k => k.t === 'todo'); p.d = ks.every(k => k.d); const r = $(`[data-id="${p.id}"]`); r && r.classList.toggle('done', p.d); } break; }
      refreshProg(); save();
    }
  };
}

/* ---------- etiquetas: panorama y pendientes por etiqueta ---------- */
let lbOpen = null;
function pageLabels() { openPage(t('labelsT'), renderLabelsPage); }
function renderLabelsPage(body) {
  const rows = [...db.labels.map(l => ({ id: l.id, n: l.n, c: l.c })), { id: '', n: t('lbNone'), c: '#9aa0aa' }];
  const all = []; Object.keys(db.days).sort().forEach(k => db.days[k].forEach(b => { if (b.x.trim() && b.t !== 'text') all.push({ k, b }); }));
  if (!db.labels.length) { body.innerHTML = `<div class="empty2">${esc(t('lbEmpty'))}</div>`; return; }
  body.innerHTML = rows.map(l => {
    const its = all.filter(({ b }) => (b.lb || '') === l.id), pend = its.filter(({ b }) => b.t === 'todo' && !b.d).length; if (!l.id && !its.length) return '';
    const open = lbOpen === l.id; const list = open ? `<div class="plist" style="margin:-2px 0 10px">${its.filter(({ b }) => b.t !== 'todo' || !b.d).sort((x, y) => y.k.localeCompare(x.k)).slice(0, 60).map(({ k, b }) => itemRow(k, b, esc(dayName(k)))).join('') || `<div class="empty2">—</div>`}</div>` : '';
    return `<button class="lbrow" data-lbo="${esc(l.id)}"><span class="ldot" style="background:${l.c}"></span>${esc(l.n)}<span class="grow"></span><b>${pend}</b> <small>${esc(t('lbPend'))}</small> ${open ? '▾' : '›'}</button>${list}`;
  }).join('');
}
$('#pgBody').addEventListener('click', e => { const b = e.target.closest('[data-lbo]'); if (!b) return; lbOpen = lbOpen === b.dataset.lbo ? null : b.dataset.lbo; rerenderPage(); });

/* ---------- revisión semanal ---------- */
let rvSel = null;
function pageReview() { rvSel = null; openPage(t('review'), renderReview); }
function renderReview(body) {
  const days = weekDays(todayStr()); const stats = days.map(k => allItems(k).filter(b => b.t === 'todo')); const N = stats.reduce((a, s) => a + s.length, 0), D = stats.reduce((a, s) => a + s.filter(b => b.d).length, 0); const pct = N ? Math.round(D / N * 100) : 0;
  const pm = db.pomo.filter(p => days.includes(p.d)); const pmin = pm.reduce((a, p) => a + p.m, 0);
  const pend = []; days.forEach(k => (db.days[k] || []).forEach(b => { if (b.t === 'todo' && !b.d && b.x.trim() && !b.rt && !b.pl && !b.rid) pend.push({ k, b }); }));
  if (!rvSel) rvSel = new Set(pend.map(p => p.b.id));
  body.innerHTML = `<div class="sring"><div class="ring" style="--p:${pct}"><b>${pct}%</b></div><div><b>${D}/${N}</b> ${esc(t('tasks'))} ${esc(t('rvDoneW'))}<br><small>⏱ ${pm.length} ${esc(t('sessions'))} · ${pmin} min</small></div></div>
   <div class="hsec">${esc(t('rvPick'))} (${pend.length})</div>
   ${pend.length ? pend.map(({ k, b }) => `<label class="chk"><input type="checkbox" data-rv="${esc(b.id)}" ${rvSel.has(b.id) ? 'checked' : ''}><span>${esc(b.x)} <small style="color:var(--mute)">${esc(dayName(k))}</small></span></label>`).join('') + `<button class="rvbtn" id="rvGo">${esc(t('rvCarry'))}</button>` : `<div class="empty2">${esc(t('rvNone'))}</div>`}
   <button class="rvbtn alt" id="rvMark">${esc(t('rvMark'))}</button>`;
}
$('#pgBody').addEventListener('click', e => {
  const c = e.target.closest('[data-rv]'); if (c) { c.checked ? rvSel.add(c.dataset.rv) : rvSel.delete(c.dataset.rv); return; }
  if (e.target.id === 'rvMark') { db.settings.lastReview = ymd(weekStartOf(todayStr())); flush(); toast('✓'); closePage(); }
  if (e.target.id === 'rvGo') {
    const target = weekDays(ymd(addDays(new Date(), 7)))[0]; let n = 0;
    weekDays(todayStr()).forEach(k => { const bl = db.days[k] || []; const keep = []; bl.forEach(b => { if (b.t === 'todo' && !b.d && !b.rt && !b.pl && !b.rid && rvSel.has(b.id)) { (db.days[target] ||= []).push(b); n++; } else keep.push(b); }); if (keep.length) db.days[k] = keep; else delete db.days[k]; });
    db.settings.lastReview = ymd(weekStartOf(todayStr())); flush(); toast('↪ ' + t('rvMoved')(n), 3500); closePage();
  }
});
function maybeReviewPrompt() {
  const now = new Date(); if (db.settings.revPrompt === false || now.getDay() !== 0 || now.getHours() < 18) return; const wk = ymd(weekStartOf(todayStr()));
  if (db.settings.lastReview === wk || db.settings.revAsked === todayStr() || !$('#modal').hidden || ed) return; db.settings.revAsked = todayStr(); flush();
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard"><h3>${esc(t('review'))}</h3><p>${esc(t('rvAsk'))}</p><div class="two"><button class="alt" data-a="x">${esc(t('rvLater'))}</button><button data-a="go">${esc(t('rvOpen'))}</button></div></div>`;
  m.onclick = e => { const a = e.target.dataset.a; if (e.target === m || a === 'x') m.hidden = true; if (a === 'go') { m.hidden = true; pageReview(); } };
}

/* ---------- copias automáticas ---------- */
const bkOpen = () => new Promise((res, rej) => { const r = indexedDB.open('cuaderno-backups', 1); r.onupgradeneeded = () => r.result.createObjectStore('s'); r.onsuccess = () => res(r.result); r.onerror = () => rej(r.error); });
const bkOp = async (mode, fn) => { const d = await bkOpen(); return new Promise((res, rej) => { const tx = d.transaction('s', mode), r = fn(tx.objectStore('s')); tx.oncomplete = () => res(r && r.result); tx.onerror = () => rej(tx.error); }); };
async function bkList() { const d = await bkOpen(); return new Promise(res => { const out = []; const c = d.transaction('s').objectStore('s').openCursor(); c.onsuccess = () => { const cur = c.result; if (cur) { out.push({ k: cur.key, v: cur.value }); cur.continue(); } else res(out.sort((a, b) => b.k.localeCompare(a.k))); }; c.onerror = () => res(out); }); }
async function dailyBackup(force) {
  try {
    if (isEmpty()) return; const k = todayStr(); const have = await bkOp('readonly', s => s.get(k)); if (have && !force) return;
    await bkOp('readwrite', s => s.put(JSON.stringify(snapshot()), force ? k + '~' + Date.now() : k));
    const all = await bkList(); for (const x of all.slice(14)) await bkOp('readwrite', s => s.delete(x.k));
  } catch (e) { console.warn('backup', e); }
}
function pageBackups() { openPage(t('backups'), renderBackups); }
async function renderBackups(body) {
  body.innerHTML = `<p class="note" style="margin:0 2px 10px">${esc(t('bkInfo'))}</p><button class="rvbtn alt" id="bkDl">${esc(t('bkDl'))}</button><div id="bkList"></div>`;
  const list = await bkList(); $('#bkList', body).innerHTML = list.length ? list.map(({ k, v }) => { let n = 0; try { n = Object.keys(JSON.parse(v).days || {}).length; } catch (e) {} return `<div class="pit"><span class="ptx"><b>${esc(k.replace('~', ' ⟲ ').slice(0, 10))}${k.includes('~') ? ' ⟲' : ''}</b><small>${esc(t('bkItems')(n))}</small></span><span class="pbtns"><button data-bk="${esc(k)}">${esc(t('bkRestore'))}</button></span></div>`; }).join('') : `<div class="empty2">${esc(t('bkNone'))}</div>`;
}
$('#pgBody').addEventListener('click', async e => {
  if (e.target.id === 'bkDl') return exportData();
  const b = e.target.closest('[data-bk]'); if (!b) return; if (!confirm(t('bkConfirm'))) return;
  const v = await bkOp('readonly', s => s.get(b.dataset.bk)); if (!v) return; await dailyBackup(true); applySnapshot(JSON.parse(v)); flush(); toast('✓ ' + t('bkOk')); renderBackups($('#pgBody'));
});
{
  const _ex = exportData; exportData = async function () { const r = await _ex.apply(this, arguments); db.settings.lastExport = Date.now(); flush(); return r; };
}
function backupReminders() {
  const today = todayStr(); if (db.settings.lastBkWarn === today) return; let msg = '';
  if (typeof AUTH !== 'undefined' && AUTH) { if (META.lastSync) { const d = Math.floor((Date.now() - META.lastSync) / 864e5); if (d >= 3) msg = t('bkStale')(d); } }
  else { if (!db.settings.lastExport) db.settings.lastExport = Date.now(); else if (Date.now() - db.settings.lastExport > 7 * 864e5 && Object.keys(db.days).length > 3) msg = t('bkExportAsk'); }
  if (msg) { db.settings.lastBkWarn = today; flush(); toast(msg, 6000); }
}

/* ---------- alarmas: posponer 10 min, hecho, insistentes ---------- */
const SNZ = 'cuaderno.snooze';
const getSnz = () => { try { return JSON.parse(localStorage.getItem(SNZ)) || []; } catch (e) { return []; } };
const setSnz = l => localStorage.setItem(SNZ, JSON.stringify(l));
const baseTag = tag => String(tag).split('#')[0];
function tagBlock(tag) { const [id, key] = baseTag(tag).split('|'); if (id.startsWith('r:')) { const rc = db.rec.find(r => r.id === id.slice(2)); return rc ? { rec: rc, key } : null; } const b = findReal(key, id); return b ? { b, key } : null; }
function tagDone(tag) { const x = tagBlock(tag); return !x || (x.rec ? !!(x.rec.done && x.rec.done[x.key]) : x.b.d); }
function markDoneByTag(tag) { const x = tagBlock(tag); if (!x) return; if (x.rec) (x.rec.done ||= {})[x.key] = true; else x.b.d = true; flush(); renderWeek(); }
function cancelRepeats(tag) { setSnz(getSnz().filter(s => baseTag(s.tag) !== baseTag(tag))); window.nativeCancelRepeats && nativeCancelRepeats(tag); }
function addSnooze(tag, x, tm, minutes, rep) {
  if (window.nativeSnooze) return nativeSnooze(tag, x, tm, minutes);
  const l = getSnz(); l.push({ tag: tag + (rep ? '#r' + minutes : '#s'), x, tm, at: Date.now() + minutes * 60000, rep: !!rep }); setSnz(l);
}
function sysNotify(title, body, tag) {
  if (!('Notification' in window) || Notification.permission !== 'granted') return; const opts = { body, tag, icon: 'icons/icon-192.png', badge: 'icons/icon-192.png', vibrate: [200, 100, 200] };
  const fb = () => { try { new Notification(title, opts); } catch (e) {} };
  if (navigator.serviceWorker) navigator.serviceWorker.getRegistration().then(r => r ? r.showNotification(title, opts) : fb()).catch(fb); else fb();
}
function alarmCard(title, body, tag, isRepeat) {
  if (tagDone(tag)) return cancelRepeats(tag);
  let c = $('#alarmCard'); if (c) c.remove(); c = document.createElement('div'); c.id = 'alarmCard';
  c.innerHTML = `<b>🔔 ${esc(title)}</b><small>${esc(body || '')}</small><div class="acts"><button data-a="snz">${esc(t('snooze10'))}</button><button data-a="done" class="pri">${esc(t('alDone'))}</button><button data-a="x">${esc(t('alClose'))}</button></div>`;
  document.body.appendChild(c); beep(); navigator.vibrate && navigator.vibrate([300, 150, 300, 150, 300]); sysNotify(title, body, tag);
  c.onclick = e => {
    const a = e.target.dataset.a; if (!a) return;
    if (a === 'snz') { cancelRepeats(tag); addSnooze(baseTag(tag), title, body, 10, false); toast('⏰ ' + t('snooze10')); }
    if (a === 'done') { cancelRepeats(tag); markDoneByTag(tag); }
    if (a === 'x') cancelRepeats(tag);
    c.remove();
  };
  if (!isRepeat && db.settings.insist && !window.nativeSnooze) [5, 10, 15].forEach(m => addSnooze(baseTag(tag), title, body, m, true));
}
window.showAlarmCard = alarmCard;
{
  const _n = notify;
  notify = function (title, body, tag) { if (tag && String(tag).includes('|')) return alarmCard(title, body, tag, false); return _n.apply(this, arguments); };
}
setInterval(() => {
  const l = getSnz(); if (!l.length) return; const now = Date.now(); const due = l.filter(s => s.at <= now); if (!due.length) return;
  setSnz(l.filter(s => s.at > now)); due.forEach(s => alarmCard(s.x, s.tm, s.tag, s.rep));
}, 10000);

/* ---------- menú ⋯ y ajustes ---------- */
$('#btnMore').onclick = () => {
  const items = [['wakeNow', '☀️', t('rtLogWake')], ['bedNow', '🌙', t('rtLogBed')], ['today', '📅', t('today5')], ['routine', '☀️', t('rtTitle')], ['sleep', '🌙', t('slTitle')], ['pending', '☑', t('pending')], ['review', '🧭', t('review')], ['labels', '🏷', t('labelsT')], ['habits', '🔥', t('habits')], ['summary', '📊', t('summary')], ['share', '⤴', t('share5')], ['pomo', '⏱', t('pomodoro')], ['pdf', '📄', t('pdf')], ['ics', '📥', t('icsImp')], ['backups', '🗄', t('backups')]];
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard menu"><h3>${esc(t('more'))}</h3>${items.map(([k, i, l]) => `<button class="mi" data-m="${k}"><span>${i}</span>${esc(l)}</button>`).join('')}</div>`;
  m.onclick = e => { const b = e.target.closest('[data-m]'); if (e.target === m) m.hidden = true; if (!b) return; m.hidden = true; ({ wakeNow: () => wakeDialog(), bedNow: () => bedPrompt(true), today: pageToday, routine: () => pageRoutine(), sleep: () => pageSleep(), pending: pagePending, review: pageReview, labels: pageLabels, habits: pageHabits, summary: pageSummary, share: pickShare, pomo: pagePomo, pdf: pagePdf, ics: pageIcs, backups: pageBackups })[b.dataset.m](); };
};
{
  const _rs = renderSettings;
  renderSettings = function () {
    _rs(); if (setView !== 'main') return; const s = db.settings, on = (v, x) => (v ? 'on' : '');
    const seg = (k, a, b, v) => `<div class="seg"><button data-p5="${k}" data-v="1" class="${v ? 'on' : ''}">${esc(a)}</button><button data-p5="${k}" data-v="0" class="${!v ? 'on' : ''}">${esc(b)}</button></div>`;
    const g = document.createElement('div'); g.className = 'grp';
    g.innerHTML = `<div class="item">${esc(t('insist'))}${seg('insist', t('insistOn'), t('insistOff'), !!s.insist)}</div><div class="hint" style="margin:0">${esc(t('insistHint'))}</div><div class="item">${esc(t('sunRev'))}${seg('revPrompt', t('yes'), t('no'), s.revPrompt !== false)}</div>${window.nativePushWidget ? `<button class="item" id="stWidget">Widget<span class="v">${esc(window.APP_VERSION || '')} · ↻</span></button>` : ''}<button class="item" id="stBackups">${esc(t('backups'))}<span class="v">›</span></button>`;
    $('#setBody').prepend(g);
  };
  $('#setBody').addEventListener('click', e => {
    const p = e.target.closest('[data-p5]'); if (p) { db.settings[p.dataset.p5] = p.dataset.v === '1'; flush(); renderSettings(); window.nativeSoonResched && nativeSoonResched(); return; }
    if (e.target.closest('#stBackups')) { $('#setBack').click(); pageBackups(); }
    if (e.target.closest('#stWidget')) { toast('…'); window.__wE = null; window.__wOk = null; Promise.resolve(nativePushWidget()).then(() => toast(window.__wE ? '⚠ Widget: ' + window.__wE : window.__wOk ? `✓ Widget actualizado (${window.__wOk.widgets} en pantalla)` : '⚠ Widget: sin respuesta', 5000)); }
  });
}
document.addEventListener('visibilitychange', () => { if (!document.hidden) { dailyBackup(); maybeReviewPrompt(); } });
setTimeout(() => { dailyBackup(); backupReminders(); maybeReviewPrompt(); }, 3000);


/* ---------- hora escrita en el texto ("10am café", "7pm grabar", "a las 15:30 …") => hora + recordatorio ---------- */
const TIME_LEAD = /^\s*(a\s+las?\s+)?(\d{1,2})(?:(:)(\d{2}))?\s*(a\.?\s?m\.?|p\.?\s?m\.?)?(?=[\s,.;:-]|$)[\s,.;:–-]*/i;
const TIME_TAIL = /\s+(?:a\s+las?\s+)?(\d{1,2})(?::(\d{2}))?\s*(a\.?\s?m\.?|p\.?\s?m\.?)\s*$/i;
function toHHMM(h, m, mer) {
  h = +h; m = m ? +m : 0; if (m > 59) return null;
  if (mer) { const pm = /^p/i.test(mer); if (h < 1 || h > 12) return null; h = h % 12 + (pm ? 12 : 0); } else if (h > 23) return null;
  return pad(h) + ':' + pad(m);
}
function parseTime(x) {
  let m = TIME_LEAD.exec(x);
  if (m && (m[5] || m[3] || m[1])) { const hm = toHHMM(m[2], m[4], m[5]); if (hm) { const rest = x.slice(m[0].length).trim(); return { tm: hm, x: rest || x }; } }
  m = TIME_TAIL.exec(x); if (m) { const hm = toHHMM(m[1], m[2], m[3]); const rest = x.slice(0, m.index).trim(); if (hm && rest) return { tm: hm, x: rest }; }
  return null;
}
function autoTime(b) {
  if (!b || b.rid || b.tm || !b.x || !ed || ed.key === 'notes') return false; const r = parseTime(b.x); if (!r) return false;
  b.tm = r.tm; b.x = r.x; const da = db.settings.defAl; b.al = da === 'off' ? null : (da === undefined || da === null ? 0 : +da);
  if (b.al !== null) {                                      // si la hora ya pasó hoy, no sonar al instante
    const [h, mi] = b.tm.split(':').map(Number), ev = parse(ed.key); ev.setHours(h, mi, 0, 0);
    if (ev.getTime() - b.al * 60000 <= Date.now()) { const f = getFired(); f[b.id + '|' + ed.key] = Date.now(); localStorage.setItem(FIRED, JSON.stringify(f)); }
    if (typeof notifState === 'function' && notifState() === 'off') askNotifPermission();
  }
  return true;
}
window.autoTimeAll = function () { if (!ed) return; let n = 0; blocksOf(ed.key).forEach(b => { if (autoTime(b)) n++; }); if (n) { save(); toast('🔔 ' + t('autoSet')); } };
paper.addEventListener('focusout', e => {
  const r = e.target.closest && e.target.closest('.row'); if (!r || !ed || e.target.tagName !== 'TEXTAREA') return; const b = findB(r.dataset.id);
  if (autoTime(b)) { const active = document.activeElement; reRow(b, false); save(); toast('🔔 ' + b.tm + ' · ' + t('autoSet')); if (active && active.tagName === 'TEXTAREA' && active.closest('.row')) { const id = active.closest('.row').dataset.id; setFocused(id); } }
});
{
  const _rs2 = renderSettings;
  renderSettings = function () {
    _rs2(); if (setView !== 'main') return; const v = db.settings.defAl === undefined || db.settings.defAl === null ? '0' : String(db.settings.defAl);
    const o = (val, l) => `<button data-p5d="${val}" class="${v === val ? 'on' : ''}">${esc(l)}</button>`;
    const row = document.createElement('div'); row.className = 'item col'; row.innerHTML = `${esc(t('autoRem'))}<div class="seg">${o('0', t('arAt'))}${o('10', t('ar10'))}${o('off', t('arOff'))}</div>`;
    const grp = $('#setBody .grp'); grp && grp.insertBefore(row, grp.children[2] || null);
  };
  $('#setBody').addEventListener('click', e => { const d = e.target.closest('[data-p5d]'); if (!d) return; db.settings.defAl = d.dataset.p5d === 'off' ? 'off' : +d.dataset.p5d; flush(); renderSettings(); });
}
