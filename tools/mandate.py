#!/usr/bin/env python3
"""Local Mandate document and receipt checks. Requires Python 3 and OpenSSL with Ed25519."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import struct
import unicodedata
import subprocess
import tempfile
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
DEMO = ROOT / ".mandate-demo"
LOCAL_POLICY = DEMO / "mandate-committee.txt"
POLICY = ROOT / "app/src/debug/assets/mandate-committee.txt"
SIGNERS = ("reviewer-a", "reviewer-b", "reviewer-c")
FIELDS = (
    "schema", "id", "committee", "purpose", "asset", "network", "recipient",
    "amountZatoshi", "memo", "issuedAt", "expiresAt", "mode",
)
# Public Orchard-only fixture from upstream ZcashNu8BridgeTest. Review only.
RECIPIENT = "u1slqj8czntzrta99ttue9dt6v7xlsfpcg2fyr2ege088w6vzte9x7vk2368qm4yt7z7cfw9xa2lq0z5a92fjfuf7xue62r9wumul6udng"
SPKI_ED25519 = bytes.fromhex("302a300506032b6570032100")
COMMITMENT_PREFIX = "mandate:v1:"
COMMITMENT_FORMAT = re.compile(r"mandate:v1:([0-9a-f]{32}):([0-9a-f]{64})\|(.*)", re.DOTALL)


def openssl(*args):
    try:
        return subprocess.check_output(["openssl", *map(str, args)], stderr=subprocess.PIPE)
    except subprocess.CalledProcessError as error:
        if "-verify" in args:
            raise ValueError("Signature verification failed") from error
        raise ValueError("Check OpenSSL Ed25519 support and local key provisioning") from error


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
    if DEMO.exists():
        raise ValueError("Demo setup already exists. Keep existing keys or provision in a fresh checkout.")
    os.umask(0o077)
    DEMO.mkdir()
    keys = {}
    for signer in SIGNERS:
        openssl("genpkey", "-algorithm", "Ed25519", "-out", key_path(signer))
        keys[signer] = public_key(signer)
    fingerprint = hashlib.sha256(b"".join(keys.values())).hexdigest()[:24]
    committee = f"demo-{fingerprint}"
    with LOCAL_POLICY.open("x", encoding="ascii") as out:
        out.write(committee + "\n" + "".join(f"{name} {b64(key)}\n" for name, key in keys.items()))
    print(f"Provisioned {committee}. Use --local for this independent committee.")


def policy():
    committee, *entries = POLICY.read_text(encoding="ascii").splitlines()
    keys = dict(item.split() for item in entries)
    if len(entries) != 3 or set(keys) != set(SIGNERS) or len(set(keys.values())) != 3:
        raise ValueError("Expected three distinct trusted demo keys")
    for value in keys.values():
        decode(value, 32)
    return committee, keys


def write_document(path, document):
    with path.open("x", encoding="utf-8") as stream:
        json.dump(document, stream, ensure_ascii=False, indent=2)
        stream.write("\n")


def create(args):
    committee, _ = policy()
    now = int(time.time())
    if args.recipient is None:
        if args.network != "mainnet":
            raise ValueError("Testnet requires an explicit recipient")
        args.recipient = RECIPIENT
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
        1, uuid.uuid4().hex, committee, args.purpose, "ZEC", args.network, args.recipient,
        args.zatoshi, args.memo, now, now + args.hours * 3600, "review-only",
    ), strict=True))
    if not args.legacy_memo:
        payload["memo"] = effective_memo(payload, secrets.token_bytes(16))
    validate(payload, committee, args.network)
    write_document(args.output, {"payload": payload, "approvals": []})


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"Repeated JSON field: {key}")
        result[key] = value
    return result


def decode(value, length):
    raw = base64.urlsafe_b64decode(value + "===")
    if len(raw) != length or b64(raw) != value:
        raise ValueError("Invalid key or signature encoding")
    return raw


def signing_bytes(payload):
    message = bytearray(b"unstoppable.mandate.payment\0")
    for field in FIELDS:
        value = str(payload[field]).encode("utf-8")
        message.extend(struct.pack(">I", len(value)))
        message.extend(value)
    return bytes(message)


def effective_memo(payload, salt):
    if len(salt) != 16:
        raise ValueError("Commitment salt must contain 16 bytes")
    digest = hashlib.sha256(b"unstoppable.mandate.commitment.v1\0" + salt + signing_bytes(payload)).hexdigest()
    memo = f"{COMMITMENT_PREFIX}{salt.hex()}:{digest}|{payload['memo']}"
    if len(memo.encode("utf-8")) > 512:
        raise ValueError("Committed memo exceeds 512 bytes")
    return memo


def commitment(payload):
    memo = payload["memo"]
    if not memo.startswith(COMMITMENT_PREFIX):
        return None
    match = COMMITMENT_FORMAT.fullmatch(memo)
    if not match:
        raise ValueError("Malformed mandate commitment")
    salt, digest, original = match.groups()
    if effective_memo(dict(payload, memo=original), bytes.fromhex(salt)) != memo:
        raise ValueError("Memo commitment does not match the approved terms")
    return digest


def validate(payload, committee, network="mainnet", at=None):
    if not isinstance(payload, dict) or set(payload) != set(FIELDS):
        raise ValueError("Unexpected payload fields")
    for field in FIELDS:
        expected = int if field in ("schema", "amountZatoshi", "issuedAt", "expiresAt") else str
        if type(payload[field]) is not expected:
            raise ValueError(f"Wrong type for {field}")
    if payload["committee"] != committee or not all(
        re.fullmatch("[a-z0-9][a-z0-9-]{0,63}", payload[key]) for key in ("id", "committee")
    ):
        raise ValueError("Untrusted committee or invalid identifier")
    if network not in ("mainnet", "testnet") or (payload["schema"], payload["asset"], payload["network"], payload["mode"]) != (1, "ZEC", network, "review-only"):
        raise ValueError(f"Expected a {network} ZEC review-only document")
    if not 1 <= payload["amountZatoshi"] <= 2_100_000_000_000_000:
        raise ValueError("Invalid zatoshi amount")
    start, end = payload["issuedAt"], payload["expiresAt"]
    if not (0 < start <= (int(time.time()) if at is None else at) < end and end - start <= 30 * 86400):
        raise ValueError("Expired or invalid approval window")
    if not re.fullmatch("[!-~]{1,1024}", payload["recipient"]) or not payload["purpose"].strip():
        raise ValueError("Invalid recipient text or missing purpose")
    for name, limit in (("purpose", 240), ("memo", 512)):
        value = payload[name]
        if len(value.encode()) > limit or any(unicodedata.category(c) in ("Cc", "Cf") for c in value):
            raise ValueError(f"Invalid {name}")
    commitment(payload)


def checked(path, require_threshold=True, network="mainnet", at=None):
    with path.open("rb") as stream:
        data = stream.read(16385)
    if len(data) > 16384:
        raise ValueError("Document exceeds 16 KiB")
    document = json.loads(data.decode("utf-8"), object_pairs_hook=unique_object)
    if not isinstance(document, dict) or set(document) != {"payload", "approvals"}:
        raise ValueError("Unexpected document fields")
    committee, keys = policy()
    validate(document["payload"], committee, network, at)
    approvals = document["approvals"]
    if not isinstance(approvals, list) or len(approvals) > 3:
        raise ValueError("Invalid approval list")
    seen = set()
    with tempfile.TemporaryDirectory() as folder:
        root = Path(folder)
        message = root / "payload"
        message.write_bytes(signing_bytes(document["payload"]))
        for approval in approvals:
            if not isinstance(approval, dict) or set(approval) != {"signer", "signature"}:
                raise ValueError("Invalid approval")
            name = approval["signer"]
            if name not in keys or name in seen:
                raise ValueError("Unknown or repeated signer")
            key, sig = root / "public.der", root / "signature"
            key.write_bytes(SPKI_ED25519 + decode(keys[name], 32))
            sig.write_bytes(decode(approval["signature"], 64))
            openssl("pkeyutl", "-verify", "-rawin", "-pubin", "-keyform", "DER",
                    "-inkey", key, "-in", message, "-sigfile", sig)
            seen.add(name)
    if require_threshold and len(seen) < 2:
        raise ValueError("Need two distinct approvals")
    return document


def sign(args):
    document = checked(args.input, require_threshold=False, network=args.network)
    payload, approvals = document["payload"], document["approvals"]
    if b64(public_key(args.signer)) != policy()[1][args.signer]:
        raise ValueError("Signing key does not match trusted committee")
    if any(a["signer"] == args.signer for a in approvals):
        raise ValueError("Already approved")
    print(json.dumps(payload, ensure_ascii=True, indent=2))
    if not args.yes and input(f"Approve as {args.signer}? Type yes: ") != "yes":
        raise ValueError("Approval cancelled")
    with tempfile.TemporaryDirectory() as folder:
        message = Path(folder) / "payload"
        message.write_bytes(signing_bytes(payload))
        signature = openssl("pkeyutl", "-sign", "-rawin", "-inkey", key_path(args.signer), "-in", message)
    approvals.append({"signer": args.signer, "signature": b64(signature)})
    write_document(args.output, document)


def merge(args):
    first, second = [checked(path, require_threshold=False, network=args.network)
                     for path in (args.first, args.second)]
    if first["payload"] != second["payload"]:
        raise ValueError("Cannot merge approvals for different proposals")
    approvals = {}
    for approval in first["approvals"] + second["approvals"]:
        name = approval["signer"]
        if name in approvals and approvals[name] != approval:
            raise ValueError("Conflicting signatures from the same signer")
        approvals[name] = approval
    write_document(args.output, dict(first, approvals=list(approvals.values())))


def verify_preparation(document, receipt):
    payload = document["payload"]
    if not isinstance(receipt, dict):
        raise ValueError("Expected a preparation receipt")
    expected = {
        "schema": 1, "mandateId": payload["id"], "committee": payload["committee"],
        "network": payload["network"], "amountZatoshi": payload["amountZatoshi"],
        "approvedDigest": hashlib.sha256(signing_bytes(payload)).hexdigest(),
        "commitment": commitment(payload),
    }
    if set(receipt) != set(expected) | {"status", "feeZatoshi", "proposalDigest", "transactionCount"} or any(
        type(receipt[key]) is not type(value) or receipt[key] != value for key, value in expected.items()
    ):
        raise ValueError("Preparation receipt does not match the approved terms")
    status, fee = receipt["status"], receipt["feeZatoshi"]
    digest, count = receipt["proposalDigest"], receipt["transactionCount"]
    if status == "terms-prepared" and fee is None and digest is None and count is None:
        return
    if (status == "sdk-proposal-generated" and type(fee) is int and 0 <= fee <= 2_100_000_000_000_000
            and isinstance(digest, str) and re.fullmatch("[0-9a-f]{64}", digest)
            and type(count) is int and count > 0):
        return
    raise ValueError("Invalid preparation status or fee")


def verify_execution(document, preparation, execution):
    verify_preparation(document, preparation)
    if preparation["status"] != "sdk-proposal-generated" or preparation["transactionCount"] != 1:
        raise ValueError("Execution needs one exact SDK proposal")
    payload = document["payload"]
    expected = {
        "schema": 1, "mandateId": payload["id"], "committee": payload["committee"],
        "network": payload["network"], "approvedDigest": preparation["approvedDigest"],
        "proposalDigest": preparation["proposalDigest"], "recipient": payload["recipient"],
        "amountZatoshi": payload["amountZatoshi"], "feeZatoshi": preparation["feeZatoshi"],
    }
    if not isinstance(execution, dict) or set(execution) != set(expected) | {"status", "txId", "confirmedHeight"}:
        raise ValueError("Unexpected execution fields")
    if any(type(execution[key]) is not type(value) or execution[key] != value
           for key, value in expected.items()):
        raise ValueError("Execution does not match approved payment and proposal")
    if (execution["status"] != "confirmed" or not isinstance(execution["txId"], str)
            or not re.fullmatch("[0-9a-f]{64}", execution["txId"])
            or type(execution["confirmedHeight"]) is not int or execution["confirmedHeight"] <= 0):
        raise ValueError("Execution is not a confirmed transaction record")


def read_json(path, label):
    with path.open("rb") as stream:
        raw = stream.read(16385)
    if len(raw) > 16384:
        raise ValueError(f"{label} exceeds 16 KiB")
    return json.loads(raw.decode("utf-8"), object_pairs_hook=unique_object)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    global POLICY
    trust = parser.add_mutually_exclusive_group()
    trust.add_argument("--local", action="store_true", help="Use the independent local demo policy")
    trust.add_argument("--policy", type=Path, help="Use an independently trusted public committee policy")
    parser.add_argument("--network", choices=("mainnet", "testnet"), default="mainnet",
                        help="Expected network (offline governance verification only)")
    parser.add_argument("--at", type=int, help="Review historical approval at this Unix time")
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("init")
    commands.add_parser("verify").add_argument("input", type=Path)
    commands.add_parser("inspect").add_argument("input", type=Path)
    new = commands.add_parser("create")
    new.add_argument("output", type=Path)
    new.add_argument("--purpose", required=True)
    new.add_argument("--recipient")
    new.add_argument("--zatoshi", required=True, type=int)
    new.add_argument("--hours", default=24, type=int)
    new.add_argument("--memo", default="")
    new.add_argument("--legacy-memo", action="store_true", help="Keep an uncommitted memo as in Phase 12")
    approve = commands.add_parser("sign")
    approve.add_argument("input", type=Path)
    approve.add_argument("output", type=Path)
    approve.add_argument("--signer", required=True, choices=SIGNERS)
    approve.add_argument("--yes", action="store_true", help="approve explicitly for automated demo use")
    combine = commands.add_parser("merge")
    combine.add_argument("first", type=Path)
    combine.add_argument("second", type=Path)
    combine.add_argument("output", type=Path)
    prepare = commands.add_parser("verify-preparation")
    prepare.add_argument("input", type=Path)
    prepare.add_argument("receipt", type=Path)
    execute = commands.add_parser("verify-execution")
    execute.add_argument("input", type=Path)
    execute.add_argument("preparation", type=Path)
    execute.add_argument("execution", type=Path)
    args = parser.parse_args()
    if args.local:
        POLICY = LOCAL_POLICY
    elif args.policy:
        POLICY = args.policy
    try:
        if args.command == "init":
            init()
        elif args.command in ("verify", "inspect"):
            result = checked(args.input, require_threshold=args.command == "verify", network=args.network, at=args.at)
            payload = result["payload"]
            print("Verified governance signatures:", len(result["approvals"]), "of 2 required")
            print("Approved terms SHA-256:", hashlib.sha256(signing_bytes(payload)).hexdigest())
            print("Memo commitment:", commitment(payload) or "absent")
            print("No chain evidence checked")
        elif args.command == "create":
            create(args)
        elif args.command == "merge":
            merge(args)
        elif args.command == "verify-preparation":
            result = checked(args.input, network=args.network, at=args.at)
            receipt = read_json(args.receipt, "Preparation receipt")
            verify_preparation(result, receipt)
            print("Approved terms and receipt commitment match.")
            print("Preparation status and fee are self-reported. No transaction or chain evidence verified.")
        elif args.command == "verify-execution":
            result = checked(args.input, network=args.network, at=args.at)
            preparation = read_json(args.preparation, "Preparation receipt")
            execution = read_json(args.execution, "Execution receipt")
            verify_execution(result, preparation, execution)
            print("Approved terms, SDK proposal and execution record correspond.")
            print("TXID and height are self-reported here; verify them with an independent chain/viewing source.")
        else:
            sign(args)
    except (ValueError, TypeError, RecursionError, OSError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"mandate: {error}\n")


if __name__ == "__main__":
    main()
