#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
java=java
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  java="$JAVA_HOME/bin/java"
fi

jar=backend/target/labflow-1.0.0.jar
if [ ! -f "$jar" ]; then
  echo 'Please build first with JDK 25: mvn -f backend/pom.xml package' >&2
  exit 1
fi

exec "$java" -jar "$jar" "$@"
