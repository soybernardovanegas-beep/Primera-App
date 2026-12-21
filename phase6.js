'use strict';
/* ===== Fase 6: rutina de la mañana (encuesta, panel, recuadro "¿a qué hora te levantaste?") ===== */
Object.assign(I18N.es, {
  rtTitle: 'Rutina de mañana', rtWake: 'Levantarme', rtHello: 'Buenos días ☀️', rtAskWake: '¿A qué hora te levantaste?', rtNow: 'Ahora', rtStart: 'Iniciar rutina', rtSkip: 'Hoy no',
  rtQ1: 'Cuéntanos tu mañana', rtQ1b: '¿A qué hora te levantas normalmente?', rtDays: 'Días de la rutina', rtQ2: '¿Qué quieres hacer al levantarte?', rtQ2b: 'Marca las actividades y cuántos minutos te tomas en cada una.', rtCustom: 'Otra actividad…', rtMin: 'min', rtAdd: 'Agregar',
  rtQ3: 'Así quedará tu mañana', rtAlarm: 'Avisarme al empezar cada actividad', rtCreate: 'Crear mi rutina', rtBack: 'Atrás', rtNext: 'Siguiente', rtEnds: 'Termina a las', rtNone: 'Elige al menos una actividad',
  rtOn: 'Rutina activa', rtAuto: 'Poner la rutina en mis días automáticamente', rtActs: 'Actividades', rtApply: 'Aplicar a hoy y a los próximos 7 días', rtApplied: 'Rutina aplicada', rtAskNow: 'Preguntarme ahora la hora', rtReset: 'Borrar rutina', rtResetQ: '¿Borrar la rutina y sus actividades de los próximos días?', rtReady: n => `Rutina lista · termina a las ${n}`, rtOffer: '¿Quieres armar tu rutina de mañana (meditación, lectura, ejercicio…)?', rtLater: 'Después', rtYes: 'Armarla', rtUp: 'Subir', rtDown: 'Bajar', rtTotal: 'Duración total', rtName: 'Nombre',
  rtBed: 'Ir a dormir', rtBedQ: '¿A qué hora te acuestas normalmente? (opcional)', rtAdapt: 'Ajustar mis horarios según la hora real en que me levanto', rtAvg: 'Promedio real', rtAskBed: 'Preguntarme por la noche a qué hora me acuesto', rtShifted: 'Rutina movida según tu hora de levantarte',
  slTitle: 'Reporte de sueño', slWake: 'Levantarme', slBed: 'Acostarme', slDur: 'Sueño', slAvgWake: 'Prom. levantarme', slAvgBed: 'Prom. acostarme', slAvgDur: 'Sueño promedio', slReg: 'Regularidad', slNoData: 'Sin datos todavía. Registra tu hora al levantarte y al acostarte.', slVsPrev: 'vs. semana pasada', slLater: 'más tarde', slEarlier: 'más temprano', slSame: 'igual', slTip: 'Toca una hora para corregirla.', slBedHello: 'Buenas noches 🌙', slBedAsk: '¿A qué hora te acuestas?', slSave: 'Guardar', slSkip: 'Hoy no', slSaved: 'Hora de acostarte guardada', slWakeSaved: 'Hora de levantarte guardada', slShare: 'Compartir reporte', slReg1: 'muy regular', slReg2: 'regular', slReg3: 'irregular', slDays: 'días', slGoal: 'Meta', slH: 'h',
  rtLogWake: 'Registrar hora de levantarme', rtLogBed: 'Registrar hora de acostarme', rtQWake: 'Ya me levanté', rtQBed: 'Me voy a acostar', rtShift: 'Rutina movida a las',
  rtDow: ['D', 'L', 'M', 'X', 'J', 'V', 'S'],
  rtPre: [['Meditación', 10], ['Lectura', 20], ['Ejercicio', 30], ['Estiramiento', 10], ['Ducha', 15], ['Desayuno', 20], ['Diario / gratitud', 10], ['Planear el día', 10], ['Tomar agua', 2], ['Vestirme', 10], ['Orar', 5], ['Caminar', 20]]
});
Object.assign(I18N.en, {
  rtTitle: 'Morning routine', rtWake: 'Wake up', rtHello: 'Good morning ☀️', rtAskWake: 'What time did you get up?', rtNow: 'Now', rtStart: 'Start routine', rtSkip: 'Not today',
  rtQ1: 'Tell us about your morning', rtQ1b: 'What time do you usually get up?', rtDays: 'Routine days', rtQ2: 'What do you want to do after waking up?', rtQ2b: 'Pick the activities and how many minutes each takes.', rtCustom: 'Another activity…', rtMin: 'min', rtAdd: 'Add',
  rtQ3: 'This is how your morning will look', rtAlarm: 'Alert me when each activity starts', rtCreate: 'Create my routine', rtBack: 'Back', rtNext: 'Next', rtEnds: 'Ends at', rtNone: 'Pick at least one activity',
  rtOn: 'Routine on', rtAuto: 'Add the routine to my days automatically', rtActs: 'Activities', rtApply: 'Apply to today and the next 7 days', rtApplied: 'Routine applied', rtAskNow: 'Ask me for the time now', rtReset: 'Delete routine', rtResetQ: 'Delete the routine and its activities from the coming days?', rtReady: n => `Routine ready · ends at ${n}`, rtOffer: 'Want to set up your morning routine (meditation, reading, exercise…)?', rtLater: 'Later', rtYes: 'Set it up', rtUp: 'Up', rtDown: 'Down', rtTotal: 'Total time', rtName: 'Name',
  rtBed: 'Go to bed', rtBedQ: 'What time do you usually go to bed? (optional)', rtAdapt: 'Adjust my schedule to the time I actually get up', rtAvg: 'Real average', rtAskBed: 'Ask me at night what time I go to bed', rtShifted: 'Routine shifted to your wake-up time',
  slTitle: 'Sleep report', slWake: 'Wake up', slBed: 'Bedtime', slDur: 'Sleep', slAvgWake: 'Avg wake-up', slAvgBed: 'Avg bedtime', slAvgDur: 'Avg sleep', slReg: 'Consistency', slNoData: 'No data yet. Log your wake-up and bed times.', slVsPrev: 'vs. last week', slLater: 'later', slEarlier: 'earlier', slSame: 'same', slTip: 'Tap a time to fix it.', slBedHello: 'Good night 🌙', slBedAsk: 'What time are you going to bed?', slSave: 'Save', slSkip: 'Not today', slSaved: 'Bedtime saved', slWakeSaved: 'Wake-up time saved', slShare: 'Share report', slReg1: 'very consistent', slReg2: 'consistent', slReg3: 'irregular', slDays: 'days', slGoal: 'Goal', slH: 'h',
  rtLogWake: 'Log my wake-up time', rtLogBed: 'Log my bedtime', rtQWake: 'I just got up', rtQBed: 'Going to bed', rtShift: 'Routine moved to',
  rtDow: ['S', 'M', 'T', 'W', 'T', 'F', 'S'],
  rtPre: [['Meditation', 10], ['Reading', 20], ['Exercise', 30], ['Stretching', 10], ['Shower', 15], ['Breakfast', 20], ['Journal / gratitude', 10], ['Plan the day', 10], ['Drink water', 2], ['Get dressed', 10], ['Pray', 5], ['Walk', 20]]
});

