#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
K=${KOTLIN_HOME:-/tmp/kt/kotlinc}
"$K/bin/kotlinc" app/src/main/java/com/marwin/littlecatkeyboard/core app/src/test tools/testshim -include-runtime -d /tmp/lc-tests.jar
java -cp /tmp/lc-tests.jar RunKt
