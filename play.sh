#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
if ! command -v java >/dev/null 2>&1; then
  echo "Mariana needs Java 17 or newer. Install a Java runtime, then run this launcher again."
  exit 1
fi
if [ ! -f mariana.jar ]; then
  echo "Build the game first with: python3 tools/build.py"
  exit 1
fi
case "$(uname -s)" in
  Darwin) exec java -XstartOnFirstThread -Xmx1G -jar mariana.jar "$@" ;;
  *) exec java -Xmx1G -jar mariana.jar "$@" ;;
esac
