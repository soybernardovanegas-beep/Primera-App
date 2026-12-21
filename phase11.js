'use strict';
/* ===== Fase 11: intenciones, limpiar duplicados, día difícil, resumen de la mañana, racha protegida,
   tablero semanal, registro rápido, copia en Drive y panel "ahora" ===== */
const T11 = (es, en) => (db.settings.lang === 'en' ? en : es);
const nowMin = () => { const n = new Date(); return n.getHours() * 60 + n.getMinutes(); };
const nowHM = () => fromMin(nowMin());
const btn11 = (id, txt, extra = '') => `<button data-k11="${id}" style="padding:12px;border-radius:12px;font-weight:600;${extra}">${txt}</button>`;
const card11 = (inner, extra = '') => `<div style="border:1px solid var(--rule);border-radius:14px;padding:12px;margin-top:10px;${extra}">${inner}</div>`;
const snap11 = keys => { const o = {}; keys.forEach(k => { o[k] = db.days[k] ? JSON.parse(JSON.stringify(db.days[k])) : null; }); return o; };
const restore11 = s => { Object.keys(s).forEach(k => { if (s[k]) db.days[k] = s[k]; else delete db.days[k]; }); flush(); renderWeek(); };
function close11(m) { m.hidden = true; }
function show11(html, onclick) { const m = modal9(html); m.onclick = e => { if (e.target === m) { close11(m); return; } const b = e.target.closest('[data-k11]'); if (b) onclick(b.dataset.k11, m, b); }; return m; }

/* ---------- 1) Intenciones: lugar en cada paso de la rutina, "después de…" y aviso encadenado ---------- */
{
  const _rr = renderRoutine;
  renderRoutine = function (body) {
    _rr(body); const r = RTc(); if (!r) return;
    body.querySelectorAll('[data-rn]').forEach(inp => {
      const i = +inp.dataset.rn, a = r.acts[i]; if (!a) return; const prev = r.acts[i - 1];
      inp.closest('.pit').insertAdjacentHTML('afterend', `<div class="pit" style="margin-top:-8px;gap:8px;align-items:center"><small style="flex:none;color:var(--mute)">📍</small><input data-rlg="${i}" value="${esc(a.lg || '')}" maxlength="30" placeholder="${esc(T11('Lugar (ej. sala)', 'Place (e.g. living room)'))}" style="flex:1;min-width:0;font-size:14px"><small style="flex:none;color:var(--mute);max-width:42%;text-align:right">${prev ? esc(T11('después de ', 'after ')) + esc(prev.n) : esc(T11('al levantarte', 'on waking'))}</small></div>`);
    });
  };
  $('#pgBody').addEventListener('change', e => {
    if (!pgStack || pgStack.title !== t('rtTitle') || e.target.dataset.rlg === undefined) return; const r = RTc(); if (!r) return;
    r.acts[+e.target.dataset.rlg].lg = e.target.value.trim(); applyAll(true); rerenderPage();
  });
  const chain = b => {
    const k = todayStr(), day = db.days[k] || [], i = day.indexOf(b); if (i < 0) return; const nx = day.slice(i + 1).find(x => x.rt && x.rt !== 'bed' && !x.d);
    if (nx) toast(`✅ ${b.x.split(' · ')[0]}  →  ${T11('sigue', 'next')}: ${nx.x}${nx.tm ? ' · ' + nx.tm : ''}`, 4000); else if (b.rt && b.rt !== 'bed') toast('🎉 ' + T11('Terminaste tu rutina', 'Routine complete'), 3500);
  };
  window.chainToast = chain;
  const _td = toggleDone; toggleDone = function (b) { _td(b); if (b.d && b.rt && b.rt !== 'wake') setTimeout(() => chain(b), 60); };
  /* hábitos: intención escrita, versión mínima y día de gracia */
  const _eh = editHabit;
  editHabit = function (h) {
    _eh(h); const m = $('#modal'), f = m && m.querySelector('form'); if (!f) return; const x = h || {};
    f.querySelector('.two').insertAdjacentHTML('beforebegin', `<label>${esc(T11('Mi intención: después de…, haré… en… (dónde y cuándo)', 'My intention: after…, I will… in… (where & when)'))}</label><input name="ip" value="${esc(x.ip || '')}" maxlength="140" placeholder="${esc(T11('Después de servirme el café, leeré 10 min en la sala', 'After my coffee, I will read 10 min in the living room'))}">
      <label>${esc(T11('Versión mínima (cuenta igual)', 'Minimum version (counts too)'))}</label><input name="mn" value="${esc(x.mn || '')}" maxlength="60" placeholder="${esc(T11('Ej. 2 minutos', 'E.g. 2 minutes'))}">
      <label style="display:flex;gap:8px;align-items:center"><input type="checkbox" name="gr" ${x.gr ? 'checked' : ''} style="width:20px;height:20px"> ${esc(T11('Día de gracia: 1 fallo por semana no rompe la racha 🛡', 'Grace day: 1 miss a week keeps the streak 🛡'))}</label>`);
    f.addEventListener('submit', () => setTimeout(() => { const n = f.elements.n.value.trim(), t0 = h || db.habits.find(y => y.n === n); if (t0) { t0.ip = f.elements.ip.value.trim(); t0.mn = f.elements.mn.value.trim(); t0.gr = f.elements.gr.checked; flush(); rerenderPage(); } }, 0));
  };
  const _rh = renderHabits;
  renderHabits = function (body) {
    _rh(body); body.querySelectorAll('[data-hedit]').forEach(bt => { const h = db.habits.find(y => y.id === bt.dataset.hedit); if (!h) return; const card = bt.closest('.hcard'); const bits = [];
      if (h.ip) bits.push(`<div style="font-size:13px;margin-top:6px">🎯 ${esc(h.ip)}</div>`); if (h.mn) bits.push(`<div style="font-size:12px;color:var(--mute)">↘ ${esc(T11('Versión mínima', 'Minimum'))}: ${esc(h.mn)}</div>`); if (h.gr) bits.push(`<div style="font-size:12px;color:var(--mute)">🛡 ${esc(T11('día de gracia activo', 'grace day on'))}</div>`);
      if (bits.length) card.querySelector('.hbar').insertAdjacentHTML('beforebegin', bits.join('')); });
  };
  /* 5) racha con día de gracia: se tolera 1 fallo suelto por cada 7 días */
  const _st = streakOf;
  streakOf = function (h) {
    if (!h.gr) return _st(h); let d = new Date(), n = 0, missAt = null; if (!h.log[ymd(d)]) d = addDays(d, -1);
    for (let i = 0; i < 400; i++, d = addDays(d, -1)) { if (h.log[ymd(d)]) { n++; continue; } if ((missAt !== null && i - missAt < 7) || !h.log[ymd(addDays(d, -1))]) break; missAt = i; }
    return n;
  };
}

