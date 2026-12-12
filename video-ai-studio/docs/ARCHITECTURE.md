# Video AI Studio: arquitectura

Estado: **Fase 1 compila y sus 2 pruebas unitarias pasan** (APK debug generado). No se ha probado en un teléfono ni emulador.
Nada de esto se debe dar por funcionando hasta compilarlo y probarlo en un teléfono.

## Capas y módulos

```
app            UI (Compose), navegación, ViewModels. Solo ensambla.
design-system  Tema oscuro (carbón/grafito, violeta, azul eléctrico), formas redondeadas.
core           Modelos puros: MediaAsset, Timeline/TimelineClip, TimelineOps (cortar, dividir, duplicar, mover, velocidad...), History (deshacer/rehacer).
media-import   Importa videos con el selector del sistema (SAF) y lee metadatos. No carga el video en memoria.
audio-engine   Detector de silencios, ajuste de tiempos de subtítulos a la voz (CueAligner), decodificación a PCM, limpieza de audio (paso-alto + reducción de ruido espectral + nivelado) y escritura WAV. El DSP es Kotlin puro y tiene pruebas.
ai-engine      Cliente HTTP del servicio de transcripción propio (nunca habla con Gemini directo: la clave no va en el APK).
projects       Proyectos como JSON (un archivo por proyecto, escritura atómica): guardar, abrir, duplicar, renombrar, eliminar. Autoguardado y recuperación de sesión desde la app.
video-engine   Exportación (incluye textos y subtítulos quemados) con Media3 Transformer: MP4 H.264/AAC con recorte, velocidad, volumen, audio de reemplazo; extracción de audio M4A.
```

Regla de dependencias: `app → {design-system, media-import, core}`, `media-import → core`.
El motor de edición (modelo de timeline + exportación) vivirá en módulos sin UI.

### Módulos previstos (aún no creados)
| Módulo | Fase | Contenido |
|---|---|---|
| projects | 2 | Room, autoguardado, recuperación |
| video-engine / export-engine | 2 | Media3 Transformer: cortes, unión, texto, MP4 H.264/H.265 |
| timeline-editor | 2 | Modelo y UI de timeline, undo/redo |
| audio-engine | 2 | Música, voz en off, fundidos |
| ai-engine / subtitles | 3 | Transcripción, silencios, asistente; vía backend propio |
| templates | 4 | Plantillas por red social |
| authentication / monetization | 5 | Cuentas, Google Play Billing con validación en servidor |

## Decisiones

- **Sin permisos de almacenamiento:** `OpenMultipleDocuments` + permiso persistente sobre el Uri.
- **Sin Hilt aún:** con 4 módulos y un ViewModel la inyección manual alcanza. Se añade con Room (Fase 2) si hace falta.
- **Media3** (ExoPlayer para vista previa; Transformer para exportar) en lugar de FFmpeg: usa codecs por hardware y no arrastra GPL. FFmpeg solo si una operación no existe en Media3.
- **IA y claves:** nunca llaves API en el APK. Backend propio como intermediario; avisar y pedir consentimiento antes de subir un video.
- **Música:** solo importada por el usuario o con licencia verificable; no se incluye música comercial.

## Estado

**Fase 1** (verificada: compila): navegación, tema, importar videos con metadatos.

**Fase 2** (compila; 30 pruebas unitarias de lógica pasan; **ninguna función de video/audio se ha probado en un teléfono**):
- Timeline: dividir, recortar, duplicar, eliminar, mover, velocidad 0,25–4x, volumen, silenciar, deshacer/rehacer, zoom.
- Vista previa con ExoPlayer que sigue el cabezal, con la proporción del formato elegido.
- **Texto en pantalla:** varios textos con inicio/fin, tamaño, estilo (amarillo, rojo, negro, blanco) y posición limitada a la zona segura. Se quema en el MP4 con Media3 OverlayEffect.
- **Música y voz en off:** pistas de audio con volumen; la música se importa (sin biblioteca incluida); la voz se graba desde el cabezal.
- **Audio:** extraer M4A o WAV; limpiar en el teléfono; usar audio mejorado externo (p. ej. Adobe Podcast).
- **Exportar** MP4 H.264/AAC 720p/1080p vertical o 1080p horizontal, con progreso, cancelación y control de espacio.
- **Proyectos:** autoguardado (800 ms tras el último cambio), abrir al iniciar el más reciente, duplicar, renombrar, eliminar (borra también los audios propios no usados por otros proyectos).

