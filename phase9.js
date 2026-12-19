'use strict';
/* ===== Fase 9: planificador semanal con IA (horas de llamadas, presentaciones…) + proyección ===== */
Object.assign(I18N.es, {
  plFocus: h => `Reservar 45 min de «Enfoque sin redes» a tu hora pico (${h}:00)`, plFocusName: '🧘 Enfoque sin redes',
  plT: 'Planear con IA', plFrom: 'Desde', plSpan: 'Cuánto planear', plRest: 'Lo que queda de la semana', pl1w: '1 semana', pl2w: '2 semanas', pl4w: '4 semanas',
  plWake: 'Me levanto', plBed: 'Me acuesto', plRoutineHint: 'Lectura, aprendizaje y ejercicio ya están en tu rutina de la mañana: el plan los respeta como tiempo ocupado y organiza lo demás.',
  plTopics: 'Temas y horas por semana', plAddTopic: '+ Agregar tema', plTopicPh: 'Tema (ej. Llamadas)', plPm: 'Mañana', plPt: 'Tarde', plPn: 'Noche', plPa: 'Cualquiera',
  plMax: 'Horas máximas del plan por día', plMg: 'Margen entre bloques', plFree: 'Días sin plan', plNote: 'Algo más que deba saber (opcional)', plNotePh: 'Ej: los martes tengo clase de canto en la tarde; prefiero llamadas antes del almuerzo',
  plGo: 'Proponer opciones', plWait: 'Armando tu plan… (puede tardar ~20 s)', plNoTopics: 'Agrega al menos un tema con horas', plNoDays: 'No hay días para planear', plNone: 'La IA no devolvió un plan, intenta de nuevo',
  plOpt: 'Opciones de plan', plApply: 'Aplicar este plan', plAdjust: 'Ajustar…', plAdjPh: 'Ej: pasa las llamadas a la tarde y deja el jueves liviano', plAdjGo: 'Enviar ajuste', plRepeat: 'Se repite cada semana, ajustado a tus eventos', plDropped: n => `${n} bloques no cupieron`,
  plApplied: n => `${n} bloques en tu agenda`, plUndo: 'Deshacer plan', plClose: 'Cerrar', plProj: 'Proyección', plWeek: 'Semana', plPlanned: 'planificado', plDone: 'hechas', plRoutine: 'Rutina de la mañana', plReplan: 'Replanificar lo que queda de la semana', plClear: 'Quitar lo pendiente del plan', plClearQ: '¿Quitar los bloques pendientes del plan?', plCleared: n => `${n} bloques quitados`,
  plConf: n => `⚠ ${n} bloque(s) del plan chocan con otras tareas`, plNoGoals: 'Ya cumpliste tus metas de la semana 🎉', plNew: 'Nuevo plan', plEmpty: 'Aún no hay plan. Crea uno con el botón de abajo.', plSet: 'Planear semana con IA', plProjSet: 'Proyección de la semana', plBedBad: (b, w) => `Me acuesto (${b}) queda muy cerca de levantarte (${w}). Revisa a. m./p. m.: debería ser en la noche, ej. 22:30`, soT: 'Tiempo en redes sociales', soToday: 'Hoy', soNoNative: 'Esta función solo está en la app de Android.', soPerm: 'Para medir el tiempo, Android pide un permiso especial: "Acceso a datos de uso". Toca el botón, busca Cuaderno en la lista y actívalo. Después vuelve aquí.', soGrant: 'Dar permiso', soLimit: 'Límite diario (minutos, 0 = sin límite)', soApps: 'Apps que cuentan', soSave: 'Guardar', soNone: 'Sin uso registrado todavía 🎉', soWidget: 'Para verlo en la pantalla de inicio: mantén pulsado un espacio vacío → Widgets → Cuaderno → "Redes sociales hoy".', plFreeSeen: 'Huecos que ve la app', plNoFree: 'sin hueco', rtLive: 'Rutina en vivo (correr el horario si me atraso)', lvToast: e => `⏱ Rutina corrida · terminarías ~${e}`, lvEnd: 'termina', 
});
Object.assign(I18N.en, {
  plFocus: h => `Reserve 45 min of “Social-free focus” at your peak hour (${h}:00)`, plFocusName: '🧘 Social-free focus',
  plT: 'Plan with AI', plFrom: 'From', plSpan: 'How far to plan', plRest: 'Rest of this week', pl1w: '1 week', pl2w: '2 weeks', pl4w: '4 weeks',
  plWake: 'I wake up', plBed: 'I go to bed', plRoutineHint: 'Reading, learning and exercise are already in your morning routine: the plan treats them as busy time and organizes the rest.',
  plTopics: 'Topics and hours per week', plAddTopic: '+ Add topic', plTopicPh: 'Topic (e.g. Calls)', plPm: 'Morning', plPt: 'Afternoon', plPn: 'Evening', plPa: 'Any time',
  plMax: 'Max planned hours per day', plMg: 'Gap between blocks', plFree: 'Days off', plNote: 'Anything else I should know (optional)', plNotePh: 'E.g. Tuesdays I have class in the afternoon; I prefer calls before lunch',
  plGo: 'Suggest options', plWait: 'Building your plan… (about 20 s)', plNoTopics: 'Add at least one topic with hours', plNoDays: 'No days to plan', plNone: 'The AI returned no plan, try again',
  plOpt: 'Plan options', plApply: 'Apply this plan', plAdjust: 'Adjust…', plAdjPh: 'E.g. move calls to the afternoon and keep Thursday light', plAdjGo: 'Send adjustment', plRepeat: 'Repeats every week, adjusted to your events', plDropped: n => `${n} blocks did not fit`,
  plApplied: n => `${n} blocks added`, plUndo: 'Undo plan', plClose: 'Close', plProj: 'Projection', plWeek: 'Week', plPlanned: 'planned', plDone: 'done', plRoutine: 'Morning routine', plReplan: 'Re-plan the rest of the week', plClear: 'Remove pending plan blocks', plClearQ: 'Remove pending plan blocks?', plCleared: n => `${n} blocks removed`,
  plConf: n => `⚠ ${n} plan block(s) clash with other tasks`, plNoGoals: 'You already met this week\'s goals 🎉', plNew: 'New plan', plEmpty: 'No plan yet. Create one with the button below.', plSet: 'Plan week with AI', plProjSet: 'Week projection', plBedBad: (b, w) => `Bedtime (${b}) is too close to wake-up (${w}). Check AM/PM: it should be at night, e.g. 22:30`, soT: 'Social media time', soToday: 'Today', soNoNative: 'This feature is only in the Android app.', soPerm: 'To measure time, Android asks for a special permission: "Usage access". Tap the button, find Cuaderno in the list and turn it on. Then come back here.', soGrant: 'Grant permission', soLimit: 'Daily limit (minutes, 0 = none)', soApps: 'Apps that count', soSave: 'Save', soNone: 'No usage recorded yet 🎉', soWidget: 'To see it on your home screen: long-press an empty spot → Widgets → Cuaderno → "Social media today".', plFreeSeen: 'Free time the app sees', plNoFree: 'none', rtLive: 'Live routine (shift schedule if I fall behind)', lvToast: e => `⏱ Routine shifted · would end ~${e}`, lvEnd: 'ends',
});

