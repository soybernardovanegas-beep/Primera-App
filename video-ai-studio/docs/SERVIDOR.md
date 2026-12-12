# Servidor de transcripción: operación

- **Plan:** el gratis de Render se duerme tras unos minutos sin uso y la primera petición tarda cerca de un minuto. Para uso diario con el equipo, el plan de pago más bajo evita la espera.
- **Dirección y código:** la dirección `https://….onrender.com` y el código (`APP_TOKEN`) se escriben en la app (IA → Subtítulos → Servicio). `/health` responde si está vivo.
- **Rotar el código:** si se pegó en un chat o lo vio alguien más, cámbialo en Render (Environment → `APP_TOKEN`) y actualízalo en la app. Para varias personas usa `ACCESS_CODES` (un código y un tope diario por persona; ver `backend/README.md`).
- **Clave de Gemini:** solo vive en las variables de entorno de Render. Si se filtra, bórrala en AI Studio y crea otra.
- **Límites:** los contadores diarios están en memoria y se reinician al dormirse o reiniciarse el servicio. Un video largo se envía por tramos de 5 min y cada tramo cuenta como una transcripción.
- **Costo:** Gemini cobra por uso; consulta la tarifa vigente.