const RT = () => db.settings.routine;
const toMin = hm => { const [h, m] = (hm || '06:30').split(':').map(Number); return h * 60 + (m || 0); };
const fromMin = x => { x = Math.max(0, Math.min(1439, Math.round(x))); return pad(Math.floor(x / 60)) + ':' + pad(x % 60); };
const rtEnd = (r, wake) => fromMin(toMin(wake) + r.acts.reduce((s, a) => s + (+a.m || 0), 0));
function rtPlan(r, wake) { let t0 = toMin(wake); return r.acts.map(a => { const o = { a, tm: fromMin(t0) }; t0 += +a.m || 0; return o; }); }

const profFor = (r, dow) => { const A = r.alt; return A && A.on && (A.days || []).includes(dow) ? { alt: 1, wake: A.wake, bed: A.bed || '', acts: A.acts || [] } : { alt: 0, wake: r.wake, bed: r.bed, acts: r.acts }; };
const dayOn = (r, dow) => { const A = r.alt; return !!((A && A.on && (A.days || []).includes(dow)) || r.days.includes(dow)); };
const rtEndK = (r, key, wake) => rtEnd({ acts: profFor(r, parse(key).getDay()).acts }, wake);

/* ---------- registro de sueño y hora efectiva ---------- */
db.sleep = db.sleep || {};
const sl = () => (db.sleep ||= {});
const prevKey = k => ymd(addDays(parse(k), -1));
const circAvg = (mins, bed) => { if (!mins.length) return null; const v = mins.map(x => bed && x < 720 ? x + 1440 : x); return Math.round(v.reduce((a, b) => a + b, 0) / v.length) % 1440; };
function avgWake(n = 7, flt) { const ks = Object.keys(sl()).filter(k => sl()[k].wake && (!flt || flt(parse(k).getDay()))).sort().slice(-n); if (ks.length < 3) return null; const m = circAvg(ks.map(k => toMin(sl()[k].wake))); return fromMin(Math.round(m / 5) * 5); }
const adaptOf = (r, dow) => { const p = profFor(r, dow); return p.alt ? r.alt.adapt !== false : r.adapt !== false; };
const effWake = (r, dow) => {
  dow = dow == null ? new Date().getDay() : dow; const p = profFor(r, dow), A = r.alt; const altOn = A && A.on;
  const flt = p.alt ? x => A.days.includes(x) : altOn ? x => !A.days.includes(x) : null;
  return (adaptOf(r, dow) && avgWake(p.alt ? 14 : 7, flt)) || p.wake;
};
function logWake(key, hm, retime = true) {
  sl()[key] = { ...(sl()[key] || {}), wake: hm }; flush(); const r = RT(); if (!r || !retime) return;
  if ((key === todayStr() && r.on && profFor(r, new Date().getDay()).acts.length && dayOn(r, new Date().getDay())) || (db.days[key] || []).some(b => b.rt)) { applyRoutine(key, hm); if (!(r.gen || []).includes(key)) (r.gen ||= []).push(key); toast('☀️ ' + t('rtShift') + ' ' + hm + ' · ' + t('rtEnds').toLowerCase() + ' ' + rtEndK(r, key, hm), 4500); }
  retimeFuture(); flush(); renderWeek(); if (ed && ed.key === key) renderRows();
}
function logBed(key, hm) { sl()[key] = { ...(sl()[key] || {}), bed: hm }; flush(); }
function retimeFuture() {
  const r = RT(); if (!r || !r.on) return; let ch = false;
  for (let i = 1; i <= 7; i++) { const key = ymd(addDays(new Date(), i)), day = db.days[key]; if (!day) continue; const dw = parse(key).getDay(); if (!adaptOf(r, dw)) continue; const w = effWake(r, dw); const head = day.find(b => b.rt === 'wake'); if (head && head.tm !== w) { applyRoutine(key, w); ch = true; } }
  if (ch) flush();
}
const nightKey = () => { const n = new Date(); return n.getHours() < 4 ? ymd(addDays(n, -1)) : ymd(n); };

