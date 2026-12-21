'use strict';
/* ===== Fase 12: historial de análisis (semanales → mensuales, trimestrales, semestrales, anuales) ===== */
const AI = () => { const a = (db.ai ||= {}); ['sem', 'mes', 'tri', 'hal', 'ano', 'dia', 'red'].forEach(k => { a[k] ||= {}; }); return a; };
const TN = { sem: ['Semanal', 'Weekly'], mes: ['Mensual', 'Monthly'], tri: ['Trimestral', 'Quarterly'], hal: ['Semestral', 'Half-year'], ano: ['Anual', 'Yearly'] };
const FUENTES = { mes: ['sem'], tri: ['mes', 'sem'], hal: ['tri', 'mes', 'sem'], ano: ['hal', 'tri', 'mes', 'sem'] };
const wkKey = k => ymd(weekStartOf(k));

/* guarda en el teléfono y manda a la pestaña "Análisis" de tu hoja */
function saveAna(t, p, desde, hasta, j) {
  if (!j) return; const e = { a: j.analisis || '', r: j.recomendaciones || [], m: j.meta || j.meta_manana || '', lg: j.logros || [], pt: j.patrones || (j.patron ? [j.patron] : []), d: desde, h: hasta, ts: Date.now(), sent: 0, n: j.n || 0 };
  if (!e.a) return; AI()[t][p] = e; flush(); pushAna();
}
let pushBusy = false;
async function pushAna() {
  if (pushBusy || !CS().url) return; pushBusy = true;
  try { for (const t of Object.keys(AI())) for (const [p, e] of Object.entries(AI()[t])) { if (e.sent) continue; await cierreCall({ sv: JSON.stringify({ t, p, d: e.d, h: e.h, a: e.a, r: e.r, m: e.m }) }); e.sent = 1; flush(); } } catch (er) { } finally { pushBusy = false; }
}
/* intercepta los análisis que ya existen (día, semana, redes) para guardarlos */
{
  const _cc = cierreCall;
  cierreCall = async function (extra) {
    const j = await _cc(extra);
    try {
      if (extra && extra.analyze === 'week') { const w = wkKey(extra.date); saveAna('sem', w, w, ymd(addDays(parse(w), 6)), j); }
      else if (extra && extra.analyze === 'day') saveAna('dia', extra.date, extra.date, extra.date, j);
      else if (extra && extra.soc) saveAna('red', todayStr(), todayStr(), todayStr(), { analisis: j.analisis, recomendaciones: j.recomendaciones, meta: j.meta, patron: j.patron });
    } catch (e) { }
    return j;
  };
}

/* ---------- análisis semanal automático de la semana que acaba de terminar ---------- */
async function autoWeekly() {
  if (!CS().url || db.settings.autoWeek === false) return; const ws = weekStartOf(todayStr());
  for (let i = 1; i <= 4; i++) {
    const st = ymd(addDays(ws, -7 * i)), days = Array.from({ length: 7 }, (_, x) => ymd(addDays(parse(st), x))); if (AI().sem[st]) continue;
    if (days.filter(k => CI()[k]).length < 3) continue; const last = days[6];
    try { await cierreCall({ analyze: 'week', date: last, label: dayLabel(last), ctx: aiCtx(last) }); } catch (e) { } return;
  }
}
setTimeout(autoWeekly, 15000); document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(autoWeekly, 6000); });
setTimeout(pushAna, 20000);

