'use strict';
/* ===== Fase 13: "Lo que hice realmente" — plan vs. uso real del teléfono + registro manual ===== */
const CATS = { call: ['📞', 'Llamadas', 'Calls', '#2f9e44'], msg: ['💬', 'Mensajería', 'Messaging', '#2c6bed'], soc: ['📱', 'Redes', 'Social', '#d33a3a'], vid: ['▶️', 'Video/Música', 'Video/Music', '#e8590c'], web: ['🌐', 'Navegador', 'Browser', '#7a3bdb'], work: ['💼', 'Trabajo', 'Work', '#0c8599'], me: ['📓', 'Cuaderno', 'Notebook', '#868e96'], oth: ['🧩', 'Otras', 'Other', '#adb5bd'] };
const catName = c => T11(CATS[c][1], CATS[c][2]);
function classify(pkg, name) {
  const P = String(pkg || '').toLowerCase(); if (P === 'app.cuaderno.planner') return 'me';
  if (/dialer|incallui|telecom|\.phone$/.test(P)) return 'call';
  const s = typeof SOC !== 'undefined' && SOC.find(x => x.p.includes(pkg)); if (s) return { R: 'soc', V: 'vid', M: 'msg' }[s.c] || 'soc';
  if (/whatsapp|telegram|messenger|mms|messaging|signal|viber/.test(P)) return 'msg';
  if (/youtube|netflix|primevideo|disney|hbo|twitch|spotify|music|tiktok/.test(P)) return 'vid';
  if (/chrome|firefox|browser|opera|edge|brave/.test(P)) return 'web';
  if (/gm$|gmail|outlook|docs|sheets|slides|drive|calendar|notion|zoom|meet|teams|slack|office|excel|word|trello|asana|crm|dropi|shopify|adsmanager|pages\.app|business/.test(P)) return 'work';
  return 'oth';
}
/* ---------- línea de tiempo del teléfono (se guarda aparte, por dispositivo) ---------- */
const RK = 'cuaderno.real'; let rCache = null;
const RT0 = () => rCache || (rCache = (() => { try { return JSON.parse(localStorage.getItem(RK)) || {}; } catch (e) { return {}; } })());
const rSave = () => { const o = RT0(), ks = Object.keys(o).sort(); ks.slice(0, Math.max(0, ks.length - 60)).forEach(k => delete o[k]); try { localStorage.setItem(RK, JSON.stringify(o)); } catch (e) { } };
let rLast = 0;
async function realSync(days = 7, force) {
  const WB = wb9(); if (!WB || !WB.realTimeline) return { native: false }; if (!force && Date.now() - rLast < 60000) return { native: true, access: true, cached: true };
  try { const r = await WB.realTimeline({ days }); if (!r.access) { rLast = 0; return { native: true, access: false }; } rLast = Date.now(); const d = JSON.parse(r.data || '{}'), o = RT0(); Object.keys(d).forEach(k => { o[k] = d[k]; }); rSave(); return { native: true, access: true }; }
  catch (e) { return { native: true, access: false }; }
}
const sess = k => (RT0()[k] || []).map(([s, e, n, p]) => ({ s, e, n, p, c: classify(p, n) }));
const ovl = (a, b, c, d) => Math.max(0, Math.min(b, d) - Math.max(a, c));
const hm12 = m => { m = Math.round(m); const h = Math.floor(m / 60) % 24; return `${h % 12 || 12}:${pad(m % 60)} ${h < 12 ? 'a. m.' : 'p. m.'}`; };
const fm = m => m < 60 ? Math.round(m) + ' min' : `${Math.floor(m / 60)} h ${pad(Math.round(m % 60))} min`;

