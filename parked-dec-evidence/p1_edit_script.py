import sys
root = sys.argv[1]
p = root + '/deploy/evidence/generate_compliance_report.sh'
s = open(p, encoding='utf-8', newline='').read()
a = '''# (profile h2, dev token, loopback only, no container), fetches GET /api/v1/compliance/reports as JSON and HTML, stops.
'''
b = '''# (profile h2, dev token, loopback only, no container), generates the report with POST /api/v1/compliance/reports
# (JSON body, one Idempotency-Key per call; generation writes CMP_REPORT and an audit event, so it is not a GET), once
# as JSON and once as HTML, stops.
'''
assert a in s
s = s.replace(a, b)
a = '''  curl -fsS -H "Authorization: Bearer $TOKEN" \\
    "http://127.0.0.1:$PORT/api/v1/compliance/reports?from=$FROM&to=$TO&verifyChains=true&format=$fmt" \\
    -o "$OUT/compliance-evidence-report.$fmt"
'''
b = '''  curl -fsS -X POST -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \\
    -H "Accept: application/json, text/html, application/problem+json" \\
    -H "Idempotency-Key: evidence-report-$fmt-$(date +%s)-$$" \\
    --data "{\\"from\\":\\"$FROM\\",\\"to\\":\\"$TO\\",\\"verifyChains\\":true,\\"format\\":\\"$fmt\\"}" \\
    "http://127.0.0.1:$PORT/api/v1/compliance/reports" \\
    -o "$OUT/compliance-evidence-report.$fmt"
'''
assert a in s
s = s.replace(a, b)
open(p, 'w', encoding='utf-8', newline='').write(s)
p = root + '/deploy/evidence/build_evidence_pack.py'
s = open(p, encoding='utf-8', newline='').read()
a = "(`GET /api/v1/compliance/reports`)"
assert a in s
s = s.replace(a, "(`POST /api/v1/compliance/reports`)")
open(p, 'w', encoding='utf-8', newline='').write(s)
print("ok")
