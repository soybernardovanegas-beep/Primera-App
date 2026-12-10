'use strict';
/* ===== Fase 3: vistas, hábitos, etiquetas, resumen, Pomodoro, PDF, .ics, adjuntos, voz ===== */
Object.assign(I18N.es, {
  vWeek: 'Semana', vMonth: 'Mes', vHours: 'Horas', more: 'Más', details: 'Detalles', label: 'Etiqueta', noLabel: 'Sin etiqueta', priority: 'Prioridad', pri0: 'Sin prioridad', pri1: '! Baja', pri2: '!! Media', pri3: '!!! Alta',
  labels: 'Etiquetas', cover: 'Portada', cvWood: 'Madera', cvLeather: 'Cuero', cvOcean: 'Océano', cvMin: 'Minimal', carry: 'Pasar tareas pendientes a hoy', yes: 'Sí', no: 'No',
  pending: 'Pendientes', habits: 'Hábitos y metas', summary: 'Resumen semanal', pomodoro: 'Pomodoro', pdf: 'Generar PDF', icsImp: 'Importar calendario (.ics)', allL: 'Todas', allP: 'Todas', untilToday: 'Hasta hoy',
  noPending: '¡Nada pendiente! 🎉', newHabit: '＋ Nuevo hábito', habitName: 'Nombre del hábito', goalWeek: 'Meta por semana (días)', streak: 'racha', days: 'días', thisWeek: 'esta semana', noHabits: 'Crea tu primer hábito: beber agua, leer, entrenar…', color: 'Color', labelName: 'Nombre de la etiqueta', newLabel: '＋ Nueva etiqueta',
  done2: 'completadas', tasks: 'tareas', byDay: 'Por día', byLabel: 'Por etiqueta', habitsW: 'Hábitos', focus: 'Enfoque', sessions: 'sesiones', share: 'Compartir', whatsapp: 'WhatsApp', copied: 'Copiado',
  work: 'Enfoque', short: 'Descanso', long: 'Descanso largo', start: 'Iniciar', pause: 'Pausar', resume: 'Continuar', reset: 'Reiniciar', noTask: '— Sin tarea —', taskL: 'Tarea', todaySess: 'Sesiones de hoy', pomoDone: '¡Pomodoro completado!', breakDone: 'Fin del descanso',
  minWork: 'Enfoque (min)', minShort: 'Descanso (min)', minLong: 'Largo (min)', range: 'Rango', rWeek: 'Semana visible', rMonth: 'Mes visible', rCustom: 'Personalizado', from: 'Desde', to: 'Hasta', makePdf: 'Descargar PDF', sharePdf: 'Compartir PDF', pdfEmpty: 'No hay nada en ese rango', pdfDone: 'PDF generado',
  icsHint: 'Importa un archivo .ics. Para traer Google Calendar: calendar.google.com → Configuración → Importar y exportar → Exportar, y elige el archivo aquí.', icsChoose: 'Elegir archivo .ics', icsDone: 'Importados', icsNone: 'No se encontraron eventos',
  attPhoto: 'Foto o archivo de imagen', attLink: 'Enlace', attVoice: 'Nota de voz', dictate: 'Dictar por voz', tplSave: 'Guardar día como plantilla', tplInsert: 'Insertar plantilla', tplName: 'Nombre de la plantilla', tplNone: 'Aún no tienes plantillas', tplSaved: 'Plantilla guardada', tplEmpty: 'El día está vacío',
  linkUrl: 'Pega el enlace (https://…)', rec: 'Grabando…', stopSave: 'Detener y guardar', cancelRec: 'Cancelar', noMic: 'No se pudo usar el micrófono', noSpeech: 'Tu navegador no permite dictado por voz', listening: '🎤 Habla ahora…', carried: 'tareas pendientes pasaron a hoy', moved2: 'Movido a', tapHour: 'Sin hora', delConfirm: '¿Eliminar?', hint3: 'Mantén presionada una línea y arrástrala a otro día',
  editHabit: 'Editar hábito', habitDel: 'Eliminar hábito', sun7: 'Sin tareas esta semana', weekOf: 'Semana del', pomoBadge: 'Pomodoro en curso' });
Object.assign(I18N.en, {
  vWeek: 'Week', vMonth: 'Month', vHours: 'Hours', more: 'More', details: 'Details', label: 'Label', noLabel: 'No label', priority: 'Priority', pri0: 'No priority', pri1: '! Low', pri2: '!! Medium', pri3: '!!! High',
  labels: 'Labels', cover: 'Cover', cvWood: 'Wood', cvLeather: 'Leather', cvOcean: 'Ocean', cvMin: 'Minimal', carry: 'Roll unfinished tasks over to today', yes: 'Yes', no: 'No',
  pending: 'Pending', habits: 'Habits & goals', summary: 'Weekly summary', pomodoro: 'Pomodoro', pdf: 'Generate PDF', icsImp: 'Import calendar (.ics)', allL: 'All', allP: 'All', untilToday: 'Up to today',
  noPending: 'Nothing pending! 🎉', newHabit: '＋ New habit', habitName: 'Habit name', goalWeek: 'Weekly goal (days)', streak: 'streak', days: 'days', thisWeek: 'this week', noHabits: 'Create your first habit: drink water, read, work out…', color: 'Color', labelName: 'Label name', newLabel: '＋ New label',
  done2: 'completed', tasks: 'tasks', byDay: 'By day', byLabel: 'By label', habitsW: 'Habits', focus: 'Focus', sessions: 'sessions', share: 'Share', whatsapp: 'WhatsApp', copied: 'Copied',
  work: 'Focus', short: 'Break', long: 'Long break', start: 'Start', pause: 'Pause', resume: 'Resume', reset: 'Reset', noTask: '— No task —', taskL: 'Task', todaySess: "Today's sessions", pomoDone: 'Pomodoro complete!', breakDone: 'Break is over',
  minWork: 'Focus (min)', minShort: 'Break (min)', minLong: 'Long (min)', range: 'Range', rWeek: 'Visible week', rMonth: 'Visible month', rCustom: 'Custom', from: 'From', to: 'To', makePdf: 'Download PDF', sharePdf: 'Share PDF', pdfEmpty: 'Nothing in that range', pdfDone: 'PDF created',
  icsHint: 'Import an .ics file. To bring Google Calendar: calendar.google.com → Settings → Import & export → Export, then choose the file here.', icsChoose: 'Choose .ics file', icsDone: 'Imported', icsNone: 'No events found',
  attPhoto: 'Photo or image file', attLink: 'Link', attVoice: 'Voice note', dictate: 'Dictate', tplSave: 'Save day as template', tplInsert: 'Insert template', tplName: 'Template name', tplNone: 'No templates yet', tplSaved: 'Template saved', tplEmpty: 'The day is empty',
  linkUrl: 'Paste the link (https://…)', rec: 'Recording…', stopSave: 'Stop and save', cancelRec: 'Cancel', noMic: 'Could not use the microphone', noSpeech: 'Your browser does not support dictation', listening: '🎤 Speak now…', carried: 'pending tasks rolled over to today', moved2: 'Moved to', tapHour: 'No time', delConfirm: 'Delete?', hint3: 'Long-press a line and drag it to another day',
  editHabit: 'Edit habit', habitDel: 'Delete habit', sun7: 'No tasks this week', weekOf: 'Week of', pomoBadge: 'Pomodoro running' });

