# Video AI Studio: arquitectura

Estado: **Fase 1 compila y sus 2 pruebas unitarias pasan** (APK debug generado). No se ha probado en un teléfono ni emulador.
Nada de esto se debe dar por funcionando hasta compilarlo y probarlo en un teléfono.

## Capas y módulos

```
app            UI (Compose), navegación, ViewModels. Solo ensambla.
design-system  Tema oscuro (carbón/grafito, violeta, azul eléctrico), formas redondeadas.
core           Modelos puros (MediaAsset, luego Project/Timeline). Sin dependencias de Android UI.
media-import   Importa videos con el selector del sistema (SAF) y lee metadatos. No carga el video en memoria.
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

## Fase 1: alcance real
Implementado en código: navegación de 5 secciones, tema, importar videos con metadatos, lista, vista previa con ExoPlayer.
Las secciones IA, Plantillas y Proyectos muestran explícitamente "No implementado todavía".

## Compilar
Requiere JDK 17 y Android SDK 35 (wrapper de Gradle 8.10.2 incluido):
```
cd video-ai-studio
./gradlew :core:testDebugUnitTest :app:assembleDebug
```