**Fase 3, parte 1** (compila; 55 pruebas pasan; **sin probar en teléfono**):
- **Eliminar silencios** (en el teléfono): analiza, muestra cuánto quitaría y solo aplica si el usuario aprueba; se puede deshacer. Reubica subtítulos, textos y pistas tras los cortes. Si no hay voz clara frente al fondo, no toca nada.
- **Subtítulos:** generar con IA (vía `backend/`), importar/exportar SRT, editar texto y tiempos, estilo y posición, quemados en el MP4 con un solo overlay.
- **Ajuste a la voz:** los modelos aciertan el texto pero fallan los tiempos; `CueAligner` los acerca al arranque/fin real de la voz.
- **Backend** (`backend/`): Node sin dependencias; la clave de Gemini solo existe ahí. Probado de punta a punta con audio real (ver README).

**Fase 3, parte 2** (compila; 66 pruebas Android + 8 de Node pasan; **sin probar en teléfono**):
- Asistente por instrucciones: el servicio (`/assistant`, Gemini 3.5 Flash) devuelve un plan de una lista CERRADA de acciones (quitar silencios, subtítulos, velocidad, volumen, silenciar original, recortar a N s, formato, estilo de subtítulos, texto). La app vuelve a validar y acotar cada valor (`AssistantParser`), muestra el plan, deja quitar pasos, y lo ejecuta solo tras aprobación (con aviso de consentimiento si incluye subtítulos, porque envía el audio). Lo que no puede hacer se lista como "no puedo hacer esto todavía".
- Solo viaja el texto de la instrucción y metadatos (duración, nº de clips); nunca video ni audio, salvo la transcripción ya consentida.
- Generador de contenido (`/generate`): ganchos, guion, CTAs, textos en pantalla, títulos, descripción y hashtags, con aviso de revisar (el modelo puede ampliar datos como "en Colombia" → "toda Colombia").
- Probado en vivo contra Gemini: plan correcto, rechazo de una acción inyectada (`delete_project`), honestidad con lo no soportado. NO probado: ejecutar el plan sobre video real en un teléfono.

**Pendiente de la Fase 3:** edición automática (escenas, mejores momentos, música), subtítulos animados / palabras resaltadas, detección de idioma, mejora de video.

**Pendiente de la Fase 2:** reproducir al revés, fundidos de audio, grabar video con la cámara.

## Límites conocidos
- **Transcripción:** el texto fue correcto en la prueba, pero los tiempos del modelo fallaron entre 180 y 690 ms. `CueAligner` los corrige solo si hay silencio sostenido (≥160 ms) junto al borde; entre frases pegadas se queda con el tiempo del modelo. Medido sobre un audio sintético de 14 s; falta probar con voz humana y ruido real. Máx. ~14 min de audio por envío.
- **Silencios:** probado con señales sintéticas y voz sintética; no con voz humana real con ruido ambiente. Si cortan de más o de menos, ajusta la sensibilidad.
- La app envía **solo el audio** y únicamente tras un diálogo de confirmación. El código del servicio (`APP_TOKEN`) es un secreto compartido adecuado para uso personal, no para publicar la app.
- **MP3 no se genera.** Android no trae codificador MP3 y FFmpeg/LAME añaden licencia GPL y ~20 MB. Se exporta M4A (AAC) o WAV.
- La limpieza de audio es **sustracción espectral**: reduce ruido de fondo *constante* (ventilador, siseo, zumbido). No separa voces ni quita ruidos que cambian (tráfico, música). No es comparable a Adobe Podcast, que usa IA en la nube.
- El audio mejorado externo debe venir del **audio extraído de este mismo video** (misma duración) para quedar sincronizado. Si cambias cortes después de extraer, hay que extraer de nuevo.
- La vista previa del audio de reemplazo se sincroniza de forma aproximada; la exportación es exacta.
- La barra de la timeline no se desplaza sola mientras reproduce.
- **Texto:** el tamaño del texto exportado depende de cómo Media3 escala los overlays; se calculó en píxeles proporcionales a 1080 px de ancho pero **no se ha verificado visualmente**. Si sale más grande o chico que en la vista previa, hay que ajustar la escala en `TimedText`.
- Las pistas de música no se repiten: terminan donde termina el archivo.
- Los videos se guardan como referencia (no se copian). Si el sistema retira el permiso del archivo o lo borras, el proyecto lo pedirá de nuevo.

## Compilar
Requiere JDK 17 y Android SDK 35 (wrapper de Gradle 8.10.2 incluido):
```
cd video-ai-studio
./gradlew :core:testDebugUnitTest :app:assembleDebug
```

