import sys
p = sys.argv[1] + '/sangam-rest/api/gen_openapi.py'
s = open(p, encoding='utf-8', newline='').read()
nl = '\r\n' if '\r\n' in s else '\n'
s = s.replace('\r\n', '\n')
a = '''schema("ComplianceReport", "Compliance evidence report (JSON; `?format=html` returns the HTML rendering). X-Sangam-Report-Hash carries its hash.",
       "reportId hash content:obj json html")
'''
b = '''# register P-1 (owner decision 2026-11-20, "Move to POST"; CodeQL alert 298): generating the report inserts CMP_REPORT
# and writes the audit event, so it is a POST with this body; the GET of /compliance/reports is removed (corrections:
# in sangam-api-deprecations.yaml)
schema("ComplianceReportRequest", "The period [from, to) of a compliance evidence report to generate, and how it is answered.",
       "from:dt to:dt verifyChains:bool format", ["from", "to"], enums={"format": ["json", "html"]},
       descs={"from": "Start of the period (inclusive). Required.",
              "to": "End of the period (exclusive). Required.",
              "verifyChains": "Verify the tenant's audit chains for the report. Default true.",
              "format": "`json` (default) answers the report as application/json; `html` answers its HTML rendering as text/html."})
schema("ComplianceReport", "Compliance evidence report (JSON; `format: html` in the request returns the HTML rendering). X-Sangam-Report-Hash carries its hash.",
       "reportId hash content:obj json html")
'''
assert a in s
s = s.replace(a, b)
a = '''op("get", C + "/reports", "getComplianceReport", "Compliance", "Compliance evidence report",
   "Evidence report for [from, to); `format=html` returns text/html.", CR + ["R42"],
   params=[q("from", "dt", required=True), q("to", "dt", required=True), q("verifyChains", "bool"),
           q("format", enum=["json", "html"])],
   resp=(200, {"application/json": {"schema": R("ComplianceReport")}, "text/html": {"schema": {"type": "string"}}}),
   perm="audit.read", errors=STD_R)
'''
b = '''op("post", C + "/reports", "generateComplianceReport", "Compliance", "Generate the compliance evidence report",
   "Generates the evidence report for [from, to), stores its hash (CMP_REPORT) and writes the audit event "
   "CMP_EVIDENCE_REPORT_GENERATED; `format: html` returns text/html. X-Sangam-Report-Hash carries the hash. A missing "
   "`from` or `to` is 400 VALIDATION_FAILED. Generation writes, so there is no GET of this path (405).",
   CR + ["R42", "R41"], body="ComplianceReportRequest",
   resp=(200, {"application/json": {"schema": R("ComplianceReport")}, "text/html": {"schema": {"type": "string"}}}),
   cmd="compliance.report.generate", perm="audit.read", errors=STD_R)
'''
assert a in s
s = s.replace(a, b)
open(p, 'w', encoding='utf-8', newline='').write(s.replace('\n', nl))
print('ok')
