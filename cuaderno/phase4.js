'use strict';
/* ===== Fase 4: sincronización en la nube (Supabase vía REST, sin librerías) ===== */
Object.assign(I18N.es, {
  cloud: 'Nube', cloudOff: 'Sin conexión a la nube', cloudSetup: 'Configurar Supabase', cUrl: 'URL del proyecto', cKey: 'Clave anon (public)', cSaveCfg: 'Guardar configuración', cEmail: 'Correo', cPass: 'Contraseña (mín. 6)',
  cIn: 'Entrar', cUp: 'Crear cuenta', cOut: 'Cerrar sesión', cSync: 'Sincronizar ahora', cAuto: 'Sincronizar automáticamente', cLast: 'Última sincronización', cNever: 'nunca', cSyncing: 'Sincronizando…', cOk: 'Sincronizado', cErr: 'Error',
  cForgot: '¿Olvidaste tu contraseña?', cForgotInfo: 'Te enviaremos un correo. Si trae un código, escríbelo aquí; si trae un enlace, ábrelo y podrás crear la contraseña nueva.', cSendCode: 'Enviar código', cCodeSent: 'Código enviado. Revisa tu correo (y spam).', cCode: 'Código del correo', cNewPass: 'Contraseña nueva (mín. 6)', cReset: 'Cambiar contraseña', cResetOk: 'Contraseña cambiada. Ya entraste.', cResend: 'Reenviar código', cWait: 'Espera un minuto antes de pedir otro código', cBadCode: 'Código incorrecto o vencido',
  cConfirm: 'Revisa tu correo para confirmar la cuenta y luego entra.', cNeedCfg: 'Falta la URL y la clave de Supabase', cBadLogin: 'Correo o contraseña incorrectos', cConflictT: 'Datos distintos en la nube', cConflictB: 'Este dispositivo y la nube tienen cambios. ¿Qué hago?',
  cMerge: 'Combinar (recomendado)', cUseCloud: 'Usar la nube', cUseLocal: 'Usar este dispositivo', cMergedOk: 'Datos combinados', cPulled: 'Datos descargados de la nube', cPushed: 'Datos subidos a la nube', cHelp: 'Crea un proyecto en supabase.com, ejecuta supabase/cuaderno_schema.sql en el SQL Editor y pega aquí la URL y la clave anon.', cSigned: 'Sesión', cConnected: 'Conectado', cOffline: 'Sin internet: se sincronizará al volver', cSecNote: 'Tus datos viajan cifrados (HTTPS) y solo tu cuenta puede leerlos (RLS). El código de bloqueo nunca se sube.' });
Object.assign(I18N.en, {
  cloud: 'Cloud', cloudOff: 'Not connected to the cloud', cloudSetup: 'Set up Supabase', cUrl: 'Project URL', cKey: 'Anon (public) key', cSaveCfg: 'Save settings', cEmail: 'Email', cPass: 'Password (min. 6)',
  cIn: 'Sign in', cUp: 'Create account', cOut: 'Sign out', cSync: 'Sync now', cAuto: 'Sync automatically', cLast: 'Last sync', cNever: 'never', cSyncing: 'Syncing…', cOk: 'Synced', cErr: 'Error',
  cForgot: 'Forgot your password?', cForgotInfo: 'We will email you a code so you can set a new password.', cSendCode: 'Send code', cCodeSent: 'Code sent. Check your email (and spam).', cCode: 'Code from the email', cNewPass: 'New password (min. 6)', cReset: 'Change password', cResetOk: 'Password changed. You are signed in.', cResend: 'Resend code', cWait: 'Wait a minute before asking for another code', cBadCode: 'Wrong or expired code',
  cConfirm: 'Check your email to confirm the account, then sign in.', cNeedCfg: 'Supabase URL and key are missing', cBadLogin: 'Wrong email or password', cConflictT: 'Different data in the cloud', cConflictB: 'This device and the cloud both have changes. What should I do?',
  cMerge: 'Merge (recommended)', cUseCloud: 'Use the cloud', cUseLocal: 'Use this device', cMergedOk: 'Data merged', cPulled: 'Data downloaded from the cloud', cPushed: 'Data uploaded to the cloud', cHelp: 'Create a project at supabase.com, run supabase/cuaderno_schema.sql in the SQL Editor and paste the URL and anon key here.', cSigned: 'Account', cConnected: 'Connected', cOffline: 'Offline: will sync when back online', cSecNote: 'Your data travels encrypted (HTTPS) and only your account can read it (RLS). The passcode is never uploaded.' });

