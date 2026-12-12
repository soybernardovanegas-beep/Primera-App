# Versión web (sin instalar el APK)

Es una sola página, `web/index.html`, sin dependencias. Corre en el navegador (Chrome o Edge recomendados, en computador): los videos **no se suben a ningún servidor**.

## Qué hace
- Abrir varios videos (arrastrar o botón), reproducir, dividir, duplicar, eliminar, deshacer/rehacer.
- Velocidad por corte o para todos (incluye 1.2x). Brillo, contraste, saturación y zoom a la imagen.
- Subtítulos: importar/exportar SRT, escribir a mano, **generar con IA** (por tramos de 5 min, con tu servidor), acortar líneas, diccionario de correcciones.
- Menú de forma y tamaño: tamaño 30–130, rectángulo / redondeado / sin fondo con sombra, 4 letras, colores, opacidad, posición, «Estilo podcast».
- Exportar: «Probar 10 s» y exportación completa (MP4 si el navegador lo permite; si no, WebM).

## Diferencias con la app de Android
- La exportación **se graba en tiempo real**: un video de 16 min tarda unos 16 min y la pestaña debe quedarse abierta y a la vista.
- No tiene: quitar silencios, estabilización, música ni voz en off, fundidos, plantillas ni guardado de proyectos.
- La letra es la del sistema del computador (Arial Black, Georgia…), no la de Android.
- Un video muy grande puede agotar la memoria del navegador, sobre todo al generar subtítulos (se decodifica el audio completo).

## Publicarla en Render (sitio estático, gratis)
1. Render → **New +** → **Static Site** → repositorio `Primera-App`, rama `claude/sweet-galileo-o29dg8`.
2. **Root Directory:** `video-ai-studio/web`. **Build Command:** déjalo vacío (o `echo ok`). **Publish Directory:** `.`
3. Crear. Render te da una dirección `https://…onrender.com`: ese es tu editor web.
4. Para la IA: en el servicio **video-ai-backend** (Environment) agrega `ALLOWED_ORIGINS` con la dirección del editor web (ej. `https://mi-editor.onrender.com`, sin barra final) y espera el redespliegue. Luego, en la web, toca **Servicio** y pon la dirección del backend y tu código.

El código de acceso se guarda en el almacenamiento del navegador de cada persona. No lo compartas por chat.

## Reels y música en la web
- **Mi música:** sube canciones (se guardan en este navegador, IndexedDB) y márcales el estilo. Usa solo música que puedas usar comercialmente.
- **Reels de los mejores momentos:** la IA lee el texto de los subtítulos (`/reels`; si faltan, los genera antes) y propone tramos; la música la elige `/music` entre tus canciones (solo nombres/estilos/duraciones, nunca el audio).
- Al exportar un reel: título como gancho los primeros 3 s, música a 25 % con entrada de 0,8 s y salida de 1,5 s, y salta la intro de la canción si queda canción suficiente.
- Como todo el editor web, se graba en tiempo real. "Exportar todos" descarga los reels uno tras otro (el navegador puede pedir permiso para descargas múltiples).
- Probado con Chromium sin cabeza y un servicio simulado: la mezcla, los fundidos y el título se verificaron en el archivo exportado. No probado con Gemini real ni en Safari/Firefox.
