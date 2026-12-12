# Lanzamiento: qué está hecho y qué falta (Fase 5)

## Hecho y probado
- **Límites de uso por persona** en el servidor (`backend/access.mjs`, 5 pruebas): cada persona recibe un código, con tope diario por tipo (transcribir, asistente, generador). Un error no gasta el límite. Ver `backend/README.md`.
- **Build de lanzamiento** (`./gradlew assembleRelease`): reducido con R8 (≈4 MB frente a ≈64 MB del de depuración) y firmable con variables de entorno `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. **Compila, pero no lo he ejecutado en un teléfono:** R8 puede quitar código que Media3 necesite; hay que probar exportar, grabar y subtítulos con ese APK antes de distribuirlo.
- Borrador de política de privacidad: `docs/PRIVACIDAD.md`.

## NO hecho (necesita decisiones o cuentas tuyas)
1. **Cuentas de usuario** (registro/inicio de sesión): hoy hay códigos de acceso repartidos a mano. Falta elegir proveedor (p. ej. Firebase Auth) y una base de datos para guardar usuarios y contadores (los de hoy viven en memoria y se reinician con el servidor).
2. **Cobros / Google Play Billing:** falta cuenta de Play Console (pago único de 25 USD), crear los productos y precios, y una cuenta de servicio para validar compras en el servidor. Sin eso no se puede probar. Nunca validar compras solo en el teléfono.
3. **Planes y precios:** definir qué incluye gratis y qué de pago (los límites de `access.mjs` son un punto de partida).
4. **Analítica y reporte de fallos:** no hay ninguna. Si se agrega, debe constar en la política de privacidad y la ficha de "Seguridad de los datos" de Play.
5. **Publicación en Play:** ficha de la tienda, capturas, clasificación de contenido, ficha de seguridad de datos, política de privacidad publicada en una URL, y generar un AAB (no APK) firmado. Una cuenta personal nueva debe pasar una prueba cerrada (≥12 testers durante 14 días) antes de publicar.
6. **Servidor en producción:** HTTPS, mismo `ACCESS_CODES`/`GEMINI_API_KEY` como secretos, y el costo de Gemini por uso asumido por ti.

## Si solo es para ti o tu equipo
No hace falta nada de lo anterior: instala el APK firmado directamente y reparte códigos con `ACCESS_CODES`.