const CFG_KEY = 'cuaderno.cloud', AUTH_KEY = 'cuaderno.auth', META_KEY = 'cuaderno.syncmeta';
const jget = (k, d) => { try { return JSON.parse(localStorage.getItem(k)) || d; } catch (e) { return d; } };
const cfg = () => { const c = { ...(window.CUADERNO_CONFIG || {}), ...jget(CFG_KEY, {}) }; c.supabaseUrl = (c.supabaseUrl || '').trim().replace(/\/(rest|auth|storage)\/v1.*$/, '').replace(/\/+$/, ''); c.supabaseKey = (c.supabaseKey || '').trim(); return c; };
const configured = () => { const c = cfg(); return !!(c.supabaseUrl && c.supabaseKey); };
let AUTH = jget(AUTH_KEY, null);
let META = { remoteUpdated: null, lastSync: 0, dirtyAt: 0, auto: true, up: {}, ...jget(META_KEY, {}) };
const metaSave = () => localStorage.setItem(META_KEY, JSON.stringify(META));
let syncState = { s: 'idle', msg: '' }, syncing = false, syncT = null;

/* --- estado visible --- */
function setState(s, msg = '') { syncState = { s, msg }; const b = $('#btnSettings'); b.classList.remove('sy-ok', 'sy-busy', 'sy-err', 'sy-dirty'); if (AUTH) b.classList.add(s === 'busy' ? 'sy-busy' : s === 'err' ? 'sy-err' : META.dirtyAt ? 'sy-dirty' : 'sy-ok'); if (typeof setView !== 'undefined' && setView === 'cloud' && !$('#settings').hidden) renderCloud(); }
window.p4Status = () => !AUTH ? '' : syncState.s === 'busy' ? '⟳' : syncState.s === 'err' ? '⚠' : META.dirtyAt ? '●' : '✓';

/* --- HTTP --- */
async function sb(path, { method = 'GET', body, headers = {}, auth = true, raw = false } = {}) {
  const c = cfg(); const h = { apikey: c.supabaseKey, ...headers };
  if (auth) { await ensureToken(); h.Authorization = 'Bearer ' + AUTH.access; } else h.Authorization = 'Bearer ' + c.supabaseKey;
  if (body !== undefined && !raw) { h['Content-Type'] = 'application/json'; body = JSON.stringify(body); }
  return fetch(c.supabaseUrl + path, { method, headers: h, body });
}
function takeSession(j) { AUTH = { access: j.access_token, refresh: j.refresh_token, exp: Date.now() + (j.expires_in || 3600) * 1000, uid: j.user.id, email: j.user.email }; localStorage.setItem(AUTH_KEY, JSON.stringify(AUTH)); }
async function ensureToken() {
  if (!AUTH) throw new Error('auth'); if (AUTH.exp - Date.now() > 60000) return;
  const r = await sb('/auth/v1/token?grant_type=refresh_token', { method: 'POST', body: { refresh_token: AUTH.refresh }, auth: false });
  if (!r.ok) { AUTH = null; localStorage.removeItem(AUTH_KEY); setState('idle'); throw new Error('auth'); } takeSession(await r.json());
}
async function authCall(kind, email, password) {
  if (!configured()) throw new Error(t('cNeedCfg'));
  const r = await sb(kind === 'up' ? '/auth/v1/signup' : '/auth/v1/token?grant_type=password', { method: 'POST', body: { email, password }, auth: false }); const j = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(/invalid login/i.test(j.msg || j.error_description || j.message || '') ? t('cBadLogin') : (j.msg || j.error_description || j.message || t('cBadLogin')));
  if (!j.access_token) return 'confirm'; takeSession(j); return 'ok';
}

