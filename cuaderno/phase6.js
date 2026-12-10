'use strict';
/* ===== Fase 6: rutina de la mañana (encuesta, panel, recuadro "¿a qué hora te levantaste?") ===== */
Object.assign(I18N.es, {
  rtTitle: 'Rutina de mañana', rtWake: 'Levantarme', rtHello: 'Buenos días ☀️', rtAskWake: '¿A qué hora te levantaste?', rtNow: 'Ahora', rtStart: 'Iniciar rutina', rtSkip: 'Hoy no',
  rtQ1: 'Cuéntanos tu mañana', rtQ1b: '¿A qué hora te levantas normalmente?', rtDays: 'Días de la rutina', rtQ2: '¿Qué quieres hacer al levantarte?', rtQ2b: 'Marca las actividades y cuántos minutos te tomas en cada una.', rtCustom: 'Otra actividad…', rtMin: 'min', rtAdd: 'Agregar',
  rtQ3: 'Así quedará tu mañana', rtAlarm: 'Avisarme al empezar cada actividad', rtCreate: 'Crear mi rutina', rtBack: 'Atrás', rtNext: 'Siguiente', rtEnds: 'Termina a las', rtNone: 'Elige al menos una actividad',
  rtOn: 'Rutina activa', rtAuto: 'Poner la rutina en mis días automáticamente', rtActs: 'Actividades', rtApply: 'Aplicar a hoy y a los próximos 7 días', rtApplied: 'Rutina aplicada', rtAskNow: 'Preguntarme ahora la hora', rtReset: 'Borrar rutina', rtResetQ: '¿Borrar la rutina y sus actividades de los próximos días?', rtReady: n => `Rutina lista · termina a las ${n}`, rtOffer: '¿Quieres armar tu rutina de mañana (meditación, lectura, ejercicio…)?', rtLater: 'Después', rtYes: 'Armarla', rtUp: 'Subir', rtDown: 'Bajar', rtTotal: 'Duración total', rtName: 'Nombre',
  rtDow: ['D', 'L', 'M', 'X', 'J', 'V', 'S'],
  rtPre: [['Meditación', 10], ['Lectura', 20], ['Ejercicio', 30], ['Estiramiento', 10], ['Ducha', 15], ['Desayuno', 20], ['Diario / gratitud', 10], ['Planear el día', 10], ['Tomar agua', 2], ['Vestirme', 10], ['Orar', 5], ['Caminar', 20]]
});
Object.assign(I18N.en, {
  rtTitle: 'Morning routine', rtWake: 'Wake up', rtHello: 'Good morning ☀️', rtAskWake: 'What time did you get up?', rtNow: 'Now', rtStart: 'Start routine', rtSkip: 'Not today',
  rtQ1: 'Tell us about your morning', rtQ1b: 'What time do you usually get up?', rtDays: 'Routine days', rtQ2: 'What do you want to do after waking up?', rtQ2b: 'Pick the activities and how many minutes each takes.', rtCustom: 'Another activity…', rtMin: 'min', rtAdd: 'Add',
  rtQ3: 'This is how your morning will look', rtAlarm: 'Alert me when each activity starts', rtCreate: 'Create my routine', rtBack: 'Back', rtNext: 'Next', rtEnds: 'Ends at', rtNone: 'Pick at least one activity',
  rtOn: 'Routine on', rtAuto: 'Add the routine to my days automatically', rtActs: 'Activities', rtApply: 'Apply to today and the next 7 days', rtApplied: 'Routine applied', rtAskNow: 'Ask me for the time now', rtReset: 'Delete routine', rtResetQ: 'Delete the routine and its activities from the coming days?', rtReady: n => `Routine ready · ends at ${n}`, rtOffer: 'Want to set up your morning routine (meditation, reading, exercise…)?', rtLater: 'Later', rtYes: 'Set it up', rtUp: 'Up', rtDown: 'Down', rtTotal: 'Total time', rtName: 'Name',
  rtDow: ['S', 'M', 'T', 'W', 'T', 'F', 'S'],
  rtPre: [['Meditation', 10], ['Reading', 20], ['Exercise', 30], ['Stretching', 10], ['Shower', 15], ['Breakfast', 20], ['Journal / gratitude', 10], ['Plan the day', 10], ['Drink water', 2], ['Get dressed', 10], ['Pray', 5], ['Walk', 20]]
});

