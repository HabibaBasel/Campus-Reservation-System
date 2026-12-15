#!/bin/sh
set -e
PORT=${1:-8080}
if command -v curl >/dev/null 2>&1 && curl -s -o /dev/null "http://localhost:$PORT/"; then
  echo "Server is already running on port $PORT"
  exit 0
fi
mkdir -p out
javac -d out $(find src -name '*.java')
java -cp out campus.api.Server $PORT
