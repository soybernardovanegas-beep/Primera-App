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
