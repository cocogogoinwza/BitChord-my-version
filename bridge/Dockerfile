FROM ghcr.io/cocogogoinwza/lyra-fairplay-x86_64:latest

RUN apt-get update && apt-get install -y --no-install-recommends \
    python3 python3-pip \
    && rm -rf /var/lib/apt/lists/*

RUN pip3 install --no-cache-dir --break-system-packages fastapi uvicorn

RUN mkdir -p /opt/lyra/lyra /opt/lyra/fairplay/files \
    && rm -rf /opt/lyra/lyra/fairplay \
    && ln -s /opt/lyra/fairplay /opt/lyra/lyra/fairplay

WORKDIR /app
COPY bridge/server.py /app/server.py

ENV HOME=/opt/lyra \
    XDG_CONFIG_HOME=/opt/lyra \
    LD_LIBRARY_PATH=/opt/lyra:/opt/lyra/fairplay/rootfs/system/lib64
EXPOSE 8000

CMD ["sh", "-c", "uvicorn server:app --host 0.0.0.0 --port ${PORT:-8000}"]
