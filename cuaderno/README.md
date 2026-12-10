# Cuaderno · Planificador semanal (PWA)

Planificador semanal estilo cuaderno de espiral. Funciona sin internet y se instala en el celular como app.

## Fase 1 (incluida)
- Vista semanal en dos páginas con pestañas por día; el día de hoy en rojo; deslizar para cambiar de semana.
- Editor de día con papel rayado: texto, to-do (✓), eventos con hora, listas con viñetas, resaltador, fuente y tamaño, mover/copiar a otro día, borrar línea.
- Atajos: `[] ` crea una tarea, `- ` crea una viñeta.
- Calendario mensual con salto a cualquier fecha, búsqueda de texto y página de Notas.
- Ajustes: inicio de semana, idioma (ES/EN), tema claro/oscuro, exportar/importar copia JSON.
- Datos guardados en el dispositivo (localStorage).

## Fase 2 (incluida)
- **Alarmas y notificaciones:** campana en el editor → hora y aviso (a la hora, 5 min … 1 día antes). Suena y muestra notificación con la app abierta o en segundo plano; si Android la cierra, avisa al reabrir. (Avisos con la app totalmente cerrada requieren servidor push: Fase 4.)
- **Eventos recurrentes:** diario, semanal, mensual, anual, "cada N", fecha final. Se gestionan en Ajustes → Eventos recurrentes; borrar una línea de una serie solo quita ese día.
- **Bloqueo con código** de 4 dígitos (PBKDF2), se activa al abrir y al volver tras 30 s; 5 intentos fallidos = espera de 30 s. Bloquea la app, no cifra los datos.

## Fase 3 (incluida)
- **Vistas:** Semana · Mes · Horas (línea de tiempo del día; toca una hora para crear un evento).
- **Etiquetas con color** (editables en Ajustes) y **prioridades** (!, !!, !!!) desde la campana 🔔 de cada línea.
- Menú **⋯**: Pendientes (filtro por etiqueta/prioridad), Hábitos y metas (rachas y progreso semanal), Resumen semanal (compartir por WhatsApp), Pomodoro (ligado a una tarea), Generar PDF, Importar .ics (Google Calendar, Outlook…).
- Botón **+**: plantillas de día, dictado por voz ("tarea llamar a Nicole a las 5 pm"), fotos, enlaces y notas de voz (guardados en IndexedDB e incluidos en la copia .json).
- Arrastrar: mantén presionada una línea en la vista Semana y suéltala en otro día. Las tareas pendientes de días anteriores pasan solas a hoy (se puede desactivar).
- Portadas: madera, cuero, océano, minimal.

## Fase 4 (incluida)
- **Nube (Supabase, sin librerías):** Ajustes → Nube. Cuenta con correo y contraseña, sincronización automática (al abrir, al volver a la app, 6 s después de editar y cada 5 min) o manual. Fotos y notas de voz viajan a Supabase Storage.
- **Conflictos entre dispositivos:** detección con `updated_at` del servidor; si ambos cambiaron, pregunta: Combinar / Usar la nube / Usar este dispositivo.
- **Seguridad:** RLS por usuario, bucket privado, el código de bloqueo nunca se sube. Esquema en `supabase/cuaderno_schema.sql`.
- **Play Store:** `PLAY_STORE.md`, `twa/twa-manifest.json` (Bubblewrap), `.well-known/assetlinks.json`, ícono maskable y workflow de GitHub Pages.

## Probar
```bash
cd cuaderno && python3 -m http.server 8080   # abrir http://localhost:8080
```
En Android: abrir la URL publicada en Chrome → menú → "Instalar app".

## Próximas fases
2: alarmas, recurrencia, bloqueo con código · 3: PDF, .ics, vista de mes/horas, hábitos, etiquetas, prioridades, plantillas, resumen, Pomodoro, adjuntos, voz · 4: nube y Play Store.

## Fase 5 (v1.1)
Vista **Hoy**, posponer (+1 día / +2 días / +1 semana), alarmas con *Posponer 10 min* / *Hecho* y repetición opcional, compartir día/semana, subtareas con progreso (Tab / ☰), panorama por etiqueta, revisión semanal (domingo 18:00), copias automáticas diarias en el dispositivo (14) y widget "Hoy" en Android (solo lectura; tocar abre la app).
