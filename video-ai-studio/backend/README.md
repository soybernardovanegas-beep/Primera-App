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
