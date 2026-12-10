# Treadmill FTMS for the 2019 NordicTrack 1750

A small Android app that runs on the treadmill console and broadcasts your run over Bluetooth LE using the standard Fitness Machine Service (FTMS), so apps on a phone or tablet can read it.

**Works on the 2019 NordicTrack 1750 treadmill.** It was tested on one unit only (console model J1002, Android 7.0, the older iFit software without GlassOS). Other models and software versions are untested and may not work.

This is an unofficial project, not affiliated with or endorsed by NordicTrack or iFit. Changing your console may affect your warranty. Use at your own risk.

## What it does

- Sends speed, incline, distance and elapsed time.
- Shows speed, pace per mile, incline, distance and time on its own screen.
- Is read only: it reads iFit's log files and never controls the belt or incline.

Distance and time are calculated by the app from belt speed, so they may differ slightly from the console's figures. They reset after 5 idle minutes. Pace is not sent over Bluetooth; receiving apps work it out from speed.

## What you need

- The treadmill and a computer on the same Wi-Fi network.
- [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) (provides `adb`).
- `TreadmillFTMS.apk` and `install.sh` from this repository (**Code > Download ZIP**, then unzip).

## Install

### 1. Open the Android settings on the treadmill
1. On the iFit home screen, tap the upper-left corner 10 times, wait 7 seconds, then tap 10 more times. This enters privileged mode.
2. In Android **Settings > About**, tap **Build number** 7 times to enable developer mode.
3. In **Developer options**, turn on **USB debugging**.
4. Note the treadmill's IP address (shown on the Wi-Fi or Status screen).

The console does not need a "Wireless debugging" menu; `adb` connects on port 5555.

### 2. Install from your computer

**macOS or Linux**

    bash install.sh 192.168.1.50

Use your treadmill's IP address. If a USB debugging prompt appears on the treadmill, allow it.

**Windows, or by hand**

    adb connect 192.168.1.50:5555
    adb install -r TreadmillFTMS.apk
    adb shell pm grant local.treadftms android.permission.READ_EXTERNAL_STORAGE
    adb shell pm grant local.treadftms android.permission.WRITE_EXTERNAL_STORAGE
    adb shell am start -n local.treadftms/.Main

### 3. Check it
The treadmill screen should say `OK: advertising as <name>` (on the test unit, `ANDROID BT`). Start the belt and the numbers should update.

### 4. Turn USB debugging off
While network debugging is on, other devices on your Wi-Fi may be able to connect to the console. Turn it off when you are done. The app does not need it to run.

## Connect your phone or tablet

Open a fitness app that supports FTMS treadmills and pair with the treadmill **from inside that app**, not from the phone's Bluetooth settings. Look for the name shown on the treadmill screen.

## After a restart
The app is set to start when the console boots, but this has not been tested. If your app cannot find the treadmill, open **Treadmill FTMS** on the console.

## Troubleshooting

| Problem | Try |
| --- | --- |
| `adb` will not connect | Check the IP address, same Wi-Fi network, and that USB debugging is on. |
| "cannot read iFit log folder" | Run the two `pm grant` commands again. |
| "no iFit log file yet" or numbers do not move | Start a workout in iFit. If still nothing, your iFit version may not write `/sdcard/.wolflogs/FitPro_*.txt`, and this app will not work with it. |
| Phone does not see the treadmill | Check that the app screen says `OK`, and search from inside the fitness app. |

## Uninstall

    adb uninstall local.treadftms

## Build from source
`build.sh` needs a JDK, the Android API 23 platform (path is set in the script), `dalvik-exchange`, `aapt`, `zipalign` and `apksigner`, as packaged on Debian/Ubuntu. It creates a local signing key if none exists. An APK you build yourself is signed with a different key, so uninstall the released one first.