/* ---------- generar los bloques de un día ---------- */
function applyRoutine(key, wake) {
  const R0 = RT(); if (!R0) return; const P0 = profFor(R0, parse(key).getDay()); const r = { ...R0, acts: P0.acts, bed: P0.bed }; const day = db.days[key] || []; const done = {}; day.filter(b => b.rt).forEach(b => { done[b.rt] = b.d; });
  const rest = day.filter(b => !b.rt); const now = Date.now(); const fired = getFired(); let ch = false;
  const head = Object.assign(newBlock('event', '☀️ ' + t('rtWake')), { tm: wake, rt: 'wake', d: !!done.wake });
  const items = rtPlan(r, wake).map(({ a, tm }) => Object.assign(newBlock('todo', `${a.n} · ${a.m} ${t('rtMin')}${a.lg ? ' · 📍 ' + a.lg : ''}`), { tm, rt: a.id, d: !!done[a.id], al: r.alarm === false ? null : 0 }));
  [head, ...items].forEach(b => { if (b.al != null) { const [h, mi] = b.tm.split(':').map(Number), ev = parse(key); ev.setHours(h, mi, 0, 0); if (ev.getTime() - b.al * 60000 <= now) { fired[b.id + '|' + key] = now; ch = true; } } });
  if (ch) localStorage.setItem(FIRED, JSON.stringify(fired));
  const bedB = r.bed ? [Object.assign(newBlock('event', '🌙 ' + t('rtBed')), { tm: r.bed, rt: 'bed', d: !!done.bed, al: r.alarm === false ? null : 0 })] : [];
  bedB.forEach(b => { if (b.al != null) { const [h, mi] = b.tm.split(':').map(Number), ev = parse(key); ev.setHours(h, mi, 0, 0); if (ev.getTime() - b.al * 60000 <= now) { fired[b.id + '|' + key] = now; ch = true; } } }); if (ch) localStorage.setItem(FIRED, JSON.stringify(fired));
  db.days[key] = [...rest, head, ...items, ...bedB];
}
function dedupeRoutine() { let ch = false; Object.keys(db.days).forEach(k => { const seen = {}; const day = db.days[k]; const out = []; day.forEach(b => { if (b.rt) { if (seen[b.rt]) { if (b.d) seen[b.rt].d = true; ch = true; return; } seen[b.rt] = b; } out.push(b); }); if (out.length !== day.length) db.days[k] = out; }); if (ch) { flush(); renderWeek(); } }
function clearRoutineFrom(key) { const day = db.days[key]; if (!day) return; const rest = day.filter(b => !b.rt); if (rest.length) db.days[key] = rest; else delete db.days[key]; }
function ensureRoutine(force) {
  const r = RT(); if (!r || !r.on || !r.acts.length || ed) return false; let ch = false; const today = todayStr(); r.gen = (r.gen || []).filter(k => k >= ymd(addDays(new Date(), -14)));
  if (!r.auto && !force) return false;
  for (let i = 0; i <= 7; i++) {
    const d = addDays(new Date(), i), key = ymd(d); if (!dayOn(r, d.getDay())) continue; if (r.gen.includes(key) && !force) continue;
    if (i === 0 && new Date().getHours() >= 12 && !force) { r.gen.push(key); ch = true; continue; }
    if ((db.days[key] || []).some(b => b.rt) && !force) { r.gen.push(key); ch = true; continue; }
    applyRoutine(key, effWake(r, d.getDay())); if (!r.gen.includes(key)) r.gen.push(key); ch = true;
  }
  if (ch) { flush(); renderWeek(); } return ch;
}
function applyAll(silent) {
  const r = RT(); if (!r) return; for (let i = 0; i <= 7; i++) { const d = addDays(new Date(), i), key = ymd(d); if (r.on && dayOn(r, d.getDay()) && profFor(r, d.getDay()).acts.length) { const hw = i === 0 ? (db.days[key] || []).find(b => b.rt === 'wake') : null; applyRoutine(key, hw && hw.tm ? hw.tm : effWake(r, d.getDay())); if (!(r.gen || []).includes(key)) (r.gen ||= []).push(key); } else clearRoutineFrom(key); }
  flush(); renderWeek(); if (!silent) toast('✓ ' + t('rtApplied'));
}

