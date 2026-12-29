# Instalación

## En el teléfono (Android 8 o superior)

1. Pasa `finanzas-ia-0.1.0.apk` al celular.
2. Ábrelo y permite «instalar apps desconocidas» para la app desde la que lo abres.
3. Abre **Finanzas IA**.

## Firma: guarda estos dos archivos

`finanzas-ia.jks` y `keystore.properties` firman la app. **No van en Git.** Guárdalos en un lugar privado y
con copia. Sin ellos no se puede instalar una actualización encima: habría que desinstalar y se perderían
los datos locales.

Para compilar actualizaciones, copia ambos a `finanzas-ia/` y ejecuta `./gradlew :app:assembleRelease`.
Sube `versionCode` en `app/build.gradle.kts` en cada versión.

## Compilar desde cero

JDK 17+, Android SDK con `platforms;android-37.1` y `build-tools;36.0.0`. Abre la carpeta `finanzas-ia`
en Android Studio, o define `sdk.dir` en `local.properties` y usa `./gradlew`.

## Configuración de APIs

La fase 1 no usa ninguna API, cuenta ni permiso.