/* --- datos --- */
function snapshot() {
  const { days, notes, rec, labels, habits, templates, pomo, atts, sleep, cierre } = db; const settings = { ...db.settings }; delete settings.pin; delete settings.lastCarry;
  return JSON.parse(JSON.stringify({ v: 2, days, notes, rec, labels, habits, templates, pomo, atts, sleep, cierre, settings }));
}
function applySnapshot(data) {
  const d = defaults(); const keep = { pin: db.settings.pin, lastCarry: db.settings.lastCarry };
  db = { ...d, ...data, settings: { ...d.settings, ...(data.settings || {}), ...keep } }; rawFlush(); applySettings(); renderWeek();
}
const isEmpty = () => !Object.keys(db.days).length && !db.notes.some(b => b.x) && !db.rec.length && !db.habits.length && !Object.keys(db.atts).length;
function mergeById(a = [], b = [], key = 'id') { const m = new Map(); [...b, ...a].forEach(x => m.set(x[key], x)); return [...m.values()]; }
function mergeSnapshots(local, remote) {
  const out = { ...remote, ...local }; out.days = {};
  new Set([...Object.keys(local.days || {}), ...Object.keys(remote.days || {})]).forEach(k => { const a = local.days[k] || [], b = remote.days[k] || []; const ids = new Set(a.map(x => x.id)); out.days[k] = [...a, ...b.filter(x => !ids.has(x.id))]; });
  out.notes = (() => { const ids = new Set((local.notes || []).map(x => x.id)); return [...(local.notes || []), ...(remote.notes || []).filter(x => !ids.has(x.id))]; })();
  out.rec = mergeById(local.rec, remote.rec); out.labels = mergeById(local.labels, remote.labels); out.templates = mergeById(local.templates, remote.templates); out.pomo = mergeById(local.pomo, remote.pomo, 'ts');
  out.habits = mergeById(local.habits, remote.habits).map(h => { const r = (remote.habits || []).find(x => x.id === h.id); return r ? { ...h, log: { ...r.log, ...h.log } } : h; });
  out.atts = {}; new Set([...Object.keys(local.atts || {}), ...Object.keys(remote.atts || {})]).forEach(k => out.atts[k] = mergeById(local.atts[k], remote.atts[k]));
  out.sleep = { ...(remote.sleep || {}), ...(local.sleep || {}) }; Object.keys(out.sleep).forEach(k => { out.sleep[k] = { ...((remote.sleep || {})[k] || {}), ...((local.sleep || {})[k] || {}) }; });
  out.cierre = { ...(remote.cierre || {}), ...(local.cierre || {}) };
  out.settings = local.settings; return out;
}

/* --- archivos (fotos y audios) en Supabase Storage --- */
const attIds = snap => Object.values(snap.atts || {}).flat().filter(a => a.k !== 'link').map(a => a.id);
async function uploadFiles() {
  for (const id of attIds(snapshot())) {
    if (META.up[id]) continue; const blob = await fileGet(id).catch(() => null); if (!blob) continue;
    const r = await sb(`/storage/v1/object/cuaderno-files/${AUTH.uid}/${id}`, { method: 'POST', body: blob, raw: true, headers: { 'Content-Type': blob.type || 'application/octet-stream', 'x-upsert': 'true' } });
    if (!r.ok) throw new Error('storage ' + r.status); META.up[id] = 1; metaSave();
  }
}
async function downloadFiles() {
  for (const id of attIds(snapshot())) {
    if (await fileGet(id).catch(() => null)) { META.up[id] = 1; continue; }
    const r = await sb(`/storage/v1/object/authenticated/cuaderno-files/${AUTH.uid}/${id}`); if (!r.ok) continue; await filePut(id, await r.blob()); META.up[id] = 1;
  }
  metaSave(); if (ed && window.renderAtts) renderAtts();
}