/* ---------- ajustes del plan (se guardan en settings) ---------- */
const P9 = () => {
  const s = (db.settings.plan ||= {}), r = RT();
  if (!s.topics) s.topics = [{ id: 'llam', n: 'Llamadas', h: 6, p: 'm', mx: 120 }, { id: 'pres', n: 'Presentar el negocio', h: 4, p: 't', mx: 90 }];
  s.wake ||= (r && r.wake) || '06:30'; s.bed ||= (r && r.bed) || '22:30'; if (s.maxd == null) s.maxd = 6; if (s.mg == null) s.mg = 10; s.free ||= []; s.span ||= 'rest'; s.note ||= ''; if (s.focus == null) s.focus = false; s.peak = window.socialPeak ? window.socialPeak() : null;
  return s;
};
const fmtH = m => m < 60 ? m + ' min' : m % 60 === 0 ? (m / 60) + ' h' : (m / 60).toFixed(1).replace('.', ',') + ' h';
const fmtHH = m => { const h = m / 60; return (Math.round(h * 10) / 10).toString().replace('.', ',') + ' h'; };
const estMin = b => { const v = estMin0(b); return isFinite(v) && v > 0 ? Math.min(v, 240) : 30; };
const estMin0 = b => { if (b.pl && b.du) return b.du; const x = b.x || ''; let m = /(\d+)\s*min/i.exec(x); if (m) return +m[1]; m = /(\d+(?:[.,]\d+)?)\s*h\b/i.exec(x); if (m) return Math.round(parseFloat(m[1].replace(',', '.')) * 60); return 30; };
const ceil5 = x => Math.ceil(x / 5) * 5;
const cut9 = (W, s, e) => { const o = []; W.forEach(([a, b]) => { if (e <= a || s >= b) { o.push([a, b]); return; } if (s > a) o.push([a, s]); if (e < b) o.push([e, b]); }); return o; };

