'use strict';
/* ===== Fase 7: widget con checks, pantalla de inicio, rutinas por día, meta de sueño, hábitos,
   arrastrar para reordenar, color de etiqueta, fechas límite y Pomodoro por tarea ===== */
Object.assign(I18N.es, {
  stView: 'Al abrir la app', svWeek: 'Semana', svToday: 'Hoy',
  dueT: 'Fecha límite', dueToday: 'Hoy', dueTom: 'Mañana', due3: '+3 días', due7: '+1 semana', dueClear: 'Quitar fecha límite', dueSet: 'Guardar', dueSoon: 'Vencen pronto', dueOver: 'vencida', dueRem0: 'Vence hoy', dueRem1: 'Vence mañana',
  pomoHere: 'Pomodoro en esta tarea', pomoStarted: 'Pomodoro iniciado', focusT: 'Tiempo de enfoque (7 días)', focusNone: 'Aún no hay sesiones esta semana', focusTotal: 'Total',
  sgGoal: 'Meta de sueño (horas)', sgLabel: 'Sugerida', sgSuggest: 'Hora sugerida para dormir', sgUse: 'Usar', sgRep: 'Meta de sueño', sgAvg: 'Promedio', sgNone: 'Sin datos de esta semana', sgUsed: 'Hora de dormir actualizada',
  rtMain: 'Principal', rtAlt: 'Alternativa', rtAltHint: 'Otra rutina para los días que elijas (por ejemplo sábado y domingo). Activa y elige los días arriba.', rtAltDel: 'Eliminar rutina alternativa', rtAltDelQ: '¿Eliminar la rutina alternativa?', rtHabT: 'Cuenta en Hábitos (racha)'
});
Object.assign(I18N.en, {
  stView: 'On app start', svWeek: 'Week', svToday: 'Today',
  dueT: 'Deadline', dueToday: 'Today', dueTom: 'Tomorrow', due3: '+3 days', due7: '+1 week', dueClear: 'Remove deadline', dueSet: 'Save', dueSoon: 'Due soon', dueOver: 'overdue', dueRem0: 'Due today', dueRem1: 'Due tomorrow',
  pomoHere: 'Pomodoro on this task', pomoStarted: 'Pomodoro started', focusT: 'Focus time (7 days)', focusNone: 'No sessions this week yet', focusTotal: 'Total',
  sgGoal: 'Sleep goal (hours)', sgLabel: 'Suggested', sgSuggest: 'Suggested bedtime', sgUse: 'Use', sgRep: 'Sleep goal', sgAvg: 'Average', sgNone: 'No data this week', sgUsed: 'Bedtime updated',
  rtMain: 'Main', rtAlt: 'Alternate', rtAltHint: 'Another routine for the days you choose (e.g. Saturday and Sunday). Turn it on and pick the days above.', rtAltDel: 'Delete alternate routine', rtAltDelQ: 'Delete the alternate routine?', rtHabT: 'Counts in Habits (streak)'
});

const isDateKey = k => /^\d{4}-\d{2}-\d{2}$/.test(k || '');

/* ---------- 2. pantalla de inicio ---------- */
{
  const _rs = renderSettings;
  renderSettings = function () {
    _rs(); if (setView !== 'main') return; const v = db.settings.startView || 'week';
    const row = document.createElement('div'); row.className = 'item col';
    row.innerHTML = `${esc(t('stView'))}<div class="seg"><button data-p7sv="week" class="${v === 'week' ? 'on' : ''}">${esc(t('svWeek'))}</button><button data-p7sv="today" class="${v === 'today' ? 'on' : ''}">${esc(t('svToday'))}</button></div>`;
    const grp = $('#setBody .grp'); grp ? grp.insertBefore(row, grp.children[2] || null) : $('#setBody').prepend(row);
  };
  $('#setBody').addEventListener('click', e => { const d = e.target.closest('[data-p7sv]'); if (!d) return; db.settings.startView = d.dataset.p7sv; flush(); renderSettings(); });
  (function tryOpen(n) {
    if (db.settings.startView !== 'today' || window.__sv) return;
    if (!$('#lock').hidden || !$('#modal').hidden || (typeof ed !== 'undefined' && ed) || !$('#pg').hidden) { if (n < 25) setTimeout(() => tryOpen(n + 1), 800); return; }
    window.__sv = 1; pageToday();
  })(0); window.__p7Boot = 1;
}