/* ---------- 2) Limpiar duplicados ---------- */
function findDups() {
  const today = parse(todayStr()), keys = Object.keys(db.days).filter(k => k >= ymd(addDays(today, -7)) && k <= ymd(addDays(today, 21))).sort(), out = [], plDays = {};
  keys.forEach(k => { new Set((db.days[k] || []).filter(b => b.pl).map(b => b.pl)).forEach(id => { plDays[id] = (plDays[id] || 0) + 1; }); });
  keys.forEach(k => {
    const day = db.days[k] || [], seen = {}, kill = new Set(), pls = [...new Set(day.filter(b => b.pl).map(b => b.pl))];
    const keepPl = pls.length > 1 ? pls.slice().sort((a, b) => plDays[b] - plDays[a])[0] : null;
    day.forEach(b => {
      let key = null, why = '';
      if (b.rt) { key = 'rt|' + b.rt; why = T11('rutina repetida', 'repeated routine'); }
      else if (b.pl && keepPl && b.pl !== keepPl && plDays[b.pl] < plDays[keepPl] && !b.d) { kill.add(b); out.push({ k, b, why: T11('de un plan anterior', 'from an older plan') }); return; }
      else if (!b.d && b.x && b.x.trim() && (b.t === 'todo' || b.t === 'event') && !b.rid) { key = 'tx|' + b.x.trim().toLowerCase() + '|' + (b.tm || ''); why = T11('igual a otra', 'same as another'); }
      if (!key) return; if (seen[key]) { if (b.d) seen[key].d = true; kill.add(b); out.push({ k, b, why }); } else seen[key] = b;
    });
  });
  return out;
}
function dupsOpen() {
  const d = findDups();
  if (!d.length) { show11(`<h3>🧹 ${esc(T11('Limpiar duplicados', 'Clean duplicates'))}</h3><p>✅ ${esc(T11('No encontré duplicados en tus días (−7 a +21).', 'No duplicates found.'))}</p><div class="two"><button class="alt" data-k11="x">${esc(t('plClose'))}</button></div>`, (a, m) => close11(m)); return; }
  show11(`<h3>🧹 ${esc(T11('Limpiar duplicados', 'Clean duplicates'))}</h3><p style="font-size:14px">${esc(T11(`Encontré ${d.length} repetidos. Quitaré solo estas copias:`, `Found ${d.length} repeats. I will remove only these copies:`))}</p>
    <div style="max-height:40vh;overflow:auto;font-size:13px;line-height:1.4">${d.map(x => `<div>• <b>${esc(dayName(x.k, { weekday: 'short', day: 'numeric' }))}</b> ${esc(x.b.tm || '')} ${esc((x.b.x || '').slice(0, 50))} <small style="color:var(--mute)">(${esc(x.why)})</small></div>`).join('')}</div>
    <div class="two"><button class="alt" data-k11="x">${esc(t('cancel'))}</button><button data-k11="go">${esc(T11('Quitar', 'Remove'))}</button></div>`, (a, m) => {
    if (a === 'x') return close11(m);
    if (a === 'go') {
      const ks = [...new Set(d.map(x => x.k))], snap = snap11(ks); d.forEach(x => { const day = db.days[x.k]; const i = day.indexOf(x.b); if (i >= 0) day.splice(i, 1); }); flush(); renderWeek();
      m.innerHTML = `<div class="mcard"><h3>✅ ${esc(T11(`${d.length} quitados`, `${d.length} removed`))}</h3><div class="two"><button class="alt" data-k11="undo">${esc(T11('Deshacer', 'Undo'))}</button><button data-k11="x">OK</button></div></div>`; m.onclick = e => { const b = e.target.closest('[data-k11]'); if (e.target === m || (b && b.dataset.k11 === 'x')) close11(m); else if (b && b.dataset.k11 === 'undo') { restore11(snap); close11(m); toast('↩', 1500); } };
    }
  });
}

