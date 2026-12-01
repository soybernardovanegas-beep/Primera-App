# Teleprompter flotante (Android)

Teleprompter que flota sobre WhatsApp (o cualquier app) para leer un guion mientras grabas una nota de voz.
No se conecta a WhatsApp: es una ventana superpuesta del propio teléfono.

## Uso
1. Abre la app, pega el guion (o compártelo desde otra app con **Compartir → Teleprompter**).
2. Concede el permiso **Mostrar sobre otras apps** (solo la primera vez).
3. Toca **▶ Iniciar**: se abre WhatsApp con el teleprompter encima.
4. Entra al chat, mantén el micrófono y desliza hacia arriba para **bloquear la grabación**; luego toca ▶ en el teleprompter.

## Controles de la ventana
`≡` arrastrar · `⏮` al inicio · `▶/⏸` · `− +` velocidad · `A− A+` tamaño de letra · `◐` transparencia ·
`🔒` deja pasar los toques a WhatsApp (se desbloquea desde la notificación) · `✕` cerrar · `◢` redimensionar.
También puedes deslizar el texto con el dedo.

## Compilar
- Android Studio: abre la carpeta `teleprompter/` y ejecuta *Run*.
- Línea de comandos: `gradle :app:assembleDebug` (necesita Android SDK, JDK 17).
- GitHub Actions: el workflow `Teleprompter APK` genera el `app-debug.apk` como artefacto.