/* ---------- 9. fechas límite ---------- */
const dueDiff = k => Math.round((parse(k) - parse(todayStr())) / 864e5);
const dueTxt = b => { const n = dueDiff(b.due); return n < 0 ? t('dueOver') : n === 0 ? t('dueToday').toLowerCase() : n === 1 ? t('dueTom').toLowerCase() : n + ' d'; };
window.rowBadges = b => (b.due && !b.d ? `<b class="duebd ${dueDiff(b.due) <= 0 ? 'red' : ''}">⏳${esc(dueTxt(b))}</b>` : '') + (b.fm ? `<b class="fmbd">🍅${b.fm}m</b>` : '');
window.convExtraHTML = b => {
  const note = x => `<div class="note" style="font-size:13px;padding:8px 10px 4px;color:#6b7280">${esc(x)}</div>`;
  return note('⏳ ' + t('dueT')) + `<div class="chips">${[[0, 'dueToday'], [1, 'dueTom'], [3, 'due3'], [7, 'due7']].map(([n, k]) => `<button data-due="${n}">${esc(t(k))}</button>`).join('')}</div>
    <div style="display:flex;gap:6px;padding:4px 6px"><input type="date" id="dueIn" value="${b.due || ''}" style="flex:1;min-width:0"><button data-due="set">${esc(t('dueSet'))}</button></div>
    ${b.due ? `<button class="opt" data-x="1" data-due="x"><i>✕</i>${esc(t('dueClear'))}</button>` : ''}<button class="opt" data-x="1" data-pomo="1"><i>🍅</i>${esc(t('pomoHere'))}</button>`;
};
window.convExtra = (e, b) => {
  const d = e.target.closest('[data-due]'), pm = e.target.closest('[data-pomo]');
  if (d) { const v = d.dataset.due; if (v === 'x') delete b.due; else if (v === 'set') { const x = $('#dueIn').value; if (!x) return true; b.due = x; } else b.due = ymd(addDays(new Date(), +v)); closePop(); reRow(b, true); save(); return true; }
  if (pm) { closePop(); startPomoOn(b); return true; }
  return false;
};
let dueC = null;
const dueIdx = () => {
  if (dueC && Date.now() - dueC.t < 1500) return dueC.m; const m = {};
  Object.keys(db.days).forEach(k => db.days[k].forEach(b => { if (b.due && !b.d && b.t === 'todo' && b.x.trim()) { (m[b.due] ||= []).push({ k, b }); const p = ymd(addDays(parse(b.due), -1)); (m[p] ||= []).push({ k, b, pre: 1 }); } }));
  dueC = { t: Date.now(), m }; return m;
};
{
  const _al = alarmList;
  alarmList = function (key) {
    const out = _al(key);
    (dueIdx()[key] || []).forEach(({ k, b, pre }) => { if (pre && b.due === key) return; out.push({ id: `${b.id}|${k}#due${pre ? 1 : 0}`, key, x: '⏳ ' + t(pre ? 'dueRem1' : 'dueRem0') + ': ' + b.x, tm: pre ? '09:00' : '08:00', al: 0 }); });
    return out;
  };
}
function dueList() { const out = []; Object.keys(db.days).forEach(k => db.days[k].forEach(b => { if (b.due && !b.d && b.t === 'todo' && b.x.trim() && dueDiff(b.due) <= 7) out.push({ k, b }); })); return out.sort((a, c) => a.b.due.localeCompare(c.b.due)); }