/* intervalos ocupados de un día (eventos, tareas con hora, recurrentes, rutina) */
function busy9(key, { onlyOther } = {}) {
  const iv = [], day = db.days[key] || [];
  day.forEach(b => { if (!b.tm) return; if (b.pl && (onlyOther || !b.d)) return; if (b.rt === 'bed') return; const s = toMin(b.tm); if (!isFinite(s)) return; iv.push([s, s + (b.rt === 'wake' ? 1 : estMin(b))]); });
  occurrences(key).forEach(o => { if (o.tm) { const s = toMin(o.tm); if (isFinite(s)) iv.push([s, s + 30]); } });
  const r = RT();
  if (r && r.on && !day.some(b => b.rt)) { const dw = parse(key).getDay(); if (dayOn(r, dw)) { const P = profFor(r, dw); if (P.acts.length) { const w = effWake(r, dw), a = toMin(w), z = toMin(rtEnd({ acts: P.acts }, w)); if (isFinite(a) && isFinite(z)) iv.push([a, z]); } } }
  return iv.filter(([x, y]) => isFinite(x) && isFinite(y) && y > x);
}
/* ventanas libres de un día para colocar bloques del plan */
function wins9(key, P) {
  const dw = parse(key).getDay(); if (P.free.includes(dw)) return [];
  let a = toMin(P.wake), z = toMin(P.bed); if (z <= a) z = 1439;
  const hw = (db.days[key] || []).find(b => b.rt === 'wake'); if (hw && hw.tm) a = toMin(hw.tm);
  if (key === todayStr()) { const n = new Date(); a = Math.max(a, ceil5(n.getHours() * 60 + n.getMinutes() + 10)); }
  let W = [[a, z]]; busy9(key).forEach(([s, e]) => { W = cut9(W, s - P.mg, e + P.mg); });
  if (P.focus && P.peak != null) W = cut9(W, P.peak * 60, P.peak * 60 + 45);
  return W.filter(([x, y]) => y - x >= 30);
}
function why9(key, P) {
  const dw = parse(key).getDay(); if (P.free.includes(dw)) return 'día marcado sin plan';
  let a = toMin(P.wake), z = toMin(P.bed); if (z <= a) z = 1439; const hw = (db.days[key] || []).find(b => b.rt === 'wake'); if (hw && hw.tm) a = toMin(hw.tm);
  if (key === todayStr()) { const n = new Date(); a = Math.max(a, ceil5(n.getHours() * 60 + n.getMinutes() + 10)); }
  if (!(z - a >= 30)) return `horario ${fromMin(a)}–${fromMin(z)}`;
  const M = []; busy9(key).sort((p, q) => p[0] - q[0]).forEach(([x, y]) => { const l = M[M.length - 1]; if (l && x <= l[1]) l[1] = Math.max(l[1], y); else M.push([x, y]); }); return 'ocupado: ' + M.map(([x, y]) => fromMin(x) + '–' + fromMin(y)).join(', ') + ` · horario ${fromMin(a)}–${fromMin(z)}`;
}
function range9(P, startKey) {
  const st = parse(startKey); let n;
  if (P.span === 'rest') { const ws = db.settings.weekStart ?? 1; n = 7 - ((st.getDay() - ws + 7) % 7); } else n = ({ '1w': 7, '2w': 14, '4w': 28 })[P.span] || 7;
  return Array.from({ length: n }, (_, i) => ymd(addDays(st, i)));
}

/* ---------- ajusta la propuesta de la IA a tus huecos reales ---------- */
function fit9(opt, dates, P) {
  const cyc = dates.slice(0, 7), res = {}; let dropped = 0; const bySrc = {};
  (opt.bloques || []).forEach(b => { if (b && cyc.includes(b.f) && /^\d{1,2}:\d{2}$/.test(String(b.i || ''))) (bySrc[b.f] ||= []).push(b); });
  dates.forEach((k, i) => {
    const src = cyc.includes(k) ? k : cyc[i % 7]; let W = wins9(k, P), tot = 0; const got = [];
    (bySrc[src] || []).slice().sort((a, b) => toMin(a.i) - toMin(b.i)).forEach(b => {
      const th = P.topics.find(x => x.id === b.t); if (!th) return;
      const m = Math.max(30, Math.min(th.mx || 180, Math.round((+b.m || 60) / 15) * 15)), s0 = toMin(b.i);
      if (tot + m > P.maxd * 60) { dropped++; return; }
      let best = null;
      W.forEach(([a, z]) => { const s = ceil5(Math.min(Math.max(s0, a), z - 30)); const mm = Math.floor(Math.min(m, z - s) / 15) * 15; if (mm < 30) return; const d = Math.abs(s - s0) + (m - mm) * 2; if (!best || d < best.d) best = { s, mm, d }; });
      if (!best) { dropped++; return; }
      W = cut9(W, best.s - P.mg, best.s + best.mm + P.mg); tot += best.mm; got.push({ tm: fromMin(best.s), m: best.mm, th: th.id });
    });
    res[k] = got.sort((a, b) => a.tm.localeCompare(b.tm));
  });
  return { res, dropped };
}
const cycTot9 = (fit, dates) => { const o = {}; dates.slice(0, 7).forEach(k => (fit.res[k] || []).forEach(x => { o[x.th] = (o[x.th] || 0) + x.m; })); return o; };

/* ---------- llamada a la IA ---------- */
async function ask9(P, dates, hours, extra) {
  const cyc = dates.slice(0, 7);
  const dias = cyc.map(k => ({ f: k, d: dayName(k, { weekday: 'short' }), v: wins9(k, P).map(([a, z]) => fromMin(a) + '-' + fromMin(z)).join(',') }));
  const payload = { hoy: todayStr(), dias, temas: P.topics.map(x => ({ id: x.id, n: x.n, h: hours[x.id], p: x.p || 'a', mx: x.mx || 120 })), maxd: P.maxd, mg: P.mg, nota: (P.note || '').slice(0, 300), n: extra && extra.prev ? 1 : 3, ...(extra || {}) };
  const r = await cierreCall({ plan: JSON.stringify(payload) });
  return Array.isArray(r.opciones) ? r.opciones : [];
}

let st9 = null;
function modal9(html) { const m = $('#modal'); m.hidden = false; m.innerHTML = `<div class="mcard">${html}</div>`; return m; }
const topicOpts = v => [['m', 'plPm'], ['t', 'plPt'], ['n', 'plPn'], ['a', 'plPa']].map(([k, l]) => `<option value="${k}" ${v === k ? 'selected' : ''}>${esc(t(l))}</option>`).join('');
const topicRow = x => `<div class="p9t" data-id="${esc(x.id)}" style="display:grid;grid-template-columns:1fr 60px 84px 26px;gap:6px;margin-top:6px;align-items:center"><input class="p9n" value="${esc(x.n)}" placeholder="${esc(t('plTopicPh'))}" style="padding:8px"><input class="p9h" type="number" step="0.5" min="0.5" max="40" value="${x.h}" style="padding:8px"><select class="p9p" style="padding:8px 4px;font-size:14px">${topicOpts(x.p || 'a')}</select><button data-p9="del" style="color:#e5484d;font-size:18px">✕</button></div>`;

