# Video AI Studio: arquitectura

Estado: **Fase 1 compila y sus 2 pruebas unitarias pasan** (APK debug generado). No se ha probado en un teléfono ni emulador.
Nada de esto se debe dar por funcionando hasta compilarlo y probarlo en un teléfono.

## Capas y módulos

```
app            UI (Compose), navegación, ViewModels. Solo ensambla.
design-system  Tema oscuro (carbón/grafito, violeta, azul eléctrico), formas redondeadas.
core           Modelos puros: MediaAsset, Timeline/TimelineClip, TimelineOps (cortar, dividir, duplicar, mover, velocidad...), History (deshacer/rehacer).
media-import   Importa videos con el selector del sistema (SAF) y lee metadatos. No carga el video en memoria.
audio-engine   Decodificación a PCM, limpieza de audio (paso-alto + reducción de ruido espectral + nivelado) y escritura WAV. El DSP es Kotlin puro y tiene pruebas.
video-engine   Exportación con Media3 Transformer: MP4 H.264/AAC con recorte, velocidad, volumen, audio de reemplazo; extracción de audio M4A.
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

**Fase 2, parte 1** (compila; pruebas unitarias de lógica pasan; **no probada en un teléfono**):
- Timeline con clips, dividir en el cabezal, recortar, duplicar, eliminar, mover, velocidad 0,25–4x, volumen, silenciar, deshacer/rehacer, zoom.
- Vista previa con ExoPlayer que sigue el cabezal.
- Exportar MP4 (720p/1080p vertical, 1080p horizontal) con progreso, cancelación y control de espacio libre.
- **Audio:** extraer M4A o WAV; limpiar audio en el teléfono; usar un audio mejorado externo (p. ej. Adobe Podcast) como audio del video.

**Pendiente de la Fase 2:** texto en pantalla, música/voz en off como pistas, guardado de proyectos (Room), reproducir al revés.

## Límites conocidos
- **MP3 no se genera.** Android no trae codificador MP3 y FFmpeg/LAME añaden licencia GPL y ~20 MB. Se exporta M4A (AAC) o WAV.
- La limpieza de audio es **sustracción espectral**: reduce ruido de fondo *constante* (ventilador, siseo, zumbido). No separa voces ni quita ruidos que cambian (tráfico, música). No es comparable a Adobe Podcast, que usa IA en la nube.
- El audio mejorado externo debe venir del **audio extraído de este mismo video** (misma duración) para quedar sincronizado. Si cambias cortes después de extraer, hay que extraer de nuevo.
- La vista previa del audio de reemplazo se sincroniza de forma aproximada; la exportación es exacta.
- La barra de la timeline no se desplaza sola mientras reproduce.

## Compilar
Requiere JDK 17 y Android SDK 35 (wrapper de Gradle 8.10.2 incluido):
```
cd video-ai-studio
./gradlew :core:testDebugUnitTest :app:assembleDebug
```
