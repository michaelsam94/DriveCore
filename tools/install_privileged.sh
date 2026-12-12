#!/bin/sh
# Install the privileged DriveCore flavor onto a writable Automotive emulator.
# The image must allow adb root (non-Play system image).
set -eu
APK="${1:-app/build/outputs/apk/privileged/debug/app-privileged-debug.apk}"
PKG=tech.softera.drivecore
adb root
adb disable-verity
adb reboot
adb wait-for-device
adb root
adb remount
adb shell mkdir -p /system/priv-app/DriveCore
adb push "$APK" /system/priv-app/DriveCore/DriveCore.apk
adb push tools/privapp-permissions-tech.softera.drivecore.xml /system/etc/permissions/privapp-permissions-tech.softera.drivecore.xml
adb reboot
echo "After reboot, $PKG is a priv-app. Confirm with: adb shell dumpsys package $PKG | head"
