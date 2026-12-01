# Anuncio C3 · Taller Maestro — crear los 3 videos en tu PC

## Qué necesitas (una sola vez)
1. **Python 3** (python.org) y **ffmpeg** (en Windows: `winget install ffmpeg`; Mac: `brew install ffmpeg`).
2. `pip install pillow`
3. La fuente Poppins Bold ya viene en `fonts/`. Los clips ya vienen en `src/`.

## Pasos
1. **Voces** (elige una):
   - Automático: consigue una clave en https://aistudio.google.com/apikey y corre
     `python voces.py` (con `GEMINI_API_KEY` definida, ver el archivo). Crea `voces/s1.wav`, `s2.wav`, `s3.wav`.
   - A mano: genera cada guion de `GUIONES.md` en Gemini y guárdalos como `voces/s1.wav` (V1), `voces/s2.wav` (V2), `voces/s3.wav` (V3). También sirven `.mp3`.
2. **Videos:** `python build.py` → quedan en `videos/` (TM-C3_V1_dolor.mp4, V2_curvas, V3_oferta).

## Qué hace `build.py`
- Una sola voz continua por video, sin subtítulos; solo un gancho corto al inicio.
- Corta los planos al ritmo de la voz y cierra con tarjeta de oferta (≈3 s) sobre video en movimiento.
- Ruido de taller solo del clip de la tijera, por debajo de la voz. Normaliza volumen (-16 LUFS).
- Si la voz sale lenta y el video pasa de ~16 s, vuelve a generarla pidiendo ritmo más rápido.

## Para cambiar algo
- Textos y orden de planos: diccionario `VARS` dentro de `build.py`.
- Planos usados: `src/sata.mp4` (tijera), `src/igDdo.mp4` (cabezal en curva), `src/igDdG.mp4` (mandril y corte recto).
- Aviso: son clips de terceros; Meta puede reclamar derechos. Mejor reemplazarlos por tomas propias.
