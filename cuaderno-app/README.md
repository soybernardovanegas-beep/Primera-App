# Cuaderno · app Android nativa (Capacitor)

Envuelve la web de `../cuaderno` en una app Android real con **notificaciones programadas del sistema**
(funcionan con la app cerrada y tras reiniciar el celular), compartir archivos/PDF, dictado nativo y botón atrás.

## Compilar
```bash
cd cuaderno-app
npm install
export ANDROID_HOME=/ruta/al/android-sdk      # platforms;android-35 + build-tools;35.0.0, JDK 21
npm run sync-web                               # copia ../cuaderno a www/ y sincroniza Capacitor
cd android && ./gradlew assembleRelease        # → app/build/outputs/apk/release/app-release.apk
```
## Firma
`android/app/cuaderno-sideload.keystore` (contraseña `cuaderno-sideload`) es una clave **solo para instalar en tu propio celular**:
al ser pública en el repo, no la uses para Google Play. Para Play crea tu propia clave privada y cámbiala en `app/build.gradle`.
Mientras uses esta misma clave, las nuevas versiones se instalan encima sin perder datos (sube `versionCode`).