/* ---------- encuesta paso a paso ---------- */
let W = null;
function startSurvey() {
  const r = RT(); const pre = t('rtPre');
  W = { step: 1, wake: r ? r.wake : '06:30', bed: r ? (r.bed || '') : '22:30', days: new Set(r ? r.days : [0, 1, 2, 3, 4, 5, 6]), alarm: r ? r.alarm !== false : true,
    acts: pre.map(([n, m], i) => ({ id: 'p' + i, n, m, on: r ? r.acts.some(a => a.n === n) : i < 3 })).concat(r ? r.acts.filter(a => !pre.some(p => p[0] === a.n)).map(a => ({ ...a, on: true })) : []) };
  if (r) r.acts.forEach(a => { const f = W.acts.find(x => x.n === a.n); if (f) f.m = a.m; });
  surveyView();
}
function surveyView() {
  const m = $('#modal'); m.hidden = false; const s = W.step; let h = '';
  if (s === 1) h = `<h3>☀️ ${esc(t('rtQ1'))}</h3><label>${esc(t('rtQ1b'))}</label><input type="time" id="svWake" value="${W.wake}" style="font-size:28px;text-align:center"><label>${esc(t('rtBedQ'))}</label><input type="time" id="svBed" value="${W.bed}" style="font-size:22px;text-align:center"><label>${esc(t('rtDays'))}</label><div class="chips">${t('rtDow').map((d, i) => `<button data-sd="${i}" class="${W.days.has(i) ? 'on' : ''}">${esc(d)}</button>`).join('')}</div>`;
  if (s === 2) h = `<h3>${esc(t('rtQ2'))}</h3><p class="note" style="font-size:14px;margin:0 0 6px">${esc(t('rtQ2b'))}</p><div style="max-height:46vh;overflow:auto">${W.acts.map((a, i) => `<div class="chk"><input type="checkbox" data-sa="${i}" ${a.on ? 'checked' : ''}><span style="flex:1">${esc(a.n)}</span><input type="number" min="1" max="240" data-sm="${i}" value="${a.m}" style="width:64px;text-align:center"> <small>${esc(t('rtMin'))}</small></div>`).join('')}</div>
    <div class="chk" style="margin-top:6px"><input id="svName" placeholder="${esc(t('rtCustom'))}" style="flex:1"><input id="svMin" type="number" min="1" max="240" value="15" style="width:64px;text-align:center"><button type="button" data-s="add" style="padding:8px 12px;border-radius:10px;background:var(--bar)">${esc(t('rtAdd'))}</button></div>`;
  if (s === 3) { const acts = W.acts.filter(a => a.on); const plan = rtPlan({ acts }, W.wake); h = `<h3>${esc(t('rtQ3'))}</h3><div class="plist" style="max-height:44vh;overflow:auto"><div class="pit"><span style="flex:none;width:52px"><b>${W.wake}</b></span><span class="ptx">☀️ ${esc(t('rtWake'))}</span></div>${plan.map(({ a, tm }) => `<div class="pit"><span style="flex:none;width:52px"><b>${tm}</b></span><span class="ptx">${esc(a.n)}<small>${a.m} ${esc(t('rtMin'))}</small></span></div>`).join('')}</div><p style="margin:8px 2px"><b>${esc(t('rtEnds'))} ${rtEnd({ acts }, W.wake)}</b></p><label class="chk"><input type="checkbox" id="svAl" ${W.alarm ? 'checked' : ''}>${esc(t('rtAlarm'))}</label>`; }
  m.innerHTML = `<div class="mcard">${h}<div class="two"><button type="button" class="alt" data-s="${s === 1 ? 'x' : 'back'}">${esc(s === 1 ? t('cancel') : t('rtBack'))}</button><button type="button" data-s="${s === 3 ? 'ok' : 'next'}">${esc(s === 3 ? t('rtCreate') : t('rtNext'))}</button></div></div>`;
  m.onclick = e => { if (e.target === m) { m.hidden = true; return; } const a = e.target.dataset.s, sd = e.target.dataset.sd; if (sd !== undefined) { +sd, W.days.has(+sd) ? W.days.delete(+sd) : W.days.add(+sd); e.target.classList.toggle('on'); return; } if (a) surveyStep(a); };
  m.onchange = e => { const d = e.target.dataset; if (d.sa !== undefined) W.acts[+d.sa].on = e.target.checked; if (d.sm !== undefined) W.acts[+d.sm].m = Math.max(1, +e.target.value || 1); };
}
function surveyStep(a) {
  const m = $('#modal');
  if (a === 'x') { m.hidden = true; return; }
  if (W.step === 1 && $('#svWake')) { W.wake = $('#svWake').value || W.wake; W.bed = $('#svBed') ? $('#svBed').value : W.bed; }
  if (a === 'add') { const n = $('#svName').value.trim(); if (!n) return; W.acts.push({ id: 'c' + Date.now(), n, m: Math.max(1, +$('#svMin').value || 15), on: true }); return surveyView(); }
  if (a === 'back') { W.step--; return surveyView(); }
  if (a === 'next') { if (W.step === 1 && !W.days.size) return; if (W.step === 2 && !W.acts.some(x => x.on)) return toast(t('rtNone')); W.step++; return surveyView(); }
  if (a === 'ok') {
    W.alarm = $('#svAl') ? $('#svAl').checked : W.alarm; const acts = W.acts.filter(x => x.on).map((x, i) => ({ id: 'a' + i + '_' + (x.id.startsWith('c') ? x.id : x.n.slice(0, 3)), n: x.n, m: x.m }));
    const old = RT(); db.settings.routine = { on: true, wake: W.wake, bed: W.bed || '', adapt: old ? old.adapt !== false : true, askBed: old ? old.askBed !== false : true, days: [...W.days].sort(), alarm: W.alarm, auto: old ? old.auto !== false : true, acts, gen: [], asked: old ? old.asked : '', alt: old ? old.alt : undefined, sleepGoal: old ? old.sleepGoal : undefined };
    m.hidden = true; applyAll(); toast('✓ ' + t('rtReady')(rtEnd(RT(), RT().wake)), 4000); if (!$('#pg').hidden && pgStack && pgStack.title === t('rtTitle')) rerenderPage();
  }
}

