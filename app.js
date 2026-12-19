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
    roadmap: 'Fase 3: PDF, importar .ics, vista de mes y por horas, hábitos, etiquetas, prioridades, plantillas, resumen semanal, Pomodoro, adjuntos y voz.\nFase 4: sincronización en la nube y Play Store.',
    prevW: 'Semana anterior', nextW: 'Semana siguiente', dayOf: 'Semana actual', fontSans: 'Sans', fontSerif: 'Serif', fontHand: 'Manuscrita', fontMono: 'Mono', onlyHere: 'Los datos se guardan solo en este dispositivo.' },
  en: { today: 'Today', week: 'Week', notes: 'Notes', search: 'Search for text', cancel: 'Cancel', done: 'Done', settings: 'Settings', calendar: 'Calendar',
    text: 'Text', todo: 'To-do', event: 'Event', bullet: 'Bullet list', move: 'Move', copy: 'Copy', moveTo: 'Move or copy to…', font: 'Font', size: 'Text size',
    weekStart: 'Week start', mon: 'Monday', sun: 'Sunday', language: 'Language', theme: 'Theme', light: 'Light', dark: 'Dark', backup: 'Backup',
    export: 'Export backup (.json)', import: 'Import backup', install: 'Install app', clearAll: 'Delete all data', confirmClear: 'Delete the WHOLE notebook? This cannot be undone.',
    confirmImport: 'This will replace current data. Continue?', imported: 'Backup imported', exported: 'Backup saved', badFile: 'Invalid file', noRes: 'No results',
    moved: 'Moved to', copied: 'Copied to', pickLine: 'Tap a line first', deleted: 'Line deleted', placeholder: 'Write here…', roadmapT: 'Coming soon',
    roadmap: 'Phase 3: PDF, .ics import, month & hourly views, habits, labels, priorities, templates, weekly summary, Pomodoro, attachments & voice.\nPhase 4: cloud sync and Play Store.',
    prevW: 'Previous week', nextW: 'Next week', dayOf: 'Current week', fontSans: 'Sans', fontSerif: 'Serif', fontHand: 'Handwriting', fontMono: 'Mono', onlyHere: 'Data is stored only on this device.' }
};
const FONTS = {
  sans: 'system-ui,-apple-system,"Segoe UI",Roboto,sans-serif',
  serif: 'Georgia,"Times New Roman",serif',
  hand: '"Segoe Print","Bradley Hand","Comic Sans MS","Chalkboard SE",cursive',
  mono: 'ui-monospace,Menlo,Consolas,monospace'
};

Object.assign(I18N.es, {
  alarm: 'Alarma y repetición', time: 'Hora', alarmL: 'Alarma', noAlarm: 'Sin alarma', atTime: 'A la hora', before: 'antes', repeat: 'Repetir', noRepeat: 'No se repite',
  daily: 'Cada día', weekly: 'Cada semana', monthly: 'Cada mes', yearly: 'Cada año', every: 'Cada', until: 'Hasta (opcional)', starts: 'Empieza', save: 'Guardar', del: 'Eliminar', delSeries: 'Eliminar serie',
  needTime: 'Para la alarma pon una hora', series: 'Serie', onlyDay: 'Solo este día quitado', recurring: 'Eventos recurrentes', noRec: 'Aún no tienes eventos recurrentes', newRec: '＋ Nuevo evento recurrente',
  notif: 'Notificaciones', notifOn: 'Activadas', notifOff: 'Sin activar', notifBlocked: 'Bloqueadas', notifTest: 'Enviar notificación de prueba', notifTestBody: '¡Funciona! Así te avisaré.', textL: 'Texto', needText: 'Escribe un texto',
  pass: 'Bloqueo con código', passOn: 'Activado', passOff: 'Desactivado', enterPin: 'Ingresa tu código', newPin: 'Crea un código de 4 dígitos', repeatPin: 'Repite el código', pinNoMatch: 'No coinciden, intenta de nuevo', wrongPin: 'Código incorrecto',
  tooMany: 'Demasiados intentos. Espera', changePin: 'Cambiar código', offPin: 'Desactivar bloqueo', pinOn: 'Bloqueo activado', pinOff: 'Bloqueo desactivado', pinChanged: 'Código cambiado', curPin: 'Código actual',
  alarmNote: 'Los avisos suenan con la app abierta o en segundo plano. Si Android cierra la app, te avisará al volver a abrirla.', passNote: 'El código bloquea la app; no cifra los datos guardados. Si lo olvidas, solo se recupera borrando los datos del sitio.', today2: 'hoy', min: 'min', hour: 'h', day: 'día', secs: 's', reminder: 'Recordatorio', in: 'en' });
Object.assign(I18N.en, {
  alarm: 'Alarm & repeat', time: 'Time', alarmL: 'Alarm', noAlarm: 'No alarm', atTime: 'At time', before: 'before', repeat: 'Repeat', noRepeat: 'Does not repeat',
  daily: 'Every day', weekly: 'Every week', monthly: 'Every month', yearly: 'Every year', every: 'Every', until: 'Until (optional)', starts: 'Starts', save: 'Save', del: 'Delete', delSeries: 'Delete series',
  needTime: 'Set a time for the alarm', series: 'Series', onlyDay: 'Removed for this day only', recurring: 'Recurring events', noRec: 'No recurring events yet', newRec: '＋ New recurring event',
  notif: 'Notifications', notifOn: 'Enabled', notifOff: 'Not enabled', notifBlocked: 'Blocked', notifTest: 'Send test notification', notifTestBody: 'It works! This is how I will remind you.', textL: 'Text', needText: 'Enter some text',
  pass: 'Passcode lock', passOn: 'On', passOff: 'Off', enterPin: 'Enter your passcode', newPin: 'Create a 4-digit passcode', repeatPin: 'Repeat the passcode', pinNoMatch: "Don't match, try again", wrongPin: 'Wrong passcode',
  tooMany: 'Too many attempts. Wait', changePin: 'Change passcode', offPin: 'Turn off lock', pinOn: 'Lock enabled', pinOff: 'Lock disabled', pinChanged: 'Passcode changed', curPin: 'Current passcode',
  alarmNote: 'Alerts sound while the app is open or in the background. If Android closes the app, you will be alerted when you reopen it.', passNote: 'The passcode locks the app; it does not encrypt stored data. If you forget it, the only way back in is clearing the site data.', today2: 'today', min: 'min', hour: 'h', day: 'day', secs: 's', reminder: 'Reminder', in: 'in' });

