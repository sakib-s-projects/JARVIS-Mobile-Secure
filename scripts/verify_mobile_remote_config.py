#!/usr/bin/env python3
"""Live verification of the exact signed remote-config endpoint pinned by the Android client."""

from __future__ import annotations

import base64
import datetime as dt
import json
import os
import re
import subprocess
import tempfile
import urllib.error
import urllib.request
from pathlib import Path

SOURCE = Path("app/src/main/java/com/orbit/assistant/MobileRemoteConfig.java")
MAX_RESPONSE_BYTES = 16 * 1024
MAX_VALIDITY_SECONDS = 8 * 24 * 60 * 60
USER_AGENT = "JARVIS-RemoteConfig-Verification/1.0 (+https://github.com/sakib-s-projects/JARVIS-Mobile-Secure)"


class RejectRedirects(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise urllib.error.HTTPError(req.full_url, code, "redirect rejected", headers, fp)


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"FAIL: {message}")


def canonical(value):
    if isinstance(value, dict):
        return "{" + ",".join(
            json.dumps(key, ensure_ascii=False, separators=(",", ":")) + ":" + canonical(value[key])
            for key in sorted(value)
        ) + "}"
    if isinstance(value, list):
        return "[" + ",".join(canonical(item) for item in value) + "]"
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))


def main() -> None:
    source = SOURCE.read_text(encoding="utf-8")
    endpoint_match = re.search(r'ENDPOINT\s*=\s*"([^"]+)"', source)
    key_match = re.search(r'PUBLIC_KEY_B64\s*=\s*"([^"]+)"', source)
    require(endpoint_match and key_match, "could not read endpoint/public key from Android source")
    endpoint = os.environ.get("JARVIS_REMOTE_CONFIG_VERIFY_URL", endpoint_match.group(1))
    public_key = base64.b64decode(key_match.group(1), validate=True)

    opener = urllib.request.build_opener(RejectRedirects)
    request = urllib.request.Request(
        endpoint,
        headers={
            "Accept": "application/json",
            "Cache-Control": "no-cache",
            "User-Agent": USER_AGENT,
        },
        method="GET",
    )
    try:
        with opener.open(request, timeout=12) as response:
            require(response.status == 200, f"unexpected HTTP status {response.status}")
            require("application/json" in response.headers.get("Content-Type", "").lower(),
                    "response content type is not JSON")
            raw = response.read(MAX_RESPONSE_BYTES + 1)
    except urllib.error.HTTPError as exc:
        detail = exc.read(1024).decode("utf-8", errors="replace").replace("\\n", " ")[:400]
        raise SystemExit(
            f"FAIL: endpoint returned HTTP {exc.code}; redirects are not followed; "
            f"response={detail or '<empty>'}"
        ) from exc
    except Exception as exc:
        raise SystemExit(f"FAIL: endpoint request failed ({type(exc).__name__})") from exc

    require(len(raw) <= MAX_RESPONSE_BYTES, "response exceeds Android 16 KiB limit")
    try:
        envelope = json.loads(raw)
    except Exception as exc:
        raise SystemExit("FAIL: response is not valid JSON") from exc
    require(isinstance(envelope, dict), "envelope is not an object")

    required = {
        "schemaVersion", "configVersion", "issuedAt", "expiresAt",
        "minimumAppVersionCode", "channel", "config", "signature",
    }
    require(set(envelope) == required, "envelope fields do not match the strict allowlist")
    require(type(envelope["schemaVersion"]) is int and envelope["schemaVersion"] == 1,
            "unsupported schemaVersion")
    require(type(envelope["configVersion"]) is int
            and 1 <= envelope["configVersion"] <= 2_147_483_647, "invalid configVersion")
    require(envelope["channel"] == "stable", "channel is not stable")
    require(type(envelope["minimumAppVersionCode"]) is int
            and 0 <= envelope["minimumAppVersionCode"] <= 2_147_483_647,
            "invalid minimumAppVersionCode")
    require(isinstance(envelope["issuedAt"], str) and isinstance(envelope["expiresAt"], str),
            "timestamps must be strings")
    require(isinstance(envelope["signature"], str), "signature must be a base64 string")

    try:
        issued = dt.datetime.fromisoformat(envelope["issuedAt"].replace("Z", "+00:00"))
        expires = dt.datetime.fromisoformat(envelope["expiresAt"].replace("Z", "+00:00"))
    except Exception as exc:
        raise SystemExit("FAIL: invalid issuedAt/expiresAt timestamp") from exc
    now = dt.datetime.now(dt.timezone.utc)
    require(issued.tzinfo is not None and expires.tzinfo is not None, "timestamps must include timezone")
    require(issued <= now + dt.timedelta(minutes=5), "issuedAt is too far in the future")
    require(expires > now, "config is expired")
    require(expires > issued, "expiresAt must be after issuedAt")
    require((expires - issued).total_seconds() <= MAX_VALIDITY_SECONDS,
            "config validity exceeds Android maximum")

    config = envelope["config"]
    require(isinstance(config, dict), "config is not an object")
    require(set(config) == {"featureFlags", "routingPolicy"}, "config top-level allowlist mismatch")
    flags = config["featureFlags"]
    routing = config["routingPolicy"]
    require(isinstance(flags, dict) and set(flags) == {
        "maintenanceNoticeEnabled", "remoteConfigStatusVisible"
    }, "featureFlags allowlist mismatch")
    require(isinstance(routing, dict) and set(routing) == {"fallbackAllowed"},
            "routingPolicy allowlist mismatch")
    require(all(type(value) is bool for value in flags.values()), "featureFlags values must be booleans")
    require(all(type(value) is bool for value in routing.values()), "routingPolicy values must be booleans")

    signature = base64.b64decode(envelope["signature"], validate=True)
    payload = {key: value for key, value in envelope.items() if key != "signature"}
    canonical_bytes = canonical(payload).encode("utf-8")

    with tempfile.TemporaryDirectory() as tmp:
        tmp_path = Path(tmp)
        (tmp_path / "public.der").write_bytes(public_key)
        (tmp_path / "payload.json").write_bytes(canonical_bytes)
        (tmp_path / "signature.bin").write_bytes(signature)
        convert = subprocess.run(
            ["openssl", "pkey", "-pubin", "-inform", "DER", "-in", str(tmp_path / "public.der"),
             "-out", str(tmp_path / "public.pem")],
            capture_output=True, text=True,
        )
        require(convert.returncode == 0, "pinned RSA public key could not be parsed")
        verify = subprocess.run(
            ["openssl", "dgst", "-sha256", "-verify", str(tmp_path / "public.pem"),
             "-signature", str(tmp_path / "signature.bin"), str(tmp_path / "payload.json")],
            capture_output=True, text=True,
        )
        require(verify.returncode == 0, "RSA/SHA-256 signature verification failed")

    print(
        "PASS: live staging response verified "
        f"(HTTP 200, config v{envelope['configVersion']}, "
        f"RSA/SHA-256, stable channel, unexpired, allowlist valid, "
        f"{len(raw)} bytes)."
    )


if __name__ == "__main__":
    main()
