import { useEffect, useMemo, useState } from 'react'
import {
  COUNTRIES, HOME, loadSnapshots, loadEstimates, latestWithDelta, crossCountry,
  money, int, momentum, margin,
} from './lib.js'

const SORTS = {
  sold7: ['Ventas 7d', (p) => p.sold7],
  momentum: ['Momentum', (p) => momentum(p)],
  sold30: ['Ventas 30d', (p) => p.sold30],
  margin: ['Margen', (p) => margin(p) ?? -1],
}

function useFavs() {
  const [favs, setFavs] = useState(() => {
    try { return JSON.parse(localStorage.getItem('wt-favs') ?? '[]') } catch { return [] }
  })
  useEffect(() => {
    try { localStorage.setItem('wt-favs', JSON.stringify(favs)) } catch { /* sin storage */ }
  }, [favs])
  const toggle = (id) => setFavs((f) => (f.includes(id) ? f.filter((x) => x !== id) : [...f, id]))
  return [favs, toggle]
}

function Card({ p, fav, onFav }) {
  const m = momentum(p)
  const mg = margin(p)
  return (
    <article className="card">
      <img src={p.image} alt="" loading="lazy" referrerPolicy="no-referrer" />
      <div className="body">
        <div className="top">
          <span className="badge">{COUNTRIES[p.country]?.flag} {p.country}</span>
          {p.src === 'trending' && <span className="badge hot">trending</span>}
          {p.isNew && <span className="badge new">nuevo</span>}
          {p.src === 'est' && <span className="badge" title={`Estimado por bajada de stock, ${p.daysCovered} días de datos`}>est. {p.confidence}</span>}
          <button className={`star ${fav ? 'on' : ''}`} onClick={onFav} aria-label="favorito">★</button>
        </div>
        <h3>{p.name}</h3>
        <div className="muted">{p.provider}{p.verified ? ' ✓' : ''} · {p.platform}</div>
        <dl>
          <div><dt>Precio</dt><dd>{money(p.price, p.country)}</dd></div>
          <div><dt>Margen</dt><dd>{mg == null ? '—' : `${Math.round(mg * 100)}%`}</dd></div>
          <div><dt>7d</dt><dd>{int(p.sold7)}</dd></div>
          <div><dt>30d</dt><dd>{int(p.sold30)}</dd></div>
          <div><dt>Momentum</dt><dd className={m >= 1.5 ? 'up' : m < 0.8 ? 'down' : ''}>{m.toFixed(2)}x</dd></div>
          <div><dt>Stock</dt><dd className={p.stock < 100 ? 'down' : ''}>{int(p.stock)}</dd></div>
        </dl>
        {p.delta7 != null && (
          <div className={`muted ${p.delta7 >= 0 ? 'up' : 'down'}`}>
            {p.delta7 >= 0 ? '▲' : '▼'} {int(Math.abs(p.delta7))} ventas 7d vs. snapshot anterior
          </div>
        )}
        <a href={p.url} target="_blank" rel="noreferrer">Ver en {p.platform} ↗</a>
      </div>
    </article>
  )
}

