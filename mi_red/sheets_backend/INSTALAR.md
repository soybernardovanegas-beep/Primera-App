# Conectar Mi Red Sheets con tu hoja de Google Sheets

Se hace una sola vez, desde el computador. Toma unos 10 minutos.

## Qué va a cambiar en tu hoja

El programa **no borra ni reordena** tus datos. Solo agrega:

- En **Contactos calificados**, las columnas **W a AE**: Bloque (fecha),
  Último canal, Llamadas, WhatsApps, No contestó (veces), Fechas sin
  respuesta, Fecha contestó, Número equivocado y Próximo paso.
- Tres pestañas nuevas:
  - **Registro de contactos**: cada llamada o WhatsApp, con fecha, hora,
    resultado y nota.
  - **Registro diario IA**: el resumen de cada día, escrito por Gemini.
  - **App Mi Red**: ajustes (tamaño del bloque, modelo de Gemini, hora del
    resumen).
- El estado **Número equivocado** en la lista de estados (pestaña Embudo,
  nivel -1, para que no cuente en el embudo ni salga en las tandas).

Cuando registras un contacto desde la app, también se actualizan tus
columnas de siempre: **Acción** (Llamada/WhatsApp), **Estado**, **Fecha
último contacto**, **Próximo seguimiento** y **Notas** (se agrega una
línea, no se borra lo que tenías). **Fecha calificación** solo se llena si
estaba vacía, con la misma regla de tu script que fecha la columna Acción,
así tu pestaña *Histórico* sigue contando igual. Por eso tus pestañas
*Seguimientos*, *Imprimir llamadas*, *Envío WhatsApp*, *Embudo* y *Mas
interesados* siguen funcionando igual.

## 1. Pegar el programa

1. Abre tu hoja **lista mia diciembre 2026** en el computador.
2. Menú **Extensiones → Apps Script**. Se abre el editor en otra pestaña.
3. **No borres tu script actual** (el que fecha la columna Acción): el
   programa va en un archivo aparte. Junto a *Archivos*, toca **+ →
   Secuencia de comandos** y llámalo `MiRedApp`.
4. Abre el programa en GitHub y toca **Copy raw file** (el ícono de dos
   cuadritos):
   https://github.com/soybernardovanegas-beep/Primera-App/blob/claude/crm-network-marketing-app-ycmzfa/mi_red/sheets_backend/Codigo.gs
   Borra el contenido de ejemplo de **MiRedApp.gs**, pega y guarda con
   **Ctrl + S**.
5. Toca el engranaje **⚙️ Configuración del proyecto** (menú izquierdo) y
   en **Zona horaria** elige **(GMT-05:00) Bogotá**. Así los bloques se
   arman a la madrugada de Colombia.

## 2. Configurar la hoja

1. Vuelve a la pestaña de la hoja y **recárgala** (F5). Aparece un menú
   nuevo: **Mi Red App**.
2. Toca **Mi Red App → 1. Configurar la hoja (una vez)**.
3. Google pedirá permiso. Toca **Continuar**, elige tu cuenta y, si dice
   *"Google no verificó esta app"*, toca **Configuración avanzada → Ir a
   (nombre del proyecto) (no seguro)** y luego **Permitir**. Es normal: el
   programa es tuyo y solo vive en tu hoja.
4. Vuelve a tocar **1. Configurar la hoja**. Al terminar dice *Listo*.

## 3. Guardar la clave de Gemini

1. **Mi Red App → 2. Guardar clave de Gemini**.
2. Pega tu clave de API de Gemini (de Google AI Studio) y toca **Aceptar**.

La clave queda en las propiedades privadas del programa: no aparece en la
hoja aunque la compartas. Cada resumen diario usa muy pocos tokens (unos
centavos al mes). El modelo se cambia en la pestaña **App Mi Red**.

## 4. Publicar el programa para la app