const fmtD = (k, o) => new Intl.DateTimeFormat(loc(), o).format(parse(k));
const cap = s => s.replace(/^./, c => c.toUpperCase());
const COLORS = ['#2c6bed', '#e8590c', '#2f9e44', '#9c36b5', '#d6336c', '#0c8599', '#f08c00', '#495057'];

/* ---------- vistas: mes y horas ---------- */
document.querySelectorAll('#nav [data-vm]').forEach(b => { b.textContent = t('v' + b.dataset.vm[0].toUpperCase() + b.dataset.vm.slice(1)); b.onclick = () => { viewMode = b.dataset.vm; db.settings.vm = viewMode; flush(); renderWeek(); }; });
function allItems(key) { return [...occurrences(key), ...(db.days[key] || [])].filter(b => b.x.trim()); }
function renderMonthView() {
  const d = parse(view); const ws = db.settings.weekStart; const first = new Date(d.getFullYear(), d.getMonth(), 1);
  const lead = (first.getDay() - ws + 7) % 7; const dim = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate(); const rows = Math.ceil((lead + dim) / 7); const today = todayStr();
  $('#hdMonth').textContent = cap(fmtD(ymd(first), { month: 'long', year: 'numeric' })); $('#hdWeek').textContent = t('vMonth');
  const wdn = [...Array(7)].map((_, i) => cap(new Intl.DateTimeFormat(loc(), { weekday: 'short' }).format(new Date(2023, 0, 1 + (i + ws) % 7)).replace('.', '').slice(0, 3)));
  let cells = wdn.map(w => `<div class="mwd">${w}</div>`).join('') + '<div class="mblank"></div>'.repeat(lead);
  for (let i = 1; i <= dim; i++) {
    const k = ymd(new Date(d.getFullYear(), d.getMonth(), i)); const it = allItems(k);
    const lines = it.slice(0, 3).map(b => { const lb = labelOf(b.lb); return `<div class="ml ${b.d ? 'done' : ''}" style="${lb ? `border-left-color:${lb.c}` : ''}">${esc(b.x)}</div>`; }).join('');
    cells += `<button class="mcell ${k === today ? 'today' : ''}" data-k="${k}"><b>${i}</b>${lines}${it.length > 3 ? `<small>+${it.length - 3}</small>` : ''}</button>`;
  }
  $('#spread').innerHTML = `<div class="mwrap" style="--rows:${rows}">${cells}</div>`;
}
function renderHoursView() {
  const key = view; const today = todayStr(); const H = 56;
  $('#hdMonth').textContent = cap(fmtD(key, { day: 'numeric', month: 'short', year: 'numeric' }).replace('.', '')); $('#hdWeek').textContent = cap(fmtD(key, { weekday: 'long' }));
  const it = allItems(key); const timed = it.filter(b => b.tm).sort((a, b) => a.tm.localeCompare(b.tm)); const un = it.filter(b => !b.tm);
  const mins = tm => { const [h, m] = tm.split(':').map(Number); return h * 60 + m; };
  const lanes = []; const place = timed.map(b => { const s = mins(b.tm); let l = lanes.findIndex(e => e <= s); if (l < 0) { l = lanes.length; lanes.push(0); } lanes[l] = s + 50; return { b, l }; });
  const nl = Math.max(1, lanes.length);
  const ev = place.map(({ b, l }) => { const lb = labelOf(b.lb); const top = mins(b.tm) / 60 * H; return `<div class="hev ${b.d ? 'done' : ''}" style="top:${top}px;left:calc(${l} * (100% / ${nl}));width:calc(100% / ${nl} - 3px);${lb ? `background:${lb.c}` : ''}"><b>${esc(b.tm)}</b> ${esc(b.x)}</div>`; }).join('');
  const now = new Date(); const nowLine = key === today ? `<div class="hnow" style="top:${(now.getHours() * 60 + now.getMinutes()) / 60 * H}px"></div>` : '';
  const unHTML = un.length ? `<div class="hun"><small>${esc(t('tapHour'))}</small>${un.map(b => `<div class="${b.d ? 'done' : ''}">${b.t === 'todo' ? (b.d ? '☑ ' : '☐ ') : ''}${esc(b.x)}</div>`).join('')}</div>` : '';
  $('#spread').innerHTML = `<div class="hwrap" data-k="${key}">${unHTML}<div class="hgrid" style="height:${24 * H}px">${[...Array(24)].map((_, h) => `<div class="hr" data-h="${h}" style="top:${h * H}px;height:${H}px"><span>${pad(h)}:00</span></div>`).join('')}<div class="hevs">${ev}</div>${nowLine}</div></div>`;
  const w = $('.hwrap'); w.scrollTop = Math.max(0, (key === today ? now.getHours() - 1 : 7) * H - (un.length ? 0 : 0));
}
$('#spread').addEventListener('click', e => {
  const hr = e.target.closest('.hr'); const ev = e.target.closest('.hev');
  if (ev) return openEditor(view);
  if (hr) { const k = view; const nb = newBlock('event'); nb.tm = pad(+hr.dataset.h) + ':00'; (db.days[k] ||= []); const bl = db.days[k]; if (bl.length === 1 && !bl[0].x.trim()) bl.length = 0; bl.push(nb); openEditor(k); focusRow(nb.id); }
  else if (e.target.closest('.hun')) openEditor(view);
});

/* ---------- páginas genéricas ---------- */
let pgStack = null;
function openPage(title, render, acts = '') {
  pgStack = { title, render }; $('#pgTitle').textContent = title; $('#pgAct').innerHTML = acts; $('#pg').hidden = false; render($('#pgBody'));
}
function closePage() { $('#pg').hidden = true; pgStack = null; renderWeek(); }
$('#pgBack').onclick = closePage;
const rerenderPage = () => pgStack && pgStack.render($('#pgBody'));

/* ---------- menú ⋯ ---------- */
$('#btnMore').onclick = () => {
  const items = [['pending', '☑', t('pending')], ['habits', '🔥', t('habits')], ['summary', '📊', t('summary')], ['pomo', '⏱', t('pomodoro')], ['pdf', '📄', t('pdf')], ['ics', '📅', t('icsImp')]];
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard menu"><h3>${esc(t('more'))}</h3>${items.map(([k, i, l]) => `<button class="mi" data-m="${k}"><span>${i}</span>${esc(l)}</button>`).join('')}<p class="note">${esc(t('hint3'))}</p></div>`;
  m.onclick = e => { const b = e.target.closest('[data-m]'); if (e.target === m) m.hidden = true; if (!b) return; m.hidden = true; ({ pending: pagePending, habits: pageHabits, summary: pageSummary, pomo: pagePomo, pdf: pagePdf, ics: pageIcs })[b.dataset.m](); };
};

