export const COUNTRIES = {
  CO: { name: 'Colombia', flag: '🇨🇴', currency: 'COP' },
  MX: { name: 'México', flag: '🇲🇽', currency: 'MXN' },
  PE: { name: 'Perú', flag: '🇵🇪', currency: 'PEN' },
  EC: { name: 'Ecuador', flag: '🇪🇨', currency: 'USD' },
  CL: { name: 'Chile', flag: '🇨🇱', currency: 'CLP' },
}
export const HOME = 'CO'

export async function loadSnapshots() {
  const base = import.meta.env.BASE_URL
  const idx = await (await fetch(`${base}data/index.json`)).json()
  const dates = [...idx.dates].sort()
  const snaps = await Promise.all(
    dates.map(async (d) => (await fetch(`${base}data/snapshots/${d}.json`)).json()),
  )
  return snaps
}

export async function loadEstimates() {
  try {
    const r = await fetch(`${import.meta.env.BASE_URL}data/dropi-estimates.json`)
    return r.ok ? (await r.json()).products : []
  } catch { return [] }
}

export const money = (n, country) => {
  if (n == null) return '—'
  const cur = COUNTRIES[country]?.currency ?? 'USD'
  return new Intl.NumberFormat('es-CO', {
    style: 'currency',
    currency: cur,
    maximumFractionDigits: cur === 'USD' || cur === 'PEN' || cur === 'MXN' ? 2 : 0,
  }).format(n)
}
export const int = (n) => new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0 }).format(n)

// Momentum: ventas de 7d vs. el ritmo semanal medio de los últimos 30d.
// >1 = acelerando, <1 = frenando.
export const momentum = (p) => (p.sold30 > 0 ? p.sold7 / ((p.sold30 / 30) * 7) : 0)

// Margen bruto sugerido. Algunos proveedores dejan el sugerido en 1 o 30 (valor basura);
// solo lo contamos si es mayor que el precio.
export const margin = (p) =>
  p.suggested && p.suggested > p.price ? (p.suggested - p.price) / p.suggested : null

// ---------- señales multi-país ----------
const STOP = new Set(
  'para sin con los las del una por todo todos unidades unidad frasco caja envio mano tipo años año gen ml caps colores varios clima perfecto hogar'.split(' '),
)
const SYN = {
  colageno: 'collagen',
  navideno: 'navidad',
  navidena: 'navidad',
  navidenas: 'navidad',
  navidad: 'navidad',
  gafas: 'lentes',
  lente: 'lentes',
  linf: 'linfatico',
  linfatica: 'linfatico',
  mayverr: 'maya verra',
  mayverra: 'maya verra',
}
const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase()

export function tokens(name) {
  const out = new Set()
  for (let w of norm(name).split(/[^a-z0-9]+/)) {
    if (w.length < 5 || STOP.has(w) || /^\d+$/.test(w)) continue
    out.add(SYN[w] ?? w)
  }
  return [...out]
}

export function crossCountry(products) {
  const map = new Map()
  for (const p of products) {
    for (const t of tokens(p.name)) {
      if (!map.has(t)) map.set(t, { token: t, countries: new Set(), items: [] })
      const e = map.get(t)
      e.countries.add(p.country)
      e.items.push(p)
    }
  }
  return [...map.values()]
    .filter((e) => e.countries.size >= 2)
    .map((e) => ({
      ...e,
      countries: [...e.countries],
      totalSold7: e.items.reduce((s, p) => s + p.sold7, 0),
      inHome: e.countries.has(HOME),
    }))
    .sort((a, b) => b.countries.length - a.countries.length || b.totalSold7 - a.totalSold7)
}

// Combina snapshots: último estado de cada producto + variación vs. el snapshot anterior.
export function latestWithDelta(snaps) {
  const last = snaps[snaps.length - 1]
  const prev = snaps.length > 1 ? snaps[snaps.length - 2] : null
  const prevMap = new Map((prev?.products ?? []).map((p) => [p.id, p]))
  const history = new Map()
  for (const s of snaps)
    for (const p of s.products) {
      if (!history.has(p.id)) history.set(p.id, [])
      history.get(p.id).push({ date: s.date, sold7: p.sold7, stock: p.stock })
    }
  // un mismo producto puede venir por '7d' y 'trending': nos quedamos con una fila
  const seen = new Map()
  for (const p of last.products) if (!seen.has(p.id)) seen.set(p.id, p)
  return [...seen.values()].map((p) => ({
    ...p,
    isNew: prev ? !prevMap.has(p.id) : false,
    delta7: prevMap.has(p.id) ? p.sold7 - prevMap.get(p.id).sold7 : null,
    history: history.get(p.id),
  }))
}
