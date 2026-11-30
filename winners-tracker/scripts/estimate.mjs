#!/usr/bin/env node
// Estima ventas de Dropi a partir de la bajada de stock entre snapshots diarios.
// Entrada : data/dropi/AAAA-MM-DD.json  -> { date, country, currency, products:[{id,name,price,suggested,stock,provider,categories,image}] }
// Salida  : public/data/dropi-estimates.json (mismo formato que los snapshots de la app)
//
// Reglas:
//  - bajada de stock entre dos snapshots = ventas estimadas (repartidas por día)
//  - subida de stock = reposición: se ignora (0 ventas ese tramo; subestima si repusieron y vendieron)
//  - bajada brusca (>40% del stock previo y >=200 uds) = posible ajuste/retiro de inventario: se excluye
import fs from 'node:fs'
import path from 'node:path'

const DIR = new URL('../data/dropi/', import.meta.url).pathname
const OUT = new URL('../public/data/dropi-estimates.json', import.meta.url).pathname
const DAY = 86400000
const ADJ_PCT = 0.4, ADJ_MIN = 200

const files = fs.readdirSync(DIR).filter((f) => /^\d{4}-\d{2}-\d{2}\.json$/.test(f)).sort()
const snaps = files.map((f) => JSON.parse(fs.readFileSync(path.join(DIR, f), 'utf8')))
if (snaps.length === 0) { console.error('Sin snapshots en data/dropi/'); process.exit(1) }

const t = (s) => Date.parse(s.date + 'T00:00:00Z')
const lastDate = t(snaps.at(-1))
const series = new Map() // id -> [{t,stock}] + último registro
for (const s of snaps)
  for (const p of s.products) {
    if (!series.has(p.id)) series.set(p.id, { pts: [], last: p })
    const e = series.get(p.id)
    e.pts.push({ t: t(s), stock: p.stock })
    e.last = p
  }

// Ventas estimadas en la ventana (días) terminando en el último snapshot.
function soldIn(pts, days) {
  const from = lastDate - days * DAY
  let sold = 0, covered = 0, flagged = 0
  for (let i = 1; i < pts.length; i++) {
    const a = pts[i - 1], b = pts[i]
    if (b.t <= from) continue
    const span = (b.t - Math.max(a.t, from)) / DAY
    const drop = a.stock - b.stock
    if (drop <= 0) { covered += span; continue } // reposición o sin cambio
    if (a.stock > 0 && drop / a.stock > ADJ_PCT && drop >= ADJ_MIN) { flagged++; continue }
    const frac = (b.t - Math.max(a.t, from)) / (b.t - a.t)
    sold += drop * frac
    covered += span
  }
  return { sold, covered, flagged }
}

const products = []
for (const [id, { pts, last }] of series) {
  if (pts.at(-1).t !== lastDate) continue // ya no aparece en el último snapshot
  if (pts.length < 2) continue // hace falta historial
  const w7 = soldIn(pts, 7), w30 = soldIn(pts, 30)
  if (w7.covered <= 0) continue
  const sold7 = (w7.sold / w7.covered) * 7
  const sold30 = w30.covered > 0 ? (w30.sold / w30.covered) * 30 : sold7 * (30 / 7)
  const conf = w7.covered >= 7 ? 'alta' : w7.covered >= 3 ? 'media' : 'baja'
  products.push({
    id: `dropi-${id}`, name: last.name, country: snaps.at(-1).country ?? 'CO', platform: 'DROPI',
    src: 'est', price: last.price, suggested: last.suggested ?? null, stock: last.stock,
    sold7: Math.round(sold7), sold30: Math.round(sold30), soldTotal: null,
    provider: last.provider ?? '', verified: false, categories: last.categories ?? [], also: [],
    url: last.url ?? '', image: last.image ?? '',
    confidence: conf, daysCovered: Math.round(w7.covered * 10) / 10, adjustmentsSkipped: w7.flagged,
  })
}
products.sort((a, b) => b.sold7 - a.sold7)
fs.writeFileSync(OUT, JSON.stringify({ date: snaps.at(-1).date, source: 'Estimado: bajada de stock en Dropi', products }, null, 1))
console.log(`${products.length} productos estimados con ${snaps.length} snapshot(s) -> ${OUT}`)