/* ---------- formulario de preguntas ---------- */
function planOpen(mode) {
  if (!CS().url) { toast(t('ciNoConn'), 4000); return; }
  const P = P9(); const today = todayStr();
  const dows = [1, 2, 3, 4, 5, 6, 0], dl = ['D', 'L', 'M', 'X', 'J', 'V', 'S'];
  const m = modal9(`<h3>📅 ${esc(t('plT'))}</h3>
    <label>${esc(t('plFrom'))}</label><input type="date" id="p9from" value="${today}" min="${today}">
    <label>${esc(t('plSpan'))}</label><select id="p9span">${[['rest', 'plRest'], ['1w', 'pl1w'], ['2w', 'pl2w'], ['4w', 'pl4w']].map(([k, l]) => `<option value="${k}" ${P.span === k ? 'selected' : ''}>${esc(t(l))}</option>`).join('')}</select>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px"><div><label>${esc(t('plWake'))}</label><input type="time" id="p9wake" value="${esc(P.wake)}"></div><div><label>${esc(t('plBed'))}</label><input type="time" id="p9bed" value="${esc(P.bed)}"></div></div>
    <p style="font-size:12px;color:var(--mute);margin:6px 0 0">${esc(t('plRoutineHint'))}</p>
    <label>${esc(t('plTopics'))}</label><div id="p9list">${P.topics.map(topicRow).join('')}</div>
    <button class="alt" data-p9="add" style="margin-top:8px;padding:9px;border-radius:10px;width:100%">${esc(t('plAddTopic'))}</button>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px"><div><label>${esc(t('plMax'))}</label><input type="number" id="p9max" min="1" max="14" step="0.5" value="${P.maxd}"></div><div><label>${esc(t('plMg'))}</label><select id="p9mg">${[0, 5, 10, 15, 30].map(v => `<option value="${v}" ${P.mg === v ? 'selected' : ''}>${v} min</option>`).join('')}</select></div></div>
    <label>${esc(t('plFree'))}</label><div id="p9free" style="display:flex;gap:6px">${dows.map(d => `<button data-p9="fd" data-d="${d}" class="${P.free.includes(d) ? 'on' : ''}" style="flex:1;padding:9px 0;border-radius:10px;border:1px solid var(--rule);font-weight:600;${P.free.includes(d) ? 'background:#7a3bdb;color:#fff' : ''}">${dl[d]}</button>`).join('')}</div>
    <label>${esc(t('plNote'))}</label><textarea id="p9note" rows="2" placeholder="${esc(t('plNotePh'))}" style="width:100%;font:inherit;font-size:15px;padding:9px;border:1px solid var(--rule);border-radius:10px;background:transparent;color:inherit">${esc(P.note)}</textarea>
    ${P.peak != null ? `<label style="display:flex;gap:8px;align-items:center;margin-top:10px"><input type="checkbox" id="p9focus" ${P.focus ? 'checked' : ''} style="width:20px;height:20px"> <span>${esc(t('plFocus')(P.peak))}</span></label>` : ''}
    <div id="p9msg" style="color:#e5484d;font-size:13px;margin-top:6px"></div>
    <div class="two"><button class="alt" data-p9="x">${esc(t('plClose'))}</button><button data-p9="go">${esc(t('plGo'))}</button></div>`);
  m.onclick = async e => {
    const b = e.target.closest('[data-p9]'); if (e.target === m) { m.hidden = true; return; } if (!b) return; const a = b.dataset.p9;
    if (a === 'x') { m.hidden = true; return; }
    if (a === 'add') { $('#p9list').insertAdjacentHTML('beforeend', topicRow({ id: 't' + uid().slice(0, 4), n: '', h: 2, p: 'a', mx: 90 })); return; }
    if (a === 'del') { b.closest('.p9t').remove(); return; }
    if (a === 'fd') { const on = !b.classList.contains('on'); b.classList.toggle('on', on); b.style.background = on ? '#7a3bdb' : ''; b.style.color = on ? '#fff' : ''; return; }
    if (a !== 'go') return;
    const topics = [...document.querySelectorAll('#p9list .p9t')].map(r => ({ id: r.dataset.id, n: r.querySelector('.p9n').value.trim(), h: Math.max(0.5, +r.querySelector('.p9h').value || 0), p: r.querySelector('.p9p').value, mx: 120 })).filter(x => x.n && x.h > 0);
    if (!topics.length) { $('#p9msg').textContent = t('plNoTopics'); return; }
    { const wz = toMin($('#p9wake').value || P.wake), bz = toMin($('#p9bed').value || P.bed); if (bz > wz && bz - wz < 480) { $('#p9msg').textContent = t('plBedBad')($('#p9bed').value || P.bed, $('#p9wake').value || P.wake); return; } }
    const old = P.topics; topics.forEach(x => { const o = old.find(y => y.id === x.id); if (o && o.mx) x.mx = o.mx; });
    Object.assign(P, { topics, span: $('#p9span').value, wake: $('#p9wake').value || P.wake, bed: $('#p9bed').value || P.bed, maxd: Math.max(1, +$('#p9max').value || 6), mg: +$('#p9mg').value, note: $('#p9note').value.trim(), focus: $('#p9focus') ? $('#p9focus').checked : P.focus, free: [...document.querySelectorAll('#p9free button.on')].map(x => +x.dataset.d) });
    flush();
    const dates = range9(P, $('#p9from').value || today); if (!dates.length) { $('#p9msg').textContent = t('plNoDays'); return; }
    const cyc = dates.slice(0, 7), f = P.span === 'rest' && cyc.length < 7 ? cyc.length / 7 : 1, hours = {};
    P.topics.forEach(x => { hours[x.id] = Math.max(0.5, Math.round(x.h * f * 2) / 2); });
    st9 = { P, dates, hours, opts: [], mode: 'new' }; run9();
  };
}

