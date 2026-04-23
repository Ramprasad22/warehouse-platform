#!/bin/sh
# Maven Wrapper - allows running Maven without installing it.
# Download: mvn wrapper:wrapper
# Usage: ./mvnw test  OR  ./mvnw spring-boot:run

# Detect OS and set JAVA_HOME if needed
if [ -z "$JAVA_HOME" ]; then
  echo "JAVA_HOME not set. Please set JAVA_HOME to your Java 17+ installation."
  exit 1
fi

# Check Java version is >= 17
JAVA_VER=$("$JAVA_HOME/bin/java" -version 2>&1 | awk -F '"' '/version/ {print $2}' | cut -d'.' -f1)
if [ "$JAVA_VER" -lt 17 ] 2>/dev/null; then
  echo "Java 17 or higher is required. Found: $JAVA_VER"
  exit 1
fi

exec mvn "$@"
