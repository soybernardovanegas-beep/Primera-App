# Guía para el equipo (uso interno, sin Google Play)

## 1. Servidor (una sola vez, lo hace quien administra)
La app necesita el servicio de `backend/` para subtítulos, asistente y generador. La clave de Gemini vive solo ahí.
1. Consigue una clave de Gemini (Google AI Studio). **Tiene costo por uso**; revisa tu facturación.
2. Despliega `backend/` en cualquier host que corra Docker o Node 22 y dé HTTPS (Render, Fly.io, Railway, un VPS con Caddy…). Hay un `Dockerfile` listo. *No lo he desplegado en ningún host: los pasos exactos dependen del proveedor.*
3. Define como secretos del host (nunca en el repositorio):
   - `GEMINI_API_KEY` = tu clave.
   - `ACCESS_CODES` = un código largo por persona, con límites diarios (ver `backend/README.md`).
4. Comprueba que `https://TU-SERVIDOR/health` responde `{"ok":true}`.

## 2. Instalar la app (cada persona)
1. Descarga el APK y ábrelo en Android (permite "instalar apps de esta fuente" cuando el teléfono lo pida).
2. En la pestaña **Herramientas IA → Subtítulos → Servicio**, escribe la dirección `https://TU-SERVIDOR` y TU código personal.
3. Sin servidor la app sigue funcionando para editar, silencios, limpiar audio, color, plantillas y exportar; solo las funciones de IA lo necesitan.

## 3. Actualizar (llave de firma del equipo)
Para que los APK se instalen unos sobre otros y conserven los proyectos, TODOS deben estar firmados con la misma llave. Quien compile genera la llave UNA vez y la guarda de forma privada (no en el repositorio, no en el chat):
```
keytool -genkeypair -keystore video-ai-studio/app/equipo.keystore -alias equipo -keyalg RSA -keysize 2048 -validity 10000
```
(pide una contraseña; expórtala como `EQUIPO_KS_PASSWORD` al compilar). Si pierdes ese archivo, el siguiente APK ya no se podrá instalar encima del anterior. `equipo.keystore` está en `.gitignore`.
⚠️ Cambiar de llave obliga a desinstalar la app antes, y **se pierden los proyectos guardados dentro de ella**: exporta antes lo que quieras conservar.

## 4. Compilar (quien tenga Android Studio o el SDK)
`./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`. Para repartir fuera del equipo o publicar, usa una llave privada propia (ver `docs/LANZAMIENTO.md`).

## 5. Qué recordarle al equipo
- Nada de esto se ha probado todavía en un teléfono real: reporten fallos de exportación, vista previa y subtítulos con el modelo de teléfono y qué hicieron.
- Los subtítulos y el asistente envían el audio / el texto al servidor; no usar con material privado de terceros.
- Revisen siempre el texto generado y los precios que aparezcan en pantalla.