/* ---------- periodos y cifras ---------- */
const mName = (y, m) => cap(new Intl.DateTimeFormat(loc(), { month: 'long', year: 'numeric' }).format(new Date(y, m, 1)));
function periodOptions(t) {
  const n = new Date(), y = n.getFullYear(), m = n.getMonth(), out = [], lastDay = (yy, mm) => ymd(new Date(yy, mm + 1, 0)), first = (yy, mm) => ymd(new Date(yy, mm, 1)), cap2 = h => (h > todayStr() ? todayStr() : h);
  if (t === 'mes') for (let i = 0; i < 12; i++) { const d = new Date(y, m - i, 1), yy = d.getFullYear(), mm = d.getMonth(); out.push({ p: `${yy}-${String(mm + 1).padStart(2, '0')}`, l: mName(yy, mm) + (i === 0 ? ' (en curso)' : ''), d: first(yy, mm), h: cap2(lastDay(yy, mm)) }); }
  if (t === 'tri') for (let i = 0; i < 8; i++) { const q = Math.floor(m / 3) - i, yy = y + Math.floor(q / 4), qq = ((q % 4) + 4) % 4; out.push({ p: `${yy}-T${qq + 1}`, l: `T${qq + 1} ${yy} (${mName(yy, qq * 3).split(' ')[0].slice(0, 3)}–${mName(yy, qq * 3 + 2).split(' ')[0].slice(0, 3)})` + (i === 0 ? ' (en curso)' : ''), d: first(yy, qq * 3), h: cap2(lastDay(yy, qq * 3 + 2)) }); }
  if (t === 'hal') for (let i = 0; i < 4; i++) { const s = Math.floor(m / 6) - i, yy = y + Math.floor(s / 2), ss = ((s % 2) + 2) % 2; out.push({ p: `${yy}-S${ss + 1}`, l: `${ss ? 'Jul–Dic' : 'Ene–Jun'} ${yy}` + (i === 0 ? ' (en curso)' : ''), d: first(yy, ss * 6), h: cap2(lastDay(yy, ss * 6 + 5)) }); }
  if (t === 'ano') for (let i = 0; i < 3; i++) out.push({ p: String(y - i), l: String(y - i) + (i === 0 ? ' (en curso)' : ''), d: `${y - i}-01-01`, h: cap2(`${y - i}-12-31`) });
  return out;
}
function statsRange(desde, hasta) {
  const ks = Object.keys(CI()).filter(k => k >= desde && k <= hasta).sort(), S = { dias_con_cierre: ks.length, ll: 0, pl: 0, sg: 0, pr: 0 }, avg = { ef: [], pe: [], ag: [], ru: [], rs: [] }, wk = {};
  ks.forEach(k => { const c = CI()[k], w = wkKey(k), o = (wk[w] ||= { f: w, n: 0, ll: 0, pl: 0, sg: 0, pr: 0, ef: [], pe: [], ag: [], ru: [] }); o.n++;
    ['ll', 'pl', 'sg', 'pr'].forEach(f => { S[f] += c[f] || 0; o[f] += c[f] || 0; }); ['ef', 'pe', 'ag', 'ru'].forEach(f => { if (c[f]) { avg[f].push(c[f]); o[f].push(c[f]); } }); const rs = c.rs != null ? c.rs : (window.socialMin ? socialMin(k) : null); if (rs != null) avg.rs.push(rs); });
  const mean = a => a.length ? Math.round(a.reduce((x, y) => x + y, 0) / a.length * 10) / 10 : null;
  Object.keys(avg).forEach(f => { S['prom_' + f] = mean(avg[f]); });
  S.semanas = Object.values(wk).sort((a, b) => a.f < b.f ? -1 : 1).map(o => ({ f: o.f, n: o.n, ll: o.ll, pl: o.pl, sg: o.sg, pr: o.pr, ef: mean(o.ef), pe: mean(o.pe), ag: mean(o.ag), ru: mean(o.ru) })); return S;
}

