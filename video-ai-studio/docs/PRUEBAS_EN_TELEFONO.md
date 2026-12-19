# Lista de pruebas en el teléfono

Marca cada punto con un video corto (1–2 min) y otro largo (15+ min). Anota modelo del teléfono y qué falló (captura incluida).

## Edición
- [ ] Importar video; el cabezal avanza solo al reproducir (barra de posición y regla de tiempo se mueven).
- [ ] Arrastrar la línea de tiempo: derecha = atrás, izquierda = adelante. Zoom con pellizco y con el control.
- [ ] Dividir, duplicar, eliminar, deshacer/rehacer. Con 2 clips: «Mover ←/→».
- [ ] Velocidad 1.2x: la vista previa y el exportado la respetan.
- [ ] Color: brillo, contraste, saturación y temperatura cambian la vista previa.
- [ ] Zoom a la imagen (pellizco sobre el video) y cuadrícula.

## Audio
- [ ] Agregar música; arrastrar su barra naranja; botones ±0,1 s / 1 s.
- [ ] Voz en off con audífonos; barra roja en el carril.
- [ ] «Bajar la música cuando hay voz» y exportar: la música baja mientras se habla.

## Subtítulos
- [ ] Servicio configurado (dirección https + código). Generar con IA en un video largo (se parte en tramos de 5 min).
- [ ] Menú «Aa»: tamaño, forma (rectángulo / redondeado / sin fondo), letra, colores, posición.
- [ ] Exportar y comparar con la vista previa (letra, centrado por líneas, fondo redondeado).
- [ ] Cortar o borrar un tramo después de subtitular: los subtítulos siguen a lo que se dice.
- [ ] Diccionario: «mal=bien» se aplica al generar y con «Guardar y aplicar».
- [ ] «Podcast en 1 paso»: quita pausas, subtitula y aplica el estilo.

## Exportación
- [ ] «Probar 10 s desde aquí» antes de exportar todo.
- [ ] Exportar completo: al terminar la app compara la duración del archivo con la de la línea de tiempo. Si avisa diferencia, anota los dos números.
- [ ] Estabilizar un clip (máx. 90 s) y exportar.
- [ ] «Compartir proyecto» genera un .json con las ediciones (sin los videos).

## Si algo falla
IA → «Registro de fallos»: copia el texto (puede nombrar archivos del teléfono; revísalo).

## Lista de prueba: reels, música, reencuadre, muletillas (v21)
1. **Crear reels con IA** (IA → Edición automática): ¿se generan los subtítulos solos si faltan? ¿la propuesta muestra título, motivo y ♪? Al aplicar, ¿aparecen proyectos "Reel N – título"?
2. **Música:** abre un reel, dale play: ¿suena la canción baja y se corta limpio? Exporta: ¿entra y sale suave? ¿baja cuando hablan? ¿salta la intro ("desde 0:08" en la propuesta)?
3. **Título de gancho:** ¿aparece arriba en los primeros 3 s del reel?
4. **Exportar todos los reels** (pestaña Proyectos): ¿exporta uno por uno, y "Guardar todos"/"Compartir todos" funcionan?
5. **Reencuadre a vertical** (video horizontal, preset vertical): ¿la vista previa y el exportado muestran a la persona centrada? Es una posición fija por clip; no sigue movimiento.
6. **Muletillas:** activa "Incluir muletillas", genera subtítulos, toca "Quitar muletillas". El modelo puede no conservar los "eh": si no encuentra, es esperable.
7. **Diagnóstico** (IA → Soporte): comparte el texto si algo tarda o falla.
8. **Uso del equipo** (IA → Soporte): solo con el código de administrador (`ADMIN_CODE` en el servicio).

## Lista de prueba: mejoras del editor (v23)
1. **Video repetido:** importa dos veces el mismo video. Debe salir «Ese video ya está en el proyecto» con «Agregar otra vez» / «No agregar». Un video distinto no debe preguntar.
2. **Autoguardado:** arriba del editor debe leerse «Guardando…» y luego «Guardado ahora / hace N s». Haz un cambio, sal de la app con el botón de inicio y ábrela: el cambio debe estar.
3. **Revisión antes de exportar:** deja dos copias del mismo tramo (o silencia todos los clips sin música) y toca «Exportar MP4»: debe listar el aviso con «Exportar igual» / «Volver a editar». Un proyecto limpio exporta directo, sin preguntar.
4. **Ver todo:** con un video largo, el botón junto al zoom debe mostrar toda la línea de tiempo.
5. **Reordenar:** con 2 o más clips, mantén pulsado un bloque y arrástralo a otro lugar; al soltar debe quedar ahí (y «Deshacer» lo regresa en un solo paso). Un toque o un arrastre normal no deben mover clips.
6. **Historial:** botón «Historial» en la barra de herramientas: lista las acciones por nombre; tocar una vuelve a ese punto.

