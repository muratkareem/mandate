"""Run with python3 -B -m unittest tools.test_mandate."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from tools import mandate


class MandateCLI(unittest.TestCase):
    def test_isolated_round_trip(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / "tools/mandate.py"
            script.parent.mkdir()
            script.write_bytes(Path(mandate.__file__).read_bytes())
            trusted = root / "app/src/debug/assets/mandate-committee.txt"
            trusted.parent.mkdir(parents=True)
            trusted.write_bytes(mandate.POLICY.read_bytes())

            def run(*args, ok=True):
                result = subprocess.run([sys.executable, script, *args], cwd=root, capture_output=True)
                self.assertEqual(result.returncode, 0 if ok else 1, result.stderr)

            run("init")
            run("init", ok=False)
            run("--local", "create", "draft", "--purpose", "Workshop", "--zatoshi", "1")
            run("--local", "sign", "draft", "one", "--signer", "reviewer-a", "--yes")
            run("--local", "verify", "one", ok=False)
            run("--local", "sign", "one", "two", "--signer", "reviewer-c", "--yes")
            run("--local", "verify", "two")
            run("verify", "two", ok=False)
            self.assertEqual(trusted.read_bytes(), mandate.POLICY.read_bytes())

    def test_release_vectors(self):
        fixtures = mandate.ROOT / "docs/mandate/fixtures"
        approved = json.loads((fixtures / "mandate-approved.json").read_text())
        with patch("time.time", return_value=approved["payload"]["issuedAt"] + 1):
            for name in ("approved", "invalid", "tex", "transparent", "sapling"):
                self.assertEqual(len(mandate.checked(fixtures / f"mandate-{name}.json")["approvals"]), 2)
            for name in ("expired", "network", "tampered", "insufficient"):
                with self.subTest(name=name), self.assertRaises((ValueError, subprocess.CalledProcessError)):
                    mandate.checked(fixtures / f"mandate-{name}.json")

    def test_ambiguous_input(self):
        with tempfile.TemporaryDirectory() as folder:
            file = Path(folder) / "input"
            for raw in (b'{"payload":1,"payload":2}', b'\xff', b' ' * 16385, b'[]'):
                file.write_bytes(raw)
                with self.assertRaises(ValueError):
                    mandate.checked(file)
