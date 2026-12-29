# Finanzas IA

App Android nativa (Kotlin + Jetpack Compose) de finanzas personales, en español, COP y America/Bogota.

## Estado por fases

| Fase | Contenido | Estado |
|---|---|---|
| 1 | Fundamentos: base local, dashboard, gastos, ingresos, traslados, cuentas, categorías, presupuestos, recurrentes, estadísticas, exportación CSV | Implementada y probada en la JVM (Robolectric). **Falta probarla en un teléfono real.** |
| 2 | Google Sheets (OAuth, importación, sincronización) | Pendiente |
| 3 | Back Office (capturas + IA con visión) | Pendiente |
| 4 | Extractos PDF y conciliación, cuotas | Pendiente |
| 5 | Voz, asistente IA, proyecciones a 3–12 meses | Pendiente |
| 6 | Widgets, notificaciones, metas, cierre mensual | Pendiente (alertas de presupuesto ya visibles en el inicio) |
| 7 | Entrega final, informes PDF/Excel | Pendiente |

No hay botones ni pantallas de las fases pendientes: se agregan cuando funcionen.

## Compilar

```bash
./gradlew test                 # pruebas
./gradlew :app:assembleRelease # APK
./gradlew :app:bundleRelease   # AAB
```

Ver [docs/INSTALACION.md](docs/INSTALACION.md), [docs/MANUAL.md](docs/MANUAL.md) y [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).
