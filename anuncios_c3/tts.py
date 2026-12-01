import sys,json,base64,subprocess,urllib.request,os
text,out=sys.argv[1],sys.argv[2]
voice=sys.argv[3] if len(sys.argv)>3 else "Charon"
style="Habla como un hombre colombiano, maestro de obra hablando con otro maestro de obra: natural, firme, cercano, sin gritar, ritmo rápido y ágil, sin pausas largas, como quien habla de corrido en la obra. Di exactamente: "
body={"contents":[{"parts":[{"text":style+text}]}],
 "generationConfig":{"responseModalities":["AUDIO"],"speechConfig":{"voiceConfig":{"prebuiltVoiceConfig":{"voiceName":voice}}}}}
req=urllib.request.Request("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent",data=json.dumps(body).encode(),headers={"Content-Type":"application/json","x-goog-api-key":"dummy"})
import time
for i in range(8):
    try:
        r=json.load(urllib.request.urlopen(req,timeout=120)); break
    except Exception as e:
        print("retry",e); time.sleep(8+4*i)
b=base64.b64decode(r["candidates"][0]["content"]["parts"][0]["inlineData"]["data"])
open(out+".pcm","wb").write(b)
subprocess.run(["ffmpeg","-v","error","-y","-f","s16le","-ar","24000","-ac","1","-i",out+".pcm",out],check=True)
os.remove(out+".pcm")
