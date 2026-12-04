"""Register P-1: the baseline gets the POST of /compliance/reports in place of the GET (taken from the generated
contract, without the 421 response the 0.1.0 baseline does not define), the request schema, and the correction is put
on record in sangam-api-deprecations.yaml. Run after gen_openapi.py has regenerated sangam-api.yaml."""
import re
import sys

api = sys.argv[1] + '/sangam-rest/api/'


def read(p):
    s = open(p, encoding='utf-8', newline='').read()
    return s.replace('\r\n', '\n'), ('\r\n' if '\r\n' in s else '\n')


def write(p, s, nl):
    open(p, 'w', encoding='utf-8', newline='').write(s.replace('\n', nl))


def block(s, head, indent):
    """The lines from `head` up to the next line at the same indent."""
    m = re.search(r'^' + re.escape(head) + r'\n((?:' + ' ' * (indent + 1) + r'.*\n)+)', s, re.M)
    assert m, head
    return m.group(0)


cur, _ = read(api + 'sangam-api.yaml')
base, bnl = read(api + 'baseline/sangam-api-0.1.0.yaml')

new_path = block(cur, '  /compliance/reports:', 2)
assert '    post:\n' in new_path and '    get:\n' not in new_path
misdirected = "        '421':\n          $ref: '#/components/responses/MisdirectedRequest'\n"
assert new_path.count(misdirected) == 1
new_path = new_path.replace(misdirected, '')
old_path = block(base, '  /compliance/reports:', 2)
assert '    get:\n' in old_path and 'getComplianceReport' in old_path
base = base.replace(old_path, new_path)

new_schema = block(cur, '    ComplianceReportRequest:', 4)
assert '    ComplianceReportRequest:\n' not in base
anchor = '    ComplianceReport:\n'
assert base.count(anchor) == 1
base = base.replace(anchor, new_schema + anchor)
for ref in set(re.findall(r"\$ref: '#/components/(\w+)/([\w-]+)'", new_path + new_schema)):
    assert re.search(r'^    ' + re.escape(ref[1]) + r':\n', base, re.M), ref
write(api + 'baseline/sangam-api-0.1.0.yaml', base, bnl)

dep, dnl = read(api + 'sangam-api-deprecations.yaml')
assert dep.endswith('\n') and '/compliance/reports' not in dep
dep += '''  - method: GET
    path: /compliance/reports
    corrected: 2026-11-21
    baseline: baseline/sangam-api-0.1.0.yaml
    from: "GET /compliance/reports?from&to&verifyChains&format (operationId getComplianceReport): the period and the format as query parameters"
    to: "POST /compliance/reports with the JSON body ComplianceReportRequest {from, to, verifyChains, format} and an Idempotency-Key (operationId generateComplianceReport, command compliance.report.generate); same answers and permission; the GET is removed (405)"
    reason: "generation inserts CMP_REPORT and audit REPORT_GENERATED; a GET must not write (CodeQL alert 298)"
    decision: "owner, 2026-11-20 (register P-1, 'Move to POST'; 0.1.0 unreleased)"
'''
write(api + 'sangam-api-deprecations.yaml', dep, dnl)
print('ok')
