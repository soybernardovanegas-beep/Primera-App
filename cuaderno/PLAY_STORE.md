# Publicar Cuaderno

## 1. Alojar la app (HTTPS)
La app es estática: cualquier hosting sirve (GitHub Pages, Cloudflare Pages, Netlify, Vercel).
- **GitHub Pages:** el workflow `.github/workflows/cuaderno-pages.yml` publica la carpeta `cuaderno/` al hacer merge a `main`
  (Settings → Pages → Source: *GitHub Actions*). La URL queda `https://<usuario>.github.io/<repo>/`.
- Para **Play Store** conviene un **dominio propio** (o un repo `<usuario>.github.io`): Android exige que
  `https://TU-DOMINIO/.well-known/assetlinks.json` esté en la raíz del dominio, y una URL con subcarpeta no lo permite.

## 2. Instalar sin Play Store (lo más rápido)
Abre la URL en Chrome del celular → menú ⋮ → **Instalar app**. Queda como app con ícono propio.

## 3. Empaquetar como Android (TWA) para Google Play
Requisitos: Node 18+, JDK 17, Android SDK y cuenta de Google Play Console (pago único de 25 USD).
```bash
npm i -g @bubblewrap/cli
cd cuaderno/twa
# edita twa-manifest.json: cambia TU-DOMINIO.com por tu dominio real
bubblewrap init --manifest=https://TU-DOMINIO.com/manifest.webmanifest
bubblewrap build            # genera app-release-bundle.aab y app-release-signed.apk
bubblewrap fingerprint      # imprime la huella SHA-256 de tu clave de firma
```
1. Pon esa huella en `cuaderno/.well-known/assetlinks.json` (y el `package_name` si lo cambiaste) y vuelve a publicar la web.
2. Sube el `.aab` en Play Console → Producción (o pruebas internas). Necesitas: ícono 512, gráfico de 1024×500,
   capturas de teléfono, descripción y política de privacidad.
3. Alternativa sin consola: **https://www.pwabuilder.com** genera el paquete Android desde la URL.

Guarda `android.keystore` y su contraseña en un lugar seguro: sin ella no podrás actualizar la app.

## 4. Nube (Supabase)
1. Crea un proyecto en supabase.com y ejecuta `supabase/cuaderno_schema.sql` en el SQL Editor.
2. Authentication → Providers → Email (activo por defecto; desactiva "Confirm email" si quieres entrar sin confirmar).
3. Copia *Project URL* y la clave *anon public* a `config.js` (para que todos tus usuarios la tengan) o pégalas en Ajustes → Nube.
4. Si cambias el dominio, agrégalo en Authentication → URL Configuration.

## Notas honestas
- Alarmas con la app **totalmente cerrada**: una PWA/TWA no puede despertarse sola de forma fiable. Con TWA mejora (Android mantiene Chrome vivo más tiempo),
  pero la solución definitiva es una app nativa o Web Push con servidor (no incluido).
- El widget de "hoy" requiere app nativa.
- El código de bloqueo protege la app, no cifra los datos locales ni los de la nube.
