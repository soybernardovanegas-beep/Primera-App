'use strict';
/* ===== Fase 8: cierre del día (10 pm) → tabla "Ciclo de éxito" en Google Sheets ===== */
Object.assign(I18N.es, {
  ciT: 'Revisar tu día', ciAsk: 'Cuéntame cómo te fue hoy', ciLl: 'Llamadas', ciPl: 'Presentaciones (planes)', ciSg: 'Personas en seguimiento', ciPr: 'Nuevos prospectos',
  ciSave: 'Guardar y enviar', ciSkip: 'Ahora no', ciSaved: 'Cierre guardado', ciSent: 'Enviado a tu tabla ✓', ciPend: 'Guardado. Se enviará cuando haya conexión', ciNoConn: 'Guardado. Falta conectar tu hoja (Ajustes → Cierre del día)',
  ciSet: 'Cierre del día', ciOn: 'Preguntarme cada noche', ciHour: 'Hora de la notificación', ciWHour: 'Mostrar en el widget desde', ciConn: 'Conexión con Google Sheets', ciUrl: 'URL de la aplicación web', ciTok: 'Clave (token)', ciCols: 'Columnas de la hoja', ciSheet: 'Pestaña', ciTest: 'Probar conexión', ciOk: 'Conectado: fila', ciFail: 'No se pudo', ciHelp: 'Pasos: abre tu hoja → Extensiones → Apps Script → pega el script de la carpeta apps-script → Implementar → Aplicación web (ejecutar como yo, acceso: cualquiera) → copia la URL aquí.', ciSendNow: 'Reenviar', ciToday: 'Hoy', cmdT: 'Dile a la IA qué agregar', cmdPh: 'Ej: agrega llamar a Pedro el viernes a las 3 pm', cmdGo: 'Agregar', cmdWait: 'Entendiendo…', cmdAdded: 'Agregado', cmdUndo: 'Deshacer', cmdNone: 'No encontré ninguna tarea en lo que escribiste.', cmdNoHour: 'sin hora', cmdHint: 'Si no dices la hora, queda sin hora. Si no dices el día, va para hoy.', galaGo: 'Generar GALA de la semana (hoja)', galaDone: 'Listo: quedó en la pestaña "GALA semanal" de tu hoja.', galaG: 'Gratitud', galaA: 'Alegrías', galaL: 'Logros', galaAp: 'Aprendizajes', galaF: 'Enfoque próxima semana', aiSaveGo: 'Guardar y analizar con IA', aiWeek: 'Analizar mi semana con IA', aiWait: 'Analizando con Gemini…', aiRecs: 'Recomendaciones', aiUse: 'Usar como meta de mañana', aiUsed: 'Meta guardada', aiClose: 'Cerrar', aiErr: 'No se pudo analizar', aiKeyHelp: 'Falta la clave de Gemini: en Apps Script → Configuración del proyecto → Propiedades de la secuencia de comandos → añade GEMINI_KEY.', ciDiag: 'Probar notificación (en 15 s)', ciNoPerm: 'Notificaciones apagadas', ciNone: 'Sin programar', ciWeb: 'solo en la app', ciTestIn: 'Llegará en 15 segundos. Bloquea la pantalla para probar.', ciEf: 'Esforzarme al máximo', ciPe: 'Estar presente', ciAg: 'Estar agradecido', ciRu: 'Centrarme en mi rutina', ciAp: '¿Qué aprendí hoy?', ciApPh: 'Escribe lo que aprendiste...', ciGr: '¿Qué agradezco hoy?', ciGrPh: 'Escribe por lo que estás agradecido...', ciMe: 'Meta más importante para mañana', ciMePh: 'Tu meta principal para mañana: nuevos prospectos, llamadas, presentaciones…', ciColsX: 'Columnas de evaluación y textos'
});
Object.assign(I18N.en, {
  ciT: 'Review your day', ciAsk: 'Tell me how your day went', ciLl: 'Calls', ciPl: 'Presentations (plans)', ciSg: 'People in follow-up', ciPr: 'New prospects',
  ciSave: 'Save and send', ciSkip: 'Not now', ciSaved: 'Saved', ciSent: 'Sent to your sheet ✓', ciPend: 'Saved. Will send when online', ciNoConn: 'Saved. Connect your sheet (Settings → Day review)',
  ciSet: 'Day review', ciOn: 'Ask me every night', ciHour: 'Notification time', ciWHour: 'Show on widget from', ciConn: 'Google Sheets connection', ciUrl: 'Web app URL', ciTok: 'Key (token)', ciCols: 'Sheet columns', ciSheet: 'Tab', ciTest: 'Test connection', ciOk: 'Connected: row', ciFail: 'Failed', ciHelp: 'Steps: open your sheet → Extensions → Apps Script → paste the script from the apps-script folder → Deploy → Web app (run as me, access: anyone) → paste the URL here.', ciSendNow: 'Resend', ciToday: 'Today', cmdT: 'Tell the AI what to add', cmdPh: 'E.g. add call Pedro Friday at 3 pm', cmdGo: 'Add', cmdWait: 'Understanding…', cmdAdded: 'Added', cmdUndo: 'Undo', cmdNone: 'I found no task in what you wrote.', cmdNoHour: 'no time', cmdHint: 'No time given = task without time. No day = today.', galaGo: 'Generate weekly GALA (sheet)', galaDone: 'Done: saved in the "GALA semanal" tab of your sheet.', galaG: 'Gratitude', galaA: 'Joys', galaL: 'Achievements', galaAp: 'Learnings', galaF: 'Focus for next week', aiSaveGo: 'Save and analyze with AI', aiWeek: 'Analyze my week with AI', aiWait: 'Analyzing with Gemini…', aiRecs: 'Recommendations', aiUse: 'Use as tomorrow goal', aiUsed: 'Goal saved', aiClose: 'Close', aiErr: 'Could not analyze', aiKeyHelp: 'Gemini key missing: Apps Script → Project settings → Script properties → add GEMINI_KEY.', ciDiag: 'Test notification (15 s)', ciNoPerm: 'Notifications off', ciNone: 'Not scheduled', ciWeb: 'app only', ciTestIn: 'Arrives in 15 seconds. Lock the screen to test.', ciEf: 'Giving my best', ciPe: 'Being present', ciAg: 'Being grateful', ciRu: 'Focusing on my routine', ciAp: 'What did I learn today?', ciApPh: 'Write what you learned...', ciGr: 'What am I grateful for?', ciGrPh: 'Write what you are grateful for...', ciMe: 'Most important goal for tomorrow', ciMePh: 'Your main goal for tomorrow: new prospects, calls, presentations…', ciColsX: 'Rating and text columns'
});
const CI = () => (db.cierre ||= {});
const CS = () => { const s = db.settings.cierre || {}; return { on: s.on !== false, hour: s.hour || '22:00', whour: s.whour || '21:00', url: s.url || '', token: s.token || '', sheet: s.sheet || 'números semanales', cols: { ll: 'B', pl: 'E', sg: 'F', pr: 'D', ef: 'L', pe: 'M', ag: 'N', ru: 'O', ap: 'P', gr: 'Q', me: 'R', rs: 'S', ...(s.cols || {}) } }; };
const CKEYS = ['ll', 'pl', 'sg', 'pr', 'ef', 'pe', 'ag', 'ru', 'ap', 'gr', 'me', 'rs'];
const RATE = ['ef', 'pe', 'ag', 'ru'], RLAB = ['Sin evaluar', 'Muy bajo', 'Bajo', 'Normal', 'Bien', 'Excelente'];
const csSet = patch => { db.settings.cierre = { ...(db.settings.cierre || {}), ...patch }; flush(); };
const cierreKey = () => { const n = new Date(); return n.getHours() < 3 ? ymd(addDays(n, -1)) : ymd(n); };
const dayLabel = k => { const d = parse(k); const f = (o) => new Intl.DateTimeFormat('es-CO', o).format(d); return `${f({ weekday: 'long' })} ${d.getDate()} de ${f({ month: 'long' })}`.toLowerCase(); };