const RT = () => db.settings.routine;
const toMin = hm => { const [h, m] = (hm || '06:30').split(':').map(Number); return h * 60 + (m || 0); };
const fromMin = x => { x = Math.max(0, Math.min(1439, Math.round(x))); return pad(Math.floor(x / 60)) + ':' + pad(x % 60); };
const rtEnd = (r, wake) => fromMin(toMin(wake) + r.acts.reduce((s, a) => s + (+a.m || 0), 0));
function rtPlan(r, wake) { let t0 = toMin(wake); return r.acts.map(a => { const o = { a, tm: fromMin(t0) }; t0 += +a.m || 0; return o; }); }

/* ---------- generar los bloques de un día ---------- */
function applyRoutine(key, wake) {
  const r = RT(); if (!r) return; const day = db.days[key] || []; const done = {}; day.filter(b => b.rt).forEach(b => { done[b.rt] = b.d; });
  const rest = day.filter(b => !b.rt); const now = Date.now(); const fired = getFired(); let ch = false;
  const head = Object.assign(newBlock('event', '☀️ ' + t('rtWake')), { tm: wake, rt: 'wake', d: !!done.wake });
  const items = rtPlan(r, wake).map(({ a, tm }) => Object.assign(newBlock('todo', `${a.n} · ${a.m} ${t('rtMin')}`), { tm, rt: a.id, d: !!done[a.id], al: r.alarm === false ? null : 0 }));
  [head, ...items].forEach(b => { if (b.al != null) { const [h, mi] = b.tm.split(':').map(Number), ev = parse(key); ev.setHours(h, mi, 0, 0); if (ev.getTime() - b.al * 60000 <= now) { fired[b.id + '|' + key] = now; ch = true; } } });
  if (ch) localStorage.setItem(FIRED, JSON.stringify(fired));
  db.days[key] = [head, ...items, ...rest];
}
function clearRoutineFrom(key) { const day = db.days[key]; if (!day) return; const rest = day.filter(b => !b.rt); if (rest.length) db.days[key] = rest; else delete db.days[key]; }
function ensureRoutine(force) {
  const r = RT(); if (!r || !r.on || !r.acts.length || ed) return false; let ch = false; const today = todayStr(); r.gen = (r.gen || []).filter(k => k >= ymd(addDays(new Date(), -14)));
  if (!r.auto && !force) return false;
  for (let i = 0; i <= 7; i++) {
    const d = addDays(new Date(), i), key = ymd(d); if (!r.days.includes(d.getDay())) continue; if (r.gen.includes(key) && !force) continue;
    if (i === 0 && new Date().getHours() >= 12 && !force) { r.gen.push(key); ch = true; continue; }
    if ((db.days[key] || []).some(b => b.rt) && !force) { r.gen.push(key); ch = true; continue; }
    applyRoutine(key, r.wake); if (!r.gen.includes(key)) r.gen.push(key); ch = true;
  }
  if (ch) { flush(); renderWeek(); } return ch;
}
function applyAll() {
  const r = RT(); if (!r) return; for (let i = 0; i <= 7; i++) { const d = addDays(new Date(), i), key = ymd(d); if (r.on && r.days.includes(d.getDay()) && r.acts.length) { applyRoutine(key, r.wake); if (!(r.gen || []).includes(key)) (r.gen ||= []).push(key); } else clearRoutineFrom(key); }
  flush(); renderWeek(); toast('✓ ' + t('rtApplied'));
}

