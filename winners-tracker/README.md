# Winners Tracker

Dashboard web propio para rastrear productos ganadores (dropshipping COD) en varios países,
con datos de Dropkiller. Sin backend: lee snapshots JSON estáticos.

## Funciones
- **Ranking**: filtra por país, fuente (top 7d / trending), stock; ordena por ventas 7d, momentum o margen.
- **Momentum** = ventas 7d ÷ ritmo semanal medio de 30d (>1.5x = acelerando).
- **Multi-país**: palabras clave presentes en ganadores de 2+ países; marca “Falta en CO” = candidatos a probar en Colombia.
- **Favoritos** (guardados en el navegador) y variación vs. el snapshot anterior (aparece desde el 2º snapshot).

## Correr
```bash
npm install
npm run dev      # desarrollo
npm run build    # genera dist/ (publicable en Netlify/Vercel/GitHub Pages)
```

## Actualizar datos
Cada día se agrega `public/data/snapshots/AAAA-MM-DD.json` y se añade la fecha a `public/data/index.json`.
El formato está en el snapshot de ejemplo. Los datos se obtienen con el MCP de Dropkiller
(`find_winning_products`, ventanas `7d` y `trending`, por país) — Claude puede generar el snapshot del día.

## Estimador propio basado en Dropi (sin Dropkiller)
- `data/dropi/AAAA-MM-DD.json`: stock diario de la lista de seguimiento (`data/watchlist.json`).
  En productos variables, `stock` = suma de las variaciones (el de nivel superior viene en 0).
- `node scripts/estimate.mjs` → genera `public/data/dropi-estimates.json` (ventas 7d/30d estimadas por bajada de stock).
  Ignora reposiciones y marca como ajuste las bajadas >40% del stock (≥200 uds). Necesita ≥2 snapshots.
- La app lo muestra con la fuente “Solo Dropi (estimado)” y una etiqueta de confianza (baja <3 días, media <7, alta ≥7).
- Limitación: proveedores que dejan stock “fantasma” (p. ej. 9.999 por variación) dan estimaciones poco fiables.