/* ---------- 3) Día difícil ---------- */
function hardOpen() {
  show11(`<h3>🆘 ${esc(T11('Modo día difícil', 'Hard-day mode'))}</h3><p style="font-size:14px;line-height:1.45">${esc(T11('Reduzco hoy a lo esencial: dejo tus 3 tareas más importantes y los 3 primeros pasos de la rutina. Lo demás pasa a mañana (los bloques del plan con IA se quitan; luego puedes replanear). Se puede deshacer.', 'Trims today to the essentials: your 3 top tasks and the first 3 routine steps. The rest moves to tomorrow (AI plan blocks are removed). Undo available.'))}</p><div class="two"><button class="alt" data-k11="x">${esc(t('cancel'))}</button><button data-k11="go">${esc(T11('Simplificar hoy', 'Simplify today'))}</button></div>`, (a, m) => {
    if (a === 'x') return close11(m); if (a !== 'go') return;
    const k = todayStr(), tm = ymd(addDays(new Date(), 1)), snap = snap11([k, tm]), day = db.days[k] || []; let moved = 0, rem = 0;
    const open = day.filter(b => !b.d && b.t === 'todo' && !b.rt && !b.pl && b.x.trim()), keep = new Set(open.slice().sort((a, b) => (b.pr || 0) - (a.pr || 0) || (a.tm ? 0 : 1) - (b.tm ? 0 : 1)).slice(0, 3));
    const rtOpen = day.filter(b => b.rt && b.rt !== 'wake' && b.rt !== 'bed' && !b.d), rtKeep = new Set(rtOpen.slice(0, 3)), out = [];
    day.forEach(b => {
      if (b.pl && !b.d) { rem++; return; } if (b.rt && b.rt !== 'wake' && b.rt !== 'bed' && !b.d && !rtKeep.has(b)) { rem++; return; }
      if (open.includes(b) && !keep.has(b)) { addToDay(tm, { ...b, id: uid(), tm: b.tm && b.al != null ? b.tm : b.tm }); moved++; return; } out.push(b);
    });
    db.days[k] = out; flush(); renderWeek();
    m.innerHTML = `<div class="mcard"><h3>🌿 ${esc(T11('Hoy quedó simple', 'Today is simple'))}</h3><p>${esc(T11(`${keep.size} tareas clave · ${moved} pasaron a mañana · ${rem} quitadas (rutina/plan).`, `${keep.size} key tasks · ${moved} moved to tomorrow · ${rem} removed.`))}</p><div class="two"><button class="alt" data-k11="undo">${esc(T11('Deshacer', 'Undo'))}</button><button data-k11="x">OK</button></div></div>`;
    m.onclick = e => { const b = e.target.closest('[data-k11]'); if (e.target === m || (b && b.dataset.k11 === 'x')) close11(m); else if (b && b.dataset.k11 === 'undo') { restore11(snap); close11(m); toast('↩', 1500); } };
  });
}

