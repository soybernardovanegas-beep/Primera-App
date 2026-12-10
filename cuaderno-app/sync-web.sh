#!/usr/bin/env bash
# Copia la web (../cuaderno) a www/ sin lo que no hace falta dentro del APK.
set -e
cd "$(dirname "$0")"
rm -rf www && mkdir www
cp -r ../cuaderno/. www/
rm -rf www/twa www/supabase www/.well-known www/sw.js www/*.md
# En el APK no se usa service worker (los assets ya viajan dentro de la app).
sed -i '/<link rel="manifest"/d' www/index.html || true
echo "www/ listo: $(ls www | wc -l) elementos"