/* ---------- 8. color / nombre de etiqueta en Hoy (y widget) ---------- */
itemRow = function (k, b, extra = '') {
  const lb = labelOf(b.lb); const isTodo = b.t !== 'text';
  const bits = [extra, b.due && !b.d ? `<span style="color:${dueDiff(b.due) <= 0 ? '#d33' : 'inherit'}">⏳ ${esc(dueTxt(b))}</span>` : '', b.fm ? `🍅 ${b.fm} min` : '', lb ? `<span style="color:${lb.c};font-weight:600">● ${esc(lb.n)}</span>` : ''].filter(Boolean);
  return `<div class="pit ${b.d ? 'dn' : ''}" style="${lb ? `border-left-color:${lb.c}` : ''}">${isTodo ? `<button class="pck ${b.d ? 'on' : ''}" data-tg="${esc(b.id)}" data-k="${k}"></button>` : '<span style="width:24px;text-align:center;flex:none;color:var(--mute)">' + (b.t === 'bullet' ? '◆' : b.t === 'event' ? '🕒' : '·') + '</span>'}
    <span class="ptx" data-open="${k}">${b.pr ? `<b class="pri p${b.pr}">${PRI[b.pr]}</b> ` : ''}${b.tm ? `<b>${esc(b.tm)}</b> ` : ''}${esc(b.x)}${bits.length ? `<small>${bits.join(' · ')}</small>` : ''}</span></div>`;
};
{
  const _rt = renderToday;
  renderToday = function (body) {
    _rt(body); const dl = dueList(); if (!dl.length) return; const s = body.querySelector('.sring'); if (!s) return;
    s.insertAdjacentHTML('afterend', `<div class="hsec">⏳ ${esc(t('dueSoon'))}</div><div class="plist">${dl.map(({ k, b }) => itemRow(k, b, esc(dayName(k)))).join('')}</div>`);
  };
}

/* ---------- 7. arrastrar para reordenar en el editor ---------- */
{
  const paperEl = $('#paper');
  paperEl.addEventListener('pointerdown', e => {
    const h = e.target.closest('.dgh'); if (!h) return; const row = h.closest('.row'); const bl = blocksOf(ed.key); const b = bl.find(x => x.id === row.dataset.id); if (!b) return;
    e.preventDefault(); h.setPointerCapture(e.pointerId);
    const grp = [b, ...kidsOfIn(bl, b)]; const rows = grp.map(x => $(`[data-id="${x.id}"]`, paperEl)); rows.forEach(r => r.classList.add('dragging')); const y0 = e.clientY; let before = null, lastEl = null;
    const sc = (() => { let n = paperEl.parentElement; while (n && n !== document.body) { const o = getComputedStyle(n).overflowY; if ((o === 'auto' || o === 'scroll') && n.scrollHeight > n.clientHeight) return n; n = n.parentElement; } return null; })();
    const clear = () => paperEl.querySelectorAll('.dg-before,.dg-after').forEach(r => r.classList.remove('dg-before', 'dg-after'));
    const mv = ev => {
      const y = ev.clientY; rows.forEach(r => r.style.transform = `translateY(${y - y0}px)`); clear();
      const others = [...paperEl.querySelectorAll('.row')].filter(r => !rows.includes(r) && bl.some(x => x.id === r.dataset.id));
      before = null; lastEl = null; for (const r of others) { const bb = r.getBoundingClientRect(); if (y < bb.top + bb.height / 2) { before = r; break; } lastEl = r; }
      if (before) before.classList.add('dg-before'); else if (lastEl) lastEl.classList.add('dg-after');
      if (sc) { const sb = sc.getBoundingClientRect(); if (y < sb.top + 50) sc.scrollTop -= 12; else if (y > sb.bottom - 50) sc.scrollTop += 12; }
    };
    const end = ev => {
      h.removeEventListener('pointermove', mv); h.removeEventListener('pointerup', end); h.removeEventListener('pointercancel', end); clear(); rows.forEach(r => { r.classList.remove('dragging'); r.style.transform = ''; });
      if (ev.type === 'pointercancel') return;
      const rest = bl.filter(x => !grp.includes(x)); const idx = before ? rest.findIndex(x => x.id === before.dataset.id) : rest.length; if (idx < 0) return;
      const nl = [...rest.slice(0, idx), ...grp, ...rest.slice(idx)]; if (nl.every((x, i) => x === bl[i])) return;
      bl.splice(0, bl.length, ...nl); renderRows(); save();
    };
    h.addEventListener('pointermove', mv); h.addEventListener('pointerup', end); h.addEventListener('pointercancel', end);
  });
}

