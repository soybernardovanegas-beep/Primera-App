#!/usr/bin/env python3
"""Taller Maestro - anuncio C3 (v2): 3 variantes, una sola voz continua, poco texto.

Cada variante usa UNA narración (un solo archivo de voz, Gemini TTS) y planos
de la carpeta de Drive: tijera cortando lámina, cabezal cortando en curva,
cabezal en el mandril. Texto en pantalla mínimo: una línea de gancho al inicio
y la tarjeta de oferta al final. Sin subtítulos.

Uso: python3 build.py [carpeta_trabajo]   (trabajo/src con los clips y trabajo/voces/s1..s3.(wav|mp3|m4a))
"""
import os, re, subprocess, sys
from PIL import Image, ImageDraw, ImageFont

W, H, FPS = 1080, 1920, 30
WORK = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "videos")
SRC, TTS, TMP = (os.path.join(WORK, d) for d in ("src", "voces", "tmp"))
FONT = next(p for p in (os.path.join(WORK, "fonts", "Poppins-Bold.ttf"),
                        "/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf") if os.path.exists(p))
YEL, ORA, BLK, WHT = (255, 201, 0), (255, 106, 0), (0, 0, 0), (255, 255, 255)
os.makedirs(OUT, exist_ok=True); os.makedirs(TMP, exist_ok=True)

# planos: (archivo, inicio, máx. segundos sin texto/cambio de escena)
TIJ1 = ("sata.mp4", 16.0, 3.2)     # tijera cortando lámina
TIJ2 = ("sata.mp4", 23.2, 1.8)     # tijera: borde de la lámina cortada
LAMINA = ("sata.mp4", 9.0, 1.8)    # lámina sobre la mesa
CURVA1 = ("igDdo.mp4", 16.0, 2.0)  # cabezal cortando círculo
CURVA2 = ("igDdo.mp4", 18.0, 2.0)  # cabezal cortando curva en lámina grande
CURVA3 = ("igDdo.mp4", 20.0, 2.0)  # cabezal cortando curva
CURVAY_A = ("dk1539.mp4", 8.0, 1.7)   # cabezal cortando curva en lámina amarilla
CURVAY_B = ("dk1539.mp4", 9.7, 1.7)   # (continúa la curva)
RECTO2 = ("dk1539.mp4", 6.2, 1.7)     # corte recto, cinta de metal que se enrolla
BLANCA = ("dk1539.mp4", 11.4, 2.6)    # corte recto en lámina blanca
AZUL = ("dk1632.mp4", 8.0, 4.5)       # cabezal cortando perfil azul
MANDRIL = ("igDdG.mp4", 21.0, 4.0)  # cabezal en el mandril del taladro
RECTO = ("igDdG.mp4", 14.0, 3.0)   # cabezal cortando recto

# Una lista de planos por frase del cuerpo. El cierre se parte en dos: la parte del
# precio (sobre video en movimiento + banner fijo) y la tarjeta final (<= ~3 s) que
# va encima de un clip en movimiento oscurecido.
FONDO = ("dk1632.mp4", 8.0, 4.5)    # fondo en movimiento de la tarjeta final
PRECIO = [BLANCA, CURVAY_A]         # planos mientras se dice el precio (cada variante puede definir "precio_clips")
VARS = {
    "V1_dolor":  dict(voz="s1", gancho="¿CANSADO DE LA TIJERA?", extra="",
                      frases=[("¿Cansado de la tijera que tuerce la lámina?", [TIJ1]),
                              ("Mira cómo queda: se tuerce y cansa.", [TIJ2, LAMINA]),
                              ("Con tu taladro y este cabezal cortas derecho y en curva. No incluye taladro.", [CURVAY_A, CURVAY_B, AZUL])],
                      precio_clips=[BLANCA, CURVAY_A],
                      precio="Cabezal cortador, ochenta y nueve mil novecientos, mucho menos que una cizalla eléctrica.",
                      cierre="Envío gratis y pagas al recibir."),
    "V2_curvas": dict(voz="s2", gancho="ASÍ CORTA CURVAS EN LÁMINA", extra="",
                      frases=[("Mira cómo corta curvas en lámina, solo con tu taladro.", [CURVAY_A, CURVAY_B]),
                              ("Con la tijera se tuerce y cansa.", [TIJ1, TIJ2]),
                              ("Con el cabezal cortas derecho y en curva. No incluye taladro.", [RECTO2, AZUL])],
                      precio_clips=[BLANCA, CURVAY_A],
                      precio="Uno por ochenta y nueve mil novecientos, dos por ciento treinta y nueve mil novecientos.",
                      cierre="Envío gratis y pagas al recibir."),
    "V3_oferta": dict(voz="s3", gancho="TU TALADRO, COMO CIZALLA", extra="GARANTÍA 10 DÍAS",
                      frases=[("Convierte tu taladro en cizalla por menos de noventa mil pesos.", [MANDRIL]),
                              ("Se pone en el mandril y listo. No incluye taladro.", [RECTO2, BLANCA]),
                              ("Olvídate de la tijera.", [TIJ2, CURVAY_A, CURVAY_B])],
                      precio_clips=[AZUL, BLANCA],
                      precio="Cabezal cortador, ochenta y nueve mil novecientos.",
                      cierre="Envío gratis, pagas al recibir y diez días de garantía."),
}


