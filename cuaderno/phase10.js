'use strict';
/* ===== Fase 10: tiempo en redes sociales (mapa de calor, tendencia, avisos, IA) + widget "Redes hoy" ===== */
Object.assign(I18N.es, {
  soVsY: 'vs ayer', soVsAvg: 'vs tu promedio de 7 días', soStreak: n => `🔥 ${n} día(s) seguidos bajo tu límite (sin contar hoy)`, soGoal: 'Meta de reducción semanal', soGoalOff: 'Sin meta', soGoalTxt: (a, b, p) => `Meta diaria: ${a} (−${p} % de tu promedio de ${b})`, soGoalUse: 'Usar como límite diario',
  soTrend: 'Últimos 7 días', soHeat: 'Mapa de calor: ¿a qué horas usas más redes?', soPeakH: (h, m) => `Hora pico: ${h} (${m} min en promedio)`, soPeakD: (d, m) => `Día más fuerte: ${d} (${m} en promedio)`, soSlots: 'Reparto del día',
  soOpens: 'Aperturas y sesiones de hoy', soOpensN: n => `Abriste redes ${n} veces hoy`, soAvgSess: 'por sesión', soCompulsive: '⚠ Muchas aperturas muy cortas: se parece a revisar por impulso.', soByApp: 'Por app · últimos 7 días', soCat: 'Por categoría · 7 días',
  soSaved: (d, w) => `Esta semana promedias ${d} menos por día que la anterior (≈ ${w} al mes)`, soMore: (d) => `Esta semana promedias ${d} más por día que la anterior`, soAlerts: 'Avisos (80 %, 100 % y sesiones largas)', soLong: 'Avisar tras X min seguidos en una app', soOffTxt: 'No', soMinTxt: m => `${m} min`,
  soAI: '🧠 Analizar mis redes con IA', soAIT: 'Análisis de tus redes', soLoading: 'Leyendo tu uso…', soHist: 'El historial por hora se guarda en tu teléfono cada vez que abres la app (Android solo conserva ~7-10 días).', soNoData: 'Aún no hay datos suficientes.', soRs: 'Redes hoy', soDays: 'días', yes: 'Sí', no: 'No',
  catR: 'Redes', catV: 'Video', catM: 'Mensajería',
});
Object.assign(I18N.en, {
  soVsY: 'vs yesterday', soVsAvg: 'vs your 7-day average', soStreak: n => `🔥 ${n} day(s) in a row under your limit (not counting today)`, soGoal: 'Weekly reduction goal', soGoalOff: 'No goal', soGoalTxt: (a, b, p) => `Daily target: ${a} (−${p}% of your ${b} average)`, soGoalUse: 'Use as daily limit',
  soTrend: 'Last 7 days', soHeat: 'Heat map: when do you use social media most?', soPeakH: (h, m) => `Peak hour: ${h} (${m} min on average)`, soPeakD: (d, m) => `Heaviest day: ${d} (${m} on average)`, soSlots: 'Share of the day',
  soOpens: 'Opens and sessions today', soOpensN: n => `You opened social apps ${n} times today`, soAvgSess: 'per session', soCompulsive: '⚠ Many very short opens: looks like impulse checking.', soByApp: 'By app · last 7 days', soCat: 'By category · 7 days',
  soSaved: (d, w) => `This week you average ${d} less per day than last week (≈ ${w} a month)`, soMore: d => `This week you average ${d} more per day than last week`, soAlerts: 'Alerts (80%, 100% and long sessions)', soLong: 'Alert after X min in a row in one app', soOffTxt: 'No', soMinTxt: m => `${m} min`,
  soAI: '🧠 Analyze my social media with AI', soAIT: 'Your social media analysis', soLoading: 'Reading your usage…', soHist: 'Hourly history is saved on your phone each time you open the app (Android keeps only ~7-10 days).', soNoData: 'Not enough data yet.', soRs: 'Social today', soDays: 'days', yes: 'Yes', no: 'No',
  catR: 'Social', catV: 'Video', catM: 'Messaging',
});