## Lista de prueba: podcast largo con música (v24)
Requiere el servicio de transcripción configurado y canciones en IA → «Mi música».
1. IA → «Podcast largo: edición automática». Elige «Elegida por IA», deja «Quitar muletillas» apagado la primera vez y toca «Editar podcast completo». En un video de 1 h tarda varios minutos (transcribe por partes de 5 min).
2. Al terminar, el mensaje debe decir cuánto se acortó, cuántos subtítulos y qué canciones eligió para intro y salida (con el motivo). Si dice que usó el orden de la biblioteca, lo explica.
3. En el Editor, la línea de tiempo muestra dos barras naranja: «Intro · …» al inicio (8 s) y «Salida · …» al final (20 s). Dale play al inicio y al final.
4. Exporta: ¿la intro suena sola al inicio y se va suave? ¿La salida baja cuando hablan y sube cuando el locutor calla? ¿Terminan justo con el video?
5. «Solo música de intro y salida» cambia únicamente la música (reemplaza las anteriores).
6. Si algo no te gusta: Editor → «Historial» y vuelve al punto anterior.
No verificado en teléfono: el volumen real de la intro/salida y que la salida se oiga con claridad bajo la voz (ajustable desde el panel «Música y voz en off»).

## Quitar silencios sin comer el inicio (v28)
1. Con un video donde ya quitaste silencios antes: Editor → «Historial» → vuelve a «Inicio» (o al punto anterior a «Quitar silencios») y repite IA → «Analizar silencios».
2. Revisa los primeros segundos y el arranque de cada frase: no deben quedar recortados. Repetir la operación varias veces no debe seguir comiendo audio.

## v30 — Tareas en segundo plano
1. Al abrir la app por primera vez te pedirá permiso de notificaciones: acepta (solo sirve para ver el avance).
2. Inicia una transcripción larga o un export. Debe aparecer una notificación "Video AI Studio" con la barra de avance.
3. Abre otra app o bloquea el teléfono 2–3 minutos y vuelve: la tarea debe seguir (o haber terminado), sin error de DNS/conexión.
4. Al terminar o cancelar, la notificación desaparece.
5. Si aun así se corta: Ajustes → Aplicaciones → Video AI Studio → Batería → "Sin restricciones".

## v32 — Subidas más chicas y con reintento inmediato
1. Transcribe un video largo (varios minutos): ahora se divide en partes de 2 min (p. ej. "parte 1 de 7") y cada envío pesa ~0,7 MB.
2. Si la conexión se corta, la app reintenta sola 2 veces seguidas (1,5 s y 4 s) con conexión nueva antes de mostrar el aviso.
3. Si aun así falla, el aviso dice "Motivo: …". Prueba con datos móviles y con Wi-Fi para comparar.

## v34 — Podcast completo reutiliza subtítulos
1. Con un proyecto que ya tiene subtítulos de todo el video y sin silencios nuevos que cortar, "Editar podcast completo" (sin "Quitar muletillas") no extrae audio ni transcribe: aplica el estilo y la música enseguida. El mensaje final dice "usé los que ya tenías".
2. Con "Quitar muletillas" activado, sí vuelve a transcribir (modo literal).

## v35 — Música mejorada y textos animados
**Música**
1. IA → Mi música: las canciones nuevas se analizan al subirlas (energía, ritmo, volumen). Las que ya tenías se analizan la primera vez que pidas música «por IA» (verás «Escuchando tus canciones…»; con muchas canciones tarda).
2. Las canciones sin estilos reciben sugerencias automáticas (tranquila, energética…). Los estilos que tú pusiste no se tocan.
3. Prueba un reel o un podcast con música «Elegida por IA»: la explicación de la elección debe mencionar energía/tono. El volumen de la música queda parejo entre canciones fuertes y suaves.
**Textos animados**
4. Editor → Texto: al crear o editar un texto hay «Animación» (Sin animación, Aparecer, Pop, Subir). Mira la vista previa y exporta un tramo corto («Probar 10 s») para comprobar que se ve igual.
5. IA → «Textos animados según lo que se dice»: con subtítulos hechos, «Resaltar cifras (sin IA)» pone precios y porcentajes; «Ideas clave con IA» pide a la IA (solo se envía texto). Se deshace desde «Historial».