def run(cmd):
    subprocess.run(cmd, check=True)


def dur(p):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", p]))


def font(sz):
    return ImageFont.truetype(FONT, sz)


def ctext(d, text, y, sz, fill, maxw=W - 140):
    f = font(sz)
    while d.textlength(text, font=f) > maxw and sz > 20:
        sz -= 2; f = font(sz)
    d.text((W / 2, y), text, font=f, fill=fill, anchor="mm")


def ov_gancho(text, path):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle([60, 330, W - 60, 450], radius=30, fill=BLK + (205,))
    ctext(d, text, 390, 56, YEL, W - 180)
    im.save(path)


def ov_precio(path):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle([0, 290, W, 389], fill=YEL)
    ctext(d, "CABEZAL CORTADOR · $89.900", 340, 52, BLK)
    im.save(path)


def ov_cierre(extra, path):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle([50, 380, W - 50, 1300], radius=40, fill=BLK + (150,))
    ctext(d, "TALLER MAESTRO", 450, 64, ORA)
    ctext(d, "$89.900", 640, 200, YEL)
    ctext(d, "2 POR $139.900  ·  3 POR $179.900", 800, 44, WHT)
    ctext(d, "ENVÍO GRATIS · PAGAS AL RECIBIR", 900, 44, YEL)
    if extra:
        ctext(d, extra, 965, 40, WHT)
    d.rounded_rectangle([160, 1130, W - 160, 1220], radius=45, fill=(37, 211, 102))
    ctext(d, "ESCRÍBENOS POR WHATSAPP", 1175, 40, BLK)
    im.save(path)


def plano(clip, t, out, ov=None, ov_t=None, dim=False):
    """Plano vertical 1080x1920 de t s. Audio: ruido de taller solo del clip de la tijera
    (los clips del cabezal traen voz/música ajenas, van en silencio)."""
    f, s = clip[0], clip[1]
    vf = f"scale={W}:{H}:force_original_aspect_ratio=increase,crop={W}:{H},setsar=1,fps={FPS}"
    if dim:
        vf += ",boxblur=6:1,eq=brightness=-0.42"
    inputs = ["-ss", str(s), "-t", f"{t + 0.3:.3f}", "-i", os.path.join(SRC, f)]
    chain = f"[0:v]{vf}"
    if ov:
        enable = f":enable='lt(t,{ov_t})'" if ov_t else ""
        chain += f"[b];[b][1:v]overlay=0:0{enable}"
        inputs += ["-i", ov]
    fc = chain + f",trim=duration={t:.3f},setpts=PTS-STARTPTS[v];"
    if f == "sata.mp4":
        fc += f"[0:a]atrim=0:{t:.3f},asetpts=PTS-STARTPTS,aresample=48000,aformat=channel_layouts=mono[a]"
    else:
        fc += f"anullsrc=r=48000:cl=mono,atrim=0:{t:.3f}[a]"
    run(["ffmpeg", "-v", "error", "-y"] + inputs + ["-filter_complex", fc, "-map", "[v]", "-map", "[a]",
         "-c:v", "libx264", "-crf", "19", "-pix_fmt", "yuv420p", "-r", str(FPS), "-c:a", "aac", "-b:a", "192k", out])