const SOC = [
  { id: 'ig', n: 'Instagram', p: ['com.instagram.android', 'com.instagram.lite'], d: 1, c: 'R' }, { id: 'fb', n: 'Facebook', p: ['com.facebook.katana', 'com.facebook.lite'], d: 1, c: 'R' },
  { id: 'tt', n: 'TikTok', p: ['com.zhiliaoapp.musically', 'com.ss.android.ugc.trill'], d: 1, c: 'R' }, { id: 'x', n: 'X (Twitter)', p: ['com.twitter.android'], d: 1, c: 'R' },
  { id: 'th', n: 'Threads', p: ['com.instagram.barcelona'], d: 1, c: 'R' }, { id: 'sn', n: 'Snapchat', p: ['com.snapchat.android'], d: 1, c: 'R' },
  { id: 'pi', n: 'Pinterest', p: ['com.pinterest'], d: 1, c: 'R' }, { id: 'rd', n: 'Reddit', p: ['com.reddit.frontpage'], d: 1, c: 'R' }, { id: 'li', n: 'LinkedIn', p: ['com.linkedin.android'], d: 1, c: 'R' },
  { id: 'yt', n: 'YouTube', p: ['com.google.android.youtube'], d: 0, c: 'V' }, { id: 'wa', n: 'WhatsApp', p: ['com.whatsapp', 'com.whatsapp.w4b'], d: 0, c: 'M' },
  { id: 'tg', n: 'Telegram', p: ['org.telegram.messenger'], d: 0, c: 'M' }, { id: 'ms', n: 'Messenger', p: ['com.facebook.orca'], d: 0, c: 'M' },
];
const SO = () => { const s = (db.settings.social ||= {}); if (!s.apps) s.apps = SOC.filter(x => x.d).map(x => x.id); if (s.limit == null) s.limit = 0; if (s.goal == null) s.goal = 0; if (s.alerts == null) s.alerts = true; if (s.long == null) s.long = 20; if (!s.heat) s.heat = 14; return s; };
const wb9 = () => { try { return (typeof Capacitor !== 'undefined' && ((Capacitor.Plugins && Capacitor.Plugins.WidgetBridge) || (Capacitor.registerPlugin && Capacitor.registerPlugin('WidgetBridge')))) || null; } catch (e) { return null; } };
const fmtS = sec => { const m = Math.round(sec / 60); return m < 60 ? m + ' min' : Math.floor(m / 60) + ' h ' + pad(m % 60) + ' min'; };
const nameCat = n => { const x = SOC.find(y => y.n === n); return x ? x.c : 'R'; };

/* ---------- historial local (por dispositivo, no se sincroniza) ---------- */
const SOK = 'cuaderno.social';
let shCache = null;
const shGet = () => shCache || (shCache = (() => { try { return JSON.parse(localStorage.getItem(SOK)) || {}; } catch (e) { return {}; } })());
const shSave = () => { const o = shGet(), ks = Object.keys(o).sort(); ks.slice(0, Math.max(0, ks.length - 120)).forEach(k => delete o[k]); try { localStorage.setItem(SOK, JSON.stringify(o)); } catch (e) { } };
const dayTot = d => d && d.h ? d.h.reduce((a, b) => a + b, 0) : 0;
const firstKey = () => Object.keys(shGet()).sort()[0] || null;
const lastKeys = (n, end = todayStr()) => Array.from({ length: n }, (_, i) => ymd(addDays(parse(end), -(n - 1 - i))));
let lastSync = 0;
async function socialSync(days = 14, force) {
  const WB = wb9(); if (!WB || !WB.socialHistory) return { access: false, native: false };
  if (!force && Date.now() - lastSync < 20000) return { access: true, native: true, cached: true };
  try {
    const r = await WB.socialHistory({ days }); if (!r.access) { lastSync = 0; return { access: false, native: true }; } lastSync = Date.now();
    const d = JSON.parse(r.data || '{}'), o = shGet(); Object.keys(d).forEach(k => { o[k] = d[k]; }); shSave(); return { access: true, native: true };
  } catch (e) { return { access: false, native: true, err: String(e && e.message || e) }; }
}
function socialMin(key) { const o = shGet(), f = firstKey(); if (!f || key < f) return null; return Math.round(dayTot(o[key]) / 60); }
function socialLineHTML(key) { const m = socialMin(key); if (m == null) return ''; return `<div style="margin:8px 2px 0;font-size:14px;color:var(--mute)">📱 ${esc(t('soRs'))}: <b style="color:inherit">${esc(fmtS(m * 60))}</b></div>`; }
function peakHour(n = 14) {
  const o = shGet(), ks = lastKeys(n).filter(k => o[k]); if (ks.length < 3) return null; const sum = Array(24).fill(0); ks.forEach(k => o[k].h.forEach((v, i) => { sum[i] += v; }));
  const mx = Math.max(...sum); if (mx < 300) return null; return { h: sum.indexOf(mx), avgMin: Math.round(mx / ks.length / 60), days: ks.length };
}
const socialPeak = () => { const p = peakHour(); return p ? p.h : null; };
function socialAiLine(key) { const o = shGet()[key], p = peakHour(); let s = ''; if (p) s += `, hora pico ${p.h}:00`; if (o && o.o) { const top = Object.entries(o.o).sort((a, b) => b[1] - a[1])[0]; if (top) s += `, abrió ${top[0]} ${top[1]} veces`; } return s; }

