# ============================================================
# Capella MCP Bridge — Headless Docker Image
# ============================================================
# PURPOSE: Run Capella + py4j MCP bridge as a network service.
# Antigravity runs NATIVELY on your host and connects here
# via the MCP config pointing to localhost:25333.
# ============================================================
FROM ubuntu:22.04

ENV DEBIAN_FRONTEND=noninteractive
ENV HOME=/app
ENV JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64

# 1. Install system dependencies
RUN apt-get update && apt-get install -y \
    openjdk-17-jdk \
    python3 \
    python3-pip \
    wget \
    unzip \
    curl \
    git \
    netcat \
    # Minimal X11 for Capella's SWT/GTK (headless via Xvfb)
    xvfb \
    libgtk-3-0 \
    libglu1-mesa \
    libnotify4 \
    libnss3 \
    libcups2 \
    libxss1 \
    libx11-6 \
    libxext6 \
    libxrender1 \
    libxtst6 \
    fonts-liberation \
    && rm -rf /var/lib/apt/lists/*

# 2. Install Capella
# FIX: Stream-extract directly via pipe instead of downloading to /tmp first.
# This avoids the "Bus error (core dumped)" caused by running out of memory
# when tar tries to decompress a ~500MB file with limited Docker Desktop RAM.
RUN mkdir -p /opt/capella && \
    wget -q --timeout=120 --tries=3 \
        "https://download.eclipse.org/capella/core/products/releases/6.1.0/capella-6.1.0.202303291413-linux-gtk-x86_64.tar.gz" \
        -O - | tar -xz --strip-components=1 -C /opt/capella

# 3. Install the Capella MCP plugin (headless p2 install)
COPY docker/repository /tmp/repository
RUN xvfb-run /opt/capella/capella -nosplash -consoleLog \
    -application org.eclipse.equinox.p2.director \
    -repository file:/tmp/repository \
    -installIU org.capella.mcp.hands.feature.feature.group && \
    rm -rf /tmp/repository

# 4. Setup Python MCP brain
WORKDIR /app
COPY python-brain ./python-brain
RUN pip3 install --no-cache-dir -r python-brain/requirements.txt

# 5. Copy startup script
COPY docker/start.sh /start.sh
RUN chmod +x /start.sh

RUN mkdir -p /app/workspace
RUN chmod -R 777 /app

# Expose the py4j MCP bridge port (Antigravity connects here from host)
EXPOSE 25333

CMD ["/start.sh"]
