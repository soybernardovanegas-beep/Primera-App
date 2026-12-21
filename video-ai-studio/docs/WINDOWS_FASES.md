# Video AI Studio para Windows 10/11 — fases

Proyecto: `video-ai-studio/desktop/` (Kotlin + Compose Desktop). Comparte sin copiar el código de `core`, `projects` y `ai-engine` de la app de Android (misma línea de tiempo, mismo formato de proyecto, mismo cliente del backend).

## Estado honesto
- Compila en Linux y las pantallas se dibujaron en pruebas sin ventana (capturas); **nunca se ejecutó en Windows**. El instalador `.msi/.exe` se genera en GitHub Actions (`windows-desktop.yml`, runner Windows), no aquí.
- Necesita FFmpeg/FFprobe (no se descarga solo): carpeta en Ajustes, `%APPDATA%\VideoAIStudio\ffmpeg` o PATH.

## Fase 1 (hecha)
Interfaz Fluent (barra superior, menú lateral contraíble, tarjetas, panel derecho, tema oscuro/claro, tooltips, atajos Ctrl+S/Z/Y/N/O/B, adaptable 900 px+). Inicio, Proyectos (buscar, duplicar, marcar, eliminar, importar JSON de Android), Editor (cuadro por cuadro vía FFmpeg, línea de tiempo, clips: orden/duplicar/dividir/velocidad/volumen/ubicar video, subtítulos: editar/tiempos/SRT/desfase/ocultar, estilo con animaciones, textos), IA (estado y uso del servicio), Ajustes. Autoguardado cada 60 s.

## Fase 2a (hecha): exportar con FFmpeg
Botón «Exportar» → MP4 vertical/horizontal/cuadrado con recorte, velocidad, volumen, silencio, fundidos, ajuste (barras), subtítulos animados (forma, colores, palabras clave, animaciones) y textos vía ASS, y pistas de música/voz con volumen, inicio y fundidos. Con avance y cancelar. Probado con videos reales de prueba en Linux (duración, resolución, imagen revisada); no en Windows. Fuentes: usa Segoe UI/Arial/Georgia de Windows. Faltan: color/FX, zoom y encuadre, imágenes IA, bajar música con voz, exportar en partes para videos muy largos.

## Fase 2b (hecha): IA y vista previa con audio
- «Generar con IA» (pestaña Subtítulos): FFmpeg saca el audio (mono, por partes de 2 min), solo el audio viaja al servicio, cada parte queda guardada y si falla continúa desde ahí; reintenta si el servicio está ocupado; divide frases largas. Probado con un servicio simulado y audio real (partes, reanudación, desfase de tiempos). **No probado con Gemini/Groq reales.** Diferencia con Android: no ajusta los tiempos a los silencios de la voz.
- «Ver con audio»: genera un borrador a media resolución y lo abre en tu reproductor de Windows (con audio, subtítulos y música). No es reproducción dentro de la ventana.

## Fase 2c (hecha): reels
Pestaña «Reels»: la IA propone tramos a partir del TEXTO de los subtítulos (cantidad 3/5/8, 30/45/60 s); eliges y se crean proyectos verticales («Reel N – título») con subtítulos del tramo, encuadre lleno y título como gancho. Botón por clip «Crear reel con este clip». Probado el recorte del tramo (pruebas); la llamada a la IA no se probó con el servicio real. No centra a la persona (sin detección de caras) ni elige música.

## Fase 2d (hecha): color, encuadre y movimiento
Pestaña «Color»: brillo, contraste, saturación, temperatura, filtros (B/N, cálido, frío), zoom fijo con desplazamiento, posición de la persona para reels, ver todo el cuadro (barras), zoom lento, entradas/salidas suaves, girar y espejo; por clip o a todos. Se aplican en «Ver con audio» y al exportar (FFmpeg `eq`, `colorbalance`, `crop`, `zoompan`, `fade`). Probado que FFmpeg exporta un clip con todos esos efectos a la vez; la fidelidad visual contra Android no se comparó, y el cuadro de la ventana todavía no muestra el color.