/* ---------- registro manual: "¿qué estás haciendo?" ---------- */
const RL = () => ((db.real ||= { log: {} }).log ||= {});
const ACTS = [['💼', 'Trabajando', 'Working'], ['📞', 'Llamando', 'Calling'], ['🤝', 'Reunión', 'Meeting'], ['🧠', 'Planeando/pensando', 'Planning/thinking'], ['😴', 'Descansando', 'Resting'], ['🍽', 'Comiendo', 'Eating'], ['🚗', 'Traslado', 'Commuting'], ['👨‍👩‍👧', 'Familia', 'Family'], ['🏃', 'Ejercicio', 'Exercise'], ['📱', 'Redes/celular', 'Phone/social'], ['🧹', 'Tareas del hogar', 'Chores'], ['✍️', 'Otro…', 'Other…']];
function logAct(day, label, agoMin) { const L = (RL()[day] ||= []), tm = nowMin() - (agoMin || 0); L.push({ tm: fromMin(Math.max(0, tm)), a: label }); L.sort((a, b) => a.tm.localeCompare(b.tm)); const ks = Object.keys(RL()).sort(); ks.slice(0, Math.max(0, ks.length - 120)).forEach(k => delete RL()[k]); flush(); }
function logSegs(day) { const L = (RL()[day] || []).slice().sort((a, b) => a.tm.localeCompare(b.tm)), n = day === todayStr() ? nowMin() : 1440; return L.map((x, i) => { const s = toMin(x.tm), e = i < L.length - 1 ? toMin(L[i + 1].tm) : Math.min(s + 120, n); return { s, e: Math.max(e, s + 1), a: x.a }; }); }

/* ---------- plan del día ---------- */
function planned(day) {
  return allItems(day).filter(b => b.tm && (b.t === 'todo' || b.t === 'event') && b.rt !== 'wake' && b.rt !== 'bed').map(b => { const s = toMin(b.tm), d = Math.max(5, Math.min(240, (b.pl && b.du) ? b.du : (b.t === 'event' && !b.rt ? 30 : estMin(b)))); return { b, s, e: Math.min(1440, s + d), d, name: b.x.replace(/\s·\s\d+(?:[.,]\d+)?\s*(?:min|h).*$/i, '').slice(0, 50), done: !!b.d }; }).sort((a, b) => a.s - b.s);
}
function dayReal(day) {
  const S = sess(day), now = day === todayStr() ? nowMin() : 1440, P = planned(day), miss = P.filter(p => !p.done && p.s < now - 5), L = logSegs(day);
  const byCat = {}, byApp = {}; S.forEach(x => { const m = x.e - x.s; byCat[x.c] = (byCat[x.c] || 0) + m; byApp[x.n] = (byApp[x.n] || 0) + m; });
  const U = []; miss.forEach(p => { const e = Math.min(p.e, now); const l = U[U.length - 1]; if (l && p.s <= l[1]) l[1] = Math.max(l[1], e); else U.push([p.s, e]); });
  const leak = {}; let leakMin = 0, phoneIn = 0, win = 0; U.forEach(([a, z]) => { win += z - a; S.forEach(x => { const o = ovl(a, z, x.s, x.e); if (o > 0 && x.c !== 'me') { leak[x.n] = (leak[x.n] || 0) + o; phoneIn += o; } }); });
  const plannedMin = P.reduce((s, p) => s + p.d, 0), doneMin = P.filter(p => p.done).reduce((s, p) => s + p.d, 0);
  return { S, P, miss, L, byCat, byApp, leak, win, phoneIn, plannedMin, doneMin, total: Object.values(byCat).reduce((a, b) => a + b, 0), now };
}
/* qué pasó dentro de una ventana (celular + lo que registraste) */
function inWindow(R, a, z) {
  const apps = {}; let ph = 0; R.S.forEach(x => { const o = ovl(a, z, x.s, x.e); if (o > 0) { apps[x.n] = (apps[x.n] || 0) + o; ph += o; } });
  const logs = {}; R.L.forEach(x => { const o = ovl(a, z, x.s, x.e); if (o > 0) logs[x.a] = (logs[x.a] || 0) + o; });
  return { apps: Object.entries(apps).sort((p, q) => q[1] - p[1]), ph, logs: Object.entries(logs).sort((p, q) => q[1] - p[1]) };
}

