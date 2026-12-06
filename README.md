# খরচ • Kharcha

A private, offline-first daily expense tracker for Android, with all amounts in Bangladeshi Taka (৳).

## Features (v2 redesign)
- Four-tab Material 3 navigation: Home, Activity, Insights and Settings, plus a floating Add button
- Home dashboard: today's spending with daily-budget progress and warning threshold, monthly overview (expenses, income, previous-month comparison, top category), quick actions and recent transactions with daily subtotals
- Add Transaction bottom sheet: expense/income selector, ৳ amount field, category icon grid, note, date picker, payment method, validation, last-category memory and Undo
- Activity: search, type/category/date filters, sorting, edit, delete with confirmation and Undo
- Insights: week/month/year charts, daily bars, six-month trend, category donut, averages and empty states
- Budgets: daily, monthly and per-category limits with configurable alert threshold
- Settings: light/dark/system themes, digit grouping, category management, CSV export, JSON backup/restore and about
- All data stays in a local SQLite database — no account, no network permission

Money is stored as integer **paisa** (1 BDT = 100 paisa), so there are no floating-point rounding errors. The v1 schema is migrated non-destructively to v2.

## Build (Windows)
```bash
cd C:\Users\Mdkho\Kharcha
set JAVA_HOME=C:\Users\Mdkho\tools\jdk17\jdk-17.0.13+11
set ANDROID_HOME=C:\Users\Mdkho\android-sdk
gradlew.bat assembleDebug
gradlew.bat assembleRelease   # signed; needs gitignored keystore.properties
```
Output: `app\build\outputs\apk\debug\app-debug.apk` and `app\build\outputs\apk\release\app-release.apk`.

## Install
Copy the APK to your phone and open it (enable "Install unknown apps" for your file manager), or with a device connected:
```bash
adb install -r app\build\outputs\apk\release\app-release.apk
```

No internet permission, accounts or cloud services. The release keystore and `keystore.properties` are intentionally gitignored.