## Fase 2e (hecha): audio, imágenes IA, asistente
- Pestaña «Audio»: agregar música o voz (archivos tuyos; no se descarga nada), volumen, inicio, fundidos y «bajar la música cuando hay voz» (FFmpeg `sidechaincompress`).
- Pestaña «Imágenes»: genera con IA (1:1, 16:9, 21:9), las coloca en la posición actual, tiempos/tamaño/altura editables; se ven en la ventana y en la exportación (sin esquinas redondeadas al exportar).
- Pestaña «Asistente»: plan en lenguaje natural (velocidad, volumen, silenciar, duración, formato, estilo de subtítulos, textos, subtítulos, quitar silencios con `silencedetect`). Muestra el plan y pide aplicar; se deshace paso a paso.
- Probado con FFmpeg real: exportación con imagen + música con ducking + todos los efectos, y detección de silencios. Las llamadas a IA (imagen, asistente) no se probaron con el servicio real.

## Fase 2f (hecha): reproducción en la ventana y estabilización
- Botón ▶ del editor: reproduce dentro de la ventana con audio (FFmpeg decodifica el audio de los clips y suena por Java Sound; la imagen se refresca unas ~8 veces por segundo, sin color/efectos, para mantener el ritmo). Probado: el audio de la línea de tiempo sale de FFmpeg con el tamaño exacto esperado; **no se pudo oír ni medir la sincronía (no hay tarjeta de sonido en el entorno de pruebas)**.
- «Estabilizar al exportar» (pestaña Color): FFmpeg `vidstabdetect` + `vidstabtransform` por clip. Probado exportando con un clip estabilizado. Requiere un FFmpeg con vidstab (la build «full» de gyan.dev lo trae); si no lo trae, el clip sale sin estabilizar. En Android, un proyecto marcado así aparece como «Estabilización aplicada» con 8 % de zoom y sin corrección (no la recalcula).

## Fase 2g (hecha): exportar en partes
Videos de más de 6 min con 2 o más clips se exportan por partes de ~3 min (cortes solo entre clips; subtítulos, textos, imágenes y música se reparten por parte) y se unen sin recodificar (`concat`). Cada parte queda guardada en `%APPDATA%\VideoAIStudio\export_partes`; si falla o cancelas, al volver a exportar se retoman. Probado con FFmpeg real y umbrales pequeños (3 partes, fallo en la última, reanudación y unión, duración 15 s correcta). No probado con un video real de 15+ minutos; el audio puede tener un pequeño clic en las uniones.

## Pendiente / decisiones
- Voz con IA (texto a voz): no hecha (el servicio no la ofrece hoy).
- Quitar silencios no vuelve a calcular los subtítulos ya hechos.

Reproducción dentro de la ventana · asistente · música/voz · estabilización/color/FX · imágenes IA.
Mientras tanto, exporta desde Android: los proyectos son compatibles.

## Fase 3 (hecha): 10 mejoras
1. **Línea de tiempo con miniaturas y onda de audio** (FFmpeg: un cuadro por clip y picos de volumen cada 50 ms).
2. **Arrastrar clips para reordenar y sus bordes para recortar** (se aplica al soltar; se deshace con Ctrl+Z).
3. **Cola de exportación en segundo plano** (página «Exportaciones»: de a uno, con avance, cancelar y abrir carpeta; usa partes para videos largos).
4. **Exportar todos los reels** (Proyectos → botón; una carpeta, verticales, nombres ordenados).
5. **Plantilla de anuncio** (pestaña «Anuncio»): gancho / oferta / llamado con textos que escribe el usuario dentro de las zonas seguras, y zonas seguras sombreadas en la vista previa.
6. **Mejorar iluminación automáticamente** (pestaña Color): mide brillo, contraste y color con `signalstats` y propone los ajustes (editables).
7. **Fondo difuminado** en lugar de barras negras (opción en Exportar y Ajustes).
8. **Ajuste fino de subtítulos sobre la onda de audio** (arrastrar inicio y fin del subtítulo seleccionado).
9. **Lote**: varios videos → (silencios, subtítulos con IA, estilo del proyecto) → cola de exportación.
10. **Copias y recuperación**: últimas 20 versiones por proyecto (Info → Restaurar), copia a una carpeta elegida al guardar, y recuperación tras un cierre inesperado (guarda cada 20 s lo no guardado y ofrece recuperarlo al abrir).