/* ---------- hoja de cálculo: pestaña "Redes sociales" (minutos por hora de cada día) ---------- */
async function socialToSheet() {
  const s = (typeof CS === 'function') && CS(); if (!s || !s.url) return;
  const o = shGet(), SS = (db.settings.socialSheet ||= {}), today = todayStr(); const ks = Object.keys(o).sort().filter(k => k >= (ymd(addDays(new Date(), -30))));
  const sig = k => JSON.stringify(o[k]).length + ':' + dayTot(o[k]); const pend = ks.filter(k => SS[k] !== sig(k));
  for (let i = 0; i < pend.length; i += 4) {
    const part = pend.slice(i, i + 4), pl = {};
    part.forEach(k => { const d = o[k]; pl[k] = { h: d.h.map(v => Math.round(v / 60)), a: Object.fromEntries(Object.entries(d.a || {}).map(([n, v]) => [n, Math.round(v / 60)])), o: Object.values(d.o || {}).reduce((a, b) => a + b, 0) }; });
    try { await cierreCall({ rd: JSON.stringify(pl) }); part.forEach(k => { SS[k] = sig(k); }); flush(); } catch (e) { return; }
  }
}
/* ---------- configuración hacia Android ---------- */
function socialPush() { const WB = wb9(); if (!WB || !WB.socialConfig) return Promise.resolve(); const S = SO(); return WB.socialConfig({ apps: JSON.stringify(SOC.filter(x => S.apps.includes(x.id)).map(x => ({ n: x.n, p: x.p }))), limit: S.limit || 0, alerts: !!S.alerts, longMin: S.long || 0 }).catch(() => { }); }