/* ---------- 10. Pomodoro por tarea ---------- */
function startPomoOn(b) {
  const d = pomoD(); ps.task = b.x; ps.bid = b.id; ps.bk = isDateKey(ed && ed.key) ? ed.key : ''; ps.mode = 'work'; ps.left = d.work * 60000; ps.endAt = Date.now() + ps.left; ps.running = true; psSave(); pomoUI();
  toast('🍅 ' + t('pomoStarted') + ' · ' + d.work + ' min'); window.nativeSoonResched && nativeSoonResched(); if ('Notification' in window && Notification.permission === 'default') askNotifPermission();
}
{
  const _pc = pomoComplete;
  pomoComplete = function () {
    const wasWork = ps.mode === 'work', bid = ps.bid, bk = ps.bk; _pc();
    if (wasWork) { const rec = db.pomo[db.pomo.length - 1]; if (rec && bid && bk) { rec.bid = bid; rec.bk = bk; const b = findReal(bk, bid); if (b) b.fm = (b.fm || 0) + rec.m; } flush(); if (typeof renderWeek === 'function') renderWeek(); }
  };
  document.addEventListener('change', e => { if (e.target.id !== 'pomoTask') return; const b = (db.days[todayStr()] || []).find(x => x.t === 'todo' && x.x === e.target.value); ps.bid = b ? b.id : ''; ps.bk = b ? todayStr() : ''; psSave(); });
  const _rp = renderPomo;
  renderPomo = function (body) {
    _rp(body); const from = ymd(addDays(new Date(), -6)); const m = {};
    db.pomo.filter(p => p.d >= from).forEach(p => { const k = p.x || '—'; (m[k] ||= { n: 0, m: 0 }); m[k].n++; m[k].m += p.m; });
    const rows = Object.entries(m).sort((a, c) => c[1].m - a[1].m); const tot = rows.reduce((s, r) => s + r[1].m, 0);
    body.insertAdjacentHTML('beforeend', `<div class="hsec">🍅 ${esc(t('focusT'))}</div>${rows.length ? `<div class="plist">${rows.map(([x, v]) => `<div class="pit"><span class="ptx">${esc(x)}<small>${v.n} 🍅</small></span><b>${v.m} min</b></div>`).join('')}<div class="pit"><span class="ptx"><b>${esc(t('focusTotal'))}</b></span><b>${tot} min</b></div></div>` : `<div class="empty2">${esc(t('focusNone'))}</div>`}`);
  };
}

/* ---------- 6. hábitos enlazados a la rutina ---------- */
const HSEEN = 'cuaderno.hseen';
const actOfRt = id => { const r = RT(); if (!r) return null; return [...(r.acts || []), ...((r.alt && r.alt.acts) || [])].find(a => a.id === id) || null; };
function ensureHabit(name) {
  let h = db.habits.find(x => x.n.trim().toLowerCase() === name.trim().toLowerCase());
  if (!h) { const r = RT(); h = { id: uid(), n: name, goal: Math.max(1, Math.min(7, r ? r.days.length : 7)), c: COLORS[db.habits.length % COLORS.length], log: {} }; db.habits.push(h); }
  return h;
}
function habitReconcile() {
  if (!RT()) return; let seen; try { seen = JSON.parse(localStorage.getItem(HSEEN)) || {}; } catch (e) { seen = {}; } let ch = false; const from = ymd(addDays(new Date(), -30));
  Object.keys(db.days).forEach(k => { if (k < from) return; db.days[k].forEach(b => {
    if (!b.rt || b.rt === 'wake' || b.rt === 'bed') return; const a = actOfRt(b.rt); if (!a || a.hab === false) return;
    if (b.d && !seen[b.id]) { ensureHabit(a.n).log[k] = 1; seen[b.id] = 1; ch = true; }
    else if (!b.d && seen[b.id]) { const h = db.habits.find(x => x.n.trim().toLowerCase() === a.n.trim().toLowerCase()); if (h) delete h.log[k]; delete seen[b.id]; ch = true; }
  }); });
  if (ch) { const ids = new Set(); Object.keys(db.days).forEach(k => db.days[k].forEach(b => ids.add(b.id))); Object.keys(seen).forEach(i => { if (!ids.has(i)) delete seen[i]; }); localStorage.setItem(HSEEN, JSON.stringify(seen)); }
}
{
  const _f = flush;
  flush = function () { try { habitReconcile(); } catch (e) { console.error(e); } dueC = null; _f(); };
}