/* ---------- pantalla ---------- */
let rDay = '', rMode = 'day';
function realOpen() { rDay = todayStr(); rMode = 'day'; openPage('🔍 ' + T11('Lo que hice realmente', 'What I really did'), renderReal); }
async function renderReal(body) {
  if (!body.dataset.rl) body.innerHTML = `<p style="padding:8px;color:var(--mute)">${esc(T11('Leyendo tu uso del teléfono…', 'Reading your phone usage…'))}</p>`;
  const st = await realSync(7); body.dataset.rl = '1'; const WB = wb9();
  const logCard = rDay === todayStr() ? card11(`<b>🕒 ${esc(T11('¿Qué estás haciendo ahora?', 'What are you doing now?'))}</b><div style="display:flex;flex-wrap:wrap;gap:6px;margin-top:8px">${ACTS.map(([i, es, en], x) => `<button data-r13="act" data-i="${x}" style="padding:8px 11px;border-radius:99px;border:1px solid var(--rule)">${i} ${esc(T11(es, en))}</button>`).join('')}</div><div style="margin-top:8px;font-size:13px;color:var(--mute)">${esc(T11('Empecé hace', 'Started'))} <select id="r13ago" style="font-size:14px;padding:4px;border-radius:8px">${[0, 10, 20, 30, 45, 60, 90, 120].map(v => `<option value="${v}">${v ? v + ' min' : esc(T11('ahora', 'now'))}</option>`).join('')}</select></div>`) : '';
  const noAccess = WB && !st.access ? card11(`<p style="margin:0 0 8px;line-height:1.4">${esc(T11('Para ver qué apps usaste mientras tu plan no avanzaba, Android necesita el permiso "Acceso a datos de uso".', 'To see which apps you used, Android needs "Usage access".'))}</p><button data-r13="perm" style="width:100%;padding:12px;border-radius:12px;background:#7a3bdb;color:#fff;font-weight:600">${esc(T11('Dar permiso', 'Grant permission'))}</button>`) : (!WB ? card11(`<p style="margin:0;font-size:13px;color:var(--mute)">${esc(T11('En la versión web solo tienes el registro manual; el uso del teléfono es de la app de Android.', 'Web version: manual log only.'))}</p>`) : '');
  let h = `<div style="padding:4px 2px 30px"><div style="display:flex;gap:6px;align-items:center;justify-content:space-between"><button data-r13="prev" style="padding:8px 14px;border-radius:10px;background:var(--bar)">‹</button><b>${esc(rMode === 'week' ? T11('Esta semana', 'This week') : dayName(rDay, { weekday: 'long', day: 'numeric', month: 'short' }))}</b><button data-r13="next" style="padding:8px 14px;border-radius:10px;background:var(--bar)" ${rDay >= todayStr() ? 'disabled' : ''}>›</button></div>
    <div style="display:flex;gap:6px;margin:8px 0">${[['day', 'Día', 'Day'], ['week', 'Semana', 'Week']].map(([k, es, en]) => `<button data-r13="mode" data-m="${k}" style="padding:7px 14px;border-radius:99px;border:1px solid var(--rule);${rMode === k ? 'background:#7a3bdb;color:#fff' : ''}">${esc(T11(es, en))}</button>`).join('')}</div>${noAccess}`;
  h += rMode === 'week' ? weekHTML() : dayHTML(rDay) + logCard;
  body.innerHTML = h + '</div>';
}
function legend(by) { const tot = Object.values(by).reduce((a, b) => a + b, 0) || 1; return `<div style="display:flex;height:12px;border-radius:6px;overflow:hidden;background:var(--bar);margin-top:8px">${Object.keys(CATS).filter(c => by[c]).map(c => `<div style="width:${by[c] / tot * 100}%;background:${CATS[c][3]}"></div>`).join('')}</div><div style="display:flex;flex-wrap:wrap;gap:4px 12px;margin-top:6px;font-size:12px;color:var(--mute)">${Object.keys(CATS).filter(c => by[c]).sort((a, b) => by[b] - by[a]).map(c => `<span><i style="display:inline-block;width:9px;height:9px;border-radius:50%;background:${CATS[c][3]}"></i> ${CATS[c][0]} ${esc(catName(c))} ${esc(fm(by[c]))}</span>`).join('')}</div>`; }
function dayHTML(day) {
  const R = dayReal(day); let h = '';
  const pct = R.plannedMin ? Math.round(R.doneMin / R.plannedMin * 100) : null;
  h += card11(`<div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:8px;text-align:center"><div><div style="font-size:11px;color:var(--mute)">📅 ${esc(T11('Planeado', 'Planned'))}</div><div style="font-size:20px;font-weight:700">${esc(fm(R.plannedMin))}</div></div><div><div style="font-size:11px;color:var(--mute)">✅ ${esc(T11('Cumplido', 'Done'))}</div><div style="font-size:20px;font-weight:700;color:#2f9e44">${pct == null ? '—' : pct + '%'}</div></div><div><div style="font-size:11px;color:var(--mute)">📱 ${esc(T11('Celular', 'Phone'))}</div><div style="font-size:20px;font-weight:700">${R.S.length ? esc(fm(R.total)) : '—'}</div></div></div>${R.S.length ? legend(R.byCat) : ''}`);
  /* lo planeado que no se hizo */
  if (R.miss.length) {
    h += card11(`<b>🔎 ${esc(T11('Planeaste y no se hizo: ¿qué pasó?', 'Planned but not done: what happened?'))}</b>` + R.miss.map(p => {
      const w = inWindow(R, p.s, Math.min(p.e, R.now)), len = Math.min(p.e, R.now) - p.s, free = Math.max(0, len - w.ph);
      return `<div style="border-top:1px solid var(--rule);margin-top:10px;padding-top:8px"><div style="font-weight:600">${esc(p.name)} <small style="color:var(--mute);font-weight:400">${esc(hm12(p.s))} – ${esc(hm12(p.e))}</small></div>
        <div style="font-size:13px;line-height:1.5;margin-top:3px">${w.ph ? '📱 ' + w.apps.slice(0, 4).map(([n, m]) => `${esc(n)} <b>${esc(fm(m))}</b>`).join(' · ') : (Object.keys(RT0()).length ? '📵 ' + esc(T11('No usaste el celular en ese rato', 'No phone use then')) : '')}${w.ph && free >= 5 ? `<br>📵 ${esc(T11('Sin celular', 'No phone'))}: ${esc(fm(free))}` : ''}${w.logs.length ? `<br>🕒 ${esc(T11('Registraste', 'You logged'))}: ${w.logs.map(([a, m]) => `${esc(a)} (${esc(fm(m))})`).join(', ')}` : (free >= 10 ? `<br><span style="color:#c77d12">❓ ${esc(T11('Sin registro de lo que hiciste', 'No log of what you did'))}</span>` : '')}</div></div>`;
    }).join('') + (R.phoneIn ? `<div style="margin-top:10px;padding:8px;border-radius:10px;background:var(--bar);font-size:13px">${esc(T11(`En total, en lo que no se hizo usaste el celular ${fm(R.phoneIn)} de ${fm(R.win)}.`, `Phone use during missed blocks: ${fm(R.phoneIn)} of ${fm(R.win)}.`))}</div>` : ''));
  } else if (R.P.length) h += card11(`<b>🎉 ${esc(T11('No hay bloques planeados sin hacer hasta ahora', 'No missed planned blocks so far'))}</b>`);
  /* línea de tiempo por hora */
  const hrs = []; for (let x = 5; x < 24; x++) { const ph = {}; R.S.forEach(s => { const o = ovl(x * 60, x * 60 + 60, s.s, s.e); if (o > 0) ph[s.c] = (ph[s.c] || 0) + o; }); const pl = R.P.filter(p => p.s >= x * 60 && p.s < x * 60 + 60), lg = R.L.filter(l => l.s < x * 60 + 60 && l.e > x * 60); if (Object.keys(ph).length || pl.length || lg.length) hrs.push({ x, ph, pl, lg }); }
  if (hrs.length) h += card11(`<b>🕐 ${esc(T11('Hora por hora', 'Hour by hour'))}</b>` + hrs.map(r => { const tot = Object.values(r.ph).reduce((a, b) => a + b, 0);
    return `<div style="display:flex;gap:8px;align-items:center;margin-top:8px;font-size:12px"><span style="width:44px;color:var(--mute)">${esc(hm12(r.x * 60).replace(':00', ''))}</span><div style="flex:1;min-width:0"><div style="display:flex;height:9px;border-radius:5px;overflow:hidden;background:var(--bar)">${Object.keys(r.ph).map(c => `<div style="width:${r.ph[c] / 60 * 100}%;background:${CATS[c][3]}"></div>`).join('')}</div>${r.pl.length ? `<div style="margin-top:3px">${r.pl.map(p => `<span style="color:${p.done ? '#2f9e44' : (p.s < R.now - 5 ? '#d33a3a' : 'var(--mute)')}">${p.done ? '✓' : (p.s < R.now - 5 ? '✗' : '·')} ${esc(p.name.slice(0, 22))}</span>`).join(' &nbsp; ')}</div>` : ''}${r.lg.length ? `<div style="color:var(--mute)">🕒 ${r.lg.map(l => esc(l.a)).join(', ')}</div>` : ''}</div><span style="width:42px;text-align:right;color:var(--mute)">${tot ? Math.round(tot) + 'm' : ''}</span></div>`; }).join(''));
  if (!R.S.length && !R.L.length) h += card11(`<p style="margin:0;font-size:13px;color:var(--mute);line-height:1.45">${esc(T11('Aún no hay datos de este día. Registra lo que haces con los botones de abajo; con el permiso de uso, la app también ve qué apps usaste.', 'No data yet. Log what you do below.'))}</p>`);
  const L = (RL()[day] || []);
  if (L.length) h += card11(`<b>📝 ${esc(T11('Tu registro', 'Your log'))}</b>${logSegs(day).map(x => `<div style="display:flex;justify-content:space-between;font-size:14px;margin-top:5px"><span>${esc(hm12(x.s))} · ${esc(x.a)}</span><span style="color:var(--mute)">${esc(fm(x.e - x.s))}</span></div>`).join('')}<button data-r13="undo" style="margin-top:8px;padding:7px 12px;border-radius:10px;background:var(--bar);font-size:13px">↩ ${esc(T11('Quitar el último', 'Remove last'))}</button>`);
  return h;
}
function weekHTML() {
  const ws = weekDays(todayStr()).filter(k => k <= todayStr()); let plan = 0, done = 0, ph = 0, win = 0, phin = 0; const leak = {}, cat = {}, rows = [];
  ws.forEach(k => { const R = dayReal(k); plan += R.plannedMin; done += R.doneMin; ph += R.total; win += R.win; phin += R.phoneIn; Object.entries(R.leak).forEach(([n, m]) => { leak[n] = (leak[n] || 0) + m; }); Object.entries(R.byCat).forEach(([c, m]) => { cat[c] = (cat[c] || 0) + m; }); rows.push({ k, R }); });
  const lk = Object.entries(leak).sort((a, b) => b[1] - a[1]).slice(0, 6), mx = lk.length ? lk[0][1] : 1;
  let h = card11(`<div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:8px;text-align:center"><div><div style="font-size:11px;color:var(--mute)">📅 ${esc(T11('Planeado', 'Planned'))}</div><div style="font-size:19px;font-weight:700">${esc(fm(plan))}</div></div><div><div style="font-size:11px;color:var(--mute)">✅ ${esc(T11('Cumplido', 'Done'))}</div><div style="font-size:19px;font-weight:700;color:#2f9e44">${plan ? Math.round(done / plan * 100) + '%' : '—'}</div></div><div><div style="font-size:11px;color:var(--mute)">📱 ${esc(T11('Celular', 'Phone'))}</div><div style="font-size:19px;font-weight:700">${ph ? esc(fm(ph)) : '—'}</div></div></div>${ph ? legend(cat) : ''}`);
  h += card11(`<b>🕳 ${esc(T11('A dónde se fue el tiempo de lo no cumplido', 'Where missed-plan time went'))}</b>${lk.length ? lk.map(([n, m]) => `<div style="margin-top:8px;font-size:14px;display:flex;justify-content:space-between"><span>${esc(n)}</span><b>${esc(fm(m))}</b></div><div style="height:5px;border-radius:4px;background:var(--bar)"><div style="height:100%;width:${m / mx * 100}%;background:#d33a3a;border-radius:4px"></div></div>`).join('') + `<p style="font-size:13px;color:var(--mute);margin:10px 0 0">${esc(T11(`De ${fm(win)} de bloques planeados que no se hicieron, usaste el celular ${fm(phin)}.`, `Of ${fm(win)} missed, ${fm(phin)} on the phone.`))}</p>` : `<p style="margin:6px 0 0;color:var(--mute);font-size:13px">${esc(T11('Sin datos todavía (necesitas el permiso de uso y al menos un bloque planeado sin hacer).', 'No data yet.'))}</p>`}`);
  h += card11(`<b>📅 ${esc(T11('Por día', 'By day'))}</b>${rows.map(({ k, R }) => `<div style="display:flex;justify-content:space-between;font-size:13px;margin-top:6px"><span>${esc(dayName(k, { weekday: 'short', day: 'numeric' }))}</span><span style="color:var(--mute)">${R.plannedMin ? Math.round(R.doneMin / R.plannedMin * 100) + '% ' : ''}${R.total ? '· 📱 ' + esc(fm(R.total)) : ''}</span></div>`).join('')}`);
  return h;
}
$('#pgBody').addEventListener('click', async e => {
  const b = e.target.closest('[data-r13]'); if (!b || !pgStack || !pgStack.title.includes('🔍')) return; const a = b.dataset.r13;
  if (a === 'prev') { rDay = ymd(addDays(parse(rDay), -1)); rerenderPage(); } else if (a === 'next' && rDay < todayStr()) { rDay = ymd(addDays(parse(rDay), 1)); rerenderPage(); }
  else if (a === 'mode') { rMode = b.dataset.m; rerenderPage(); }
  else if (a === 'perm') { const WB = wb9(); try { await WB.socialOpenSettings(); } catch (er) { } }
  else if (a === 'undo') { (RL()[rDay] || []).pop(); flush(); rerenderPage(); }
  else if (a === 'act') {
    const it = ACTS[+b.dataset.i]; let label = T11(it[1], it[2]); if (it[1].includes('Otro')) { label = (prompt(T11('¿Qué estás haciendo?', 'What are you doing?')) || '').trim(); if (!label) return; }
    logAct(todayStr(), label, +$('#r13ago').value || 0); toast('🕒 ' + label, 1500); rerenderPage();
  }
});
document.addEventListener('visibilitychange', () => { if (!document.hidden) realSync(7); }); setTimeout(() => realSync(7, true), 6000);