/* ---------- pantalla ---------- */
const avgDays = (keys) => { const o = shGet(), f = firstKey(); const ks = keys.filter(k => f && k >= f); if (!ks.length) return null; return { avg: ks.reduce((a, k) => a + dayTot(o[k]), 0) / ks.length, n: ks.length }; };
function heatHTML(n) {
  const o = shGet(), f = firstKey(), ks = lastKeys(n); let cap = 10; ks.forEach(k => o[k] && o[k].h.forEach(v => { cap = Math.max(cap, v / 60); }));
  const lab = Array.from({ length: 24 }, (_, i) => `<div style="font-size:9px;text-align:center;color:var(--mute)">${[0, 6, 12, 18].includes(i) ? i : ''}</div>`).join('');
  const rows = ks.map(k => { const d = o[k], known = f && k >= f; return `<div style="font-size:10px;color:var(--mute);white-space:nowrap">${esc(fmtD(k, { weekday: 'narrow' }))} ${parse(k).getDate()}</div>` + Array.from({ length: 24 }, (_, i) => { const v = d ? d.h[i] / 60 : 0; const bg = !known ? 'transparent' : v < 0.5 ? 'var(--bar)' : `rgba(122,59,219,${(0.15 + 0.85 * Math.min(1, v / cap)).toFixed(2)})`; return `<div title="${i}:00 · ${Math.round(v)} min" style="height:${n > 14 ? 9 : 14}px;border-radius:2px;background:${bg}"></div>`; }).join(''); }).join('');
  return `<div style="display:grid;grid-template-columns:34px repeat(24,1fr);gap:2px;align-items:center"><div></div>${lab}${rows}</div>`;
}
async function renderSocial(body) {
  const WB = wb9(); if (!WB || !WB.socialHistory) { body.innerHTML = `<p style="padding:8px">${esc(t('soNoNative'))}</p>`; return; }
  if (!body.dataset.loaded) body.innerHTML = `<p style="padding:8px;color:var(--mute)">${esc(t('soLoading'))}</p>`;
  await socialPush(); const st = await socialSync(14); socialToSheet(); body.dataset.loaded = '1';
  if (!st.access) { body.innerHTML = `<div style="padding:8px"><p style="font-size:15px;line-height:1.4">${esc(t('soPerm'))}</p><button data-so="perm" style="width:100%;margin-top:10px;padding:13px;border-radius:12px;background:#7a3bdb;color:#fff;font-weight:600">${esc(t('soGrant'))}</button></div>`; return; }
  const S = SO(), o = shGet(), today = todayStr(), tk = dayTot(o[today]), lim = (S.limit || 0) * 60, over = lim && tk > lim;
  const yk = ymd(addDays(new Date(), -1)), y = shGet()[yk] ? dayTot(o[yk]) : null, prev7 = avgDays(lastKeys(7, yk)), p14 = avgDays(lastKeys(7, ymd(addDays(new Date(), -8))));
  const cmp = (v, base) => { if (base == null) return ''; const d = Math.round((v - base) / 60); return d === 0 ? '=' : (d > 0 ? `<span style="color:#d33a3a">▲ ${d} min</span>` : `<span style="color:#2f9e44">▼ ${-d} min</span>`); };
  let h = `<div style="padding:4px 2px 30px">`;
  /* hoy */
  h += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px"><div style="font-size:12px;color:var(--mute)">${esc(t('soToday'))}</div><div style="font-size:34px;font-weight:700;color:${over ? '#d33a3a' : '#4b1fa8'}">${esc(fmtS(tk))}</div>
    <div style="font-size:13px;color:var(--mute)">${y != null || firstKey() < yk ? `${cmp(tk, y == null ? 0 : y)} ${esc(t('soVsY'))}` : ''}${prev7 ? ` · ${cmp(tk, prev7.avg)} ${esc(t('soVsAvg'))}` : ''}</div>
    ${lim ? `<div style="height:8px;border-radius:6px;background:var(--bar);overflow:hidden;margin:8px 0 2px"><div style="height:100%;width:${Math.min(100, tk / lim * 100)}%;background:${over ? '#d33a3a' : '#7a3bdb'}"></div></div><div style="font-size:12px;color:var(--mute)">${esc(t('soLimit').split(' (')[0])}: ${esc(fmtS(lim))}</div>` : ''}`;
  if (lim) { let n = 0; const f = firstKey(); for (let i = 1; i < 60; i++) { const k = ymd(addDays(new Date(), -i)); if (!f || k < f) break; if (dayTot(o[k]) <= lim) n++; else break; } if (n) h += `<div style="margin-top:6px;font-size:14px">${esc(t('soStreak')(n))}</div>`; }
  h += `</div>`;
  /* meta de reducción + ahorro */
  const base = avgDays(lastKeys(7, yk));
  h += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:10px"><div style="display:flex;justify-content:space-between;align-items:center"><b>${esc(t('soGoal'))}</b><select data-so="goal" style="font-size:15px;padding:6px;border-radius:8px">${[0, 5, 10, 15, 20, 30].map(v => `<option value="${v}" ${S.goal === v ? 'selected' : ''}>${v ? '−' + v + ' %' : esc(t('soGoalOff'))}</option>`).join('')}</select></div>`;
  if (S.goal && base && base.n >= 3) { const tg = base.avg * (1 - S.goal / 100); h += `<div style="font-size:14px;margin-top:6px">${esc(t('soGoalTxt')(fmtS(tg), fmtS(base.avg), S.goal))}</div><button data-so="usegoal" data-m="${Math.max(5, Math.round(tg / 300) * 5)}" style="margin-top:6px;padding:8px 12px;border-radius:10px;background:var(--bar)">${esc(t('soGoalUse'))}</button>`; }
  if (prev7 && p14 && prev7.n >= 3 && p14.n >= 3) { const d = Math.round((p14.avg - prev7.avg) / 60); if (d > 0) h += `<div style="font-size:14px;margin-top:8px;color:#2f9e44">${esc(t('soSaved')(d + ' min', fmtS(d * 30 * 60)))}</div>`; else if (d < 0) h += `<div style="font-size:14px;margin-top:8px;color:#d33a3a">${esc(t('soMore')(-d + ' min'))}</div>`; }
  h += `</div>`;
  /* tendencia 7 días */
  const k7 = lastKeys(7), mx7 = Math.max(60, ...k7.map(k => dayTot(o[k])));
  h += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:10px"><b>${esc(t('soTrend'))}</b><div style="display:flex;gap:6px;align-items:flex-end;height:96px;margin-top:8px">${k7.map(k => { const v = dayTot(o[k]); return `<div style="flex:1;text-align:center;font-size:10px;color:var(--mute)"><div style="font-size:10px">${v ? Math.round(v / 60) : ''}</div><div style="height:${Math.max(2, v / mx7 * 64)}px;background:${lim && v > lim ? '#d33a3a' : '#7a3bdb'};border-radius:4px 4px 0 0;margin-top:2px"></div>${esc(fmtD(k, { weekday: 'narrow' }))}</div>`; }).join('')}</div></div>`;
  /* mapa de calor */
  const hn = S.heat, pk = peakHour(hn), dowSum = Array(7).fill(0), dowN = Array(7).fill(0); lastKeys(hn).forEach(k => { if (o[k]) { const w = parse(k).getDay(); dowSum[w] += dayTot(o[k]); dowN[w]++; } });
  const dowAvg = dowSum.map((v, i) => dowN[i] ? v / dowN[i] : 0), dmx = Math.max(...dowAvg), dwi = dowAvg.indexOf(dmx);
  const slot = (a, z) => { let s = 0, all = 0; lastKeys(hn).forEach(k => o[k] && o[k].h.forEach((v, i) => { all += v; if (i >= a && i < z) s += v; })); return all ? Math.round(s / all * 100) : 0; };
  h += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:10px"><b>${esc(t('soHeat'))}</b><div style="display:flex;gap:6px;margin:8px 0">${[7, 14, 30].map(n => `<button data-so="heat" data-n="${n}" style="padding:6px 12px;border-radius:99px;border:1px solid var(--rule);${hn === n ? 'background:#7a3bdb;color:#fff' : ''}">${n} ${esc(t('soDays'))}</button>`).join('')}</div>${heatHTML(hn)}`;
  if (pk) h += `<div style="font-size:14px;margin-top:8px">⏰ ${esc(t('soPeakH')(pk.h + ':00–' + ((pk.h + 1) % 24) + ':00', Math.round(pk.avgMin)))}</div>`; else h += `<div style="font-size:13px;color:var(--mute);margin-top:8px">${esc(t('soNoData'))}</div>`;
  if (dmx > 0) h += `<div style="font-size:14px;margin-top:4px">📅 ${esc(t('soPeakD')(cap(fmtD(ymd(addDays(wkStart9(new Date()), (dwi - (db.settings.weekStart ?? 1) + 7) % 7)), { weekday: 'long' })), fmtS(dmx)))}</div>`;
  h += `<div style="font-size:13px;color:var(--mute);margin-top:6px">${esc(t('soSlots'))}: 🌙 0–6 h ${slot(0, 6)} % · 🌅 6–12 h ${slot(6, 12)} % · ☀️ 12–18 h ${slot(12, 18)} % · 🌆 18–24 h ${slot(18, 24)} %</div><div style="font-size:11px;color:var(--mute);margin-top:6px">${esc(t('soHist'))}</div></div>`;
  /* aperturas y sesiones */
  const td = o[today] || { a: {}, o: {} }, opn = Object.values(td.o || {}).reduce((a, b) => a + b, 0), apps = Object.entries(td.a || {}).sort((a, b) => b[1] - a[1]);
  h += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:10px"><b>${esc(t('soOpens'))}</b>`;
  if (opn) { h += `<div style="font-size:14px;margin:6px 0">${esc(t('soOpensN')(opn))}</div>` + apps.map(([n, s]) => { const c = (td.o || {})[n] || 0; return `<div style="display:flex;justify-content:space-between;font-size:14px;margin-top:4px"><span>${esc(n)}</span><span style="color:var(--mute)">${c} × · ${c ? esc(fmtS(s / c)) : ''} ${esc(t('soAvgSess'))}</span></div>`; }).join(''); if (opn >= 25 && tk / opn < 150) h += `<div style="font-size:13px;color:#c77d12;margin-top:6px">${esc(t('soCompulsive'))}</div>`; }
  else h += `<p style="color:var(--mute);margin:6px 0 0">${esc(t('soNone'))}</p>`; h += `</div>`;
  /* por app y categoría (7 días) */
  const byApp = {}, byCat = { R: 0, V: 0, M: 0 }; lastKeys(7).forEach(k => o[k] && Object.entries(o[k].a || {}).forEach(([n, s]) => { byApp[n] = (byApp[n] || 0) + s; byCat[nameCat(n)] += s; }));
  const ap = Object.entries(byApp).sort((a, b) => b[1] - a[1]), amx = ap.length ? ap[0][1] : 1;
  if (ap.length) h += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:10px"><b>${esc(t('soByApp'))}</b>${ap.map(([n, s]) => `<div style="margin-top:6px;font-size:14px;display:flex;justify-content:space-between"><span>${esc(n)}</span><span style="color:var(--mute)">${esc(fmtS(s))}</span></div><div style="height:5px;border-radius:4px;background:var(--bar);overflow:hidden"><div style="height:100%;width:${s / amx * 100}%;background:#b9a0ec"></div></div>`).join('')}<div style="margin-top:10px;font-size:13px;color:var(--mute)"><b style="color:inherit">${esc(t('soCat'))}:</b> ${['R', 'V', 'M'].filter(c => byCat[c]).map(c => `${esc(t('cat' + c))} ${esc(fmtS(byCat[c]))}`).join(' · ')}</div></div>`;
  /* IA + ajustes */
  h += `<button data-so="ai" style="width:100%;margin-top:12px;padding:13px;border-radius:12px;background:#2c6bed;color:#fff;font-weight:600">${esc(t('soAI'))}</button>`;
  h += `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:12px"><label style="margin:0">${esc(t('soLimit'))}</label><input type="number" data-so="limit" min="0" max="600" step="5" value="${S.limit || 0}" style="width:100%;font-size:17px;padding:10px;border:1px solid var(--rule);border-radius:10px;background:transparent;color:inherit">
    <div style="display:flex;justify-content:space-between;align-items:center;margin-top:12px"><span>${esc(t('soAlerts'))}</span><select data-so="alerts" style="font-size:15px;padding:6px;border-radius:8px"><option value="1" ${S.alerts ? 'selected' : ''}>${esc(t('yes'))}</option><option value="0" ${!S.alerts ? 'selected' : ''}>${esc(t('no'))}</option></select></div>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px"><span>${esc(t('soLong'))}</span><select data-so="long" style="font-size:15px;padding:6px;border-radius:8px">${[0, 10, 15, 20, 30, 45].map(v => `<option value="${v}" ${S.long === v ? 'selected' : ''}>${v ? t('soMinTxt')(v) : esc(t('soOffTxt'))}</option>`).join('')}</select></div>
    <label style="margin-top:12px">${esc(t('soApps'))}</label><div style="display:flex;flex-wrap:wrap;gap:6px">${SOC.map(x => `<button data-so="app" data-id="${x.id}" style="padding:7px 11px;border-radius:99px;border:1px solid var(--rule);${S.apps.includes(x.id) ? 'background:#7a3bdb;color:#fff' : ''}">${esc(x.n)}</button>`).join('')}</div>
    <p style="font-size:12px;color:var(--mute);margin-top:10px">${esc(t('soWidget'))}</p></div></div>`;
  body.innerHTML = h;
}
async function socialAI() {
  const S = SO(), o = shGet(), ks = lastKeys(14).filter(k => o[k]); if (ks.length < 2) { toast(t('soNoData'), 3000); return; }
  const m = modal9(`<h3>🧠 ${esc(t('soAIT'))}</h3><p>${esc(t('plWait'))}</p>`);
  try {
    const hours = Array(24).fill(0); ks.forEach(k => o[k].h.forEach((v, i) => { hours[i] += v; })); const apps = {}, opens = {}; lastKeys(7).forEach(k => o[k] && Object.entries(o[k].a || {}).forEach(([n, s]) => { apps[n] = (apps[n] || 0) + Math.round(s / 60); })); const td = o[todayStr()]; if (td) Object.entries(td.o || {}).forEach(([n, c]) => { opens[n] = c; });
    const payload = { limite: S.limit || 0, dias: ks.map(k => { const c = CI()[k] || {}; return { f: k, m: Math.round(dayTot(o[k]) / 60), ru: c.ru || 0, ef: c.ef || 0, pe: c.pe || 0, ag: c.ag || 0 }; }), horas: hours.map(v => Math.round(v / ks.length / 60 * 10) / 10), apps7: apps, aperturas_hoy: opens };
    const r = await cierreCall({ soc: JSON.stringify(payload) });
    m.innerHTML = `<div class="mcard"><h3>🧠 ${esc(t('soAIT'))}</h3><p style="line-height:1.45">${esc(r.analisis || '')}</p>${r.patron ? `<p style="line-height:1.45"><b>⏰</b> ${esc(r.patron)}</p>` : ''}<ul style="padding-left:20px;line-height:1.45">${(r.recomendaciones || []).map(x => `<li>${esc(String(x))}</li>`).join('')}</ul>${r.meta ? `<p style="background:var(--bar);padding:10px;border-radius:10px"><b>🎯</b> ${esc(r.meta)}</p>` : ''}<div class="two"><button data-p9="x">${esc(t('plClose'))}</button></div></div>`;
    m.onclick = e => { if (e.target === m || e.target.closest('[data-p9="x"]')) m.hidden = true; };
  } catch (er) { m.innerHTML = `<div class="mcard"><h3>🧠 ${esc(t('soAIT'))}</h3><p style="color:#e5484d">✗ ${esc(String(er.message || er))}</p><div class="two"><button data-p9="x">${esc(t('plClose'))}</button></div></div>`; m.onclick = e => { if (e.target === m || e.target.closest('[data-p9="x"]')) m.hidden = true; }; }
}
const socialOpen = () => openPage('📱 ' + t('soT'), renderSocial);
$('#pg').addEventListener('click', async e => {
  const b = e.target.closest('[data-so]'); if (!b || !pgStack || !pgStack.title.includes(t('soT'))) return; const a = b.dataset.so, S = SO();
  if (a === 'perm') { const WB = wb9(); try { await WB.socialOpenSettings(); } catch (er) { toast(String(er && er.message || er), 4000); } return; }
  if (a === 'heat') { S.heat = +b.dataset.n; flush(); rerenderPage(); return; }
  if (a === 'usegoal') { S.limit = +b.dataset.m; flush(); await socialPush(); rerenderPage(); toast('✓', 1200); return; }
  if (a === 'ai') { socialAI(); return; }
  if (a === 'app') { const id = b.dataset.id, on = !S.apps.includes(id); S.apps = on ? [...S.apps, id] : S.apps.filter(x => x !== id); b.style.background = on ? '#7a3bdb' : ''; b.style.color = on ? '#fff' : ''; flush(); socialPush(); }
});
$('#pg').addEventListener('change', async e => {
  const b = e.target.closest('[data-so]'); if (!b || !pgStack || !pgStack.title.includes(t('soT'))) return; const a = b.dataset.so, S = SO();
  if (a === 'limit') S.limit = Math.max(0, Math.min(600, Math.round(+b.value || 0))); else if (a === 'goal') S.goal = +b.value; else if (a === 'alerts') S.alerts = b.value === '1'; else if (a === 'long') S.long = +b.value; else return;
  flush(); await socialPush(); rerenderPage();
});
{
  const _rs10 = renderSettings;
  renderSettings = function () {
    _rs10(); if (typeof setView !== 'undefined' && setView !== 'main') return; const g = document.querySelector('#setBody .grp'); if (!g) return;
    g.insertAdjacentHTML('beforeend', `<button class="item" id="p9soc">📱 ${esc(t('soT'))}<span class="v" id="p9socv"></span></button>`);
    socialSync(2).then(st => { const el = $('#p9socv'); if (el && st && st.native) el.textContent = st.access ? fmtS(dayTot(shGet()[todayStr()])) : '⚠'; });
  };
  $('#setBody').addEventListener('click', e => { if (e.target.closest('#p9soc')) { $('#setBack').click(); socialOpen(); } });
}
setTimeout(() => { socialPush().then(() => socialSync(14, true)).then(() => socialToSheet()); }, 2500);
document.addEventListener('visibilitychange', () => { if (!document.hidden) socialSync(14).then(() => socialToSheet()); });
Object.assign(window, { socialOpen, socialMin, socialSync, socialLineHTML, socialAiLine, socialPeak, socialToSheet });
