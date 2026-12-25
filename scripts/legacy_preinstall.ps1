param(
    [string]$NewApk,
    [string]$BackupRoot = (Join-Path $HOME 'Zeno-backups'),
    [string]$Adb = 'adb',
    [string]$Apksigner,
    [string]$Aapt2,
    [string]$Serial
)

$ErrorActionPreference = 'Stop'
$package = 'com.heygemini.wakeword'

function Stop-Safe([string]$message) {
    Write-Error "STOP: $message No install was performed."
    exit 1
}

function Invoke-Adb([string[]]$arguments) {
    $prefix = @()
    if ($Serial) { $prefix = @('-s', $Serial) } else { $prefix = @('-d') }
    $output = & $Adb @prefix @arguments 2>&1
    if ($LASTEXITCODE -ne 0) { Stop-Safe "adb $($arguments -join ' ') failed: $output" }
    return ($output -join "`n")
}

function Find-SdkTool([string]$name, [string]$override) {
    if ($override) {
        if (-not (Test-Path $override)) { Stop-Safe "$name not found at $override" }
        return $override
    }
    $command = Get-Command "$name.bat" -ErrorAction SilentlyContinue
    if (-not $command) { $command = Get-Command $name -ErrorAction SilentlyContinue }
    if ($command) { return $command.Source }
    $roots = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, (Join-Path $env:LOCALAPPDATA 'Android\Sdk')) | Where-Object { $_ }
    foreach ($root in $roots) {
        $candidate = Join-Path $root "build-tools\34.0.0\$name.bat"
        if (Test-Path $candidate) { return $candidate }
        $candidate = Join-Path $root "build-tools\34.0.0\$name"
        if (Test-Path $candidate) { return $candidate }
    }
    Stop-Safe "$name was not found. Install Android build-tools 34.0.0 or pass -$name <path>."
}

function Read-Certificates([string]$tool, [string]$apk) {
    $result = & $tool verify --print-certs $apk 2>&1
    if ($LASTEXITCODE -ne 0) { Stop-Safe "apksigner rejected $apk`: $result" }
    $text = $result -join "`n"
    $matches = [regex]::Matches($text, '(?im)^\s*Signer #\d+ certificate SHA-256 digest:\s*([0-9a-f:]+)')
    $certs = @($matches | ForEach-Object { $_.Groups[1].Value.Replace(':', '').ToUpperInvariant() } | Sort-Object -Unique)
    if ($certs.Count -eq 0) { Stop-Safe "No signer SHA-256 digest was printed for $apk. Do not install." }
    return $certs
}

function Read-Version([string]$tool, [string]$apk) {
    $result = & $tool dump badging $apk 2>&1
    if ($LASTEXITCODE -ne 0) { Stop-Safe "aapt2 could not inspect $apk`: $result" }
    $text = $result -join "`n"
    $match = [regex]::Match($text, "package: name='([^']+)' versionCode='([0-9]+)'")
    if (-not $match.Success) { Stop-Safe "aapt2 did not report a package and versionCode for $apk." }
    if ($match.Groups[1].Value -ne $package) { Stop-Safe "Candidate package is $($match.Groups[1].Value), expected $package." }
    return [long]$match.Groups[2].Value
}

function Test-Backup([string]$path) {
    $bytes = [IO.File]::ReadAllBytes($path)
    $offset = 0
    $header = @()
    for ($i = 0; $i -lt 4; $i++) {
        $end = [Array]::IndexOf($bytes, [byte]10, $offset)
        if ($end -lt 0) { Stop-Safe 'The backup has no Android backup header.' }
        $header += [Text.Encoding]::ASCII.GetString($bytes, $offset, $end - $offset).TrimEnd([char]13)
        $offset = $end + 1
    }
    if ($header[0] -ne 'ANDROID BACKUP') { Stop-Safe 'The backup is not an Android backup file.' }
    if ($header[3] -ne 'none') { Stop-Safe 'The backup is encrypted; this script cannot verify package data. Use a local unencrypted backup for this check and protect it privately.' }
    $payload = [byte[]]::new($bytes.Length - $offset)
    [Array]::Copy($bytes, $offset, $payload, 0, $payload.Length)
    if ($header[2] -eq '1') {
        if ($payload.Length -lt 6 -or $payload[0] -ne 0x78) { Stop-Safe 'The backup has no valid compressed data.' }
        $input = [IO.MemoryStream]::new($payload, 2, $payload.Length - 6)
        $deflate = [IO.Compression.DeflateStream]::new($input, [IO.Compression.CompressionMode]::Decompress)
        $output = [IO.MemoryStream]::new()
        $deflate.CopyTo($output)
        $payload = $output.ToArray()
        $deflate.Dispose(); $input.Dispose(); $output.Dispose()
    }
    $position = 0
    $found = $false
    while ($position + 512 -le $payload.Length) {
        $name = [Text.Encoding]::ASCII.GetString($payload, $position, 100).Trim([char]0)
        if (-not $name) { break }
        $sizeText = [Text.Encoding]::ASCII.GetString($payload, $position + 124, 12).Trim([char]0, [char]32)
        if (-not $sizeText) { break }
        $size = [Convert]::ToInt64($sizeText, 8)
        if ($name -like "apps/$package/*" -and $name -notlike '*/_manifest' -and $size -gt 0) { $found = $true }
        $position += 512 + [long]([Math]::Ceiling($size / 512.0) * 512)
    }
    if (-not $found) { Stop-Safe 'The backup contains no non-manifest package data. Android 13 may refuse backup when allowBackup is false. Obtain a verified legacy export or a rooted backup before installing.' }
}