/* ---------- encuesta paso a paso ---------- */
let W = null;
function startSurvey() {
  const r = RT(); const pre = t('rtPre');
  W = { step: 1, wake: r ? r.wake : '06:30', days: new Set(r ? r.days : [0, 1, 2, 3, 4, 5, 6]), alarm: r ? r.alarm !== false : true,
    acts: pre.map(([n, m], i) => ({ id: 'p' + i, n, m, on: r ? r.acts.some(a => a.n === n) : i < 3 })).concat(r ? r.acts.filter(a => !pre.some(p => p[0] === a.n)).map(a => ({ ...a, on: true })) : []) };
  if (r) r.acts.forEach(a => { const f = W.acts.find(x => x.n === a.n); if (f) f.m = a.m; });
  surveyView();
}
function surveyView() {
  const m = $('#modal'); m.hidden = false; const s = W.step; let h = '';
  if (s === 1) h = `<h3>☀️ ${esc(t('rtQ1'))}</h3><label>${esc(t('rtQ1b'))}</label><input type="time" id="svWake" value="${W.wake}" style="font-size:28px;text-align:center"><label>${esc(t('rtDays'))}</label><div class="chips">${t('rtDow').map((d, i) => `<button data-sd="${i}" class="${W.days.has(i) ? 'on' : ''}">${esc(d)}</button>`).join('')}</div>`;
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
  if (W.step === 1 && $('#svWake')) W.wake = $('#svWake').value || W.wake;
  if (a === 'add') { const n = $('#svName').value.trim(); if (!n) return; W.acts.push({ id: 'c' + Date.now(), n, m: Math.max(1, +$('#svMin').value || 15), on: true }); return surveyView(); }
  if (a === 'back') { W.step--; return surveyView(); }
  if (a === 'next') { if (W.step === 1 && !W.days.size) return; if (W.step === 2 && !W.acts.some(x => x.on)) return toast(t('rtNone')); W.step++; return surveyView(); }
  if (a === 'ok') {
    W.alarm = $('#svAl') ? $('#svAl').checked : W.alarm; const acts = W.acts.filter(x => x.on).map((x, i) => ({ id: 'a' + i + '_' + (x.id.startsWith('c') ? x.id : x.n.slice(0, 3)), n: x.n, m: x.m }));
    const old = RT(); db.settings.routine = { on: true, wake: W.wake, days: [...W.days].sort(), alarm: W.alarm, auto: old ? old.auto !== false : true, acts, gen: [], asked: old ? old.asked : '' };
    m.hidden = true; applyAll(); toast('✓ ' + t('rtReady')(rtEnd(RT(), RT().wake)), 4000); if (!$('#pg').hidden && pgStack && pgStack.title === t('rtTitle')) rerenderPage();
  }
}

/* ---------- panel de edición ---------- */
function pageRoutine() { if (!RT()) return startSurvey(); openPage(t('rtTitle'), renderRoutine, `<button class="txt" id="rtWiz">✎</button>`); }
function renderRoutine(body) {
  const r = RT(); if (!r) { closePage(); return; } const plan = rtPlan(r, r.wake); const tot = r.acts.reduce((s, a) => s + (+a.m || 0), 0);
  const have = new Set(r.acts.map(a => a.n)); const pre = t('rtPre').filter(([n]) => !have.has(n));
  body.innerHTML = `<div class="plist"><div class="pit"><span class="ptx">${esc(t('rtOn'))}</span><div class="seg"><button data-rt="on" data-v="1" class="${r.on ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="on" data-v="0" class="${!r.on ? 'on' : ''}">${esc(t('no'))}</button></div></div>
   <div class="pit"><span class="ptx">☀️ ${esc(t('rtQ1b'))}</span><input type="time" id="rtWakeIn" value="${r.wake}" style="font-size:20px"></div>
   <div class="pit" style="display:block"><div class="ptx" style="margin-bottom:6px">${esc(t('rtDays'))}</div><div class="chips">${t('rtDow').map((d, i) => `<button data-rtd="${i}" class="${r.days.includes(i) ? 'on' : ''}">${esc(d)}</button>`).join('')}</div></div>
   <div class="pit"><span class="ptx">${esc(t('rtAlarm'))}</span><div class="seg"><button data-rt="alarm" data-v="1" class="${r.alarm !== false ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="alarm" data-v="0" class="${r.alarm === false ? 'on' : ''}">${esc(t('no'))}</button></div></div>
   <div class="pit"><span class="ptx">${esc(t('rtAuto'))}</span><div class="seg"><button data-rt="auto" data-v="1" class="${r.auto !== false ? 'on' : ''}">${esc(t('yes'))}</button><button data-rt="auto" data-v="0" class="${r.auto === false ? 'on' : ''}">${esc(t('no'))}</button></div></div></div>
  <div class="hsec">${esc(t('rtActs'))} · ${tot} ${esc(t('rtMin'))} · ${esc(t('rtEnds'))} ${rtEnd(r, r.wake)}</div>
  <div class="plist">${plan.map(({ a, tm }, i) => `<div class="pit"><b style="flex:none;width:50px">${tm}</b><input data-rn="${i}" value="${esc(a.n)}" style="flex:1;min-width:0;font-size:16px"><input data-rm="${i}" type="number" min="1" max="240" value="${a.m}" style="width:58px;text-align:center"><span class="pbtns"><button data-ru="${i}" aria-label="${esc(t('rtUp'))}">▲</button><button data-rd="${i}" aria-label="${esc(t('rtDown'))}">▼</button><button data-rx="${i}">✕</button></span></div>`).join('')}</div>
  <div class="hsec">${esc(t('rtAdd'))}</div><div class="chips">${pre.map(([n, m]) => `<button data-rp="${esc(n)}|${m}">+ ${esc(n)} · ${m}</button>`).join('')}</div>
  <div class="chk" style="margin-top:8px"><input id="rtNewN" placeholder="${esc(t('rtCustom'))}" style="flex:1"><input id="rtNewM" type="number" min="1" max="240" value="15" style="width:64px;text-align:center"><button data-rtadd="1" class="fchip on" style="background:#7a3bdb;color:#fff">${esc(t('rtAdd'))}</button></div>
  <button class="rvbtn" id="rtApply">${esc(t('rtApply'))}</button><button class="rvbtn alt" id="rtAskNow">${esc(t('rtAskNow'))}</button><button class="rvbtn alt" id="rtDel" style="color:#d33">${esc(t('rtReset'))}</button>`;
}
const rtSave = () => { flush(); rerenderPage(); };
$('#pgBody').addEventListener('click', e => {
  const r = RT(); if (!r || !pgStack || pgStack.title !== t('rtTitle')) return; const d = e.target.closest('button') && e.target.closest('button').dataset; const id = e.target.id;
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
  const r = RT(); if (!r || !pgStack || pgStack.title !== t('rtTitle')) return; const d = e.target.dataset;
  if (e.target.id === 'rtWakeIn') { r.wake = e.target.value || r.wake; return rtSave(); }
  if (d.rn !== undefined) { r.acts[+d.rn].n = e.target.value.trim() || r.acts[+d.rn].n; return flush(); }
  if (d.rm !== undefined) { r.acts[+d.rm].m = Math.max(1, +e.target.value || 1); return rtSave(); }
});
$('#pgAct').addEventListener('click', e => { if (e.target.id === 'rtWiz') startSurvey(); });