/* ---------- pantalla "Mis análisis" ---------- */
let anaTab = 'sem', anaSel = '';
function anaOpen() { anaTab = 'sem'; openPage('🧠 ' + T11('Mis análisis', 'My analyses'), renderAna); syncAna(); }
async function syncAna() {
  if (!CS().url) return; try {
    const r = await cierreCall({ anl: 'list' }); let n = 0; (r.rows || []).forEach(x => { if (!AI()[x.t] || AI()[x.t][x.p] || !x.a) return; AI()[x.t][x.p] = { a: x.a, r: String(x.r || '').split('\n').map(s => s.replace(/^\d+\.\s*/, '')).filter(Boolean), m: x.m || '', lg: [], pt: [], d: x.d, h: x.h, ts: Date.parse((x.ts || '').replace(' ', 'T')) || Date.now(), sent: 1 }; n++; });
    if (n) { flush(); if (pgStack && pgStack.title.includes('🧠')) rerenderPage(); }
  } catch (e) { }
}
function entryHTML(t, p, e) {
  return `<button data-a12="view" data-t="${t}" data-p="${esc(p)}" style="display:block;width:100%;text-align:left;border:1px solid var(--rule);border-radius:12px;padding:10px;margin-top:8px"><b>${esc(t === 'sem' ? fmtRange(e.d, e.h) : p)}</b> <small style="color:var(--mute)">${esc(new Date(e.ts).toLocaleDateString(loc()))}${e.sent ? ' · ☁️' : ''}</small><div style="font-size:13px;color:var(--mute);margin-top:4px;line-height:1.35">${esc(e.a.slice(0, 130))}${e.a.length > 130 ? '…' : ''}</div></button>`;
}
const fmtRange = (d, h) => `${dayName(d, { day: 'numeric', month: 'short' })} – ${dayName(h, { day: 'numeric', month: 'short' })}`;
function renderAna(body) {
  const A = AI()[anaTab], ids = Object.keys(A).sort().reverse(), nSem = Object.keys(AI().sem).length;
  let h = `<div style="padding:4px 2px 30px"><div style="display:flex;gap:6px;flex-wrap:wrap">${Object.keys(TN).map(k => `<button data-a12="tab" data-t="${k}" style="padding:7px 12px;border-radius:99px;border:1px solid var(--rule);${anaTab === k ? 'background:#7a3bdb;color:#fff' : ''}">${esc(T11(TN[k][0], TN[k][1]))}${Object.keys(AI()[k]).length ? ' ' + Object.keys(AI()[k]).length : ''}</button>`).join('')}</div>`;
  if (anaTab === 'sem') h += `<p style="font-size:13px;color:var(--mute);margin:10px 2px">${esc(T11('Cada análisis semanal se guarda solo (también en la pestaña “Análisis” de tu hoja) y alimenta los análisis de periodos largos. La app genera el de la semana que termina cuando abres la app.', 'Each weekly analysis is saved automatically (also in your sheet) and feeds the longer reviews.'))}</p>`;
  else { const opts = periodOptions(anaTab); h += card11(`<b>＋ ${esc(T11('Generar análisis', 'Generate'))} ${esc(T11(TN[anaTab][0], TN[anaTab][1]).toLowerCase())}</b><select id="a12per" style="width:100%;font-size:16px;padding:10px;margin-top:8px;border-radius:10px">${opts.map(o => `<option value="${esc(o.p)}" ${AI()[anaTab][o.p] ? '' : ''}>${esc(o.l)}${AI()[anaTab][o.p] ? ' ✓' : ''}</option>`).join('')}</select><div id="a12cov" style="font-size:12px;color:var(--mute);margin-top:6px"></div><button data-a12="gen" style="width:100%;margin-top:8px;padding:13px;border-radius:12px;background:#2c6bed;color:#fff;font-weight:600">🧠 ${esc(T11('Analizar este periodo', 'Analyze this period'))}</button>`); }
  h += ids.length ? ids.map(p => entryHTML(anaTab, p, A[p])).join('') : `<p style="color:var(--mute);margin:14px 2px">${esc(T11(anaTab === 'sem' ? 'Aún no hay análisis semanales. Se crean desde el Tablero semanal o el Cierre del día (necesitas el script conectado).' : 'Aún no hay análisis de este tipo.', 'Nothing here yet.'))}</p>`;
  body.innerHTML = h + '</div>'; covInfo();
}
function covInfo() {
  const sel = $('#a12per'), el = $('#a12cov'); if (!sel || !el) return; const o = periodOptions(anaTab).find(x => x.p === sel.value); if (!o) return;
  const src = FUENTES[anaTab].map(t => ({ t, n: Object.values(AI()[t]).filter(e => e.d >= o.d && e.h <= o.h).length })).find(x => x.n), days = Object.keys(CI()).filter(k => k >= o.d && k <= o.h).length;
  el.textContent = T11(`${days} cierres del día · ${src ? src.n + ' análisis ' + TN[src.t][0].toLowerCase() + 'es guardados' : 'sin análisis guardados (usaré solo tus cifras)'}`, `${days} day reviews · ${src ? src.n + ' saved ' + src.t : 'no saved analyses (numbers only)'}`);
}
$('#pgBody').addEventListener('change', e => { if (e.target.id === 'a12per' && pgStack && pgStack.title.includes('🧠')) covInfo(); });
$('#pgBody').addEventListener('click', async e => {
  const b = e.target.closest('[data-a12]'); if (!b || !pgStack || !pgStack.title.includes('🧠')) return; const a = b.dataset.a12;
  if (a === 'tab') { anaTab = b.dataset.t; rerenderPage(); }
  else if (a === 'view') viewAna(b.dataset.t, b.dataset.p);
  else if (a === 'gen') {
    const o = periodOptions(anaTab).find(x => x.p === $('#a12per').value); if (!o) return; if (!CS().url) { toast(T11('Conecta el script primero (Cierre del día)', 'Connect the script first'), 3500); return; }
    const m = show11(`<h3>🧠 ${esc(T11('Analizando', 'Analyzing'))} ${esc(o.l)}</h3><p style="color:var(--mute)">${esc(T11('Puede tardar ~30 s…', 'May take ~30 s…'))}</p>`, (x, mm) => close11(mm));
    try { await pushAna(); const j = await cierreCall({ per: JSON.stringify({ tipo: anaTab, periodo: o.p, desde: o.d, hasta: o.h, fuentes: FUENTES[anaTab], cifras: statsRange(o.d, o.h) }) }); saveAna(anaTab, o.p, o.d, o.h, j); close11(m); rerenderPage(); viewAna(anaTab, o.p); }
    catch (er) { m.innerHTML = `<div class="mcard"><h3>🧠 ${esc(o.l)}</h3><p style="color:#e5484d">✗ ${esc(String(er.message || er))}</p><div class="two"><button data-k11="x">${esc(t('plClose'))}</button></div></div>`; }
  }
});
function viewAna(t, p) {
  const e = (AI()[t] || {})[p]; if (!e) return; const li = (ti, arr) => arr && arr.length ? `<label>${ti}</label><ul style="margin:4px 0 0;padding-left:20px;line-height:1.45">${arr.map(x => `<li style="margin-bottom:4px">${esc(String(x))}</li>`).join('')}</ul>` : '';
  show11(`<h3>🧠 ${esc(T11(TN[t] ? TN[t][0] : t, TN[t] ? TN[t][1] : t))} · ${esc(t === 'sem' ? fmtRange(e.d, e.h) : p)}</h3><div style="max-height:62vh;overflow:auto"><p style="line-height:1.5">${esc(e.a).replace(/\n/g, '<br>')}</p>${li('🏆 ' + T11('Logros', 'Wins'), e.lg)}${li('🔎 ' + T11('Patrones', 'Patterns'), e.pt)}${li('✅ ' + T11('Recomendaciones', 'Recommendations'), e.r)}${e.m ? `<label>🎯 ${esc(T11('Meta', 'Goal'))}</label><p style="font-weight:600;margin:2px 0 0">${esc(e.m)}</p>` : ''}</div><div class="two"><button class="alt" data-k11="del">${esc(T11('Borrar', 'Delete'))}</button><button data-k11="x">OK</button></div>`, (a, m) => {
    if (a === 'x') return close11(m); if (a === 'del' && confirm(T11('¿Borrar solo de este teléfono?', 'Delete from this phone only?'))) { delete AI()[t][p]; flush(); close11(m); rerenderPage(); }
  });
}
/* entradas: Ajustes, ✨ y botón del Tablero */
TOOLS.push(['ana', '🧠', ['Mis análisis', 'My analyses'], anaOpen]);
{
  const _rt = renderTablero;
  renderTablero = function (body) { _rt(body); const last = body.querySelector('[data-k11=tai]'); if (last) last.insertAdjacentHTML('afterend', `<button data-k11="tana" style="width:100%;margin-top:8px;padding:12px;border-radius:12px;background:var(--bar);font-weight:600">📚 ${esc(T11('Mis análisis guardados', 'My saved analyses'))}</button>`); };
  $('#pgBody').addEventListener('click', e => { const b = e.target.closest('[data-k11=tana]'); if (b && pgStack && pgStack.title.includes('📈')) { closePage(); anaOpen(); } });
}
window.anaOpen = anaOpen;
