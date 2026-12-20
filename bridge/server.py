import os
import subprocess
import threading
from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel

app = FastAPI()

LYRA_AUDIO_BIN = "/opt/lyra/lyra-audio"
LYRA_LOGIN_BIN = "/opt/lyra/lyra-login"
ADMIN_KEY = os.environ.get("ADMIN_KEY", "")

LYRA_ENV = {
    **os.environ,
    "LD_LIBRARY_PATH": "/opt/lyra:/opt/lyra/fairplay/rootfs/system/lib64",
}

login_lock = threading.Lock()
login_proc = None
login_logs = []


def check_admin(x_admin_key: str | None):
    if not ADMIN_KEY:
        raise HTTPException(status_code=500, detail="ADMIN_KEY is not set on Render")
    if x_admin_key != ADMIN_KEY:
        raise HTTPException(status_code=401, detail="Invalid X-Admin-Key")


class LoginReq(BaseModel):
    email: str
    password: str


class CodeReq(BaseModel):
    code: str


@app.get("/health")
def health():
    return {
        "status": "ok",
        "lyra_audio_exists": os.path.exists(LYRA_AUDIO_BIN),
        "lyra_login_exists": os.path.exists(LYRA_LOGIN_BIN),
        "session_ready": os.path.exists("/root/.config/lyra/fairplay/files/session-ready")
        or os.path.exists("/opt/lyra/fairplay/files/session-ready"),
    }


@app.post("/login")
def start_login(req: LoginReq, x_admin_key: str | None = Header(default=None)):
    global login_proc, login_logs
    check_admin(x_admin_key)

    if not os.path.exists(LYRA_LOGIN_BIN):
        raise HTTPException(status_code=500, detail="lyra-login binary not found")

    with login_lock:
        if login_proc is not None and login_proc.poll() is None:
            login_proc.kill()
        login_logs = []

        env = {
            **LYRA_ENV,
            "APPLE_ID": req.email,
            "APPLE_PASSWORD": req.password,
        }
        login_proc = subprocess.Popen(
            [LYRA_LOGIN_BIN],
            env=env,
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            bufsize=1,
        )

        # รออ่านผลลัพธ์เบื้องต้นจนเจอ NEEDS_CODE / LOGIN_DONE / LOGIN_FAILED
        lines = []
        for _ in range(50):
            line = login_proc.stdout.readline()
            if not line:
                break
            clean = line.strip()
            lines.append(clean)
            login_logs.append(clean)
            if "NEEDS_CODE" in clean or "LOGIN_DONE" in clean or "LOGIN_FAILED" in clean:
                break

        return {
            "returncode": login_proc.poll(),
            "output": lines,
        }


@app.post("/login/code")
def submit_code(req: CodeReq, x_admin_key: str | None = Header(default=None)):
    global login_proc, login_logs
    check_admin(x_admin_key)

    with login_lock:
        if login_proc is None or login_proc.poll() is not None:
            raise HTTPException(status_code=400, detail="No active login process")

        login_proc.stdin.write(req.code.strip() + "\n")
        login_proc.stdin.flush()

        lines = []
        for _ in range(50):
            line = login_proc.stdout.readline()
            if not line:
                break
            clean = line.strip()
            lines.append(clean)
            login_logs.append(clean)
            if "NEEDS_CODE" in clean or "LOGIN_DONE" in clean or "LOGIN_FAILED" in clean:
                break

        return {
            "returncode": login_proc.poll(),
            "output": lines,
        }


@app.get("/lyra-check")
def lyra_check(song_id: str | None = None, quality: str = "atmos"):
    if not os.path.exists(LYRA_AUDIO_BIN):
        return {"error": f"{LYRA_AUDIO_BIN} not found"}

    if not song_id:
        cmd = [LYRA_AUDIO_BIN, "--help"]
    else:
        cmd = [LYRA_AUDIO_BIN, "--check"]
        if quality == "atmos":
            cmd += ["--atmos", "--binaural"]
        elif quality == "aac":
            cmd += ["--aac"]
        elif quality == "standard":
            cmd += ["--standard"]
        cmd += ["--apple", song_id]

    try:
        res = subprocess.run(
            cmd,
            env=LYRA_ENV,
            capture_output=True,
            text=True,
            timeout=60,
        )
        return {
            "cmd": " ".join(cmd),
            "returncode": res.returncode,
            "stdout": res.stdout,
            "stderr": res.stderr,
        }
    except subprocess.TimeoutExpired:
        return {"error": "timeout after 60s", "cmd": " ".join(cmd)}
