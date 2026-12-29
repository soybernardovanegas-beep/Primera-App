# Conectar Cuaderno con "Ciclo de Éxito Semanal"

1. Abre la hoja → **Extensiones → Apps Script**.
2. Pega el contenido de `ciclo-exito.gs`, cambia `TOKEN` por una clave tuya y guarda.
3. **Implementar → Nueva implementación → Aplicación web** (Ejecutar como: *Yo*; Acceso: *Cualquier persona*). Autoriza los permisos.
4. Copia la URL `/exec`.
5. En Cuaderno: **Ajustes → Cierre del día → Conexión con Google Sheets**: pega URL y clave, revisa columnas (por defecto Llamadas=B, Presentaciones/planes=E, Seguimientos=F, Nuevos proyectos=D "prospectos nuevos") y pulsa **Probar conexión**.

Cada noche a la hora elegida (22:00) la app te pregunta los 4 números y los escribe en la fila del día. Si no hay conexión, queda pendiente y se reenvía solo.

## Actualización (evaluación del día)
Columnas por defecto de la evaluación (cámbialas en la app si usas otras): L = Esforzarme al máximo (1–5), M = Estar presente, N = Estar agradecido, O = Centrarme en mi rutina, P = ¿Qué aprendí hoy?, Q = ¿Qué agradezco hoy?, R = Meta más importante para mañana.
Tras pegar la nueva versión de `ciclo-exito.gs`: Implementar → Gestionar implementaciones → lápiz → Versión: *Nueva versión* → Implementar (la URL no cambia).

## Semanas automáticas
Si el cierre llega para un día cuyo bloque semanal todavía no existe, el script completa la semana en curso (días hasta el domingo, fila "total" y "metas proxima semana") y crea los bloques siguientes copiando el último: mismo encabezado "ciclo N" (el número no cambia), 7 fechas nuevas, fórmulas de total y formato. Solo crea semanas futuras (hasta 3 semanas adelante).

## Análisis con IA (Gemini)
1. Saca una clave en Google AI Studio (aistudio.google.com → Get API key).
2. En Apps Script: engranaje (Configuración del proyecto) → *Propiedades de la secuencia de comandos* → Añadir propiedad `GEMINI_KEY` = tu clave. (Opcional: `GEMINI_MODEL`; por defecto `gemini-flash-latest`.)
3. Pega la nueva versión de `ciclo-exito.gs`, guarda y publica nueva versión; acepta el permiso de "conectarse a un servicio externo".
4. En la app: botón "Guardar y analizar con IA" en el cierre del día, o Ajustes → Cierre del día → "Analizar mi semana con IA".
La clave nunca sale de tu script.

## GALA semanal (Gratitud, Alegrías, Logros, Aprendizajes)
- Se crea la pestaña **"GALA semanal"** con un cuadro por semana, armado con lo que escribiste esa semana (aprendí, agradezco, números, evaluaciones, metas).
- **Automático cada domingo (22:00):** en Apps Script elige la función `instalarGALA` en el menú y pulsa **Ejecutar** una sola vez (acepta los permisos).
- **Manual:** app → Ajustes → Cierre del día → "Generar GALA de la semana".
- Necesita la propiedad `GEMINI_KEY` (ver arriba).

## Comandos con IA (✨)
Botón ✨ arriba en la app: escribe "agrega llamar a Pedro el viernes a las 3 pm" o "pon comprar leche mañana". Sin hora → tarea sin hora; sin día → hoy. Se puede deshacer al instante. Requiere la nueva versión del script y `GEMINI_KEY`.

## Planificador semanal con IA (📅)
Desde ✨ → "Planear semana con IA" (o Ajustes). La app calcula tus huecos libres (eventos, rutina de la mañana, hora de dormir) y la función `plan_` del script le pide a Gemini 2–3 opciones de horario para tus temas (llamadas, presentaciones…). Tras actualizar `ciclo-exito.gs` (pegar `plan_` y la línea `if (p.plan) return out_(plan_(p));` en `doGet`, justo debajo de la de `cmd`) publica una **nueva versión** de la implementación.

## Redes sociales: análisis con IA y columna S (📱)
Pega la función `soc_` y la línea `if (p.soc) return out_(soc_(p));` en `doGet` (debajo de la de `plan`). Además: `NUM` incluye `'rs'`, `HEAD` incluye `rs`, `BLOCK_COLS = 19` y los rangos de `analyze_`/`gala_` leen 19 columnas. En la app, Cierre del día → configurar columnas: pon 📱 = `S`. Publica una **nueva versión** de la implementación.

## Pestaña "Redes sociales" (horas de cada día)
Pega la función `redes_` (y `const REDES_SHEET`) y la línea `if (p.rd) return out_(redes_(p));` en `doGet`, debajo de la de `soc`. Publica una nueva versión. La app crea sola la pestaña "Redes sociales" (fecha, total, hora pico, aperturas, apps y minutos de cada hora 0–23) y la actualiza al abrir la app o la pantalla de redes.

## Resumen de la mañana y copia en Drive (v1.9.0)
1. Pega la versión nueva de `ciclo-exito.gs`: trae `doPost`, las funciones de copia (`backupSave_`, `backupInfo_`, `backupGet_`), `brief_` y las dos líneas nuevas en `doGet` (`brief` y `bk`).
2. Ejecuta **una vez** la función `autorizarDrive` (▶) y acepta los permisos de Drive.
3. Implementar → Gestionar implementaciones → editar → **Nueva versión**.
4. En la app: Ajustes → ☁️ Copia en Google Drive → "Respaldar ahora". Se guarda en la carpeta "Cuaderno respaldo" (últimos 14 días).

## Historial de análisis (v1.10.0)
Pega la versión nueva de `ciclo-exito.gs` (funciones `sv_`, `anl_`, `per_` y 3 líneas nuevas en `doGet`: `sv`, `anl`, `per`) y publica una **nueva versión**. La app crea sola la pestaña **"Análisis"** (una fila por análisis: Tipo, Periodo, Desde, Hasta, Generado, Análisis, Recomendaciones, Meta). Los análisis mensuales, trimestrales, semestrales y anuales se arman con los semanales guardados + tus cifras.
