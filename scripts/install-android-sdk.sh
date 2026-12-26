#!/bin/bash
set -euo pipefail

SDK="$HOME/android-sdk"
TOOLS_ARCHIVE="commandlinetools-linux-13114758_latest.zip"

mkdir -p "$SDK/cmdline-tools"
curl -sSfLo /tmp/cmdline-tools.zip "https://dl.google.com/android/repository/$TOOLS_ARCHIVE"
unzip -q /tmp/cmdline-tools.zip -d "$SDK/cmdline-tools"
mv "$SDK/cmdline-tools/cmdline-tools" "$SDK/cmdline-tools/latest"

set +o pipefail
yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null
"$SDK/cmdline-tools/latest/bin/sdkmanager" "platforms;android-37.1" "build-tools;37.0.0" > /dev/null
