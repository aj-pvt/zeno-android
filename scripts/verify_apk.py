#!/usr/bin/env python3
"""Inspect a Zeno APK without claiming native/model/device verification that did not occur."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import zipfile

DEFAULT_PACKAGE = "com.heygemini.wakeword"


def aapt2_path() -> str | None:
    configured = shutil.which("aapt2")
    if configured:
        return configured
    for key in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        base = os.environ.get(key)
        if base:
            candidate = Path(base) / "build-tools" / "34.0.0" / "aapt2"
            if candidate.is_file():
                return str(candidate)
    return None


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--package", default=os.environ.get("ZENO_APPLICATION_ID", DEFAULT_PACKAGE))
    parser.add_argument("--expected-abi", default=os.environ.get("ZENO_ABI", "arm64-v8a"))
    parser.add_argument("--minimum-version-code", type=int, default=int(os.environ.get("ZENO_INSTALLED_VERSION_CODE") or "1"))
    parser.add_argument("--allow-no-aapt", action="store_true", help="ZIP-only diagnostics, not a full manifest verification")
    args = parser.parse_args()
    if not args.apk.is_file():
        print(f"APK not found: {args.apk}", file=sys.stderr)
        return 1
    failures = []
    with zipfile.ZipFile(args.apk) as archive:
        entries = archive.infolist()
        names = [entry.filename for entry in entries]
        corrupt = archive.testzip()
        if corrupt:
            failures.append(f"Corrupt ZIP entry: {corrupt}")
        if len(names) != len(set(names)):
            failures.append("Duplicate ZIP entries")
        if "AndroidManifest.xml" not in names:
            failures.append("AndroidManifest.xml missing")
        for required in ("assets/licenses/OFL-InstrumentSans.txt", "assets/licenses/OFL-AzeretMono.txt"):
            if required not in names:
                failures.append(f"Missing font license: {required}")
        native = [name for name in names if name.startswith("lib/") and name.endswith(".so")]
        abis = sorted({name.split("/")[1] for name in native if len(name.split("/")) >= 3})
        if abis and abis != [args.expected_abi]:
            failures.append(f"Unexpected native ABIs {abis}; expected [{args.expected_abi}]")
        models = [entry for entry in entries if entry.filename.startswith("assets/") and entry.filename.endswith((".onnx", ".ort", ".tflite"))]
        for entry in models:
            if entry.compress_type != zipfile.ZIP_STORED:
                failures.append(f"Model asset must be uncompressed: {entry.filename}")
        print(f"APK: {args.apk} ({args.apk.stat().st_size:,} bytes)")
        print(f"Native libraries: {len(native)}; ABIs: {', '.join(abis) if abis else 'none (Kotlin/AGSL; no native model runtime)'}")
        print(f"Model assets: {len(models)}; uncompressed: {all(entry.compress_type == zipfile.ZIP_STORED for entry in models)}")
    aapt = None if args.allow_no_aapt else aapt2_path()
    if aapt:
        result = subprocess.run([aapt, "dump", "badging", str(args.apk)], text=True, capture_output=True, check=False)
        if result.returncode:
            failures.append(f"aapt2 failed: {result.stderr.strip()}")
        else:
            package = re.search(r"^package: name='([^']+)'", result.stdout, re.MULTILINE)
            version = re.search(r"^package: name='[^']+' versionCode='([0-9]+)'", result.stdout, re.MULTILINE)
            target = re.search(r"^sdkVersion:'[^']+'\s*$", result.stdout, re.MULTILINE)
            target_sdk = re.search(r"^targetSdkVersion:'([^']+)'", result.stdout, re.MULTILINE)
            if not package or package.group(1) != args.package:
                failures.append(f"Manifest package mismatch: {package.group(1) if package else 'missing'} != {args.package}")
            if not target_sdk or target_sdk.group(1) != "34":
                failures.append(f"Manifest targetSdk mismatch: {target_sdk.group(1) if target_sdk else 'missing'} != 34")
            if not target:
                failures.append("Manifest minSdk missing")
            if not version or int(version.group(1)) < args.minimum_version_code:
                failures.append(f"Manifest versionCode {version.group(1) if version else 'missing'} is below minimum {args.minimum_version_code}")
            print(f"Manifest: package={package.group(1) if package else '?'} versionCode={version.group(1) if version else '?'} targetSdk={target_sdk.group(1) if target_sdk else '?'}")
    elif args.allow_no_aapt:
        print("aapt2 unavailable; manifest verification skipped by explicit flag", file=sys.stderr)
    else:
        failures.append("aapt2 unavailable; install Android build-tools 34.0.0")
    if failures:
        for failure in failures:
            print(f"ERROR: {failure}", file=sys.stderr)
        return 1
    print("APK packaging checks passed. This does not verify device behavior or model runtime compatibility.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
