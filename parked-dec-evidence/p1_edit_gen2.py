import sys
p = sys.argv[1] + '/sangam-rest/api/gen_openapi.py'
s = open(p, encoding='utf-8', newline='').read()
for a, b in [('CMP_EVIDENCE_REPORT_GENERATED; `format: html` returns text/html.',
              'CMP_EVIDENCE_REPORT_GENERATED; format `html` returns text/html.'),
             ('(JSON; `format: html` in the request returns the HTML rendering)',
              '(JSON; format `html` in the request returns the HTML rendering)')]:
    assert s.count(a) == 1, a
    s = s.replace(a, b)
open(p, 'w', encoding='utf-8', newline='').write(s)
print('ok')