## v36 – textos mejor ubicados y música con IA en el editor
- Crea un reel de un video horizontal con «título de gancho»: el título debe quedar en la franja de arriba, sin tapar la cara; los subtítulos abajo.
- IA → Textos animados: en horizontal las cifras/ideas salen arriba; en vertical, bajo la cara (zona media-baja).
- Editor → «Música y voz en off» → «Música con IA (de tu biblioteca)»: debe agregar una canción, con mensaje del motivo; se deshace desde «Historial».
- La posición vertical de textos y subtítulos ahora llega hasta abajo (0.06–0.92).

## v37 – las canciones se escuchan una sola vez
- Primera vez con la IA de música: «Escuchando tus canciones (solo esta vez)…». Cancela a la mitad y vuelve a pedirlo: debe seguir donde quedó, no desde cero.
- Para elegir música de otros reels o clips ya no debe volver a aparecer ese mensaje (salvo canciones nuevas).

## v38 – ocultar subtítulos
- Editor (junto a «Aa») o IA → Subtítulos: «Ocultar subtítulos». Deben desaparecer de la vista previa y del video exportado; al mostrarlos vuelven (no se borran). Se deshace desde «Historial» y queda guardado en el proyecto.

## v39 – imágenes con IA, sincronía de labios y subtítulos
- IA → «Imágenes con IA (para reels)»: pide confirmación y muestra el costo. Crea N imágenes con Gemini; deben aparecer con animación en la vista previa y en el video exportado. Antes de usarla, en Render puede hacer falta `IMAGE_MODEL` (por defecto `gemini-2.5-flash-image`; si da 404, cambia al nombre vigente). Tope diario: `IMAGE_DAILY_LIMIT` (80 por defecto).
- Horizontal: la imagen va en la esquina superior derecha; vertical: centrada, a media altura. Se quitan desde el mismo panel.
- Labios: quita silencios en un video de varios minutos, exporta y mira al final del video: la voz debe seguir al movimiento de los labios (antes se desfasaba por cada corte).
- Subtítulos: genera los subtítulos DESPUÉS de quitar silencios; al final del video deben coincidir con la voz. Si quedan 0,1–0,5 s corridos, usa IA → Subtítulos → «Antes/Después».

## v40 – el código del servicio ya no se pierde
- Configura el servicio (dirección y código) una vez. Crea un proyecto nuevo (Inicio → nuevo): IA → Subtítulos → «Servicio» debe seguir con los datos guardados y «Generar con IA» funcionar sin pedirlos otra vez. Lo mismo con tu música y el diccionario.

## v41 – música más suave y reels de tramos elegidos
- Podcast con música de intro/salida: la entrada debe sonar más baja, subir poco a poco (≈2,5 s) y apagarse progresivamente (intro ≈4,5 s, salida ≈8 s). La música de reels también se apaga en ≈3 s.
- IA → Edición automática → «Reels de tramos que yo elijo»: en Editor mueve el cabezal, vuelve a IA, «Marcar inicio»; mueve el cabezal al final, «Agregar tramo». Con 1 o más tramos: «Crear reels de estos tramos» → ves la propuesta → «Crear proyectos». Usa la música y el gancho elegidos arriba.

## v42 – encuadre: ver más del cuadro
- Con un video HORIZONTAL: Editor → selecciona el clip → «Zoom a la imagen» → «Cuánto del cuadro se ve»: «Llenar pantalla» (como antes, ~1/3 del ancho), «Medio» (~la mitad) y «Todo el cuadro» (con barras arriba y abajo). Debe verse igual en la vista previa y en el video exportado. En videos verticales no cambia nada.
- IA → Reels → «Encuadre de los reels»: por defecto «Medio». Crea un reel y revisa que la persona se vea más completa; el gancho y los subtítulos caen en las barras.

## v43 — Se conserva el desplazamiento al cambiar de pestaña
1. En Editor baja hasta el final, ve a IA, vuelve a Editor: debe quedar donde estabas (no arriba).
2. Igual con IA, Plantillas y la lista de Proyectos.

## v44 — Encuadre de reels al exportar
1. Exporta un reel de un video horizontal con encuadre "Medio": la persona debe verse centrada, sin barra negra a un lado (solo arriba/abajo).
2. El texto del gancho debe verse completo y centrado, no cortado por la izquierda.

## v45 — Encuadre al exportar (cambio de método)
El "ver más del cuadro" ahora recorta una ventana más ancha del video y la acomoda con barras arriba y abajo (antes se encogía la imagen y el tamaño del cuadro cambiaba). Exporta un reel con "Medio": sin franja negra lateral, persona centrada.

