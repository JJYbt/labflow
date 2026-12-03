#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
if [ -f labflow.jar ]; then
  exec java -jar labflow.jar "$@"
else
  exec java -jar backend/target/labflow-1.0.0.jar "$@"
fi