async function run9(extra) {
  const m = modal9(`<h3>📅 ${esc(t('plT'))}</h3><p style="margin:14px 0">${esc(t('plWait'))}</p>`);
  try {
    const raw = await ask9(st9.P, st9.dates, st9.hours, extra);
    const opts = raw.filter(o => o && Array.isArray(o.bloques)).slice(0, 3).map(o => ({ nombre: String(o.nombre || 'Plan').slice(0, 40), resumen: String(o.resumen || '').slice(0, 200), fit: fit9(o, st9.dates, st9.P) }));
    if (!opts.length) throw new Error(t('plNone'));
    st9.opts = opts; showOpts9();
  } catch (er) { m.innerHTML = `<div class="mcard"><h3>📅 ${esc(t('plT'))}</h3><p style="color:#e5484d">✗ ${esc(String(er.message || er))}</p><div class="two"><button class="alt" data-p9="x">${esc(t('plClose'))}</button><button data-p9="retry">${esc(t('plGo'))}</button></div></div>`; m.onclick = e => { const a = e.target.closest('[data-p9]'); if (e.target === m || (a && a.dataset.p9 === 'x')) m.hidden = true; else if (a && a.dataset.p9 === 'retry') run9(extra); }; }
}

function showOpts9() {
  const { P, dates, hours, opts } = st9, cyc = dates.slice(0, 7), nm = id => (P.topics.find(x => x.id === id) || { n: id }).n;
  const card = (o, i) => {
    const tot = cycTot9(o.fit, dates);
    const days = cyc.map(k => { const L = o.fit.res[k] || []; return `<div style="font-size:13px;line-height:1.35;margin-top:3px"><b>${esc(dayName(k, { weekday: 'short', day: 'numeric' }))}</b> ${L.length ? L.map(x => `${esc(x.tm)} ${esc(nm(x.th))} ${esc(fmtH(x.m))}`).join(' · ') : '<span style="color:var(--mute)">—</span>'}</div>`; }).join('') + `<div style="font-size:11px;color:var(--mute);margin-top:6px">${esc(t('plFreeSeen'))}: ${cyc.map(k => { const w = wins9(k, P); return esc(dayName(k, { weekday: 'short' })) + ' ' + (w.length ? w.map(([a, z]) => fromMin(a) + '–' + fromMin(z)).join(', ') : t('plNoFree') + ' (' + esc(why9(k, P)) + ')'); }).join(' · ')}</div>`;
    const sums = P.topics.map(x => { const got = (tot[x.id] || 0) / 60, want = hours[x.id]; const ok = got >= want - 0.6; return `<span style="display:inline-block;margin:4px 6px 0 0;padding:2px 8px;border-radius:99px;font-size:12px;background:${ok ? '#2e9e5b22' : '#e5a23c33'}">${esc(x.n)} ${fmtHH(got * 60)}/${fmtHH(want * 60)}</span>`; }).join('');
    return `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:10px"><b style="font-size:17px">${i + 1}. ${esc(o.nombre)}</b>${o.resumen ? `<div style="font-size:13px;color:var(--mute);margin:2px 0 4px">${esc(o.resumen)}</div>` : ''}${days}<div>${sums}</div>${dates.length > 7 ? `<div style="font-size:12px;color:var(--mute);margin-top:4px">${esc(t('plRepeat'))} (${dates.length} días)</div>` : ''}${o.fit.dropped ? `<div style="font-size:12px;color:#c77d12;margin-top:4px">${esc(t('plDropped')(o.fit.dropped))}</div>` : ''}
      <div class="two" style="margin-top:10px"><button class="alt" data-p9="adj" data-i="${i}">${esc(t('plAdjust'))}</button><button data-p9="apply" data-i="${i}">${esc(t('plApply'))}</button></div><div class="p9adj" data-i="${i}" hidden style="margin-top:8px"><textarea rows="2" placeholder="${esc(t('plAdjPh'))}" style="width:100%;font:inherit;font-size:15px;padding:9px;border:1px solid var(--rule);border-radius:10px;background:transparent;color:inherit"></textarea><button class="full" data-p9="adjgo" data-i="${i}" style="margin-top:6px">${esc(t('plAdjGo'))}</button></div></div>`;
  };
  const m = modal9(`<h3>📅 ${esc(t('plOpt'))}</h3>${opts.map(card).join('')}<div class="two"><button class="alt" data-p9="x">${esc(t('plClose'))}</button><button class="alt" data-p9="redo">↻ ${esc(t('plGo'))}</button></div>`);
  m.onclick = e => {
    const b = e.target.closest('[data-p9]'); if (e.target === m) { m.hidden = true; return; } if (!b) return; const a = b.dataset.p9, i = +b.dataset.i;
    if (a === 'x') { m.hidden = true; return; }
    if (a === 'redo') { run9(); return; }
    if (a === 'adj') { const bx = document.querySelector(`.p9adj[data-i="${i}"]`); bx.hidden = !bx.hidden; return; }
    if (a === 'adjgo') {
      const tx = document.querySelector(`.p9adj[data-i="${i}"] textarea`).value.trim(); if (!tx) return; const o = opts[i];
      const prev = []; cyc.forEach(k => (o.fit.res[k] || []).forEach(x => prev.push({ f: k, i: x.tm, m: x.m, t: x.th })));
      run9({ aj: tx.slice(0, 300), prev }); return;
    }
    if (a === 'apply') applyPlan9(opts[i]);
  };
}