/* --- sincronización --- */
const rowUrl = '/rest/v1/cuaderno_sync';
async function fetchRow() {
  const r = await sb(`${rowUrl}?select=data,updated_at,device&user_id=eq.${AUTH.uid}`); if (!r.ok) throw new Error('rest ' + r.status); return (await r.json())[0] || null;
}
async function pushRow(existing) {
  const body = { data: snapshot(), device: navigator.userAgent.slice(0, 80) };
  const r = existing
    ? await sb(`${rowUrl}?user_id=eq.${AUTH.uid}&updated_at=eq.${encodeURIComponent(existing.updated_at)}`, { method: 'PATCH', body, headers: { Prefer: 'return=representation' } })
    : await sb(rowUrl, { method: 'POST', body: { ...body, user_id: AUTH.uid }, headers: { Prefer: 'return=representation' } });
  if (r.status === 409) return null; if (!r.ok) throw new Error('push ' + r.status); const j = await r.json(); return j[0] || null;   // null = conflicto (otro dispositivo escribió antes)
}
const done = (row, msg) => { META.remoteUpdated = row.updated_at; META.dirtyAt = 0; META.lastSync = Date.now(); metaSave(); setState('ok'); if (msg) toast('☁ ' + msg); };
function askConflict() {
  return new Promise(res => {
    const m = $('#modal'); m.hidden = false;
    m.innerHTML = `<div class="mcard menu"><h3>${esc(t('cConflictT'))}</h3><p class="note" style="font-size:14px">${esc(t('cConflictB'))}</p><button class="mi" data-c="merge"><span>🔀</span>${esc(t('cMerge'))}</button><button class="mi" data-c="cloud"><span>☁</span>${esc(t('cUseCloud'))}</button><button class="mi" data-c="local"><span>📱</span>${esc(t('cUseLocal'))}</button></div>`;
    m.onclick = e => { const c = e.target.dataset.c || e.target.closest('[data-c]')?.dataset.c; if (c) { m.hidden = true; res(c); } };
  });
}
async function syncNow({ retry = 1 } = {}) {
  if (syncing || !AUTH || !configured()) return; if (!navigator.onLine) { setState('err', t('cOffline')); return; }
  syncing = true; setState('busy');
  try {
    flushSilently(); let row = await fetchRow(); const dirty = !!META.dirtyAt;
    if (!row) { await uploadFiles(); const nr = await pushRow(null); if (nr) done(nr, t('cPushed')); }
    else if (META.remoteUpdated === row.updated_at) {            // nube sin cambios
      if (dirty) { await uploadFiles(); const nr = await pushRow(row); if (nr) done(nr); else { syncing = false; return syncNow({ retry: 0 }); } } else done(row);
    } else {                                                      // la nube cambió
      const first = !META.remoteUpdated; let choice;
      if (!dirty && !(first && !isEmpty())) choice = 'cloud'; else choice = await askConflict();
      if (choice === 'cloud') { applySnapshot(row.data); await downloadFiles(); done(row, t('cPulled')); }
      else if (choice === 'local') { await uploadFiles(); const nr = await pushRow(row); if (nr) done(nr, t('cPushed')); else { syncing = false; if (retry) return syncNow({ retry: 0 }); } }
      else { applySnapshot(mergeSnapshots(snapshot(), row.data)); await downloadFiles(); await uploadFiles(); const nr = await pushRow(row); if (nr) done(nr, t('cMergedOk')); else { syncing = false; if (retry) return syncNow({ retry: 0 }); } }
    }
  } catch (e) { if (e.message === 'auth') { setState('idle'); } else setState('err', String(e.message || e)); }
  syncing = false; if (!$('#settings').hidden && setView === 'cloud') renderCloud();
}
/* marcar cambios locales (sin tocar app.js: envuelve flush) */
let silent = false; const rawFlush = () => { silent = true; try { flush(); } finally { silent = false; } }; const flushSilently = () => rawFlush();
const _flush = flush;
flush = function () { _flush(); if (!silent && AUTH && !syncing) { META.dirtyAt = Date.now(); metaSave(); setState(syncState.s === 'err' ? 'err' : 'ok'); schedule(); } };
function schedule() { clearTimeout(syncT); if (META.auto && AUTH) syncT = setTimeout(() => syncNow(), 6000); }
document.addEventListener('visibilitychange', () => { if (!document.hidden && AUTH && META.auto) syncNow(); });
addEventListener('online', () => AUTH && META.auto && syncNow());
setInterval(() => { if (AUTH && META.auto && !document.hidden) syncNow(); }, 5 * 60 * 1000);

