#!/usr/bin/env python3
"""Genera las 3 voces con Gemini TTS (opcional: también puedes crearlas a mano en Gemini
y guardarlas como voces/s1.wav, s2.wav, s3.wav).

  Windows (PowerShell):  $env:GEMINI_API_KEY="tu_clave" ; python voces.py
  Mac/Linux:             GEMINI_API_KEY=tu_clave python3 voces.py
"""
import base64, json, os, subprocess, sys, time, urllib.request

KEY = os.environ.get("GEMINI_API_KEY") or sys.exit("Falta GEMINI_API_KEY (https://aistudio.google.com/apikey)")
VOZ = "Orus"
ESTILO = ("Habla como un hombre colombiano, maestro de obra hablando con otro maestro de obra: natural, "
          "firme, cercano, sin gritar, ritmo rápido y ágil, sin pausas largas. Di exactamente: ")
GUIONES = {
 "s1": "¿Cansado de la tijera que tuerce la lámina? Mira cómo queda: se tuerce y cansa. Con tu taladro y este cabezal cortas derecho y en curva. No incluye taladro. Cabezal cortador, ochenta y nueve mil novecientos, mucho menos que una cizalla eléctrica. Envío gratis y pagas al recibir.",
 "s2": "Mira cómo corta curvas en lámina, solo con tu taladro. Con la tijera se tuerce y cansa. Con el cabezal cortas derecho y en curva. No incluye taladro. Uno por ochenta y nueve mil novecientos, dos por ciento treinta y nueve mil novecientos. Envío gratis y pagas al recibir.",
 "s3": "Convierte tu taladro en cizalla por menos de noventa mil pesos. Se pone en el mandril y listo. No incluye taladro. Olvídate de la tijera. Cabezal cortador, ochenta y nueve mil novecientos. Envío gratis, pagas al recibir y diez días de garantía.",
}
os.makedirs("voces", exist_ok=True)
for nombre, texto in GUIONES.items():
    body = {"contents": [{"parts": [{"text": ESTILO + texto}]}],
            "generationConfig": {"responseModalities": ["AUDIO"],
                                 "speechConfig": {"voiceConfig": {"prebuiltVoiceConfig": {"voiceName": VOZ}}}}}
    req = urllib.request.Request(
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent",
        data=json.dumps(body).encode(), headers={"Content-Type": "application/json", "x-goog-api-key": KEY})
    for i in range(10):
        try:
            r = json.load(urllib.request.urlopen(req, timeout=120)); break
        except Exception as e:
            print("reintento", nombre, e); time.sleep(10 + 5 * i)
    else:
        sys.exit("Gemini no respondió; inténtalo más tarde")
    pcm = base64.b64decode(r["candidates"][0]["content"]["parts"][0]["inlineData"]["data"])
    open(f"voces/{nombre}.pcm", "wb").write(pcm)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", "24000", "-ac", "1",
                    "-i", f"voces/{nombre}.pcm", f"voces/{nombre}.wav"], check=True)
    os.remove(f"voces/{nombre}.pcm")
    print("listo", nombre)
