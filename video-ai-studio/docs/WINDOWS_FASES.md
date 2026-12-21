# Video AI Studio para Windows 10/11 — fases

Proyecto: `video-ai-studio/desktop/` (Kotlin + Compose Desktop). Comparte sin copiar el código de `core`, `projects` y `ai-engine` de la app de Android (misma línea de tiempo, mismo formato de proyecto, mismo cliente del backend).

## Estado honesto
- Compila en Linux y las pantallas se dibujaron en pruebas sin ventana (capturas); **nunca se ejecutó en Windows**. El instalador `.msi/.exe` se genera en GitHub Actions (`windows-desktop.yml`, runner Windows), no aquí.
- Necesita FFmpeg/FFprobe (no se descarga solo): carpeta en Ajustes, `%APPDATA%\VideoAIStudio\ffmpeg` o PATH.

## Fase 1 (hecha)
Interfaz Fluent (barra superior, menú lateral contraíble, tarjetas, panel derecho, tema oscuro/claro, tooltips, atajos Ctrl+S/Z/Y/N/O/B, adaptable 900 px+). Inicio, Proyectos (buscar, duplicar, marcar, eliminar, importar JSON de Android), Editor (cuadro por cuadro vía FFmpeg, línea de tiempo, clips: orden/duplicar/dividir/velocidad/volumen/ubicar video, subtítulos: editar/tiempos/SRT/desfase/ocultar, estilo con animaciones, textos), IA (estado y uso del servicio), Ajustes. Autoguardado cada 60 s.

## Fase 2 (pendiente)
Reproducción con audio · exportar con FFmpeg (efectos, subtítulos animados, partes) · subtítulos con IA (extraer audio) · reels · asistente · música/voz · estabilización/color/FX · imágenes IA.
Mientras tanto, exporta desde Android: los proyectos son compatibles.
