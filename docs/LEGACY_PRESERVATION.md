# Milestone 0 — installed application preservation

**Status: UNVERIFIED / owner data required.** The repository does not contain the old application source, enrolled clips, signing key, installed `versionCode`, or the installed certificate. The owner reports 100 enrolled voice clips under `com.heygemini.wakeword`; no clip format, storage path, voice-lock algorithm, or migration compatibility is inferred.

## Owner inputs needed

- Old source repository or a private legacy backup/APK so the clip format and voice-lock implementation can be audited. Do not put clips, keys, passwords, API secrets, or enrollment data in Git. Share a backup outside the repository if requested; a public APK alone may not contain private enrollment data.
- The output of `adb shell dumpsys package com.heygemini.wakeword` (especially `versionCode`, `versionName`, and signer information), plus the installed signer SHA-256. The checkout's previous default version was `1`; the installed version is unknown. The new default is `2`, and `-PzenoVersionCode=<installed or higher>` is supported. The build also rejects a downgrade when `ZENO_INSTALLED_VERSION_CODE` is set.
- The original signing key must remain private with the owner/CI secrets. Do not send a keystore or passwords in chat. The generated debug APK uses Android's debug signer unless the original signer is explicitly configured; it is not assumed to match.

## Windows PowerShell: backup and matching check before any install

Run from the repository root. The script writes outside Git to `$HOME\Zeno-backups\<timestamp>`. It never installs, uninstalls, clears data, or uploads anything.

```powershell
# Backup installed APK(s), app data and dumpsys; no candidate install is attempted.
.\scripts\legacy_preinstall.ps1

# After a candidate APK exists, compare its signer and version with the installed app.
.\scripts\legacy_preinstall.ps1 -NewApk .\app\build\outputs\apk\debug\app-debug.apk
```

If Android's backup prompt appears, approve it and leave the password blank so the script can verify the archive contains package data. Keep the resulting directory private. Android 13 may refuse `adb backup` when the installed app declares `allowBackup=false`; an empty or manifest-only backup is a hard stop. Obtain a verified legacy-app export or a rooted backup if available; otherwise stop. The script cannot prove that all 100 clips were included, and it does not inspect or modify their format.

Equivalent explicit checks (replace the pulled APK path with the actual `base.apk` path printed by `pm path`):

```powershell
$pkg = 'com.heygemini.wakeword'
$backup = Join-Path $HOME ('Zeno-backups\' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Force $backup | Out-Null
adb shell dumpsys package $pkg | Out-File -Encoding utf8 "$backup\installed-package.txt"
adb shell pm path $pkg
# Copy each package: path returned above; base.apk is required for the signer comparison.
adb pull /data/app/REPLACE_WITH_ACTUAL_PATH/base.apk "$backup\base.apk"
adb backup -f "$backup\app-data.ab" -noapk -noshared $pkg
$apksigner = "$env:LOCALAPPDATA\Android\Sdk\build-tools\34.0.0\apksigner.bat"
& $apksigner verify --print-certs "$backup\base.apk"
& $apksigner verify --print-certs .\app\build\outputs\apk\debug\app-debug.apk
```

Compare the complete signer SHA-256 digest set, not merely the human-readable certificate subject. **If any digest differs, STOP and report the mismatch; do not install.** If the candidate `versionCode` is lower than the installed value, STOP and rebuild with `-PzenoVersionCode=<installed or higher>`. The script performs these checks automatically when `-NewApk` is provided. A matching signer and version are necessary but do not prove clip format or voice-lock compatibility.

Only after the owner approves the backup, signer, version, and migration audit may an update be attempted with `adb install -r <approved-apk>`. Do not uninstall or clear the existing application. The current repository's manifest keeps Android auto-backup disabled; that is not a substitute for the owner-controlled backup above.

## Audit boundary

- **VERIFIED:** repository/package configuration targets `com.heygemini.wakeword`; the validator/CI reject a different default package and can enforce an owner-provided minimum version.
- **UNVERIFIED:** installed signer, installed version, backup contents, 100-clip preservation, storage format, voice-lock behavior, and device installation.
- **NOT DONE:** legacy source/backup audit and migration implementation. No clip format or voice-lock algorithm is invented.