## Fase 4, parte 1 (compila; 71 pruebas pasan; **sin probar en teléfono**)
- **Color por clip** (brillo, contraste, saturación, filtros B/N, cálido, frío) con efectos de Media3 (`ColorEffects`), en exportación y en la vista previa. "Aplicar a todos" y "Restablecer". Se guarda en el proyecto (los proyectos viejos abren sin color).
  - La vista previa cambia los efectos del reproductor al cambiar de clip o de ajuste; ExoPlayer no admite efectos por clip, así que esto es lo menos probado: si falla, la exportación es la referencia.
  - Los valores de los filtros cálido/frío son ajustes simples de rojo/azul, no LUTs profesionales.
- **Plantillas** (`Templates`): "Anuncio con oferta", "Solo gancho", "Demostración limpia". Son recetas sobre TU video (textos en zona segura, estilo de subtítulos, formato). Piden los textos al usuario; no traen medios, música ni textos de ejemplo. Probadas en pruebas unitarias, no sobre video real.
- **No hecho en la Fase 4:** estabilización (Media3 no la incluye; haría falta un algoritmo propio o una librería), efectos/transiciones, selección de plantillas por red social, plantillas guardadas por el usuario.

## Fase 4, parte 2 (compila; 74 pruebas pasan; **sin probar en teléfono**)
- **Entrada/salida y zoom por clip** (`ClipFx`): aparecer desde negro, desaparecer a negro (0,3–1 s) y zoom lento hasta 110–135 %. La matemática (`FxMath`) está probada con pruebas unitarias; los efectos de Media3 (`RgbMatrix`, `MatrixTransformation`) NO se han visto renderizados. Riesgo conocido: no verifiqué que el tiempo que Media3 entrega a estos efectos sea relativo al inicio de cada clip (lo supongo); si no lo fuera, los fundidos saldrían mal.
- Solo en exportación; la vista previa no los muestra (el panel lo dice).
- **Sigue sin hacerse en la Fase 4:** estabilización, transiciones entre clips (fundido cruzado: Media3 1.5.1 no lo trae), fundidos de audio, plantillas por red social y plantillas guardadas por el usuario.

## Fase 5 (parcial)
Hecho: límites por persona en el servidor, build de lanzamiento reducido y firmable, borrador de privacidad. Pendiente y por qué: ver `docs/LANZAMIENTO.md` (cuentas, cobros, analítica y publicación necesitan decisiones y cuentas del dueño).

## Fase 3, parte 3 (compila; 83 pruebas Android + 14 de Node pasan; **sin probar en teléfono**)
- **Edición automática SIN IA en la nube** (`AutoEdit`, todo en el teléfono, con propuesta que el usuario aprueba): dividir por escenas, resumen de mejores momentos (15–60 s) y mejora automática de color. Son heurísticas sobre miniaturas 32×18 (una cada ≥0,5 s), volumen y brillo; no entienden el contenido. La lógica está probada con datos sintéticos (8 pruebas); **`FrameSampler` (extraer fotogramas con `MediaMetadataRetriever`) y los umbrales con video real no se han probado**: los umbrales (cambio de escena ≥0,10 de diferencia media y 4×MAD) son un primer ajuste y habrá que calibrarlos con videos reales. Precisión de los cortes ≈ ±0,25 s; tarda del orden de décimas de segundo por muestra.
- **Detección de idioma** de la transcripción ("Detectar" en el diálogo de subtítulos): probado en vivo con voz sintética en inglés (transcribió bien) y, para contrastar, con idioma fijo "es" sobre ese mismo audio devolvió vacío. Si no sabes el idioma, usa "Detectar". No se probó con audio humano real ni con idiomas mezclados.
- **No hecho:** música sugerida (no hay música libre incluida; el usuario debe traer la suya), subtítulos animados palabra por palabra (Gemini no da tiempos por palabra fiables; repartirlos por proporción de letras sería inventar precisión), mejora de video (estabilización, aumento de resolución).