1. En el editor de Apps Script toca **Implementar → Nueva implementación**.
2. En el engranaje junto a *Seleccionar tipo*, elige **Aplicación web**.
3. Llena así:
   - **Descripción:** Mi Red Sheets
   - **Ejecutar como:** Yo
   - **Quién tiene acceso:** Cualquier persona
4. Toca **Implementar** (si pide permisos otra vez, acéptalos).

"Cualquier persona" es necesario para que la app entre sin pedirte iniciar
sesión con Google. Nadie puede leer ni escribir sin el **token**, que es
como una contraseña larga.

## 5. Conectar la app

1. En la hoja: **Mi Red App → 3. Ver datos de conexión para la app**.
   Muestra la **dirección** (termina en `/exec`) y el **token**.
2. Abre **Mi Red Sheets** en el teléfono y pega los dos datos. Lo más
   fácil es enviártelos por WhatsApp a ti mismo y copiarlos desde ahí.
   **No compartas el token con nadie.**

## Funcionamiento diario

- **4:00 a. m.**: se cierra el día anterior en *Registro diario IA* y se
  arma el bloque de hoy. Primero pasan los del bloque de ayer que no
  contactaste; después se completa con prospectos nuevos (primero los que
  marcaste en **Acción**, luego por **Prioridad**).
- **9:00 p. m.** (configurable): se escribe el resumen del día con Gemini.
- Si abres la app antes de las 4:00 a. m. de un día nuevo, la app arma el
  bloque al momento.
- También puedes hacerlo a mano desde el menú **Mi Red App**.

## Cuando haya una versión nueva del programa

1. Pega el código nuevo en el archivo que tiene el programa (el que
   empieza con `/** Mi Red Sheets`), reemplazando todo, y guarda.
2. **Implementar → Gestionar implementaciones** → lápiz ✏️ → **Versión:
   Nueva versión** → **Implementar**.

Así la dirección y el token de la app no cambian.

## Permiso del calendario (una vez)

Para que las citas se creen solas en tu Google Calendar, después de pegar el
código nuevo y publicar la nueva versión, usa una vez en la hoja el menú
**Mi Red App → 1. Configurar la hoja** y acepta el permiso nuevo
("Ver, editar, compartir y borrar tus calendarios"). Si no lo aceptas, la cita
igual queda en la hoja (columna **AG**) y la app te ofrece abrirla en Google
Calendar para guardarla a mano.

## Mensajes por situación

En la pestaña **Mensajes** aparecen filas que empiezan por **"Situación: "**
(No contestó, ¿Viste lo que te envié?, Confirmar cita). Cambia los textos a tu
gusto: `{nombre}` es el primer nombre y `{cita}` la fecha y hora de la cita.
Puedes agregar más filas con el mismo comienzo. Al abrir WhatsApp, la app te
deja elegir entre el mensaje del segmento (primer contacto) y estos.

## Reglas para los que no contestan

- Después de **3 llamadas** sin respuesta, el siguiente paso pasa a ser
  "Escribir por WhatsApp".
- Después de **5 intentos** sin respuesta, queda en pausa: el próximo
  seguimiento se pone a 30 días y no entra a los bloques hasta esa fecha.

## Calificar y descartar

En la pestaña **Calificar** de la app, marcar Llamada o WhatsApp llena la
columna **Acción** (P) y la **Fecha calificación** (Q) si está vacía, igual
que hacerlo a mano. No aparecen quienes ya están en el negocio (segmentos de
líder o socio de Gano, señales "rango", "socio/Gano" o "línea directa", o
nombres con Diamante, Platino, Directo, Gano, GE o Socio).

**No agregar** marca "Sí" en la columna **AF** y copia a la persona a la
pestaña **Descartados**; no se borra de la hoja y ya no sale en Calificar ni
en los bloques. Para devolverla, borra el "Sí" de su columna AF.

## Velocidad

Para responder rápido, el programa guarda los contactos en la memoria
rápida de Google durante 5 minutos. Lo que registras desde la app se ve al
instante; lo que cambias **a mano en la hoja** aparece en la app en máximo
5 minutos.

