# Arquitectura

```
domain/  Kotlin puro, sin Android: modelos, dinero, periodos, cálculos, recurrencias, CSV.
app/
  data/  Room (FinanceDatabase) y FinanceRepository: única puerta a los datos.
  ui/    Compose + FinanzasViewModel (MVVM). El ViewModel expone un UiState inmutable.
```

La dependencia va siempre hacia adentro: `ui → data → domain`. La inyección es manual (`FinanzasApp`).

## Decisiones que protegen las cifras

- El dinero es `Long` en centavos; las conversiones usan `BigDecimal`.
- Cada movimiento guarda valor original, moneda, tasa aplicada y valor en COP. Las tasas las escribe el usuario.
- Los saldos de las cuentas se llevan en COP, a la tasa de cada movimiento (no se revaloran divisas).
- Pagar una tarjeta es una **transferencia**: nunca suma como gasto.
- Solo lo confirmado mueve saldos. Lo recurrente se crea como pendiente, con id determinista (no duplica).
- Borrado lógico + `transaction_history`.

## Base de datos (versión 1)

`transactions`, `transaction_history`, `accounts`, `categories`, `budgets`, `recurring_transactions`.
El esquema se exporta en `app/schemas/`; cada cambio posterior necesita una migración de Room
(nunca `fallbackToDestructiveMigration`).

`transactions` ya tiene `id` (UUID), `createdAt`, `updatedAt`, `externalId`, `version`, `syncState` y
`deletedAt` para la sincronización.

## Diseño de las fases siguientes

```
Teléfono (Room, fuente de verdad, funciona sin internet)
   │ WorkManager
   ├── Google Sheets API  (OAuth de Google en el dispositivo; sin claves secretas)
   └── Backend Supabase   (Auth, Storage privado, Postgres con RLS)
          └── Edge Functions ──> modelo de IA (la clave vive solo aquí)
```

- **Fase 2:** columna oculta con el ID de cada movimiento (nunca el número de fila), comparación a tres
  bandas (último sincronizado / app / hoja) y tabla `sync_conflicts` para que el usuario elija.
- **Fases 3 y 4:** la IA solo *propone*; nada se registra sin confirmación. Huellas de archivo y de
  movimiento evitan duplicados. Los originales se conservan sin modificar.
- **Fase 5:** el asistente consulta cifras calculadas por `domain`, no las inventa el modelo.