/* ===== almacenamiento local ===== */
const KEY = 'cuaderno.v1';
const defaults = () => ({ v: 2, settings: { weekStart: 1, theme: 'light', lang: (navigator.language || 'es').startsWith('en') ? 'en' : 'es', font: 'sans', size: 16, pin: null, carry: true, cover: 'wood', vm: 'week' }, days: {}, notes: [], rec: [],
  labels: [{ id: 'l1', n: 'Trabajo', c: '#2c6bed' }, { id: 'l2', n: 'Negocio', c: '#e8590c' }, { id: 'l3', n: 'Personal', c: '#2f9e44' }, { id: 'l4', n: 'Podcast', c: '#9c36b5' }],
  habits: [], templates: [], pomo: [], atts: {}, sleep: {}, cierre: {} });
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

/* ===== eventos recurrentes ===== */
const dayNum = s => { const [a, b, c] = s.split('-').map(Number); return Math.round(Date.UTC(a, b - 1, c) / 864e5); };
function occursOn(r, key) {
  if (key < r.start || (r.until && key > r.until) || (r.skip || []).includes(key)) return false;
  const n = Math.max(1, +r.n || 1);
  if (r.f === 'daily') return (dayNum(key) - dayNum(r.start)) % n === 0;
  if (r.f === 'weekly') return (dayNum(key) - dayNum(r.start)) % (7 * n) === 0;
  const [sy, sm, sd] = r.start.split('-').map(Number); const [y, m, d] = key.split('-').map(Number); const dim = new Date(y, m, 0).getDate();
  if (r.f === 'monthly') return ((y - sy) * 12 + (m - sm)) % n === 0 && d === Math.min(sd, dim);
  if (r.f === 'yearly') return (y - sy) % n === 0 && m === sm && d === Math.min(sd, dim);
  return false;
}
function occurrences(key) {
  return db.rec.filter(r => occursOn(r, key)).map(r => ({ id: 'r:' + r.id, rid: r.id, t: r.t, x: r.x, tm: r.tm || '', al: r.al ?? null, lb: r.lb || null, pr: r.pr || 0, h: !!r.h, d: !!(r.done && r.done[key]), rp: true }))
    .sort((a, b) => a.tm.localeCompare(b.tm));
}
const alOpts = [0, 5, 10, 15, 30, 60, 120, 1440];
function alLabel(al) {
  if (al === null || al === undefined || al === '') return t('noAlarm'); al = +al; if (al === 0) return t('atTime');
  const v = al >= 1440 ? `${al / 1440} ${t('day')}` : al >= 60 ? `${al / 60} ${t('hour')}` : `${al} ${t('min')}`; return `${v} ${t('before')}`;
}
function recSummary(r) {
  const n = +r.n || 1; const base = { daily: 'daily', weekly: 'weekly', monthly: 'monthly', yearly: 'yearly' }[r.f];
  const unit = { daily: db.settings.lang === 'en' ? 'days' : 'días', weekly: db.settings.lang === 'en' ? 'weeks' : 'semanas', monthly: db.settings.lang === 'en' ? 'months' : 'meses', yearly: db.settings.lang === 'en' ? 'years' : 'años' }[r.f];
  return [n === 1 ? t(base) : `${t('every')} ${n} ${unit}`, r.tm, r.al != null ? '🔔' : '', r.until ? `→ ${r.until}` : ''].filter(Boolean).join(' · ');
}

/* ===== alarmas y notificaciones ===== */
const FIRED = 'cuaderno.fired';
const getFired = () => { try { return JSON.parse(localStorage.getItem(FIRED)) || {}; } catch (e) { return {}; } };
function clearFired(prefix) { const f = getFired(); Object.keys(f).forEach(k => k.startsWith(prefix) && delete f[k]); localStorage.setItem(FIRED, JSON.stringify(f)); }
function alarmList(key) {
  const out = [];
  (db.days[key] || []).forEach(b => { if (b.tm && b.al != null && b.al !== '' && !b.d && b.x.trim()) out.push({ id: b.id + '|' + key, key, x: b.x, tm: b.tm, al: +b.al }); });
  occurrences(key).forEach(o => { if (o.tm && o.al != null && !o.d && o.x.trim()) out.push({ id: o.id + '|' + key, key, x: o.x, tm: o.tm, al: +o.al }); });
  return out;
}
function checkAlarms() {
  const fired = getFired(); const now = Date.now(); let ch = false; const due = [];
  for (let o = -1; o <= 1; o++) {
    const key = ymd(addDays(new Date(), o));
    alarmList(key).forEach(a => {
      if (fired[a.id]) return;
      const [h, mi] = a.tm.split(':').map(Number); const ev = parse(key); ev.setHours(h, mi, 0, 0);
      if (ev.getTime() - a.al * 60000 <= now) { fired[a.id] = now; ch = true; if (now <= ev.getTime() + 3600e3) due.push(a); }
    });
  }
  if (ch) { Object.keys(fired).forEach(k => now - fired[k] > 3 * 864e5 && delete fired[k]); localStorage.setItem(FIRED, JSON.stringify(fired)); }
  due.forEach(a => notify(a.x, `${a.tm}${a.al ? ' · ' + alLabel(a.al) : ''}`, a.id));
}
let actx;
function beep() {
  try {
    actx = actx || new (window.AudioContext || window.webkitAudioContext)(); const o = actx.createOscillator(), g = actx.createGain();
    o.connect(g); g.connect(actx.destination); o.type = 'sine'; o.frequency.value = 880; g.gain.setValueAtTime(.001, actx.currentTime);
    g.gain.exponentialRampToValueAtTime(.3, actx.currentTime + .02); g.gain.exponentialRampToValueAtTime(.001, actx.currentTime + .6); o.start(); o.stop(actx.currentTime + .65);
  } catch (e) {}
}
function notify(title, body, tag) {
  toast('🔔 ' + title + (body ? ' · ' + body : ''), 7000); beep(); navigator.vibrate && navigator.vibrate([200, 100, 200]);
  if ('Notification' in window && Notification.permission === 'granted') {
    const opts = { body, tag, icon: 'icons/icon-192.png', badge: 'icons/icon-192.png', vibrate: [200, 100, 200] };
    const fallback = () => { try { new Notification(title, opts); } catch (e) {} };
    if (navigator.serviceWorker) navigator.serviceWorker.getRegistration().then(r => r ? r.showNotification(title, opts) : fallback()).catch(fallback); else fallback();
  }
}
function askNotifPermission() { if ('Notification' in window && Notification.permission === 'default') return Notification.requestPermission().then(() => { if (!$('#settings').hidden) renderSettings(); }); }
let notifState = () => !('Notification' in window) ? 'off' : Notification.permission === 'granted' ? 'on' : Notification.permission === 'denied' ? 'blocked' : 'off';
setInterval(checkAlarms, 15000);
document.addEventListener('visibilitychange', () => { if (!document.hidden) checkAlarms(); });

