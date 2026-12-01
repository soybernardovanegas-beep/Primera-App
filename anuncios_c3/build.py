#!/usr/bin/env python3
"""Taller Maestro - anuncio C3 "Antes de la cizalla": 3 variantes en video.

Recrea el anuncio con los clips de la carpeta de Drive (sin texto grabado) y
voz nueva generada con Gemini TTS. Textos, rótulos y subtítulos se dibujan
aquí con PIL (Poppins Bold) y se montan con ffmpeg.

Uso:  python3 build.py [carpeta_trabajo]
Necesita en <trabajo>/src: igDdG.mp4, igDdo.mp4  y en <trabajo>/tts/*.wav
las voces: h1 h2 h3 B C D c1 c2 c3 (ver tts.py).
"""
import json, os, subprocess, sys, wave
from PIL import Image, ImageDraw, ImageFont

W, H, FPS = 1080, 1920, 30
WORK = sys.argv[1] if len(sys.argv) > 1 else "/tmp/claude-0/w"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "videos")
SRC = os.path.join(WORK, "src")
TTS = os.path.join(WORK, "tts")
TMP = os.path.join(WORK, "tmp")
FONT = next(p for p in ("/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf", os.path.join(WORK, "fonts", "Poppins-Bold.ttf")) if os.path.exists(p))
YEL, ORA, BLK, WHT = (255, 201, 0), (255, 106, 0), (0, 0, 0), (255, 255, 255)
os.makedirs(OUT, exist_ok=True)
os.makedirs(TMP, exist_ok=True)


def run(cmd):
    subprocess.run(cmd, check=True, stderr=subprocess.DEVNULL if "-v" in cmd else None)


def dur(path):
    out = subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path])
    return float(out)


def font(sz):
    return ImageFont.truetype(FONT, sz)


def centered(d, text, y, sz, fill, maxw=W - 120):
    f = font(sz)
    while d.textlength(text, font=f) > maxw and sz > 20:
        sz -= 2
        f = font(sz)
    d.text((W / 2, y), text, font=f, fill=fill, anchor="mm")


# ---------------------------------------------------------------- clips
# (archivo, inicio) de cada plano. Clips de la carpeta, sin texto grabado.
SEG = {
    "B": dict(clip="igDdG.mp4", ss=14.0, tag="TIJERA VS TALADRO", sub="La tijera cansa y tuerce.\nTu taladro corta derecho.", voz="B"),
    "C": dict(clip="igDdo.mp4", ss=16.0, tag="RECTO Y EN CURVA", sub="Recto, en curva, en segundos.", voz="C"),
    "D": dict(clip="igDdG.mp4", ss=21.0, tag="SE PONE EN SEGUNDOS", sub="Se pone en el mandril y listo.\nNo incluye taladro.", voz="D"),
}
VARS = {
    "V1_dolor": dict(order="BCD", hook=("¿TE DESTROZAS LAS MANOS", "CORTANDO LÁMINA?"), hv="h1", close="c1"),
    "V2_curvas": dict(order="CBD", hook=("ASÍ CORTA CURVAS EN LÁMINA", "SOLO CON TU TALADRO"), hv="h2", close="c3"),
    "V3_oferta": dict(order="DBC", hook=("CONVIERTE TU TALADRO EN CIZALLA", "POR MENOS DE $90.000"), hv="h3", close="c3"),
}


# ---------------------------------------------------------------- voces
def voice(name):
    """Voz recortada de silencios; atempo <=1.08 si se pide. Devuelve (ruta, dur)."""
    src = os.path.join(TTS, name + ".wav")
    dst = os.path.join(TMP, name + "_v.wav")
    af = ("silenceremove=start_periods=1:start_threshold=-45dB,areverse,"
          "silenceremove=start_periods=1:start_threshold=-45dB,areverse,atempo=1.08")
    run(["ffmpeg", "-v", "error", "-y", "-i", src, "-af", af, "-ar", "48000", "-ac", "1", dst])
    return dst, dur(dst)


# ---------------------------------------------------------------- overlays
def banner(d, text):
    d.rectangle([0, 290, W, 389], fill=YEL)
    centered(d, text, 340, 52, BLK)


def overlay_demo(seg, path):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    banner(d, "CORTA LÁMINA CON TU TALADRO")
    d.rectangle([0, 430, W, 505], fill=BLK + (235,))
    d.rectangle([0, 505, W, 512], fill=ORA)
    centered(d, seg["tag"], 468, 46, YEL)
    lines = seg["sub"].split("\n")
    h = 60 + 78 * len(lines)
    y0 = 1150 - h // 2
    d.rounded_rectangle([50, y0, W - 50, y0 + h], radius=28, fill=BLK + (215,))
    for i, ln in enumerate(lines):
        centered(d, ln, y0 + 30 + 39 + 78 * i, 54, WHT, W - 160)
    im.save(path)


def overlay_hook(hook, path):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    banner(d, "CORTA LÁMINA CON TU TALADRO")
    d.rectangle([0, 430, W, 700], fill=BLK + (240,))
    d.rectangle([0, 700, W, 710], fill=ORA)
    centered(d, hook[0], 530, 66, YEL)
    centered(d, hook[1], 630, 66, WHT)
    im.save(path)