/* ---------- aplicar / deshacer ---------- */
function applyPlan9(opt) {
  const { P, dates } = st9, da = db.settings.defAl, al = da === 'off' ? null : (da === undefined || da === null ? 0 : +da), id = uid(), removed = [], added = [];
  dates.forEach(k => { const day = db.days[k]; if (!day) return; const keep = []; day.forEach(b => { if (b.pl && !b.d) removed.push({ k, b }); else keep.push(b); }); if (keep.length) db.days[k] = keep; else delete db.days[k]; });
  dates.forEach(k => (opt.fit.res[k] || []).forEach(x => {
    const th = P.topics.find(y => y.id === x.th); if (!th) return;
    const b = newBlock('todo', `${th.n} · ${fmtH(x.m)}`); b.tm = x.tm; b.al = al; b.pl = id; b.th = th.id; b.du = x.m; addToDay(k, b); added.push({ k, id: b.id });
  }));
  if (P.focus && P.peak != null) dates.forEach(k => {
    const s0 = P.peak * 60, dw = parse(k).getDay(); if (P.free.includes(dw) || busy9(k).some(([x, y]) => x < s0 + 45 && y > s0)) return;
    if (k === todayStr()) { const n = new Date(); if (n.getHours() * 60 + n.getMinutes() >= s0) return; }
    const b = newBlock('todo', t('plFocusName')); b.tm = fromMin(s0); b.al = al; b.pl = id; b.th = 'foco'; b.du = 45; addToDay(k, b); added.push({ k, id: b.id });
  });
  flush(); renderWeek();
  const m = modal9(`<h3>✅ ${esc(t('plApplied')(added.length))}</h3><p style="color:var(--mute);font-size:14px">${esc(dayName(dates[0]))} → ${esc(dayName(dates[dates.length - 1]))}</p><div class="two"><button class="alt" data-p9="undo">${esc(t('plUndo'))}</button><button data-p9="view">${esc(t('plProj'))}</button></div>`);
  m.onclick = e => {
    const b = e.target.closest('[data-p9]'); if (e.target === m) { m.hidden = true; return; } if (!b) return;
    if (b.dataset.p9 === 'view') { m.hidden = true; planView(); return; }
    if (b.dataset.p9 === 'undo') {
      added.forEach(a => { const bl = db.days[a.k]; if (!bl) return; const i = bl.findIndex(x => x.id === a.id); if (i >= 0) bl.splice(i, 1); if (!bl.length) delete db.days[a.k]; });
      removed.forEach(r => (db.days[r.k] ||= []).push(r.b)); flush(); renderWeek(); m.hidden = true; toast('↩ ' + t('undone'), 1500);
    }
  };
}

