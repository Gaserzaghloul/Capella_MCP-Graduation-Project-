#!/bin/bash
set -e

export HOME=/app
export DISPLAY=:99

echo "[start.sh] Starting virtual display (Xvfb)..."
Xvfb :99 -screen 0 1024x768x24 &
sleep 2

echo "[start.sh] Starting Capella (headless, with py4j MCP bridge)..."
/opt/capella/capella \
    -nosplash \
    -consoleLog \
    -data /app/workspace \
    -configuration /app/capella_config \
    -vmargs -Duser.home=/app \
    > /tmp/capella.log 2>&1 &

echo "[start.sh] Waiting for py4j bridge on port 25333..."
while ! nc -z localhost 25333; do
  sleep 2
done
echo "[start.sh] ✅ py4j bridge is UP. Antigravity on your host can now connect."

# Keep container alive and stream Capella logs
tail -f /tmp/capella.log
