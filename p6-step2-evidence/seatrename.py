"""P-6 Step 2: rename reused seat ids inside the generator function of the pack that reuses them.

usage: python -I seatrename.py <packgen dir> show|apply
Each rename names the generator function (found by its seed call for the office) and the old/new id.
"""
import os
import re
import sys

# (office of the reusing pack's seed, old id, new id)
RENAMES = [
    ('BRANCH-RK', 'OPS-CHECKER', 'OPS-CHECKER-RK'),
    ('BRANCH-DEA', 'OPS-CHECKER', 'OPS-CHECKER-DEA'),
    ('COLLECTIONS', 'BRANCH-MGR', 'BRANCH-MGR-COLL'),
    ('COLLECTIONS', 'ZONAL-CREDIT', 'ZONAL-CREDIT-COLL'),
    ('COLLECTIONS', 'CREDIT-HEAD', 'CREDIT-HEAD-COLL'),
    ('BRANCH-LC', 'BRANCH-MGR', 'BRANCH-MGR-LC'),
    ('CLEARING', 'BRANCH-MGR', 'BRANCH-MGR-CLR'),
    ('NBFC-CREDIT', 'CREDIT-HEAD', 'CREDIT-HEAD-NBFC'),
    ('NBFC-DLG', 'CREDIT-HEAD', 'CREDIT-HEAD-DLG'),
    ('CLAIMS-MOTOR', 'CLAIMS-HANDLER', 'CLAIMS-HANDLER-MOTOR'),
    ('HIU', 'TREATING-DOCTOR', 'TREATING-DOCTOR-HIU'),
    ('PLANT', 'QA-HEAD', 'QA-HEAD-PLANT'),
    ('BROKER-SURV', 'COMPLIANCE-OFFICER', 'COMPLIANCE-OFFICER-SURV'),
    ('LIFE-CLAIMS', 'INVESTIGATOR', 'INVESTIGATOR-LIFE'),
    ('LIFE-CLAIMS', 'CLAIMS-MGR', 'CLAIMS-MGR-LIFE'),
    ('LIFE-CLAIMS', 'CLAIMS-HEAD', 'CLAIMS-HEAD-LIFE'),
    ('LIFE-CLAIMS', 'CLAIMS-REVIEW-COMMITTEE', 'CLAIMS-REVIEW-COMMITTEE-LIFE'),
    ('AGENCY', 'PRINCIPAL-OFFICER', 'PRINCIPAL-OFFICER-AGENCY'),
    ('PMS', 'LINE-MANAGER', 'LINE-MANAGER-PMS'),
    ('PMS', 'REVIEWER', 'REVIEWER-PMS'),
    ('BILLING-OFFICE', 'REV-CYCLE-MGR', 'REV-CYCLE-MGR-BILLING'),
    ('PRIVACY', 'DPO', 'DPO-PRIVACY'),
    ('TREASURY', 'ACCOUNTING-OFFICER', 'ACCOUNTING-OFFICER-TREASURY'),
    ('TREASURY', 'BUDGET-OFFICE', 'BUDGET-OFFICE-TREASURY'),
    ('TREASURY', 'AML-COMPLIANCE', 'AML-COMPLIANCE-TREASURY'),
    ('PAYER', 'COMPLIANCE-OFFICER', 'COMPLIANCE-OFFICER-PAYER'),
    ('LEGAL', 'LEGAL-COUNSEL', 'LEGAL-COUNSEL-LIT'),
    ('PROVIDER', 'FINANCIAL-COUNSELOR', 'FINANCIAL-COUNSELOR-GFE'),
]

# a whole quoted literal 'ID', or a value in a defaults list (=ID; or =ID'); never prose
ID = r"(?:(?<='){0}(?=')|(?<==){0}(?=[;']))"


def functions(src):
    """(start, end) of every top-level def block."""
    starts = [m.start() for m in re.finditer(r'^def ', src, re.M)] + [len(src)]
    return list(zip(starts, starts[1:]))


def main():
    root, mode = sys.argv[1], sys.argv[2]
    for name in sorted(os.listdir(root)):
        if not name.endswith('.py') or name.startswith('test_'):
            continue
        path = os.path.join(root, name)
        with open(path, encoding='utf-8') as f:
            src = f.read()
        out = src
        for a, b in reversed(functions(src)):
            block = out[a:b]
            for office, old, new in RENAMES:
                if not re.search(r"seeds\(\s*pk,\s*'" + re.escape(office) + "'", block):
                    continue
                for ln in block.splitlines():
                    if re.search(ID.format(re.escape(old)), ln):
                        print(f'{name} {office} {old}: {ascii(ln.strip()[:160])}')
                if mode == 'apply':
                    block = re.sub(ID.format(re.escape(old)), new, block)
                    # a seat whose designation code equals its old id keeps the designation (role codes are not seats)
                    block = block.replace("('" + new + "', '" + new + "',", "('" + new + "', '" + old + "',")
            out = out[:a] + block + out[b:]
        if mode == 'apply' and out != src:
            with open(path, 'w', encoding='utf-8', newline='') as f:
                f.write(out)


if __name__ == '__main__':
    main()
