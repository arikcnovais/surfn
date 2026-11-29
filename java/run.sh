#!/usr/bin/env bash
# Start the SURFN 2000 launcher (default) or pass --game to skip it.
set -euo pipefail
cd "$(dirname "$0")/.."
LIBS=$(find java/lib -name '*.jar' 2>/dev/null | tr '\n' ':')
JVM=(-Xms256m -Xmx768m -XX:+ExitOnOutOfMemoryError -XX:+DisableExplicitGC)
if java -XX:+UseZGC -XX:+ZGenerational -version >/dev/null 2>&1; then
  JVM+=(-XX:+UseZGC -XX:+ZGenerational)
else
  JVM+=(-XX:+UseG1GC -XX:MaxGCPauseMillis=8)
fi
MAIN=surfn.Launcher
if [ "${1:-}" = "--game" ]; then MAIN=surfn.Main; shift; fi
exec java "${JVM[@]}" -cp "java/surfn.jar:${LIBS}" "$MAIN" "$@"