## Fase 4, parte 3 (compila; 91 pruebas pasan; **sin probar en teléfono**)
- **Fundidos de audio** (`FadeAudioProcessor`): los fundidos de entrada/salida de un clip también suben/bajan su audio (PCM 16 bits). Probado con buffers sintéticos (independiente del tamaño de bloque, estéreo, reinicio); no escuchado en un video real, y se oye solo al exportar.
- **Plantilla "YouTube horizontal con título"** (formato 1080p horizontal).
- **Mis plantillas** (`Templates.capture/applyUser`, `TemplateStore`): guarda los textos (posición, color, tamaño, tiempos desde el inicio o desde el final) y el estilo de subtítulos del video abierto; al usarla escribes textos nuevos y se adapta a la duración del otro video. Se guardan en un archivo del teléfono; un archivo o entrada dañada se ignora.
- **Sigue sin hacerse:** estabilización de video, transición de fundido cruzado real entre clips (con los fundidos a negro de cada clip se logra un "fundido por negro", no un cruce), plantillas con medios o música propios.

## Fase 5 (uso interno) + corrección
- **Uso diario** (`GET /usage`, botón "Ver mi uso de hoy"): cada persona ve cuánto le queda; consultar no gasta. Probado (15 pruebas de Node, 1 de Android).
- **Registro local de fallos** (`CrashLog`, `CrashReport`): la app guarda en el teléfono el rastro de cada cierre inesperado; en Herramientas IA → Soporte se ve y se comparte a mano. No hay analítica ni envío automático.
- **Corrección:** la línea de tiempo del Editor se cerraba con zoom alto en videos largos (Compose no admite anchos de más de ~262 000 px). Ahora el zoom se limita para no pasar de ~150 000 px. **Confirmado por el usuario** (video de 16 min): el cierre era el ancho de la línea de tiempo. El tope de ancho evitó el cierre pero dejó el zoom sin efecto en videos largos; se reemplazó (ver abajo).

## Fase 3, parte 4: resaltado de palabra (aproximado)
- Opción "Resaltar palabra (aproximado)" en el estilo de subtítulos: la palabra activa sale con fondo de otro color al exportar. **No es alineación real**: `WordTiming` reparte el tiempo del subtítulo entre sus palabras según su largo (probado con pruebas unitarias); los tiempos de cada subtítulo sí se ajustan a la voz (`CueAligner`), pero dentro de él el resaltado puede ir adelantado o atrasado. El render (spans por palabra en `SubtitleOverlay`) no se ha visto en un video real. Apagado por defecto.
- **Sigue sin hacerse en la Fase 3:** estabilización y aumento de resolución (necesitan una librería o un servicio externo; el muestreo actual, un fotograma cada ≥0,5 s, no sirve para estabilizar), música sugerida (no hay música libre incluida).

## Línea de tiempo con ventana visible
`TimelineStrip` ya no crea un contenedor del ancho de todo el video: dibuja solo lo que cabe en pantalla (`ViewMath`). Arrastrar con un dedo mueve la vista, pellizcar acerca o aleja, el control de zoom es logarítmico (1–400 dp/s) y la vista sigue al cabezal. Sin tope de zoom ni de duración. La matemática está probada; los gestos y el dibujo, no (solo se vieron en una captura del usuario con la versión anterior).

## Fase 4, parte 4: girar y espejo
- Por clip: "Girar 90°" (0/90/180/270) y "Espejo" (horizontal), en la vista previa y al exportar (`ScaleAndRotateTransformation`). Probado: ciclo de giro, conservación al dividir y guardado (pruebas unitarias). **No visto en un teléfono**; riesgo: en la vista previa el giro puede interactuar con la rotación que ya traiga el video; la exportación es la referencia.
- Lo que sigue sin hacerse de la Fase 4: estabilización y fundido cruzado real entre clips (Media3 1.5.1 no los trae).

## Correcciones tras la primera prueba en teléfono
Reporte del usuario: la barra de tiempo no iba hacia atrás, quería zoom a la IMAGEN (no a la línea de tiempo) y el color/temperatura no se notaba.
- **Línea de tiempo con cabezal fijo en el centro:** se arrastra la línea (derecha = atrás, izquierda = adelante) y el video se mueve; pellizcar cambia el zoom de la línea. Antes la vista volvía a seguir al cabezal y deshacía el arrastre durante la reproducción. Matemática probada (`ViewMath.dragPlayhead`); gestos no vistos en teléfono.
- **Zoom a la imagen** (`zoom` 100–400 %, `panX`, `panY` por clip): panel "Zoom a la imagen" y pellizco/arrastre sobre la vista previa; en la exportación va como `MatrixTransformation` fija. No confundir con el "zoom lento" de exportación (`ClipFx.zoomEnd`).
- **Temperatura** (cálida/fría, -100..100) como control continuo, además de los filtros.
- **Color en la vista previa:** no se ha verificado que ExoPlayer 1.5.1 muestre los efectos al cambiarlos en caliente. Ahora se espera 0,3 s a que el ajuste se quede quieto, se aplican y se vuelve a preparar el reproductor en el mismo punto; si falla, la app lo dice en un mensaje en vez de callar. La exportación es la referencia, pero tampoco se ha visto en un video real.