/* ---- enviar a la hoja ---- */
async function cierreCall(extra) {
  const s = CS(); if (!s.url) throw new Error('sin URL'); const p = new URLSearchParams({ token: s.token, sheet: s.sheet, cols: JSON.stringify(s.cols), ...extra });
  const r = await fetch(s.url + (s.url.includes('?') ? '&' : '?') + p.toString(), { redirect: 'follow' }); const j = await r.json(); if (!j.ok) throw new Error(j.error || 'error'); return j;
}
async function sendCierre(key) {
  const c = CI()[key], s = CS(); if (!c || !s.url) return false;
  try { await cierreCall({ date: key, label: dayLabel(key), ll: c.ll, pl: c.pl, sg: c.sg, pr: c.pr, ef: c.ef || 0, pe: c.pe || 0, ag: c.ag || 0, ru: c.ru || 0, ap: c.ap || '', gr: c.gr || '', me: c.me || '', rs: c.rs == null ? '' : c.rs }); c.sent = 1; flush(); return true; } catch (e) { c.err = String(e.message || e); return false; }
}
async function retryCierre() { if (!CS().url) return; for (let i = 0; i < 7; i++) { const k = ymd(addDays(new Date(), -i)); if (CI()[k] && !CI()[k].sent) await sendCierre(k); } }
setTimeout(retryCierre, 6000); document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(retryCierre, 1500); });