/* --- pantalla Ajustes → Nube --- */
function renderCloud() {
  $('#setTitle').textContent = t('cloud'); const c = cfg(); const last = META.lastSync ? new Date(META.lastSync).toLocaleString(loc()) : t('cNever');
  const stateTxt = syncState.s === 'busy' ? t('cSyncing') : syncState.s === 'err' ? `⚠ ${syncState.msg || t('cErr')}` : META.dirtyAt ? '●' : '✓ ' + t('cOk');
  $('#setBody').innerHTML = `
   ${configured() ? '' : `<div class="road">${esc(t('cHelp'))}</div>`}
   ${AUTH ? `<div class="grp"><div class="item"><span>${esc(t('cSigned'))}<br><small class="v">${esc(AUTH.email)}</small></span><span class="v">${esc(stateTxt)}</span></div>
      <div class="item"><span>${esc(t('cLast'))}</span><span class="v">${esc(last)}</span></div>
      <div class="item">${esc(t('cAuto'))}<div class="seg"><button data-cauto="1" class="${META.auto ? 'on' : ''}">${esc(t('yes'))}</button><button data-cauto="0" class="${!META.auto ? 'on' : ''}">${esc(t('no'))}</button></div></div>
      <button class="item" id="cldSync">${esc(t('cSync'))}<span class="v">⟳</span></button><button class="item" id="cldOut" style="color:#ff6b6b">${esc(t('cOut'))}</button></div>`
    : `<div class="grp cform"><label>${esc(t('cEmail'))}</label><input id="cEmail" type="email" autocomplete="email"><label>${esc(t('cPass'))}</label><input id="cPass" type="password" autocomplete="current-password" minlength="6">
      <div class="two2"><button class="pbig" id="cldIn">${esc(t('cIn'))}</button><button class="pbig alt" id="cldUp">${esc(t('cUp'))}</button></div>
      <button class="linkb" id="cldForgot">${esc(t('cForgot'))}</button></div>`}
   <div class="grp cform"><label>${esc(t('cUrl'))}</label><input id="cUrl" value="${esc(c.supabaseUrl || '')}" placeholder="https://xxxx.supabase.co" autocapitalize="off"><label>${esc(t('cKey'))}</label><input id="cKeyI" value="${esc(c.supabaseKey || '')}" autocapitalize="off">
     <div class="two2"><button class="pbig alt" id="cldCfg">${esc(t('cSaveCfg'))}</button></div></div>
   <div class="hint">${esc(t('cSecNote'))}</div>`;
}
document.addEventListener('click', async e => {
  const id = e.target.id; if (!id || !id.startsWith('cld') && id !== 'stCloud') { const a = e.target.closest('[data-cauto]'); if (a) { META.auto = a.dataset.cauto === '1'; metaSave(); if (META.auto) syncNow(); renderCloud(); } return; }
  if (id === 'cldCfg') { localStorage.setItem(CFG_KEY, JSON.stringify({ supabaseUrl: $('#cUrl').value.trim(), supabaseKey: $('#cKeyI').value.trim() })); toast('✓'); renderCloud(); }
  if (id === 'cldIn' || id === 'cldUp') {
    const em = $('#cEmail').value.trim(), pw = $('#cPass').value; if (!em || pw.length < 6) return;
    try { const r = await authCall(id === 'cldUp' ? 'up' : 'in', em, pw); if (r === 'confirm') return toast(t('cConfirm'), 5000); META.remoteUpdated = null; META.up = {}; metaSave(); setState('ok'); syncNow(); } catch (err) { toast('⚠ ' + err.message, 4000); }
  }
  if (id === 'cldForgot') forgotFlow();
  if (id === 'cldSync') syncNow();
  if (id === 'cldOut') { AUTH = null; localStorage.removeItem(AUTH_KEY); META = { remoteUpdated: null, lastSync: 0, dirtyAt: 0, auto: true, up: {} }; metaSave(); $('#btnSettings').className = 'ibtn'; renderCloud(); }
});
if (AUTH) { setState('ok'); setTimeout(() => META.auto && syncNow(), 800); }

