#!/bin/bash
set -e

export HOME=/app
export DISPLAY=:99

echo "[start.sh] Starting virtual display (Xvfb)..."
Xvfb :99 -screen 0 1920x1080x24 -ac &
sleep 2

echo "[start.sh] Starting VNC server on port 5900..."
x11vnc -display :99 -nopw -forever -shared -rfbport 5900 -bg -o /tmp/x11vnc.log
sleep 1

echo "[start.sh] Starting noVNC web UI on port 6080..."

# Search all known noVNC install locations (apt vs manual)
NOVNC_DIR=""
for candidate in \
    /opt/novnc \
    /usr/share/novnc \
    /usr/local/share/novnc \
    $(find /usr/share -maxdepth 2 -name "novnc" -type d 2>/dev/null | head -1); do
    if [ -d "$candidate" ]; then
        NOVNC_DIR="$candidate"
        break
    fi
done

if [ -z "$NOVNC_DIR" ]; then
    echo "[start.sh] ❌ noVNC directory not found! Falling back to /usr/share/novnc"
    NOVNC_DIR="/usr/share/novnc"
fi

echo "[start.sh] Using noVNC from: ${NOVNC_DIR}"
ls "${NOVNC_DIR}" || true

# Ubuntu apt noVNC only ships vnc_lite.html — create vnc.html symlink if missing
if [ ! -f "${NOVNC_DIR}/vnc.html" ] && [ -f "${NOVNC_DIR}/vnc_lite.html" ]; then
    echo "[start.sh] Creating vnc.html -> vnc_lite.html symlink..."
    ln -sf "${NOVNC_DIR}/vnc_lite.html" "${NOVNC_DIR}/vnc.html"
fi

websockify --web="${NOVNC_DIR}" 6080 localhost:5900 &
sleep 1

echo "[start.sh] ✅ Capella GUI is now accessible at:"
echo "            http://localhost:6080/vnc.html"
echo "            http://localhost:6080/vnc_lite.html"
echo "            (replace localhost with your host IP if accessing remotely)"

echo "[start.sh] Starting Capella (with py4j MCP bridge)..."
/opt/capella/capella \
    -nosplash \
    -consoleLog \
    -data /app/workspace \
    -configuration /app/capella_config \
    -vmargs -Duser.home=/app \
    > /tmp/capella.log 2>&1 &

echo "[start.sh] Waiting for py4j bridge on port 25333..."
for i in $(seq 1 60); do
  if nc -z localhost 25333 2>/dev/null; then
    echo "[start.sh] ✅ py4j bridge is UP on port 25333. External agents can now connect."
    break
  fi
  echo "[start.sh] ... waiting ($i/60)"
  sleep 3
done

# Keep container alive and stream Capella logs
echo "[start.sh] Streaming Capella logs (tail -f /tmp/capella.log)..."
tail -f /tmp/capella.log
