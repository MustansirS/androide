#!/bin/bash
# Makes and starts an emulator on one of GitHub's Linux computers: tools/emulator.sh ANDROID_VERSION   (29 or 37.0, for example)
# It has the same screen as the emulators on the Mac, and answers as emulator-5554.
set -euo pipefail
sdk="$ANDROID_HOME/cmdline-tools/latest/bin"
image="system-images;android-$1;default;x86_64"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm.rules >/dev/null
sudo udevadm control --reload-rules
sudo udevadm trigger --name-match=kvm
(yes || true) | "$sdk/sdkmanager" --install emulator platform-tools "$image" >/dev/null
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | "$sdk/avdmanager" create avd --force -n tests -k "$image"
printf '%s\n' hw.ramSize=4096 hw.cpu.ncore=4 hw.lcd.width=1080 hw.lcd.height=2400 hw.lcd.density=420 disk.dataPartition.size=4G >> "$ANDROID_AVD_HOME/tests.avd/config.ini"
nohup "$ANDROID_HOME/emulator/emulator" -avd tests -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > "${RUNNER_TEMP:-/tmp}/emulator.log" 2>&1 &
adb="$ANDROID_HOME/platform-tools/adb -s emulator-5554"
for _ in $(seq 150); do
    if [ "$($adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then
        # Android's own log, to see what happened if a run fails.
        nohup $adb logcat -b main,system,crash -v time '*:W' > "${RUNNER_TEMP:-/tmp}/android.log" 2>&1 &
        # A new phone is still busy for a while after it says that it is ready.
        until $adb shell service check package 2>/dev/null | grep -q ': found'; do sleep 2; done
        sleep 30
        echo "Android $1 is running."; exit 0
    fi
    sleep 2
done
echo "The emulator did not start:"; tail -40 "${RUNNER_TEMP:-/tmp}/emulator.log"; exit 1
