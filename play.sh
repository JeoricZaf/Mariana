#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
if ! command -v java >/dev/null 2>&1; then
  echo "Mariana needs Java 17 or newer. Install a Java runtime, then run this launcher again."
  exit 1
fi
if [ ! -f mariana.jar ]; then
  echo "Build the distribution JAR with python3 tools/build.py --root"
  exit 1
fi
case "$(uname -s)" in
  Darwin) exec java -XstartOnFirstThread -Xmx3G -jar mariana.jar "$@" ;;
  *) exec java -Xmx3G -jar mariana.jar "$@" ;;
esac
