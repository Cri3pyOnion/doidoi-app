# doidoi 记录

A private care log for one leopard gecko (doidoi), for Android. Everything stays on the phone — no account, no cloud, no internet permission.

## What it records
- **Date & time** (several entries per day are fine)
- **Feeding** — feeder type (蟋蟀 / 杜比亚 / 面包虫 / 大麦虫, editable), how many offered, calcium (钙粉) / vitamin (维他命粉) dusting
- **Eaten / left** — leftover is calculated; eaten 0 = 不吃 (refused)
- **Shed (换皮)** — none / 脱皮期 / complete / 卡皮
- **Poop (排便)** — none / normal / abnormal
- **Temperature / humidity** — optional, for when the thermo-hygrometer arrives
- **Notes (备注)** — quick tags (食欲好 / 食欲差 / 推躲避屋 / 活跃 / 一直躲着) + free text

Screens: 概览 Overview · 守宫 Gecko profile & stats · 过往 History timeline · 耗材 Supplies · 设置 Settings (feeder types, daily reminder, JSON backup/restore, CSV export).

## Install
Download `doidoi-v*.apk` from Releases, open it on the phone and allow "Install unknown apps" for your file manager when asked. Android 8.0+.

**Before uninstalling or changing phones:** Settings → Export backup (JSON). Import it on the new install.

Language follows the phone; to force Chinese only for this app: system Settings → Apps → doidoi 记录 → Language.

## Privacy & security
- No `INTERNET` permission; Android cloud backup and device-transfer are disabled for app data.
- Backups are only written where you choose (Storage Access Framework, no storage permission).
- Imports are size-capped (50 MB), fully validated before anything is replaced, and applied in one database transaction; file paths inside a backup are ignored.
- CSV export neutralises spreadsheet formula injection and is UTF-8 with BOM for Excel.
- Release builds are minified (R8), non-debuggable, and signed with a private key that is not in this repository.

## Build
Requires JDK 17 and the Android SDK (platform 35, build-tools 35).

```powershell
.\gradlew.bat testDebugUnitTest      # 69 JVM/Robolectric tests
.\gradlew.bat assembleRelease        # app\build\outputs\apk\release\app-release.apk
```

Release signing reads `keystore.properties` (git-ignored):
```
storeFile=keystore.jks
storePassword=...
keyAlias=doidoi
keyPassword=...
```
Keep `keystore.jks` + its password backed up: updates must be signed with the same key, otherwise the old app has to be uninstalled (export a backup first). Bump `versionCode` in `app/build.gradle.kts` for every release.

Design spec and implementation plan: `docs/superpowers/`.
