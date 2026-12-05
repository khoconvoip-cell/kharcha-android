# খরচ • Kharcha

A small, offline Android app for keeping daily expenses in check, with all amounts in Bangladeshi Taka (৳).

## Features
- Add an expense: amount in BDT, category, optional note, and date (defaults to today)
- Daily grouped list with a subtotal per day; tap a date button to backdate an entry
- Today's total vs. a daily budget you set, with a progress bar and over-budget warning
- Month-to-date total and top spending category
- Long-press an expense to delete it
- All data stays on the device in a local SQLite database — no account, no network permission

Money is stored as integer **paisa** (1 BDT = 100 paisa), so there are no floating-point rounding errors.

## Build (Windows)
```bash
cd C:\Users\Mdkho\Kharcha
set JAVA_HOME=C:\Users\Mdkho\tools\jdk17\jdk-17.0.13+11
set ANDROID_HOME=C:\Users\Mdkho\android-sdk
gradlew.bat assembleDebug
```
Output: `app\build\outputs\apk\debug\app-debug.apk`

## Install
Copy the APK to your phone and open it (enable "Install unknown apps" for your file manager), or with a device connected:
```bash
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
This is a **debug-signed** APK, fine for personal use. For Play Store distribution you'd need a release keystore and a signed bundle.
