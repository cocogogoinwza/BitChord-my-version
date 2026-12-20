import os
import subprocess
from fastapi import FastAPI

app = FastAPI()

LYRA_AUDIO_BIN = "/opt/lyra/lyra-audio"
LYRA_ENV = {
    **os.environ,
    "LD_LIBRARY_PATH": "/opt/lyra:/opt/lyra/fairplay/rootfs/system/lib64",
}

@app.get("/health")
def health():
    return {
        "status": "ok",
        "lyra_audio_exists": os.path.exists(LYRA_AUDIO_BIN),
        "has_dev_token": bool(os.environ.get("APPLE_DEV_TOKEN")),
        "has_media_user_token": bool(os.environ.get("APPLE_MEDIA_USER_TOKEN")),
    }

@app.get("/lyra-check")
def lyra_check():
    if not os.path.exists(LYRA_AUDIO_BIN):
        return {"error": f"{LYRA_AUDIO_BIN} not found"}
    res = subprocess.run(
        [LYRA_AUDIO_BIN, "--help"],
        env=LYRA_ENV,
        capture_output=True,
        text=True,
        timeout=15,
    )
    return {
        "returncode": res.returncode,
        "stdout": res.stdout,
        "stderr": res.stderr,
    }