## Nota por voz con Gemini

Al registrar una llamada toca **Dictar cómo te fue** y cuenta lo que pasó
("contestó, le interesa el café, llamarlo el viernes"). Gemini llena el
resultado, el estado, la nota y la fecha del próximo seguimiento; tú revisas
y tocas **Guardar en la hoja**. Usa la clave de Gemini guardada en la hoja
(no se envían teléfonos). El dictado es el de Google, así que la app no pide
permiso del micrófono.

## Eventos y presentaciones

Pestañas nuevas **Eventos** e **Invitados** (se crean solas). Desde la app
(Hoy → Eventos) creas el evento, invitas contactos y marcas Invitado,
Confirmó, Asistió o No asistió. Quien asiste queda con el seguimiento para
el día siguiente en Hoy. Los mensajes están en la pestaña Mensajes, en las
filas que empiezan por "Evento:" ({nombre}, {evento}, {fecha}, {lugar}).

## Sin internet

Las llamadas, los WhatsApp, los "no interesado" y los contactos nuevos que
registres sin internet quedan guardados en el celular y se envían solos
cuando vuelve la conexión, con la fecha y la hora en que los hiciste (hasta
7 días atrás). Si la app los reenvía, la hoja no los repite.

## Widget de la pantalla de inicio

Mantén presionado el fondo de la pantalla de inicio → Widgets → **Mi Red: hoy**.
Muestra cuántos faltan del bloque y los seguimientos, y el botón
**Empezar sesión** abre directo la sesión de llamadas. Se actualiza cada vez
que la app carga Hoy.

## Limpieza de la hoja

En Ajustes → **Limpieza de la hoja**: teléfonos repetidos (eliges cuál se
queda; recibe las notas y los conteos de los otros, y los otros se copian a
Borrados antes de quitarse), celulares sin +57, números incompletos y
contactos sin nombre. Cada cambio queda anotado en la pestaña **Limpieza**
con el valor anterior.

## Cumpleaños, etiquetas y seguimiento de la presentación

Columnas nuevas en "Contactos calificados" (se agregan solas):
**AH Cumpleaños (dd/mm)**, **AI Etiquetas** (separadas por coma) y
**AJ Vio la presentación** (fecha). En la ficha del contacto se editan el
cumpleaños y las etiquetas; en Contactos se filtra por etiqueta (o se busca
con `#etiqueta`). Los cumpleaños de hoy y de la semana salen en Hoy con el
botón **Felicitar**.

**Vio la presentación** (en la ficha, o al marcar "Asistió" en un evento)
arma el seguimiento: día 1 resolver dudas, día 3 testimonio, día 7 pedir la
decisión. Cada vez que registras el contacto pasa al siguiente paso. Los
mensajes están en la pestaña Mensajes ("Situación: Presentación día 1/3/7" y
"Situación: Cumpleaños").

## Calificación automática

Al registrar una llamada o WhatsApp la calificación (columna B) cambia sola:
Interesado/Agendado/Inscrito → A, Respondió → B (si estaba en C o D),
No interesado → D, y baja un nivel a las 3 y a las 5 llamadas sin respuesta.
Se apaga en "App Mi Red" → "Calificación automática (Sí/No)" = No. Si la
columna B es una fórmula, no se toca.

## Ingresos, catálogo y copias de seguridad

- Pestaña **Ventas**: cada venta, inscripción o comisión. En la app (Avance →
  Ingresos y comisiones) ves el mes, la meta y lo que falta para tu siguiente
  rango (la meta y el rango se guardan en "App Mi Red").
- Pestaña **Catálogo**: producto, precio, beneficios, enlace de foto y si se
  muestra. Desde la ficha de un contacto, **Enviar producto** lo manda por
  WhatsApp.
