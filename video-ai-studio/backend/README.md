# Servicio de transcripción

La app **nunca** lleva la clave de Gemini. Este servicio la guarda y recibe el audio desde la app.

```
GEMINI_API_KEY=tu_clave APP_TOKEN=un_secreto_largo node server.mjs     # Node 18+, sin dependencias
node --test                                                            # pruebas de normalización
```

- `POST /transcribe?lang=es&durationMs=...` con el audio como cuerpo (`Content-Type: audio/mp4`) y cabecera `x-app-token`.
  Responde `{ "cues": [{ "startMs", "endMs", "text" }], "model": "..." }`.
- Límite: 14 MB de audio (~14 min en AAC 128 kbps). Para videos más largos hay que dividir el audio.
- Modelos: `gemini-3.5-flash-lite` para transcribir (`GEMINI_MODEL`; dio mejores tiempos que el grande) y `gemini-3.5-flash` para el asistente y los guiones (`TEXT_MODEL`; siguió mejor las instrucciones en la prueba).
- **Despliegue:** debe estar en HTTPS (Cloud Run, Fly.io, un VPS con Caddy...). La app rechaza http.
- **Autenticación:** `APP_TOKEN` es un secreto compartido que se escribe en la app; sirve para uso personal. Para publicar la app hay que reemplazarlo por cuentas de usuario y límites por usuario (Fase 5), o cualquiera que extraiga el token gasta tu cuota.
- **Costo** (medición real): 14 s de audio = 348 tokens de audio + ~110 de texto. Revisa la tarifa vigente de Gemini en ai.google.dev/pricing.
- **Privacidad:** el audio se envía a Google. La app pide consentimiento explícito antes de cada envío.

## Otros endpoints (JSON, mismo `x-app-token`)
- `POST /assistant` `{ instruction, context: { durationMs, clipCount, hasSubtitles } }` → `{ actions: [...], unsupported: [...] }`.
  El modelo solo puede elegir de una **lista cerrada** de acciones (ver `actions.mjs`); lo demás se descarta y lo que no existe aún se devuelve en `unsupported`. La app valida otra vez y el usuario aprueba el plan antes de ejecutarlo. Solo viaja texto y metadatos, no audio ni video.
- `POST /generate` `{ idea, lang }` → ganchos, guion, llamados a la acción, textos en pantalla, títulos, descripción, hashtags. El prompt prohíbe inventar testimonios, cifras, precios o urgencia; **revisa siempre el resultado** (en la prueba amplió "en Colombia" a "toda Colombia").


## Códigos por persona y límites diarios (`access.mjs`)
Con `ACCESS_CODES` (JSON) cada persona tiene su código (mín. 8 caracteres) y un tope diario por tipo (`transcribe`, `assistant`, `generate`; `0` bloquea, `null` sin límite):

```
ACCESS_CODES='{"codigo-ana-123":{"name":"Ana","limits":{"transcribe":20,"assistant":80}},"codigo-luis-456":{"name":"Luis"}}'
```
Sin `ACCESS_CODES`, `APP_TOKEN` funciona como un único usuario sin límites. Valores por defecto: 30 transcripciones, 100 asistente y 100 generador al día (UTC). Los contadores están en memoria y se reinician con el servidor; las respuestas con error (4xx/5xx) no gastan el límite. Al agotarse, responde 429 con un mensaje que la app muestra tal cual.

## CORS (editor web)
Sin configuración, el navegador no puede llamar al servicio. Para el editor web define `ALLOWED_ORIGINS` con las direcciones permitidas, separadas por comas (`https://mi-editor.onrender.com`). Solo esos sitios reciben las cabeceras CORS.


## Reels con IA (`POST /reels`)

Recibe `{cues:[{start,end,text}], count, reelSec, lang}` (solo el TEXTO de los subtítulos, en ms) y devuelve `{reels:[{startMs,endMs,title,reason}]}`.
La IA elige por índice de subtítulo y el servidor valida: índices existentes, duración llevada a ~`reelSec` (entre 0,5x y 1,5x), sin solapes y como máximo 8.
Gasta del límite diario del **asistente**. No envía audio ni video.

## Música para reels (`POST /music`)

Recibe `{reels:[{title,reason,text}], tracks:[{id,name,tags,durationMs}]}` (nombres, estilos y duraciones de la biblioteca del usuario; **nunca audio**) y devuelve `{picks:[{reelIndex,trackId,why}]}`.
El servidor valida: solo ids de la biblioteca, una canción por reel y sin repetir mientras alcancen. Gasta del límite del asistente.

## Equipo: códigos por persona y panel de uso

1. En tu PC: `node make-codes.mjs Ana Luis:20 Pedro:10` genera un código largo por persona (límite diario de subtítulos opcional con `:N`).
2. Pega el JSON que imprime en la variable `ACCESS_CODES` de Render (y quita `APP_TOKEN`, o déjalo solo para ti).
3. Define `ADMIN_CODE` con otro código largo, solo tuyo. Con ese código, `GET /admin/usage` (cabecera `x-app-token`) devuelve el uso de hoy de cada persona (nunca los códigos). La app lo muestra en IA → Soporte → "Uso del equipo".
4. Los contadores viven en memoria: se reinician si Render reinicia el servicio.

## Transcripción literal (`/transcribe?...&verbatim=1`)
Conserva muletillas (eh, mm, este, o sea) como subtítulos cortos para poder quitarlas con "Quitar muletillas". No hay garantía de que el modelo las conserve siempre.

## Gemini saturado (503) y reintentos
Los errores 429/500/502/503/504 de Gemini casi siempre son pasajeros («modelo saturado»). El servicio reintenta solo (hasta 3 veces con espera creciente, respetando `Retry-After`) y, si el modelo principal sigue saturado, prueba un modelo de respaldo: `TRANSCRIBE_FALLBACK_MODEL` (por defecto `TEXT_MODEL`) para transcribir y `TEXT_FALLBACK_MODEL` (por defecto `GEMINI_MODEL`) para texto. Si todo sigue saturado responde **503** con un mensaje claro y no gasta el límite diario. La app, además, reintenta 2 veces por su cuenta cada parte de una transcripción larga.

## Conexiones cortadas («Broken pipe»)
- El servicio mantiene las conexiones abiertas 120 s (`keepAliveTimeout`), porque el proxy de Render reutiliza conexiones y con los 5 s por defecto de Node las cerraba justo cuando llegaba otra petición.
- Al desplegar una versión nueva, Render apaga el servicio con SIGTERM: ahora termina las peticiones en curso (hasta 25 s) antes de salir, en lugar de cortar una subida de audio a la mitad.
- La app envía `Connection: close` para no reutilizar conexiones viejas, y reintenta 2 veces si se corta.


## Respaldo con Groq (opcional)
Si Gemini sigue saturado tras sus reintentos y existe la variable `GROQ_API_KEY`, la transcripción pasa a Whisper en Groq (`whisper-large-v3-turbo`, cambiable con `GROQ_MODEL`). Solo aplica a `/transcribe`. La clave se crea en la cuenta de Groq y se pone **solo en las variables de Render** (nunca en la app ni en el chat). Sin la variable, todo funciona como antes. La respuesta indica `model: "groq:..."` cuando se usó el respaldo. Whisper suele quitar las muletillas por su cuenta, así que "Quitar muletillas" puede detectar menos con este respaldo.