/* ---- ventana del cierre ---- */
function cierreOpen(key) {
  key = key || cierreKey(); const c = CI()[key] || { ll: 0, pl: 0, sg: 0, pr: 0 }; const m = $('#modal'); m.hidden = false; $('#pop') && ($('#pop').hidden = true);
  const row = (id, ic, lab, v) => `<div class="pit" style="display:flex;align-items:center;gap:8px"><span style="font-size:20px">${ic}</span><span class="ptx" style="flex:1">${esc(t(lab))}</span><button type="button" data-ci="-" data-f="${id}" class="fchip" style="width:38px">−</button><input type="number" min="0" id="ci_${id}" value="${v || 0}" inputmode="numeric" style="width:56px;text-align:center;font-size:20px"><button type="button" data-ci="+" data-f="${id}" class="fchip on" style="width:38px;background:#7a3bdb;color:#fff">+</button></div>`;
  const rate = (id, ic, lab, v) => `<div style="margin-top:10px"><div style="font-weight:600">${ic} ${esc(lab)} <small data-rl="${id}" style="font-weight:400;color:var(--mute)">· ${RLAB[v || 0]}</small></div><div data-rate="${id}" data-v="${v || 0}" style="display:flex;gap:6px;margin-top:4px">${[1, 2, 3, 4, 5].map(n => `<button type="button" data-rv="${n}" class="fchip${(v || 0) === n ? ' on' : ''}" style="flex:1;height:38px;border-radius:10px;${(v || 0) === n ? 'background:#7a3bdb;color:#fff' : 'background:var(--bar)'}">${n}</button>`).join('')}</div></div>`;
  const txt = (id, lab, ph, v) => `<label>${esc(lab)}</label><textarea id="ci_${id}" rows="2" placeholder="${esc(ph)}" style="width:100%;font:inherit;font-size:16px;padding:10px;border:1px solid var(--rule);border-radius:10px;background:transparent;color:inherit">${esc(v || '')}</textarea>`;
  m.innerHTML = `<div class="mcard"><h3>🌙 ${esc(t('ciT'))}</h3><p style="margin:0 0 8px;color:var(--mute)">${esc(t('ciAsk'))} · ${esc(dayLabel(key))}</p><div class="plist">${row('ll', '📞', 'ciLl', c.ll)}${row('pl', '📊', 'ciPl', c.pl)}${row('sg', '🔁', 'ciSg', c.sg)}${row('pr', '🚀', 'ciPr', c.pr)}</div>${window.socialLineHTML ? socialLineHTML(key) : ''}
    ${rate('ef', '💪', t('ciEf'), c.ef)}${rate('pe', '🧘', t('ciPe'), c.pe)}${rate('ag', '🙏', t('ciAg'), c.ag)}${rate('ru', '☀️', t('ciRu'), c.ru)}
    ${txt('ap', t('ciAp'), t('ciApPh'), c.ap)}${txt('gr', t('ciGr'), t('ciGrPh'), c.gr)}${txt('me', t('ciMe'), t('ciMePh'), c.me)}<div class="two" style="margin-top:12px"><button class="alt" data-a="skip">${esc(t('ciSkip'))}</button><button data-a="save">${esc(t('ciSave'))}</button></div><button class="full" data-a="saveai" style="width:100%;margin-top:8px;background:#2c6bed;color:#fff;padding:13px;border-radius:12px;font-weight:600;font-size:16px">🧠 ${esc(t('aiSaveGo'))}</button></div>`;
  m.onclick = async e => {
    if (e.target === m || e.target.dataset.a === 'skip') { m.hidden = true; return; }
    const rv = e.target.closest('[data-rv]'); if (rv) { const g = rv.closest('[data-rate]'); const n = +rv.dataset.rv; const nv = +g.dataset.v === n ? 0 : n; g.dataset.v = nv; g.querySelectorAll('[data-rv]').forEach(x => { const on = +x.dataset.rv === nv; x.classList.toggle('on', on); x.style.background = on ? '#7a3bdb' : 'var(--bar)'; x.style.color = on ? '#fff' : ''; }); const sm = m.querySelector(`[data-rl="${g.dataset.rate}"]`); if (sm) sm.textContent = '· ' + RLAB[nv]; return; }
    const b = e.target.closest('[data-ci]'); if (b) { const i = $('#ci_' + b.dataset.f); i.value = Math.max(0, (+i.value || 0) + (b.dataset.ci === '+' ? 1 : -1)); return; }
    if (e.target.dataset.a === 'save' || e.target.dataset.a === 'saveai') {
      const goAi = e.target.dataset.a === 'saveai'; try { if (window.socialSync) await Promise.race([socialSync(3), new Promise(r => setTimeout(r, 2500))]); } catch (er) { }
      const g = id => Math.max(0, Math.round(+$('#ci_' + id).value || 0)); const rt = id => +m.querySelector(`[data-rate="${id}"]`).dataset.v || 0, tx = id => ($('#ci_' + id).value || '').trim(); CI()[key] = { ll: g('ll'), pl: g('pl'), sg: g('sg'), pr: g('pr'), ef: rt('ef'), pe: rt('pe'), ag: rt('ag'), ru: rt('ru'), ap: tx('ap'), gr: tx('gr'), me: tx('me'), rs: window.socialMin ? socialMin(key) : null, ts: Date.now(), sent: 0 }; flush(); m.hidden = true; window.pushWidget && pushWidget();
      if (!CS().url) return toast(t('ciNoConn'), 5000); toast('…'); const ok = await sendCierre(key); if (goAi) return cierreAnalyze(key, 'day'); toast(ok ? t('ciSent') : t('ciPend'), 4000);
    }
  };
}
window.cierreOpen = cierreOpen;
window.cierreFromAlarm = tag => { const k = String(tag).split('|')[1] || cierreKey(); cierreOpen(k); };