/* ===== aplicar ajustes ===== */
function applySettings() {
  const s = db.settings;
  document.body.classList.toggle('dark', s.theme === 'dark');
  document.documentElement.style.setProperty('--font', FONTS[s.font] || FONTS.sans);
  document.documentElement.style.setProperty('--fs', s.size + 'px');
  document.documentElement.lang = s.lang; document.body.dataset.cover = s.cover || 'wood';
  document.querySelector('meta[name=theme-color]').content = s.theme === 'dark' ? '#4a3a29' : '#d9b98a';
  $('#sInput').placeholder = t('search'); $('#sCancel').textContent = t('cancel');
  $('#calCancel').textContent = t('cancel'); $('#calDone').textContent = t('done'); $('#calTitle').textContent = t('calendar');
  $('#setTitle').textContent = t('settings'); $('#todayW').textContent = t('today');
  $('#prevW').setAttribute('aria-label', t('prevW')); $('#nextW').setAttribute('aria-label', t('nextW'));
  $('#btnSettings').setAttribute('aria-label', t('settings')); $('#btnNotes').setAttribute('aria-label', t('notes')); $('#btnSearch').setAttribute('aria-label', t('search'));
}

/* ===== vista semanal ===== */
const labelOf = id => db.labels.find(l => l.id === id);
const PRI = ['', '!', '!!', '!!!'];
function previewHTML(key) {
  let bl = [...occurrences(key), ...(db.days[key] || [])].filter(b => b.x.trim() || b.tm);
  if (db.settings.rtCollapsed !== false && bl.some(b => b.rt && b.rt !== 'bed')) {
    const g = bl.filter(b => b.rt && b.rt !== 'bed' && b.t === 'todo'), dn = g.filter(b => b.d).length; let put = false;
    bl = bl.flatMap(b => { if (!(b.rt && b.rt !== 'bed')) return [b]; if (put) return []; put = true; return [{ id: 'rtsum', t: 'text', x: `▸ ☀️ ${t('rtGrp')} ${dn}/${g.length} ✓`, rtsum: 1, rid: 1 }]; });
  }
  return bl.map(b => {
    const cls = ['pv-' + b.t, b.d ? 'done' : '', b.h ? 'hlb' : '', b.ind ? 'ind' + b.ind : ''].join(' ');
    const tm = b.tm ? `<span class="tm">${esc(b.tm)}</span>` : '';
    const tick = b.d && b.t !== 'todo' ? '<span class="tickm">✓</span>' : '';
    const ic = (b.rp ? '<span class="ic">🔁</span>' : '') + (b.tm && b.al != null && b.al !== '' ? '<span class="ic">🔔</span>' : '') + (b.pr ? `<span class="pri p${b.pr}">${PRI[b.pr]}</span>` : '') + (b.due && !b.d ? '<span class="ic">⏳</span>' : '');
    const lb = labelOf(b.lb); const dot = lb ? `<span class="ldot" style="background:${lb.c}"></span>` : '';
    return `<div class="${cls}" ${b.rid ? '' : `data-b="${b.id}"`} data-k="${key}">${dot}${tm}${esc(b.x)}${tick}${ic}</div>`;
  }).join('') + ((db.atts[key] || []).length ? `<div class="attn">📎 ${(db.atts[key] || []).length}</div>` : '');
}
let viewMode = db.settings.vm || 'week';
function renderWeek() { document.querySelectorAll('#nav [data-vm]').forEach(b => b.classList.toggle('on', b.dataset.vm === viewMode)); $('#spread').className = viewMode === 'week' ? '' : 'alt-' + viewMode; viewMode === 'month' ? renderMonthView() : viewMode === 'hours' ? renderHoursView() : renderWeekView(); }
function shiftView(delta) {
  const d = parse(view);
  if (viewMode === 'month') return ymd(new Date(d.getFullYear(), d.getMonth() + delta, 1));
  return ymd(addDays(d, delta * (viewMode === 'hours' ? 1 : 7)));
}
function renderWeekView() {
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
  const apply = () => { view = absolute || shiftView(delta); renderWeek(); };
  if (!delta) { apply(); return; }
  sp.classList.add(delta > 0 ? 'out-l' : 'out-r');
  setTimeout(() => { apply(); sp.classList.remove('out-l', 'out-r'); }, 140);
}
$('#spread').addEventListener('click', e => {
  if (window.p3Swallow) return; const c = e.target.closest('.cell,.mcell'); if (c) openEditor(c.dataset.k);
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
async function downloadBlob(blob, name) {
  const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = name; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 3000);
}
let toastT;
function toast(msg, ms = 2200) { const el = $('#toast'); el.textContent = msg; el.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => el.hidden = true, ms); }