/* ---------- 5. meta de sueño y hora sugerida ---------- */
window.suggestedBed = () => {
  const r = RT(); const n = new Date(); const dow = n.getHours() < 4 ? n.getDay() : (n.getDay() + 1) % 7; const w = r ? effWake(r, dow) : avgWake(); if (!w) return null;
  const g = (r && r.sleepGoal) || 8; return fromMin(((toMin(w) - Math.round(g * 60)) % 1440 + 1440) % 1440);
};
{
  const _rs = renderSleep;
  renderSleep = function (body) {
    _rs(body); const S = slWeek(slWk); const g = (RT() && RT().sleepGoal) || 8; const sg = suggestedBed();
    let h = `<div class="lrow">🎯 ${esc(t('sgRep'))}<span class="grow"></span><b>${g} ${esc(t('slH'))}</b></div>`;
    if (S.dAvg != null) { const d = S.dAvg - g * 60; h += `<div class="lrow">${esc(t('sgAvg'))}<span class="grow"></span><b>${fmtDur(S.dAvg)}</b> <small style="color:${d >= -20 ? '#2f9e44' : '#e8590c'}">(${d >= 0 ? '+' : '−'}${Math.abs(d)} min)</small></div>`; }
    if (sg) h += `<div class="lrow">💡 ${esc(t('sgSuggest'))}<span class="grow"></span><b>${sg}</b></div>`;
    const n = body.querySelector('.snav'); if (n) n.insertAdjacentHTML('afterend', h);
  };
}

/* ---------- 4. rutina alternativa por días + panel ---------- */
{
  const _rr = renderRoutine;
  renderRoutine = function (body) {
    _rr(body); const R = RT(); if (!R) return; const alt = rtTab === 'alt' && R.alt; const r = RTc();
    body.insertAdjacentHTML('afterbegin', `<div class="seg" style="margin-bottom:10px;display:flex"><button data-rtt="main" class="${!alt ? 'on' : ''}" style="flex:1">${esc(t('rtMain'))}</button><button data-rtt="alt" class="${alt ? 'on' : ''}" style="flex:1">${R.alt ? '' : '＋ '}${esc(t('rtAlt'))}</button></div>${alt ? `<div class="hint" style="margin:0 0 8px">${esc(t('rtAltHint'))}</div>` : ''}`);
    if (alt) { ['askBed', 'alarm', 'auto'].forEach(k => { const b = body.querySelector(`[data-rt="${k}"]`); if (b) b.closest('.pit').remove(); }); body.insertAdjacentHTML('beforeend', `<button class="rvbtn alt" id="rtAltDel" style="color:#d33">${esc(t('rtAltDel'))}</button>`); }
    else { const bedIn = body.querySelector('#rtBedIn'); if (bedIn) { const sg = suggestedBed(); bedIn.closest('.pit').insertAdjacentHTML('afterend', `<div class="pit"><span class="ptx">🎯 ${esc(t('sgGoal'))}${sg ? `<small>${esc(t('sgSuggest'))}: <b>${sg}</b> <button class="fchip" data-sgu="1">${esc(t('sgUse'))}</button></small>` : ''}</span><input type="number" id="rtGoal" min="4" max="12" step="0.5" value="${R.sleepGoal || 8}" style="width:64px;text-align:center"></div>`); } }
    body.querySelectorAll('[data-rn]').forEach(inp => {
      const i = +inp.dataset.rn, a = r.acts[i]; if (!a) return; const h = db.habits.find(x => x.n.trim().toLowerCase() === a.n.trim().toLowerCase()); const off = a.hab === false;
      const sp = inp.closest('.pit').querySelector('.pbtns'); if (sp) sp.insertAdjacentHTML('afterbegin', `<button data-rh="${i}" title="${esc(t('rtHabT'))}" style="${off ? 'opacity:.35' : ''}">🔥${!off && h ? streakOf(h) : ''}</button>`);
    });
  };
  $('#pgBody').addEventListener('click', e => {
    if (!pgStack || pgStack.title !== t('rtTitle')) return; const R = RT(); if (!R) return; const b = e.target.closest('button'); if (!b) return; const d = b.dataset;
    if (d.rtt) {
      if (d.rtt === 'alt' && !R.alt) R.alt = { on: true, days: [0, 6], wake: R.wake, bed: R.bed || '', adapt: true, acts: R.acts.map(a => ({ ...a })) };
      rtTab = d.rtt; flush(); return rerenderPage();
    }
    if (d.rh !== undefined) { const a = RTc().acts[+d.rh]; if (a) { a.hab = a.hab === false ? true : false; flush(); rerenderPage(); } return; }
    if (d.sgu) { const sg = suggestedBed(); if (sg) { R.bed = sg; flush(); toast('🌙 ' + t('sgUsed') + ': ' + sg); rerenderPage(); } return; }
    if (b.id === 'rtAltDel') { if (!confirm(t('rtAltDelQ'))) return; delete R.alt; rtTab = 'main'; flush(); rerenderPage(); }
  });
  $('#pgBody').addEventListener('change', e => {
    if (!pgStack || pgStack.title !== t('rtTitle') || e.target.id !== 'rtGoal') return; const R = RT(); if (!R) return;
    R.sleepGoal = Math.max(4, Math.min(12, +e.target.value || 8)); flush(); rerenderPage();
  });
}