## v46 — Reels con la persona centrada
Al crear reels, la app busca a la persona (caras; si no, movimiento) en cada video de origen y centra el recorte vertical en ella. Antes los reels quedaban con recorte al centro y la persona salía ladeada. Crea un reel y exporta: la persona debe verse centrada.

## v47 — Control manual de "Centrar a la persona" + datos del video original
En Editor → Zoom/encuadre: slider "Centrar a la persona" (-1…1) y una línea con resolución, giro, fps y códec del original. Úsalo para centrar a mano y compara vista previa vs exportación.

## v48 — La vista previa muestra lo mismo que la exportación (zoom + posición)
La vista previa calculaba la posición del zoom contando también el ajuste del cuadro; la exportación no. Ahora coinciden. Si un clip tiene "Posición horizontal" movida (zoom > 100 %), la vista previa ya muestra el corrimiento igual que el video exportado. "Quitar zoom" lo deja centrado.

## v49 — Mejoras de uso
1. Editor → Encuadre: chips de cuadro arriba; zoom/posición/persona en «Ajustes avanzados»; si un clip tiene zoom o imagen movida aparece aviso amarillo y «Restablecer zoom y posición».
2. Línea de tiempo: cada clip muestra un fotograma de fondo y una línea «⚠ zoom… · imagen movida · 1.2x · cuadro…» cuando hay valores especiales.
3. Proyectos: buscador y filtro Todos/Reels/Otros, con conteo.
4. IA: tarjeta «Ruta para crear reels» arriba (✓ hecho, ▶ siguiente).
5. IA → Soporte → «Ver mi uso de hoy»: avisa (⚠) al 80 % del límite; el uso del equipo ahora incluye imágenes.
Ya existían: «Probar 10 s desde aquí» (Editor → Exportar) y «Exportar todos los reels» (Proyectos).

## v50 — Cinco mejoras (2, 4, 5, 7, 10)
1. **Palabras clave en color:** Editor → «Aa» → «Palabras clave en color» (+ color). Se ve en vista previa y al exportar: 1–2 palabras por subtítulo (cifras primero, luego las más largas).
2. **Nivelar volumen:** IA → «Nivelar volumen de la voz entre clips» → ver la propuesta → Aplicar (se puede deshacer). Útil con varios clips de distinto volumen.
3. **Paquetes de estilo:** IA → reels → «Guardar estilo actual como paquete»; «Usar» lo aplica (estilo de subtítulos del video abierto, encuadre, formato, gancho y música).
4. **Marcas de proyecto:** Proyectos → botón «Estado» (Revisar / Listo para publicar / Descartado) y filtros Revisar / Listos / Descartados.
5. **Aviso al terminar:** inicia una exportación larga (>10 s), sal de la app: al terminar llega una notificación «listo» (si diste permiso de notificaciones). No avisa si la app está a la vista.

## v51 — Menos scroll: pestañas y vista previa fija
1. Editor: la vista previa y los botones de reproducción quedan fijos arriba; abajo se desplazan línea de tiempo, herramientas y una fila de pestañas (Clip · Encuadre · Imagen · Texto · Audio · Exportar). Solo se muestra una categoría a la vez.
2. IA: pestañas Reels · Subtítulos · Audio · Creativo · Soporte (la «Ruta para crear reels» está en Reels).
3. Comprueba: que el pellizco/arrastre sobre la vista previa sigue funcionando, que al cambiar de pestaña no pierdes la posición, y que en pantallas pequeñas la vista previa fija no estorba.

## v52 — Imágenes con IA más completas
El servidor ahora pide escenas ricas (sujeto, elementos de apoyo, fondo con profundidad, luz, paleta, ángulo) en estilo 3D pulido, y la app acepta descripciones de hasta 800 caracteres. Se activa al desplegarse el servidor (Render lo hace solo al subir el cambio). Genera 2 o 3 imágenes y compara con las de antes.

## v53 — Imágenes IA dentro de los recuadros verdes de Instagram
1. Abre un video vertical con subtítulos → IA → Creativo → «Agregar imágenes con IA».
2. Las imágenes alternan: la 1.ª va en el recuadro de abajo (≈16:9), la 2.ª en el de arriba (banda ancha ≈21:9), la 3.ª abajo, etc.
3. Revisa en la vista previa con la guía de zona segura de Instagram: cada imagen debe quedar dentro de su recuadro verde, y lo mismo en el video exportado.
4. Nota: las medidas de los recuadros se estimaron a partir de tu captura; si quedan corridos, dime en qué lado y cuánto. Los subtítulos (y el gancho los primeros 3 s) pueden tapar parte de las imágenes porque comparten esa zona.
5. Los proyectos viejos no cambian: sus imágenes cuadradas siguen igual.