- **Copia de seguridad**: cada domingo a las 3 a. m. se guarda una copia de
  la hoja en la carpeta "Copias de Mi Red" de tu Google Drive (las últimas
  8). También desde el menú "Hacer copia de seguridad ahora" o en Ajustes de
  la app. Necesita el permiso de Google Drive: usa una vez
  "1. Configurar la hoja".

## Empezar desde cero: contactos del celular y hoja nueva

En la pantalla de conexión, **Empezar paso a paso** guía a una persona nueva:

1. **Cuenta de Google**: si no tiene, el botón abre la página oficial para crearla.
2. **Contactos del celular**: la app lee toda la agenda (pide el permiso de
   contactos) y los guarda solo en el teléfono, sin repetir números.
3. **Crear la hoja**: una hoja vacía (sheets.new) o el archivo .xlsx que arma
   la app con la pestaña "Contactos calificados" ya en el formato correcto.
4. **El programa**: la app trae este Código.gs para copiarlo o enviárselo (es
   más cómodo pegarlo desde un computador). Después: Mi Red App → 1.
   Configurar la hoja, publicar como aplicación web y "Ver datos de conexión".
   En una hoja vacía, "Configurar la hoja" crea las pestañas que faltan.
5. **Conectar**: al conectar, la app ofrece subir los contactos guardados
   (en tandas de 500; los repetidos no se duplican). Llegan a Calificar.

Con la hoja ya conectada: Ajustes → **Importar contactos del celular**.

## Rescatar interesados, idea de estado, arranque, reporte y logros

- **Interesados por rescatar** (Hoy): Interesado, Agendado o en seguimiento de
  la presentación, sin contacto hace 14 días o más y sin seguimiento ni cita
  futura. Mensaje "Situación: Retomar" en la pestaña Mensajes.
- **Idea para tu estado** (Hoy): Gemini propone un texto corto; el tema rota
  cada día y la idea del día se guarda (el botón ↻ pide otra).
- **Plan de arranque**: pestaña **Arranque** (SNo, Nombre, Inicio y la fecha
  en que se cumplió cada paso: Bienvenida día 0, Primer pedido día 2, Lista de
  100 día 7, Primera presentación día 14, Primera venta día 30). Empieza solo
  al registrar a alguien como Inscrito o una Inscripción, o desde la ficha.
- **Reporte del mes** (Avance): PDF con los números del mes y del anterior.
- **Retos y logros** (Avance): rachas con tu meta diaria, retos de la semana y
  del mes, e insignias.

## Video con seguimiento, termómetro, segunda oportunidad y más

- **Enviar video** (ficha del contacto): crea un enlace propio
  (`dirección-de-la-app-web?v=código`) y lo manda por WhatsApp con el mensaje
  "Situación: Video" (`{enlace}` se cambia por el enlace). Cuando la persona
  lo abre en su navegador, la pestaña **Videos** anota la fecha y las veces,
  el contacto queda con seguimiento hoy ("Vio el video: llámalo hoy") y sale
  en Hoy. La vista previa de WhatsApp no cuenta como abierto. Solo se sabe
  que abrió el enlace, no cuánto vio. El enlace del video se guarda en
  "App Mi Red" → "Enlace del video de presentación".
- **Termómetro de cierre** (Hoy → Termómetro y en la ficha): 0 a 100. Suma
  Agendado 50, Interesado 35, Respondió 15, vio la presentación 25, abrió el
  video en los últimos 7 días 20, cita futura 15, contacto en los últimos 3
  días 10; resta 2 por día sin contacto después del tercero (máx. 40) y 5 por
  llamada sin respuesta (máx. 15). 60+ caliente, 30+ tibio.
- **Segunda oportunidad** (Hoy): No interesado hace 90 días o más. Mensaje
  "Situación: Segunda oportunidad". La etiqueta `no volver` lo saca de la lista.
- **Duración de la llamada**: al volver a la app después de llamar, si
  estuviste 45 segundos o más se marca "Contestó" y la nota "Llamada de N min";
  si fue menos, "No contestó". Siempre se puede cambiar antes de guardar.
