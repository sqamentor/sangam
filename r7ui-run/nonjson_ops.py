import sys, yaml
spec = yaml.safe_load(open(sys.argv[1], encoding="utf-8"))
for path, item in spec["paths"].items():
    for m, op in item.items():
        if m not in ("get", "post", "put", "delete", "patch"):
            continue
        for code, r in (op.get("responses") or {}).items():
            if not str(code).startswith("2"):
                continue
            ct = list((r.get("content") or {}).keys())
            if ct and "application/json" not in ct:
                print(m.upper(), path, code, ct)
