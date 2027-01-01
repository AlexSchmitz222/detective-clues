#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Usage: tools/build.sh [test|lint|debug|release|web]   Prints errors and one line of result, nothing else.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${JAVA_HOME:-}" ]; then
    jdk=$(ls -d "$HOME"/.local/share/jdk/jdk-21* 2>/dev/null | head -1 || true)
    [ -n "$jdk" ] && export JAVA_HOME="$jdk"
fi
[ -d "$HOME/Android/Sdk" ] && export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
version=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' app/build.gradle.kts)

run() { ./gradlew -q --console=plain "$@"; }

# The rules run as they do on Android and as they do in the browser.
SUITES=(core/jvmTest core/jsNodeTest web/jsNodeTest)

tests() {
    python3 tools/check_ui.py
    python3 tools/check_texts.py
    mkdir -p build
    # Compiler errors are shown as they are; failed tests in one line each instead of Gradle's long text.
    if ! run --continue "$@" :core:jvmTest :core:jsNodeTest :web:jsNodeTest >build/gradle.log 2>&1; then
        grep -E '^(e:|w:)|error:' build/gradle.log | head -20 >&2 || true
        if grep -q 'failing tests' build/gradle.log; then
            python3 tools/test_report.py "${SUITES[@]}" || true
        elif ! grep -qE '^e:|error:' build/gradle.log; then
            head -40 build/gradle.log >&2
        fi
        echo "tests FAILED" >&2; exit 1
    fi
    python3 tools/test_report.py "${SUITES[@]}"
}

case "${1:-test}" in
    test) tests :app:compileDebugKotlin; echo "test OK" ;;
    lint) run :app:lintDebug; echo "lint OK" ;;
    debug) run :app:assembleDebug; echo "app/build/outputs/apk/debug/app-debug.apk" ;;
    release)
        [ -f keystore.properties ] || { echo "keystore.properties is missing" >&2; exit 1; }
        grep -q "^## \[$version\]" CHANGELOG.md || { echo "CHANGELOG.md has no section for $version" >&2; exit 1; }
        out="dist/detective-clues-$version.apk"
        # Turns the lines in the crash reports of exactly this build back into those of the source:
        # retrace --partition-map FILE report.txt (Android SDK, cmdline-tools).
        mapping="dist/detective-clues-$version.mapping.prt"
        for file in "$out" "$mapping"; do
            [ ! -e "$file" ] || { echo "$file exists already" >&2; exit 1; }
        done
        tests
        run :app:lintDebug :app:assembleRelease
        mkdir -p dist
        cp app/build/outputs/apk/release/app-release.apk "$out"
        cp app/build/outputs/mapping/release/mapping.prt "$mapping"
        echo "$out" ;;
    web)
        tests :web:site
        # Plays a game in Firefox; with a folder in SHOTS it leaves screenshots there.
        node tests/web.mjs ${SHOTS:+"$SHOTS"}
        echo "web/build/site" ;;
    *) echo "Usage: tools/build.sh [test|lint|debug|release|web]" >&2; exit 2 ;;
esac
