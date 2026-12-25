# Optional Free GPU Server for OmniVoice (Run in Google Colab T4 GPU!)
# 1) !pip install fastapi uvicorn omnivoice torch torchaudio soundfile
# 2) Run this script and expose port 8000 with ngrok / cloudflared
# 3) Paste the HTTPS URL into SnapToon AI -> Settings -> OmniVoice Server URL

from fastapi import FastAPI, Response
from pydantic import BaseModel
import io, soundfile as sf

app = FastAPI(title="SnapToon OmniVoice Bridge")
_model = None

def get_model():
    global _model
    if _model is None:
        from omnivoice import OmniVoice
        _model = OmniVoice.from_pretrained("k2-fsa/OmniVoice")
    return _model

class TtsReq(BaseModel):
    text: str
    language: str = "bn"
    instruct: str = "natural expressive storyteller"

@app.post("/tts")
def tts(req: TtsReq):
    model = get_model()
    audio = model.generate(text=req.text, language=req.language, instruct=req.instruct)
    buf = io.BytesIO()
    sf.write(buf, audio[0], 24000, format="WAV")
    return Response(content=buf.getvalue(), media_type="audio/wav")
