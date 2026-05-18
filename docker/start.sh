#!/bin/bash
# NOTE: We intentionally do NOT use 'set -e' globally because some subsystems
# (like Xvfb cleanup or x11vnc) may return non-zero in benign situations.
# Individual critical commands use explicit error checks instead.
set -o pipefail

export HOME=/app
export DISPLAY=:99

# Clean up any stale Xvfb state from a previous crash or restart
echo "[start.sh] Cleaning up any stale Xvfb state..."
pkill -f "Xvfb :99" 2>/dev/null || true
rm -f /tmp/.X99-lock

echo "[start.sh] Starting virtual display (Xvfb)..."
Xvfb :99 -screen 0 1920x1080x24 -ac &
XVFB_PID=$!
sleep 2

# Verify Xvfb actually started
if ! kill -0 $XVFB_PID 2>/dev/null; then
    echo "[start.sh] ❌ Xvfb failed to start! Aborting."
    exit 1
fi
echo "[start.sh] ✅ Xvfb started (PID=$XVFB_PID)"

echo "[start.sh] Starting VNC server on port 5900..."
# NOTE: Use & instead of -bg. The -bg flag on x11vnc forks a child process
# that can re-execute this script from the top, causing a second Xvfb launch
# which fails with "Server is already active for display 99" → container crash.
x11vnc -display :99 -nopw -forever -shared -rfbport 5900 -o /tmp/x11vnc.log &
X11VNC_PID=$!
sleep 2

if ! kill -0 $X11VNC_PID 2>/dev/null; then
    echo "[start.sh] ⚠️  x11vnc may not have started cleanly. Check /tmp/x11vnc.log"
    cat /tmp/x11vnc.log 2>/dev/null || true
else
    echo "[start.sh] ✅ x11vnc started (PID=$X11VNC_PID)"
fi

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