/* ---------- panel de edición ---------- */
function pageRoutine() { if (!RT()) return startSurvey(); openPage(t('rtTitle'), renderRoutine, `<button class="txt" id="rtWiz">✎</button>`); }
function renderRoutine(body) {
  if (!RT()) { closePage(); return; } if (rtTab === 'alt' && !RT().alt) rtTab = 'main'; const r = RTc(); const plan = rtPlan(r, r.wake); const tot = r.acts.reduce((s, a) => s + (+a.m || 0), 0);
  const have = new Set(r.acts.map(a => a.n)); const pre = t('rtPre').filter(([n]) => !have.has(n));
  body.innerHTML = `<div class="plist"><div class="pit"><span class="ptx">${esc(t('rtOn'))}</span><div class="seg"><button data-rt="on" data-v="1" class="${r.on ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="on" data-v="0" class="${!r.on ? 'on' : ''}">${esc(t('no'))}</button></div></div>
   <div class="pit"><span class="ptx">☀️ ${esc(t('rtQ1b'))}</span><input type="time" id="rtWakeIn" value="${r.wake}" style="font-size:20px"></div>
   <div class="pit"><span class="ptx">🌙 ${esc(t('rtBedQ').replace(' (opcional)', '').replace(' (optional)', ''))}</span><input type="time" id="rtBedIn" value="${r.bed || ''}" style="font-size:20px"></div>
   <div class="pit"><span class="ptx">${esc(t('rtAdapt'))}<small>${esc(t('rtAvg'))}: ${avgWake() || '—'}</small></span><div class="seg"><button data-rt="adapt" data-v="1" class="${r.adapt !== false ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="adapt" data-v="0" class="${r.adapt === false ? 'on' : ''}">${esc(t('no'))}</button></div></div>
   <div class="pit"><span class="ptx">${esc(t('rtAskBed'))}</span><div class="seg"><button data-rt="askBed" data-v="1" class="${r.askBed !== false ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="askBed" data-v="0" class="${r.askBed === false ? 'on' : ''}">${esc(t('no'))}</button></div></div>
   <div class="pit" style="display:block"><div class="ptx" style="margin-bottom:6px">${esc(t('rtDays'))}</div><div class="chips">${t('rtDow').map((d, i) => `<button data-rtd="${i}" class="${r.days.includes(i) ? 'on' : ''}">${esc(d)}</button>`).join('')}</div></div>
   <div class="pit"><span class="ptx">${esc(t('rtAlarm'))}</span><div class="seg"><button data-rt="alarm" data-v="1" class="${r.alarm !== false ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="alarm" data-v="0" class="${r.alarm === false ? 'on' : ''}">${esc(t('no'))}</button></div></div>
   <div class="pit"><span class="ptx">${esc(t('rtAuto'))}</span><div class="seg"><button data-rt="auto" data-v="1" class="${r.auto !== false ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="auto" data-v="0" class="${r.auto === false ? 'on' : ''}">${esc(t('no'))}</button></div></div></div>
  <div class="hsec">${esc(t('rtActs'))} · ${tot} ${esc(t('rtMin'))} · ${esc(t('rtEnds'))} ${rtEnd(r, r.wake)}</div>
  <div class="plist">${plan.map(({ a, tm }, i) => `<div class="pit"><b style="flex:none;width:50px">${tm}</b><input data-rn="${i}" value="${esc(a.n)}" style="flex:1;min-width:0;font-size:16px"><input data-rm="${i}" type="number" min="1" max="240" value="${a.m}" style="width:58px;text-align:center"><span class="pbtns"><button data-ru="${i}" aria-label="${esc(t('rtUp'))}">▲</button><button data-rd="${i}" aria-label="${esc(t('rtDown'))}">▼</button><button data-rx="${i}">✕</button></span></div>`).join('')}</div>
  <div class="hsec">${esc(t('rtAdd'))}</div><div class="chips">${pre.map(([n, m]) => `<button data-rp="${esc(n)}|${m}">+ ${esc(n)} · ${m}</button>`).join('')}</div>
  <div class="chk" style="margin-top:8px"><input id="rtNewN" placeholder="${esc(t('rtCustom'))}" style="flex:1"><input id="rtNewM" type="number" min="1" max="240" value="15" style="width:64px;text-align:center"><button data-rtadd="1" class="fchip on" style="background:#7a3bdb;color:#fff">${esc(t('rtAdd'))}</button></div>
  <button class="rvbtn" id="rtApply">${esc(t('rtApply'))}</button><button class="rvbtn alt" id="rtAskNow">${esc(t('rtAskNow'))}</button><button class="rvbtn alt" id="rtDel" style="color:#d33">${esc(t('rtReset'))}</button>`;
}
let rtTab = 'main';
const RTc = () => { const R = RT(); return R && rtTab === 'alt' && R.alt ? R.alt : R; };
const rtSave = () => { applyAll(true); rerenderPage(); };
$('#pgBody').addEventListener('click', e => {
  const r = RTc(); if (!r || !pgStack || pgStack.title !== t('rtTitle')) return; const d = e.target.closest('button') && e.target.closest('button').dataset; const id = e.target.id;
  if (d && d.rt) { r[d.rt] = d.v === '1'; return rtSave(); }
  if (d && d.rtd !== undefined) { const n = +d.rtd; r.days = r.days.includes(n) ? r.days.filter(x => x !== n) : [...r.days, n].sort(); return rtSave(); }
  if (d && d.ru !== undefined) { const i = +d.ru; if (i > 0) { [r.acts[i - 1], r.acts[i]] = [r.acts[i], r.acts[i - 1]]; rtSave(); } return; }
  if (d && d.rd !== undefined) { const i = +d.rd; if (i < r.acts.length - 1) { [r.acts[i + 1], r.acts[i]] = [r.acts[i], r.acts[i + 1]]; rtSave(); } return; }
  if (d && d.rx !== undefined) { r.acts.splice(+d.rx, 1); return rtSave(); }
  if (d && d.rp) { const [n, m] = d.rp.split('|'); r.acts.push({ id: 'c' + Date.now(), n, m: +m }); return rtSave(); }
  if (d && d.rtadd) { const n = $('#rtNewN').value.trim(); if (!n) return; r.acts.push({ id: 'c' + Date.now(), n, m: Math.max(1, +$('#rtNewM').value || 15) }); return rtSave(); }
  if (id === 'rtApply') return applyAll();
  if (id === 'rtAskNow') { $('#pgBack').click(); r.asked = ''; return routinePrompt(true); }
  if (id === 'rtDel') { if (!confirm(t('rtResetQ'))) return; for (let i = 0; i <= 7; i++) clearRoutineFrom(ymd(addDays(new Date(), i))); delete db.settings.routine; flush(); renderWeek(); return closePage(); }
});
$('#pgBody').addEventListener('change', e => {
  const r = RTc(); if (!r || !pgStack || pgStack.title !== t('rtTitle')) return; const d = e.target.dataset;
  if (e.target.id === 'rtWakeIn') { r.wake = e.target.value || r.wake; return rtSave(); }
  if (e.target.id === 'rtBedIn') { r.bed = e.target.value || ''; return rtSave(); }
  if (d.rn !== undefined) { r.acts[+d.rn].n = e.target.value.trim() || r.acts[+d.rn].n; return applyAll(true); }
  if (d.rm !== undefined) { r.acts[+d.rm].m = Math.max(1, +e.target.value || 1); return rtSave(); }
});
$('#pgAct').addEventListener('click', e => { if (e.target.id === 'rtWiz') startSurvey(); });