## Vista previa sin efectos de ExoPlayer
Reporte del usuario con capturas: zoom 362 %, brillo, saturación y temperatura movían los controles pero la vista previa no cambiaba. Los efectos de video de ExoPlayer (`setVideoEffects`) no se aplicaban en caliente (causa supuesta; nunca se verificó). La vista previa ahora usa `PreviewSurface`: un `TextureView` con un filtro de color de Android (`ColorMath.matrix`) y transformaciones de vista (giro, espejo, zoom, posición). Es una **aproximación** de la exportación (las fórmulas no son idénticas al píxel). Matemática del color probada (5 pruebas); el dibujo en el teléfono, no.
- Exportación: el zoom fijo de la imagen ahora se aplica **después** de ajustar al formato de salida (antes, con un video horizontal exportado en vertical, la posición se medía sobre la imagen sin recortar y se salía del cuadro). Tampoco visto en un video exportado real.

## Estabilización ligera (Fase 3/4)
- `Stabilizer` (core): movimiento entre fotogramas (96×54, cada 100 ms, diferencia cuadrática + ajuste parabólico 2D subpíxel), trayectoria suavizada (800 ms) y zoom 1,04–1,15 para tapar bordes. El resultado (`StabTrack`) se guarda en el clip (JSON).
- Solo se aplica **al exportar** (`ColorEffects.stabilize`), clips ≤ 90 s, solo temblor de baja frecuencia. No se ve en la vista previa. No verificado en dispositivo; supone que los efectos de Media3 reciben tiempos relativos al inicio del clip.

## Bajar la música cuando hay voz (Fase 4)
- `Ducking` (core, puro y con pruebas): máscara de voz con umbral relativo (si no hay rango dinámico ≥ 12 dB, no hay voz), envolvente con retención 250 ms, ataque 80 ms, liberación 500 ms, ganancia 0,25 (≈ -12 dB).
- `Timeline.duckMusic` (persistido). Al exportar, el VM mide niveles (`SilenceAnalyzer.levels`) de los clips no silenciados / audio de reemplazo / voces en off, y `DuckAudioProcessor` aplica la curva solo a pistas de música. Solo se oye en el video exportado.

## Subtítulos: diseño, tramos, reubicación y diccionario
- `SubtitleStyle` suma `font` (familias del sistema, `SubtitleFonts`) y `shape` (`RECT`, `ROUNDED`, `NONE` con sombra). Exportación: `RoundedLineBackground` (fondo por línea), `ShadowStyle`, `AlignmentSpan` centrado. Vista previa: `SubtitleSample`. Menú: `SubtitleDesignMenu` (en el Editor con «Aa» y en IA → Subtítulos). El fondo redondeado por línea y el centrado no están comprobados en dispositivo.
- Transcripción por tramos de 5 min (`TimelineOps.slice`), con los tiempos desplazados al inicio de cada tramo.
- `SubtitleRetime`: tras cualquier edición que cambie los clips, los subtítulos se reubican siguiendo el material de origen (los de partes borradas se quitan).
- `Glossary`: reglas «mal=bien» guardadas en preferencias; se aplican tras transcribir.
- «Probar 10 s desde aquí» (`previewExport`) exporta un tramo con subtítulos, color y efectos, sin música ni voz en off. «Compartir proyecto» guarda las ediciones como .json (sin videos; todavía no se importa).
- «Podcast en 1 paso»: silencios (sensibilidad 50 %, pausa mínima 0,6 s) + transcripción + estilo podcast.

## Versión web (`web/index.html`)
Una página sin dependencias: `<video>` + AudioContext para reproducir, `<canvas>` para dibujar (video, color, zoom, subtítulos) y `MediaRecorder` sobre `canvas.captureStream()` + audio para exportar en tiempo real. Subtítulos con IA: el audio de cada tramo de 5 min se renderiza con `OfflineAudioContext` (16 kHz mono, WAV) y se envía al mismo backend (que ahora admite CORS solo para `ALLOWED_ORIGINS`). Probada en Chromium sin pantalla (carga, dividir, 2x, subtítulo, exportación de 10 s con subtítulos verificada con ffprobe); no probada con Gemini real desde la web ni en Safari/Firefox.