/* ---------- 4) Resumen de la mañana ---------- */
function briefData() {
  const k = todayStr(), yk = ymd(addDays(new Date(), -1)), items = allItems(k).filter(b => !b.d && (b.t === 'todo' || b.t === 'event') && b.rt !== 'wake' && b.rt !== 'bed');
  const top = items.filter(b => !b.rt && !b.pl).sort((a, b) => (b.pr || 0) - (a.pr || 0) || (a.tm || '99').localeCompare(b.tm || '99')).slice(0, 8).map(b => ({ x: b.x.slice(0, 80), tm: b.tm || '', pr: b.pr || 0 }));
  const timed = items.filter(b => b.tm && !b.rt).sort((a, b) => a.tm.localeCompare(b.tm)).map(b => ({ x: b.x.slice(0, 60), tm: b.tm, plan: !!b.pl }));
  let free = 0; try { free = wins9(k, { ...P9(), focus: false }).reduce((s, [a, z]) => s + (z - a), 0); } catch (e) { }
  const y = CI()[yk] || {}, r = RT(); const rt = (db.days[k] || []).filter(b => b.rt && b.rt !== 'wake' && b.rt !== 'bed');
  return { fecha: k, pendientes: top, citas_y_bloques: timed.slice(0, 10), minutos_libres: free, rutina: rt.length ? `${rt.filter(b => b.d).length}/${rt.length}` : '', meta_de_ayer: y.me || '', ayer: y.ll != null ? { llamadas: y.ll, planes: y.pl, seguimientos: y.sg, prospectos: y.pr } : null };
}
async function briefOpen(auto) {
  const d = briefData(), m = show11(`<h3>☀️ ${esc(T11('Tu día', 'Your day'))}</h3><p style="color:var(--mute)">${esc(T11('Preparando tu resumen…', 'Preparing…'))}</p>`, (a, mm) => { if (a === 'x') close11(mm); else if (a === 'off') { db.settings.brief = false; flush(); close11(mm); toast(T11('No se mostrará solo (Ajustes → Resumen de la mañana)', 'Auto-off'), 3000); } });
  let r = null; try { if (CS().url) r = await cierreCall({ brief: JSON.stringify(d) }); } catch (e) { }
  const fh = d.minutos_libres ? fmtHH(d.minutos_libres) : '—', foco = (r && r.foco && r.foco.length ? r.foco : d.pendientes.slice(0, 3).map(x => x.x));
  m.innerHTML = `<div class="mcard"><h3>☀️ ${esc(T11('Tu día', 'Your day'))}</h3>
    ${r && r.resumen ? `<p style="line-height:1.45">${esc(r.resumen)}</p>` : `<p style="line-height:1.45">${esc(T11(`Tienes ${d.pendientes.length} pendientes y ~${fh} libres.`, `${d.pendientes.length} pending and ~${fh} free.`))}</p>`}
    ${foco.length ? `<div style="font-weight:700;margin-top:6px">🎯 ${esc(T11('Foco de hoy', 'Focus'))}</div><ol style="margin:4px 0 0;padding-left:22px;line-height:1.5">${foco.map(x => `<li>${esc(String(x))}</li>`).join('')}</ol>` : ''}
    ${d.meta_de_ayer ? `<div style="margin-top:8px;font-size:14px">📌 ${esc(T11('Tu meta de ayer', 'Yesterday goal'))}: ${esc(d.meta_de_ayer)}</div>` : ''}
    ${r && r.consejo ? `<div style="margin-top:8px;font-size:14px;color:var(--mute)">💡 ${esc(r.consejo)}</div>` : ''}
    <div class="two"><button class="alt" data-k11="${auto ? 'off' : 'x'}">${esc(auto ? T11('No mostrar solo', "Don't auto-show") : t('plClose'))}</button><button data-k11="x">OK</button></div></div>`;
}
function maybeBrief() {
  const n = new Date(); if (db.settings.brief === false || db.settings.briefDay === todayStr() || n.getHours() < 4 || n.getHours() >= 14) return;
  if (!$('#modal').hidden || !$('#pg').hidden || !$('#lock').hidden || (typeof ed !== 'undefined' && ed)) return; db.settings.briefDay = todayStr(); flush(); briefOpen(true);
}
setTimeout(maybeBrief, 4500); document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(maybeBrief, 2500); });