- **Pregúntale a tu hoja** (Hoy → Pregúntale): Gemini solo recibe la
  pregunta y la lista de segmentos; la convierte en un filtro y la búsqueda se
  hace en la hoja.
- **Tablero**: pestaña con embudo, contactos por semana, ingresos por mes y
  llamadas por hora, con gráficos. Se rehace cada mañana a las 5 a. m., desde
  el menú "Actualizar el tablero" o en Ajustes de la app. No escribas en ella.
- **Resumen semanal por correo**: cada domingo a las 6 p. m. llega al correo
  de la cuenta dueña de la hoja. Se apaga con "Resumen semanal por correo
  (Sí/No)" = No. Necesita el permiso de enviar correos: usa una vez
  "1. Configurar la hoja".

## Velocidad

- La memoria rápida de contactos dura 6 horas. Un activador la renueva cada
  hora antes de que venza, así la app casi nunca espera a que se lean todas
  las filas.
- Los cambios hechos a mano en "Contactos calificados" pasan a la memoria al
  momento (activadores `alEditar` y `alCambiar`, instalables, que conviven
  con el `onEdit` propio de la hoja).
- Del "Registro de contactos" solo se leen las filas de los días que se
  necesitan, no todo el registro.
- Los activadores se crean con "1. Configurar la hoja" (o ejecutando
  `configurarHoja` desde el editor).

## Socios (tu equipo directo)

- En la app: **Hoy → Socios**. Muestra la producción del equipo en el mes
  (puntos, ventas, inscritos) frente al mes pasado y una tarjeta por socio
  con su avance frente a la meta, sus prospectos en seguimiento, los que
  tocan hoy, los interesados y los inscritos.
- Al tocar un socio se ven sus **Seguimientos** (cambiar el estado, el
  próximo paso o la fecha, anotar algo, escribir por WhatsApp) y su
  **Producción** (puntos de los últimos 6 meses y lo registrado).
- **Agregar con Gemini**: escribe o dicta algo como "agrega a Carlos, Andrea
  y Julián, seguimientos de Andrés, se les presentó el 3 de enero del 2027"
  o "Lucía hizo 180 puntos". Antes de guardar se muestra lo que entendió
  para corregirlo (socio, personas, fecha, estado). Los teléfonos no se le
  envían a Gemini; el nombre del socio se busca en la hoja, no en Gemini.
- Las pestañas **Socios**, **Seguimientos de socios** y **Producción de
  socios** se crean solas la primera vez. Se pueden editar a mano. Un socio
  con "Activo" = No deja de salir en el panel.
- Los seguimientos de socios siguen los días 1, 3 y 7 desde la presentación
  y no se mezclan con tus contactos ni con tu bloque del día. En Hoy aparece
  un aviso cuando alguno toca.

## Ronda 8: recompra, llamada hablada, objeciones, rango, equipo, competencia y citas