/* ---------- widget de la pantalla de inicio: lista con checks ---------- */
window.widgetItems = () => {
  const k = todayStr(); const all = allItems(k); const open = all.filter(b => !(b.t !== 'text' && b.d)), done = all.filter(b => b.t !== 'text' && b.d);
  const manual = open.filter(b => b.tm && !b.rt).sort((a, c) => a.tm.localeCompare(c.tm));
  const rest = open.filter(b => !(b.tm && !b.rt)).map((b, i) => ({ b, i })).sort((a, c) => (a.b.tm ? 0 : 1) - (c.b.tm ? 0 : 1) || (a.b.tm || '').localeCompare(c.b.tm || '') || ((c.b.pr || 0) - (a.b.pr || 0)) || a.i - c.i).map(x => x.b);
  const urgent = rest.filter(b => !b.tm && ((b.due && dueDiff(b.due) <= 1) || b.pr >= 2)), others = rest.filter(b => !urgent.includes(b));
  const it = (b, bold) => { const lb = labelOf(b.lb); return { id: b.id, k, t: b.t === 'text' ? 'text' : 'todo', d: !!b.d, b: !!bold, s: (b.pr ? PRI[b.pr] + ' ' : '') + (b.tm ? b.tm + ' ' : '') + b.x.replace(/\n+/g, ' ') + (b.due && !b.d ? ' ⏳' + dueTxt(b) : ''), c: lb ? lb.c : '', ln: lb ? lb.n : '' }; };
  return [...manual.map(b => it(b, true)), ...urgent.map(b => it(b, false)), ...others.map(b => it(b, false)), ...done.map(b => it(b, false))].slice(0, 40);
};
window.applyWidgetActions = list => {
  let ch = false;
  (list || []).forEach(a => {
    if (a.id.startsWith('r:')) { const rc = db.rec.find(r => r.id === a.id.slice(2)); if (rc) { (rc.done ||= {})[a.k] = !!a.d; ch = true; } return; }
    const b = findReal(a.k, a.id); if (b && b.d !== !!a.d) { b.d = !!a.d; ch = true; if (b.d) { try { cancelRepeats(a.id + '|' + a.k); } catch (e) {} } }
  });
  if (ch) { flush(); if (typeof renderWeek === 'function') renderWeek(); if (!$('#pg').hidden) rerenderPage(); }
};

