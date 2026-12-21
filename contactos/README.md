# Mis Contactos (Google Sheets)

Aplicación web para guardar contactos, llamar por bloques diarios y hacer seguimiento
por llamada y WhatsApp. Todo queda en tu hoja de cálculo.

## Instalación (una sola vez)

1. Crea una hoja en blanco en <https://sheets.new> y ponle nombre.
2. En **Archivo > Configuración**, elige la zona horaria **(GMT-05:00) Bogotá**.
3. Abre **Extensiones > Apps Script**.
4. En `Código.gs`, borra lo que haya y pega el contenido de [`apps-script/Codigo.gs`](apps-script/Codigo.gs).
5. Pulsa **+ > HTML**, nómbralo exactamente `Index` y pega [`apps-script/Index.html`](apps-script/Index.html).
6. Guarda. Elige la función `instalar`, pulsa **Ejecutar** y acepta los permisos.
   Google avisa que la app no está verificada: es tu propio código
   (**Configuración avanzada > Ir al proyecto**).
7. **Implementar > Nueva implementación > Aplicación web**, con
   *Ejecutar como:* **Yo** y *Quién tiene acceso:* **Solo yo**. Copia la URL.
8. Abre la URL en el celular (con tu cuenta de Google) y añádela a la pantalla de inicio.

Cuando cambies el código: **Implementar > Gestionar implementaciones > Editar > Nueva versión**.

### Inteligencia artificial (opcional)

Crea una clave en <https://aistudio.google.com/apikey> y, en la hoja, usa el menú
**Mis Contactos > Guardar clave de IA** (recarga la hoja si no ves el menú).
A la IA se le envían primer nombre, producto, notas e historial; los teléfonos y correos se ocultan.
En el plan gratuito, Google puede usar esos textos para mejorar sus productos.

## App de Android

1. Haz la instalación de arriba (si ya pegaste el código antes, pega de nuevo `Codigo.gs`).
2. En la hoja: **Mis Contactos > Clave para la app Android** y copia la clave.
3. **Implementar > Nueva implementación > Aplicación web**, *Ejecutar como:* **Yo** y
   *Quién tiene acceso:* **Cualquier persona**. Copia la URL que termina en `/exec`.
4. Instala `MisContactos.apk` en el celular (Android pedirá permitir apps de esta fuente).
5. Al abrirla, pega la URL y la clave. Con el botón ⚙ puedes cambiarlas.

Con "Cualquier persona", quien tenga **la URL y la clave** puede ver y cambiar tus contactos:
no las compartas. Sin la clave no se entregan datos. Si se filtra, genera otra desde el menú.

Compilar: `cd contactos/android && ANDROID_HOME=<sdk> gradle assembleRelease`.
El APK se firma con la clave de depuración del equipo que compila; para instalar uno
compilado en otro equipo hay que desinstalar el anterior (los datos siguen en la hoja).

## Uso diario

- **Hoy:** tus bloques. Llama o escribe y pulsa **Registrar** con lo que pasó.
  Puedes anotar *buzón de voz, ocupado, apagado, colgó* o tu propio texto, con o sin cambiar el siguiente paso.
  Cada tarjeta muestra cuántas veces contestó y no contestó, con fechas, y si no era el número.
- **Contactos:** buscar y filtrar.
- **+ Nuevo:** crea el contacto en la hoja.
- **Registro:** días gestionados y resumen (se genera solo cada noche).

También puedes pegar tus contactos en la pestaña `Contactos`, columnas **Nombre** y
**Teléfono** (deja `ID` vacío). La app completa el resto.

## Siguientes pasos automáticos

| Lo que registras | Qué queda programado |
|---|---|
| Contestó: interesado | Enviarle WhatsApp hoy |
| Llamar después | Llamar en 2 días |
| No contestó | Escribirle WhatsApp hoy |
| Le escribí | Mañana: confirmar si respondió |
| Respondió: interesado | Llamar hoy |
| Respondió: más adelante | Llamar en 2 días |
| No respondió | Llamar hoy |
| No le interesa / Cliente / Número errado | Se cierra |

Puedes elegir otra fecha al registrar. Tras 6 intentos sin respuesta, el contacto queda
en pausa 30 días. Lo que no alcances a hacer pasa al siguiente día de trabajo, antes que
los contactos nuevos del mismo tipo.

## La hoja

| Pestaña | Contenido |
|---|---|
| `Contactos` | Una fila por persona: estado, próximo paso, ¿llamado?, ¿WhatsApp?, veces |
| `Agenda` | Los bloques de cada día y qué pasó con cada uno |
| `Historial` | Cada llamada y mensaje, con fecha y hora |
| `Registro IA` | Cifras y resumen por día |
| `Config` | Cupo diario (30), tamaño de bloque (10), horas, sábados, domingos, intentos |

No cambies el orden de las columnas; si necesitas más, agrégalas al final.

## Pruebas

`node contactos/test/prueba.js` ejecuta el código contra una hoja simulada.
