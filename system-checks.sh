#!/usr/bin/env bash
# System checks of the SRS (NFR-02 to NFR-04) on the real Ludo-Zebra.jar: start time, new board,
# roll result, question/surprise window, history screen, memory (512MB) and disk (100MB).
# The animations are off, so the game does not wait for them; JU-W59 checks the time of a rolling die.
# Run ./build.sh first. Opens game windows and plays by itself for two to three minutes; don't click meanwhile.
# The result is printed and saved in build/syscheck/app/system-checks-result.txt.
set -euo pipefail
cd "$(dirname "$0")"
BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"
SEP=":"
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) SEP=";" ;;
esac
[ -f Ludo-Zebra.jar ] || { echo "Ludo-Zebra.jar not found: run ./build.sh first"; exit 1; }
rm -rf build/syscheck
mkdir -p build/syscheck/classes build/syscheck/app
# a clean folder, so the first start is a real first run (it creates the question database)
cp Ludo-Zebra.jar build/syscheck/app/
"${BIN}javac" --release 17 -encoding UTF-8 -cp Ludo-Zebra.jar -d build/syscheck/classes test/Perf/SystemChecks.java
cd build/syscheck/app
"${BIN}java" -Xmx512m -Dludo.noAnimations=true -cp "Ludo-Zebra.jar${SEP}../classes" Perf.SystemChecks
