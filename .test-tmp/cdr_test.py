#!/usr/bin/env python3
"""临时联调脚本：生成 CDR 回调签名并调用开放回调接口（不属于交付物）"""
import hashlib
import hmac
import json
import sys
import time
import urllib.error
import urllib.request

BASE = "http://127.0.0.1:9997/api"
SECRET = "test-secret-123"
PATH = "/wh/open/call/cdr-callback"


def sign(secret, ts, nonce, body):
    canonical = f"{ts}\n{nonce}\n{body}".encode("utf-8")
    return hmac.new(secret.encode("utf-8"), canonical, hashlib.sha256).hexdigest()


def post(body_obj, headers=None, path=PATH, raw=None):
    body = raw if raw is not None else json.dumps(body_obj, separators=(",", ":"))
    req = urllib.request.Request(BASE + path, data=body.encode("utf-8"), method="POST")
    req.add_header("Content-Type", "application/json")
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, resp.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "ignore")


def signed(body_obj, ts=None, nonce="n-1", secret=SECRET, path=PATH):
    ts = str(ts if ts is not None else int(time.time() * 1000))
    raw = json.dumps(body_obj, separators=(",", ":"))
    return post(body_obj, {
        "X-Wh-Timestamp": ts,
        "X-Wh-Nonce": nonce,
        "X-Wh-Signature": sign(secret, ts, nonce, raw),
    }, path=path, raw=raw)


if __name__ == "__main__":
    case = sys.argv[1]
    payload = {"callNo": "WH20261215120000123ABCDEF", "durationSec": 30,
               "status": "CONNECTED", "recordingUrl": "http://rec/1.mp3"}
    if case == "nosig":
        print(post(payload))
    elif case == "badsig":
        ts = str(int(time.time() * 1000))
        print(post(payload, {"X-Wh-Timestamp": ts, "X-Wh-Nonce": "n-1",
                             "X-Wh-Signature": "0" * 64}))
    elif case == "expired":
        print(signed(payload, ts=int(time.time() * 1000) - 600000))
    elif case == "future-expired":
        print(signed(payload, ts=int(time.time() * 1000) + 600000))
    elif case == "ok":
        print(signed(payload))
    elif case == "ok-seconds":
        print(signed(payload, ts=int(time.time())))
    elif case == "old-path":
        print(signed(payload, path="/wh/call/cdr-callback"))
    else:
        raise SystemExit("unknown case")
