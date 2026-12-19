#!/usr/bin/env python3
"""Local review-only Mandate tooling. Requires Python 3 and OpenSSL with Ed25519."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
DEMO = ROOT / ".mandate-demo"
POLICY = ROOT / "app/src/debug/assets/mandate-committee.txt"
SIGNERS = ("reviewer-a", "reviewer-b", "reviewer-c")
FIELDS = (
    "schema", "id", "committee", "purpose", "asset", "network", "recipient",
    "amountZatoshi", "memo", "issuedAt", "expiresAt", "mode",
)
# Public Orchard-only fixture from upstream ZcashNu8BridgeTest. Review only.
RECIPIENT = "u1slqj8czntzrta99ttue9dt6v7xlsfpcg2fyr2ege088w6vzte9x7vk2368qm4yt7z7cfw9xa2lq0z5a92fjfuf7xue62r9wumul6udng"
SPKI_ED25519 = bytes.fromhex("302a300506032b6570032100")


def openssl(*args):
    return subprocess.check_output(["openssl", *map(str, args)])


def b64(data):
    return base64.urlsafe_b64encode(data).decode("ascii").rstrip("=")


def key_path(signer):
    return DEMO / f"{signer}.pem"


def public_key(signer):
    der = openssl("pkey", "-in", key_path(signer), "-pubout", "-outform", "DER")
    if not der.startswith(SPKI_ED25519) or len(der) != len(SPKI_ED25519) + 32:
        raise ValueError("Expected an Ed25519 public key")
    return der[len(SPKI_ED25519):]


def init():
    if DEMO.exists() or POLICY.exists():
        raise ValueError("Demo setup already exists. Keep existing keys or provision in a fresh checkout.")
    os.umask(0o077)
    DEMO.mkdir()
    keys = {}
    for signer in SIGNERS:
        openssl("genpkey", "-algorithm", "Ed25519", "-out", key_path(signer))
        keys[signer] = public_key(signer)
    fingerprint = hashlib.sha256(b"".join(keys.values())).hexdigest()[:24]
    committee = f"demo-{fingerprint}"
    POLICY.parent.mkdir(parents=True, exist_ok=True)
    with POLICY.open("x", encoding="ascii") as out:
        out.write(committee + "\n" + "".join(f"{name} {b64(key)}\n" for name, key in keys.items()))
    print(f"Provisioned {committee}. Rebuild the debug APK to trust its public keys.")


def policy():
    committee, *entries = POLICY.read_text(encoding="ascii").splitlines()
    return committee, dict(item.split() for item in entries)


def write_document(path, document):
    with path.open("x", encoding="utf-8") as stream:
        json.dump(document, stream, ensure_ascii=False, indent=2)
        stream.write("\n")


def create(args):
    committee, _ = policy()
    now = int(time.time())
    if not 1 <= args.zatoshi <= 2_100_000_000_000_000:
        raise ValueError("Amount is outside the ZEC supply bounds")
    if not 1 <= args.hours <= 720:
        raise ValueError("Validity must be 1–720 hours")
    for value, maximum in ((args.purpose, 240), (args.memo, 512)):
        if len(value.encode()) > maximum or any(not char.isprintable() for char in value):
            raise ValueError("Purpose or memo contains invalid text")
    if not args.purpose.strip():
        raise ValueError("Purpose is required")
    if not 1 <= len(args.recipient) <= 1024 or any(not "!" <= char <= "~" for char in args.recipient):
        raise ValueError("Recipient must be a raw Zcash address")
    payload = dict(zip(FIELDS, (
        1, uuid.uuid4().hex, committee, args.purpose, "ZEC", "mainnet", args.recipient,
        args.zatoshi, args.memo, now, now + args.hours * 3600, "review-only",
    ), strict=True))
    write_document(args.output, {"payload": payload, "approvals": []})


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"Repeated JSON field: {key}")
        result[key] = value
    return result


def sign(args):
    if args.input.stat().st_size > 16_384:
        raise ValueError("Input exceeds the mandate size limit")
    document = json.loads(args.input.read_text(encoding="utf-8"), object_pairs_hook=unique_object)
    payload = document["payload"]
    committee, keys = policy()
    if set(document) != {"payload", "approvals"} or set(payload) != set(FIELDS):
        raise ValueError("Unexpected document fields")
    if payload["committee"] != committee or b64(public_key(args.signer)) != keys.get(args.signer):
        raise ValueError("Key or document does not match the provisioned committee")
    for field in FIELDS:
        expected = int if field in ("schema", "amountZatoshi", "issuedAt", "expiresAt") else str
        if type(payload[field]) is not expected:
            raise ValueError(f"Wrong type for {field}")
    approvals = document["approvals"]
    if len(approvals) >= len(SIGNERS) or any(a["signer"] == args.signer for a in approvals):
        raise ValueError("Cannot add this approval")
    if (payload["schema"], payload["asset"], payload["network"], payload["mode"]) != (1, "ZEC", "mainnet", "review-only"):
        raise ValueError("Only schema 1 ZEC Mainnet review-only mandates are supported")
    print(json.dumps(payload, ensure_ascii=True, indent=2))
    if not args.yes and input(f"Approve as {args.signer}? Type yes: ") != "yes":
        raise ValueError("Approval cancelled")
    with tempfile.TemporaryDirectory(prefix="mandate-") as tmp:
        message = Path(tmp) / "payload"
        with message.open("wb") as stream:
            stream.write(b"unstoppable.mandate.payment\0")
            for field in FIELDS:
                value = str(payload[field]).encode("utf-8")
                stream.write(struct.pack(">I", len(value)))
                stream.write(value)
        signature = openssl("pkeyutl", "-sign", "-rawin", "-inkey", key_path(args.signer), "-in", message)
    approvals.append({"signer": args.signer, "signature": b64(signature)})
    write_document(args.output, document)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("init")
    new = commands.add_parser("create")
    new.add_argument("output", type=Path)
    new.add_argument("--purpose", required=True)
    new.add_argument("--recipient", default=RECIPIENT)
    new.add_argument("--zatoshi", required=True, type=int)
    new.add_argument("--hours", default=24, type=int)
    new.add_argument("--memo", default="")
    approve = commands.add_parser("sign")
    approve.add_argument("input", type=Path)
    approve.add_argument("output", type=Path)
    approve.add_argument("--signer", required=True, choices=SIGNERS)
    approve.add_argument("--yes", action="store_true", help="approve explicitly for automated demo use")
    args = parser.parse_args()
    try:
        if args.command == "init":
            init()
        elif args.command == "create":
            create(args)
        else:
            sign(args)
    except (ValueError, OSError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"mandate: {error}\n")


if __name__ == "__main__":
    main()