/* ---- aviso automático al abrir la app pasada la hora ---- */
function cierrePrompt() {
  const s = CS(); if (!s.on) return; const n = new Date(); const [h, mi] = s.hour.split(':').map(Number); const key = cierreKey(); const late = n.getHours() < 3;
  if (!late && n.getHours() * 60 + n.getMinutes() < h * 60 + mi) return; if (CI()[key] || s.asked === key) return;
  if ((typeof ed !== 'undefined' && ed) || !$('#modal').hidden || !$('#pg').hidden || !$('#lock').hidden) return; csSet({ asked: key }); cierreOpen(key);
}
setTimeout(cierrePrompt, 5200); setInterval(cierrePrompt, 60000); document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(cierrePrompt, 1200); });

/* ---- notificación a la hora elegida ---- */
{
  const _al = alarmList;
  alarmList = function (key) {
    const out = _al(key); const s = CS(); if (!s.on || CI()[key]) return out;
    out.push({ id: `cierre|${key}`, key, x: '🌙 ' + t('ciT'), tm: s.hour, al: 0 }); return out;
  };
  const _n = notify;
  notify = function (title, body, tag) {
    if (tag && String(tag).startsWith('cierre|')) { toast('🌙 ' + title, 5000); beep(); navigator.vibrate && navigator.vibrate([200, 100, 200]); if (!$('#lock').hidden) return; setTimeout(() => cierreFromAlarm(tag), 300);
      if ('Notification' in window && Notification.permission === 'granted' && navigator.serviceWorker) navigator.serviceWorker.getRegistration().then(r => r && r.showNotification(title, { body, tag, icon: 'icons/icon-192.png' })).catch(() => {}); return; }
    return _n.apply(this, arguments);
  };
  const _md = markDoneByTag; markDoneByTag = function (tag) { if (String(tag).startsWith('cierre|')) return; return _md(tag); };
}