/* ---------- rutina plegable en el editor ---------- */
Object.assign(I18N.es, { rtGrp: 'Rutina', rtNext: 'sigue' });
Object.assign(I18N.en, { rtGrp: 'Routine', rtNext: 'next' });
function rtHeadHTML() {
  const bl = blocksOf(ed.key).filter(b => b.rt && b.rt !== 'bed'); const todos = bl.filter(b => b.t === 'todo'); const dn = todos.filter(b => b.d).length;
  const nx = todos.find(b => !b.d); const col = db.settings.rtCollapsed !== false;
  return `<span class="rtch">${col ? '▸' : '▾'}</span> ☀️ ${esc(t('rtGrp'))} · <b>${dn}/${todos.length}</b> ✓${nx ? ` · ${esc(t('rtNext'))}: ${esc((nx.tm || '') + ' ' + nx.x.replace(/ · \d+ .*$/, ''))}` : ' 🎉'}`;
}
function rtHeadUpdate() { const h = $('#paper .rtgrp'); if (h) { h.innerHTML = rtHeadHTML(); $('#paper').classList.toggle('rtcol', db.settings.rtCollapsed !== false); } }
{
  const _rr = renderRows;
  renderRows = function () {
    _rr(); const pa = $('#paper'); pa.classList.remove('rtcol'); const first = pa.querySelector('.row.rtin'); if (!first || !isDateKey(ed.key)) return;
    first.insertAdjacentHTML('beforebegin', `<div class="rtgrp" role="button"></div>`); rtHeadUpdate();
  };
  $('#paper').addEventListener('click', e => {
    if (e.target.closest('.rtgrp')) { db.settings.rtCollapsed = db.settings.rtCollapsed === false; flush(); rtHeadUpdate(); return; }
    if (e.target.closest('.mk')) setTimeout(rtHeadUpdate, 30);
  });
}

/* lo escrito a mano primero; la rutina después (agrupada) */
function normalizeRtOrder() {
  let ch = false;
  Object.keys(db.days).forEach(k => {
    const day = db.days[k]; if (!day.some(b => b.rt && b.rt !== 'bed')) return;
    const grp = day.filter(b => b.rt && b.rt !== 'bed'), bed = day.filter(b => b.rt === 'bed'), rest = day.filter(b => !b.rt);
    const nl = [...rest, ...grp, ...bed]; if (nl.some((b, i) => b !== day[i])) { db.days[k] = nl; ch = true; }
  });
  return ch;
}
if (normalizeRtOrder()) flush();
{ const _er = ensureRoutine; ensureRoutine = function (f) { const r = _er(f); if (!ed && normalizeRtOrder()) { flush(); renderWeek(); } return r; }; }