## v54 — Subtítulos con animaciones
1. Editor → pestaña Texto/Subtítulos → «Diseño de subtítulos» → fila «Animación de entrada»: Aparecer, Pop, Subir suave, Zoom cine, Rebote, Palabra por palabra.
2. Botón «Estilo premium» (fondo redondeado + palabras clave en color + Pop).
3. Reproduce en la vista previa y luego exporta unos segundos («Probar 10 s»): la animación debe verse igual en el video guardado.
4. Revisa que no se corte ni parpadee el subtítulo al entrar/salir, y que «Palabra por palabra» no se adelante mucho a la voz (los tiempos son aproximados).
5. Proyectos viejos quedan en «Sin animación».

## v55 — Los reels siempre salen verticales
1. Abre un reel creado antes (nombre «Reel N – …», el que se veía en 16:9 con barras negras): ahora debe abrirse en vertical 9:16.
2. Para reels nuevos: IA → «Crear reels» desde un proyecto en horizontal; cada reel nuevo debe quedar vertical y con la persona centrada.
3. «Exportar todos los reels» exporta en 1080×1920. Revisa en la galería que no haya barras negras a los lados.
4. Los reels viejos que se crearon en horizontal no tenían centrado de persona; si se ven mal encuadrados, vuelve a crearlos.

## v56 — La transcripción por partes guarda su avance
1. Con un video largo (varias partes), IA → Subtítulos → «Generar con IA». Cuando ya vaya en la parte 3 o más, pulsa «Cancelar» (o cierra la app desde recientes).
2. Vuelve a pulsar «Generar con IA» sin tocar el video: debe saltarse las partes ya hechas y al final avisar «Retomé N de M partes que ya estaban listas».
3. Si el servicio se satura y falla, el mensaje dice cuántas partes quedaron guardadas; al reintentar continúa desde ahí.
4. Si cortas, cambias la velocidad, el volumen o el idioma, el avance se descarta a propósito (el audio sería distinto) y empieza de cero. El avance guardado caduca a las 48 h.

## v57 — Exportar videos largos sin «no responde»
1. Exporta un video largo (10+ min) con muchos cortes. Antes la app se congelaba al empezar («Video AI Studio no responde»); ahora el inicio debe ser casi inmediato y la barra debe avanzar.
2. Si aun así aparece el aviso, elige «Esperar» y dime en qué minuto/porcentaje ocurrió.

## v58 — Exportación de videos largos: más paciencia del muxer
1. Antes la exportación del video de 17 min abortaba con ERROR_CODE_MUXING_TIMEOUT («no output sample written in the last 10000 ms»). Ahora el límite es 120 s entre muestras.
2. Prueba exportar en 720p el video largo. Si aún se atasca, el mensaje ahora lo explica y sugiere exportar por partes.

## v59 — Exportación por partes para videos largos (> 6 min)
1. Exporta el video largo (17 min) en 720p primero. Verás «Parte 1 de N: Exportando video…», luego «Uniendo las N partes…».
2. Reproduce el MP4 final de principio a fin: revisa los empalmes (cada ~3 min) buscando clics de audio, saltos de imagen, música que baja o sube, y que el audio siga sincronizado con los labios al final.
3. Prueba el guardado: empieza a exportar, cancela a mitad (o deja que falle) y vuelve a exportar sin tocar nada: debe decir «Retomé X de N partes».
4. Videos de 6 min o menos, o de un solo clip largo, se exportan como siempre (sin partes).
5. Los subtítulos/textos que cruzan un empalme se muestran en las dos partes (puede repetirse su animación de entrada).

## v60 — Orden de los clips y sacar un clip como reel
1. Editor → pestaña «Clip»: arriba hay una tarjeta «Orden de los clips y reels» con todos los clips en orden (número, nombre, desde–hasta, duración).
2. Flechas ↑ ↓ de cada fila: suben o bajan ese clip; el video y la línea de tiempo se reordenan (se puede deshacer).
3. Toca un clip: aparecen «Crear reel (proyecto)» (crea un proyecto «Reel N – …» vertical con ese clip y sus subtítulos, el video actual no cambia) y «Exportar como reel» (exporta ya un MP4 vertical de ese clip, centrando a la persona).
4. Con cientos de clips la lista muestra 30 alrededor del seleccionado; selecciona otro en la línea de tiempo para moverte.
