#!/usr/bin/env bash
# SPEC 12: compare app scores with instructor scores.
#   tools/calibration/calibrate.sh <recordings folder> <scores.csv>
# Providers come from the environment (PROVA_STT_PROVIDER=azure + AZURE_SPEECH_KEY, PROVA_EVALUATOR_PROVIDER=claude
# + ANTHROPIC_API_KEY); with the mock defaults the numbers are meaningless. Needs ffmpeg and JDK 21 on PATH.
set -euo pipefail
cd "$(dirname "$0")/../.."
if [ "$#" -ne 2 ]; then
  echo "usage: tools/calibration/calibrate.sh <recordings folder> <scores.csv>" >&2
  exit 2
fi
folder="$(cd "$1" && pwd)"
csv="$(cd "$(dirname "$2")" && pwd)/$(basename "$2")"
./mvnw -q -DskipTests compile exec:java \
  -Dexec.mainClass=com.prova.tools.calibration.CalibrationCli \
  -Dexec.args="\"$folder\" \"$csv\""
