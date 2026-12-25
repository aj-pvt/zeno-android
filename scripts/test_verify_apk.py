import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
import zipfile
import verify_apk

SCRIPT = Path(__file__).with_name("verify_apk.py")


class ApkValidatorTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.apk = Path(self.temp.name) / "test.apk"

    def write(self, extra=(), compression=zipfile.ZIP_STORED):
        with zipfile.ZipFile(self.apk, "w", compression=compression) as archive:
            archive.writestr("AndroidManifest.xml", b"manifest")
            archive.writestr("assets/licenses/OFL-InstrumentSans.txt", b"license")
            archive.writestr("assets/licenses/OFL-AzeretMono.txt", b"license")
            for name in extra:
                archive.writestr(name, b"data")

    def run_validator(self, *args):
        return subprocess.run([sys.executable, str(SCRIPT), str(self.apk), "--allow-no-aapt", *args], capture_output=True, text=True)

    def test_default_package_is_owner_package(self):
        self.assertEqual("com.heygemini.wakeword", verify_apk.DEFAULT_PACKAGE)

    def test_pure_kotlin_apk_passes(self):
        self.write()
        result = self.run_validator()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("Native libraries: 0", result.stdout)

    def test_arm64_native_library_passes(self):
        self.write(["lib/arm64-v8a/libexample.so"])
        result = self.run_validator()
        self.assertEqual(0, result.returncode, result.stderr)

    def test_wrong_abi_fails(self):
        self.write(["lib/x86_64/libexample.so"])
        result = self.run_validator()
        self.assertNotEqual(0, result.returncode)
        self.assertIn("Unexpected native ABIs", result.stderr)

    def test_compressed_model_fails(self):
        self.write(["assets/models/example.onnx"], compression=zipfile.ZIP_DEFLATED)
        result = self.run_validator()
        self.assertNotEqual(0, result.returncode)
        self.assertIn("must be uncompressed", result.stderr)


if __name__ == "__main__":
    unittest.main()
