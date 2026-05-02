FROM maven:3.9-eclipse-temurin-17

# Install Xvfb for headless Eclipse/RCP GUI tests
RUN apt-get update && apt-get install -y xvfb dbus-x11 && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Copy pom.xml and source code
COPY pom.xml .
COPY capella-hands ./capella-hands
COPY org.capella.mcp.hands.tests ./org.capella.mcp.hands.tests
COPY org.capella.mcp.hands.feature ./org.capella.mcp.hands.feature
COPY org.capella.mcp.hands.repository ./org.capella.mcp.hands.repository

# Run tests with Xvfb and forced online P2 repositories
CMD xvfb-run -a mvn clean verify -B -V -Dp2.mirrors=false