/* ---------- recuadro de la mañana: ¿a qué hora te levantaste? ---------- */
function routinePrompt(force) {
  const r = RT(); if (!r || !r.on || !r.acts.length) return; const now = new Date(), today = todayStr();
  if (!force && (r.asked === today || !r.days.includes(now.getDay()) || now.getHours() < 3 || now.getHours() >= 13)) return;
  if (!force && (ed || !$('#modal').hidden || !$('#pg').hidden || !$('#lock').hidden)) return;
  r.asked = today; flush(); const m = $('#modal'); m.hidden = false; const nowHM = pad(now.getHours()) + ':' + pad(now.getMinutes());
  m.innerHTML = `<div class="mcard"><h3>${esc(t('rtHello'))}</h3><label>${esc(t('rtAskWake'))}</label><input type="time" id="rpWake" value="${nowHM}" style="font-size:34px;text-align:center"><div class="chips" style="justify-content:center"><button data-a="now">${esc(t('rtNow'))} (${nowHM})</button><button data-a="usual">${esc(r.wake)}</button></div><div class="two"><button class="alt" data-a="skip">${esc(t('rtSkip'))}</button><button data-a="go">${esc(t('rtStart'))}</button></div></div>`;
  m.onclick = e => {
    const a = e.target.dataset.a; if (e.target === m || a === 'skip') { m.hidden = true; return; } if (a === 'now') return $('#rpWake').value = nowHM; if (a === 'usual') return $('#rpWake').value = r.wake;
    if (a === 'go') { const w = $('#rpWake').value || nowHM; m.hidden = true; r.gen = (r.gen || []).filter(k => k !== today); r.gen.push(today); applyRoutine(today, w); flush(); renderWeek(); toast('☀️ ' + t('rtReady')(rtEnd(r, w)), 4500); }
  };
}
function routineOffer() {
  if (RT() || db.settings.rtOffered || ed || !$('#modal').hidden || !$('#pg').hidden) return; db.settings.rtOffered = true; flush();
  const m = $('#modal'); m.hidden = false; m.innerHTML = `<div class="mcard"><h3>☀️ ${esc(t('rtTitle'))}</h3><p>${esc(t('rtOffer'))}</p><div class="two"><button class="alt" data-a="x">${esc(t('rtLater'))}</button><button data-a="go">${esc(t('rtYes'))}</button></div></div>`;
  m.onclick = e => { const a = e.target.dataset.a; if (e.target === m || a === 'x') m.hidden = true; if (a === 'go') startSurvey(); };
}
const rtTick = () => { if (!db || (typeof ed !== 'undefined' && ed)) return; ensureRoutine(false); routinePrompt(false); };
setTimeout(() => { rtTick(); routineOffer(); }, 4500);
document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(rtTick, 800); });
window.pageRoutine = pageRoutine;