/* ---------- resumen en "Ahora" y en el análisis con IA ---------- */
{
  const _rn = renderNow;
  renderNow = function (body) {
    _rn(body); const R = dayReal(todayStr()); if (!R.miss.length) return; const last = R.miss[R.miss.length - 1];
    body.firstElementChild.insertAdjacentHTML('beforeend', card11(`<div style="font-size:14px;line-height:1.4">🔎 ${esc(T11(`Hoy tienes ${R.miss.length} bloque(s) planeado(s) sin hacer. El último: “${last.name}”.`, `${R.miss.length} planned block(s) not done today.`))}</div><button data-r13go="1" style="margin-top:8px;padding:10px 14px;border-radius:10px;background:var(--bar);font-weight:600">${esc(T11('¿Qué pasó? Ver lo que hice', 'What happened? See it'))}</button>`));
  };
  $('#pgBody').addEventListener('click', e => { if (e.target.closest('[data-r13go]') && pgStack && pgStack.title.includes('⚡')) { closePage(); realOpen(); } });
  const _ai = aiCtx;
  aiCtx = function (key) {
    let s = _ai(key); try { const R = dayReal(key); if (R.plannedMin) { s += `\nPlan vs realidad: planeado ${Math.round(R.plannedMin)} min, cumplido ${Math.round(R.doneMin)} min.`; if (R.phoneIn) s += ` En los bloques no cumplidos usó el celular ${Math.round(R.phoneIn)} min: ${Object.entries(R.leak).sort((a, b) => b[1] - a[1]).slice(0, 4).map(([n, m]) => n + ' ' + Math.round(m) + ' min').join(', ')}.`; const lg = (RL()[key] || []); if (lg.length) s += ` Registró: ${lg.map(x => x.tm + ' ' + x.a).join('; ')}.`; } } catch (e) { } return s;
  };
}
TOOLS.unshift(['real', '🔍', ['Lo que hice realmente', 'What I really did'], realOpen]);
window.realOpen = realOpen;