- **Recompra**: en Hoy sale "Les toca volver a comprar" con los clientes de la
  pestaña Ventas cuya última compra fue hace 25 días o más (se cambia en "App
  Mi Red" → "Días para recompra"; el texto, en "Mensaje de recompra"). Al
  escribirles por WhatsApp se recuerda otra vez en 5 días si no compran; "Ya
  compró / no quiere" lo quita hasta la próxima venta.
- **Registrar la llamada hablando**: en "¿Cómo te fue?" toca "Dictar cómo te
  fue". Si dices algo como "quedamos el martes a las 7 de la noche", Gemini
  marca Agendado y al guardar crea la cita en la hoja y en Google Calendar.
- **Me dijo…** (en Hoy y en la ficha de cada contacto): dicta la objeción y
  Gemini da 3 respuestas cortas. Las que sirvan se guardan con "Me sirvió" en
  la pestaña **Objeciones** y la próxima vez salen primero.
- **Plan de rango** (Socios → bandera): escribe lo que pide tu siguiente rango
  (puntos personales, de grupo y socios activos). Muestra cuánto falta, cuánto
  por semana, quién aporta y qué socios están cerca de quedar activos. Tus
  puntos se registran con "Mis puntos" (quedan en "Producción de socios" como
  "Yo").
- **Segunda generación**: cada socio tiene "Entró con" (columna "Socio de
  (ID)" en la pestaña Socios, se agrega sola). El panel muestra tus socios
  directos; en la ficha de cada uno, la pestaña **Equipo** muestra los suyos y
  la producción del grupo. A Gemini se le puede decir "Pedro entró con Andrés".
- **Competencia del mes** (Socios → trofeo): ranking por puntos, inscritos o
  seguimientos, este mes o el pasado, para compartir como imagen.
- **Confirmar citas**: en Hoy sale "Confirma tus citas" con las de hoy y
  mañana: botón de WhatsApp con el mensaje ("Mensaje para confirmar cita") y
  "Confirmó". Con los avisos de citas activos llega un aviso a las 6 p. m. del
  día anterior y otro 1 hora antes.

## Ronda 9: referidos, cómo le fue, testimonios, inventario, viaje, segmentos y socios quietos

- **¿Cómo le fue?**: 3 a 10 días después de cada venta, en Hoy sale "Tus
  clientes" con el botón de WhatsApp ("Mensaje de seguimiento de venta"). Si
  le fue bien, la app te ofrece guardar su testimonio o agregar sus referidos.
  Al registrar una venta, el próximo seguimiento del contacto queda a 3 días.
- **Pide referidos**: 7 días después de una venta o una inscripción ("Días
  para pedir referidos"; el texto, en "Mensaje para pedir referidos"). Con "Me
  dio referidos" escribes o dictas un nombre y su teléfono por línea: quedan
  en la hoja con segmento Referido y la columna nueva **Referido por (SNo)**
  (se agrega sola). También desde la ficha de cada contacto → "Referidos".
  Progreso → Referidos muestra quién te trae más gente.
- **Testimonios** (Progreso, o en la ficha de un contacto → "Testimonio"):
  pestaña **Testimonios** con quién, beneficio, a quién le sirve, sus palabras
  y un enlace a la foto o el video. Desde la ficha de un contacto salen
  primero los que mejor le van (por segmento y notas) y se envían por WhatsApp.
- **Inventario** (Progreso): pestaña **Inventario**. Cada venta descuenta las
  unidades (el formulario de venta ahora tiene "Unidades") y en Hoy sale el
  aviso cuando quedan pocas. "Llegó pedido" suma lo que llegó.
- **Modo viaje** (Progreso): eliges la ciudad y salen tus contactos de allá,
  los más prometedores primero (agendados, interesados…), con llamar y
  WhatsApp con el mensaje de la visita y la fecha.
- **Qué contacto te funciona** (Progreso): por segmento, cuántos contestan,
  se interesan y se inscriben de los que contactaste, y cuál te rinde más.
- **Socios quietos**: en el panel de socios salen los que llevan 30 días o
  más sin producción ni seguimientos ("Días para reactivar socios"). Gemini
  escribe un mensaje para reactivarlos; después la app te muestra si
  "volvió a moverse". En Hoy sale un aviso cuando hay socios quietos.

## Próximas acciones de cada contacto

- En la ficha de cada contacto, la sección **Próximas acciones** → "Agregar
  acción": escribes qué vas a hacer (o tocas una de las rápidas: Llamar,
  Enviarle el video…), eliges el día (Hoy, Mañana, En 3 días, En 1 semana u
  otra fecha) y, si quieres, la hora. Un contacto puede tener varias.
- Quedan en la pestaña nueva **Acciones** (se crea sola). En Hoy sale "Tus
  acciones de hoy" con las de hoy y las atrasadas.
- La casilla la marca como hecha y queda en las notas del contacto ("Hecho:
  …"). El menú permite pasarla a mañana, a 1 semana, editarla o borrarla.