/* --- recuperar contraseña con código por correo --- */
const authErr = async (r, fallback) => { const j = await r.json().catch(() => ({})); const m = j.msg || j.error_description || j.message || ''; return r.status === 429 ? t('cWait') : /expired|invalid/i.test(m) && /verify/.test(r.url) ? t('cBadCode') : /invalid login/i.test(m) ? t('cBadLogin') : (m || fallback); };
function forgotFlow() {
  if (!configured()) return toast(t('cNeedCfg'));
  const m = $('#modal'); m.hidden = false; m.onclick = e => { if (e.target === m) m.hidden = true; }; let email = ($('#cEmail') && $('#cEmail').value.trim()) || '';
  const step1 = () => {
    m.innerHTML = `<form class="mcard"><h3>${esc(t('cForgot'))}</h3><p class="note" style="font-size:14px">${esc(t('cForgotInfo'))}</p><label>${esc(t('cEmail'))}</label><input name="e" type="email" value="${esc(email)}" required autocomplete="email">
      <div class="two"><button type="button" class="alt" data-a="x">${esc(t('cancel'))}</button><button type="submit">${esc(t('cSendCode'))}</button></div></form>`;
    const f = $('form', m); f.onclick = e => { if (e.target.dataset.a === 'x') m.hidden = true; };
    f.onsubmit = async e => { e.preventDefault(); email = f.elements.e.value.trim(); const b = $('[type=submit]', f); b.disabled = true;
      try { const r = await sb('/auth/v1/recover?redirect_to=' + encodeURIComponent(/^https?:/.test(location.href) ? location.origin + location.pathname.replace(/[^/]*$/, '') : 'https://soybernardovanegas-beep.github.io/Primera-App/'), { method: 'POST', body: { email }, auth: false }); if (!r.ok) throw new Error(await authErr(r, t('cErr'))); toast(t('cCodeSent'), 4000); step2(); } catch (err) { toast('⚠ ' + err.message, 4500); b.disabled = false; } };
  };
  const step2 = () => {
    m.innerHTML = `<form class="mcard"><h3>${esc(t('cForgot'))}</h3><p class="note" style="font-size:14px">${esc(email)}</p>
      <label>${esc(t('cCode'))}</label><input name="c" inputmode="numeric" autocomplete="one-time-code" maxlength="10" required style="letter-spacing:4px;font-size:22px;text-align:center">
      <label>${esc(t('cNewPass'))}</label><input name="p" type="password" minlength="6" required autocomplete="new-password">
      <div class="two"><button type="button" class="alt" data-a="re">${esc(t('cResend'))}</button><button type="submit">${esc(t('cReset'))}</button></div></form>`;
    const f = $('form', m); f.onclick = e => { if (e.target.dataset.a === 're') step1(); };
    f.onsubmit = async e => { e.preventDefault(); const b = $('[type=submit]', f); b.disabled = true;
      try {
        const r = await sb('/auth/v1/verify', { method: 'POST', body: { type: 'recovery', email, token: f.elements.c.value.trim() }, auth: false }); if (!r.ok) throw new Error(await authErr(r, t('cBadCode')));
        takeSession(await r.json());
        const u = await sb('/auth/v1/user', { method: 'PUT', body: { password: f.elements.p.value } }); if (!u.ok) throw new Error(await authErr(u, t('cErr')));
        m.hidden = true; META.remoteUpdated = null; META.up = {}; metaSave(); setState('ok'); toast('✓ ' + t('cResetOk'), 4000); syncNow(); renderCloud();
      } catch (err) { toast('⚠ ' + err.message, 4500); b.disabled = false; } };
  };
  step1();
}

// Enlace del correo de recuperación (…/#access_token=…&type=recovery): pedir contraseña nueva
(function recoveryLink() {
  const h = new URLSearchParams(location.hash.replace(/^#/, ''));
  if (h.get('type') !== 'recovery' || !h.get('access_token')) return;
  history.replaceState(null, '', location.pathname + location.search);
  const tok = { access_token: h.get('access_token'), refresh_token: h.get('refresh_token') || '', expires_in: +h.get('expires_in') || 3600 };
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<form class="mcard"><h3>${esc(t('cForgot'))}</h3><label>${esc(t('cNewPass'))}</label><input name="p" type="password" minlength="6" required autocomplete="new-password"><div class="two"><button type="button" class="alt" data-a="x">${esc(t('cancel'))}</button><button type="submit">${esc(t('cReset'))}</button></div></form>`;
  const f = $('form', m); f.onclick = e => { if (e.target.dataset.a === 'x') m.hidden = true; };
  f.onsubmit = async e => { e.preventDefault(); const b = $('[type=submit]', f); b.disabled = true;
    try {
      const prev = AUTH; AUTH = { access: tok.access_token, refresh: tok.refresh_token, exp: Date.now() + tok.expires_in * 1000, uid: '', email: '' };
      const g = await sb('/auth/v1/user'); if (!g.ok) { AUTH = prev; throw new Error(t('cBadCode')); }
      takeSession({ ...tok, user: await g.json() });
      const u = await sb('/auth/v1/user', { method: 'PUT', body: { password: f.elements.p.value } }); if (!u.ok) throw new Error(await authErr(u, t('cErr')));
      m.hidden = true; META.remoteUpdated = null; META.up = {}; metaSave(); setState('ok'); toast('✓ ' + t('cResetOk'), 4000); syncNow();
    } catch (err) { toast('⚠ ' + err.message, 4500); b.disabled = false; } };
})();