/* ---------- mover todas las pendientes del día (mañana u otra fecha) ---------- */
Object.assign(I18N.es, { mpAll: 'Todas las pendientes de este día', mpTom: 'Mañana', mpPlus2: '+2 días', mpWeek: '+1 semana', mpGo: 'Mover', mpNone: 'No hay tareas pendientes', mpDone: n => `${n} tareas movidas a` });
Object.assign(I18N.en, { mpAll: 'All unfinished tasks of this day', mpTom: 'Tomorrow', mpPlus2: '+2 days', mpWeek: '+1 week', mpGo: 'Move', mpNone: 'No unfinished tasks', mpDone: n => `${n} tasks moved to` });
const pendingOf = () => blocksOf(ed.key).filter(b => b.t === 'todo' && !b.d && !b.rt && !b.rid && b.x.trim());
function movePending(to) {
  const bl = blocksOf(ed.key), sel = pendingOf(); if (!sel.length) return toast(t('mpNone')); const g = new Set();
  sel.forEach(b => { g.add(b); kidsOfIn(bl, b).forEach(k => g.add(k)); }); const list = bl.filter(b => g.has(b));
  list.forEach(x => addToDay(to, { ...x, id: uid(), d: false })); list.forEach(x => bl.splice(bl.indexOf(x), 1)); if (!bl.length) bl.push(newBlock());
  renderRows(); save(); closePop(); toast(`${t('mpDone')(sel.length)} ${dayName(to, { weekday: 'short', day: 'numeric', month: 'short' })}`);
}
{
  const _tm = $('#tbMove').onclick;
  $('#tbMove').onclick = function () {
    _tm.apply(this, arguments); const pop = $('#pop'); if (pop.hidden || pop.dataset.k !== 'move' || !isDateKey(ed.key)) return;
    const n = pendingOf().length; if (!n) return; const base = ed.key < todayStr() ? todayStr() : ed.key;
    pop.insertAdjacentHTML('afterbegin', `<div class="note" style="font-size:13px;padding:2px 10px 4px;color:#6b7280">⏭ ${esc(t('mpAll'))} (${n})</div><div class="chips">${[[1, 'mpTom'], [2, 'mpPlus2'], [7, 'mpWeek']].map(([d, k]) => `<button data-mp="${ymd(addDays(parse(base), d))}">${esc(t(k))}</button>`).join('')}</div>
      <div style="display:flex;gap:6px;padding:4px 6px 10px"><input type="date" id="mpDate" value="${ymd(addDays(parse(base), 1))}" style="flex:1;min-width:0"><button data-mp="date">${esc(t('mpGo'))}</button></div><div class="popsep"></div>`);
  };
  $('#pop').addEventListener('click', e => { const b = e.target.closest('[data-mp]'); if (!b) return; const to = b.dataset.mp === 'date' ? $('#mpDate').value : b.dataset.mp; if (to) movePending(to); });
}

/* ---------- sin duplicados de rutina (web + app) ---------- */
function dedupeDays(days) {
  let ch = false;
  Object.keys(days).forEach(k => {
    const day = days[k]; if (!day.some(b => b.rt)) return; const keep = {};
    day.forEach(b => { if (b.rt) { const c = keep[b.rt]; if (!c || (b.d && !c.d)) keep[b.rt] = b; } });
    const nl = day.filter(b => !b.rt || keep[b.rt] === b); if (nl.length !== day.length) { days[k] = nl; ch = true; }
  });
  return ch;
}
{
  const _ms = mergeSnapshots; mergeSnapshots = function (l, r) { const o = _ms(l, r); dedupeDays(o.days); return o; };
  const _as = applySnapshot; applySnapshot = function (d) { _as(d); if (dedupeDays(db.days) | normalizeRtOrder()) { flush(); renderWeek(); } };
  if (dedupeDays(db.days)) flush();
}

/* ---------- botón para volver a la semana actual (esquina superior izquierda) ---------- */
Object.assign(I18N.es, { backNow: 'Volver a la semana actual' });
Object.assign(I18N.en, { backNow: 'Back to current week' });
{
  const top = $('#top'); const bt = document.createElement('button'); bt.id = 'backNow'; bt.hidden = true; bt.textContent = '↩'; top.prepend(bt);
  bt.onclick = () => { view = todayStr(); renderWeek(); };
  const away = () => { const a = parse(view), n = new Date(); if (viewMode === 'month') return a.getMonth() !== n.getMonth() || a.getFullYear() !== n.getFullYear(); if (viewMode === 'hours') return ymd(a) !== todayStr(); return ymd(weekStartOf(view)) !== ymd(weekStartOf(todayStr())); };
  const _rw = renderWeek;
  renderWeek = function () { _rw(); bt.hidden = !away(); bt.setAttribute('aria-label', t('backNow')); bt.title = t('backNow'); };
  renderWeek();
}

/* ---------- popovers que no se salen de la pantalla (con teclado abierto) ---------- */
{
  const _op = openPop;
  openPop = function (kind, html) {
    const r = _op(kind, html); if (r) { const p = $('#pop'); const vh = (window.visualViewport && visualViewport.height) || innerHeight; p.style.maxHeight = Math.max(180, vh - 190) + 'px'; p.style.overflowY = 'auto'; p.scrollTop = 0; }
    return r;
  };
}