/* ---------- pendientes ---------- */
let pf = { lb: '', pr: 0, all: false };
function pagePending() { openPage(t('pending'), renderPending); }
function renderPending(body) {
  const today = todayStr(); let items = [];
  Object.keys(db.days).sort().forEach(k => { if (!pf.all && k > today) return; db.days[k].forEach(b => { if (b.t === 'todo' && !b.d && b.x.trim()) items.push({ k, b }); }); });
  if (pf.lb) items = items.filter(i => i.b.lb === pf.lb); if (pf.pr) items = items.filter(i => i.b.pr === pf.pr);
  items.sort((a, c) => (c.b.pr - a.b.pr) || a.k.localeCompare(c.k));
  const chip = (attr, v, label, on, st = '') => `<button class="fchip ${on ? 'on' : ''}" ${attr}="${v}" style="${st}">${label}</button>`;
  body.innerHTML = `<div class="filters">${chip('data-fl', '', t('allL'), !pf.lb)}${db.labels.map(l => chip('data-fl', l.id, '● ' + esc(l.n), pf.lb === l.id, `--c:${l.c}`)).join('')}</div>
    <div class="filters">${chip('data-fp', 0, t('allP'), !pf.pr)}${[3, 2, 1].map(i => chip('data-fp', i, PRI[i], pf.pr === i)).join('')}${chip('data-fa', 1, t('untilToday'), !pf.all)}</div>
    <div class="plist">${items.length ? items.map(({ k, b }) => { const lb = labelOf(b.lb); return `<div class="pit" style="${lb ? `border-left-color:${lb.c}` : ''}"><button class="pck" data-done="${b.id}" data-k="${k}"></button><span class="ptx" data-open="${k}">${b.pr ? `<b class="pri p${b.pr}">${PRI[b.pr]}</b> ` : ''}${esc(b.x)}<small>${esc(cap(fmtD(k, { weekday: 'short', day: 'numeric', month: 'short' }).replace('.', '')))}${k < today ? ' · ⚠' : ''}</small></span></div>`; }).join('') : `<div class="empty2">${esc(t('noPending'))}</div>`}</div>`;
}
$('#pgBody').addEventListener('click', e => {
  const g = e.target.closest.bind(e.target);
  if (g('[data-fl]')) { pf.lb = g('[data-fl]').dataset.fl; return rerenderPage(); }
  if (g('[data-fp]')) { pf.pr = +g('[data-fp]').dataset.fp; return rerenderPage(); }
  if (g('[data-fa]')) { pf.all = !pf.all; return rerenderPage(); }
  const dn = g('[data-done]'); if (dn) { const b = (db.days[dn.dataset.k] || []).find(x => x.id === dn.dataset.done); if (b) { b.d = true; flush(); } return rerenderPage(); }
  const op = g('[data-open]'); if (op) { const k = op.dataset.open; closePage(); view = k; renderWeek(); openEditor(k); }
});

/* ---------- hábitos y metas ---------- */
const weekDays = k => { const s = weekStartOf(k); return [...Array(7)].map((_, i) => ymd(addDays(s, i))); };
function streakOf(h) { let d = new Date(); let n = 0; if (!h.log[ymd(d)]) d = addDays(d, -1); while (h.log[ymd(d)]) { n++; d = addDays(d, -1); } return n; }
function pageHabits() { openPage(t('habits'), renderHabits); }
function renderHabits(body) {
  const days = weekDays(todayStr()); const today = todayStr();
  const wn = days.map(k => cap(fmtD(k, { weekday: 'narrow' })));
  body.innerHTML = (db.habits.length ? db.habits.map(h => {
    const done = days.filter(k => h.log[k]).length; const pct = Math.min(100, Math.round(done / h.goal * 100));
    return `<div class="hcard" style="--c:${h.c}"><div class="htop"><b>${esc(h.n)}</b><span>🔥 ${streakOf(h)} ${esc(t('streak'))}</span><button class="hedit" data-hedit="${h.id}">✎</button></div>
      <div class="hbar"><i style="width:${pct}%"></i></div><small>${done}/${h.goal} ${esc(t('thisWeek'))}${done >= h.goal ? ' ✅' : ''}</small>
      <div class="hdays">${days.map((k, i) => `<button class="hd ${h.log[k] ? 'on' : ''} ${k === today ? 'now' : ''}" data-h="${h.id}" data-k="${k}" ${k > today ? 'disabled' : ''}><small>${wn[i]}</small>${h.log[k] ? '✓' : fmtD(k, { day: 'numeric' })}</button>`).join('')}</div></div>`;
  }).join('') : `<div class="empty2">${esc(t('noHabits'))}</div>`) + `<div class="plist"><button class="addb" id="habNew">${esc(t('newHabit'))}</button></div>`;
}
function editHabit(h) {
  const isNew = !h; h = h || { id: uid(), n: '', goal: 5, c: COLORS[0], log: {} }; const m = $('#modal'); m.hidden = false; let col = h.c;
  m.innerHTML = `<form class="mcard"><h3>${esc(t(isNew ? 'newHabit' : 'editHabit').replace('＋ ', ''))}</h3><label>${esc(t('habitName'))}</label><input name="n" value="${esc(h.n)}" maxlength="60" required autocomplete="off">
    <label>${esc(t('goalWeek'))}</label><select name="g">${[1, 2, 3, 4, 5, 6, 7].map(i => `<option ${h.goal === i ? 'selected' : ''}>${i}</option>`).join('')}</select>
    <label>${esc(t('color'))}</label><div class="chips">${COLORS.map(c => `<button type="button" class="cdot ${c === col ? 'on' : ''}" data-c="${c}" style="background:${c}"></button>`).join('')}</div>
    <div class="two"><button type="button" class="alt" data-a="cancel">${esc(t('cancel'))}</button><button type="submit">${esc(t('save'))}</button></div>
    ${isNew ? '' : `<button type="button" class="danger" data-a="del">${esc(t('habitDel'))}</button>`}</form>`;
  const f = $('form', m);
  f.onclick = e => { const c = e.target.dataset.c; if (c) { col = c; f.querySelectorAll('.cdot').forEach(x => x.classList.toggle('on', x.dataset.c === c)); } const a = e.target.dataset.a; if (a === 'cancel') m.hidden = true; if (a === 'del' && confirm(t('delConfirm'))) { db.habits = db.habits.filter(x => x.id !== h.id); m.hidden = true; flush(); rerenderPage(); } };
  f.onsubmit = e => { e.preventDefault(); h.n = f.elements.n.value.trim(); h.goal = +f.elements.g.value; h.c = col; if (isNew) db.habits.push(h); m.hidden = true; flush(); rerenderPage(); };
}
$('#pgBody').addEventListener('click', e => {
  const hd = e.target.closest('.hd'); if (hd && !hd.disabled) { const h = db.habits.find(x => x.id === hd.dataset.h); if (h.log[hd.dataset.k]) delete h.log[hd.dataset.k]; else h.log[hd.dataset.k] = 1; flush(); return rerenderPage(); }
  const he = e.target.closest('[data-hedit]'); if (he) return editHabit(db.habits.find(x => x.id === he.dataset.hedit));
  if (e.target.id === 'habNew') editHabit(null);
});