/* ---------- recuadro de la mañana: ¿a qué hora te levantaste? ---------- */
function routinePrompt(force) {
  const r = RT(); if (!r || !r.on || !r.acts.length) return; const now = new Date(), today = todayStr();
  if (!force && (r.asked === today || !dayOn(r, now.getDay()) || now.getHours() < 3 || now.getHours() >= 13)) return;
  if (!force && (ed || !$('#modal').hidden || !$('#pg').hidden || !$('#lock').hidden)) return;
  r.asked = today; flush(); const m = $('#modal'); m.hidden = false; const nowHM = pad(now.getHours()) + ':' + pad(now.getMinutes());
  m.innerHTML = `<div class="mcard"><h3>${esc(t('rtHello'))}</h3><label>${esc(t('rtAskWake'))}</label><input type="time" id="rpWake" value="${nowHM}" style="font-size:34px;text-align:center"><div class="chips" style="justify-content:center"><button data-a="now">${esc(t('rtNow'))} (${nowHM})</button><button data-a="usual">${esc(effWake(r))}</button></div><div class="two"><button class="alt" data-a="skip">${esc(t('rtSkip'))}</button><button data-a="go">${esc(t('rtStart'))}</button></div></div>`;
  m.onclick = e => {
    const a = e.target.dataset.a; if (e.target === m || a === 'skip') { m.hidden = true; return; } if (a === 'now') return $('#rpWake').value = nowHM; if (a === 'usual') return $('#rpWake').value = effWake(r);
    if (a === 'go') { const w = $('#rpWake').value || nowHM; m.hidden = true; r.gen = (r.gen || []).filter(k => k !== today); r.gen.push(today); sl()[today] = { ...(sl()[today] || {}), wake: w }; applyRoutine(today, w); retimeFuture(); flush(); renderWeek(); toast('☀️ ' + t('rtReady')(rtEnd(r, w)), 4500); }
  };
}
function routineOffer() {
  if (RT() || db.settings.rtOffered || ed || !$('#modal').hidden || !$('#pg').hidden) return; db.settings.rtOffered = true; flush();
  const m = $('#modal'); m.hidden = false; m.innerHTML = `<div class="mcard"><h3>☀️ ${esc(t('rtTitle'))}</h3><p>${esc(t('rtOffer'))}</p><div class="two"><button class="alt" data-a="x">${esc(t('rtLater'))}</button><button data-a="go">${esc(t('rtYes'))}</button></div></div>`;
  m.onclick = e => { const a = e.target.dataset.a; if (e.target === m || a === 'x') m.hidden = true; if (a === 'go') startSurvey(); };
}
let rtTick = () => { if (!db || (typeof ed !== 'undefined' && ed)) return; dedupeRoutine(); ensureRoutine(false); routinePrompt(false); };
setTimeout(() => { rtTick(); routineOffer(); }, 4500);
document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(rtTick, 800); });
window.pageRoutine = pageRoutine;