/* ---- ajustes ---- */
{
  const _rs = renderSettings;
  renderSettings = function () {
    _rs(); if (setView !== 'main') return; const s = CS();
    const g = document.createElement('div'); g.className = 'grp';
    g.innerHTML = `<div class="item">🌙 ${esc(t('ciSet'))}<div class="seg"><button data-p8="on" data-v="1" class="${s.on ? 'on' : ''}">${esc(t('yes'))}</button><button data-p8="on" data-v="0" class="${!s.on ? 'on' : ''}">${esc(t('no'))}</button></div></div>
      <div class="item">${esc(t('ciHour'))}<input type="time" id="p8hour" value="${esc(s.hour)}" style="font-size:18px"></div>
      <div class="item">${esc(t('ciWHour'))}<input type="time" id="p8whour" value="${esc(s.whour)}" style="font-size:18px"></div>
      <button class="item" id="p8conn">${esc(t('ciConn'))}<span class="v">${s.url ? '✓' : '—'}</span></button><button class="item" id="p8diag">${esc(t('ciDiag'))}<span class="v" id="p8diagv">…</span></button><button class="item" id="p8gala">🌟 ${esc(t('galaGo'))}</button><button class="item" id="p8ai">🧠 ${esc(t('aiWeek'))}</button><button class="item" id="p8now">${esc(t('ciT'))} · ${esc(t('ciToday'))}</button>`;
    $('#setBody').prepend(g);
    if (window.nativeCierreInfo) nativeCierreInfo().then(i => { const el = $('#p8diagv'); if (!el) return; el.textContent = i.perm !== 'on' ? '⚠ ' + t('ciNoPerm') : i.cierre ? '✓ ' + new Date(i.next).toLocaleString(loc(), { weekday: 'short', hour: '2-digit', minute: '2-digit' }) : '⚠ ' + t('ciNone'); }).catch(() => { const el = $('#p8diagv'); if (el) el.textContent = '?'; });
    else { const el = $('#p8diagv'); if (el) el.textContent = t('ciWeb'); }
  };
  $('#setBody').addEventListener('click', e => {
    const p = e.target.closest('[data-p8]'); if (p) { csSet({ on: p.dataset.v === '1' }); renderSettings(); window.nativeSoonResched && nativeSoonResched(); return; }
    if (e.target.closest('#p8diag')) { if (window.nativeCierreTest) { nativeCierreTest().then(() => toast(t('ciTestIn'), 5000)).catch(er => toast(String(er && er.message || er), 5000)); } else { notify('🌙 ' + t('ciT'), 'Prueba', 'cierre|' + todayStr()); } return; }
    if (e.target.closest('#p8gala')) { $('#setBack').click(); galaWeek(); return; }
    if (e.target.closest('#p8ai')) { $('#setBack').click(); cierreAnalyze(todayStr(), 'week'); return; }
    if (e.target.closest('#p8now')) { $('#setBack').click(); cierreOpen(todayStr()); }
    if (e.target.closest('#p8conn')) { $('#setBack').click(); cierreConfig(); }
  });
  $('#setBody').addEventListener('change', e => { if (e.target.id === 'p8whour') { csSet({ whour: e.target.value || '21:00' }); window.nativePushWidget && nativePushWidget(); }
    if (e.target.id === 'p8hour') { csSet({ hour: e.target.value || '22:00' }); window.nativeSoonResched && nativeSoonResched(); } });
}
function cierreConfig() {
  const s = CS(); const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard"><h3>${esc(t('ciConn'))}</h3><p style="font-size:13px;color:var(--mute);margin:0 0 8px">${esc(t('ciHelp'))}</p>
    <label>${esc(t('ciUrl'))}</label><input id="cfUrl" value="${esc(s.url)}" placeholder="https://script.google.com/macros/s/…/exec" autocomplete="off">
    <label>${esc(t('ciTok'))}</label><input id="cfTok" type="password" value="${esc(s.token)}" autocomplete="off">
    <label>${esc(t('ciSheet'))}</label><input id="cfSheet" value="${esc(s.sheet)}">
    <label>${esc(t('ciCols'))}</label><div style="display:grid;grid-template-columns:repeat(4,1fr);gap:6px;text-align:center"><small>${esc(t('ciLl'))}</small><small>${esc(t('ciPl'))}</small><small>${esc(t('ciSg'))}</small><small>${esc(t('ciPr'))}</small>${['ll', 'pl', 'sg', 'pr'].map(k => `<input id="cf_${k}" value="${esc(s.cols[k])}" maxlength="2" style="text-align:center;text-transform:uppercase">`).join('')}</div>
    <label>${esc(t('ciColsX'))}</label><div style="display:grid;grid-template-columns:repeat(8,1fr);gap:4px;text-align:center"><small>💪</small><small>🧘</small><small>🙏</small><small>☀️</small><small>📖</small><small>🙌</small><small>🎯</small><small>📱</small>${['ef', 'pe', 'ag', 'ru', 'ap', 'gr', 'me', 'rs'].map(k => `<input id="cf_${k}" value="${esc(s.cols[k])}" maxlength="2" style="text-align:center;text-transform:uppercase;padding:8px 2px">`).join('')}</div>
    <div id="cfMsg" style="min-height:20px;margin-top:8px;font-size:14px"></div><div class="two"><button class="alt" data-a="test">${esc(t('ciTest'))}</button><button data-a="ok">${esc(t('save'))}</button></div></div>`;
  const read = () => ({ url: $('#cfUrl').value.trim(), token: $('#cfTok').value.trim(), sheet: $('#cfSheet').value.trim() || 'números semanales', cols: Object.fromEntries(CKEYS.map(k => [k, ($('#cf_' + k).value || '').trim().toUpperCase()])) });
  m.onclick = async e => {
    if (e.target === m) { m.hidden = true; return; } const a = e.target.dataset.a; if (!a) return;
    csSet(read()); if (a === 'ok') { m.hidden = true; retryCierre(); return; }
    const out = $('#cfMsg'); out.textContent = '…'; try { const j = await cierreCall({ test: 1, label: dayLabel(todayStr()) }); out.textContent = `✓ ${t('ciOk')} ${j.row}`; out.style.color = '#2f9e44'; } catch (er) { out.textContent = `✗ ${t('ciFail')}: ${er.message}`; out.style.color = '#d33'; }
  };
}
window.cierreConfig = cierreConfig;

/* ---- deshacer en el editor ---- */
{
  let stack = [], last = null, lastT = 0, lastKey = null;
  const cur = () => ed ? JSON.stringify(blocksOf(ed.key) || []) : null;
  const ids = s => JSON.parse(s).map(b => b.id + (b.d ? '1' : '0') + (b.tm || '') + (b.ind || 0)).join();
  const btn = () => $('#tbUndo');
  const upd = () => { const b = btn(); if (b) b.disabled = !stack.length; };
  const _fl = flush;
  flush = function () {
    _fl.apply(this, arguments);
    if (!ed) { last = null; return; }
    const s = cur();
    if (lastKey !== ed.key || last === null) { lastKey = ed.key; stack = []; last = s; lastT = 0; upd(); return; }
    if (s === last) return;
    const now = Date.now(), typing = ids(s) === ids(last) && now - lastT < 1500;
    if (!typing) { stack.push(last); if (stack.length > 60) stack.shift(); }
    lastT = now; last = s; upd();
  };
  const _oe = openEditor;
  openEditor = function (key) { stack = []; last = null; lastKey = null; _oe.apply(this, arguments); last = cur(); lastKey = key; upd(); };
  document.addEventListener('click', e => {
    if (!e.target.closest('#tbUndo') || !ed || !stack.length) return;
    const prev = stack.pop(); const arr = JSON.parse(prev);
    if (ed.key === 'notes') db.notes = arr; else db.days[ed.key] = arr;
    last = prev; lastT = 0; flush(); closePop();
    renderRows(); document.querySelectorAll('#paper textarea').forEach(grow); upd(); toast('↩ ' + t('undone'), 1200);
  });
  document.addEventListener('mousedown', e => { if (e.target.closest('#tbUndo')) e.preventDefault(); });
  Object.assign(I18N.es, { undone: 'Deshecho' }); Object.assign(I18N.en, { undone: 'Undone' });
}

/* ---- análisis con IA (Gemini, a través de tu Apps Script: la clave no está en la app) ---- */
function aiCtx(key) {
  const L = [], bl = db.days[key] || [], rt = bl.filter(b => b.rt && b.rt !== 'bed' && b.rt !== 'wake'), man = bl.filter(b => !b.rt && b.t !== 'text' && b.x.trim());
  L.push(`Rutina hoy: ${rt.filter(b => b.d).length}/${rt.length}`); L.push(`Tareas manuales hoy: ${man.filter(b => b.d).length}/${man.length}` + (man.filter(b => !b.d).length ? ` (pendientes: ${man.filter(b => !b.d).slice(0, 5).map(b => b.x.slice(0, 40)).join('; ')})` : ''));
  const pm = (db.pomo || []).filter(p => p.d === key).reduce((a, p) => a + (+p.m || 0), 0); if (pm) L.push(`Minutos de enfoque (pomodoro): ${pm}`);
  const sl = []; for (let i = 0; i < 4; i++) { const k = ymd(addDays(parse(key), -i)); const s = (db.sleep || {})[k]; if (s) sl.push(`${k.slice(5)} despertó ${s.wake || '?'} durmió ${s.bed || '?'}`); } if (sl.length) L.push('Sueño: ' + sl.join(', '));
  const hb = (db.habits || []).map(h => { let n = 0; for (let i = 0; i < 7; i++) if (h.log[ymd(addDays(parse(key), -i))]) n++; return `${h.n} ${n}/7`; }); if (hb.length) L.push('Hábitos últimos 7 días: ' + hb.join(', '));
  if (window.socialMin) { const sm = socialMin(key); if (sm != null) L.push(`Redes sociales hoy: ${sm} min` + (window.socialAiLine ? socialAiLine(key) : '')); }
  const c = CI()[key]; if (c) L.push(`Cierre hoy: llamadas ${c.ll}, planes ${c.pl}, seguimiento ${c.sg}, prospectos ${c.pr}; esfuerzo ${c.ef || '-'}, presente ${c.pe || '-'}, gratitud ${c.ag || '-'}, rutina ${c.ru || '-'}; aprendí: ${(c.ap || '').slice(0, 150)}; agradezco: ${(c.gr || '').slice(0, 150)}`);
  return L.join('\n').slice(0, 1500);
}
async function cierreAnalyze(key, mode) {
  const m = $('#modal'); m.hidden = false; m.innerHTML = `<div class="mcard"><h3>🧠 ${esc(t('ciT'))}</h3><p>${esc(t('aiWait'))}</p></div>`; m.onclick = null;
  let r; try { if (!CS().url) throw new Error(t('ciNoConn')); r = await cierreCall({ analyze: mode, date: key, label: dayLabel(key), ctx: aiCtx(key) }); }
  catch (er) { const msg = String(er.message || er); m.innerHTML = `<div class="mcard"><h3>🧠 ${esc(t('aiErr'))}</h3><p style="font-size:14px">${esc(msg)}</p>${/GEMINI_KEY/.test(msg) ? `<p style="font-size:13px;color:var(--mute)">${esc(t('aiKeyHelp'))}</p>` : ''}<div class="two"><button data-a="x">${esc(t('aiClose'))}</button></div></div>`; m.onclick = e => { if (e.target === m || e.target.dataset.a) m.hidden = true; }; return; }
  if (mode === 'day' && CI()[key]) { CI()[key].ai = { a: r.analisis, r: r.recomendaciones, m: r.meta, ts: Date.now() }; flush(); }
  m.innerHTML = `<div class="mcard"><h3>🧠 ${esc(mode === 'week' ? t('aiWeek') : t('ciT'))}</h3><p style="line-height:1.45">${esc(r.analisis).replace(/\n/g, '<br>')}</p>
    ${(r.recomendaciones || []).length ? `<label>${esc(t('aiRecs'))}</label><ol style="margin:4px 0 0;padding-left:20px;line-height:1.45">${r.recomendaciones.map(x => `<li style="margin-bottom:6px">${esc(x)}</li>`).join('')}</ol>` : ''}
    ${r.meta ? `<label>🎯 ${esc(t('ciMe'))}</label><p style="margin:2px 0 0;font-weight:600">${esc(r.meta)}</p>` : ''}
    <div class="two">${r.meta && mode === 'day' ? `<button class="alt" data-a="use">${esc(t('aiUse'))}</button>` : ''}<button data-a="x">${esc(t('aiClose'))}</button></div></div>`;
  m.onclick = async e => {
    if (e.target === m || e.target.dataset.a === 'x') { m.hidden = true; return; }
    if (e.target.dataset.a === 'use' && CI()[key]) { CI()[key].me = r.meta; CI()[key].sent = 0; flush(); e.target.disabled = true; toast(t('aiUsed'), 2500); sendCierre(key); }
  };
}
window.cierreAnalyze = cierreAnalyze;

/* ---- GALA semanal: la genera el script en la pestaña "GALA semanal" ---- */
async function galaWeek() {
  const m = $('#modal'); m.hidden = false; m.onclick = null; m.innerHTML = `<div class="mcard"><h3>🌟 GALA</h3><p>${esc(t('aiWait'))}</p></div>`;
  try {
    if (!CS().url) throw new Error(t('ciNoConn'));
    await retryCierre(); // que la hoja tenga todo lo de la semana
    const r = await cierreCall({ gala: 1, date: todayStr() }); const g = r.gala || {};
    const sec = (ic, lab, a) => (Array.isArray(a) && a.length) || (a && !Array.isArray(a)) ? `<label>${ic} ${esc(lab)}</label><div style="line-height:1.4">${(Array.isArray(a) ? a : [a]).map(x => '• ' + esc(x)).join('<br>')}</div>` : '';
    m.innerHTML = `<div class="mcard"><h3>🌟 GALA</h3>${sec('🙏', t('galaG'), g.gratitud)}${sec('😊', t('galaA'), g.alegrias)}${sec('🏆', t('galaL'), g.logros)}${sec('📖', t('galaAp'), g.aprendizajes)}${sec('🎯', t('galaF'), g.enfoque)}<p style="font-size:13px;color:var(--mute)">${esc(t('galaDone'))}</p><div class="two"><button data-a="x">${esc(t('aiClose'))}</button></div></div>`;
  } catch (er) { const msg = String(er.message || er); m.innerHTML = `<div class="mcard"><h3>🌟 ${esc(t('aiErr'))}</h3><p style="font-size:14px">${esc(msg)}</p>${/GEMINI_KEY/.test(msg) ? `<p style="font-size:13px;color:var(--mute)">${esc(t('aiKeyHelp'))}</p>` : ''}<div class="two"><button data-a="x">${esc(t('aiClose'))}</button></div></div>`; }
  m.onclick = e => { if (e.target === m || e.target.dataset.a === 'x') m.hidden = true; };
}
window.galaWeek = galaWeek;

/* ---- comando en lenguaje natural: "agrega tal tarea para tal día (y hora)" ---- */
function cmdOpen() {
  if (!CS().url) { toast(t('ciNoConn'), 4000); return; }
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard"><h3>✨ ${esc(t('cmdT'))}</h3><textarea id="cmdTx" rows="3" placeholder="${esc(t('cmdPh'))}" style="width:100%;font:inherit;font-size:17px;padding:10px;border:1px solid var(--rule);border-radius:10px;background:transparent;color:inherit"></textarea><p style="font-size:12px;color:var(--mute);margin:6px 0 0">${esc(t('cmdHint'))}</p><div id="cmdOut" style="margin-top:8px"></div><div class="two"><button class="alt" data-a="x">${esc(t('aiClose'))}</button><button data-a="go">${esc(t('cmdGo'))}</button></div></div>`;
  setTimeout(() => $('#cmdTx') && $('#cmdTx').focus(), 100);
  m.onclick = async e => {
    if (e.target === m || e.target.dataset.a === 'x') { m.hidden = true; return; }
    if (e.target.dataset.a !== 'go') return;
    const txt = ($('#cmdTx').value || '').trim(); if (!txt) return; const out = $('#cmdOut'); out.textContent = t('cmdWait'); e.target.disabled = true;
    try {
      const now = new Date(); const dow = new Intl.DateTimeFormat('es-CO', { weekday: 'long' }).format(now);
      const r = await cierreCall({ cmd: txt, today: todayStr(), dow });
      const da = db.settings.defAl; const al = da === 'off' ? null : (da === undefined || da === null ? 0 : +da);
      const added = [];
      (r.tareas || []).forEach(x => {
        const k = /^\d{4}-\d{2}-\d{2}$/.test(String(x.fecha || '')) && !isNaN(parse(x.fecha)) ? x.fecha : todayStr();
        const tx = String(x.texto || '').trim().slice(0, 200); if (!tx) return;
        const b = newBlock('todo', tx); const hm = /^([01]?\d|2[0-3]):([0-5]\d)$/.exec(String(x.hora || '')); if (hm) { b.tm = hm[1].padStart(2, '0') + ':' + hm[2]; b.al = al; }
        const rp = x.repite && typeof x.repite === 'object' && ['daily', 'weekly', 'monthly', 'yearly'].includes(x.repite.f) ? x.repite : null;
        if (rp) {
          const until = /^\d{4}-\d{2}-\d{2}$/.test(String(rp.hasta || '')) ? rp.hasta : undefined;
          const rec = { id: uid(), t: 'todo', x: tx, tm: b.tm, al: b.tm ? al : null, lb: null, pr: 0, h: false, start: k, f: rp.f, n: Math.max(1, Math.min(99, Math.round(+rp.n || 1))), until, skip: [], done: {} };
          db.rec.push(rec); added.push({ k, rid: rec.id, tx, tm: b.tm, sum: recSummary(rec) }); return;
        }
        if (ed && ed.key === k) return;
        addToDay(k, b); added.push({ k, id: b.id, tx, tm: b.tm });
      });
      if (!added.length) { out.textContent = t('cmdNone'); e.target.disabled = false; return; }
      flush(); renderWeek();
      m.innerHTML = `<div class="mcard"><h3>✨ ${esc(t('cmdAdded'))}</h3><div style="line-height:1.5">${added.map(a => `✅ <b>${esc(a.tx)}</b><br><small style="color:var(--mute)">${esc(dayName(a.k, { weekday: 'long', day: 'numeric', month: 'short' }))} · ${esc(a.tm || t('cmdNoHour'))}${a.sum ? ' · 🔁 ' + esc(a.sum.split(' · ')[0]) : ''}</small>`).join('<br>')}</div><div class="two"><button class="alt" data-a="undo">${esc(t('cmdUndo'))}</button><button data-a="x">${esc(t('aiClose'))}</button></div></div>`;
      m.onclick = ev => {
        if (ev.target === m || ev.target.dataset.a === 'x') { m.hidden = true; return; }
        if (ev.target.dataset.a === 'undo') { added.forEach(a => { if (a.rid) { db.rec = db.rec.filter(r => r.id !== a.rid); return; } const bl = db.days[a.k]; if (!bl) return; const i = bl.findIndex(b => b.id === a.id); if (i >= 0) bl.splice(i, 1); if (!bl.length) delete db.days[a.k]; }); flush(); renderWeek(); m.hidden = true; toast('↩ ' + t('undone'), 1500); }
      };
    } catch (er) { out.textContent = '✗ ' + String(er.message || er); e.target.disabled = false; }
  };
}
$('#btnCmd').onclick = cmdOpen; window.cmdOpen = cmdOpen;
