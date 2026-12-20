"""Run with python3 -B -m unittest tools.test_mandate."""
import json
import hashlib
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
            run("--local", "inspect", "one")
            run("--local", "sign", "draft", "other", "--signer", "reviewer-c", "--yes")
            run("--local", "merge", "one", "one", "duplicate")
            run("--local", "verify", "duplicate", ok=False)
            run("--local", "merge", "one", "other", "two")
            run("--local", "verify", "two")
            run("--local", "--network", "testnet", "verify", "two", ok=False)
            run("--local", "create", "different", "--purpose", "Other", "--zatoshi", "1")
            run("--local", "merge", "one", "different", "invalid", ok=False)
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

    def test_commitment_matches_android_vector(self):
        payload = dict(schema=1, id="demo-001", committee="demo-committee", purpose="Community workshop",
                       asset="ZEC", network="mainnet", recipient="u1signedrecipient", amountZatoshi=500000,
                       memo="Materials", issuedAt=1799999940, expiresAt=1800000600, mode="review-only")
        payload["memo"] = mandate.effective_memo(payload, bytes(range(16)))
        self.assertEqual(payload["memo"],
                         "mandate:v1:000102030405060708090a0b0c0d0e0f:3c447598938e97c1034a1c711d4811e40edfb7907f1db4ae60dfa8e45b78512b|Materials")
        self.assertEqual(hashlib.sha256(mandate.signing_bytes(payload)).hexdigest(),
                         "33a5bd9fd6d93662eaa18b2c78291405ec64d2d677731c8f55b47752c6722037")
        self.assertIsNotNone(mandate.commitment(payload))
        for change in (dict(amountZatoshi=1), dict(recipient="different"), dict(network="testnet"),
                       dict(memo=payload["memo"] + "x")):
            with self.assertRaises(ValueError):
                mandate.commitment(dict(payload, **change))

    def test_preparation_receipt_rejects_changed_terms_and_chain_claims(self):
        document = json.loads((mandate.ROOT / "docs/mandate/fixtures/mandate-approved.json").read_text())
        payload = document["payload"]
        receipt = dict(schema=1, mandateId=payload["id"], committee=payload["committee"],
                       network=payload["network"], amountZatoshi=payload["amountZatoshi"],
                       approvedDigest=hashlib.sha256(mandate.signing_bytes(payload)).hexdigest(),
                       commitment=mandate.commitment(payload), status="terms-prepared", feeZatoshi=None,
                       proposalDigest=None, transactionCount=None)
        mandate.verify_preparation(document, receipt)
        mandate.verify_preparation(document, dict(receipt, status="sdk-proposal-generated", feeZatoshi=10000,
                                                 proposalDigest="a" * 64, transactionCount=1))
        for extra in (dict(amountZatoshi=1), dict(txId="fake"), dict(status="confirmed"),
                      dict(status="sdk-proposal-generated", feeZatoshi=True), dict(network="testnet")):
            with self.assertRaises(ValueError):
                mandate.verify_preparation(document, dict(receipt, **extra))

    def test_testnet_execution_record_matches_approved_terms(self):
        evidence = mandate.ROOT / "docs/mandate/evidence/phase13-testnet"
        document = json.loads((evidence / "approved.json").read_text())
        preparation = json.loads((evidence / "preparation.json").read_text())
        execution = json.loads((evidence / "execution.json").read_text())
        mandate.verify_execution(document, preparation, execution)
        with patch.object(mandate, "POLICY", evidence / "policy.txt"):
            mandate.checked(evidence / "approved.json", network="testnet",
                            at=document["payload"]["issuedAt"] + 1)
        for change in (dict(amountZatoshi=1), dict(txId="fake"), dict(status="submitted"),
                       dict(confirmedHeight=0), dict(proposalDigest="b" * 64)):
            with self.assertRaises(ValueError):
                mandate.verify_execution(document, preparation, dict(execution, **change))