def overlay_close(path):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rectangle([0, 290, W, 389], fill=YEL)
    centered(d, "$89.900 · Pagas al recibir", 340, 54, BLK)
    centered(d, "TALLER MAESTRO", 480, 78, ORA)
    centered(d, "CABEZAL CORTADOR", 580, 70, WHT)
    centered(d, "$89.900", 770, 190, YEL)
    centered(d, "2 POR $139.900", 940, 62, WHT)
    centered(d, "3 POR $179.900", 1020, 62, WHT)
    d.rectangle([140, 1090, W - 140, 1096], fill=ORA)
    centered(d, "ENVÍO GRATIS", 1150, 56, YEL)
    centered(d, "PAGAS AL RECIBIR", 1220, 56, WHT)
    centered(d, "GARANTÍA 10 DÍAS", 1290, 56, WHT)
    d.rounded_rectangle([110, 1325, W - 110, 1395], radius=34, fill=(37, 211, 102))
    centered(d, "ESCRÍBENOS POR WHATSAPP", 1360, 40, BLK)
    im.save(path)


# ---------------------------------------------------------------- piezas
def make_clip(name, clip, ss, t, ov, out, slow=False):
    """Plano vertical 1080x1920 de t segundos con overlay PNG encima."""
    vf = f"scale={W}:{H}:force_original_aspect_ratio=increase,crop={W}:{H},setsar=1,fps={FPS}"
    if slow:
        vf = f"setpts=2*PTS,{vf},boxblur=22:2,eq=brightness=-0.5"
        t_in = t / 2 + 0.2
    else:
        t_in = t + 0.2
    run(["ffmpeg", "-v", "error", "-y", "-ss", str(ss), "-t", f"{t_in:.3f}", "-i", os.path.join(SRC, clip),
         "-i", ov, "-filter_complex", f"[0:v]{vf}[b];[b][1:v]overlay=0:0,trim=duration={t:.3f},setpts=PTS-STARTPTS[v]",
         "-map", "[v]", "-an", "-c:v", "libx264", "-crf", "19", "-pix_fmt", "yuv420p", "-r", str(FPS), out])


def make_audio(vpath, t, out, lead=0.08):
    af = f"adelay={int(lead*1000)}:all=1,apad=whole_dur={t:.3f},atrim=0:{t:.3f},afade=t=in:d=0.035,afade=t=out:st={t-0.035:.3f}:d=0.035"
    run(["ffmpeg", "-v", "error", "-y", "-i", vpath, "-af", af, "-ar", "48000", "-ac", "1", out])


def build(name, cfg):
    parts, auds = [], []
    n = 0
    for i, key in enumerate(cfg["order"]):
        seg = SEG[key]
        hook = i == 0
        vpath, vd = voice(cfg["hv"] if hook else seg["voz"])
        t = round(max(2.4, vd + 0.08 + 0.14), 2)
        ov = os.path.join(TMP, f"{name}_ov{n}.png")
        (overlay_hook(cfg["hook"], ov) if hook else overlay_demo(seg, ov))
        out = os.path.join(TMP, f"{name}_s{n}.mp4")
        make_clip(name, seg["clip"], seg["ss"], t, ov, out)
        a = os.path.join(TMP, f"{name}_a{n}.wav")
        make_audio(vpath, t, a)
        parts.append(out); auds.append(a); n += 1
    # cierre
    vpath, vd = voice(cfg["close"])
    t = round(max(3.2, vd + 0.08 + 0.14), 2)
    ov = os.path.join(TMP, f"{name}_ovc.png")
    overlay_close(ov)
    out = os.path.join(TMP, f"{name}_sc.mp4")
    make_clip(name, "igDdG.mp4", 21.0, t, ov, out, slow=True)
    a = os.path.join(TMP, f"{name}_ac.wav")
    make_audio(vpath, t, a)
    parts.append(out); auds.append(a)

    lst = os.path.join(TMP, f"{name}_v.txt")
    open(lst, "w").write("".join(f"file '{p}'\n" for p in parts))
    vid = os.path.join(TMP, f"{name}_video.mp4")
    run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", lst, "-c", "copy", vid])
    lst = os.path.join(TMP, f"{name}_a.txt")
    open(lst, "w").write("".join(f"file '{p}'\n" for p in auds))
    aud = os.path.join(TMP, f"{name}_audio.wav")
    run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", lst, "-c", "copy", aud])
    final = os.path.join(OUT, f"TM-C3_{name}.mp4")
    run(["ffmpeg", "-v", "error", "-y", "-i", vid, "-i", aud, "-af", "loudnorm=I=-16:TP=-1.5:LRA=11",
         "-c:v", "copy", "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart", "-shortest", final])
    print(final, round(dur(final), 2), "s", round(os.path.getsize(final) / 1e6, 1), "MB")


if __name__ == "__main__":
    for nm, cfg in VARS.items():
        build(nm, cfg)
