"""Tiny API probe (lane R7-ui): python api.py METHOD PATH [json-body] [accept]. Token: h2 dev default, never printed."""
import json, os, re, sys, urllib.request, urllib.error
BASE = os.environ.get("API", "http://localhost:18180")
TOKEN = re.search(r"SANGAM_DEV_TOKEN:([^}]+)}", open("D:/sgw/r7-ui/sangam/sangam-server/src/main/resources/application-h2.yaml", encoding="utf-8").read()).group(1)
m, p = sys.argv[1], sys.argv[2]
body = sys.argv[3] if len(sys.argv) > 3 and sys.argv[3] else None
acc = sys.argv[4] if len(sys.argv) > 4 else "application/json, application/problem+json"
req = urllib.request.Request(BASE + p, data=body.encode() if body else None, method=m)
req.add_header("Authorization", "Bearer " + TOKEN)
req.add_header("Accept", acc)
if body:
    req.add_header("Content-Type", "application/json")
    req.add_header("Idempotency-Key", os.urandom(8).hex())
try:
    with urllib.request.urlopen(req, timeout=60) as r:
        print(r.status, r.headers.get("Content-Type"), "X-Total-Count=", r.headers.get("X-Total-Count"))
        print(r.read().decode("utf-8", "replace")[: int(os.environ.get("N", "3000"))])
except urllib.error.HTTPError as e:
    print(e.code, e.headers.get("Content-Type"))
    print(e.read().decode("utf-8", "replace")[:1500])