/* ===== editor ===== */
const TYPES = ['text', 'todo', 'event', 'bullet'];
function newBlock(type = 'text', x = '') { return { id: uid(), t: type, x, d: false, h: false, tm: '', al: null, lb: null, pr: 0 }; }
function edTitle(key) {
  if (key === 'notes') return `<b>${esc(t('notes'))}</b>`;
  const parts = new Intl.DateTimeFormat(loc(), { weekday: 'long', day: 'numeric', month: 'short' }).formatToParts(parse(key));
  return parts.map(p => p.type === 'day' ? `<b>${p.value}</b>` : esc(p.value.replace('.', ''))).join('');
}
function openEditor(key) {
  if (key === 'notes') { if (!db.notes.length) db.notes.push(newBlock()); }
  else if (!db.days[key] || !db.days[key].length) db.days[key] = [newBlock()];
  ed = { key, fid: null, occ: key === 'notes' ? [] : occurrences(key) };
  $('#edTitle').innerHTML = edTitle(key);
  renderRows(); window.renderAtts && renderAtts();
  $('#editor').hidden = false; closePop(); fitViewport();
  document.querySelectorAll('#paper textarea').forEach(grow); requestAnimationFrame(() => document.querySelectorAll('#paper textarea').forEach(grow)); if (document.fonts && document.fonts.ready) document.fonts.ready.then(() => ed && document.querySelectorAll('#paper textarea').forEach(grow));
  const rows = blocksOf(key); const last = rows[rows.length - 1];
  if (!hasContent(key) && !ed.occ.length) focusRow(last.id);
}
function closeEditor() {
  if (!ed) return;
  window.autoTimeAll && autoTimeAll();
  const key = ed.key; const bl = blocksOf(key);
  const clean = bl.filter(b => b.x.trim());
  if (key === 'notes') db.notes = clean; else if (clean.length) db.days[key] = clean; else delete db.days[key];
  flush(); ed = null; $('#editor').hidden = true; closePop(); document.activeElement && document.activeElement.blur();
  renderWeek();
}
$('#edClose').onclick = closeEditor; $('#tbOk').onclick = closeEditor;

function rowHTML(b) {
  const lb = labelOf(b.lb);
  return `<div style="${lb ? '--lc:' + lb.c : ''}" class="row ${lb ? 'lbl' : ''} ${b.rt && b.rt !== 'bed' ? 'rtin' : ''} ind${b.ind || 0} t-${b.t} ${b.d ? 'done' : ''} ${b.h ? 'hl' : ''} ${b.tm ? 'has-tm' : ''} ${ed.fid === b.id ? 'focus' : ''}" data-id="${b.id}">
    <button class="mk" tabindex="-1" aria-label="check"></button>
    <input class="tm" type="time" value="${esc(b.tm || '')}">
    <textarea rows="1" spellcheck="true" placeholder="${b.x ? '' : esc(t('placeholder'))}"></textarea>
    <span class="bd">${window.subProg ? subProg(b) : ''}${b.pr ? `<b class="pri p${b.pr}">${PRI[b.pr]}</b>` : ''}${b.rp ? '🔁' : ''}${b.tm && b.al != null && b.al !== '' ? '🔔' : ''}${window.rowBadges ? rowBadges(b) : ''}</span>${b.rid ? '' : '<span class="dgh" title="≡">≡</span>'}<span class="tick">✓</span></div>`;
}
function renderRows() {
  const paper = $('#paper'); const all = [...ed.occ, ...blocksOf(ed.key)]; paper.innerHTML = all.map(rowHTML).join('');
  all.forEach(b => { const ta = $(`[data-id="${b.id}"] textarea`, paper); ta.value = b.x; grow(ta); });
}
function grow(ta) { ta.style.height = '26px'; ta.style.height = Math.max(26, Math.ceil(ta.scrollHeight / 26) * 26) + 'px'; }
const findB = id => ed.occ.find(b => b.id === id) || blocksOf(ed.key).find(b => b.id === id);
const recOf = b => db.rec.find(r => r.id === b.rid);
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
    if (b.t === 'text' && !b.rid && !b.x.includes('\n')) {
      if (/^(\[\]|\[ \])\s/.test(b.x)) { b.t = 'todo'; b.x = b.x.replace(/^(\[\]|\[ \])\s/, ''); reRow(b, true); }
      else if (/^[-*•]\s/.test(b.x)) { b.t = 'bullet'; b.x = b.x.slice(2); reRow(b, true); }
    }
  } else if (e.target.classList.contains('tm')) { b.tm = e.target.value; clearFired(b.id); r.classList.toggle('has-tm', !!b.tm); }
  syncRec(b); save();
});
function reRow(b, keepFocus) {
  const r = $(`[data-id="${b.id}"]`); const tmp = document.createElement('div'); tmp.innerHTML = rowHTML(b); const n = tmp.firstElementChild;
  r.replaceWith(n); const ta = $('textarea', n); ta.value = b.x; grow(ta); if (keepFocus) focusRow(b.id);
}
paper.addEventListener('keydown', e => {
  const r = e.target.closest('.row'); if (!r || e.target.tagName !== 'TEXTAREA') return; const bl = blocksOf(ed.key); const i = bl.findIndex(b => b.id === r.dataset.id); const b = bl[i];
  if (i < 0) { // fila de serie recurrente: Enter salta a las líneas normales
    if (e.key === 'Enter') { e.preventDefault(); let f = bl[0]; if (!f || f.x.trim()) { f = newBlock(); bl.unshift(f); const occRows = document.querySelectorAll('#paper .row'); occRows[ed.occ.length - 1].insertAdjacentHTML('afterend', rowHTML(f)); } focusRow(f.id); }
    return;
  }
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault();
    if (!b.x.trim() && b.t !== 'text') { b.t = 'text'; reRow(b, true); save(); return; }  // salir de lista con línea vacía
    const ta = e.target, pos = ta.selectionStart, end = ta.selectionEnd;
    if (b.x.trim() && pos === 0 && end === 0) {           // cursor al inicio: la línea baja y queda un renglón libre arriba
      const up = newBlock(); bl.splice(i, 0, up); r.insertAdjacentHTML('beforebegin', rowHTML(up)); focusRow(b.id, false); ta.setSelectionRange(0, 0); save(); return;
    }
    const nb = newBlock(b.t === 'event' ? 'text' : b.t);
    if (pos < b.x.length) {                                // cursor en medio: dividir el texto
      nb.x = b.x.slice(end).replace(/^\s+/, ''); b.x = b.x.slice(0, pos).replace(/\s+$/, ''); ta.value = b.x; grow(ta);
    }
    bl.splice(i + 1, 0, nb); r.insertAdjacentHTML('afterend', rowHTML(nb)); const nt = $(`[data-id="${nb.id}"] textarea`); nt.value = nb.x; grow(nt); focusRow(nb.id, false); nt.setSelectionRange(0, 0); save();
  } else if (e.key === 'Backspace' && !b.x && !b.tm && bl.length > 1) {
    e.preventDefault(); bl.splice(i, 1); r.remove(); const prev = bl[Math.max(0, i - 1)]; focusRow(prev.id); save();
  }
});
paper.addEventListener('click', e => {
  const mk = e.target.closest('.mk'); const r = e.target.closest('.row');
  if (mk && r) { const b = findB(r.dataset.id); if (b.t !== 'text') { toggleDone(b); } else focusRow(b.id); }
  else if (e.target === paper) { // toque en zona vacía: ir al final
    const bl = blocksOf(ed.key); const last = bl[bl.length - 1];
    if (last.x.trim() || last.t !== 'text') { const nb = newBlock(); bl.push(nb); paper.insertAdjacentHTML('beforeend', rowHTML(nb)); focusRow(nb.id); } else focusRow(last.id);
  }
});
function syncRec(b) { if (!b.rid) return; const r = recOf(b); if (!r) return; r.x = b.x; r.tm = b.tm; r.h = b.h; r.t = b.t; r.lb = b.lb; r.pr = b.pr; }
function toggleDone(b) { b.d = !b.d; const r = $(`[data-id="${b.id}"]`); r.classList.toggle('done', b.d); if (b.rid) { const rc = recOf(b); (rc.done ||= {})[ed.key] = b.d; } save(); }
const curB = () => ed.fid ? findB(ed.fid) : null;

