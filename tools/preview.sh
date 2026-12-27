#!/bin/bash
# Draws the screens without a device: tools/preview.sh <folder for the pictures> ["Name Name"]
# (the previews are in app/src/debug/.../ui/Previews.kt; needs the Android CLI, `android`)
set -e
cd "$(dirname "$0")/.."
out="${1:?where to put the pictures}"; mkdir -p "$out"
P=com.jeiel85.ppodeuk.ui.PreviewsKt
android preview render --output "$(cygpath -w "$out" 2>/dev/null || echo "$out")" \
  $(for name in ${2:-First Half Stains Clean Wide WideClean Small SmallClean Paused PausedRules PausedWide Shelved Mark Menu MenuGoing Foam FoamOff HowTo HowWide Setting SettingSale SettingOwned SettingLarge Credit ShelfPage ShelfEmpty MenuWide MenuSmall MenuLarge MenuTablet Writing Rubbed}; do echo "--fqn $P.$name"; done) :app