def pausas(wav):
    r = subprocess.run(["ffmpeg", "-i", wav, "-af", "silencedetect=n=-38dB:d=0.10", "-f", "null", "-"],
                       capture_output=True, text=True).stderr
    ini = [float(x) for x in re.findall(r"silence_start: ([\d.]+)", r)]
    fin = [float(x) for x in re.findall(r"silence_end: ([\d.]+)", r)]
    return [((a + b) / 2) for a, b in zip(ini, fin)]


def build(name, c):
    # voz única: recorte de silencios en extremos + colchón
    import glob
    cand = sorted(glob.glob(os.path.join(TTS, c["voz"] + ".*")))
    if not cand:
        sys.exit(f"Falta el audio de voz: {TTS}/{c['voz']}.wav (o .mp3). Ver README.md")
    raw = cand[0]
    voz = os.path.join(TMP, name + "_voz.wav")
    run(["ffmpeg", "-v", "error", "-y", "-i", raw, "-af",
         "silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,"
         "silenceremove=stop_periods=-1:stop_duration=0.22:stop_threshold=-40dB:stop_silence=0.12,atempo=1.08,"
         "adelay=150:all=1,apad=pad_dur=0.3,afade=t=in:d=0.035", "-ar", "48000", "-ac", "1", voz])
    total = dur(voz)
    ps = pausas(voz)
    # límites por proporción de caracteres, ajustados a la pausa más cercana
    textos = [f[0] for f in c["frases"]] + [c["precio"], c["cierre"]]
    n = sum(len(x) for x in textos)
    acum, lim = 0, []
    for x in textos[:-1]:
        acum += len(x)
        est = 0.15 + (total - 0.6) * acum / n
        lim.append(min(ps, key=lambda p: abs(p - est)) if ps else est)
    # la tarjeta final no debe pasar de ~3 s
    lim[-1] = max(lim[-1], total - 3.0) if total - lim[-1] > 3.0 else lim[-1]
    nf = len(c["frases"])
    cortes = [0.0] + lim[:-1]
    partes, k = [], 0
    for (txt, clips), a, b in zip(c["frases"], cortes, lim):
        d = (b - a) / len(clips)
        for clip in clips:
            if d > clip[2] + 0.05:
                print("  AVISO", name, clip[:2], "pide", round(d, 2), "s, máx", clip[2])
            ov = None
            if k == 0:
                ov = os.path.join(TMP, name + "_g.png"); ov_gancho(c["gancho"], ov)
            o = os.path.join(TMP, f"{name}_p{k}.mp4")
            plano(clip, round(d, 3), o, ov, 2.6 if ov else None)
            partes.append(o); k += 1
    # parte del precio: video en movimiento + banner fijo con el precio
    ovp = os.path.join(TMP, name + "_pr.png"); ov_precio(ovp)
    pc = c.get("precio_clips", PRECIO)
    d = (lim[nf] - lim[nf - 1]) / len(pc)
    for clip in pc:
        o = os.path.join(TMP, f"{name}_p{k}.mp4")
        plano(clip, round(d, 3), o, ovp)
        partes.append(o); k += 1
    # tarjeta final: texto sobre clip en movimiento oscurecido
    ovc = os.path.join(TMP, name + "_c.png"); ov_cierre(c["extra"], ovc)
    o = os.path.join(TMP, f"{name}_pc.mp4")
    plano(FONDO, round(total - lim[nf], 3), o, ovc, None, dim=True)
    partes.append(o)
    lst = os.path.join(TMP, name + "_l.txt")
    open(lst, "w").write("".join(f"file '{p}'\n" for p in partes))
    vid = os.path.join(TMP, name + "_vid.mp4")
    run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", lst, "-c", "copy", vid])
    final = os.path.join(OUT, f"TM-C3_{name}.mp4")
    # voz al frente; ruido de taller (tijera) por debajo
    run(["ffmpeg", "-v", "error", "-y", "-i", vid, "-i", voz, "-filter_complex",
         "[0:a]volume=0.5[b];[1:a][b]amix=inputs=2:duration=first:normalize=0,loudnorm=I=-16:TP=-1.5:LRA=11[a]",
         "-map", "0:v", "-map", "[a]", "-c:v", "copy",
         "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart", "-shortest", final])
    print(name, "cortes", [round(x, 2) for x in lim], "total", round(dur(final), 2), "s", round(os.path.getsize(final) / 1e6, 1), "MB")


if __name__ == "__main__":
    for nm, cfg in VARS.items():
        build(nm, cfg)