/* barra de herramientas (mantiene el foco del teclado) */
document.querySelectorAll('#toolbar button').forEach(btn => btn.addEventListener('mousedown', e => e.preventDefault()));
function closePop() { $('#pop').hidden = true; $('#pop').dataset.k = ''; }
function openPop(kind, html) { const p = $('#pop'); if (!p.hidden && p.dataset.k === kind) { closePop(); return false; } p.innerHTML = html; p.dataset.k = kind; p.hidden = false; return true; }
$('#tbAdd').onclick = () => {
  const icons = { text: 'A', todo: '☑', event: '🕒', bullet: '◆' };
  if (!openPop('add', TYPES.map(k => `<button class="opt" data-t="${k}"><i>${icons[k]}</i>${esc(t(k === 'bullet' ? 'bullet' : k))}</button>`).join('') + (window.p3AddItems ? p3AddItems() : ''))) return;
  $('#pop').onclick = e => {
    const o = e.target.closest('.opt'); if (!o) return;
    if (o.dataset.x) { closePop(); return p3Extra(o.dataset.x, e); } const type = o.dataset.t; const cur = curB(); closePop();
    if (cur && !cur.x.trim() && cur.t === 'text') { cur.t = type; reRow(cur, true); }
    else {
      const bl = blocksOf(ed.key); const i = cur && !cur.rid ? bl.indexOf(cur) : cur ? -1 : bl.length - 1; const nb = newBlock(type); bl.splice(i + 1, 0, nb);
      const anchor = i >= 0 ? bl[i] : ed.occ[ed.occ.length - 1]; const el = anchor && $(`[data-id="${anchor.id}"]`);
      if (el) el.insertAdjacentHTML('afterend', rowHTML(nb)); else $('#paper').insertAdjacentHTML('afterbegin', rowHTML(nb)); focusRow(nb.id);
    }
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
$('#tbHl').onclick = () => { const b = curB(); if (!b) return toast(t('pickLine')); b.h = !b.h; $(`[data-id="${b.id}"]`).classList.toggle('hl', b.h); syncRec(b); save(); };
$('#tbCheck').onclick = () => { const b = curB(); if (!b) return toast(t('pickLine')); toggleDone(b); };
$('#tbDel').onclick = () => {
  const b = curB(); if (!b) return toast(t('pickLine')); const bl = blocksOf(ed.key); const i = bl.indexOf(b);
  if (b.rid) { const rc = recOf(b); (rc.skip ||= []).push(ed.key); ed.occ = ed.occ.filter(o => o !== b); $(`[data-id="${b.id}"]`).remove(); ed.fid = null; save(); return toast(t('onlyDay')); }
  if (bl.length === 1) { b.x = ''; b.tm = ''; b.t = 'text'; b.d = b.h = false; reRow(b, true); } else { bl.splice(i, 1); $(`[data-id="${b.id}"]`).remove(); focusRow(bl[Math.max(0, i - 1)].id); }
  save(); toast(t('deleted'));
};
$('#tbMove').onclick = () => {
  const b = curB(); if (!b) return toast(t('pickLine')); if (b.rid) return toast('🔁 ' + t('series'));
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

/* ===== formulario de alarma y repetición ===== */
function openForm(cfg) {
  // cfg: {title, x?, tm, al, rec?{f,n,until,start}, canRepeat, onSave(v), onDelete?, delLabel?}
  const r = cfg.rec || {}; const m = $('#modal');
  const alSel = ['', ...alOpts].map(v => `<option value="${v}" ${String(cfg.al ?? '') === String(v) ? 'selected' : ''}>${esc(alLabel(v === '' ? null : v))}</option>`).join('');
  const rpSel = [['', 'noRepeat'], ['daily', 'daily'], ['weekly', 'weekly'], ['monthly', 'monthly'], ['yearly', 'yearly']].map(([v, k]) => `<option value="${v}" ${(r.f || '') === v ? 'selected' : ''}>${esc(t(k))}</option>`).join('');
  m.innerHTML = `<form class="mcard">
    <h3>${esc(cfg.title)}</h3>
    ${cfg.withText ? `<label>${esc(t('textL'))}</label><input name="x" value="${esc(cfg.x || '')}" maxlength="200" autocomplete="off">` : ''}
    ${cfg.withStart ? `<label>${esc(t('starts'))}</label><input type="date" name="start" value="${esc(r.start || todayStr())}" required>` : ''}
    <label>${esc(t('time'))}</label><input type="time" name="tm" value="${esc(cfg.tm || '')}">
    ${cfg.withMeta ? `<label>${esc(t('label'))}</label><select name="lb"><option value="">${esc(t('noLabel'))}</option>${db.labels.map(l => `<option value="${l.id}" ${cfg.lb === l.id ? 'selected' : ''}>● ${esc(l.n)}</option>`).join('')}</select>
    <label>${esc(t('priority'))}</label><select name="pr">${[0, 1, 2, 3].map(i => `<option value="${i}" ${(cfg.pr || 0) === i ? 'selected' : ''}>${esc(t('pri' + i))}</option>`).join('')}</select>` : ''}
    <label>${esc(t('alarmL'))}</label><select name="al">${alSel}</select>
    ${cfg.canRepeat ? `<label>${esc(t('repeat'))}</label><select name="f">${rpSel}</select>
      <div class="rpx" ${r.f ? '' : 'hidden'}><label>${esc(t('every'))}</label><input type="number" name="n" min="1" max="99" value="${+r.n || 1}">
      <label>${esc(t('until'))}</label><input type="date" name="until" value="${esc(r.until || '')}"></div>` : ''}
    <div class="two"><button type="button" class="alt" data-a="cancel">${esc(t('cancel'))}</button><button type="submit">${esc(t('save'))}</button></div>
    ${cfg.onDelete ? `<button type="button" class="danger" data-a="del">${esc(cfg.delLabel || t('del'))}</button>` : ''}
  </form>`;
  m.hidden = false; const f = $('form', m);
  const sel = f.elements.f; if (sel) sel.onchange = () => $('.rpx', f).hidden = !sel.value;
  f.onclick = e => { const a = e.target.dataset.a; if (a === 'cancel') m.hidden = true; if (a === 'del') { m.hidden = true; cfg.onDelete(); } };
  m.onclick = e => { if (e.target === m) m.hidden = true; };
  f.onsubmit = e => {
    e.preventDefault(); const g = n => f.elements[n] ? f.elements[n].value : undefined;
    const v = { x: g('x'), start: g('start'), tm: g('tm') || '', al: g('al') === '' ? null : +g('al'), f: g('f') || '', n: Math.max(1, +g('n') || 1), until: g('until') || '', lb: g('lb') || null, pr: +g('pr') || 0 };
    if (cfg.withText && !v.x.trim()) return toast(t('needText'));
    if (v.al !== null && !v.tm) return toast(t('needTime'));
    m.hidden = true; if (v.al !== null) askNotifPermission(); cfg.onSave(v);
  };
}
$('#tbAlarm').onclick = () => {
  const b = curB(); if (!b) return toast(t('pickLine')); closePop(); const rec = b.rid ? recOf(b) : null;
  openForm({
    title: t('alarm'), tm: b.tm, al: b.al, lb: b.lb, pr: b.pr, withMeta: true, rec: rec || {}, canRepeat: ed.key !== 'notes',
    onSave(v) {
      clearFired(b.id);
      if (rec) {   // fila de una serie
        if (!v.f) { // dejar de repetir: este día pasa a ser un evento único
          (rec.skip ||= []).push(ed.key); const nb = { ...newBlock(rec.t, rec.x), tm: v.tm, al: v.al, lb: v.lb, pr: v.pr, h: !!rec.h, d: !!(rec.done && rec.done[ed.key]) };
          blocksOf(ed.key).unshift(nb); ed.occ = ed.occ.filter(o => o !== b);
        } else { Object.assign(rec, { tm: v.tm, al: v.al, lb: v.lb, pr: v.pr, f: v.f, n: v.n, until: v.until }); b.tm = v.tm; b.al = v.al; b.lb = v.lb; b.pr = v.pr; }
        clearFired('r:' + rec.id);
      } else if (v.f) {  // convertir en serie
        db.rec.push({ id: uid(), t: b.t, x: b.x, tm: v.tm, al: v.al, lb: v.lb, pr: v.pr, h: b.h, start: ed.key, f: v.f, n: v.n, until: v.until, skip: [], done: b.d ? { [ed.key]: true } : {} });
        const bl = blocksOf(ed.key); bl.splice(bl.indexOf(b), 1); if (!bl.length) bl.push(newBlock()); ed.occ = occurrences(ed.key);
      } else { b.tm = v.tm; b.al = v.al; b.lb = v.lb; b.pr = v.pr; }
      ed.fid = null; renderRows(); save(); flush(); checkAlarms();
    }
  });
};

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
      cells += `<button class="d ${(db.days[k] && hasContent(k)) || db.rec.some(r => occursOn(r, k)) ? 'has' : ''} ${k === today ? 'today' : ''} ${k === view ? 'sel' : ''}" data-k="${k}">${d}</button>`;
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
  flush(); const copy = { ...db, settings: { ...db.settings, pin: null } }; const blob = new Blob([JSON.stringify(copy, null, 1)], { type: 'application/json' }); const a = document.createElement('a');
  a.href = URL.createObjectURL(blob); a.download = `cuaderno-${todayStr()}.json`; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 2000); toast(t('exported'));
}
$('#btnSave').onclick = () => exportData();
$('#fileIn').addEventListener('change', async e => {
  const f = e.target.files[0]; e.target.value = ''; if (!f) return;
  try {
    const j = JSON.parse(await f.text()); if (!j || typeof j.days !== 'object') throw 0;
    if (!confirm(t('confirmImport'))) return; const d = defaults(); const files = j._files; delete j._files; db = { ...d, ...j, settings: { ...d.settings, ...(j.settings || {}), pin: db.settings.pin } }; if (files && window.restoreFiles) await restoreFiles(files); flush(); applySettings(); renderWeek(); renderSettings(); toast(t('imported'));
  } catch (err) { toast(t('badFile')); }
});
let installEv = null, setView = 'main';
addEventListener('beforeinstallprompt', e => { e.preventDefault(); installEv = e; if (!$('#settings').hidden) renderSettings(); });
function renderSettings() {
  if (setView === 'rec') return renderRecManager();
  if (setView === 'labels') return renderLabelsManager();
  if (setView === 'cloud') return renderCloud();
  $('#setTitle').textContent = t('settings');
  const s = db.settings; const seg = (name, opts) => `<div class="seg">${opts.map(([v, l]) => `<button data-set="${name}" data-v="${v}" class="${String(s[name]) === String(v) ? 'on' : ''}">${esc(l)}</button>`).join('')}</div>`;
  const ns = notifState(); const nlabel = ns === 'on' ? t('notifOn') : ns === 'blocked' ? t('notifBlocked') : t('notifOff');
  $('#setBody').innerHTML = `
   <div class="grp">
     <button class="item" id="stCloud">☁ ${esc(t('cloud'))}<span class="v">${window.p4Status ? p4Status() : ''} ›</span></button>
     <button class="item" id="stRec">${esc(t('recurring'))}<span class="v">${db.rec.length} ›</span></button>
     <button class="item" id="stNotif">${esc(t('notif'))}<span class="v">${esc(nlabel)} ›</span></button>
     ${ns === 'on' ? `<button class="item" id="stTest">${esc(t('notifTest'))}<span class="v">🔔</span></button>` : ''}
     <button class="item" id="stPass">${esc(t('pass'))}<span class="v">${esc(s.pin ? t('passOn') : t('passOff'))} ›</span></button>
   </div>
   <div class="hint">${esc(t('alarmNote'))}</div>
   <div class="grp">
     <div class="item">${esc(t('weekStart'))}${seg('weekStart', [[1, t('mon')], [0, t('sun')]])}</div>
     <div class="item">${esc(t('language'))}${seg('lang', [['es', 'Español'], ['en', 'English']])}</div>
     <div class="item">${esc(t('theme'))}${seg('theme', [['light', t('light')], ['dark', t('dark')]])}</div>
     <div class="item col">${esc(t('cover'))}${seg('cover', [['wood', t('cvWood')], ['leather', t('cvLeather')], ['ocean', t('cvOcean')], ['minimal', t('cvMin')]])}</div>
     <div class="item">${esc(t('carry'))}${seg('carry', [['true', t('yes')], ['false', t('no')]])}</div>
     <button class="item" id="stLabels">${esc(t('labels'))}<span class="v">${db.labels.length} ›</span></button>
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
function renderRecManager() {
  $('#setTitle').textContent = t('recurring');
  const list = [...db.rec].sort((a, b) => a.start.localeCompare(b.start));
  $('#setBody').innerHTML = `<div class="grp">${list.length ? list.map(r => `<button class="item rec" data-rid="${r.id}"><span><b>${esc(r.x)}</b><small>${esc(recSummary(r))}</small></span><span class="v">›</span></button>`).join('') : `<div class="road">${esc(t('noRec'))}</div>`}</div>
   <div class="grp"><button class="item" id="recNew" style="color:#b794ff">${esc(t('newRec'))}</button></div>`;
}
function editSeries(r) {
  const isNew = !r; r = r || { id: uid(), t: 'event', x: '', tm: '', al: null, start: todayStr(), f: 'weekly', n: 1, until: '', skip: [], done: {} };
  openForm({
    title: t('recurring'), withText: true, withStart: true, withMeta: true, lb: r.lb, pr: r.pr, x: r.x, tm: r.tm, al: r.al, rec: r, canRepeat: true,
    onDelete: isNew ? null : () => { db.rec = db.rec.filter(q => q.id !== r.id); flush(); renderSettings(); },
    delLabel: t('delSeries'),
    onSave(v) {
      if (!v.f) v.f = 'daily';
      Object.assign(r, { x: v.x.trim(), tm: v.tm, al: v.al, lb: v.lb, pr: v.pr, start: v.start, f: v.f, n: v.n, until: v.until }); if (!r.t || r.t === 'text') r.t = 'event';
      if (isNew) db.rec.push(r); clearFired('r:' + r.id); flush(); renderSettings(); checkAlarms();
    }
  });
}
$('#btnSettings').onclick = () => { setView = 'main'; renderSettings(); $('#settings').hidden = false; };
$('#setBack').onclick = () => { if (setView !== 'main') { setView = 'main'; renderSettings(); return; } $('#settings').hidden = true; renderWeek(); };
$('#setBody').addEventListener('click', async e => {
  const b = e.target.closest('[data-set]');
  if (b) { const k = b.dataset.set; db.settings[k] = k === 'weekStart' ? +b.dataset.v : k === 'carry' ? b.dataset.v === 'true' : b.dataset.v; flush(); applySettings(); renderSettings(); return; }
  const rr = e.target.closest('[data-rid]'); if (rr) return editSeries(db.rec.find(r => r.id === rr.dataset.rid));
  const lr = e.target.closest('[data-lid]'); if (lr) return editLabel(db.labels.find(l => l.id === lr.dataset.lid));
  const id = e.target.closest('.item')?.id;
  if (id === 'recNew') editSeries(null);
  if (id === 'stCloud') { setView = 'cloud'; renderSettings(); }
  if (id === 'stRec') { setView = 'rec'; renderSettings(); }
  if (id === 'stLabels') { setView = 'labels'; renderSettings(); }
  if (id === 'lbNew') editLabel(null);
  if (id === 'stNotif') { if (notifState() === 'blocked') toast(t('notifBlocked')); else await askNotifPermission(); renderSettings(); }
  if (id === 'stTest') notify(t('reminder'), t('notifTestBody'), 'test');
  if (id === 'stPass') passMenu();
  if (id === 'stExport') exportData();
  if (id === 'stImport') $('#fileIn').click();
  if (id === 'stInstall' && installEv) { installEv.prompt(); await installEv.userChoice; installEv = null; renderSettings(); }
  if (id === 'stClear' && confirm(t('confirmClear'))) { db = defaults(); flush(); applySettings(); renderSettings(); renderWeek(); }
});

/* ===== bloqueo con código ===== */
async function hashPin(pin, salt) {
  const data = new TextEncoder().encode(salt + ':' + pin);
  if (crypto.subtle) {
    const key = await crypto.subtle.importKey('raw', data, 'PBKDF2', false, ['deriveBits']);
    const bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', hash: 'SHA-256', salt: new TextEncoder().encode(salt), iterations: 100000 }, key, 256);
    return [...new Uint8Array(bits)].map(x => x.toString(16).padStart(2, '0')).join('');
  }
  let h = 5381; for (const c of salt + pin) h = ((h << 5) + h + c.charCodeAt(0)) >>> 0; return 'x' + h;
}
const checkPin = async pin => db.settings.pin && (await hashPin(pin, db.settings.pin.salt)) === db.settings.pin.hash;
let pinWaiter = null, pinBuf = '';
function pinPrompt(title, { cancel = true, sub = '' } = {}) {
  return new Promise(res => {
    pinBuf = ''; $('#lockT').textContent = title; $('#lockS').textContent = sub; $('#lockC').hidden = !cancel; $('#lock').hidden = false; drawDots();
    pinWaiter = v => { pinWaiter = null; res(v); };
  });
}
function drawDots(err) { $('#lockDots').innerHTML = [0, 1, 2, 3].map(i => `<i class="${i < pinBuf.length ? 'on' : ''}"></i>`).join(''); $('#lockDots').classList.toggle('shake', !!err); }
$('#lockPad').innerHTML = [1, 2, 3, 4, 5, 6, 7, 8, 9, '', 0, '⌫'].map(k => k === '' ? '<span></span>' : `<button data-k="${k}">${k}</button>`).join('');
function pinKey(k) {
  if (!pinWaiter) return;
  if (k === '⌫') pinBuf = pinBuf.slice(0, -1); else if (pinBuf.length < 4) pinBuf += k;
  drawDots(); if (pinBuf.length === 4) { const v = pinBuf, w = pinWaiter; setTimeout(() => { pinBuf = ''; w(v); }, 120); }
}
$('#lockPad').addEventListener('click', e => { const b = e.target.closest('button'); if (b) pinKey(b.dataset.k); });
$('#lockC').onclick = () => { if (pinWaiter) { const w = pinWaiter; $('#lock').hidden = true; w(null); } };
addEventListener('keydown', e => { if ($('#lock').hidden) return; if (/^[0-9]$/.test(e.key)) pinKey(e.key); else if (e.key === 'Backspace') pinKey('⌫'); });
let locking = false, fails = 0, blockedUntil = 0;
async function lockApp() {
  if (!db.settings.pin || locking) return; locking = true; document.body.classList.add('locked');
  for (;;) {
    const wait = Math.ceil((blockedUntil - Date.now()) / 1000);
    const pin = await pinPrompt(t('enterPin'), { cancel: false, sub: wait > 0 ? `${t('tooMany')} ${wait}${t('secs')}` : '' });
    if (Date.now() < blockedUntil) { drawDots(true); continue; }
    if (await checkPin(pin)) break;
    fails++; if (fails >= 5) { blockedUntil = Date.now() + 30000; fails = 0; } drawDots(true);
    $('#lockS').textContent = t('wrongPin'); await new Promise(r => setTimeout(r, 500));
  }
  fails = 0; $('#lock').hidden = true; document.body.classList.remove('locked'); locking = false;
}
let hiddenAt = 0;
document.addEventListener('visibilitychange', () => {
  if (document.hidden) hiddenAt = Date.now(); else if (db.settings.pin && hiddenAt && Date.now() - hiddenAt > 30000) lockApp();
});
async function askNewPin() {
  const a = await pinPrompt(t('newPin')); if (a === null) return null;
  const b = await pinPrompt(t('repeatPin')); if (b === null) return null;
  if (a !== b) { toast(t('pinNoMatch')); $('#lock').hidden = true; return askNewPin(); }
  $('#lock').hidden = true; return a;
}
async function verifyCurrent() {
  for (let i = 0; i < 3; i++) { const p = await pinPrompt(t('curPin')); if (p === null) return false; $('#lock').hidden = true; if (await checkPin(p)) return true; toast(t('wrongPin')); }
  return false;
}
async function setPin(pin) { const salt = uid() + uid(); db.settings.pin = { salt, hash: await hashPin(pin, salt) }; flush(); }
function passMenu() {
  const done = () => { $('#lock').hidden = true; renderSettings(); };
  if (!db.settings.pin) { askNewPin().then(async p => { if (p) { await setPin(p); toast(t('pinOn')); } done(); }); return; }
  const m = $('#modal'); m.hidden = false;
  m.innerHTML = `<div class="mcard"><h3>${esc(t('pass'))}</h3><button class="opt2" data-a="chg">${esc(t('changePin'))}</button><button class="opt2" data-a="off">${esc(t('offPin'))}</button><button class="alt full" data-a="cancel">${esc(t('cancel'))}</button><p class="note">${esc(t('passNote'))}</p></div>`;
  m.onclick = async e => {
    const a = e.target.dataset.a; if (e.target === m || a === 'cancel') { m.hidden = true; return; } if (!a) return; m.hidden = true;
    if (!(await verifyCurrent())) return done();
    if (a === 'off') { db.settings.pin = null; flush(); toast(t('pinOff')); }
    else { const p = await askNewPin(); if (p) { await setPin(p); toast(t('pinChanged')); } }
    done();
  };
}

/* ===== inicio ===== */
applySettings(); renderWeek(); checkAlarms(); lockApp();
if ('serviceWorker' in navigator && location.protocol.startsWith('http') && !(window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform())) navigator.serviceWorker.register('sw.js').catch(() => {});
setInterval(() => { if (ed === null) renderWeek(); }, 60 * 60 * 1000);
