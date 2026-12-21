'use strict';
/* ===== Puente nativo (Capacitor): notificaciones reales, compartir archivos, botón atrás, dictado.
   En la web normal NATIVE es false y este archivo no hace nada. ===== */
window.APP_VERSION = '1.10.0';
const NATIVE = !!(window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform());
if (NATIVE) {
  const P = Capacitor.Plugins; const LN = P.LocalNotifications;
  let nativePerm = 'off';
  const idOf = s => { let h = 7; for (const c of s) h = (h * 31 + c.charCodeAt(0)) | 0; return (Math.abs(h) % 2000000000) + 1000; };
  const refreshPerm = async () => { try { const p = await LN.checkPermissions(); nativePerm = p.display === 'granted' ? 'on' : p.display === 'denied' ? 'blocked' : 'off'; } catch (e) {} };

  /* permisos + canal de alarmas */
  LN.createChannel({ id: 'alarms', name: 'Alarmas y recordatorios', description: 'Avisos de tus eventos y tareas', importance: 5, visibility: 1, vibration: true, lights: true }).catch(() => {});
  LN.registerActionTypes({ types: [{ id: 'ALARM', actions: [{ id: 'snooze', title: t('snooze10') }, { id: 'done', title: t('alDone') }] }] }).catch(() => {});
  const repIds = tag => [1, 2, 3].map(i => idOf(tag + '#r' + i));
  window.nativeCancelRepeats = tag => { const base = String(tag).split('#')[0]; LN.cancel({ notifications: repIds(base).map(id => ({ id })) }).catch(() => {}); };
  window.nativeSnooze = (tag, x, tm, minutes) => LN.schedule({ notifications: [{ id: idOf(tag + '#s' + Date.now()), title: x, body: tm || '', channelId: 'alarms', smallIcon: 'ic_stat_icon', actionTypeId: 'ALARM', extra: { tag }, schedule: { at: new Date(Date.now() + minutes * 60000), allowWhileIdle: true } }] }).catch(() => {});
  LN.addListener('localNotificationActionPerformed', ev => {
    const n = ev.notification || {}; const tag = n.extra && n.extra.tag; if (!tag) return;
    if (String(tag).startsWith('cierre|')) { setTimeout(() => cierreFromAlarm(tag), 400); return; }
    if (ev.actionId === 'snooze') { nativeCancelRepeats(tag); nativeSnooze(tag, n.title, n.body, 10); }
    else { nativeCancelRepeats(tag); if (ev.actionId === 'done') markDoneByTag(tag); }
  });
  askNotifPermission = async function () {
    await LN.requestPermissions().catch(() => {});
    try { const ex = await LN.checkExactNotificationSetting(); if (ex.exact_alarm !== 'granted') await LN.changeExactNotificationSetting(); } catch (e) {}
    await refreshPerm(); if (!$('#settings').hidden) renderSettings(); nativeReschedule();
  };
  notifState = () => nativePerm;
  refreshPerm().then(() => { if (nativePerm === 'off') askNotifPermission(); });

  /* widget de la pantalla de inicio: resumen de hoy */
  const getWB = () => { try { return (Capacitor.Plugins && Capacitor.Plugins.WidgetBridge) || (Capacitor.registerPlugin && Capacitor.registerPlugin('WidgetBridge')) || null; } catch (e) { return null; } };
  function pushWidget() {
    const WB = getWB(); if (!WB) { window.__wE = 'plugin no disponible'; return Promise.resolve(); }
    const doSet = () => {
      const k = todayStr();
      const title = '📒 ' + new Intl.DateTimeFormat(loc(), { weekday: 'long', day: 'numeric', month: 'short' }).format(new Date()).replace(/\./g, '');
      const cs = CS(); return WB.setData({ title, items: JSON.stringify(widgetItems()), day: k, cierre_on: cs.on, cierre_hour: cs.whour, cierre_done: CI()[k] ? k : '' }).then(r => { window.__wOk = r; return r; }).catch(e => { window.__wE = e && e.message || String(e); if (!window.__wErr) { window.__wErr = 1; toast('Widget: ' + window.__wE); } });
    };
    try {
      /* primero aplica lo que se marcó desde el widget con la app cerrada */
      if (WB.getActions) return WB.getActions().then(r => { try { applyWidgetActions(JSON.parse((r && r.actions) || '[]')); } catch (e) {} }).catch(() => {}).then(doSet);
      return doSet();
    } catch (e) { if (!window.__wErr) { window.__wErr = 1; toast('Widget: ' + e.message); } return Promise.resolve(); }
  }
  /* si se abrió desde el widget: ir directo al día de hoy (no a la semana) */
  let launchTry = 0;
  function checkLaunch() {
    const WB = getWB(); if (!WB || !WB.getLaunch) return;
    WB.getLaunch().then(r => {
      if (r && r.quick) { setTimeout(() => { if (window.quickFromLaunch) quickFromLaunch(r.quick); }, 400); if (!r.social && !r.cierre && !r.day) return; }
      if (r && r.social) { setTimeout(() => { if (typeof socialOpen === 'function') socialOpen(); }, 300); return; }
      if (r && r.cierre) { setTimeout(() => { if (typeof cierreOpen === 'function') cierreOpen(todayStr()); }, 300); return; }
      if (!r || !r.day) return;
      const go = () => {
        if (!$('#lock').hidden || !$('#modal').hidden) { if (++launchTry < 40) setTimeout(go, 500); return; }
        launchTry = 0; document.querySelectorAll('#pop').forEach(p => p.hidden = true);
        if (!$('#pg').hidden) closePage(); if (typeof ed !== 'undefined' && ed) closeEditor();
        view = todayStr(); renderWeek(); openEditor(todayStr());
      }; go();
    }).catch(() => {});
  }
  setTimeout(checkLaunch, 500); setTimeout(checkLaunch, 1800);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(checkLaunch, 250); });
  try { Capacitor.Plugins.App.addListener('resume', () => setTimeout(checkLaunch, 250)); } catch (e) {}
  window.nativePushWidget = pushWidget; setTimeout(pushWidget, 800);
  document.addEventListener('visibilitychange', pushWidget);
  window.nativeSoonResched = () => nativeSoon();
  /* diagnóstico del cierre: ¿cuántas notificaciones hay programadas y cuándo es la próxima del cierre? */
  window.nativeCierreInfo = async () => {
    await refreshPerm(); const pend = await LN.getPending(); const ci = pend.notifications.filter(n => n.extra && String(n.extra.tag || '').startsWith('cierre|'));
    const nxt = ci.map(n => n.schedule && n.schedule.at ? new Date(n.schedule.at).getTime() : 0).filter(Boolean).sort((a, b) => a - b)[0];
    return { perm: nativePerm, total: pend.notifications.length, cierre: ci.length, next: nxt || 0 };
  };
  window.nativeCierreTest = () => LN.schedule({ notifications: [{ id: idOf('cierretest' + Date.now()), title: '🌙 ' + t('ciT'), body: 'Prueba', channelId: 'alarms', smallIcon: 'ic_stat_icon', schedule: { at: new Date(Date.now() + 15000), allowWhileIdle: true }, extra: { key: todayStr(), tag: 'cierre|' + todayStr() } }] });
  /* programa en el sistema las alarmas de los próximos 30 días (y el fin del Pomodoro) */
  let rsT = null, busy = false;
  async function nativeReschedule() {
    if (busy) { nativeSoon(); return; } busy = true;
    try {
      pushWidget();
      await refreshPerm(); if (nativePerm !== 'on') return;
      const pend = await LN.getPending(); if (pend.notifications.length) await LN.cancel({ notifications: pend.notifications.map(n => ({ id: n.id })) });
      const now = Date.now(); const list = [];
      for (let d = 0; d <= 30 && list.length < 400; d++) {
        const key = ymd(addDays(new Date(), d));
        alarmList(key).forEach(a => {
          const [h, m] = a.tm.split(':').map(Number); const ev = parse(key); ev.setHours(h, m, 0, 0); const fire = ev.getTime() - a.al * 60000;
          if (fire > now + 1000) {
            const body = `${a.tm}${a.al ? ' · ' + alLabel(a.al) : ''}`;
            const isCi = a.id.startsWith('cierre|');
            list.push({ id: idOf(a.id), title: a.x, body, channelId: 'alarms', schedule: { at: new Date(fire), allowWhileIdle: true }, smallIcon: 'ic_stat_icon', actionTypeId: isCi ? undefined : 'ALARM', extra: { key, tag: a.id } });
            if (db.settings.insist && !isCi) [5, 10, 15].forEach((m, i) => list.push({ id: idOf(a.id + '#r' + (i + 1)), title: '⏰ ' + a.x, body, channelId: 'alarms', schedule: { at: new Date(fire + m * 60000), allowWhileIdle: true }, smallIcon: 'ic_stat_icon', actionTypeId: 'ALARM', extra: { key, tag: a.id } }));
          }
        });
      }
      if (typeof ps !== 'undefined' && ps.running && ps.endAt > now + 1000) list.push({ id: 1, title: ps.mode === 'work' ? t('pomoDone') : t('breakDone'), body: ps.task || '', channelId: 'alarms', schedule: { at: new Date(ps.endAt), allowWhileIdle: true }, smallIcon: 'ic_stat_icon' });
      if (list.length) await LN.schedule({ notifications: list });
    } catch (e) { console.error('native schedule', e); } finally { busy = false; }
  }
  const nativeSoon = () => { clearTimeout(rsT); rsT = setTimeout(nativeReschedule, 1500); };
  const _flushN = flush; flush = function () { _flushN(); nativeSoon(); clearTimeout(window.__wT); window.__wT = setTimeout(pushWidget, 400); };
  document.addEventListener('visibilitychange', () => { if (!document.hidden) nativeSoon(); });
  document.addEventListener('click', e => { if (['pomoGo', 'pomoReset'].includes(e.target.id) || e.target.closest('.pmode')) nativeSoon(); });
  nativeSoon();

  /* con la app abierta: aviso en pantalla + sonido; la notificación del sistema ya la programó el paso anterior */
  const _notify = notify;
  notify = function (title, body, tag) {
    if (tag === 'test') { LN.schedule({ notifications: [{ id: idOf('test' + Date.now()), title, body, channelId: 'alarms', smallIcon: 'ic_stat_icon', schedule: { at: new Date(Date.now() + 800) } }] }).catch(() => {}); }
    if (tag && String(tag).startsWith('cierre|')) { toast('🌙 ' + title, 5000); beep(); return setTimeout(() => cierreFromAlarm(tag), 300); }
    if (tag && String(tag).includes('|')) { cancelRepeats(tag); return showAlarmCard(title, body, tag, true); }
    toast('🔔 ' + title + (body ? ' · ' + body : ''), 7000); beep(); navigator.vibrate && navigator.vibrate([200, 100, 200]);
  };

  /* guardar/compartir archivos (copia .json y PDF) */
  downloadBlob = async function (blob, name) {
    const b64 = await new Promise(r => { const fr = new FileReader(); fr.onload = () => r(String(fr.result).split(',')[1]); fr.readAsDataURL(blob); });
    const f = await P.Filesystem.writeFile({ path: name, data: b64, directory: 'CACHE' });
    await P.Share.share({ title: name, url: f.uri, dialogTitle: name });
  };

  /* botón atrás de Android: cierra la capa de arriba; si no hay ninguna, sale */
  P.App.addListener('backButton', () => {
    if (!$('#lock').hidden) return;
    const m = $('#modal'); if (!m.hidden) { m.hidden = true; return; }
    if (!$('#pg').hidden) return closePage();
    if (!$('#settings').hidden) return $('#setBack').click();
    if (!$('#calendar').hidden) return $('#calCancel').click();
    if (!$('#search').hidden) return $('#sCancel').click();
    if (ed) return closeEditor();
    P.App.exitApp();
  });

  /* dictado por voz nativo (Android SpeechRecognizer) */
  const SRP = P.SpeechRecognition;
  if (SRP) dictate = async function () {
    try {
      const perm = await SRP.requestPermissions(); if (perm.speechRecognition !== 'granted') return toast(t('noMic'));
      const r = await SRP.start({ language: db.settings.lang === 'en' ? 'en-US' : 'es-CO', maxResults: 1, prompt: t('listening').replace('🎤 ', ''), partialResults: false, popup: true });
      const txt = r && r.matches && r.matches[0]; if (!txt) return; const p = parseDictation(txt); const nb = newBlock(p.type, p.x); nb.tm = p.tm; insertBlock(nb); save();
    } catch (e) { toast(t('noSpeech')); }
  };
}
