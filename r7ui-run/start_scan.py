"""Sweep (lane R7-ui): start every PROCESS entry of the start catalogue the way the UI does, with only the variables
its start form declares (pass 'all': every field; pass 'required': required fields only), then report a refused start
or an incident. Token: the h2 profile's documented dev default, read from the yaml, never printed."""
import glob, json, os, re, sys, time, urllib.request, urllib.error
from datetime import datetime, timedelta, timezone

BASE = os.environ.get("API", "http://localhost:18180")
MODE = sys.argv[1] if len(sys.argv) > 1 else "all"
ONLY = sys.argv[2:] if len(sys.argv) > 2 else None
ROOT = "D:/sgw/r7-ui/sangam"
TOKEN = re.search(r"SANGAM_DEV_TOKEN:([^}]+)}", open(ROOT + "/sangam-server/src/main/resources/application-h2.yaml", encoding="utf-8").read()).group(1)

def call(method, path, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Authorization", "Bearer " + TOKEN)
    req.add_header("Accept", "application/json, application/problem+json")
    if data is not None:
        req.add_header("Content-Type", "application/json")
        req.add_header("Idempotency-Key", os.urandom(8).hex())
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            txt = r.read().decode("utf-8", "replace")
            return r.status, (json.loads(txt) if txt and "json" in (r.headers.get("Content-Type") or "") else txt)
    except urllib.error.HTTPError as e:
        txt = e.read().decode("utf-8", "replace")
        try:
            return e.code, json.loads(txt)
        except ValueError:
            return e.code, txt[:200]

forms = {}
for f in glob.glob(ROOT + "/**/packs/*/forms/*.form.json", recursive=True):
    try:
        j = json.load(open(f, encoding="utf-8"))
        forms["sangam:" + j["key"]] = j
    except Exception:
        pass

BAG = {"schemeId": "HOUSING-GRANT", "licenceType": "TRADE", "leaveType": "EL", "subjectHead": "ESTABLISHMENT",
       "serviceCode": "INCOME-CERT", "category": "SERVICE", "socialCategory": "OBC", "qualification": "GRADUATE",
       "amendmentType": "VARIATION", "applicantRef": "mobile:9XXXXXXXX0", "priority": "P2", "retentionCategory": "C"}
later = (datetime.now(timezone.utc) + timedelta(days=7)).strftime("%Y-%m-%dT%H:%M:%SZ")

def value(fd):
    t = (fd.get("type") or "string").lower()
    k = fd["id"]
    opts = fd.get("options") or fd.get("values") or []
    if opts:
        o = opts[0]
        return {"type": "String", "value": o.get("value") if isinstance(o, dict) else o}
    if k in BAG:
        return {"type": "String", "value": BAG[k]}
    if t in ("money",):
        return {"type": "Long", "value": 100000}
    if t in ("number", "decimal"):
        return {"type": "Decimal", "value": "1000"}
    if t in ("integer", "long", "int"):
        return {"type": "Long", "value": 3}
    if t in ("boolean", "checkbox", "bool"):
        return {"type": "Boolean", "value": False}
    if t in ("date", "datetime", "date-time"):
        return {"type": "Date", "value": later}
    if t in ("attachments", "attachment", "file", "files", "document"):
        return None
    return {"type": "String", "value": "X-" + k}

st, cat = call("GET", "/api/v1/start-catalogue")
assert st == 200, (st, cat)
results = []
for e in cat:
    if e["kind"] != "PROCESS" or (ONLY and e["key"] not in ONLY):
        continue
    fk = e.get("formKey")
    vars_ = {}
    if fk:
        form = forms.get(fk)
        if form is None:
            results.append({"key": e["key"], "name": e["name"], "outcome": "NO_FORM_FILE", "formKey": fk})
            continue
        for fd in form.get("fields", []):
            if MODE == "required" and not fd.get("required"):
                continue
            v = value(fd)
            if v is not None:
                vars_[fd["id"]] = v
    bk = "SCAN-%s-%s" % (MODE, e["key"])
    st, r = call("POST", "/api/v1/process-instances", {"key": e["key"], "businessKey": bk, "variables": vars_})
    if st >= 300:
        results.append({"key": e["key"], "name": e["name"], "outcome": "REFUSED", "status": st,
                        "detail": (r.get("detail") or r.get("title")) if isinstance(r, dict) else str(r)[:200], "formKey": fk})
        continue
    results.append({"key": e["key"], "name": e["name"], "outcome": "STARTED", "id": r.get("id"), "formKey": fk})

time.sleep(20)  # async continuations run on the job executor
for res in results:
    if res["outcome"] != "STARTED":
        continue
    st, inc = call("GET", "/engine-rest/incident?processInstanceId=" + res["id"])
    if st == 200 and inc:
        res["outcome"] = "INCIDENT"
        res["detail"] = "; ".join("%s: %s" % (i.get("activityId"), (i.get("incidentMessage") or "")[:200]) for i in inc)
    # incidents of called children
    st, sub = call("GET", "/engine-rest/process-instance?superProcessInstance=" + res["id"])
    if st == 200:
        for s in sub or []:
            st2, inc2 = call("GET", "/engine-rest/incident?processInstanceId=" + s["id"])
            if st2 == 200 and inc2:
                res["outcome"] = "INCIDENT"
                res["detail"] = (res.get("detail") or "") + "; child " + "; ".join(
                    "%s: %s" % (i.get("activityId"), (i.get("incidentMessage") or "")[:200]) for i in inc2)

out = "D:/sgw/r7ui-run/start_scan_%s.json" % MODE
json.dump(results, open(out, "w", encoding="utf-8"), indent=1, ensure_ascii=False)
from collections import Counter
print(Counter(r["outcome"] for r in results))
for r in results:
    if r["outcome"] not in ("STARTED",):
        print(r["outcome"], r["key"], "|", r.get("detail", r.get("formKey")))