/* ---------- 6) Tablero semanal ---------- */
let tbOff = 0;
function tableroOpen() { tbOff = 0; openPage('📈 ' + T11('Tablero semanal', 'Weekly dashboard'), renderTablero); }
function renderTablero(body) {
  const ws = weekDays(ymd(addDays(new Date(), tbOff * 7))), prev = weekDays(ymd(addDays(new Date(), tbOff * 7 - 7))), F = ['ll', 'pl', 'sg', 'pr'], L = { ll: '📞', pl: '📋', sg: '🔁', pr: '👥' };
  const sum = (days, f) => days.reduce((s, k) => s + ((CI()[k] || {})[f] || 0), 0), pct = (a, b) => b ? Math.round((a - b) / b * 100) : null;
  const rows = ws.map(k => { const c = CI()[k] || {}, it = allItems(k).filter(b => b.t === 'todo'), rt = (db.days[k] || []).filter(b => b.rt && b.rt !== 'wake' && b.rt !== 'bed'); return { k, c, td: it.length ? Math.round(it.filter(b => b.d).length / it.length * 100) : null, rt: rt.length ? Math.round(rt.filter(b => b.d).length / rt.length * 100) : null, so: window.socialMin ? socialMin(k) : null }; });
  const mx = Math.max(1, ...rows.map(r => r.c.ll || 0)), avg = a => a.length ? a.reduce((s, x) => s + x, 0) / a.length : null;
  const good = rows.filter(r => r.c.ru >= 4 && r.c.ll != null), bad = rows.filter(r => r.c.ru && r.c.ru < 4 && r.c.ll != null), ins = [];
  const best = rows.filter(r => r.c.ll != null).sort((a, b) => b.c.ll - a.c.ll)[0]; if (best && best.c.ll) ins.push(T11(`Tu mejor día: ${dayName(best.k, { weekday: 'long' })} con ${best.c.ll} llamadas.`, `Best day: ${dayName(best.k, { weekday: 'long' })}, ${best.c.ll} calls.`));
  if (good.length >= 2 && bad.length >= 2) { const a = avg(good.map(r => r.c.ll)), b = avg(bad.map(r => r.c.ll)); ins.push(T11(`Con rutina ≥4 haces ${a.toFixed(1)} llamadas; con rutina <4, ${b.toFixed(1)}.`, `Routine ≥4: ${a.toFixed(1)} calls; <4: ${b.toFixed(1)}.`)); }
  const so = rows.filter(r => r.so != null && r.c.ll != null); if (so.length >= 4) { const m = avg(so.map(r => r.so)), hi = so.filter(r => r.so > m), lo = so.filter(r => r.so <= m); if (hi.length && lo.length) ins.push(T11(`Días con más redes (>${Math.round(m)} min): ${avg(hi.map(r => r.c.ll)).toFixed(1)} llamadas · con menos: ${avg(lo.map(r => r.c.ll)).toFixed(1)}.`, `More social days: ${avg(hi.map(r => r.c.ll)).toFixed(1)} calls · fewer: ${avg(lo.map(r => r.c.ll)).toFixed(1)}.`)); }
  body.innerHTML = `<div style="padding:4px 2px 30px"><div style="display:flex;justify-content:space-between;align-items:center"><button data-k11="tprev" style="padding:8px 14px;border-radius:10px;background:var(--bar)">‹</button><b>${esc(dayName(ws[0], { day: 'numeric', month: 'short' }))} – ${esc(dayName(ws[6], { day: 'numeric', month: 'short' }))}</b><button data-k11="tnext" style="padding:8px 14px;border-radius:10px;background:var(--bar)" ${tbOff >= 0 ? 'disabled' : ''}>›</button></div>
   ${card11(`<div style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px;text-align:center">${F.map(f => { const a = sum(ws, f), p = pct(a, sum(prev, f)); return `<div><div style="font-size:12px">${L[f]}</div><div style="font-size:24px;font-weight:700">${a}</div><div style="font-size:11px;color:${p == null ? 'var(--mute)' : p >= 0 ? '#2f9e44' : '#d33a3a'}">${p == null ? '' : (p >= 0 ? '▲ ' : '▼ ') + Math.abs(p) + '%'}</div></div>`; }).join('')}</div>`)}
   ${card11(`<b>${esc(T11('Llamadas por día', 'Calls per day'))}</b><div style="display:flex;gap:6px;align-items:flex-end;height:100px;margin-top:8px">${rows.map(r => `<div style="flex:1;text-align:center;font-size:10px;color:var(--mute)"><div>${r.c.ll != null ? r.c.ll : ''}</div><div style="height:${Math.max(2, (r.c.ll || 0) / mx * 64)}px;background:#7a3bdb;border-radius:4px 4px 0 0;margin-top:2px"></div>${esc(fmtD(r.k, { weekday: 'narrow' }))}</div>`).join('')}</div>`)}
   ${card11(`<div style="overflow:auto"><table style="width:100%;border-collapse:collapse;font-size:12px;text-align:center"><tr style="color:var(--mute)"><td></td><td>⚡</td><td>🧘</td><td>🙏</td><td>🌅</td><td>✅</td><td>☀️</td><td>📱</td></tr>${rows.map(r => `<tr style="border-top:1px solid var(--rule)"><td style="text-align:left;padding:5px 0"><b>${esc(fmtD(r.k, { weekday: 'short' }).replace('.', ''))}</b></td><td>${r.c.ef || '·'}</td><td>${r.c.pe || '·'}</td><td>${r.c.ag || '·'}</td><td>${r.c.ru || '·'}</td><td>${r.td == null ? '·' : r.td + '%'}</td><td>${r.rt == null ? '·' : r.rt + '%'}</td><td>${r.so == null ? '·' : r.so}</td></tr>`).join('')}</table></div><div style="font-size:11px;color:var(--mute);margin-top:6px">⚡ ${esc(T11('esfuerzo', 'effort'))} · 🧘 ${esc(T11('presencia', 'presence'))} · 🙏 ${esc(T11('gratitud', 'gratitude'))} · 🌅 ${esc(T11('rutina', 'routine'))} · ✅ ${esc(T11('tareas', 'tasks'))} · ☀️ ${esc(T11('rutina hecha', 'routine done'))} · 📱 min</div>`)}
   ${ins.length ? card11(`<b>💡 ${esc(T11('Lo que veo', 'Insights'))}</b><ul style="padding-left:20px;margin:6px 0 0;line-height:1.5;font-size:14px">${ins.map(x => `<li>${esc(x)}</li>`).join('')}</ul>`) : ''}
   <button data-k11="tai" style="width:100%;margin-top:12px;padding:13px;border-radius:12px;background:#2c6bed;color:#fff;font-weight:600">🧠 ${esc(T11('Conclusión de la semana con IA', 'AI weekly conclusion'))}</button></div>`;
}
$('#pgBody').addEventListener('click', e => {
  const b = e.target.closest('[data-k11]'); if (!b || !pgStack || !pgStack.title.includes('📈')) return; const a = b.dataset.k11;
  if (a === 'tprev') { tbOff--; rerenderPage(); } else if (a === 'tnext' && tbOff < 0) { tbOff++; rerenderPage(); } else if (a === 'tai' && window.cierreAnalyze) { cierreAnalyze(cierreKey(), 'week'); }
});

/* ---------- 8) Registro rápido (también desde el icono de la app, mantén pulsado) ---------- */
const QK = { ll: ['📞', 'Llamadas', 'Calls'], pl: ['📋', 'Planes', 'Plans'], sg: ['🔁', 'Seguimientos', 'Follow-ups'], pr: ['👥', 'Prospectos', 'Prospects'] };
const Q = () => ((db.quick ||= {})[cierreKey()] ||= { ll: 0, pl: 0, sg: 0, pr: 0 });
function quickAdd(f, n = 1) {
  const q = Q(); q[f] = Math.max(0, (q[f] || 0) + n); const c = CI()[cierreKey()]; if (c) { c[f] = q[f]; c.sent = 0; }
  const ks = Object.keys(db.quick).sort(); ks.slice(0, Math.max(0, ks.length - 60)).forEach(k => delete db.quick[k]); flush(); if (c && typeof retryCierre === 'function') retryCierre(); return q[f];
}
function quickOpen() { openPage('➕ ' + T11('Registro rápido', 'Quick log'), renderQuick); }
function renderQuick(body) {
  const q = Q(), c = CI()[cierreKey()]; if (c) Object.keys(QK).forEach(f => { q[f] = c[f] || 0; });
  body.innerHTML = `<div style="padding:6px 2px 30px"><p style="color:var(--mute);font-size:14px;margin:4px 2px">${esc(T11('Suma sobre la marcha; el Cierre del día lo trae ya lleno. También en el icono de la app (mantén pulsado).', 'Count as you go; the day review is pre-filled. Also from the app icon (long-press).'))}</p>` +
    Object.keys(QK).map(f => `<div style="display:flex;align-items:center;gap:10px;border:1px solid var(--rule);border-radius:16px;padding:12px;margin-top:10px"><span style="font-size:28px">${QK[f][0]}</span><span style="flex:1;font-size:17px;font-weight:600">${esc(T11(QK[f][1], QK[f][2]))}</span><button data-q11="${f}" data-n="-1" style="width:46px;height:46px;border-radius:12px;background:var(--bar);font-size:22px">−</button><b style="font-size:28px;min-width:42px;text-align:center">${q[f] || 0}</b><button data-q11="${f}" data-n="1" style="width:56px;height:56px;border-radius:14px;background:#7a3bdb;color:#fff;font-size:28px">+</button></div>`).join('') + `</div>`;
}
$('#pgBody').addEventListener('click', e => { const b = e.target.closest('[data-q11]'); if (!b || !pgStack || !pgStack.title.includes('➕')) return; quickAdd(b.dataset.q11, +b.dataset.n); rerenderPage(); });
{
  const _co = cierreOpen; cierreOpen = function (key) {
    _co(key); const k = key || cierreKey(), q = (db.quick || {})[k]; if (!q || CI()[k]) return;
    Object.keys(QK).forEach(f => { const el = $('#ci_' + f); if (el && !(+el.value) && q[f]) el.value = q[f]; });
  };
  window.quickFromLaunch = f => { if (!QK[f]) return; const v = quickAdd(f, 1); toast(`${QK[f][0]} ${T11(QK[f][1], QK[f][2])}: ${v}`, 2500); };
}

/* ---------- 9) Copia en Google Drive (por el mismo script) ---------- */
const BK = () => (db.settings.bk ||= { on: true, last: '', size: 0 });
async function backupNow(silent) {
  const s = CS(); if (!s.url) { if (!silent) toast(T11('Primero conecta el script (Cierre del día)', 'Connect the script first'), 3500); return false; }
  try {
    flush(); const body = JSON.stringify({ token: s.token, backup: localStorage.getItem(KEY) });
    await fetch(s.url, { method: 'POST', mode: 'no-cors', headers: { 'Content-Type': 'text/plain;charset=utf-8' }, body });
    await new Promise(r => setTimeout(r, 2500)); const info = await cierreCall({ bk: 'info' }); const same = info.name && info.name.includes(todayStr());
    if (!same) throw new Error(T11('El script no guardó la copia: actualízalo y publica una nueva versión', 'Script did not save it: update and redeploy'));
    BK().last = todayStr(); BK().size = info.size || body.length; BK().err = ''; flush(); if (!silent) toast('☁️ ✓ ' + T11('Copia guardada en Drive', 'Backup saved'), 3000); return true;
  } catch (e) { BK().err = String(e.message || e); flush(); if (!silent) toast('☁️ ✗ ' + BK().err, 5000); return false; }
}
function backupOpen() {
  const b = BK(); show11(`<h3>☁️ ${esc(T11('Copia en Google Drive', 'Google Drive backup'))}</h3>
    <p style="font-size:14px;line-height:1.45">${esc(T11('Guarda cada día una copia de todo tu cuaderno en tu Drive (carpeta “Cuaderno respaldo”, últimos 14 días).', 'Saves a daily copy of your whole notebook to your Drive (“Cuaderno respaldo”, last 14 days).'))}</p>
    <div style="font-size:13px;color:var(--mute)">${esc(T11('Última copia', 'Last backup'))}: <b>${esc(b.last || '—')}</b>${b.size ? ' · ' + Math.round(b.size / 1024) + ' KB' : ''}${b.err ? `<br><span style="color:#d33a3a">${esc(b.err)}</span>` : ''}</div>
    <label style="display:flex;gap:8px;align-items:center;margin-top:10px"><input type="checkbox" data-k11chk="on" ${b.on ? 'checked' : ''} style="width:20px;height:20px"> ${esc(T11('Copia automática cada día', 'Automatic daily backup'))}</label>
    <div class="two"><button data-k11="now">${esc(T11('Respaldar ahora', 'Back up now'))}</button><button class="alt" data-k11="rest">${esc(T11('Restaurar la última', 'Restore latest'))}</button></div><button class="alt" data-k11="x" style="width:100%;margin-top:8px">${esc(t('plClose'))}</button>`, async (a, m, btn) => {
    if (a === 'x') return close11(m);
    if (a === 'now') { btn.disabled = true; btn.textContent = '…'; await backupNow(false); close11(m); backupOpen(); }
    if (a === 'rest') {
      try { const r = await cierreCall({ bk: 'get' }); if (!r.data) throw new Error(T11('No hay copias en Drive', 'No backups')); close11(m);
        const f = new File([r.data], 'restore.json', { type: 'application/json' }), dt = new DataTransfer(); dt.items.add(f); const inp = $('#fileIn'); inp.files = dt.files; inp.dispatchEvent(new Event('change')); }
      catch (er) { toast('☁️ ✗ ' + String(er.message || er), 4500); }
    }
  }).addEventListener('change', e => { if (e.target.dataset.k11chk === 'on') { BK().on = e.target.checked; flush(); } });
}
function maybeBackup() { const b = BK(); if (!b.on || !CS().url || b.last === todayStr() || navigator.onLine === false) return; if (!b.try || Date.now() - b.try > 3600000) { b.try = Date.now(); backupNow(true); } }
setTimeout(maybeBackup, 9000); document.addEventListener('visibilitychange', () => { if (!document.hidden) setTimeout(maybeBackup, 4000); });

/* ---------- 10) Panel "ahora" ---------- */
let nowT = null;
function nowOpen() { openPage('⚡ ' + T11('Ahora', 'Now'), renderNow); clearInterval(nowT); nowT = setInterval(() => { if (pgStack && pgStack.title.includes('⚡') && !document.hidden) rerenderPage(); else clearInterval(nowT); }, 20000); }
function nowPick() {
  const k = todayStr(), n = nowMin(), its = allItems(k).filter(b => !b.d && (b.t === 'todo' || b.t === 'event') && b.rt !== 'wake'), timed = its.filter(b => b.tm).sort((a, b) => a.tm.localeCompare(b.tm));
  let cur = null; timed.forEach(b => { if (toMin(b.tm) <= n && n - toMin(b.tm) < 240) cur = b; }); const nxt = timed.filter(b => toMin(b.tm) > n && b !== cur), loose = its.filter(b => !b.tm && !b.rt).sort((a, b) => (b.pr || 0) - (a.pr || 0));
  if (!cur && !nxt.length && loose.length) cur = loose[0]; return { cur, nxt, loose: loose.filter(b => b !== cur), n };
}
function renderNow(body) {
  const { cur, nxt, loose, n } = nowPick(), nx = nxt[0], blk = b => (db.days[todayStr()] || []).includes(b);
  body.innerHTML = `<div style="padding:6px 2px 30px">${cur ? card11(`<div style="font-size:12px;color:var(--mute)">${esc(T11('Ahora', 'Now'))}${cur.tm ? ' · ' + esc(cur.tm) : ''}</div><div style="font-size:26px;font-weight:700;line-height:1.2;margin:4px 0 12px">${esc(cur.x)}</div>
      ${nx ? `<div style="font-size:13px;color:var(--mute);margin-bottom:12px">${esc(T11('Faltan', 'In'))} ${toMin(nx.tm) - n} min ${esc(T11('para', 'until'))}: <b style="color:inherit">${esc(nx.x.slice(0, 40))}</b> (${esc(nx.tm)})</div>` : ''}
      <button data-n11="done" style="width:100%;padding:18px;border-radius:16px;background:#2f9e44;color:#fff;font-size:20px;font-weight:700">✅ ${esc(T11('Hecho', 'Done'))}</button>
      <div style="display:flex;gap:8px;margin-top:8px"><button style="padding:13px;border-radius:12px;background:var(--bar);font-weight:600;font-size:15px;flex:1" data-n11="snz" ${!blk(cur) ? 'disabled' : ''}>⏰ +15 min</button><button style="padding:13px;border-radius:12px;background:var(--bar);font-weight:600;font-size:15px;flex:1" data-n11="tom" ${!blk(cur) || cur.rt ? 'disabled' : ''}>➡ ${esc(T11('Mañana', 'Tomorrow'))}</button></div>`) : card11(`<div style="font-size:20px;font-weight:700">🎉 ${esc(T11('Nada pendiente ahora', 'Nothing pending now'))}</div>${nx ? `<div style="margin-top:8px">${esc(T11('Sigue', 'Next'))}: <b>${esc(nx.x)}</b> · ${esc(nx.tm)} (${toMin(nx.tm) - n} min)</div>` : ''}`)}
    ${nxt.length > (cur ? 0 : 1) ? card11(`<b>${esc(T11('Después', 'Next'))}</b>${nxt.slice(cur ? 0 : 1, 5).map(b => `<div style="display:flex;gap:10px;margin-top:6px;font-size:14px"><b style="width:50px;color:#2c6bed">${esc(b.tm)}</b><span>${esc(b.x.slice(0, 60))}</span></div>`).join('')}`) : ''}
    ${loose.length ? card11(`<b>${esc(T11('Sin hora', 'Unscheduled'))}</b>${loose.slice(0, 4).map(b => `<div style="margin-top:6px;font-size:14px">• ${esc(b.x.slice(0, 60))}</div>`).join('')}`) : ''}</div>`;
}
$('#pgBody').addEventListener('click', e => {
  const b = e.target.closest('[data-n11]'); if (!b || !pgStack || !pgStack.title.includes('⚡')) return; const { cur } = nowPick(); if (!cur) return; const a = b.dataset.n11, k = todayStr(), day = db.days[k] || [];
  if (a === 'done') { if (cur.rid) { const rc = recOf(cur); (rc.done ||= {})[k] = true; } else { cur.d = true; if (cur.rt) cur.dt = nowMin(); } flush(); renderWeek(); if (cur.rt && window.chainToast) chainToast(cur); else toast('✅', 1200); }
  else if (a === 'snz' && day.includes(cur)) { cur.tm = fromMin(Math.max(toMin(cur.tm || nowHM()), nowMin()) + 15); flush(); renderWeek(); toast('⏰ ' + cur.tm, 1500); }
  else if (a === 'tom' && day.includes(cur) && !cur.rt) { day.splice(day.indexOf(cur), 1); addToDay(ymd(addDays(new Date(), 1)), { ...cur, id: uid() }); flush(); renderWeek(); toast('➡', 1500); }
  rerenderPage();
});

/* ---------- puntos de entrada: Ajustes y ✨ ---------- */
const TOOLS = [['now', '⚡', ['Ahora (qué hacer ya)', 'Now (what to do)'], nowOpen], ['quick', '➕', ['Registro rápido', 'Quick log'], quickOpen], ['brief', '☀️', ['Resumen de la mañana', 'Morning brief'], () => briefOpen(false)], ['tab', '📈', ['Tablero semanal', 'Weekly dashboard'], tableroOpen], ['hard', '🆘', ['Modo día difícil', 'Hard-day mode'], hardOpen], ['dups', '🧹', ['Limpiar duplicados', 'Clean duplicates'], dupsOpen], ['bk', '☁️', ['Copia en Google Drive', 'Google Drive backup'], backupOpen]];
{
  const _cmd = window.cmdOpen;
  window.cmdOpen = cmdOpen = function () {
    _cmd(); const m = $('#modal'); if (m.hidden) return; const two = m.querySelector('.mcard .two'); if (!two) return;
    const g = document.createElement('div'); g.style.cssText = 'display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:8px';
    g.innerHTML = TOOLS.map(([id, ic, [es, en]]) => `<button class="alt" data-t11="${id}" style="padding:11px 6px;border-radius:12px;font-weight:600;font-size:13px">${ic} ${esc(T11(es, en))}</button>`).join('');
    g.onclick = e => { const b = e.target.closest('[data-t11]'); if (!b) return; m.hidden = true; TOOLS.find(x => x[0] === b.dataset.t11)[3](); };
    two.before(g);
  };
  $('#btnCmd').onclick = window.cmdOpen;
  const _rs = renderSettings;
  renderSettings = function () {
    _rs(); if (typeof setView !== 'undefined' && setView !== 'main') return;
    const g = document.createElement('div'); g.className = 'grp'; g.innerHTML = TOOLS.map(([id, ic, [es, en]]) => `<button class="item" data-s11="${id}">${ic} ${esc(T11(es, en))}</button>`).join('');
    const sb = $('#setBody'), first = sb.querySelector('.grp'); if (first) first.after(g); else sb.prepend(g);
  };
  $('#setBody').addEventListener('click', e => { const b = e.target.closest('[data-s11]'); if (!b) return; $('#setBack').click(); TOOLS.find(x => x[0] === b.dataset.s11)[3](); });
}
Object.assign(window, { nowOpen, quickOpen, briefOpen, tableroOpen, hardOpen, dupsOpen, backupOpen, quickAdd });
