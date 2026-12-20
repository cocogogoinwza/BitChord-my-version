import os
import shutil
import subprocess
import threading
from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel

app = FastAPI()

LYRA_AUDIO_BIN = "/opt/lyra/lyra-audio"
LYRA_LOGIN_BIN = "/opt/lyra/lyra-login"
FAIRPLAY_DIR = "/opt/lyra/fairplay"
FAIRPLAY_FILES_DIR = "/opt/lyra/fairplay/files"
FAIRPLAY_LIB64_DIR = "/opt/lyra/fairplay/rootfs/system/lib64"
LYRA_CFG_ROOT = "/tmp/lyra-cfg"
LYRA_CFG_FAIRPLAY = f"{LYRA_CFG_ROOT}/lyra/fairplay"
LYRA_CFG_FILES = f"{LYRA_CFG_FAIRPLAY}/files"
ADMIN_KEY = os.environ.get("ADMIN_KEY", "")

LYRA_ENV = {
    **os.environ,
    "HOME": LYRA_CFG_ROOT,
    "XDG_CONFIG_HOME": LYRA_CFG_ROOT,
    "LD_LIBRARY_PATH": f"/opt/lyra:{FAIRPLAY_LIB64_DIR}",
}

login_lock = threading.Lock()
login_proc = None
login_logs = []


def check_admin(x_admin_key: str | None):
    if not ADMIN_KEY:
        raise HTTPException(status_code=500, detail="ADMIN_KEY is not set on Render")
    if x_admin_key != ADMIN_KEY:
        raise HTTPException(status_code=401, detail="Invalid X-Admin-Key")


def ensure_fairplay_dirs():
    os.makedirs(LYRA_CFG_FILES, exist_ok=True)
    os.makedirs(FAIRPLAY_FILES_DIR, exist_ok=True)

    links = [
        (f"{FAIRPLAY_DIR}/rootfs", f"{LYRA_CFG_FAIRPLAY}/rootfs"),
        ("/opt/lyra/hybris-linker", f"{LYRA_CFG_FAIRPLAY}/hybris-linker"),
    ]
    for target, link_path in links:
        if os.path.exists(target) and not os.path.lexists(link_path):
            os.symlink(target, link_path)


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
        "session_ready": os.path.exists(f"{LYRA_CFG_FILES}/session-ready")
        or os.path.exists("/root/.config/lyra/fairplay/files/session-ready")
        or os.path.exists(f"{FAIRPLAY_FILES_DIR}/session-ready")
        or os.path.exists("/opt/lyra/lyra/fairplay/files/session-ready"),
    }


@app.get("/debug-paths")
def debug_paths(x_admin_key: str | None = Header(default=None)):
    check_admin(x_admin_key)

    def list_dir(path: str):
        if not os.path.exists(path):
            return {"exists": False, "entries": []}
        try:
            entries = sorted(os.listdir(path))
            return {"exists": True, "count": len(entries), "entries": entries[:100]}
        except Exception as e:
            return {"exists": True, "error": str(e)}

    return {
        "opt_lyra": list_dir("/opt/lyra"),
        "opt_lyra_lyra": list_dir("/opt/lyra/lyra"),
        "fairplay_dir": list_dir(FAIRPLAY_DIR),
        "fairplay_files": list_dir(FAIRPLAY_FILES_DIR),
        "fairplay_lib64": list_dir(FAIRPLAY_LIB64_DIR),
        "tmp_cfg_fairplay": list_dir(LYRA_CFG_FAIRPLAY),
        "tmp_cfg_files": list_dir(LYRA_CFG_FILES),
    }


@app.post("/logout")
def reset_session(x_admin_key: str | None = Header(default=None)):
    global login_proc, login_logs
    check_admin(x_admin_key)

    with login_lock:
        if login_proc is not None and login_proc.poll() is None:
            login_proc.kill()
        login_proc = None
        login_logs = []

    targets = [
        LYRA_CFG_FILES,
        FAIRPLAY_FILES_DIR,
        "/opt/lyra/lyra/fairplay/files",
        "/root/.config/lyra/fairplay/files",
    ]
    cleaned = []
    for t in targets:
        if os.path.exists(t) and not os.path.islink(t):
            for name in os.listdir(t):
                p = os.path.join(t, name)
                if os.path.isdir(p) and not os.path.islink(p):
                    shutil.rmtree(p, ignore_errors=True)
                else:
                    try:
                        os.remove(p)
                    except OSError:
                        pass
            cleaned.append(t)
    return {"status": "ok", "cleaned": cleaned}


@app.post("/login")
def start_login(req: LoginReq, x_admin_key: str | None = Header(default=None)):
    global login_proc, login_logs
    check_admin(x_admin_key)

    if not os.path.exists(LYRA_LOGIN_BIN):
        raise HTTPException(status_code=500, detail="lyra-login binary not found")

    ensure_fairplay_dirs()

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
