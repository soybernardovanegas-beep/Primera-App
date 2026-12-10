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

## Probar
```bash
cd cuaderno && python3 -m http.server 8080   # abrir http://localhost:8080
```
En Android: abrir la URL publicada en Chrome → menú → "Instalar app".

## Próximas fases
2: alarmas, recurrencia, bloqueo con código · 3: PDF, .ics, vista de mes/horas, hábitos, etiquetas, prioridades, plantillas, resumen, Pomodoro, adjuntos, voz · 4: nube y Play Store.