/* ---------- proyección ---------- */
const wkStart9 = d => { const ws = db.settings.weekStart ?? 1; return addDays(d, -((d.getDay() - ws + 7) % 7)); };
function routineMin9(key) {
  const day = db.days[key] || [], rts = day.filter(b => b.rt && b.rt !== 'wake' && b.rt !== 'bed');
  if (rts.length) return rts.reduce((s, b) => s + estMin(b), 0);
  const r = RT(); if (!r || !r.on) return 0; const dw = parse(key).getDay(); if (!dayOn(r, dw)) return 0; return profFor(r, dw).acts.reduce((s, a) => s + (+a.m || 0), 0);
}
function conflicts9() {
  let n = 0;
  for (let i = 0; i < 28; i++) {
    const k = ymd(addDays(new Date(), i)), other = busy9(k, { onlyOther: true });
    (db.days[k] || []).forEach(b => { if (!b.pl || b.d || !b.tm) return; const s = toMin(b.tm), e = s + estMin(b); if (other.some(([x, y]) => s < y && e > x)) n++; });
  }
  return n;
}
function renderPlanView(body) {
  const P = P9(), now = new Date(), ws = wkStart9(now), nm = id => (P.topics.find(x => x.id === id) || { n: id }).n; let html = '';
  const cf = conflicts9();
  if (cf) html += `<div style="background:#e5a23c33;border-radius:12px;padding:10px;margin:8px 0;font-size:14px">${esc(t('plConf')(cf))}</div>`;
  let any = false;
  for (let w = 0; w < 4; w++) {
    const days = Array.from({ length: 7 }, (_, i) => ymd(addDays(ws, w * 7 + i))); const pl = {}, dn = {}; const perDay = days.map(k => { let pm = 0; (db.days[k] || []).forEach(b => { if (!b.pl) return; const m = estMin(b); pm += m; pl[b.th] = (pl[b.th] || 0) + m; if (b.d) dn[b.th] = (dn[b.th] || 0) + m; }); return { pm, rm: routineMin9(k) }; });
    const ids = [...new Set([...P.topics.map(x => x.id), ...Object.keys(pl)])]; if (Object.keys(pl).length) any = true;
    const mx = Math.max(240, ...perDay.map(d => d.pm + d.rm));
    html += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin:10px 0"><b>${esc(t('plWeek'))} · ${esc(dayName(days[0], { day: 'numeric', month: 'short' }))} – ${esc(dayName(days[6], { day: 'numeric', month: 'short' }))}</b>`;
    ids.forEach(id => { const goal = ((P.topics.find(x => x.id === id) || {}).h || 0) * 60, p = pl[id] || 0, d = dn[id] || 0, base = Math.max(goal, p, 1); html += `<div style="margin-top:8px;font-size:14px"><div style="display:flex;justify-content:space-between"><span>${esc(nm(id))}</span><span style="color:var(--mute)">${fmtHH(p)}${goal ? ' / ' + fmtHH(goal) : ''} · ${esc(t('plDone'))} ${fmtHH(d)}</span></div><div style="height:8px;border-radius:6px;background:var(--bar);overflow:hidden;position:relative"><div style="position:absolute;inset:0 auto 0 0;width:${p / base * 100}%;background:#b9a0ec"></div><div style="position:absolute;inset:0 auto 0 0;width:${d / base * 100}%;background:#7a3bdb"></div></div></div>`; });
    const rt = perDay.reduce((s, d) => s + d.rm, 0); if (rt) html += `<div style="margin-top:8px;font-size:14px;display:flex;justify-content:space-between"><span>☀️ ${esc(t('plRoutine'))}</span><span style="color:var(--mute)">${fmtHH(rt)}</span></div>`;
    html += `<div style="display:flex;gap:4px;align-items:flex-end;height:54px;margin-top:10px">${perDay.map((d, i) => `<div style="flex:1;text-align:center;font-size:10px;color:var(--mute)"><div style="height:38px;display:flex;flex-direction:column;justify-content:flex-end"><div style="height:${d.pm / mx * 38}px;background:#7a3bdb;border-radius:3px 3px 0 0"></div><div style="height:${d.rm / mx * 38}px;background:#f0b429"></div></div>${esc(fmtD(days[i], { weekday: 'narrow' }))}</div>`).join('')}</div></div>`;
  }
  if (!any) html += `<p style="color:var(--mute)">${esc(t('plEmpty'))}</p>`;
  html += `<div style="display:grid;gap:8px;margin:12px 0 30px"><button class="item" data-p9="new" style="justify-content:center;font-weight:600">📅 ${esc(t('plNew'))}</button><button class="item" data-p9="replan" style="justify-content:center">🔄 ${esc(t('plReplan'))}</button><button class="item" data-p9="clear" style="justify-content:center;color:#e5484d">🗑 ${esc(t('plClear'))}</button></div>`;
  body.innerHTML = html;
}
function planView() { openPage(t('plProj'), renderPlanView); }
function replan9() {
  if (!CS().url) { toast(t('ciNoConn'), 4000); return; }
  const P = { ...P9(), span: 'rest' }, today = todayStr(), dates = range9(P, today), ws = wkStart9(new Date()), wk = Array.from({ length: 7 }, (_, i) => ymd(addDays(ws, i))), hours = {};
  P.topics.forEach(x => { let d = 0; wk.forEach(k => (db.days[k] || []).forEach(b => { if (b.pl && b.d && b.th === x.id) d += estMin(b); })); const left = Math.round((x.h * 60 - d) / 30) / 2; if (left > 0) hours[x.id] = left; });
  P.topics = P.topics.filter(x => hours[x.id]); if (!P.topics.length) { toast(t('plNoGoals'), 3500); return; }
  st9 = { P, dates, hours, opts: [], mode: 'replan' }; run9();
}
$('#pg').addEventListener('click', e => {
  const b = e.target.closest('[data-p9]'); if (!b) return; const a = b.dataset.p9;
  if (a === 'new') planOpen();
  else if (a === 'replan') replan9();
  else if (a === 'clear') { if (!confirm(t('plClearQ'))) return; let n = 0; const today = todayStr(); Object.keys(db.days).forEach(k => { if (k < today) return; const keep = db.days[k].filter(x => { if (x.pl && !x.d) { n++; return false; } return true; }); if (keep.length) db.days[k] = keep; else delete db.days[k]; }); flush(); renderWeek(); rerenderPage(); toast(t('plCleared')(n), 2500); }
});