/* ---------- ¿a qué hora te acuestas? (recuadro nocturno) ---------- */
function bedPrompt(force) {
  const r = RT() || {}; if (!force && (!RT() || r.askBed === false || !r.on)) return; const n = new Date(), h = n.getHours(), nk = nightKey(); const sg = window.suggestedBed && suggestedBed();
  if (!force && ((h < 20 && h >= 4) || r.askedBed === nk)) return; if (!force && (ed || !$('#modal').hidden || !$('#pg').hidden || !$('#lock').hidden)) return;
  r.askedBed = nk; flush(); const hm = pad(h) + ':' + pad(n.getMinutes()); const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard"><h3>${esc(t('slBedHello'))}</h3><label>${esc(t('slBedAsk'))}</label><input type="time" id="bpBed" value="${r.bed || hm}" style="font-size:34px;text-align:center"><div class="chips" style="justify-content:center"><button data-a="now">${esc(t('rtNow'))} (${hm})</button>${r.bed ? `<button data-a="usual">${esc(r.bed)}</button>` : ''}${sg ? `<button data-a="sug">💡 ${esc(t('sgLabel'))} ${sg}</button>` : ''}</div><div class="two"><button class="alt" data-a="skip">${esc(t('slSkip'))}</button><button data-a="go">${esc(t('slSave'))}</button></div></div>`;
  m.onclick = e => { const a = e.target.dataset.a; if (e.target === m || a === 'skip') { m.hidden = true; return; } if (a === 'now') return $('#bpBed').value = hm; if (a === 'usual') return $('#bpBed').value = r.bed; if (a === 'sug') return $('#bpBed').value = sg; if (a === 'go') { logBed(nk, $('#bpBed').value || hm); m.hidden = true; toast('🌙 ' + t('slSaved')); } };
}
{
  const _md = markDoneByTag;
  markDoneByTag = function (tag) { _md(tag); const x = tagBlock(tag); if (x && x.b && x.b.rt === 'bed') { const n = new Date(); logBed(nightKey(), pad(n.getHours()) + ':' + pad(n.getMinutes())); } };
}

/* ---------- reporte semanal de sueño ---------- */
let slWk = null;
const fmtDur = m => `${Math.floor(m / 60)}:${pad(m % 60)} ${t('slH')}`;
const durOf = k => { const b = sl()[prevKey(k)] && sl()[prevKey(k)].bed, w = sl()[k] && sl()[k].wake; if (!b || !w) return null; const d = (toMin(w) + 1440 - toMin(b)) % 1440; return d >= 120 && d <= 960 ? d : null; };
function slWeek(start) {
  const days = [...Array(7)].map((_, i) => ymd(addDays(parse(start), i)));
  const rows = days.map(k => ({ k, wake: (sl()[k] || {}).wake || '', bed: (sl()[k] || {}).bed || '', dur: durOf(k) }));
  const wm = rows.filter(r => r.wake).map(r => toMin(r.wake)), bm = rows.filter(r => r.bed).map(r => toMin(r.bed)), dm = rows.filter(r => r.dur).map(r => r.dur);
  const avg = a => a.length ? Math.round(a.reduce((x, y) => x + y, 0) / a.length) : null;
  const sd = a => { if (a.length < 3) return null; const m = a.reduce((x, y) => x + y, 0) / a.length; return Math.round(Math.sqrt(a.reduce((s, x) => s + (x - m) ** 2, 0) / a.length)); };
  return { days, rows, wAvg: circAvg(wm), bAvg: circAvg(bm, true), dAvg: avg(dm), sd: sd(wm), n: wm.length + bm.length };
}
function pageSleep() { slWk = ymd(weekStartOf(todayStr())); openPage(t('slTitle'), renderSleep, `<button class="txt" id="slShare">⤴</button>`); }
let slText = '';
function renderSleep(body) {
  const S = slWeek(slWk), P = slWeek(ymd(addDays(parse(slWk), -7))); const range = `${fmtD(S.days[0], { day: 'numeric', month: 'short' })} – ${fmtD(S.days[6], { day: 'numeric', month: 'short', year: 'numeric' })}`.replace(/\./g, '');
  const diff = S.wAvg != null && P.wAvg != null ? S.wAvg - P.wAvg : null; const diffTxt = diff == null ? '' : Math.abs(diff) < 3 ? t('slSame') : `${Math.abs(diff)} min ${diff > 0 ? t('slLater') : t('slEarlier')}`;
  const reg = S.sd == null ? '—' : S.sd <= 20 ? t('slReg1') : S.sd <= 45 ? t('slReg2') : t('slReg3');
  const maxD = 600; const bars = S.rows.map(r => { const h = r.dur ? Math.round(Math.min(r.dur, maxD) / maxD * 90) : 0; const good = r.dur && r.dur >= 420 && r.dur <= 540; return `<div class="sb"><div class="sbt" style="height:${Math.max(4, h)}px;background:${r.dur ? (good ? '#2f9e44' : '#e8590c') : 'var(--bar)'}"></div><small>${esc(cap(fmtD(r.k, { weekday: 'narrow' })))}</small><em>${r.dur ? fmtDur(r.dur) : '–'}</em></div>`; }).join('');
  const tile = (l, v) => `<div style="flex:1;background:var(--sheet);border-radius:12px;padding:10px 6px;text-align:center"><small style="color:var(--mute);display:block">${esc(l)}</small><b style="font-size:18px">${v}</b></div>`;
  body.innerHTML = `<div class="snav"><button data-sln="-1">‹</button><b>${esc(range)}</b><button data-sln="1">›</button></div>
   ${S.n ? `<div style="display:flex;gap:8px;margin-bottom:10px">${tile(t('slAvgWake'), S.wAvg != null ? fromMin(S.wAvg) : '—')}${tile(t('slAvgBed'), S.bAvg != null ? fromMin(S.bAvg) : '—')}${tile(t('slAvgDur'), S.dAvg != null ? fmtDur(S.dAvg) : '—')}</div>
   <div class="lrow">${esc(t('slReg'))}<span class="grow"></span><b>${reg}</b>${S.sd != null ? ` <small>(±${S.sd} min)</small>` : ''}</div>${diffTxt ? `<div class="lrow">${esc(t('slAvgWake'))} ${esc(t('slVsPrev'))}<span class="grow"></span><b>${esc(diffTxt)}</b></div>` : ''}
   <h4>${esc(t('slDur'))}</h4><div class="sbars slbars">${bars}</div>` : `<div class="empty2">${esc(t('slNoData'))}</div>`}
   <h4>${esc(t('slTip'))}</h4>
   <div class="plist">${S.rows.map(r => `<div class="pit"><span style="flex:none;width:58px"><b>${esc(cap(fmtD(r.k, { weekday: 'short', day: 'numeric' }).replace(/\./g, '')))}</b></span><span style="flex:1;font-size:13px;color:var(--mute)">☀️<br><input type="time" data-slw="${r.k}" value="${r.wake}" style="font-size:15px;width:100%"></span><span style="flex:1;font-size:13px;color:var(--mute)">🌙<br><input type="time" data-slb="${r.k}" value="${r.bed}" style="font-size:15px;width:100%"></span></div>`).join('')}</div>`;
  const lines = S.rows.map(r => `${cap(fmtD(r.k, { weekday: 'short', day: 'numeric' }).replace(/\./g, ''))}: ☀️ ${r.wake || '–'} · 🌙 ${r.bed || '–'}${r.dur ? ' · ' + fmtDur(r.dur) : ''}`);
  slText = `🌙 ${t('slTitle')} · ${range}\n${t('slAvgWake')}: ${S.wAvg != null ? fromMin(S.wAvg) : '—'}\n${t('slAvgBed')}: ${S.bAvg != null ? fromMin(S.bAvg) : '—'}\n${t('slAvgDur')}: ${S.dAvg != null ? fmtDur(S.dAvg) : '—'}\n${t('slReg')}: ${reg}${diffTxt ? ' · ' + diffTxt : ''}\n\n` + lines.join('\n');
}
$('#pgBody').addEventListener('click', e => { const n = e.target.closest('[data-sln]'); if (n && pgStack && pgStack.render === renderSleep) { slWk = ymd(addDays(parse(slWk), +n.dataset.sln * 7)); rerenderPage(); } });
$('#pgBody').addEventListener('change', e => {
  if (!pgStack || pgStack.render !== renderSleep) return; const d = e.target.dataset, v = e.target.value;
  if (d.slw) { if (v) logWake(d.slw, v); else { delete (sl()[d.slw] || {}).wake; flush(); } return rerenderPage(); }
  if (d.slb) { if (v) logBed(d.slb, v); else { delete (sl()[d.slb] || {}).bed; flush(); } return rerenderPage(); }
});
$('#pgAct').addEventListener('click', e => { if (e.target.id === 'slShare' && pgStack && pgStack.render === renderSleep) shareModal(slText); });
window.pageSleep = pageSleep;
{
  const _tick = rtTick; rtTick = function () { _tick(); bedPrompt(false); };
}


