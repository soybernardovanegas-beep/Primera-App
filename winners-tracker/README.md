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
