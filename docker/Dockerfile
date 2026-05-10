# ============================================================
# Capella MCP Bridge — Docker Image with noVNC GUI
# ============================================================
# PURPOSE: Run Capella + py4j MCP bridge as a network service.
# The Capella GUI is accessible via browser at http://localhost:6080
# Antigravity / external agents connect via MCP on localhost:25333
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
    # Virtual framebuffer + VNC server
    xvfb \
    x11vnc \
    # websockify (noVNC transport layer)
    websockify \
    # GTK / SWT dependencies for Capella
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
    libxi6 \
    libxcomposite1 \
    libxdamage1 \
    libxfixes3 \
    libxrandr2 \
    fonts-liberation \
    dbus-x11 \
    && rm -rf /var/lib/apt/lists/*



# 2. Install Capella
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
COPY MODERN_CAPELLA_STANDARDS.md ./MODERN_CAPELLA_STANDARDS.md
RUN pip3 install --no-cache-dir -r python-brain/requirements.txt

# Install full noVNC from GitHub (apt version is missing vnc.html)
RUN mkdir -p /opt/novnc && \
    wget -q "https://github.com/novnc/noVNC/archive/refs/tags/v1.4.0.tar.gz" \
        -O /tmp/novnc.tar.gz && \
    tar -xzf /tmp/novnc.tar.gz --strip-components=1 -C /opt/novnc && \
    rm /tmp/novnc.tar.gz && \
    ln -sf /opt/novnc/vnc.html /opt/novnc/index.html

# 5. Copy startup script
COPY docker/start.sh /start.sh
RUN chmod +x /start.sh

RUN mkdir -p /app/workspace
RUN chmod -R 777 /app

# Expose ports:
#   6080 = noVNC web browser UI (view Capella GUI here)
#   5900 = raw VNC (optional, for VNC clients like RealVNC)
#   25333 = py4j MCP bridge (external agents connect here)
EXPOSE 6080 5900 25333

CMD ["/start.sh"]