/* ---------- resumen semanal ---------- */
let sumView = null, sumText = '';
function pageSummary() { sumView = view; openPage(t('summary'), renderSummary, `<button class="txt" data-sh="wa">WhatsApp</button><button class="txt" data-sh="share">⤴</button>`); }
function renderSummary(body) {
  const days = weekDays(sumView); const stats = days.map(k => { const td = allItems(k).filter(b => b.t === 'todo'); return { k, n: td.length, d: td.filter(b => b.d).length, td }; });
  const N = stats.reduce((a, s) => a + s.n, 0), D = stats.reduce((a, s) => a + s.d, 0); const pct = N ? Math.round(D / N * 100) : 0;
  const byL = {}; stats.forEach(s => s.td.forEach(b => { const k = b.lb || ''; (byL[k] ||= { n: 0, d: 0 }); byL[k].n++; if (b.d) byL[k].d++; }));
  const pend = stats.flatMap(s => s.td.filter(b => !b.d).map(b => ({ k: s.k, b })));
  const pm = db.pomo.filter(p => days.includes(p.d)); const pmin = pm.reduce((a, p) => a + p.m, 0);
  const hab = db.habits.map(h => ({ h, n: days.filter(k => h.log[k]).length }));
  const max = Math.max(1, ...stats.map(s => s.n)); const range = `${fmtD(days[0], { day: 'numeric', month: 'short' })} – ${fmtD(days[6], { day: 'numeric', month: 'short', year: 'numeric' })}`.replace(/\./g, '');
  body.innerHTML = `<div class="snav"><button data-sn="-1">‹</button><b>${esc(range)}</b><button data-sn="1">›</button></div>
   <div class="sring"><div class="ring" style="--p:${pct}"><b>${pct}%</b></div><div><b>${D}/${N}</b> ${esc(t('tasks'))}<br><small>${esc(t('done2'))}</small></div></div>
   <h4>${esc(t('byDay'))}</h4><div class="sbars">${stats.map(s => `<div class="sb"><div class="sbt" style="height:${s.n / max * 70}px"><i style="height:${s.n ? s.d / s.n * 100 : 0}%"></i></div><small>${esc(cap(fmtD(s.k, { weekday: 'narrow' })))}</small><em>${s.d}/${s.n}</em></div>`).join('')}</div>
   ${Object.keys(byL).length ? `<h4>${esc(t('byLabel'))}</h4>${Object.entries(byL).map(([k, v]) => { const l = labelOf(k); return `<div class="lrow"><span class="ldot" style="background:${l ? l.c : '#999'}"></span>${esc(l ? l.n : t('noLabel'))}<span class="grow"></span>${v.d}/${v.n}</div>`; }).join('')}` : ''}
   ${hab.length ? `<h4>${esc(t('habitsW'))}</h4>${hab.map(({ h, n }) => `<div class="lrow"><span class="ldot" style="background:${h.c}"></span>${esc(h.n)}<span class="grow"></span>${n}/${h.goal}${n >= h.goal ? ' ✅' : ''}</div>`).join('')}` : ''}
   <h4>${esc(t('focus'))}</h4><div class="lrow">⏱ ${pm.length} ${esc(t('sessions'))}<span class="grow"></span>${pmin} min</div>
   ${pend.length ? `<h4>${esc(t('pending'))} (${pend.length})</h4>${pend.slice(0, 12).map(({ k, b }) => `<div class="lrow">☐ ${esc(b.x)}<span class="grow"></span><small>${esc(fmtD(k, { weekday: 'short', day: 'numeric' }).replace('.', ''))}</small></div>`).join('')}` : ''}`;
  sumText = `📒 ${t('summary')} · ${range}\n✅ ${D}/${N} ${t('tasks')} (${pct}%)\n⏱ ${pm.length} ${t('sessions')} · ${pmin} min` + (hab.length ? '\n🔥 ' + hab.map(x => `${x.h.n} ${x.n}/${x.h.goal}`).join(' · ') : '') + (pend.length ? '\n\n' + t('pending') + ':\n' + pend.slice(0, 12).map(x => '☐ ' + x.b.x).join('\n') : '');
}
$('#pgBody').addEventListener('click', e => { const s = e.target.closest('[data-sn]'); if (s) { sumView = ymd(addDays(parse(sumView), +s.dataset.sn * 7)); rerenderPage(); } });
$('#pgAct').addEventListener('click', e => {
  const b = e.target.closest('[data-sh]'); if (!b) return;
  if (b.dataset.sh === 'wa') window.open('https://wa.me/?text=' + encodeURIComponent(sumText), '_blank');
  else if (navigator.share) navigator.share({ text: sumText }).catch(() => {}); else navigator.clipboard?.writeText(sumText).then(() => toast(t('copied')));
});

/* ---------- Pomodoro ---------- */
const PS_KEY = 'cuaderno.pomo';
const pomoD = () => ({ work: 25, short: 5, long: 15, ...(db.settings.pomoD || {}) });
let ps = (() => { try { return JSON.parse(localStorage.getItem(PS_KEY)) || null; } catch (e) { return null; } })() || { mode: 'work', running: false, endAt: 0, left: 25 * 60000, task: '' };
const psSave = () => localStorage.setItem(PS_KEY, JSON.stringify(ps));
const remain = () => ps.running ? Math.max(0, ps.endAt - Date.now()) : ps.left;
const mmss = ms => { const s = Math.ceil(ms / 1000); return `${pad(Math.floor(s / 60))}:${pad(s % 60)}`; };
function pomoComplete() {
  const d = pomoD(); const wasWork = ps.mode === 'work';
  if (wasWork) { db.pomo.push({ d: todayStr(), m: d.work, x: ps.task, ts: Date.now() }); flush(); }
  const nWork = db.pomo.filter(p => p.d === todayStr()).length;
  notify(wasWork ? t('pomoDone') : t('breakDone'), ps.task || '', 'pomo');
  ps.mode = wasWork ? (nWork % 4 === 0 ? 'long' : 'short') : 'work'; ps.running = false; ps.left = d[ps.mode] * 60000; psSave(); pomoUI();
}
function pomoUI() {
  const chip = $('#pomoChip'); if (ps.running) { chip.hidden = false; chip.textContent = '⏱ ' + mmss(remain()); } else chip.hidden = true;
  const tEl = $('#pomoTime'); if (tEl) { tEl.textContent = mmss(remain()); $('#pomoGo').textContent = ps.running ? t('pause') : (remain() < pomoD()[ps.mode] * 60000 ? t('resume') : t('start')); document.querySelectorAll('.pmode').forEach(b => b.classList.toggle('on', b.dataset.pm === ps.mode)); }
}
setInterval(() => { if (ps.running && Date.now() >= ps.endAt) pomoComplete(); else if (ps.running || $('#pomoTime')) pomoUI(); }, 500);
$('#pomoChip').onclick = pagePomo;
function pagePomo() { openPage(t('pomodoro'), renderPomo); }
function renderPomo(body) {
  const d = pomoD(); const today = todayStr(); const tasks = (db.days[today] || []).filter(b => b.t === 'todo' && !b.d && b.x.trim());
  const nToday = db.pomo.filter(p => p.d === today);
  body.innerHTML = `<div class="pomo"><div class="pmodes">${['work', 'short', 'long'].map(m => `<button class="pmode" data-pm="${m}">${esc(t(m))}</button>`).join('')}</div>
    <div id="pomoTime"></div>
    <div class="pbtn"><button id="pomoGo" class="pbig"></button><button id="pomoReset" class="alt pbig">${esc(t('reset'))}</button></div>
    <label>${esc(t('taskL'))}</label><select id="pomoTask"><option value="">${esc(t('noTask'))}</option>${tasks.map(b => `<option ${ps.task === b.x ? 'selected' : ''}>${esc(b.x)}</option>`).join('')}</select>
    <p class="psess">${esc(t('todaySess'))}: <b>${nToday.length}</b> · ${nToday.reduce((a, p) => a + p.m, 0)} min</p>
    <div class="pdur">${['work', 'short', 'long'].map(m => `<div><label>${esc(t('min' + cap(m)))}</label><input type="number" min="1" max="120" data-pd="${m}" value="${d[m]}"></div>`).join('')}</div></div>`;
  pomoUI();
}
document.addEventListener('click', e => {
  if (e.target.id === 'pomoGo') { if (ps.running) { ps.left = remain(); ps.running = false; } else { ps.endAt = Date.now() + ps.left; ps.running = true; if ('Notification' in window && Notification.permission === 'default') askNotifPermission(); } psSave(); pomoUI(); }
  if (e.target.id === 'pomoReset') { ps.running = false; ps.left = pomoD()[ps.mode] * 60000; psSave(); pomoUI(); }
  const pm = e.target.closest('.pmode'); if (pm) { ps.mode = pm.dataset.pm; ps.running = false; ps.left = pomoD()[ps.mode] * 60000; psSave(); pomoUI(); }
});
document.addEventListener('change', e => {
  if (e.target.id === 'pomoTask') { ps.task = e.target.value; psSave(); }
  if (e.target.dataset.pd) { db.settings.pomoD = { ...pomoD(), [e.target.dataset.pd]: Math.max(1, +e.target.value || 25) }; flush(); if (!ps.running && ps.mode === e.target.dataset.pd) { ps.left = pomoD()[ps.mode] * 60000; psSave(); pomoUI(); } }
});