Probado con FFmpeg real: ondas, estadísticas, recorte de silencios, exportación con fondo difuminado, cola secuencial, versiones/recuperación/copias, plantilla. **No probado** (necesita ratón/pantalla real): el arrastre en la línea de tiempo y en la onda del subtítulo, ni nada en Windows. La IA del lote reutiliza la de subtítulos (probada con servicio simulado).

## Fase 4 (10 mejoras más)

1. **Atajos**: Espacio/K play-pausa, J/L ∓5 s, ←/→ un cuadro (Shift = 1 s), S dividir, I/O recortar inicio/final hasta el cursor, Supr eliminar clip, Inicio/Fin. No se activan mientras escribes en un campo.
2. **Capas de video** (pestaña «Capas»): video superpuesto con tiempo, posición, tamaño, volumen. En la ventana se ve un recuadro; el video real sale al exportar.
3. **Transiciones** (pestaña Clips): fundido a negro o zoom entre clips. No son fundidos cruzados.
4. **Quitar fondo de color** (Color) y **centrar persona** (aproximado: color de piel, no es detección de rostros).
5. **Biblioteca** de recursos (no copia archivos, recuerda su ubicación).
6. **Paquetes de estilo** guardados (subtítulos + encuadre + formato).
7. **Logo / marca de agua** (Ajustes): esquina, tamaño, opacidad.
8. **Grabar voz** con micrófono, cuenta regresiva, limpieza de ruido y volumen.
9. **Comparar versiones** de dos proyectos lado a lado, con video lado a lado y audio A/B.
10. **Exportar para plataforma**: resumen previo con advertencias (duración recomendada orientativa, zonas seguras, sonido) y botón para abrir la web de la plataforma (tú inicias sesión; no hay subida directa). Copia opcional a otra carpeta.

**Qué se probó:** compilación, pruebas automáticas (exportación real con FFmpeg de capa, quitar fondo y logo, JSON, resumen, denoise) y capturas. **Qué NO:** Windows real, micrófono, audio, arrastre con mouse, atajos con teclado físico.
**Compatibilidad:** Android ignora capas y quitar fondo, y las pierde si vuelve a guardar un proyecto de escritorio.

## Fase 5 (10 mejoras más)

1. **Vista previa liviana:** por cada video se crea en segundo plano una copia de 360 p sin audio (carpeta `proxy`); la ventana saca los cuadros de ahí. La exportación usa siempre el original. Se puede apagar en Ajustes.
2. **Efectos visibles en el cuadro:** color, espejo, zoom, quitar fondo y fundidos (oscurece el cuadro). Opción «Ver efectos en el cuadro». No muestra giro/ajuste de barras ni las capas de video (siguen como recuadro).
3. **Selección múltiple** en Clips: velocidad, silenciar, mover al inicio/final y eliminar en grupo.
4. **Marcadores** (tecla M): saltar a ellos, cortar el video en cada uno; se ven en la línea de tiempo.
5. **Armar anuncio** (pestaña Anuncio): gancho, precios, combos, cierre. El ahorro se calcula; si un combo no es más barato no se afirma ahorro; lo vacío no se muestra.
6. **Variantes A/B:** un gancho por línea (y orden de escenas rotado, el primer clip se queda); salen a la cola como `AD1-angulo-gancho.mp4`.
7. **Revisión a fondo** en el diálogo de exportar: archivos perdidos, clips muy cortos, subtítulos rápidos/largos/superpuestos, textos largos o fuera de zona segura, sin sonido, volumen muy bajo o que satura.
8. **Hoja de contacto** (página Exportaciones): un cuadro de cada video terminado, en un PNG.
9. **Copiar y pegar estilo** (Color): color, encuadre, zoom y efectos a los clips elegidos o a todos.
10. **Rampa de velocidad** (Clips): lento→rápido o rápido→lento dividiendo el clip en 6 tramos (cambios por escalones, no continuos).

**Probado:** pruebas automáticas (lógica, JSON, copia liviana, cuadro con quitar fondo, volumen y hoja con FFmpeg real). **No probado:** Windows real, mouse/teclado físico, rendimiento con videos largos. **Android:** ignora los marcadores y los pierde si guarda un proyecto de escritorio.
