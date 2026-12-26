#!/bin/bash
# Runs ./gradlew and keeps the output short enough that nobody pipes it through `tail` or `grep`.
# Such a pipe reports success for a failed build. On failure this prints the errors, ends with
# "GRADLE FAILED", and exits with Gradle's own code. The full output goes to .gradle/last-run.log.
#
#   scripts/gradle.sh testDebugUnitTest lintDebug
set -u
cd "$(dirname "$0")/.." || exit 1
mkdir -p .gradle
log=.gradle/last-run.log
echo "gradlew $* (full output: $PWD/$log)"

./gradlew --console=plain "$@" >"$log" 2>&1
code=$?

if [ "$code" -eq 0 ]; then
    grep '^BUILD SUCCESSFUL' "$log"
    exit 0
fi

# Compiler errors, then each failed test with its message, then Gradle's own explanation.
grep -E '^e: ' "$log" | awk '!seen[$0]++' | head -30
grep -E -A 2 ' FAILED$' "$log" | grep -v '^> Task' | head -40
awk '/^\* What went wrong:/ { on = 1 } /^\* Try:/ { on = 0 } on' "$log" | head -40
echo "GRADLE FAILED (exit $code)"
exit "$code"