/* ---------- puntos de entrada ---------- */
const _cmdOpen9 = window.cmdOpen;
window.cmdOpen = cmdOpen = function () {
  _cmdOpen9(); const m = $('#modal'); if (m.hidden) return; const c = m.querySelector('.mcard'), two = c && c.querySelector('.two'); if (!two) return;
  const bt = document.createElement('button'); bt.className = 'alt'; bt.style.cssText = 'width:100%;margin-top:10px;padding:12px;border-radius:12px;font-weight:600'; bt.textContent = '📅 ' + t('plSet'); bt.onclick = () => { m.hidden = true; planOpen(); };
  const bv = document.createElement('button'); bv.className = 'alt'; bv.style.cssText = 'width:100%;margin-top:8px;padding:12px;border-radius:12px;font-weight:600'; bv.textContent = '📊 ' + t('plProjSet'); bv.onclick = () => { m.hidden = true; planView(); };
  two.before(bt, bv);
};
$('#btnCmd').onclick = window.cmdOpen;
const _rs9 = renderSettings;
renderSettings = function () {
  _rs9(); if (typeof setView !== 'undefined' && setView !== 'main') return;
  const g = document.createElement('div'); g.className = 'grp'; g.innerHTML = `<button class="item" id="p9plan">📅 ${esc(t('plSet'))}</button><button class="item" id="p9view">📊 ${esc(t('plProjSet'))}</button>`; $('#setBody').prepend(g);
};
$('#setBody').addEventListener('click', e => {
  if (e.target.closest('#p9plan')) { $('#setBack').click(); planOpen(); } else if (e.target.closest('#p9view')) { $('#setBack').click(); planView(); }
});
window.planOpen = planOpen; window.planView = planView;

/* ===== Rutina en vivo: si no haces una actividad a su hora, el resto se corre con el reloj ===== */
let liveBusy = false;
function liveRoutine() {
  if (liveBusy || typeof db === 'undefined' || !db) return; const r = RT(); if (!r || !r.on || r.live === false) return; if (typeof ed !== 'undefined' && ed) return;
  const key = todayStr(), day = db.days[key]; if (!day) return;
  const items = day.filter(b => b.rt && b.rt !== 'wake' && b.rt !== 'bed' && b.t === 'todo' && b.tm); if (!items.length) return;
  const n = new Date(), nowM = n.getHours() * 60 + n.getMinutes(); let ch = false;
  const fresh = Date.now() - (r.liveAt || 0) < 4 * 60000; r.liveAt = Date.now();
  items.forEach(b => { if (b.d && b.dt == null && fresh) { b.dt = nowM; ch = true; } else if (!b.d && b.dt != null) { delete b.dt; ch = true; } });
  let cursor = Math.max(0, ...items.filter(b => b.d && b.dt != null).map(b => b.dt)), first = true, shifted = false; const fired = getFired(); let fch = false;
  items.forEach(b => {
    if (b.d) return; const orig = b.o || b.tm, o = toMin(orig), dur = estMin(b); let s = Math.max(o, cursor);
    if (first) { first = false; if (s + dur <= nowM && nowM < 1260 && s + dur + 180 >= nowM) s = Math.max(s, ceil5(nowM)); }
    const nt = fromMin(s);
    if (nt !== b.tm) { if (s !== o) b.o = orig; else delete b.o; b.tm = nt; ch = true; shifted = true; if (s > nowM) { delete fired[b.id + '|' + key]; fch = true; } }
    cursor = s + dur;
  });
  if (fch) localStorage.setItem(FIRED, JSON.stringify(fired));
  if (!ch) return; liveBusy = true;
  try {
    flush();
    if (shifted) { const end = liveEnd(key); if (end && end.delay > 0 && r.liveToast !== key) { r.liveToast = key; flush(); toast(t('lvToast')(end.end), 4000); } renderWeek(); }
  } finally { liveBusy = false; }
}
function liveEnd(key) {
  const it = (db.days[key] || []).filter(b => b.rt && b.rt !== 'wake' && b.rt !== 'bed' && b.t === 'todo' && b.tm); if (!it.length) return null;
  const e = it.reduce((m, b) => Math.max(m, toMin(b.tm) + estMin(b)), 0), e0 = it.reduce((m, b) => Math.max(m, toMin(b.o || b.tm) + estMin(b)), 0);
  return { end: fromMin(e), delay: e - e0 };
}
{
  const _rh = rtHeadHTML;
  rtHeadHTML = function () { let h = _rh(); try { const e = liveEnd(ed.key); if (e && e.delay > 0) h += ` · ⏱ ${esc(t('lvEnd'))} ${e.end} (+${e.delay} min)`; } catch (er) { } return h; };
  const _rs10 = renderRoutine;
  renderRoutine = function (body) {
    _rs10(body); const r = RT(); if (!r || !body.querySelector('.plist')) return;
    const row = document.createElement('div'); row.className = 'pit'; row.innerHTML = `<span class="ptx">⏱ ${esc(t('rtLive'))}</span><div class="seg"><button data-rt="live" data-v="1" class="${r.live !== false ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="live" data-v="0" class="${r.live === false ? 'on' : ''}">${esc(t('no'))}</button></div>`;
    body.querySelector('.plist').appendChild(row);
  };
  const _fl = flush; flush = function () { _fl(); if (!liveBusy) { clearTimeout(window.__lvT); window.__lvT = setTimeout(liveRoutine, 600); } };
}
setInterval(() => { if (!document.hidden) liveRoutine(); }, 60000);
document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(liveRoutine, 1000); });
setTimeout(liveRoutine, 6000);