/* ---------- etiquetas ---------- */
function renderLabelsManager() {
  $('#setTitle').textContent = t('labels');
  $('#setBody').innerHTML = `<div class="grp">${db.labels.map(l => `<button class="item" data-lid="${l.id}"><span><span class="ldot big" style="background:${l.c}"></span> ${esc(l.n)}</span><span class="v">›</span></button>`).join('')}</div><div class="grp"><button class="item" id="lbNew" style="color:#b794ff">${esc(t('newLabel'))}</button></div>`;
}
function editLabel(l) {
  const isNew = !l; l = l || { id: uid(), n: '', c: COLORS[0] }; let col = l.c; const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<form class="mcard"><h3>${esc(t('label'))}</h3><label>${esc(t('labelName'))}</label><input name="n" value="${esc(l.n)}" maxlength="30" required autocomplete="off">
    <label>${esc(t('color'))}</label><div class="chips">${COLORS.map(c => `<button type="button" class="cdot ${c === col ? 'on' : ''}" data-c="${c}" style="background:${c}"></button>`).join('')}</div>
    <div class="two"><button type="button" class="alt" data-a="cancel">${esc(t('cancel'))}</button><button type="submit">${esc(t('save'))}</button></div>${isNew ? '' : `<button type="button" class="danger" data-a="del">${esc(t('del'))}</button>`}</form>`;
  const f = $('form', m);
  f.onclick = e => { const c = e.target.dataset.c; if (c) { col = c; f.querySelectorAll('.cdot').forEach(x => x.classList.toggle('on', x.dataset.c === c)); } const a = e.target.dataset.a; if (a === 'cancel') m.hidden = true; if (a === 'del') { db.labels = db.labels.filter(x => x.id !== l.id); m.hidden = true; flush(); renderSettings(); } };
  f.onsubmit = e => { e.preventDefault(); l.n = f.elements.n.value.trim(); l.c = col; if (isNew) db.labels.push(l); m.hidden = true; flush(); renderSettings(); };
}

/* ---------- PDF (generador propio, sin librerías) ---------- */
function pdfLines(from, to) {
  const out = []; let k = from;
  while (k <= to) {
    const it = allItems(k).sort((a, b) => (a.tm || '99').localeCompare(b.tm || '99'));
    if (it.length) {
      out.push({ h: cap(fmtD(k, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })) });
      it.forEach(b => { const lb = labelOf(b.lb); const mark = b.t === 'todo' ? (b.d ? '[x] ' : '[ ] ') : b.t === 'bullet' ? '- ' : (b.d ? '[x] ' : ''); out.push({ p: `${b.tm ? b.tm + '  ' : ''}${mark}${b.x}${b.pr ? ' ' + PRI[b.pr] : ''}${lb ? '  #' + lb.n : ''}${b.rp ? '  (rep.)' : ''}` }); });
    }
    k = ymd(addDays(parse(k), 1));
  }
  return out;
}
function buildPDF(title, lines) {
  const W = 595, H = 842, M = 50; const pages = []; let cur = [], y = H - M;
  const enc = s => [...s].map(c => { const n = c.charCodeAt(0); return n >= 32 && n < 256 ? (c === '(' || c === ')' || c === '\\' ? '\\' + c : c) : (n === 8211 || n === 8212 ? '-' : n === 8226 ? '-' : '?'); }).join('');
  const newPage = () => { pages.push(cur); cur = []; y = H - M; };
  const put = (text, size, bold, ind) => {
    const maxc = Math.floor((W - 2 * M - ind) / (size * (bold ? 0.56 : 0.5))); const words = text.split(/\s+/); let ln = '';
    const flush1 = l => { if (y < M + size) newPage(); cur.push(`BT /F${bold ? 2 : 1} ${size} Tf ${M + ind} ${y.toFixed(1)} Td (${enc(l)}) Tj ET`); y -= size * 1.5; };
    for (const w of words) { if ((ln + ' ' + w).trim().length > maxc && ln) { flush1(ln); ln = '      ' + w; } else ln = (ln + ' ' + w).trim(); }
    if (ln) flush1(ln);
  };
  put(title, 18, true, 0); y -= 6;
  lines.forEach(l => { if (l.h) { y -= 8; if (y < M + 60) newPage(); put(l.h, 12, true, 0); cur.push(`0.75 G ${M} ${(y + 8).toFixed(1)} m ${W - M} ${(y + 8).toFixed(1)} l S`); y -= 2; } else put(l.p, 10.5, false, 12); });
  pages.push(cur);
  const objs = []; const add = s => objs.push(s) && objs.length;
  add('<< /Type /Catalog /Pages 2 0 R >>'); add(''); add('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>'); add('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>');
  const kids = [];
  pages.forEach(p => { const body = p.join('\n'); const c = add(`<< /Length ${body.length} >>\nstream\n${body}\nendstream`); const pg = add(`<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${W} ${H}] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents ${c} 0 R >>`); kids.push(pg + ' 0 R'); });
  objs[1] = `<< /Type /Pages /Kids [${kids.join(' ')}] /Count ${kids.length} >>`;
  let out = '%PDF-1.4\n'; const off = [];
  objs.forEach((o, i) => { off.push(out.length); out += `${i + 1} 0 obj\n${o}\nendobj\n`; });
  const xr = out.length; out += `xref\n0 ${objs.length + 1}\n0000000000 65535 f \n` + off.map(o => String(o).padStart(10, '0') + ' 00000 n \n').join('') + `trailer\n<< /Size ${objs.length + 1} /Root 1 0 R >>\nstartxref\n${xr}\n%%EOF`;
  const u = new Uint8Array(out.length); for (let i = 0; i < out.length; i++) u[i] = out.charCodeAt(i) & 255; return new Blob([u], { type: 'application/pdf' });
}
function pagePdf() {
  openPage(t('pdf'), body => {
    const w = weekDays(view); const d = parse(view); const m1 = ymd(new Date(d.getFullYear(), d.getMonth(), 1)), m2 = ymd(new Date(d.getFullYear(), d.getMonth() + 1, 0));
    body.innerHTML = `<form id="pdfF" class="pdfform"><label>${esc(t('range'))}</label><select name="r"><option value="w">${esc(t('rWeek'))}</option><option value="m">${esc(t('rMonth'))}</option><option value="c">${esc(t('rCustom'))}</option></select>
      <div id="pdfC" hidden><label>${esc(t('from'))}</label><input type="date" name="a" value="${w[0]}"><label>${esc(t('to'))}</label><input type="date" name="b" value="${w[6]}"></div>
      <div class="pbtn"><button type="submit" class="pbig" data-go="dl">${esc(t('makePdf'))}</button>${navigator.canShare ? `<button type="submit" class="pbig alt" data-go="sh">${esc(t('sharePdf'))}</button>` : ''}</div></form>`;
    const f = $('#pdfF'); f.elements.r.onchange = () => $('#pdfC').hidden = f.elements.r.value !== 'c';
    let go = 'dl'; f.onclick = e => { if (e.target.dataset.go) go = e.target.dataset.go; };
    f.onsubmit = async e => {
      e.preventDefault(); const r = f.elements.r.value; const a = r === 'w' ? w[0] : r === 'm' ? m1 : f.elements.a.value, b = r === 'w' ? w[6] : r === 'm' ? m2 : f.elements.b.value;
      if (!a || !b || a > b) return; const lines = pdfLines(a, b); if (!lines.length) return toast(t('pdfEmpty'));
      const blob = buildPDF(`Cuaderno · ${fmtD(a, { day: 'numeric', month: 'short' })} – ${fmtD(b, { day: 'numeric', month: 'short', year: 'numeric' })}`.replace(/\./g, ''), lines); const name = `cuaderno-${a}_${b}.pdf`;
      const file = new File([blob], name, { type: 'application/pdf' });
      if (go === 'sh' && navigator.canShare && navigator.canShare({ files: [file] })) { try { await navigator.share({ files: [file], title: name }); } catch (err) {} return; }
      const u = URL.createObjectURL(blob); const l = document.createElement('a'); l.href = u; l.download = name; document.body.appendChild(l); l.click(); l.remove(); setTimeout(() => URL.revokeObjectURL(u), 3000); toast(t('pdfDone'));
    };
  });
}

/* ---------- importar .ics ---------- */
function pageIcs() {
  const m = $('#modal'); m.hidden = false; m.innerHTML = `<div class="mcard"><h3>${esc(t('icsImp'))}</h3><p class="note" style="font-size:14px">${esc(t('icsHint'))}</p><div class="two"><button class="alt" data-a="c">${esc(t('cancel'))}</button><button data-a="go">${esc(t('icsChoose'))}</button></div></div>`;
  m.onclick = e => { if (e.target === m || e.target.dataset.a === 'c') m.hidden = true; if (e.target.dataset.a === 'go') { m.hidden = true; $('#icsIn').click(); } };
}
const icsUn = v => (v || '').replace(/\\[nN]/g, ' ').replace(/\\([,;\\])/g, '$1').trim();
function icsDate(v) {
  const m = (v || '').match(/^(\d{4})(\d{2})(\d{2})(?:T(\d{2})(\d{2})(\d{2})?(Z)?)?$/); if (!m) return null;
  if (!m[4]) return { key: `${m[1]}-${m[2]}-${m[3]}`, tm: '' };
  if (m[7]) { const d = new Date(Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5])); return { key: ymd(d), tm: pad(d.getHours()) + ':' + pad(d.getMinutes()) }; }
  return { key: `${m[1]}-${m[2]}-${m[3]}`, tm: `${m[4]}:${m[5]}` };
}
function importICS(text) {
  const lines = text.replace(/\r?\n[ \t]/g, '').split(/\r?\n/); const evs = []; let cur = null;
  for (const ln of lines) { if (ln === 'BEGIN:VEVENT') cur = {}; else if (ln === 'END:VEVENT') { if (cur) evs.push(cur); cur = null; } else if (cur) { const i = ln.indexOf(':'); if (i > 0) { const nm = ln.slice(0, i).split(';')[0].toUpperCase(); (cur[nm] ||= []).push(ln.slice(i + 1)); } } }
  let nEv = 0; const WD = { SU: 0, MO: 1, TU: 2, WE: 3, TH: 4, FR: 5, SA: 6 };
  evs.forEach(ev => {
    const st = icsDate(ev.DTSTART?.[0]); if (!st) return; const x = icsUn(ev.SUMMARY?.[0]) || '(sin título)'; const uidv = ev.UID?.[0] || x + st.key; const en = icsDate(ev.DTEND?.[0]);
    const rr = {}; (ev.RRULE?.[0] || '').split(';').forEach(p => { const [k, v] = p.split('='); if (k) rr[k] = v; });
    if (['DAILY', 'WEEKLY', 'MONTHLY', 'YEARLY'].includes(rr.FREQ)) {
      const f = rr.FREQ.toLowerCase(); const n = Math.max(1, +rr.INTERVAL || 1); let until = rr.UNTIL ? (icsDate(rr.UNTIL)?.key || '') : '';
      if (!until && rr.COUNT) { const c = Math.max(1, +rr.COUNT) - 1; const d = parse(st.key); if (f === 'daily') d.setDate(d.getDate() + c * n); else if (f === 'weekly') d.setDate(d.getDate() + c * 7 * n); else if (f === 'monthly') d.setMonth(d.getMonth() + c * n); else d.setFullYear(d.getFullYear() + c * n); until = ymd(d); }
      const skip = (ev.EXDATE || []).flatMap(v => v.split(',')).map(v => icsDate(v)?.key).filter(Boolean);
      const bydays = f === 'weekly' && rr.BYDAY ? rr.BYDAY.split(',').map(s => WD[s.slice(-2)]).filter(v => v !== undefined) : [parse(st.key).getDay()];
      bydays.forEach(wd => {
        const tag = uidv + '#' + wd; if (db.rec.some(r => r.ics === tag)) return; const d = parse(st.key); while (f === 'weekly' && d.getDay() !== wd) d.setDate(d.getDate() + 1);
        db.rec.push({ id: uid(), ics: tag, t: 'event', x, tm: st.tm, al: null, lb: null, pr: 0, start: ymd(d), f, n, until, skip, done: {} }); nEv++;
      });
    } else {
      const last = en && en.key > st.key ? (en.tm ? en.key : ymd(addDays(parse(en.key), -1))) : st.key; let k = st.key, c = 0;
      while (k <= last && c++ < 60) { const tag = uidv + '|' + k; const arr = (db.days[k] ||= []); if (!arr.some(b => b.u === tag)) { const nb = newBlock('event', x); nb.tm = k === st.key ? st.tm : ''; nb.u = tag; if (arr.length === 1 && !arr[0].x.trim()) arr.length = 0; arr.push(nb); nEv++; } k = ymd(addDays(parse(k), 1)); }
    }
  });
  flush(); renderWeek(); toast(nEv ? `${t('icsDone')}: ${nEv}` : t('icsNone'), 3000);
}
$('#icsIn').addEventListener('change', async e => { const f = e.target.files[0]; e.target.value = ''; if (f) importICS(await f.text()); });

/* ---------- adjuntos: fotos, enlaces y notas de voz (IndexedDB) ---------- */
const idbOpen = () => new Promise((res, rej) => { const r = indexedDB.open('cuaderno-files', 1); r.onupgradeneeded = () => r.result.createObjectStore('f'); r.onsuccess = () => res(r.result); r.onerror = () => rej(r.error); });
const idbOp = async (mode, fn) => { const d = await idbOpen(); return new Promise((res, rej) => { const tx = d.transaction('f', mode); const rq = fn(tx.objectStore('f')); tx.oncomplete = () => res(rq && rq.result); tx.onerror = () => rej(tx.error); }); };
const filePut = (id, blob) => idbOp('readwrite', s => s.put(blob, id));
const fileGet = id => idbOp('readonly', s => s.get(id));
const fileDel = id => idbOp('readwrite', s => s.delete(id));
async function renderAtts() {
  const box = $('#atts'); if (!ed || ed.key === 'notes') { box.hidden = true; return; }
  const list = db.atts[ed.key] || []; box.hidden = !list.length; if (!list.length) { box.innerHTML = ''; return; }
  box.innerHTML = list.map(a => `<div class="att" data-id="${a.id}">${a.k === 'img' ? '<img alt="">' : a.k === 'audio' ? '<audio controls></audio>' : `<a href="${esc(a.u)}" target="_blank" rel="noopener">🔗 ${esc(a.n)}</a>`}<button class="adel" data-del="${a.id}">✕</button></div>`).join('');
  for (const a of list) { if (a.k === 'link') continue; const blob = await fileGet(a.id).catch(() => null); const el = $(`.att[data-id="${a.id}"] ${a.k === 'img' ? 'img' : 'audio'}`, box); if (blob && el) el.src = URL.createObjectURL(blob); }
}
$('#atts').addEventListener('click', async e => {
  const d = e.target.dataset.del; if (!d || !confirm(t('delConfirm'))) return; const l = db.atts[ed.key]; const a = l.find(x => x.id === d); if (a && a.k !== 'link') await fileDel(a.id);
  db.atts[ed.key] = l.filter(x => x.id !== d); if (!db.atts[ed.key].length) delete db.atts[ed.key]; flush(); renderAtts();
});
const addAtt = (a) => { (db.atts[ed.key] ||= []).push(a); flush(); renderAtts(); };
async function compressImage(file) {
  const bmp = await createImageBitmap(file); const sc = Math.min(1, 1280 / Math.max(bmp.width, bmp.height)); const c = document.createElement('canvas'); c.width = Math.round(bmp.width * sc); c.height = Math.round(bmp.height * sc);
  c.getContext('2d').drawImage(bmp, 0, 0, c.width, c.height); return new Promise(r => c.toBlob(r, 'image/jpeg', 0.82));
}
$('#photoIn').addEventListener('change', async e => {
  const f = e.target.files[0]; e.target.value = ''; if (!f || !ed) return;
  try { const blob = await compressImage(f); const id = uid() + uid(); await filePut(id, blob); addAtt({ id, k: 'img', n: f.name }); } catch (err) { toast(t('badFile')); }
});
let recSt = null;
async function voiceNote() {
  let stream; try { stream = await navigator.mediaDevices.getUserMedia({ audio: true }); } catch (e) { return toast(t('noMic')); }
  const mr = new MediaRecorder(stream); const chunks = []; let t0 = Date.now(); const m = $('#modal'); m.hidden = false; recSt = mr;
  m.innerHTML = `<div class="mcard"><h3>🎙 ${esc(t('rec'))}</h3><div id="recT" class="bigt">00:00</div><div class="two"><button class="alt" data-a="x">${esc(t('cancelRec'))}</button><button data-a="s">${esc(t('stopSave'))}</button></div></div>`;
  const iv = setInterval(() => { const s = Math.floor((Date.now() - t0) / 1000); const el = $('#recT'); if (el) el.textContent = `${pad(Math.floor(s / 60))}:${pad(s % 60)}`; }, 500);
  let keep = false; mr.ondataavailable = e => chunks.push(e.data);
  mr.onstop = async () => { clearInterval(iv); stream.getTracks().forEach(tk => tk.stop()); m.hidden = true; if (!keep || !ed) return; const blob = new Blob(chunks, { type: mr.mimeType || 'audio/webm' }); const id = uid() + uid(); await filePut(id, blob); addAtt({ id, k: 'audio', n: t('attVoice') }); };
  m.onclick = e => { const a = e.target.dataset.a; if (a === 's') { keep = true; mr.stop(); } if (a === 'x') { keep = false; mr.stop(); } };
  mr.start();
}
async function filesToExport() {
  const out = {}; for (const [k, list] of Object.entries(db.atts)) for (const a of list) { if (a.k === 'link') continue; const blob = await fileGet(a.id).catch(() => null); if (!blob) continue; out[a.id] = { type: blob.type, data: await new Promise(r => { const fr = new FileReader(); fr.onload = () => r(fr.result); fr.readAsDataURL(blob); }) }; }
  return out;
}
async function restoreFiles(files) { for (const [id, f] of Object.entries(files)) { const blob = await (await fetch(f.data)).blob(); await filePut(id, blob); } }
async function exportData() {
  flush(); const copy = { ...db, settings: { ...db.settings, pin: null } }; copy._files = await filesToExport();
  const blob = new Blob([JSON.stringify(copy)], { type: 'application/json' }); const a = document.createElement('a');
  a.href = URL.createObjectURL(blob); a.download = `cuaderno-${todayStr()}.json`; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 2000); toast(t('exported'));
}

/* ---------- dictado por voz ---------- */
function parseDictation(raw) {
  let s = raw.trim(), type = 'text', tm = '';
  const m = s.match(/^(tarea|pendiente|to-?do|evento|event|recordatorio)[:,]?\s+/i); if (m) { type = /^(evento|event|recordatorio)/i.test(m[1]) ? 'event' : 'todo'; s = s.slice(m[0].length); }
  const conv = (h, mi, ap) => { h = +h; ap = (ap || '').toLowerCase().replace(/[.\s]/g, ''); if (/^(pm|delatarde|delanoche)$/.test(ap) && h < 12) h += 12; if (/^(am|delamañana)$/.test(ap) && h === 12) h = 0; return pad(h) + ':' + pad(+mi || 0); };
  let r = s.match(/\b(?:a las|a la|at)\s+(\d{1,2})(?::(\d{2}))?\s*(a\.?\s?m\.?|p\.?\s?m\.?|de la mañana|de la tarde|de la noche)?/i) || s.match(/\b(\d{1,2})(?::(\d{2}))?\s*(a\.?\s?m\.?|p\.?\s?m\.?)(?=\s|$|[.,])/i);
  if (r) { tm = conv(r[1], r[2], r[3]); s = (s.slice(0, r.index) + s.slice(r.index + r[0].length)).replace(/\s{2,}/g, ' ').replace(/^[,\s]+|[,\s]+$/g, ''); if (type === 'text') type = 'event'; }
  return { type, tm, x: cap(s) };
}
function insertBlock(nb) {
  const bl = blocksOf(ed.key); const cur = curB();
  if (cur && !cur.rid && !cur.x.trim() && cur.t === 'text') { Object.assign(cur, { t: nb.t, x: nb.x, tm: nb.tm }); renderRows(); return focusRow(cur.id); }
  const i = cur && !cur.rid ? bl.indexOf(cur) : bl.length - 1; bl.splice(i + 1, 0, nb); renderRows(); focusRow(nb.id);
}
function dictate() {
  const SR = window.SpeechRecognition || window.webkitSpeechRecognition; if (!SR) return toast(t('noSpeech'));
  const r = new SR(); r.lang = db.settings.lang === 'en' ? 'en-US' : 'es-CO'; r.interimResults = false; r.maxAlternatives = 1; toast(t('listening'), 9000);
  r.onresult = e => { const p = parseDictation(e.results[0][0].transcript); const nb = newBlock(p.type, p.x); nb.tm = p.tm; $('#toast').hidden = true; insertBlock(nb); save(); };
  r.onerror = () => { $('#toast').hidden = true; toast(t('noMic')); }; r.onend = () => {}; try { r.start(); } catch (e) {}
}

/* ---------- plantillas ---------- */
window.p3AddItems = () => ed.key === 'notes' ? '' : `<div class="popsep"></div>
  <button class="opt" data-x="dictate"><i>🎤</i>${esc(t('dictate'))}</button>
  <button class="opt" data-x="photo"><i>🖼</i>${esc(t('attPhoto'))}</button><button class="opt" data-x="link"><i>🔗</i>${esc(t('attLink'))}</button><button class="opt" data-x="voice"><i>🎙</i>${esc(t('attVoice'))}</button>
  <button class="opt" data-x="tplIns"><i>📋</i>${esc(t('tplInsert'))}</button><button class="opt" data-x="tplSave"><i>💾</i>${esc(t('tplSave'))}</button>`;
window.p3Extra = name => {
  if (name === 'dictate') dictate();
  if (name === 'photo') $('#photoIn').click();
  if (name === 'voice') voiceNote();
  if (name === 'link') { const u = (prompt(t('linkUrl'), 'https://') || '').trim(); if (/^https?:\/\/\S+/i.test(u)) addAtt({ id: uid(), k: 'link', n: u.replace(/^https?:\/\//, '').slice(0, 40), u }); }
  if (name === 'tplSave') {
    const bl = blocksOf(ed.key).filter(b => b.x.trim()); const oc = ed.occ.filter(b => b.x.trim()); if (!bl.length && !oc.length) return toast(t('tplEmpty'));
    const n = (prompt(t('tplName')) || '').trim(); if (!n) return;
    db.templates.push({ id: uid(), n, blocks: [...oc, ...bl].map(b => ({ t: b.t, x: b.x, tm: b.tm, al: b.al, lb: b.lb, pr: b.pr })) }); flush(); toast(t('tplSaved'));
  }
  if (name === 'tplIns') {
    const m = $('#modal'); m.hidden = false;
    m.innerHTML = `<div class="mcard menu"><h3>${esc(t('tplInsert'))}</h3>${db.templates.length ? db.templates.map(p => `<div class="trow"><button class="mi" data-tp="${p.id}"><span>📋</span>${esc(p.n)} <small>${p.blocks.length}</small></button><button class="adel2" data-td="${p.id}">✕</button></div>`).join('') : `<p class="note">${esc(t('tplNone'))}</p>`}</div>`;
    m.onclick = e => {
      if (e.target === m) m.hidden = true; const td = e.target.dataset.td; if (td && confirm(t('delConfirm'))) { db.templates = db.templates.filter(p => p.id !== td); flush(); return window.p3Extra('tplIns'); }
      const b = e.target.closest('[data-tp]'); if (!b) return; const p = db.templates.find(x => x.id === b.dataset.tp); m.hidden = true;
      const bl = blocksOf(ed.key); if (bl.length === 1 && !bl[0].x.trim()) bl.length = 0; p.blocks.forEach(x => bl.push({ ...newBlock(x.t, x.x), tm: x.tm || '', al: x.al ?? null, lb: x.lb || null, pr: x.pr || 0 })); if (!bl.length) bl.push(newBlock()); renderRows(); save();
    };
  }
};

/* ---------- pasar pendientes a hoy ---------- */
function carryOver() {
  if (!db.settings.carry) return; const today = todayStr(); if (db.settings.lastCarry === today) return; db.settings.lastCarry = today; let n = 0; const keys = Object.keys(db.days).filter(k => k < today && dayNum(today) - dayNum(k) <= 14);
  keys.forEach(k => { const keep = []; db.days[k].forEach(b => { if (b.t === 'todo' && !b.d && b.x.trim() && !b.rid) { (db.days[today] ||= []).push({ ...b, tm: b.tm, al: null }); n++; } else keep.push(b); }); if (keep.length) db.days[k] = keep; else delete db.days[k]; });
  flush(); if (n) { renderWeek(); toast(`↪ ${n} ${t('carried')}`, 3500); }
}
document.addEventListener('visibilitychange', () => { if (!document.hidden && !ed) carryOver(); });

/* ---------- arrastrar líneas entre días (semana) ---------- */
let drag = null, lpT = null, dsx = 0, dsy = 0;
const sp = $('#spread');
sp.addEventListener('contextmenu', e => { if (e.target.closest('.lines')) e.preventDefault(); });
sp.addEventListener('pointerdown', e => {
  const ln = e.target.closest('.lines [data-b]'); if (!ln || viewMode !== 'week') return; dsx = e.clientX; dsy = e.clientY;
  clearTimeout(lpT); lpT = setTimeout(() => { drag = { k: ln.dataset.k, id: ln.dataset.b, ghost: document.createElement('div') }; drag.ghost.className = 'ghost'; drag.ghost.textContent = ln.textContent; document.body.appendChild(drag.ghost); window.p3Swallow = true; navigator.vibrate && navigator.vibrate(25); moveGhost(dsx, dsy); }, 450);
});
function moveGhost(x, y) { drag.ghost.style.left = x + 'px'; drag.ghost.style.top = y + 'px'; document.querySelectorAll('.cell.drop').forEach(c => c.classList.remove('drop')); const c = document.elementFromPoint(x, y)?.closest('.cell'); if (c && c.dataset.k !== drag.k) c.classList.add('drop'); }
addEventListener('pointermove', e => { if (drag) { moveGhost(e.clientX, e.clientY); } else if (lpT && Math.hypot(e.clientX - dsx, e.clientY - dsy) > 10) { clearTimeout(lpT); lpT = null; } });
sp.addEventListener('touchmove', e => { if (drag) e.preventDefault(); }, { passive: false });
function endDrag(drop, x, y) {
  clearTimeout(lpT); lpT = null; if (!drag) return; const d = drag; drag = null; d.ghost.remove(); document.querySelectorAll('.cell.drop').forEach(c => c.classList.remove('drop'));
  const to = drop && document.elementFromPoint(x, y)?.closest('.cell')?.dataset.k;
  if (to && to !== d.k) { const arr = db.days[d.k] || []; const i = arr.findIndex(b => b.id === d.id); if (i >= 0) { const [b] = arr.splice(i, 1); if (!arr.length) delete db.days[d.k]; (db.days[to] ||= []).push(b); flush(); renderWeek(); toast(`${t('moved2')} ${fmtD(to, { weekday: 'short', day: 'numeric', month: 'short' }).replace('.', '')}`); } }
  setTimeout(() => window.p3Swallow = false, 80);
}
addEventListener('pointerup', e => endDrag(true, e.clientX, e.clientY)); addEventListener('pointercancel', () => endDrag(false));

/* ---------- inicio fase 3 ---------- */
const _renderWeek = renderWeek;
renderWeek = function () { document.querySelectorAll('#nav [data-vm]').forEach(b => b.textContent = t('v' + b.dataset.vm[0].toUpperCase() + b.dataset.vm.slice(1))); _renderWeek(); };
carryOver(); renderWeek(); pomoUI();
