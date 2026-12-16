#!/usr/bin/env python3
"""CDR 回调补充用例（临时脚本）"""
import json
import sys
import time
import urllib.error
import urllib.request
import hashlib
import hmac

BASE = "http://127.0.0.1:9997/api"
SECRET = "test-secret-123"


def sign(secret, ts, nonce, body):
    return hmac.new(secret.encode(), f"{ts}\n{nonce}\n{body}".encode(), hashlib.sha256).hexdigest()


def post(obj, signed=True, secret=SECRET, ts=None, path="/wh/open/call/cdr-callback", raw=False):
    if raw:
        raw_body = obj if isinstance(obj, str) else json.dumps(obj, separators=(",", ":"))
    else:
        raw_body = json.dumps(obj, separators=(",", ":"))
    headers = {"Content-Type": "application/json"}
    if signed:
        ts = str(ts if ts is not None else int(time.time() * 1000))
        headers.update({"X-Wh-Timestamp": ts, "X-Wh-Nonce": "n-" + str(time.time()),
                        "X-Wh-Signature": sign(secret, ts, "n-fixed", raw_body)})
        # 用同一个 nonce 参与签名，避免 header 与签名不一致
        headers["X-Wh-Nonce"] = "n-fixed"
    req = urllib.request.Request(BASE + path, data=raw_body.encode(), method="POST", headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return r.status, r.read().decode()
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "ignore")


def call(body, **kw):
    print(json.dumps(body, ensure_ascii=False))
    print(" =>", post(body, **kw))


if __name__ == "__main__":
    case = sys.argv[1]
    if case == "dup1001":
        call({"callNo": "WH20261215120000123ABCDEF", "durationSec": 30, "status": "CONNECTED",
              "recordingUrl": "http://rec/1.mp3"})
    elif case == "blank-recording-1001":
        call({"callNo": "WH20261215120000123ABCDEF", "durationSec": 45, "status": "CONNECTED",
              "recordingUrl": "   "})
    elif case == "fill-1003":
        call({"callNo": "WH20261215120000456UVWXYZ", "durationSec": 62, "status": "ANSWERED",
              "recordingUrl": "http://rec/1003.mp3"})
    elif case == "blank-1003":
        call({"callNo": "WH20261215120000456UVWXYZ", "durationSec": 90, "status": "CONNECTED",
              "recordingUrl": ""})
    elif case == "tenant77":
        call({"callNo": "WH20261215120000789TENANT77", "durationSec": 10, "status": "NOANSWER",
              "recordingUrl": None})
    elif case == "regress-status-1001":
        call({"callNo": "WH20261215120000123ABCDEF", "durationSec": 50, "status": "NO_ANSWER"})
    elif case == "big-duration":
        call({"callNo": "WH20261215120000123ABCDEF", "durationSec": 999999, "status": "CONNECTED"})
    else:
        raise SystemExit("unknown")