/* ---------- botones: "Ya me levanté" y "Me voy a acostar" ---------- */
function wakeDialog(key) {
  key = key || todayStr(); const r = RT() || { wake: '06:30' }; const n = new Date(), hm = pad(n.getHours()) + ':' + pad(n.getMinutes()); const usual = RT() ? effWake(RT()) : r.wake;
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard"><h3>${esc(t('rtHello'))}</h3><label>${esc(t('rtAskWake'))}</label><input type="time" id="wdWake" value="${hm}" style="font-size:34px;text-align:center"><div class="chips" style="justify-content:center"><button data-a="now">${esc(t('rtNow'))} (${hm})</button><button data-a="usual">${esc(usual)}</button></div><div class="two"><button class="alt" data-a="x">${esc(t('cancel'))}</button><button data-a="go">${esc(t('slSave'))}</button></div></div>`;
  m.onclick = e => { const a = e.target.dataset.a; if (e.target === m || a === 'x') { m.hidden = true; return; } if (a === 'now') return $('#wdWake').value = hm; if (a === 'usual') return $('#wdWake').value = usual; if (a === 'go') { const w = $('#wdWake').value || hm; m.hidden = true; if (RT()) RT().asked = todayStr(); logWake(key, w); if (!RT()) toast('☀️ ' + t('slWakeSaved')); if (!$('#pg').hidden && pgStack) rerenderPage(); } };
}
window.wakeDialog = wakeDialog;
{
  const _rt = renderToday;
  renderToday = function (body) { _rt(body); body.insertAdjacentHTML('afterbegin', `<div class="chips" style="margin-bottom:8px"><button data-qw="1" class="fchip on" style="background:#7a3bdb;color:#fff">☀️ ${esc(t('rtQWake'))}</button><button data-qb="1" class="fchip on" style="background:#3b4a8a;color:#fff">🌙 ${esc(t('rtQBed'))}</button></div>`); };
  $('#pgBody').addEventListener('click', e => { if (e.target.closest('[data-qw]')) wakeDialog(); if (e.target.closest('[data-qb]')) bedPrompt(true); });
  const _rr = renderRoutine;
  renderRoutine = function (body) { _rr(body); body.insertAdjacentHTML('afterbegin', `<div class="chips" style="margin-bottom:8px"><button data-qw="1" class="fchip on" style="background:#7a3bdb;color:#fff">☀️ ${esc(t('rtQWake'))}</button><button data-qb="1" class="fchip on" style="background:#3b4a8a;color:#fff">🌙 ${esc(t('rtQBed'))}</button></div>`); };
}
// si cambias a mano la hora del bloque "☀️ Levantarme", toda la rutina de ese día se corre
paper.addEventListener('change', e => {
  if (!e.target.classList.contains('tm') || !ed || ed.key === 'notes') return; const row = e.target.closest('.row'); const b = row && findB(row.dataset.id);
  if (b && b.rt === 'wake' && e.target.value && RT()) logWake(ed.key, e.target.value);
});