export default function App() {
  const [snaps, setSnaps] = useState(null)
  const [est, setEst] = useState([])
  const [err, setErr] = useState(null)
  const [tab, setTab] = useState('ranking')
  const [country, setCountry] = useState('ALL')
  const [src, setSrc] = useState('ALL')
  const [sort, setSort] = useState('sold7')
  const [q, setQ] = useState('')
  const [minStock, setMinStock] = useState(0)
  const [favs, toggleFav] = useFavs()

  useEffect(() => {
    loadSnapshots().then(setSnaps).catch((e) => setErr(String(e)))
    loadEstimates().then(setEst)
  }, [])

  const products = useMemo(() => (snaps ? [...latestWithDelta(snaps), ...est] : []), [snaps, est])
  const cross = useMemo(() => crossCountry(products), [products])

  const list = useMemo(() => {
    const f = SORTS[sort][1]
    return products
      .filter((p) => (country === 'ALL' || p.country === country))
      .filter((p) => (src === 'ALL' || p.src === src))
      .filter((p) => p.stock >= minStock)
      .filter((p) => !q || p.name.toLowerCase().includes(q.toLowerCase()))
      .filter((p) => tab !== 'favs' || favs.includes(p.id))
      .sort((a, b) => f(b) - f(a))
  }, [products, country, src, sort, q, minStock, tab, favs])

  if (err) return <p className="pad">Error cargando datos: {err}</p>
  if (!snaps) return <p className="pad">Cargando…</p>

  return (
    <div className="app">
      <header>
        <h1>Winners Tracker</h1>
        <p className="muted">
          Snapshot {snaps[snaps.length - 1].date} · {snaps.length} snapshot(s) · {products.length} productos
        </p>
        <nav>
          {[['ranking', 'Ranking'], ['cross', 'Multi-país'], ['favs', `Favoritos (${favs.length})`]].map(([k, l]) => (
            <button key={k} className={tab === k ? 'on' : ''} onClick={() => setTab(k)}>{l}</button>
          ))}
        </nav>
      </header>

      {tab !== 'cross' ? (
        <>
          <section className="filters">
            <div className="chips">
              {['ALL', ...Object.keys(COUNTRIES)].map((c) => (
                <button key={c} className={country === c ? 'on' : ''} onClick={() => setCountry(c)}>
                  {c === 'ALL' ? 'Todos' : `${COUNTRIES[c].flag} ${c}`}
                </button>
              ))}
            </div>
            <div className="row">
              <select value={src} onChange={(e) => setSrc(e.target.value)}>
                <option value="ALL">7d + trending</option>
                <option value="7d">Solo top 7d</option>
                <option value="trending">Solo trending</option>
                <option value="est">Solo Dropi (estimado)</option>
              </select>
              <select value={sort} onChange={(e) => setSort(e.target.value)}>
                {Object.entries(SORTS).map(([k, [l]]) => <option key={k} value={k}>Orden: {l}</option>)}
              </select>
              <select value={minStock} onChange={(e) => setMinStock(+e.target.value)}>
                <option value={0}>Cualquier stock</option>
                <option value={100}>Stock ≥ 100</option>
                <option value={1000}>Stock ≥ 1.000</option>
              </select>
              <input placeholder="Buscar…" value={q} onChange={(e) => setQ(e.target.value)} />
            </div>
          </section>
          {list.length === 0 && <p className="pad muted">Sin resultados.</p>}
          <div className="grid">
            {list.map((p) => (
              <Card key={p.id} p={p} fav={favs.includes(p.id)} onFav={() => toggleFav(p.id)} />
            ))}
          </div>
        </>
      ) : (
        <section className="cross">
          <p className="muted pad">
            Palabras clave que aparecen en ganadores de 2+ países. Las marcadas “Falta en {HOME}” son
            candidatas a probar en Colombia.
          </p>
          {cross.map((e) => (
            <details key={e.token} className="xrow" open={!e.inHome}>
              <summary>
                <strong>{e.token}</strong>
                <span>{e.countries.map((c) => COUNTRIES[c]?.flag).join(' ')}</span>
                <span className={`badge ${e.inHome ? '' : 'new'}`}>{e.inHome ? `Ya en ${HOME}` : `Falta en ${HOME}`}</span>
                <span className="muted">{int(e.totalSold7)} ventas 7d</span>
              </summary>
              <ul>
                {e.items.sort((a, b) => b.sold7 - a.sold7).map((p) => (
                  <li key={p.id}>
                    <img src={p.image} alt="" loading="lazy" referrerPolicy="no-referrer" />
                    <div>
                      <a href={p.url} target="_blank" rel="noreferrer">{p.name}</a>
                      <div className="muted">
                        {COUNTRIES[p.country]?.flag} {money(p.price, p.country)} · 7d {int(p.sold7)} · stock {int(p.stock)}
                      </div>
                    </div>
                  </li>
                ))}
              </ul>
            </details>
          ))}
        </section>
      )}
    </div>
  )
}
