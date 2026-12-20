import os
import subprocess
from fastapi import FastAPI, HTTPException

app = FastAPI(title="Lyra FairPlay Bridge")

APPLE_DEV_TOKEN = os.getenv("APPLE_DEV_TOKEN", "")
APPLE_MEDIA_USER_TOKEN = os.getenv("APPLE_MEDIA_USER_TOKEN", "")
LYRA_BIN = "/opt/lyra/lyra"

@app.get("/health")
def health():
    return {
        "status": "ok",
        "lyra_exists": os.path.exists(LYRA_BIN),
        "has_dev_token": bool(APPLE_DEV_TOKEN),
        "has_media_user_token": bool(APPLE_MEDIA_USER_TOKEN),
    }

@app.get("/lyra-check")
def lyra_check():
    """เช็กว่าใน Container เรียกไบนารี lyra + FairPlay libs ได้จริงไหม"""
    try:
        res = subprocess.run(
            [LYRA_BIN, "--help"],
            capture_output=True,
            text=True,
            timeout=10,
            env=os.environ.copy(),
        )
        return {
            "returncode": res.returncode,
            "stdout": res.stdout[:2000],
            "stderr": res.stderr[:2000],
        }
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))
