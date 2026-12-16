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