if ($NewApk -and -not (Test-Path $NewApk)) { Stop-Safe "Candidate APK not found: $NewApk" }
$state = Invoke-Adb @('get-state')
if ($state.Trim() -ne 'device') { Stop-Safe "ADB device is not ready: $state" }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$backup = Join-Path $BackupRoot $stamp
New-Item -ItemType Directory -Path $backup -Force | Out-Null
$dumpsys = Invoke-Adb @('shell', 'dumpsys', 'package', $package)
if ($dumpsys -notmatch 'Package \[' -or $dumpsys -notmatch 'versionCode=') { Stop-Safe "Installed package $package was not found; no upgrade can be verified." }
[IO.File]::WriteAllText((Join-Path $backup 'installed-package.txt'), $dumpsys, [Text.UTF8Encoding]::new($false))
$versions = @([regex]::Matches($dumpsys, 'versionCode=([0-9]+)') | ForEach-Object { [long]$_.Groups[1].Value } | Sort-Object -Unique)
if ($versions.Count -ne 1) { Stop-Safe 'Installed versionCode could not be determined unambiguously.' }
$installedVersion = $versions[0]
Write-Host "Installed $package versionCode=$installedVersion"

$paths = (Invoke-Adb @('shell', 'pm', 'path', $package)) -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ -like 'package:*' }
if (-not $paths) { Stop-Safe 'pm path returned no installed APKs.' }
$pulled = @()
foreach ($remote in $paths) {
    $source = $remote.Substring(8)
    $name = Split-Path -Leaf $source
    $destination = Join-Path $backup $name
    if (Test-Path $destination) { $destination = Join-Path $backup ("$($pulled.Count)-$name") }
    Invoke-Adb @('pull', $source, $destination) | Out-Null
    if (-not (Test-Path $destination)) { Stop-Safe "Could not pull $source." }
    $pulled += $destination
}
$base = $pulled | Where-Object { (Split-Path -Leaf $_) -eq 'base.apk' } | Select-Object -First 1
if (-not $base) { $base = $pulled[0] }

$backupFile = Join-Path $backup 'app-data.ab'
Write-Host 'On the phone: approve adb backup, leave the password blank, and wait for completion. Do not start an install.'
Invoke-Adb @('backup', '-f', $backupFile, '-noapk', '-noshared', $package) | Out-Null
if (-not (Test-Path $backupFile) -or (Get-Item $backupFile).Length -lt 1024) { Stop-Safe 'adb backup produced no usable file. Obtain a verified legacy export or rooted backup before installing.' }
Test-Backup $backupFile
Write-Host "Backup contains package data: $backupFile (the script cannot verify the 100 clips; verify them separately)."

$signerTool = Find-SdkTool 'apksigner' $Apksigner
$installedCerts = Read-Certificates $signerTool $base
foreach ($apk in $pulled) {
    $splitCerts = Read-Certificates $signerTool $apk
    if (Compare-Object $installedCerts $splitCerts) { Stop-Safe "Installed split signer differs from base: $apk" }
}
Write-Host "Installed signer SHA-256: $($installedCerts -join ', ')"
if (-not $NewApk) {
    Write-Host 'Backup and installed signer captured. Supply -NewApk to compare a candidate; no install was performed.'
    exit 0
}

$newCerts = Read-Certificates $signerTool (Resolve-Path $NewApk).Path
if (Compare-Object $installedCerts $newCerts) { Stop-Safe "SIGNER MISMATCH. Installed: $($installedCerts -join ', '); candidate: $($newCerts -join ', '). Use the original signing key; do not install." }
$aaptTool = Find-SdkTool 'aapt2' $Aapt2
$newVersion = Read-Version $aaptTool (Resolve-Path $NewApk).Path
if ($newVersion -lt $installedVersion) { Stop-Safe "VERSION DOWNGRADE: installed=$installedVersion candidate=$newVersion. Rebuild with -PzenoVersionCode=<installed or higher>." }
Write-Host "MATCH: signer and package; candidate versionCode=$newVersion >= installed=$installedVersion. Backup: $backup"
Write-Host 'This does not verify clip format, voice lock or data migration. Do not install until the owner has approved that separately.'
