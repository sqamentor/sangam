# SPDX-License-Identifier: Apache-2.0
"""Government finance (IFMS) packs `gov.ifms.*` built on the generic services (ADR-D-20):

- configuration profiles (`config.*` connectors: profile values, document-type catalogue, classification, number series)
  from `sangam-config`; the government data is in `src/main/resources/profiles/` (GOI, its departments, 36 States/UTs);
- the limit / fund ledger (`ledger.*` connectors) from `sangam-ledger`;
- delegation and rule tables as DMN (DFPR / GFR / CCS (Pension) Rules 2021 defaults; a State replaces a table with a
  tenant override, never with code).

Requirement ids: IFC-nnn (sangam/docs/records/IFMS-CENTRAL-REQUIREMENTS.md), IFS-nnn / IFS-<ST>-nnn and GA-nn
(sangam/docs/records/IFMS-STATES-REQUIREMENTS.md).
"""
from lib import C, q
from packs import Pack
from common import core, outcome, end_ok, rejection, reject_with, withdraw, availability_query, availability_conditions, \
    checked_query, check_conditions, unconfirmed_hold
import forms
from money import M, major  # noqa: F401  (amounts inside FEEL expressions, minor units)
from sector import powers
import os as _os
import sys as _sys

# SL-102 (ADR-D-20 single source): the GOI money thresholds are profile data. tools/profilegen holds them (integer minor
# units of the profile currency, SD-398) and writes them to profiles/in/GOI.yaml; the pack DMNs below take the same
# values from that data instead of keeping a second copy. The profilegen modules are plain Python (no YAML), so packgen
# still runs without PyYAML (ci-build.yml runs it before installing PyYAML); appended, so packgen modules win any name.
_sys.path.append(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..', 'profilegen'))
from central import IN as _IN_PROFILE  # noqa: E402
from goi import GOI as _GOI_PROFILE, REAPP as _REAPP_PROFILE  # noqa: E402


def profile_major(pk, minor_units):
    """A GOI profile amount (minor units of the profile currency) as the major-unit text a money DMN column is authored
    in (lib.dmn converts it back to the same minor units). The pack must be in the profile's currency, never assumed."""
    ccy = _IN_PROFILE['locale']['currency']
    if pk.currency != ccy:
        raise ValueError(f'{pk.id}: pack currency {pk.currency} differs from the GOI profile currency {ccy}')
    return major(minor_units, ccy)

SIDE = ['GP-14', 'VI.5']

# ------------------------------------------------------------------------------------------------ labels (en / hi)
IFMS_L = {
    'billFamily': ('Bill family', 'बिल श्रेणी', 'readonly'),
    'formNumber': ('Form number', 'प्रपत्र संख्या', 'readonly'),
    'headOfAccount': ('Head of account', 'लेखा शीर्ष', 'string'),
    'grantNo': ('Grant / demand number', 'अनुदान / माँग संख्या', 'string'),
    'chargedVoted': ('Charged / voted', 'भारित / दत्तमत', 'select'),
    'ddoCode': ('DDO code', 'आहरण एवं संवितरण अधिकारी कोड', 'string'),
    'payee': ('Payee', 'आदाता', 'string'),
    'payeeAccount': ('Payee bank account', 'आदाता का बैंक खाता', 'string'),
    'sanctionRef': ('Sanction reference', 'स्वीकृति संदर्भ', 'string'),
    'claimPeriod': ('Claim period / due date', 'दावा अवधि / देय तिथि', 'date'),
    'tokenNo': ('Token number', 'टोकन संख्या', 'readonly'),
    'objectionCodes': ('Objection codes (with rule)', 'आपत्ति कोड (नियम सहित)', 'multiselect'),
    'objectionMemo': ('Objection memo', 'आपत्ति ज्ञापन', 'text'),
    'dscSerial': ('DSC serial', 'डीएससी क्रमांक', 'string'),
    'objectGroup': ('Object-head group', 'उद्देश्य शीर्ष समूह', 'select'),
    'reappFlags': ('Line flags (charged, NS/NIS, supplementary, CF advance, secret service ...)', 'शीर्ष फ़्लैग', 'multiselect'),
    'percentOfBe': ('Increase as % of BE', 'बजट अनुमान का % वृद्धि', 'number'),
    'beAmount': ('Budget estimate (BE)', 'बजट अनुमान', 'money'),
    'reAmount': ('Revised estimate (RE)', 'संशोधित अनुमान', 'money'),
    'actuals': ('Actuals to date', 'अब तक का वास्तविक व्यय', 'money'),
    'fiscalYear': ('Financial year', 'वित्तीय वर्ष', 'string'),
    'supplementaryKind': ('Supplementary kind (cash / technical / token)', 'अनुपूरक का प्रकार', 'select'),
    'newServiceFlag': ('New service / new instrument of service', 'नई सेवा / सेवा का नया साधन', 'boolean'),
    'surrenderAmount': ('Amount to surrender', 'समर्पित राशि', 'money'),
    'grantee': ('Grantee', 'अनुदान प्राप्तकर्ता', 'string'),
    'granteeType': ('Grantee type', 'अनुदान प्राप्तकर्ता का प्रकार', 'select'),
    'recurringGrant': ('Recurring grant', 'आवर्ती अनुदान', 'boolean'),
    'ucStatus': ('Utilisation certificate status', 'उपयोगिता प्रमाण पत्र की स्थिति', 'select'),
    'unspentBalance': ('Unspent balance with the grantee', 'प्राप्तकर्ता के पास अव्ययित शेष', 'money'),
    'releasePercent': ('Release as % of sanction', 'स्वीकृति का % विमुक्ति', 'number'),
    'ucForm': ('UC form (12-A / 12-B / 12-C)', 'उपयोगिता प्रमाण पत्र प्रपत्र', 'readonly'),
    'slsCode': ('State-linked scheme (SLS)', 'राज्य-संबद्ध योजना', 'string'),
    'motherSanctionNo': ('Mother sanction', 'मूल स्वीकृति', 'string'),
    'centreShare': ('Centre share', 'केंद्र अंश', 'money'),
    'stateShare': ('State share', 'राज्य अंश', 'money'),
    'reissueTag': ('Reissue tag', 'पुनर्जारी टैग', 'readonly'),
    'receiptHead': ('Receipt head', 'प्राप्ति शीर्ष', 'string'),
    'utr': ('UTR / CIN', 'यूटीआर / सीआईएन', 'string'),
    'lastEmoluments': ('Last emoluments', 'अंतिम परिलब्धियाँ', 'money'),
    'averageEmoluments': ('Average emoluments (10 months)', 'औसत परिलब्धियाँ (10 माह)', 'money'),
    'ageNextBirthday': ('Age next birthday', 'अगले जन्मदिन पर आयु', 'integer'),
    'commutationPercent': ('Commutation (%)', 'राशिकरण (%)', 'number'),
    'gpfAccount': ('GPF account number', 'जीपीएफ खाता संख्या', 'string'),
    'opReasonCode': ('Payment refusal / return reason', 'भुगतान अस्वीकृति / वापसी का कारण', 'readonly'),
    'payeeNotVerifiedReason': ('Payee not verified: reason', 'आदाता सत्यापित नहीं: कारण', 'readonly'),
    'ifmsResReasonCode': ('IFMS budget reservation: reason', 'IFMS बजट आरक्षण: कारण', 'readonly'),
    'claimPeriodFrom': ('Claim period from', 'दावा अवधि से', 'date'),
    'claimPeriodTo': ('Claim period to', 'दावा अवधि तक', 'date'),
    'signCode': ('Signing code (demo signer, SD-656)', 'हस्ताक्षर कोड (डेमो, SD-656)', 'string'),
    'ifmsBstBillState': ('IFMS bill status', 'IFMS बिल स्थिति', 'readonly'),
    'ifmsPayPaymentState': ('IFMS payment status', 'IFMS भुगतान स्थिति', 'readonly'),
    'payeeVersionId': ('Verified payee version', 'सत्यापित आदाता संस्करण', 'readonly'),
    'gpfPurpose': ('Purpose of advance / withdrawal', 'अग्रिम / आहरण का प्रयोजन', 'select'),
    'gpfBalance': ('GPF balance', 'जीपीएफ शेष', 'money'),
    'advanceKind': ('Advance kind', 'अग्रिम का प्रकार', 'select'),
    'instalments': ('Recovery instalments', 'वसूली किस्तें', 'integer'),
    'accountsMonth': ('Accounts month', 'लेखा माह', 'string'),
    'closingCut': ('Closing cut', 'समापन चरण', 'select'),
    'schemeName': ('Scheme / project', 'योजना / परियोजना', 'string'),
    'totalOutlay': ('Total outlay (incl. EBR, external aid, state share)', 'कुल परिव्यय', 'money'),
    'appraisalForum': ('Appraisal forum', 'मूल्यांकन मंच', 'readonly'),
    'approvalAuthority': ('Approval authority', 'अनुमोदन प्राधिकारी', 'readonly'),
    'paraNo': ('Audit para number', 'लेखापरीक्षा पैरा संख्या', 'string'),
    'atnText': ('Action taken note', 'की गई कार्रवाई टिप्पणी', 'text'),
    'stage': ('Stage', 'चरण', 'select'),
    'holder': ('Holder (office / DDO)', 'धारक (कार्यालय / डीडीओ)', 'string'),
}
IFMS_OPT = {
    'passBill': ('Pass', 'पारित करें'), 'object': ('Raise objection', 'आपत्ति उठाएँ'), 'returnBill': ('Return to DDO', 'डीडीओ को वापस करें'),
    'forwardNext': ('Forward to next level', 'अगले स्तर को अग्रेषित करें'), 'signed': ('Signed (DSC)', 'हस्ताक्षरित (डीएससी)'),
    'faConcur': ('Concur', 'सहमति'), 'faNotConcur': ('Do not concur', 'असहमति'), 'surrenderNow': ('Surrender', 'समर्पित करें'),
    'retainSavings': ('Retain', 'रखें'), 'accepted': ('Accepted', 'स्वीकृत'), 'pending': ('Pending', 'लंबित'),
    'settlePara': ('Settle', 'निपटान करें'), 'furtherAction': ('Further action required', 'आगे कार्रवाई आवश्यक'),
    'allocate': ('Allocate', 'आवंटित करें'), 'matched': ('Matched', 'मिलान हुआ'), 'unaccounted': ('Unaccounted', 'अलेखित'),
    'refund': ('Refund', 'वापसी करें'), 'book': ('Book to head', 'शीर्ष में दर्ज करें'),
    'compiled': ('Compiled', 'संकलित'), 'blacklist': ('Blacklist grantee', 'प्राप्तकर्ता को काली सूची में डालें'),
    'remind': ('Remind', 'स्मरण कराएँ'),
}
for k, v in IFMS_L.items():
    forms.L.setdefault(k, v)
for k, v in IFMS_OPT.items():
    forms.OPT.setdefault(k, v)


def seeds(pk, office, rows, prefix):
    pk.seeds(offices=[{'id': office, 'parent': ''}],
             seats=[{'id': sid, 'role': role, 'office': office, 'reportsTo': up, 'name': {'en': en, 'hi': hi}}
                    for sid, role, up, en, hi in rows],
             holdings=[{'seat': sid, 'person': prefix + '.' + sid.lower(), 'basis': 'SUBSTANTIVE', 'from': '2026-01-01'}
                       for sid, _, _, _, _ in rows],
             roles=[{'code': role, 'name': {'en': en, 'hi': hi}} for _, role, _, en, hi in rows])


PAO_SEATS = [('DDO-1', 'DDO', 'HOO-1', 'Drawing and disbursing officer', 'आहरण एवं संवितरण अधिकारी'),
             ('HOO-1', 'HOO', None, 'Head of Office', 'कार्यालय प्रमुख'),
             ('BD-1', 'BILL_DISTRIBUTOR', 'AAO-1', 'Bill distributor', 'बिल वितरक'),
             ('DH-1', 'DEALING_HAND', 'AAO-1', 'Dealing hand', 'व्यवहार सहायक'),
             ('AAO-1', 'AAO', 'PAO-1', 'Assistant accounts officer', 'सहायक लेखा अधिकारी'),
             ('PAO-1', 'PAO', 'PRAO-1', 'Pay and accounts officer', 'वेतन एवं लेखा अधिकारी'),
             ('SS-1', 'SECOND_SIGNATORY', 'PRAO-1', 'Second signatory', 'द्वितीय हस्ताक्षरकर्ता'),
             ('PRAO-1', 'PR_AO', 'FA-1', 'Principal accounts officer', 'प्रधान लेखा अधिकारी'),
             ('FA-1', 'FA', 'SECY-1', 'Financial adviser', 'वित्तीय सलाहकार'),
             ('SECY-1', 'CAA', None, 'Secretary (Chief Accounting Authority)', 'सचिव (मुख्य लेखा प्राधिकारी)')]

CONFIG_CONNECTORS = [('config.profile', 'a', 'G-CONFIG', 'Profile values of the tenant (sangam-config)'),
                     ('config.documentType', 'a', 'G-CONFIG', 'Document-type catalogue (bill types, forms, chains, rails)'),
                     ('config.classification', 'a', 'G-CONFIG', 'Classification validation (head of account)'),
                     ('config.series', 'a', 'G-CONFIG', 'Number series (token, voucher)')]


def ledger_conn(op, purpose):
    return ('ledger.' + op, 'a', 'G-LEDGER', purpose + ' (sangam-ledger, idempotent by operationId)')


def authority(pk, key, rows, doc):
    pk.dmn(key, 'Competent authority', 'FIRST', [('Amount (INR)', 'amount', 'money')],
           [('competentRole', 'Competent role', 'string')], [([t], [q(r)], n) for t, r, n in rows], doc=doc)


def ifms_powers(pk, key, case, rows, unverified=None):
    """Delegated-power table of one IFMS case type (SL-31): rows (role, limit, citation); limit None = the rule confers
    the power without a money ceiling. `unverified` (reason) marks the table as a pack placeholder: the value is the
    pack's working default, not read from the rule text, and readiness reports PACK_PLACEHOLDER_UNCONFIRMED until the
    tenant deploys a confirmed override of `key`."""
    powers(pk, key, [((role, case), limit, note) for role, limit, note in rows],
           doc='Delegated powers for ' + case + ' (SL-31). ' + ('UNVERIFIED: ' + unverified if unverified
                                                               else 'Values cited from the rule text in the corpus.'))
    if unverified:
        for role, limit, _ in rows:
            pk.placeholder(key, f'{role} {case} ' + ('no monetary limit' if limit is None else f'up to {limit}'),
                           unverified)


def task(s, id, name, seat, form, decision, fields, spec='5WD', sod=False, bind=None):
    return s.sla_task(id, name, seat, form=form, decision=decision, fields=fields, default_spec=spec, sod=sod, bind=bind)


# ================================================================================================ PAO chain
def pao_chain():
    pk = Pack('gov.ifms.pao-chain', 'ifms-pao-chain', 'Pay and accounts office pre-check chain',
              'वेतन एवं लेखा कार्यालय पूर्व-जाँच शृंखला', 'IFMS',
              'Token from the number series (unique per office per day), bill distributor with FIFO assignment, '
              'dealing hand and AAO checks, PAO pass / objection / return (only the PAO returns a bill), objection memo '
              'citing the rule, signature count from the chain template (two DSCs at or above the profile threshold), '
              'treasury variant of configurable depth with no-edit policy. Called by every gov.ifms bill.',
              ['IFC-093', 'IFC-094', 'IFC-095', 'IFC-096', 'IFC-097', 'IFC-098', 'IFC-112', 'IFC-256', 'IFS-047', 'IFS-048',
               'IFS-073', 'IFS-ML-003', 'IFS-ML-004', 'IFS-HR-002', 'IFS-OD-003', 'IFS-TG-005', 'IFS-KL-007', 'IFS-UP-003',
               'IFS-AP-004', 'GA-07', 'GA-23', 'GP-02', 'GP-17'],
              connectors=CONFIG_CONNECTORS)
    p = pk.proc('sangam-ifms-pao-chain', 'PAO / treasury pre-check', '', start={'materialFields': 'billType,amount,tokenNo,payeeAccount,currency,purpose'})
    s = p.root
    st = s.start('pc_start', 'Bill received', initiator=None)
    d = s.setv('pc_defaults', 'Configuration', defaults='tokenSeries=TOKEN;tokenless=false;billDistributorSeat=BD-1;'
               'dealingSeat=DH-1;aaoSeat=AAO-1;paoSeat=PAO-1;secondSignatorySeat=SS-1;amount=0;'
               'tokenNo=;billType=GENERIC')
    # EV-M-1521 (owner decision): no default PAO decision. A pass is only the bound decision passBill (its approval
    # is what core execution checks before money moves); any other or unknown value is refused, never passed.
    tok = s.conn('pc_token', 'Token number (series TOKEN)', 'config.series', 'series.next', 'submit',
                 'tokenSeries>series,ddoCode>unit', 'token', step='token')
    # the chain is the bill type's approval chain (documentType.get -> docApprovalChain, passed in by the bill);
    # no default chain: an unknown chain fails the lookup instead of counting one signature. SL-115: the count is
    # cleared before the lookup, and a count that is not confirmed requires the second signature (the stricter
    # chain), never one signature
    sige, sig = checked_query(s, 'pc_sigs', 'Signatures required (chain template)', 'config.documentType',
                              'chain.signatures', 'docApprovalChain>chainId,amount', 'chain', ['chainSignatures'])
    s.seq(st, d, tok, sige)
    e1, x1 = task(s, 'pc_distribute', 'Assign bill in FIFO order | फीफो क्रम में बिल सौंपें', 'billDistributorSeat',
                  'ifms-pao-chain/distribute', ('distributeDecision', ['forwardNext']), ['tokenNo', 'billType', 'amount'], '1WD')
    e2, x2 = task(s, 'pc_dealing', 'Dealing hand check | व्यवहार सहायक की जाँच', 'dealingSeat', 'ifms-pao-chain/dealing',
                  ('dealingDecision', ['forwardNext', 'object']), ['tokenNo', 'objectionCodes', 'remarks'], '2WD')
    e3, x3 = task(s, 'pc_aao', 'AAO check | सहायक लेखा अधिकारी की जाँच', 'aaoSeat', 'ifms-pao-chain/aao',
                  ('aaoDecision', ['forwardNext', 'object']), ['tokenNo', 'objectionCodes', 'remarks'], '1WD', sod=True)
    e4, x4 = task(s, 'pc_pao', 'PAO pass, object or return | पीएओ: पारित, आपत्ति या वापसी', 'paoSeat', 'ifms-pao-chain/pao',
                  ('paoDecision', ['passBill', 'object', 'returnBill']), ['tokenNo', 'objectionCodes', 'objectionMemo', 'dscSerial'],
                  '1WD', sod=True, bind='passBill')
    s.flow(sig, e1)
    s.seq(x1, e2)
    s.seq(x2, e3)
    s.seq(x3, e4)
    memo = s.svc('pc_memo', 'Objection memo (rule cited)', C['DOC'], {'template': 'objection-memo'})
    out_ret = s.setv('pc_returned', 'Outcome: returned', values='paoOutcome=RETURNED')
    out_obj = s.setv('pc_objected', 'Outcome: objection', values='paoOutcome=OBJECTED')
    g = s.xgw('pc_paoGw', 'PAO decision?')
    s.flow(x4, g)
    s.flow(g, memo, "paoDecision == 'object'", 'object')
    s.flow(g, out_ret, "paoDecision == 'returnBill'", 'return (PAO only)')
    s.seq(memo, out_obj)
    sg = s.xgw('pc_sigGw', 'Second signatory needed?')
    s.flow(g, sg, "paoDecision == 'passBill'", 'pass')
    refused = s.setv('pc_refused', 'Outcome: refused (no bound PAO decision)',
                     values='paoOutcome=REFUSED;paoRefusal=PAO_DECISION_NOT_BOUND')
    s.flow(g, refused, None, 'other or unknown decision: refused', default=True)
    s.flow(refused, s.end('pc_endRefused', 'Refused: no bound PAO decision'))
    e5, x5 = task(s, 'pc_second', 'Second signature (DSC) | द्वितीय हस्ताक्षर (डीएससी)', 'secondSignatorySeat',
                  'ifms-pao-chain/second', ('secondDecision', ['signed', 'returnBill']), ['dscSerial', 'remarks'], '1WD', sod=True)
    passed = s.setv('pc_passed', 'Outcome: passed', values='paoOutcome=PASSED')
    sig_unconfirmed, two = check_conditions([('chain', ['chainSignatures'])], 'chainSignatures >= 2')
    # EV-M-1518 (owner decision): a signature count that is not confirmed (no chain.signatures answer) fails closed
    # with a clear refusal instead of guessing the chain's depth. It is decided after the PAO's bound pass, so every
    # end of the chain lies behind the PAO (MoneyPathGuard, owner decision A1); the bill goes back to the DDO.
    sig_refused = s.setv('pc_sigsRefused', 'Outcome: refused (signature count not confirmed)',
                         values='paoOutcome=REFUSED;paoRefusal=SIGNATURE_COUNT_UNCONFIRMED')
    s.flow(sg, sig_refused, sig_unconfirmed, 'count not confirmed: refused')
    s.flow(sig_refused, s.end('pc_endSigRefused', 'Refused: signature count not confirmed'))
    s.flow(sg, e5, two, 'two signatures')
    s.flow(sg, passed, None, 'one signature', default=True)
    g5 = s.xgw('pc_secGw')
    s.flow(x5, g5)
    s.flow(g5, passed, "secondDecision == 'signed'", 'signed')
    s.flow(g5, out_ret, None, 'returned', default=True)
    # dealing hand / AAO objections go up to the PAO as remarks: only the PAO returns a bill (CAM 2.2.8)
    end = s.end('pc_end', 'Chain complete')
    s.flow(passed, end)
    s.flow(out_obj, s.end('pc_endObj', 'Objected'))
    s.flow(out_ret, s.end('pc_endRet', 'Returned'))
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'pc')
    pk.accept('PC-1', 'Two signatures at or above the threshold', ['IFC-098'], 'chain PAO_3 with band 10 lakh',
              'a bill of 12 lakh passes', 'the second-signatory task is created', {'amount': 1200000, 'chainSignatures': 2})


# ================================================================================================ catalogue-driven bill
FAMILIES = [('establishment-pay', 'ESTABLISHMENT_PAY', 'PAY', 'Pay bill', 'वेतन बिल', ['IFC-166', 'IFC-167', 'IFC-168', 'IFC-169', 'IFS-071', 'IFS-HP-004', 'IFS-TR-001']),
            ('personal-claim', 'PERSONAL_CLAIM', 'TA_TOUR', 'Personal claim (TA, LTC, medical, CEA)', 'व्यक्तिगत दावा', ['IFC-091', 'IFC-117', 'IFC-120', 'IFC-182', 'IFC-183']),
            ('contingent', 'CONTINGENT', 'CONTINGENT', 'Contingent / imprest bill', 'आकस्मिक / अग्रदाय बिल', ['IFC-107', 'IFS-049', 'IFS-GJ-001', 'IFS-BR-002']),
            ('vendor', 'VENDOR', 'VENDOR_INVOICE', 'Supplier / GeM bill', 'आपूर्तिकर्ता / जेम बिल', ['IFC-115', 'IFS-068', 'IFS-OD-009']),
            ('grant', 'GRANT', 'GIA', 'Grant-in-aid bill', 'सहायता अनुदान बिल', ['IFC-085', 'IFS-050']),
            ('refund', 'REFUND', 'REFUND_REVENUE', 'Refund bill', 'वापसी बिल', ['IFC-116']),
            ('advance', 'ADVANCE', 'HBA', 'Advance bill', 'अग्रिम बिल', ['IFC-180']),
            ('provident-fund', 'PROVIDENT_FUND', 'GPF_FINAL', 'Provident fund bill', 'भविष्य निधि बिल', ['IFC-171']),
            ('retirement', 'RETIREMENT', 'RETIREMENT_BENEFITS', 'Retirement benefits bill', 'सेवानिवृत्ति लाभ बिल', ['IFC-177']),
            ('contingency-fund', 'CONTINGENCY_FUND', 'CF_WITHDRAWAL', 'Contingency Fund withdrawal', 'आकस्मिकता निधि आहरण', ['IFC-050']),
            ('nil-bill', 'NIL_BILL', 'NPS_NIL', 'Nil bill (adjustment)', 'शून्य बिल (समायोजन)', ['IFC-106', 'IFC-172']),
            ('cddo', 'ASSIGNMENT', 'CDDO_ASSIGNMENT', 'Cheque-drawing DDO payment', 'चेक आहरण डीडीओ भुगतान', ['IFC-108', 'IFS-064', 'IFS-HP-003']),
            ('classified', 'CLASSIFIED', 'SECRET_SERVICE', 'Classified / secret-service payment', 'गोपनीय भुगतान', ['IFC-119'])]


def bill():
    covers = ['IFC-042', 'IFC-057', 'IFC-058', 'IFC-075', 'IFC-077', 'IFC-079', 'IFC-092', 'IFC-099', 'IFC-100', 'IFC-101',
              'IFC-102', 'IFC-103', 'IFC-104', 'IFC-105', 'IFC-109', 'IFC-110', 'IFC-111', 'IFC-114', 'IFC-118', 'IFC-121',
              'IFC-122', 'IFC-123', 'IFC-124', 'IFC-125', 'IFC-246', 'IFC-252', 'IFC-253', 'IFS-039', 'IFS-041', 'IFS-043',
              'IFS-044', 'IFS-045', 'IFS-046', 'IFS-053', 'IFS-054', 'IFS-056', 'IFS-RJ-002', 'IFS-RJ-004', 'IFS-MH-001',
              'IFS-MH-002', 'IFS-MH-003', 'IFS-MP-001', 'IFS-MP-003', 'IFS-HP-002', 'IFS-HP-005', 'IFS-KA-001',
              'IFS-KA-004', 'IFS-KA-007', 'IFS-KA-008', 'IFS-PB-003', 'IFS-PB-004', 'IFS-PB-005', 'IFS-OD-005',
              'IFS-OD-010', 'IFS-JK-002', 'IFS-AP-003', 'IFS-KL-005', 'IFS-KL-006', 'IFS-SK-001', 'IFS-SK-004',
              'IFS-UP-007', 'IFS-TN-001', 'IFS-TR-002', 'IFS-HR-003', 'IFS-CH-003', 'GA-04', 'GA-05', 'GA-06', 'GA-10', 'GA-12', 'GP-11', 'GP-34', 'GP-50']
    for f in FAMILIES:
        covers += f[5]
    pk = Pack('gov.ifms.bill', 'ifms-bill', 'Bill by catalogue type (all bill-type families)', 'सूची प्रकार अनुसार बिल (सभी बिल श्रेणियाँ)',
              'IFMS', 'One catalogue-driven bill process: the bill type (form number, attachments, certificates, allowed '
              'heads, one-major-head rule, sanction requirement, chain, rail) comes from the tenant profile '
              '(config.documentType); the head of account is validated against the classification master; funds are '
              'checked and encumbered in the ledger at the profile control dimension (hold-for-budget queue when short); '
              'the PAO / treasury chain runs; payment goes through the rail the profile selects (rail DMN, tenant '
              'override per State) with operationId and reconciliation; consumption is posted. One thin process per '
              'bill-type family sets the family defaults.',
              sorted(set(covers)) + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('available', 'Funds available at the control dimension'),
                                               ledger_conn('encumber', 'Encumber the bill (from the sanction commitment)'),
                                               ledger_conn('consume', 'Post the payment'),
                                               ledger_conn('release', 'Release the encumbrance on rejection / cancel'),
                                               ('ifms.budgetReservation', 'a', 'G-IFMS', 'IFMS budget reservation on '
                                                'behalf of the DDO (budget-availability 2.1.0, SD-637)'),
                                               ('ifms.billMirror', 'a', 'G-IFMS', 'Mirror the bill into IFMS (cde-bill 2.3.0 '
                                                'createBill, sourceModule SANGAM; SD-655/657)'),
                                               ('ifms.billSign', 'a', 'G-IFMS', 'DDO signature through document-dsc (SD-656)'),
                                               ('ifms.billSubmit', 'a', 'G-IFMS', 'Submit the mirrored bill, adopting the '
                                                'reservation (cde-bill 2.3.0)'),
                                               ('ifms.billRead', 'a', 'G-IFMS', 'IFMS bill status and payment (read-only)'),
                                               ('ifms.duplicateBill', 'a', 'G-PFMS', 'Duplicate / similar claim check'),
                                               ('registry.party', 'a', 'G-REGISTRY', 'Payee golden record (sangam-registry party registry, GA-12)'),
                                               ('pfms.payment', 'c', 'G-PFMS', 'Payment file (PFMS)'),
                                               ('rail.ekuber', 'c', 'G-RBI', 'RBI e-Kuber payment'),
                                               ('rail.agencyBank', 'c', 'G-BANK', 'Agency-bank payment'),
                                               ('rail.stateBank', 'c', 'G-BANK', 'State-owned bank (cheque / draft)'),
                                               ('rail.cheque', 'b', 'G-TREASURY', 'Treasury cheque'),
                                               ('rail.loc', 'b', 'G-TREASURY', 'Letter of credit / CCL-DCL'),
                                               ('rail.fcy', 'c', 'G-BANK', 'Foreign-currency advice')],
              depends=['sangam.core', 'gov.ifms.pao-chain'], main=['sangam-ifms-bill'])
    p = pk.proc('sangam-ifms-bill', 'Bill by catalogue type', '',
                start={'materialFields': 'billType,headOfAccount,amount,payee,payeeAccount,sanctionRef,currency,purpose'})
    s = p.root
    st = s.start('bl_start', 'Bill drafted by the DDO', form='ifms-bill/draft')
    p.forms.append(dict(key='ifms-bill/draft', name='Bill | बिल', decision=None,
                        fields=['billType*', 'headOfAccount*', 'grantNo', 'chargedVoted', 'amount*', 'payee*', 'payeeAccount*',
                                'ifsc', 'sanctionRef', 'claimPeriod', 'claimPeriodFrom', 'claimPeriodTo', 'ddoCode*',
                                'documents'], doc=None))
    # billFormKind is a value, not a default: the bill always asks the catalogue for a BILL row (coordinator Q2 on
    # APPROVE-401 step 2b, defence in depth), so a later non-bill row in documentTypes never resolves as a bill
    # SD-637: the profile paths of the budget-owner settings are values (a start variable never redirects them)
    d = s.setv('bl_defaults', 'Configuration', values='billFormKind=BILL;budgetOwnerPath=budget.owner;'
               'budgetYearPath=budget.financialYear;budgetRetryPath=budget.wait.retryInterval;'
               'budgetEscalatePath=budget.wait.escalateAfter;'
               'budgetBillOwnerPath=budget.ifms.billOwner;budgetPayEscalatePath=budget.wait.paymentEscalateAfter;'
               'signAskMax=2',
               defaults='billType=CONTINGENT;headOfAccount=2054-00-001-01-00-13;amount=0;'
               'payee=;payeeAccount=;sanctionRef=;ddoCode=DDO-1;ledgerId=BUDGET;'
               'partyId=;ifsc=;docPaymentRail=DEFAULT;'
               'dealingSeat=DH-1;paoOutcome=PASSED;caseType=BILL;routingDecisionKey=ifms-bill-authority;scrutinySeat=DDO-1;'
               'executionStep=pay;reconcileRequired=true;outputTemplate=payment-advice;appealAllowed=false;'
               'encumbranceLedger=BUDGET;releaseConnector=ledger.release;ddoForwardSeat=DDO-1')
    bind = s.conn('bl_profile', 'Bind profile version', 'config.profile', 'profile.binding', 'query', 'billType', 'prof')
    # inputs use the connector contract names ('variable>parameter' renames; sangam-config ConfigConnector javadoc).
    # The bill type is a reference into the tenant's catalogue (profile documentTypes): its catalogue id (Union
    # GOI.yaml: GPF_WITHDRAWAL, CONTINGENT, the packs' defaults; Rajasthan RJ.yaml: RJ_FVC, RJ_FVC_GENERAL). APPROVE-401
    # step 2b (profilegen billtypes.py): every row carries a jurisdiction-prefixed form number (RJ:GA 84, GOI:RPR 29),
    # the government system's bill-type code and a provenance label per field; one form can carry several bill types
    # (twelve FVC sub-types on GA 84, four Union rows on RPR 29), so a form number alone may be TYPE_AMBIGUOUS and the
    # catalogue id is the reference to send. Forms that are not bills (GA-55 report, challans, registers) are profile
    # formTemplates, never resolved here. documentType.get resolves the reference by the data (typeRef: exactly one
    # match) and returns the type row (docId = catalogue id); the check runs against that id. The head of account is the
    # classification code under the scheme its type declares (GOI.yaml classification.scheme: HOA), else the profile's
    # classification.defaultScheme (RJ.yaml: HOA_RJ). The bill-type taxonomy itself is IFMS data (JL-S-06).
    # No validation result has a passing default: a check that could not run stops the case (incident).
    typ = s.conn('bl_type', 'Bill type from the catalogue', 'config.documentType', 'documentType.get', 'query',
                 'billType>typeRef,billFormKind>formKind', 'doc')
    cls = s.conn('bl_cls', 'Validate head of account', 'config.classification', 'classification.validate', 'query',
                 'headOfAccount>code,docId>typeId', 'cls')
    # The check shares the result prefix 'doc' with bl_type. A check that says "invalid" (an unknown type among them:
    # documentType.check answers valid=false with a TYPE_UNKNOWN finding) is a FAILED result with that finding's code,
    # so it never puts COMPLETED over the failed type lookup (docStatus, docReasonCode); the case is routed by docValid.
    chk = s.conn('bl_check', 'Check bill against its type', 'config.documentType', 'documentType.check', 'query',
                 'docId>typeId,headOfAccount,amount,sanctionRef,claimPeriod', 'doc', failed_when_invalid=True)
    # SL-115: the duplicate and payee checks fail closed (each cleared before its query; no default stands in)
    de, dup = checked_query(s, 'bl_dup', 'Duplicate / similar claim', 'ifms.duplicateBill', 'check',
                            'payee,amount,claimPeriod', 'dup', ['dupDuplicate'])
    pe, payee = checked_query(s, 'bl_payee', 'Payee golden record (party registry)', 'registry.party', 'payee.resolve',
                              'partyId,payee,payeeAccount,ifsc', 'payee', ['payeeMultiple'])
    # R7UI-F7-2 (decision 400 (2)): the type and classification results are cleared before the profile is bound, so a
    # check that could not run (BINDING_UNRESOLVABLE when the tenant's profile does not bind the bill type: FAILED with no
    # result) is told apart from an answer; an invalid answer keeps its result (valid=false, failedWhenInvalid)
    vclr = s.setv('bl_checkClear', 'Clear the previous check results', values='docValid=null;clsValid=null')
    s.seq(st, d, vclr, bind, typ, cls, chk, de)
    s.seq(dup, pe)
    vg = s.xgw('bl_validGw', 'Valid?', policy='priority')  # ADR-D-25: conditions can both be true; explicit precedence
    s.flow(payee, vg)
    # SL-115: a type or classification check without a result holds the case for a person (the profile administrator
    # binds the bill type in the tenant's profile, the scrutiny seat confirms), then the checks run again from the clear
    s.flow(vg, unconfirmed_hold(p, s, 'bl_bindingHold', 'Profile binding missing: bind the bill type in the profile, '
                                'then check again | प्रोफ़ाइल बाइंडिंग नहीं मिली', '${scrutinySeat}', vclr),
           'docValid == null || clsValid == null', 'profile binding missing', priority=1)
    s.flow(vg, reject_with(p, s, 'bl_rjInvalid', 'BILL_INVALID'), '!docValid || !clsValid', 'invalid (findings cite the rule)', priority=2)
    dup_unconfirmed, dup_found = check_conditions([('dup', ['dupDuplicate'])], 'dupDuplicate')
    payee_unconfirmed, payee_multiple = check_conditions([('payee', ['payeeMultiple'])], 'payeeMultiple')
    s.flow(vg, reject_with(p, s, 'bl_rjDupCheck', 'DUPLICATE_CHECK_NOT_CONFIRMED'), dup_unconfirmed,
           'duplicate check not confirmed', priority=3)
    s.flow(vg, reject_with(p, s, 'bl_rjDup', 'DUPLICATE_CLAIM'), dup_found, 'duplicate', priority=4)
    s.flow(vg, reject_with(p, s, 'bl_rjPayeeCheck', 'PAYEE_CHECK_NOT_CONFIRMED'), payee_unconfirmed,
           'payee check not confirmed', priority=5)
    # SL-113: the funds check fails closed: no default stands in for it (availability_query clears the result first)
    fe, fa = availability_query(s, 'bl_funds', 'Funds at the control dimension', 'ledger.available', 'available',
                                'ledgerId,headOfAccount,ddoCode')
    # Owner decision (option A, R8 payee-review SoD): the dealing hand confirms the payee of an account held by several
    # parties. At PAO-1 the PAO pass (pc_pao, SoD against every earlier actor) was always refused with 422
    # SOD_VIOLATION, so a reviewed bill could never be paid; AAO-1 fails the same way at pc_aao. The checker (DH-1)
    # stays apart from the approver (PAO-1) (K5, IX.5 rule 5). The bill defaults carry dealingSeat (the PAO chain's).
    pr = s.user('bl_payeeReview', 'Confirm payee: account held by several parties | आदाता की पुष्टि', '${dealingSeat}',
                form='ifms-bill/payee-review', decision=('payeeDecision', ['approve', 'reject']),
                fields=['payee', 'payeeAccount', 'remarks*'], sod=True)
    s.flow(vg, pr, payee_multiple, 'several beneficiaries on the account', priority=6)
    pg = s.xgw('bl_payeeGw')
    s.flow(pr, pg)
    # SD-637 (owner "A + DDO forward"; SD-632..636): who owns the budget is profile data (budget.owner). IFMS: the DDO
    # approver forwards the bill to the treasury and IFMS reserves the budget on behalf of that seat (identity-authz
    # on-behalf-of, IFMS budget-availability 2.1.0); the Sangam ledger is not used. Unset or any other value: today's
    # Sangam ledger path. A profile read that did not answer holds the case for a person (SL-115), never a default.
    bo_e, bo = checked_query(s, 'bl_bown', 'Budget owner (profile)', 'config.profile', 'profile.value',
                             'budgetOwnerPath>path', 'bown', ['bownValue'])
    bog = s.xgw('bl_bownGw', 'Budget owned by IFMS?')
    s.flow(bo, bog)
    s.flow(bog, unconfirmed_hold(p, s, 'bl_bownHold', 'Budget owner not confirmed: set budget.owner in the profile, '
                                 'then check again | बजट स्वामी की पुष्टि नहीं', '${scrutinySeat}', bo_e),
           "bownStatus != 'COMPLETED' || bownValue == null", 'owner not confirmed')
    fwd = s.user('bl_ddoForward', 'Approve and forward the bill to the treasury | बिल स्वीकृत कर कोषालय को भेजें',
                 '${ddoForwardSeat}', form='ifms-bill/ddo-forward', decision=('ddoForwardDecision', ['forward', 'return']),
                 fields=['billType', 'headOfAccount', 'amount', 'payee', 'remarks*'], sod=True)
    s.flow(bog, fwd, "bownStatus == 'COMPLETED' && bownValue == 'IFMS'", 'IFMS owns the budget')
    s.flow(bog, fe, None, 'Sangam ledger', default=True)
    s.flow(pg, bo_e, "payeeDecision == 'approve'", 'confirmed')
    s.flow(pg, reject_with(p, s, 'bl_rjPayee', 'PAYEE_NOT_CONFIRMED'), None, 'rejected', default=True)
    s.flow(vg, bo_e, None, 'valid', default=True)
    fwg = s.xgw('bl_ddoForwardGw', 'Forwarded?')
    s.flow(fwd, fwg)
    s.flow(fwg, 'bl_revise', None, 'returned to the maker', default=True)
    # the seat and person that forwarded are kept for the reservation (the retry loop runs later tasks); no Sangam
    # encumbrance exists in this mode, so a cancellation releases nothing in the Sangam ledger
    obo = s.setv('bl_ifmsActor', 'On behalf of the forwarding DDO',
                 values='ifmsOboUser=@lastActorPerson;ifmsOboSeat=@lastActorSeat;encumbranceLedger=;releaseConnector=;'
                 'ifmsBillId=null')
    s.flow(fwg, obo, "ddoForwardDecision == 'forward'", 'forwarded')
    reads = [('bfy', 'budgetYearPath', 'Financial year (profile)'), ('bretry', 'budgetRetryPath', 'Retry interval (profile)'),
             ('besc', 'budgetEscalatePath', 'Escalate after (profile)'),
             ('bbill', 'budgetBillOwnerPath', 'Who passes the bill: IFMS treasury (profile; SD-655)'),
             ('bpesc', 'budgetPayEscalatePath', 'Escalate a payment wait after (profile)')]
    # EV-M-1413 (owner option A, SL-115): bbill and bpesc may be unset in the profile (profile.value then answers ""),
    # but a read without a value is not confirmed: it holds like the other settings. bbillValue chooses who passes the
    # bill (the money route) and bpescValue the payment wait, so neither proceeds on a missing answer.
    entries = []
    for pre, path, label in reads:
        entries.append(checked_query(s, 'bl_' + pre, label, 'config.profile', 'profile.value', path + '>path', pre,
                                     [pre + 'Value']))
    s.flow(obo, entries[0][0])
    for prev, nxt in zip(entries, entries[1:]):
        s.flow(prev[1], nxt[0])
    cfg = s.xgw('bl_bcfgGw', 'Budget settings read?')
    s.flow(entries[-1][1], cfg)
    s.flow(cfg, unconfirmed_hold(p, s, 'bl_bcfgHold', 'Budget settings not confirmed: check the profile, then check '
                                 'again | बजट सेटिंग की पुष्टि नहीं', '${scrutinySeat}', entries[0][0]),
           ' || '.join(f"{pre}Status != 'COMPLETED' || {pre}Value == null" for pre, _, _ in reads) +
           " || bfyValue == ''", 'settings not confirmed')
    # the 24-hour (profile budget.wait.escalateAfter) deadline of the wait, from the tenant calendar
    wplan = s.svc('bl_ifmsWaitPlan', 'Budget wait deadline', C['SLA'],
                  {'op': 'DEADLINE', 'clock': 'ifmsWait', 'spec': '${bescValue}', 'defaultSpec': 'PT24H'})
    s.flow(cfg, wplan, None, 'settings read', default=True)
    # the reservation fails closed: only a COMPLETED answer naming a reservation id counts. The connector's own
    # idempotency key (tenant, bill, operation, bill version) is the same on every retry, so a lost answer is found by
    # its key and never reserved twice (IfmsBudget: lookup before post, OutcomeUnknown never Success)
    re_, res = checked_query(s, 'bl_ifmsRes', 'Reserve the budget in IFMS (on behalf of the DDO)',
                             'ifms.budgetReservation', 'reserve',
                             'bfyValue>fy,headOfAccount,ddoCode,amount,caseVersion>sourceVersion,'
                             'ifmsOboUser>onBehalfOfUserId,ifmsOboSeat>seatId,ifmsBillId', 'ifmsRes',
                             ['ifmsResOutcome', 'ifmsResReservationId'], mode='submit', step='ifmsReserve')
    # SD-655/657: where the profile says the IFMS treasury passes the bill (budget.ifms.billOwner=IFMS), the bill is
    # mirrored into IFMS first and the reservation is made for that IFMS bill (adopted at submit); otherwise as before
    bog2 = s.xgw('bl_billOwnerGw', 'Bill passed in IFMS?')
    s.flow(wplan, bog2)
    s.flow(bog2, re_, None, 'Sangam PAO chain', default=True)
    rg_ = s.xgw('bl_ifmsResGw', 'Reserved in IFMS?')
    s.flow(res, rg_)
    rnext = s.xgw('bl_ifmsResNextGw', 'Bill passed in IFMS?')
    s.flow(rg_, rnext, "ifmsResStatus == 'COMPLETED' && ifmsResOutcome == 'RESERVED' && "
                       "ifmsResReservationId != null", 'reserved')
    s.flow(rnext, 'bl_rail', None, 'Sangam PAO chain', default=True)
    wait = s.egw('bl_ifmsWait', 'Wait for allotment or retry')
    # EV-M-1413 (owner option A, SL-115): a reservation IFMS did not confirm is asked again on the retry timer
    # (budget.wait.retryInterval) until the escalation deadline (budget.wait.escalateAfter), then the DDO task holds it
    s.flow(rg_, wait, "ifmsResStatus != 'COMPLETED' || ifmsResOutcome == null || ifmsResReservationId == null",
           'reservation not confirmed: ask again')
    s.flow(rg_, wait, None, 'not reserved: wait', default=True)
    allot = s.catch_msg('bl_ifmsAllotted', 'Allotment received', 'sangam.ifms.fundsAllotted')
    retry = s.catch_timer('bl_ifmsRetry', 'Retry (profile budget.wait.retryInterval)',
                          duration="${empty bretryValue ? 'PT15M' : bretryValue}")
    esc = s.catch_timer('bl_ifmsEscalate', 'Not reserved within the escalation period', date='${ifmsWaitDueAt}')
    for ev in (allot, retry, esc):
        s.flow(wait, ev)
    s.flow(allot, re_)
    s.flow(retry, re_)
    alert = s.notify('bl_ifmsAlert', 'Budget not reserved in IFMS: tell the DDO', 'ifms-budget-pending', 'inapp',
                     'ddoForwardSeat')
    pend = s.user('bl_ifmsPending', 'Budget not reserved in IFMS: try again or withdraw | '
                  'IFMS में बजट आरक्षित नहीं: पुनः प्रयास करें या वापस लें', '${ddoForwardSeat}',
                  form='ifms-bill/ifms-budget-pending', decision=('ifmsPendingDecision', ['retry', 'withdraw']),
                  fields=['ifmsResReasonCode', 'remarks*'])
    s.seq(esc, alert, pend)
    pgw_ = s.xgw('bl_ifmsPendingGw')
    s.flow(pend, pgw_)
    s.flow(pgw_, wplan, "ifmsPendingDecision == 'retry'", 'try again (new deadline)')
    s.flow(pgw_, withdraw(p, s, 'bl_ifmsWd'), None, 'withdraw', default=True)

    # ---- SD-655 / SD-657: the IFMS treasury passes the bill (profile budget.ifms.billOwner=IFMS) -----------------
    # Sangam mirrors the bill (createBill, key from the case and its version), reserves for that IFMS bill, the DDO
    # signs (document-dsc), the bill is submitted adopting the reservation, and the IFMS treasury tokens, checks,
    # passes (DSC) and pays it (payment-svc, FT-09/FT-10). Sangam never runs the PAO pass / release for it. The case
    # waits for sangam.ifms.paymentConfirmed (sangam-payment-confirmation 1.0.0); the message only wakes it: the case
    # re-reads the bill and the payment and acts on the read (a timer re-reads too, SD-634), then books budget.actual
    # with the IFMS evidence and voucher (budget checks the evidence itself). Every step fails closed.
    ifms_in = 'bfyValue>fy,headOfAccount,ddoCode,amount,caseVersion>sourceVersion,ifmsOboUser>onBehalfOfUserId,ifmsOboSeat>seatId'
    me, mc = checked_query(s, 'bl_ifmsMir', 'Mirror the bill into IFMS', 'ifms.billMirror', 'mirror',
                           ifms_in + ',billType>billTypeCode,payee>payeeId,claimPeriodFrom>periodFrom,'
                           'claimPeriodTo>periodTo', 'ifmsMir', ['ifmsMirOutcome', 'ifmsMirIfmsBillId'],
                           mode='submit', step='ifmsMirror')
    s.flow(bog2, me, "bbillValue == 'IFMS'", 'IFMS treasury passes')
    mg = s.xgw('bl_ifmsMirGw', 'Mirrored in IFMS?')
    s.flow(mc, mg)
    mset = s.setv('bl_ifmsBillRef', 'The IFMS bill of this case version', values='ifmsBillId=@ifmsMirIfmsBillId')
    s.flow(mg, mset, "ifmsMirStatus == 'COMPLETED' && ifmsMirOutcome == 'MIRRORED' && ifmsMirIfmsBillId != null",
           'mirrored')
    mhold = unconfirmed_hold(p, s, 'bl_ifmsMirHold', 'Bill not mirrored in IFMS: check the bill data, then try again | '
                             'IFMS में बिल दर्ज नहीं', '${scrutinySeat}', me)
    # EV-M-1413 (owner option A, SL-115): a mirror IFMS did not confirm (no answer, or one without the outcome or the
    # IFMS bill id) is asked again as the reservation is (bl_ifmsWait): the retry timer, bounded by the budget wait
    # deadline (bl_ifmsWaitPlan); still not confirmed then, it holds for a person. A refusal (FAILED) holds at once.
    # The mirror key is the case and its version, so asking again never creates a second IFMS bill.
    mwait = s.egw('bl_ifmsMirWait', 'Ask IFMS again or hold')
    s.flow(mg, mwait, "ifmsMirStatus != 'FAILED' && (ifmsMirStatus != 'COMPLETED' || ifmsMirOutcome == null || "
                      "ifmsMirIfmsBillId == null)", 'mirror not confirmed: ask again')
    magain = s.catch_timer('bl_ifmsMirAgain', 'Ask again (profile budget.wait.retryInterval)',
                           duration="${empty bretryValue ? 'PT15M' : bretryValue}")
    mesc = s.catch_timer('bl_ifmsMirEscalate', 'Not confirmed within the budget wait period', date='${ifmsWaitDueAt}')
    s.flow(mwait, magain)
    s.flow(mwait, mesc)
    s.flow(magain, me)
    s.flow(mesc, mhold)
    s.flow(mg, mhold, None, 'not mirrored', default=True)
    s.flow(mset, re_)
    sign = s.user('bl_ifmsSign', 'Sign the bill for the treasury | कोषालय हेतु बिल पर हस्ताक्षर करें', '${ddoForwardSeat}',
                  form='ifms-bill/ifms-sign', decision=('ifmsSignDecision', ['sign', 'withdraw']),
                  fields=['billType', 'headOfAccount', 'amount', 'payee', 'signCode*'])
    # EV-M-1413: the re-asks of an unconfirmed signature are counted from here (and again after a hold)
    sreset = s.setv('bl_ifmsSignAskReset', 'Start counting the signature re-asks', values='signAskCount=0')
    s.flow(rnext, sreset, "bbillValue == 'IFMS'", 'IFMS treasury passes')
    s.flow(sreset, sign)
    sgw = s.xgw('bl_ifmsSignGw')
    s.flow(sign, sgw)
    se, sc = checked_query(s, 'bl_ifmsSig', 'DDO signature (document-dsc)', 'ifms.billSign', 'sign',
                           'ifmsBillId,amount,caseVersion>sourceVersion,ifmsOboUser>onBehalfOfUserId,signCode', 'ifmsSig',
                           ['ifmsSigOutcome', 'ifmsSigSignatureEnvelopeDocId'], mode='submit', step='ifmsSign')
    s.flow(sgw, se, "ifmsSignDecision == 'sign'", 'sign')
    s.flow(sgw, withdraw(p, s, 'bl_ifmsSignWd'), None, 'withdraw', default=True)
    # the code is never kept on the case after the call, signed or not
    sclr = s.setv('bl_ifmsSignForget', 'Forget the signing code', values='signCode=null')
    s.flow(sc, sclr)
    sg2 = s.xgw('bl_ifmsSigGw', 'Signed?')
    s.flow(sclr, sg2)
    ue, uc = checked_query(s, 'bl_ifmsSub', 'Submit the bill in IFMS (adopting the reservation)', 'ifms.billSubmit',
                           'submit', ifms_in + ',ifmsBillId,ifmsSigSignatureEnvelopeDocId>signatureEnvelopeDocId,'
                           'ifmsResReservationId>reservationId', 'ifmsSub', ['ifmsSubOutcome'],
                           mode='submit', step='ifmsSubmit')
    s.flow(sg2, ue, "ifmsSigStatus == 'COMPLETED' && ifmsSigOutcome == 'SIGNED' && "
                    "ifmsSigSignatureEnvelopeDocId != null", 'signed')
    # EV-M-1413 (owner option A, SL-115): a signature IFMS did not confirm (no answer, or one without the outcome or
    # the envelope) is asked again. The signing code is never kept on the case, so asking again is the DDO signing
    # again (the existing sign-again step), counted as the tender counts its retenders (signAskMax, a value); still
    # not confirmed after that, it holds for a person and nothing is submitted. A refusal (FAILED) signs again.
    sask = s.expr('bl_ifmsSignAsk', 'Count the signature re-ask',
                  "${execution.setVariable('signAskCount', signAskCount + 1)}")
    s.flow(sg2, sask, "ifmsSigStatus != 'FAILED' && (ifmsSigStatus != 'COMPLETED' || ifmsSigOutcome == null || "
                      "ifmsSigSignatureEnvelopeDocId == null)", 'signature not confirmed: ask again')
    sag = s.xgw('bl_ifmsSignAskGw', 'Ask the DDO to sign again?')
    s.flow(sask, sag)
    s.flow(sag, sign, 'signAskCount <= signAskMax', 'sign again')
    s.flow(sag, unconfirmed_hold(p, s, 'bl_ifmsSigHold', 'Signature not confirmed in IFMS: check, then sign again | '
                                 'IFMS में हस्ताक्षर की पुष्टि नहीं', '${scrutinySeat}', sreset), None,
           'still not confirmed: hold', default=True)
    s.flow(sg2, sign, None, 'not signed: sign again', default=True)
    ug = s.xgw('bl_ifmsSubGw', 'Submitted?')
    s.flow(uc, ug)
    uhold = unconfirmed_hold(p, s, 'bl_ifmsSubHold', 'Bill not submitted in IFMS: check, then try again | '
                             'IFMS में बिल प्रस्तुत नहीं', '${scrutinySeat}', ue)
    # EV-M-1413 (owner option A, SL-115): a submission IFMS did not confirm never advances; it holds for a person
    s.flow(ug, uhold, "ifmsSubStatus != 'COMPLETED' || ifmsSubOutcome == null", 'submission not confirmed: hold')
    s.flow(ug, uhold, None, 'not submitted', default=True)
    pplan = s.svc('bl_ifmsPayPlan', 'Payment wait deadline', C['SLA'],
                  {'op': 'DEADLINE', 'clock': 'ifmsPayWait', 'spec': '${bpescValue}', 'defaultSpec': 'P3D'})
    s.flow(ug, pplan, "ifmsSubStatus == 'COMPLETED' && ifmsSubOutcome == 'SUBMITTED'", 'submitted')
    pwait = s.egw('bl_ifmsPayWait', 'Wait for the IFMS treasury and payment')
    s.flow(pplan, pwait)
    pmsg = s.catch_msg('bl_ifmsPayConfirmed', 'Payment confirmation from IFMS', 'sangam.ifms.paymentConfirmed')
    pre_ = s.catch_timer('bl_ifmsPayReread', 'Read again (profile budget.wait.retryInterval)',
                         duration="${empty bretryValue ? 'PT15M' : bretryValue}")
    pesc = s.catch_timer('bl_ifmsPayEscalate', 'Not paid within the period', date='${ifmsPayWaitDueAt}')
    for ev in (pmsg, pre_, pesc):
        s.flow(pwait, ev)
    be, bc = checked_query(s, 'bl_ifmsBst', 'IFMS bill status', 'ifms.billRead', 'billStatus', 'ifmsBillId', 'ifmsBst',
                           ['ifmsBstBillState'])
    pe2, pc2 = checked_query(s, 'bl_ifmsPayRd', 'IFMS payment', 'ifms.billRead', 'payment', 'ifmsBillId', 'ifmsPay',
                             ['ifmsPayPaymentState', 'ifmsPayEvidenceId'])
    s.flow(pmsg, be)
    s.flow(pre_, be)
    s.seq(bc, pe2)
    rg2 = s.xgw('bl_ifmsReadGw', 'Passed, paid, returned or rejected in IFMS?', policy='priority')
    s.flow(pc2, rg2)
    # an IFMS objection returns the case to the maker (IFMS releases its reservation); a resubmission is a new case
    # version, mirrored as a new IFMS bill. A rejection, cancellation or recall in IFMS ends the case.
    s.flow(rg2, pwait, "ifmsBstStatus != 'COMPLETED' || ifmsBstBillState == null", 'status not read: wait', priority=1)
    s.flow(rg2, 'bl_revise', "ifmsBstBillState == 'OBJECTED'", 'returned in IFMS', priority=2)
    s.flow(rg2, reject_with(p, s, 'bl_rjIfms', 'IFMS_REJECTED'),
           "ifmsBstBillState == 'REJECTED' || ifmsBstBillState == 'CANCELLED' || ifmsBstBillState == 'RECALLED'",
           'rejected in IFMS', priority=3)
    # paid: only a credit read back from IFMS with its evidence, the same evidence the message named, and the voucher
    # of that evidence (from the message) books the actual
    ae, ac = checked_query(s, 'bl_ifmsBook', 'Book the actual in IFMS (payment evidence and voucher)',
                           'ifms.budgetReservation', 'actual',
                           'ifmsResReservationId>reservationId,amount,ddoCode,bfyValue>fy,headOfAccount,'
                           'caseVersion>sourceVersion,ifmsOboUser>onBehalfOfUserId,ifmsOboSeat>seatId,'
                           'ddoCode>seatScopeOrgId,ifmsPayEvidenceId>evidenceId,ifmsVoucherId>voucherId,ifmsBillId',
                           'ifmsBook', ['ifmsBookOutcome'], mode='submit', step='ifmsActual')
    # EV-M-1413 (owner option A, SL-115): a payment read IFMS did not confirm (no answer, no payment state, or a credit
    # without its evidence) never books; it holds at the DDO's payment follow-up, which checks again afterwards.
    # paymentState NONE (nothing paid yet, no evidence) is an answer and keeps waiting.
    s.flow(rg2, 'bl_ifmsPayPending', "ifmsPayStatus != 'COMPLETED' || ifmsPayPaymentState == null || "
           "(ifmsPayPaymentState == 'CREDIT_DEEMED' && (ifmsPayEvidenceId == null || ifmsPayEvidenceId == ''))",
           'payment not confirmed: hold', priority=4)
    s.flow(rg2, ae, "ifmsPayStatus == 'COMPLETED' && ifmsPayPaymentState == 'CREDIT_DEEMED' && "
                    "ifmsPayEvidenceId != null && ifmsPayEvidenceId != '' && ifmsVoucherId != null && "
                    "ifmsEvidenceId == ifmsPayEvidenceId", 'paid with evidence and voucher', priority=5)
    s.flow(rg2, pwait, None, 'not yet: wait', default=True)
    palert = s.notify('bl_ifmsPayAlert', 'Bill not paid in IFMS within the period: tell the DDO', 'ifms-payment-pending',
                      'inapp', 'ddoForwardSeat')
    ppend = s.user('bl_ifmsPayPending', 'Bill not paid in IFMS: follow up with the treasury, then check again | '
                   'IFMS में भुगतान लंबित', '${ddoForwardSeat}', form='ifms-bill/ifms-payment-pending',
                   decision=None, fields=['ifmsBstBillState', 'ifmsPayPaymentState', 'remarks*'])
    s.seq(pesc, palert, ppend)
    s.flow(ppend, pplan)
    bg = s.xgw('bl_ifmsBookGw', 'Actual booked?')
    s.flow(ac, bg)
    s.flow(bg, 'bl_close', "ifmsBookStatus == 'COMPLETED' && ifmsBookOutcome != null", 'booked')
    bhold = unconfirmed_hold(p, s, 'bl_ifmsBookHold', 'Actual not booked in IFMS: check, then try again | '
                             'IFMS में वास्तविक व्यय दर्ज नहीं', '${scrutinySeat}', ae)
    # EV-M-1413 (owner option A, SL-115): a booking IFMS did not confirm never closes the case; it holds for a person
    s.flow(bg, bhold, "ifmsBookStatus != 'COMPLETED' || ifmsBookOutcome == null", 'booking not confirmed: hold')
    s.flow(bg, bhold, None, 'not booked', default=True)

    def owner_route(op, sangam_step, next_step):
        """SD-655/SD-659 step 5: pass (and so a treasury return) happens in IFMS, so Sangam never calls IFMS pass or
        release (the SD-637 lifecycle switch budget.ifms.lifecycle and its calls are removed). Budget owner IFMS: IFMS
        keeps and settles its reservation; the IFMS-owned bill route (budget.ifms.billOwner=IFMS) never reaches here."""
        g = s.xgw('bl_' + op + 'OwnerGw', 'Budget owner?')
        s.flow(g, next_step, "bownValue == 'IFMS'", 'IFMS keeps the reservation (SD-655)')
        s.flow(g, sangam_step, None, 'Sangam ledger', default=True)
        return g

    fg = s.xgw('bl_fundsGw', 'Funds available?')
    s.flow(fa, fg)
    hold = s.catch_msg('bl_hold', 'Held for budget (released on allotment)', 'sangam.ifms.fundsAllotted')
    unconfirmed, short = availability_conditions()
    s.flow(fg, reject_with(p, s, 'bl_rjFunds', 'FUNDS_NOT_CONFIRMED'), unconfirmed, 'availability not confirmed')
    s.flow(fg, hold, short, 'pending for budget')
    s.flow(hold, fe)
    enc = s.conn('bl_encumber', 'Encumber', 'ledger.encumber', 'encumber', 'submit', 'ledgerId,headOfAccount,ddoCode,amount',
                 'enc', step='encumber')
    s.flow(fg, enc, None, 'available', default=True)
    rail = s.rule('bl_rail', 'Payment rail (profile / tenant DMN)', 'ifms-rail-connector')
    chain = s.call('bl_chain', 'PAO / treasury chain', 'sangam-ifms-pao-chain')
    s.seq(enc, rail, chain)
    rel = s.conn('bl_release', 'Release encumbrance', 'ledger.release', 'release', 'submit',
                 'ledgerId,headOfAccount,ddoCode,amount', 'rel', step='release')
    rev = s.user('bl_revise', 'Reply to objection / correct | आपत्ति का उत्तर / सुधार', '${initiatorSeat}',
                 form='ifms-bill/revise', decision=('reviseDecision', ['resubmit', 'withdraw']),
                 fields=['objectionMemo', 'remarks*', 'documents'])
    ex = core(s, 'bl_pay', 'Payment through the rail (core execution)', 'execution')
    passg = owner_route('pass', 'bl_payeeVerify', 'bl_payeeVerify')
    # a Sangam-chain return releases the Sangam encumbrance only; with budget owner IFMS the reservation stays IFMS's
    relg = owner_route('release', rel, rev)
    outcome(s, 'bl_chainGw', 'paoOutcome', {'PASSED': passg}, relg)
    s.flow(chain, 'bl_chainGw')
    s.flow(rel, rev)
    rg = s.xgw('bl_revGw')
    s.flow(rev, rg)
    ver = s.svc('bl_version', 'New bill version (same case, GP-50)', C['CASE'], {'op': 'RESUBMIT'})
    s.flow(rg, ver, "reviseDecision == 'resubmit'", 'resubmit')
    s.flow(ver, typ)
    s.flow(rg, withdraw(p, s, 'bl_wd'), None, 'withdraw', default=True)
    con = s.conn('bl_consume', 'Post payment (consume)', 'ledger.consume', 'consume', 'submit',
                 'ledgerId,headOfAccount,ddoCode,amount,operationId', 'con', step='consume')
    cl = core(s, 'bl_close', 'Payment advice and voucher (core closure)', 'closure')
    # SANGAM-PAYEE-VERIFIED v2 (JOINT-LEDGER-SANGAM-IFMS; E-31 §6, SD-107): bank details are never typed by the DDO.
    # Right before the payment the verified payee version in force on the payment date is resolved through the
    # VerifiedPayeeLookup port (IFMS adapter on mdm.payee), keyed on employeeId (GPF, advances) else the party id;
    # its payeeVersionId is recorded on the case and the rail payload is built from it. Not verified: a person.
    pv = s.svc('bl_payeeVerify', 'Verified payee version on the payment date', C['PAYEE'],
               {'currency': s.currency()})
    pvg = s.xgw('bl_payeeVerifiedGw', 'Payee verified?')
    s.seq(pv, pvg)
    s.flow(pvg, ex, 'payeeVerified', 'verified')
    ph = s.user('bl_payeeHold', 'Payee not verified: complete the payee record, then check again | '
                'आदाता सत्यापित नहीं', '${initiatorSeat}', form='ifms-bill/payee-hold',
                decision=('payeeHoldDecision', ['checkAgain', 'cancel']),
                fields=['payeeNotVerifiedReason', 'remarks*'])
    s.flow(pvg, ph, None, 'not verified', default=True)
    phg = s.xgw('bl_payeeHoldGw')
    s.flow(ph, phg)
    s.flow(phg, pv, "payeeHoldDecision == 'checkAgain'", 'check again')
    # SANGAM-PAYMENT-LOOP (E-31 §6): a payment refused or returned (or an unknown outcome the reconciliation confirmed
    # as failed) is never reissued automatically. It goes to a person, who reissues after correction (a new operation,
    # attempt n+1, with the payee resolved again) or cancels (the encumbrance is released). While the outcome is
    # unknown the case waits in core execution for the evidence: no task, no retry, and a cancellation is refused.
    fail = s.notify('bl_payFailed', 'Payment refused or returned: correct and reissue, or cancel', 'ifms-payment-failed',
                    'inapp', 'initiatorSeat')
    # actual needs IFMS-confirmed payment evidence (open with the owner): with the switch on and no evidence the call
    # refuses and the case is held (fail closed)
    # SD-644: IFMS records budget.actual itself on its own payment confirmation, so Sangam never books it (no double
    # actual); waiting for that confirmation is held until IFMS delivers it to Sangam (no contract does yet)
    actg = s.xgw('bl_actualOwnerGw', 'Budget owner?')
    s.flow(actg, cl, "bownValue == 'IFMS'", 'IFMS books the actual on its payment confirmation')
    s.flow(actg, con, None, 'Sangam ledger', default=True)
    outcome(s, 'bl_exGw', 'executionOutcome', {'DONE': actg}, fail)
    s.flow(ex, 'bl_exGw')
    corr = s.user('bl_payCorrect', 'Payment refused or returned: correct and reissue, or cancel | '
                  'भुगतान अस्वीकृत / वापस: सुधार कर पुनः जारी करें या रद्द करें', '${initiatorSeat}',
                  form='ifms-bill/pay-correct', decision=('payCorrectDecision', ['reissue', 'cancel']),
                  fields=['opReasonCode', 'payeeVersionId', 'remarks*'])
    s.seq(fail, corr)
    cg = s.xgw('bl_payCorrectGw')
    s.flow(corr, cg)
    s.flow(cg, pv, "payCorrectDecision == 'reissue'", 'reissue after correction')
    cancel = withdraw(p, s, 'bl_payCancel')
    s.flow(cg, cancel, None, 'cancel', default=True)
    s.flow(phg, cancel, None, 'cancel', default=True)
    s.seq(con, cl, end_ok(p, s, 'bl_end'))
    s.side_exits('bl')
    pk.dmn('ifms-rail-connector', 'Payment rail to connector', 'FIRST',
           [('Payment rail (catalogue / profile)', 'docPaymentRail', 'string')],
           [('executionConnector', 'Execution connector', 'string')],
           [([q('CENTRAL_BANK_SETTLEMENT')], [q('rail.ekuber')], 'RBI e-Kuber'),
            ([q('AGENCY_BANK')], [q('rail.agencyBank')], 'agency bank CMP'),
            ([q('STATE_OWNED_BANK')], [q('rail.stateBank')], 'state-owned bank (Sikkim)'),
            ([q('TREASURY_CHEQUE')], [q('rail.cheque')], 'treasury cheque'),
            ([q('LETTER_OF_CREDIT')], [q('rail.loc')], 'LoC / CCL-DCL'),
            ([q('FOREIGN_CURRENCY_ADVICE')], [q('rail.fcy')], 'missions'),
            (['-'], [q('pfms.payment')], 'DEFAULT: PFMS (Union); States override this table per tenant')],
           doc='IFS-053 rail per state / unit / bill type. State defaults are tenant overrides of this table.')
    pk.override('SK', 'ifms-rail-connector', 'Payment rail to connector (Sikkim)', 'FIRST',
                [('Payment rail', 'docPaymentRail', 'string')], [('executionConnector', 'Execution connector', 'string')],
                [(['-'], [q('rail.stateBank')], 'State Bank of Sikkim, cheques (IFS-SK-001)')])
    pk.override('HP', 'ifms-rail-connector', 'Payment rail to connector (Himachal Pradesh)', 'FIRST',
                [('Payment rail', 'docPaymentRail', 'string')], [('executionConnector', 'Execution connector', 'string')],
                [([q('LETTER_OF_CREDIT')], [q('rail.loc')], 'cheque-drawing divisions'),
                 ([q('TREASURY_CHEQUE')], [q('rail.cheque')], 'cheque-drawing DDOs (IFS-HP-003)'),
                 (['-'], [q('rail.ekuber')], 'RBI e-payments (IFMS-RESEARCH-DELTA: all states except Sikkim)')])
    authority(pk, 'ifms-bill-authority', [('<= 1000000', 'DDO', 'DDO passes bills within the sanction'),
                                          ('-', 'HOO', 'Head of Office above 10 lakh [U: department order]')],
              'Bill authority. Delegation comes from the department order; replace by tenant override.')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'bl')
    pk.accept('BL-1', 'A bill mixing two major heads is refused with the rule cited', ['IFC-042'],
              'GOI profile, bill type CONTINGENT', 'lines carry 2054 and 2052', 'BILL_INVALID with RPR SI 2.2(5)(g)',
              {'sim_config_documentType': 'valid=false'})
    for slug, fam, default_type, en, hi, ids in FAMILIES:
        fp = pk.proc('sangam-ifms-bill-' + slug, en, '', start={'materialFields': 'billType,headOfAccount,amount,payee,payeeAccount,sanctionRef,currency,purpose'})
        fs = fp.root
        a = fs.start('bf_' + slug.replace('-', '') + '_start', en + ' started', form='ifms-bill/' + slug)
        fp.forms.append(dict(key='ifms-bill/' + slug, name=en + ' | ' + hi, decision=None,
                             fields=['billType*', 'headOfAccount*', 'amount*', 'payee*', 'payeeAccount', 'sanctionRef',
                                     'ddoCode*', 'documents'], doc=None))
        b = fs.setv('bf_' + slug.replace('-', '') + '_family', 'Family defaults',
                    values='billFamily=' + fam, defaults='billType=' + default_type)
        c = fs.call('bf_' + slug.replace('-', '') + '_bill', 'Bill (catalogue-driven)', 'sangam-ifms-bill')
        fs.seq(a, b, c, fs.end('bf_' + slug.replace('-', '') + '_end', 'Done'))


# ================================================================================================ budget allocation chain
def allocation():
    pk = Pack('gov.ifms.budget-allocation', 'ifms-budget-allocation', 'Budget allocation, release, authorisation, sub-allotment',
              'बजट आवंटन, विमुक्ति, प्राधिकार, उप-आवंटन', 'IFMS',
              'Distribution of the grant down the N-stage chain the profile defines (appropriation -> allocation -> '
              'release / BRO -> authorisation (AIE, BEAMS slip, e-Vitran) -> DDO sub-allotment), each stage a ledger '
              'DISTRIBUTE guarded under row locks; held bills are released when the allotment arrives; ceilings and '
              'freeze orders are ledger policies.',
              ['IFC-046', 'IFC-047', 'IFC-056', 'IFC-057', 'IFC-071', 'IFC-072', 'IFS-040', 'IFS-041', 'IFS-042',
               'IFS-032', 'IFS-KA-002', 'IFS-JK-001', 'IFS-MN-002', 'IFS-NL-001', 'IFS-TG-006', 'IFS-CT-001', 'IFS-TN-005',
               'GA-03', 'GP-01', 'GP-11'] + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('distribute', 'Pass the limit to the next stage'),
                                               ledger_conn('releaseHolds', 'Release bills held for budget')])
    # SL-57, IFMS R-99 v0.2 s6.1 case type A (DDO-wise allocation in the Pay and Accounts Office): the Dealing Hand
    # enters it and the Pay and Accounts Officer checks and approves it (CAM 2024 para 2.2.4; PFMS Toolkit Vol I,
    # Nov 2016, pp. 23, 33-36); the limit moves into AUTHORISATION ("DDO-wise allocation by the PAO", GOI profile) for
    # the DDO. The initiator is the Ministry side; FA-1 is the interim initiator seat, INFERRED (R-99 s6.1, OQ-219).
    p = pk.proc('sangam-ifms-budget-allocation', 'Budget distribution order',
                'DDO-wise allocation: entered by the Dealing Hand (DH-1), checked and approved by the Pay and Accounts '
                'Officer (PAO-1) (CAM 2024 para 2.2.4; PFMS Toolkit Vol I pp. 23, 33-36); the limit moves into '
                'AUTHORISATION for the DDO. Initiator: the Ministry-side seat; interim initiator seat FA-1, INFERRED.',
                start={'materialFields': 'stage,headOfAccount,holder,amount'})
    s = p.root
    st = s.start('ba_start', 'Distribution proposed', form='ifms-budget-allocation/proposal')
    # SG-37: the INFERRED initiator seat's consumer citation (IFMS R-99 v0.2 s6.1, OQ-219) stays in the comment above
    p.forms.append(dict(key='ifms-budget-allocation/proposal', name='Distribution of budget | बजट वितरण', decision=None,
                        fields=['fiscalYear*', 'stage*', 'headOfAccount*', 'holder*', 'amount*', 'remarks'],
                        doc='From the Ministry\'s distribution order (letter No. and date). Initiator seat FA-1 is '
                            'INFERRED.'))
    d = s.setv('ba_defaults', 'Configuration', defaults='ledgerId=BUDGET;stage=AUTHORISATION;amount=0;holder=DDO-1;'
               'caseType=BUDGET_DISTRIBUTION;routingDecisionKey=ifms-allocation-authority;'
               'powersDecisionKey=ifms-allocation-powers;scrutinySeat=DH-1;officeId=PAO-OFFICE;'
               'executionConnector=ledger.distribute;executionStep=distribute;reconcileRequired=false;'
               'outputTemplate=budget-distribution-order;appealAllowed=false')
    scr = core(s, 'ba_scrutiny', 'Budget section scrutiny (core)', 'scrutiny')
    san = core(s, 'ba_sanction', 'Approval (core)', 'sanction')
    ex = core(s, 'ba_post', 'Post the distribution in the ledger (core execution)', 'execution')
    hold = s.conn('ba_holds', 'Release held bills', 'ledger.releaseHolds', 'releaseHolds', 'submit', 'ledgerId,holder,headOfAccount',
                  'holds', step='holds')
    cl = core(s, 'ba_close', 'Order and closure (core)', 'closure')
    rej = rejection(p, s, 'ba_rj')
    s.seq(st, d, scr)
    outcome(s, 'ba_scrGw', 'scrutinyOutcome', {'ACCEPTED': san}, rej)
    s.flow(scr, 'ba_scrGw')
    outcome(s, 'ba_sanGw', 'sanctionOutcome', {'SANCTIONED': ex, 'RETURNED': scr}, rej)
    s.flow(san, 'ba_sanGw')
    outcome(s, 'ba_exGw', 'executionOutcome', {'DONE': hold}, rej)
    s.flow(ex, 'ba_exGw')
    s.seq(hold, cl, end_ok(p, s, 'ba_end'))
    s.side_exits('ba')
    authority(pk, 'ifms-allocation-authority', [('-', 'PAO', 'PAO checks and approves the DDO-wise allocation entered by '
                                                             'the Dealing Hand (CAM 2024 para 2.2.4, pp. 17-18; PFMS '
                                                             'Toolkit Vol I, Nov 2016, pp. 23, 33, 36)')],
              'Allocation approval; a State replaces this table by tenant override.')
    # no rupee ceiling binds the PAO's approval (VERIFIED absence: CAM 2024, GFR 2017, DFPR 2024, PFMS Toolkit; R-99 s3.1);
    # the limits are structural ledger checks (allotments within the funds provided, CAM 2.8.1, GFR 64(1))
    ifms_powers(pk, 'ifms-allocation-powers', 'BUDGET_DISTRIBUTION',
                [('PAO', None, 'PAO checks and approves the DDO-wise allocation (CAM 2024 para 2.2.4); no money ceiling '
                               '(VERIFIED absence)')])
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'ba')


# ================================================================================================ re-appropriation
def reappropriation():
    pk = Pack('gov.ifms.reappropriation', 'ifms-reappropriation', 'Re-appropriation (rule set)', 'पुनर्विनियोजन (नियम समूह)',
              'IFMS', 'Re-appropriation between lines of one grant and section: restrictions as hard rules with citations '
              '(no charged <-> voted, no capital <-> revenue, no NS/NIS, not from a head augmented by a supplementary or a '
              'CF-advance activity, works only with AA/TS), the Q1 ban, object-group monetary limits, Finance Ministry / '
              'Budget Division cases, C&AG for secret service, Parliament reporting; FA consultation mandatory; posted as a '
              'ledger TRANSFER with the same constraints enforced by the ledger. DFPR 2024 defaults; States override the DMN.',
              ['IFC-061', 'IFC-062', 'IFC-063', 'IFC-064', 'IFC-065', 'IFC-066', 'IFC-067', 'IFC-068', 'IFC-007', 'IFC-035',
               'IFC-036', 'IFC-222', 'IFC-239', 'IFC-240', 'IFS-030', 'GA-16', 'GA-17', 'GP-01', 'GP-32', 'GP-37'] + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('available', 'Savings in the source line'),
                                               ledger_conn('transfer', 'Post the re-appropriation'),
                                               ('referral.send', 'b', '', 'Finance Ministry / Budget Division referral')])
    p = pk.proc('sangam-ifms-reappropriation', 'Re-appropriation', '', start={'materialFields': 'fromHead,toHead,amount'})
    s = p.root
    st = s.start('ra_start', 'Proposal', form='ifms-reappropriation/proposal')
    p.forms.append(dict(key='ifms-reappropriation/proposal', name='Re-appropriation proposal | पुनर्विनियोजन प्रस्ताव',
                        decision=None, fields=['fiscalYear*', 'fromHead*', 'toHead*', 'amount*', 'objectGroup*', 'reappFlags',
                                               'percentOfBe', 'beAmount', 'justification*', 'documents'], doc=None))
    d = s.setv('ra_defaults', 'Configuration', defaults='ledgerId=BUDGET;amount=0;objectGroup=OTHER_15CR;quarter=2;'
               'chargedToVoted=false;capitalRevenue=false;betweenGrants=false;newService=false;fromSupplementary=false;'
               'fromCfAdvance=false;worksWithoutAaTs=false;secretServicePercent=0;mofCase=false;percentOfBe=0;'
               'afterLastBatch=false;nerTechnical=false;faSeat=FA-1;'
               'caseType=REAPPROPRIATION;routingDecisionKey=ifms-reapp-authority;powersDecisionKey=ifms-reapp-powers;scrutinySeat=PRAO-1;'
               'referToTenant=finance;referralQuestion=Concurrence for re-appropriation;executionConnector=ledger.transfer;'
               'executionStep=transfer;reconcileRequired=false;outputTemplate=reappropriation-order;appealAllowed=false')
    # SL-113: the savings check fails closed (availability_query clears the result first; no default stands in)
    se, sav = availability_query(s, 'ra_savings', 'Savings in the source line', 'ledger.available', 'available',
                                 'ledgerId,fromHead')
    rules = s.rule('ra_rules', 'Re-appropriation rules (DMN, cited)', 'ifms-reapp-rules')
    s.seq(st, d, se)
    s.flow(sav, rules)
    g = s.xgw('ra_allowedGw', 'Allowed?', policy='priority')  # ADR-D-25: conditions can both be true; explicit precedence
    s.flow(rules, g)
    s.flow(g, reject_with(p, s, 'ra_rjRule', 'REAPP_RULE'), "reappAllowed == false", 'refused (rule cited)', priority=1)
    unconfirmed, short = availability_conditions()
    s.flow(g, reject_with(p, s, 'ra_rjFunds', 'FUNDS_NOT_CONFIRMED'), unconfirmed, 'savings not confirmed', priority=2)
    s.flow(g, reject_with(p, s, 'ra_rjSav', 'SAVINGS_NOT_AVAILABLE'), short, 'no savings', priority=3)
    e1, x1 = task(s, 'ra_fa', 'FA consultation | वित्तीय सलाहकार से परामर्श', 'faSeat', 'ifms-reappropriation/fa',
                  ('faDecision', ['faConcur', 'faNotConcur']), ['remarks*'], '5WD', sod=True)
    s.flow(g, e1, None, 'allowed', default=True)
    fg = s.xgw('ra_faGw')
    s.flow(x1, fg)
    s.flow(fg, reject_with(p, s, 'ra_rjFa', 'FA_NOT_CONCURRED'), "faDecision == 'faNotConcur'", 'not concurred')
    mg = s.xgw('ra_mofGw', 'Finance Ministry case?')
    s.flow(fg, mg, None, 'concurred', default=True)
    ref = core(s, 'ra_mof', 'Budget Division / DoE referral (core)', 'referral')
    san = core(s, 'ra_sanction', 'Sanction by CAA (core)', 'sanction')
    s.flow(mg, ref, 'mofCase', 'MoF approval needed')
    s.flow(mg, san, None, 'within delegation', default=True)
    cg = s.xgw('ra_concurGw')
    s.flow(ref, cg)
    s.flow(cg, san, "referralDecision == 'faConcur'", 'approved')
    s.flow(cg, reject_with(p, s, 'ra_rjMof', 'MOF_NOT_APPROVED'), None, 'not approved', default=True)
    ex = core(s, 'ra_post', 'Post TRANSFER in the ledger (core execution)', 'execution')
    rej = rejection(p, s, 'ra_rj')
    outcome(s, 'ra_sanGw', 'sanctionOutcome', {'SANCTIONED': ex}, rej)
    s.flow(san, 'ra_sanGw')
    rep = s.setv('ra_report', 'Parliament report list (if reportable)', values='parliamentListed=@parliamentReport')
    cl = core(s, 'ra_close', 'Order to Pr.AO / PAO and closure (core)', 'closure')
    outcome(s, 'ra_exGw', 'executionOutcome', {'DONE': rep}, rej)
    s.flow(ex, 'ra_exGw')
    s.seq(rep, cl, end_ok(p, s, 'ra_end'))
    s.side_exits('ra')
    R = 'DFPR 2024 '
    group = lambda g: profile_major(pk, _REAPP_PROFILE['objectGroupLimits'][g])  # noqa: E731  (SL-102: profile data)
    pk.dmn('ifms-reapp-rules', 'Re-appropriation rules (DFPR 2024 Rule 10 and GoI decisions)', 'FIRST',
           [('Charged to voted', 'chargedToVoted', 'boolean'), ('Capital to revenue', 'capitalRevenue', 'boolean'),
            ('Between grants', 'betweenGrants', 'boolean'), ('New service', 'newService', 'boolean'),
            ('From supplementary head', 'fromSupplementary', 'boolean'), ('From CF-advance activity', 'fromCfAdvance', 'boolean'),
            ('Works without AA/TS', 'worksWithoutAaTs', 'boolean'), ('Quarter', 'quarter', 'integer'),
            ('NER technical', 'nerTechnical', 'boolean'), ('Object group', 'objectGroup', 'string'), ('Amount', 'amount', 'money'),
            ('Increase % of BE', 'percentOfBe', 'number'), ('Secret service %', 'secretServicePercent', 'number')],
           [('reappAllowed', 'Allowed', 'boolean'), ('mofCase', 'Finance Ministry approval', 'boolean'),
            ('parliamentReport', 'Report to Parliament', 'boolean'), ('ruleRef', 'Rule', 'string')],
           [(['true', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-'], ['false', 'false', 'false', q(R + 'r.10(4)')], 'charged <-> voted'),
            (['-', 'true', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-'], ['false', 'false', 'false', q(R + 'r.10(6)')], 'capital <-> revenue'),
            (['-', '-', 'true', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-'], ['false', 'false', 'false', q(R + 'r.10(5)')], 'between grants'),
            (['-', '-', '-', 'true', '-', '-', '-', '-', '-', '-', '-', '-', '-'], ['false', 'false', 'false', q(R + 'r.10(1)')], 'new service'),
            (['-', '-', '-', '-', 'true', '-', '-', '-', '-', '-', '-', '-', '-'], ['false', 'false', 'false', q(R + 'r.10(7)')], 'head augmented by supplementary'),
            (['-', '-', '-', '-', '-', 'true', '-', '-', '-', '-', '-', '-', '-'], ['false', 'false', 'false', q(R + 'r.10(8)')], 'CF advance activity'),
            (['-', '-', '-', '-', '-', '-', 'true', '-', '-', '-', '-', '-', '-'], ['false', 'false', 'false', q(R + 'r.10(3)')], 'works without AA/TS'),
            (['-', '-', '-', '-', '-', '-', '-', '1', 'false', '-', '-', '-', '-'], ['true', 'true', 'false', q('DoE OM 01-04-2024: Q1 needs MoF')], 'Q1 ban'),
            (['-', '-', '-', '-', '-', '-', '-', '-', '-', q('EST_2CR'), '> ' + group('EST_2CR'), '-', '-'], ['true', 'true', 'false', q('GoI decision (1) para 3(v): 2 cr')], 'establishment group above 2 cr'),
            (['-', '-', '-', '-', '-', '-', '-', '-', '-', q('NONEST_5CR'), '> ' + group('NONEST_5CR'), '-', '-'], ['true', 'true', 'false', q('GoI decision (1) para 3(v): 5 cr')], 'group above 5 cr'),
            (['-', '-', '-', '-', '-', '-', '-', '-', '-', q('OTHER_15CR'), '> ' + group('OTHER_15CR'), '-', '-'], ['true', 'true', 'false', q('GoI decision (1) para 3(v): 15 cr')], 'other above 15 cr'),
            (['-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '> ' + profile_major(pk, _REAPP_PROFILE['parliamentReport']['amountAbove']), '-', '-'], ['true', 'false', 'true', q('GoI decision (1) para 4: > 100 cr')], 'Parliament: above 100 cr'),
            (['-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '> 20', '-'], ['true', 'false', 'true', q('GoI decision (1) para 4: > 20% of BE')], 'Parliament: above 20% of BE'),
            (['-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '>= 25'], ['true', 'true', 'false', q(R + 'r.10(10)(v): C&AG too')], 'secret service >= 25%'),
            (['-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-', '-'], ['true', 'false', 'false', q(R + 'r.10(9)')], 'within CAA powers')],
           doc='FIRST hit, ordered: refusals, then Finance Ministry cases, then Parliament reporting, then within CAA powers. Thresholds come from the GOI profile budgetControl.reappropriation; a State deploys its own '
               'table as a tenant override.')
    authority(pk, 'ifms-reapp-authority', [('-', 'CAA', 'Secretary as Chief Accounting Authority (DFPR r.10(9)); non-delegable (r.12(2))')],
              'Re-appropriation power is not re-delegable (IFC-007).')
    # DFPR 2024 r.10(9) (corpus S03, IFC-062, P): the CAA re-appropriates within the grant; the cases that need the
    # Finance Ministry, the C&AG or a report to Parliament are decided by ifms-reapp-rules, not by a money ceiling.
    ifms_powers(pk, 'ifms-reapp-powers', 'REAPPROPRIATION',
                [('CAA', None, 'CAA re-appropriation power, DFPR 2024 r.10(9); non-delegable r.12(2); '
                               'Finance Ministry cases by ifms-reapp-rules (r.10(10))')])
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'ra')


# ================================================================================================ BE / RE, supplementary, surrender
def formulation():
    pk = Pack('gov.ifms.budget-formulation', 'ifms-budget-formulation', 'Budget estimates (BE / RE)', 'बजट अनुमान (बीई / आरई)',
              'IFMS', 'Budget circular to divisions, estimates per head (BE next year, RE current year, actuals), FA '
              'scrutiny, Secretary approval, submission to the budget system (adapter), then the approved detailed demands '
              'loaded into the ledger as APPROPRIATION (ALLOCATE).',
              ['IFC-043', 'IFC-044', 'IFC-045', 'IFC-046', 'IFC-052', 'IFC-053', 'IFC-054', 'IFC-055', 'IFS-005', 'IFS-009',
               'IFS-CT-005', 'IFS-UP-002', 'IFS-DL-005', 'GA-29'] + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('allocate', 'Load the approved appropriation'),
                                               ('budget.submit', 'b', 'G-BUDGET', 'Budget information system (UBIS / state system)')])
    p = pk.proc('sangam-ifms-budget-formulation', 'BE / RE preparation', '', start={'materialFields': 'fiscalYear,beAmount,reAmount'})
    s = p.root
    st = s.start('bf_start', 'Budget circular issued', form='ifms-budget-formulation/estimates')
    p.forms.append(dict(key='ifms-budget-formulation/estimates', name='Budget estimates | बजट अनुमान', decision=None,
                        fields=['fiscalYear*', 'headOfAccount*', 'beAmount*', 'reAmount*', 'actuals', 'justification*'], doc=None))
    d = s.setv('bf_defaults', 'Configuration', defaults='beAmount=0;reAmount=0;amount=0;faSeat=FA-1;caaSeat=SECY-1;'
               'caseType=BUDGET_ESTIMATE;routingDecisionKey=ifms-formulation-authority;powersDecisionKey=ifms-formulation-powers;scrutinySeat=PRAO-1;'
               'executionConnector=budget.submit;executionStep=submit;reconcileRequired=false;outputTemplate=budget-statement;'
               'appealAllowed=false;ledgerId=BUDGET')
    e1, x1 = task(s, 'bf_fa', 'FA scrutiny of estimates | अनुमानों की वित्तीय सलाहकार द्वारा जाँच', 'faSeat',
                  'ifms-budget-formulation/fa', ('faDecision', ['faConcur', 'faNotConcur']), ['remarks*'], '10WD')
    amt = s.setv('bf_amount', 'Amount for the power check', values='amount=@beAmount')
    san = core(s, 'bf_sanction', 'Secretary approval (core)', 'sanction')
    ex = core(s, 'bf_submit', 'Submit to the budget system (core execution)', 'execution')
    load = s.catch_msg('bf_voted', 'Appropriation Act / demands voted', 'sangam.ifms.appropriationVoted')
    al = s.conn('bf_load', 'Load appropriation (ledger ALLOCATE)', 'ledger.allocate', 'allocate', 'submit',
                'ledgerId,headOfAccount,beAmount,fiscalYear', 'alloc', step='appropriation')
    cl = core(s, 'bf_close', 'Closure (core)', 'closure')
    rej = rejection(p, s, 'bf_rj')
    s.seq(st, d, e1)
    fg = s.xgw('bf_faGw')
    s.flow(x1, fg)
    s.flow(fg, st, "faDecision == 'faNotConcur'", 'revise estimates')
    s.flow(fg, amt, None, 'concurred', default=True)
    s.flow(amt, san)
    outcome(s, 'bf_sanGw', 'sanctionOutcome', {'SANCTIONED': ex}, rej)
    s.flow(san, 'bf_sanGw')
    outcome(s, 'bf_exGw', 'executionOutcome', {'DONE': load}, rej)
    s.flow(ex, 'bf_exGw')
    s.seq(load, al, cl, end_ok(p, s, 'bf_end'))
    s.side_exits('bf')
    authority(pk, 'ifms-formulation-authority', [('-', 'CAA', 'Secretary approves the department estimates')], '')
    ifms_powers(pk, 'ifms-formulation-powers', 'BUDGET_ESTIMATE',
                [('CAA', None, 'Secretary approves the department estimates (pack default)')],
                unverified='the approving authority of the estimates and the absence of a money ceiling are not read '
                           'from the rule text (corpus IFC-043 to IFC-053 are not verified for powers); confirm from the '
                           'budget circular / delegation order and deploy it as a tenant DMN override')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'bf')


def supplementary():
    pk = Pack('gov.ifms.supplementary', 'ifms-supplementary', 'Supplementary demands, new service, Contingency Fund',
              'अनुपूरक माँगें, नई सेवा, आकस्मिकता निधि', 'IFMS',
              'Supplementary proposal in the batch the budget division calls (cash / technical / token), new-service '
              'determination by DMN (prior Parliament approval or report with the next batch), Contingency Fund advance with '
              'recoupment by supplementary, ledger ADJUST on approval.',
              ['IFC-048', 'IFC-049', 'IFC-050', 'IFC-051', 'IFC-073', 'GA-03'] + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('adjust', 'Add the supplementary to the line')])
    p = pk.proc('sangam-ifms-supplementary', 'Supplementary demand', '', start={'materialFields': 'headOfAccount,amount,supplementaryKind'})
    s = p.root
    st = s.start('sd_start', 'Proposal', form='ifms-supplementary/proposal')
    p.forms.append(dict(key='ifms-supplementary/proposal', name='Supplementary proposal | अनुपूरक प्रस्ताव', decision=None,
                        fields=['fiscalYear*', 'headOfAccount*', 'amount*', 'supplementaryKind*', 'newServiceFlag', 'justification*'],
                        doc=None))
    d = s.setv('sd_defaults', 'Configuration', defaults='amount=0;supplementaryKind=CASH;newServiceFlag=false;faSeat=FA-1;'
               'ledgerId=BUDGET;caseType=SUPPLEMENTARY;routingDecisionKey=ifms-supplementary-authority;powersDecisionKey=ifms-supplementary-powers;scrutinySeat=PRAO-1;'
               'referToTenant=finance;referralQuestion=Supplementary demand;executionConnector=ledger.adjust;'
               'executionStep=adjust;reconcileRequired=false;outputTemplate=supplementary-order;appealAllowed=false')
    ns = s.rule('sd_newService', 'New service / instrument (DMN)', 'ifms-new-service')
    e1, x1 = task(s, 'sd_fa', 'FA examination | वित्तीय सलाहकार द्वारा परीक्षण', 'faSeat', 'ifms-supplementary/fa',
                  ('faDecision', ['faConcur', 'faNotConcur']), ['remarks*'], '5WD')
    cf = s.xgw('sd_cfGw', 'Urgent: Contingency Fund advance?')
    cfa = s.notify('sd_cf', 'Contingency Fund advance requested (recoup by supplementary)', 'cf-advance-requested', 'inapp', 'faSeat')
    ref = core(s, 'sd_dea', 'Budget division batch (core referral)', 'referral')
    san = core(s, 'sd_sanction', 'Approval (core)', 'sanction')
    ex = core(s, 'sd_post', 'Ledger ADJUST (core execution)', 'execution')
    cl = core(s, 'sd_close', 'Closure (core)', 'closure')
    rej = rejection(p, s, 'sd_rj')
    s.seq(st, d, ns, e1)
    fg = s.xgw('sd_faGw')
    s.flow(x1, fg)
    # SL-55: a refusal nobody gives coded reasons for carries its own code (CaseRecordDelegate REJECT needs one)
    s.flow(fg, reject_with(p, s, 'sd_rjFa', 'FA_NOT_CONCURRED'), "faDecision == 'faNotConcur'", 'not concurred')
    s.flow(fg, cf, None, 'concurred', default=True)
    s.flow(cf, cfa, "newServiceRoute == 'CONTINGENCY_FUND'", 'urgent')
    s.flow(cf, ref, None, 'batch', default=True)
    s.flow(cfa, ref)
    cg = s.xgw('sd_refGw')
    s.flow(ref, cg)
    s.flow(cg, san, "referralDecision == 'faConcur'", 'included')
    s.flow(cg, reject_with(p, s, 'sd_rjRef', 'NOT_INCLUDED_BY_BUDGET_DIVISION'), None, 'not included', default=True)
    outcome(s, 'sd_sanGw', 'sanctionOutcome', {'SANCTIONED': ex}, rej)
    s.flow(san, 'sd_sanGw')
    outcome(s, 'sd_exGw', 'executionOutcome', {'DONE': cl}, rej)
    s.flow(ex, 'sd_exGw')
    s.flow(cl, end_ok(p, s, 'sd_end'))
    s.side_exits('sd')
    pk.dmn('ifms-new-service', 'New service / new instrument of service', 'FIRST',
           [('New service', 'newServiceFlag', 'boolean'), ('Amount', 'amount', 'money')],
           [('newServiceRoute', 'Route', 'string'), ('ruleRef', 'Rule', 'string')],
           [(['true', '-'], [q('PRIOR_PARLIAMENT'), q('DEA OM F.1(22)-B(AC)/2022 of 23-02-2024 [U limits]')], 'NS/NIS: limits are placeholders'),
            (['false', '-'], [q('BATCH'), q('ordinary supplementary')], '')])
    authority(pk, 'ifms-supplementary-authority', [('-', 'CAA', 'Secretary forwards to the budget division')], '')
    ifms_powers(pk, 'ifms-supplementary-powers', 'SUPPLEMENTARY',
                [('CAA', None, 'Secretary approves the proposal for the budget division batch (pack default)')],
                unverified='the approving authority of a supplementary proposal is not read from the rule text; '
                           'confirm from the delegation order and deploy it as a tenant DMN override')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'sd')


def surrender():
    pk = Pack('gov.ifms.surrender-lapse', 'ifms-surrender-lapse', 'Surrender of savings and year-end lapse',
              'बचत का समर्पण और वर्षांत व्यपगत', 'IFMS',
              'Savings foreseen -> controlling officer -> FA -> CAA -> Finance Ministry by the profile date (WITHDRAW up the '
              'stages); at the year-end cut-off (timer from the profile) the ledger closes the period: ANNUAL funds lapse, '
              'non-lapsable / multi-year funds and carried-forward commitments follow the ledger availability policy.',
              ['IFC-069', 'IFC-070', 'IFC-074', 'IFC-213', 'IFS-RJ-006', 'GA-03'] + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('withdraw', 'Surrender up the stages'),
                                               ledger_conn('closePeriod', 'Year-end lapse / carry-forward')])
    p = pk.proc('sangam-ifms-surrender', 'Surrender of savings', '', start={'materialFields': 'headOfAccount,surrenderAmount'})
    s = p.root
    st = s.start('su_start', 'Savings foreseen', form='ifms-surrender-lapse/surrender')
    p.forms.append(dict(key='ifms-surrender-lapse/surrender', name='Surrender of savings | बचत का समर्पण', decision=None,
                        fields=['fiscalYear*', 'headOfAccount*', 'surrenderAmount*', 'holder*', 'remarks'], doc=None))
    d = s.setv('su_defaults', 'Configuration', defaults='surrenderAmount=0;amount=0;faSeat=FA-1;ledgerId=BUDGET;'
               'caseType=SURRENDER;routingDecisionKey=ifms-surrender-authority;powersDecisionKey=ifms-surrender-powers;scrutinySeat=PRAO-1;'
               'executionConnector=ledger.withdraw;executionStep=withdraw;reconcileRequired=false;outputTemplate=surrender-order;'
               'appealAllowed=false')
    amt = s.setv('su_amount', 'Amount', values='amount=@surrenderAmount')
    e1, x1 = task(s, 'su_fa', 'FA concurrence | वित्तीय सलाहकार की सहमति', 'faSeat', 'ifms-surrender-lapse/fa',
                  ('faDecision', ['surrenderNow', 'retainSavings']), ['remarks*'], '3WD')
    san = core(s, 'su_sanction', 'CAA approval (core)', 'sanction')
    ex = core(s, 'su_post', 'Ledger WITHDRAW (core execution)', 'execution')
    cl = core(s, 'su_close', 'Communicate to the accounts officer (core closure)', 'closure')
    rej = rejection(p, s, 'su_rj')
    s.seq(st, d, amt, e1)
    fg = s.xgw('su_faGw')
    s.flow(x1, fg)
    s.flow(fg, san, "faDecision == 'surrenderNow'", 'surrender')
    s.flow(fg, s.end('su_retained', 'Retained'), None, 'retain', default=True)
    outcome(s, 'su_sanGw', 'sanctionOutcome', {'SANCTIONED': ex}, rej)
    s.flow(san, 'su_sanGw')
    outcome(s, 'su_exGw', 'executionOutcome', {'DONE': cl}, rej)
    s.flow(ex, 'su_exGw')
    s.flow(cl, end_ok(p, s, 'su_end'))
    s.side_exits('su')
    y = pk.proc('sangam-ifms-year-end-lapse', 'Year-end lapse', '', start={'materialFields': 'fiscalYear'})
    s = y.root
    t = s.start('yl_timer', '31 March 23:59 IST', timer_cycle='0 59 23 31 3 ?', initiator=None)
    m = s.start('yl_manual', 'Run now (message)', msg='sangam.ifms.closeYearNow', initiator=None)
    j = s.xgw('yl_join')
    s.flow(t, j)
    s.flow(m, j)
    dd = s.setv('yl_defaults', 'Configuration', defaults='ledgerId=BUDGET;fiscalYear=current')
    cp = s.conn('yl_close', 'Close the period in the ledger', 'ledger.closePeriod', 'closePeriod', 'submit', 'ledgerId,fiscalYear',
                'close', step='close')
    rep = s.svc('yl_report', 'Lapse statement', C['DOC'], {'template': 'lapse-statement'})
    # IFT-3: the lapse run ends in the terminal state CLOSED, as a case that closes does
    s.seq(j, dd, cp, rep, s.state('yl_closed', 'CLOSED'), s.end('yl_end', 'Closed'))
    authority(pk, 'ifms-surrender-authority', [('-', 'CAA', 'surrender approved by the CAA, sent to MoF (GFR 62)')], '')
    ifms_powers(pk, 'ifms-surrender-powers', 'SURRENDER',
                [('CAA', None, 'surrender of savings to the Finance Ministry, GFR 2017 r.62(1)-(2) (pack default)')],
                unverified='GFR 62(1)-(2) (corpus IFC-069) requires the surrender but does not name the CAA as the '
                           'approving authority; confirm from the delegation order and deploy it as a tenant DMN override')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'su')


# ================================================================================================ grants / UC
def gia_uc():
    pk = Pack('gov.ifms.gia-uc', 'ifms-gia-uc', 'Grant-in-aid release and utilisation certificates',
              'सहायता अनुदान विमुक्ति और उपयोगिता प्रमाण पत्र', 'IFMS',
              'Release check by DMN (unspent balance, recurring grant 75 % rule, UC status, EAT use), FA, sanction, '
              'release bill through gov.ifms.bill, then a UC case per grant with the profile deadline (12 months after the '
              'year), reminders and blacklisting; UC form by grantee type (12-A / 12-B / 12-C); assets register flag.',
              ['IFC-145', 'IFC-146', 'IFC-147', 'IFC-148', 'IFC-149', 'IFC-150', 'IFC-151', 'IFC-152', 'IFC-153', 'IFC-154',
               'IFC-155', 'IFC-156', 'IFC-163', 'IFC-164', 'IFC-165', 'IFC-012', 'IFS-050', 'IFS-PB-002', 'IFS-CH-004',
               'IFS-AN-004', 'IFS-DH-003', 'GA-08', 'GP-05', 'GP-22'] + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('available', 'Unspent balance and funds'),
                                               ('grantee.registry', 'a', 'G-PFMS', 'Implementing-agency register (EAT)')],
              depends=['sangam.core', 'gov.ifms.pao-chain', 'gov.ifms.bill'])
    p = pk.proc('sangam-ifms-gia-release', 'Grant release', '', start={'materialFields': 'grantee,amount,releasePercent,payeeAccount,currency,purpose'})
    s = p.root
    st = s.start('gr_start', 'Release proposed', form='ifms-gia-uc/release')
    p.forms.append(dict(key='ifms-gia-uc/release', name='Grant release | अनुदान विमुक्ति', decision=None,
                        fields=['grantee*', 'granteeType*', 'recurringGrant', 'amount*', 'releasePercent', 'ucStatus',
                                'unspentBalance', 'headOfAccount*', 'sanctionRef'], doc=None))
    d = s.setv('gr_defaults', 'Configuration', defaults='amount=0;releasePercent=0;recurringGrant=false;ucStatus=SUBMITTED;'
               'unspentBalance=0;granteeType=INSTITUTION;faSeat=FA-1;billType=GIA;caseType=GIA;'
               'routingDecisionKey=ifms-gia-authority;powersDecisionKey=ifms-gia-powers;scrutinySeat=PRAO-1;outputTemplate=grant-sanction;appealAllowed=false')
    chk = s.rule('gr_rules', 'Release rules (GFR 230(7), 238)', 'ifms-gia-release')
    s.seq(st, d, chk)
    g = s.xgw('gr_okGw', 'Release allowed?')
    s.flow(chk, g)
    s.flow(g, reject_with(p, s, 'gr_rjRule', 'GIA_RULE'), 'releaseAllowed == false', 'refused (rule cited)')
    e1, x1 = task(s, 'gr_fa', 'FA concurrence | वित्तीय सलाहकार की सहमति', 'faSeat', 'ifms-gia-uc/fa',
                  ('faDecision', ['faConcur', 'faNotConcur']), ['remarks*'], '5WD')
    s.flow(g, e1, None, 'allowed', default=True)
    fg = s.xgw('gr_faGw')
    s.flow(x1, fg)
    san = core(s, 'gr_sanction', 'Sanction (core)', 'sanction')
    rej = rejection(p, s, 'gr_rj')
    s.flow(fg, san, "faDecision == 'faConcur'", 'concur')
    s.flow(fg, reject_with(p, s, 'gr_rjFa', 'FA_NOT_CONCURRED'), None, 'not concurred', default=True)   # SL-55
    bill_ = s.call('gr_bill', 'Release bill (catalogue GIA)', 'sangam-ifms-bill')
    outcome(s, 'gr_sanGw', 'sanctionOutcome', {'SANCTIONED': bill_}, rej)
    s.flow(san, 'gr_sanGw')
    uc = s.svc('gr_uc', 'Open the UC case (linked)', C['LINK'], {'processKey': 'sangam-ifms-uc', 'linkType': 'utilisation-certificate',
                                                                    'inherit': 'grantee,amount,granteeType'})
    s.seq(bill_, uc, end_ok(p, s, 'gr_end'))
    s.side_exits('gr')
    u = pk.proc('sangam-ifms-uc', 'Utilisation certificate', '', start={'materialFields': 'grantee,amount'})
    s = u.root
    a = s.start('uc_start', 'UC due', initiator=None)
    dd = s.setv('uc_defaults', 'Configuration', defaults='ucDue=P365D;granteeSeat=HOO-1;programmeSeat=FA-1;ucForm=GFR-12A')
    w = s.catch_msg('uc_received', 'UC submitted by the grantee', 'sangam.ifms.ucSubmitted')
    tm = s.catch_timer('uc_overdue', 'UC overdue (12 months after the year)', duration='P365D')
    eg = s.egw('uc_wait')
    s.seq(a, dd, eg)
    s.flow(eg, w)
    s.flow(eg, tm)
    e2, x2 = task(s, 'uc_review', 'Review UC | उपयोगिता प्रमाण पत्र की जाँच', 'programmeSeat', 'ifms-gia-uc/uc-review',
                  ('ucDecision', ['accepted', 'furtherAction']), ['ucForm', 'remarks*'], '10WD')
    s.flow(w, e2)
    e3, x3 = task(s, 'uc_default', 'UC not received: remind or blacklist | उपयोगिता प्रमाण पत्र अप्राप्त', 'programmeSeat',
                  'ifms-gia-uc/uc-default', ('defaultDecision', ['remind', 'blacklist']), ['remarks*'], '5WD')
    s.flow(tm, e3)
    rg = s.xgw('uc_defGw')
    s.flow(x3, rg)
    s.flow(rg, eg, "defaultDecision == 'remind'", 'remind')
    s.flow(rg, s.end('uc_blacklisted', 'Grantee blacklisted', listeners=[u.item_listener('REJECTED')]), None, 'blacklist', default=True)
    ag = s.xgw('uc_accGw')
    s.flow(x2, ag)
    s.flow(ag, end_ok(u, s, 'uc_end', 'UC accepted'), "ucDecision == 'accepted'", 'accepted')
    s.flow(ag, eg, None, 'further action', default=True)
    pk.dmn('ifms-gia-release', 'Grant release rules', 'FIRST',
           [('Recurring', 'recurringGrant', 'boolean'), ('Release % of sanction', 'releasePercent', 'number'),
            ('UC status', 'ucStatus', 'string'), ('Unspent balance', 'unspentBalance', 'money'), ('Amount', 'amount', 'money')],
           [('releaseAllowed', 'Allowed', 'boolean'), ('ruleRef', 'Rule', 'string')],
           [(['true', '> 75', 'not("AUDITED")', '-', '-'], ['false', q('GFR 2017 r.238(2): above 75% needs UC and audited statement')], ''),
            (['true', '-', 'not("PROVISIONAL","SUBMITTED","AUDITED")', '-', '-'], ['false', q('GFR 2017 r.238(2): provisional UC first')], ''),
            (['-', '-', '-', '> 0', '-'], ['true', q('GFR 2017 r.230(7): unspent balance considered (net release)')], 'warn'),
            (['-', '-', '-', '-', '-'], ['true', q('GFR 2017 r.230')], '')],
           doc='Thresholds from the GOI profile grants.seventyFivePercentRule; States override by tenant DMN.')
    authority(pk, 'ifms-gia-authority', [('-', 'CAA', 'department has full powers where scheme rules have MoF consent (DFPR r.17)')], '')
    # DFPR 2024 r.17 (corpus S03, IFC-085, P): full powers to departments for grants-in-aid where the scheme rules were
    # framed with Finance Ministry consent and the sanction carries a certificate to that effect.
    ifms_powers(pk, 'ifms-gia-powers', 'GIA',
                [('CAA', None, 'full powers for grants-in-aid under scheme rules framed with Finance Ministry consent, '
                               'DFPR 2024 r.17')])
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'gr')


# ================================================================================================ SNA-SPARSH
def sna_sparsh():
    pk = Pack('gov.ifms.sna-sparsh', 'ifms-sna-sparsh', 'SNA-SPARSH just-in-time release', 'एसएनए-स्पर्श समय पर विमुक्ति',
              'IFMS', 'Mother sanction per SLS (one active, lapse 23:59 on 31 March IST) held as a ledger limit; state '
              'treasury pushes IA payment files with centre / state / top-up shares; daily sanction by the PD checker '
              '(DSC), Pr.AO payment authorisation, PAO pass, batch to RBI before the 15:00 cut-off (next business day '
              'after it), reissue tag on re-push, SLS reconciliation. 3-role chain by default, 7-role chain by profile.',
              ['IFC-157', 'IFC-158', 'IFC-159', 'IFC-160', 'IFC-161', 'IFC-242', 'IFC-144', 'IFS-011', 'IFS-012', 'IFS-013',
               'IFS-014', 'IFS-015', 'IFS-016', 'IFS-017', 'IFS-018', 'IFS-019', 'IFS-020', 'IFS-021', 'IFS-022', 'IFS-023',
               'IFS-024', 'IFS-035', 'IFS-051', 'IFS-052', 'IFS-029', 'IFS-RJ-003', 'IFS-MP-004', 'IFS-BR-004', 'IFS-HR-001',
               'IFS-KA-005', 'IFS-SK-003', 'IFS-WB-004', 'IFS-OD-007', 'IFS-OD-008', 'IFS-CT-002', 'IFS-JH-006',
               'IFS-AR-006', 'IFS-NL-005', 'GA-09'] + SIDE,
              connectors=CONFIG_CONNECTORS + [ledger_conn('available', 'Mother sanction balance'),
                                               ledger_conn('consume', 'Daily sanction against the mother sanction'),
                                               ('rail.ekuber', 'c', 'G-RBI', 'Batch to RBI'),
                                               ('pfms.childSanction', 'a', 'G-PFMS', 'Child sanction / DN-CN notifications')])
    p = pk.proc('sangam-ifms-sna-sparsh-release', 'SNA-SPARSH daily release', '',
                start={'materialFields': 'slsCode,amount,centreShare,stateShare,payeeAccount,currency,purpose'})
    s = p.root
    st = s.start('ss_start', 'IA payment file from the state treasury', form='ifms-sna-sparsh/claim')
    p.forms.append(dict(key='ifms-sna-sparsh/claim', name='SNA-SPARSH claim | एसएनए-स्पर्श दावा', decision=None,
                        fields=['slsCode*', 'motherSanctionNo*', 'amount*', 'centreShare*', 'stateShare*', 'documents'], doc=None))
    d = s.setv('ss_defaults', 'Configuration', defaults='amount=0;centreShare=0;stateShare=0;ledgerId=SNA;'
               'pdCheckerSeat=FA-1;prAoSeat=PRAO-1;paoSeat=PAO-1;reissueTag=false;'
               'executionConnector=rail.ekuber;executionStep=rbiBatch;reconcileRequired=true;caseType=SNA_SPARSH;'
               'routingDecisionKey=ifms-sna-authority;outputTemplate=sna-release-advice;appealAllowed=false;chainId=SNA_SPARSH_3')
    # SL-113: the mother-sanction balance check fails closed (availability_query clears the result first)
    me, ms = availability_query(s, 'ss_mother', 'Mother sanction balance (one active per SLS)', 'ledger.available',
                                'available', 'ledgerId,slsCode,motherSanctionNo')
    s.seq(st, d, me)
    g = s.xgw('ss_msGw', 'Within mother sanction?')
    s.flow(ms, g)
    unconfirmed, short = availability_conditions()
    s.flow(g, reject_with(p, s, 'ss_rjFunds', 'FUNDS_NOT_CONFIRMED'), unconfirmed, 'balance not confirmed')
    s.flow(g, reject_with(p, s, 'ss_rjMs', 'NO_ACTIVE_MOTHER_SANCTION'), short, 'no / exhausted mother sanction')
    e1, x1 = task(s, 'ss_pd', 'Daily sanction (DSC) | दैनिक स्वीकृति (डीएससी)', 'pdCheckerSeat', 'ifms-sna-sparsh/daily',
                  ('pdDecision', ['signed', 'returnBill']), ['slsCode', 'amount', 'dscSerial'], '1WD')
    s.flow(g, e1, None, 'within', default=True)
    e2, x2 = task(s, 'ss_prao', 'Payment authorisation (DSC) | भुगतान प्राधिकार', 'prAoSeat', 'ifms-sna-sparsh/authorise',
                  ('praoDecision', ['signed', 'returnBill']), ['dscSerial', 'remarks'], '1WD', sod=True)
    e3, x3 = task(s, 'ss_pao', 'PAO pre-check and pass | पीएओ पूर्व-जाँच', 'paoSeat', 'ifms-sna-sparsh/pao',
                  ('paoDecision', ['passBill', 'returnBill']), ['dscSerial', 'remarks'], '1WD', sod=True, bind='passBill')
    pg = s.xgw('ss_pdGw')
    s.flow(x1, pg)
    s.flow(pg, e2, "pdDecision == 'signed'", 'signed')
    ret = s.notify('ss_returned', 'Returned to the state (PD returns the file)', 'sna-returned', 'inapp', 'pdCheckerSeat')
    s.flow(pg, ret, None, 'returned', default=True)
    ag = s.xgw('ss_praoGw')
    s.flow(x2, ag)
    s.flow(ag, e3, "praoDecision == 'signed'", 'authorised')
    s.flow(ag, ret, None, 'returned', default=True)
    cut = s.svc('ss_cutoff', 'Processing day under the 15:00 cut-off', C['SLA'],
                {'op': 'DEADLINE', 'clock': 'snaCutoff', 'spec': '1WD'})
    cg = s.xgw('ss_paoGw')
    s.flow(x3, cg)
    s.flow(cg, cut, "paoDecision == 'passBill'", 'passed')
    s.flow(cg, ret, None, 'returned', default=True)
    ex = core(s, 'ss_batch', 'Batch to RBI (core execution)', 'execution')
    con = s.conn('ss_consume', 'Consume mother sanction', 'ledger.consume', 'consume', 'submit', 'ledgerId,slsCode,amount,operationId',
                 'con', step='consume')
    s.flow(cut, ex)
    # SANGAM-PAYMENT-LOOP (IFMS E-31 §6): a batch RBI refused or returned (or an unknown outcome the reconciliation
    # confirmed as failed) is never re-pushed automatically. It goes to the PD checker, who re-pushes after correction
    # (reissue tag, a new operation) or cancels; while the outcome is unknown the case waits in core execution.
    corr = s.user('ss_payCorrect', 'RBI batch refused or returned: correct and re-push, or cancel | '
                  'आरबीआई बैच अस्वीकृत / वापस: सुधार कर पुनः भेजें या रद्द करें', '${pdCheckerSeat}',
                  form='ifms-sna-sparsh/pay-correct', decision=('payCorrectDecision', ['reissue', 'cancel']),
                  fields=['opReasonCode', 'slsCode', 'amount', 'remarks*'])
    outcome(s, 'ss_exGw', 'executionOutcome', {'DONE': con}, corr)
    s.flow(ex, 'ss_exGw')
    cg2 = s.xgw('ss_payCorrectGw')
    s.flow(corr, cg2)
    fail = s.setv('ss_reissue', 'Re-push with reissue tag', values='reissueTag=true')
    s.flow(cg2, fail, "payCorrectDecision == 'reissue'", 're-push after correction')
    s.flow(fail, ex)
    s.flow(cg2, withdraw(p, s, 'ss_payCancel'), None, 'cancel', default=True)
    cl = core(s, 'ss_close', 'Reconciliation per SLS and closure (core)', 'closure')
    s.seq(con, cl, end_ok(p, s, 'ss_end'))
    s.flow(ret, s.end('ss_endRet', 'Returned'))
    s.side_exits('ss')
    authority(pk, 'ifms-sna-authority', [('-', 'PR_AO', 'Pr.AO payment authorisation (CGA SOP 11-08-2025)')], '')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'ss')


# ================================================================================================ receipts
def receipts():
    pk = Pack('gov.ifms.receipts', 'ifms-receipts', 'Receipts: challan / e-receipt lifecycle and scroll reconciliation',
              'प्राप्तियाँ: चालान जीवनचक्र और स्क्रॉल मिलान', 'IFMS',
              'Challan (GRN / CPIN) generated with the receipt heads and apportionment rules of the profile, paid through '
              'the portal / bank (CIN / UTR), matched with the e-scroll or RBI credit notification, booked to the heads; '
              'unaccounted credits follow the SOP (trace, book or refund); short deposits rejected; card settlement '
              'within T+n; refund and defacement.',
              ['IFC-126', 'IFC-127', 'IFC-128', 'IFC-129', 'IFC-130', 'IFC-131', 'IFC-132', 'IFC-133', 'IFC-134', 'IFC-135',
               'IFC-136', 'IFC-137', 'IFC-139', 'IFC-141', 'IFS-027', 'IFS-028', 'IFS-055', 'IFS-RJ-008', 'IFS-PB-001',
               'IFS-JH-003', 'IFS-TN-004', 'IFS-WB-003', 'IFS-AP-006', 'IFS-UP-004', 'IFS-AS-005', 'IFS-MN-004', 'IFS-DL-003',
               'IFS-KL-008', 'IFS-MP-005', 'GA-11', 'GP-31', 'GP-55'],
              connectors=CONFIG_CONNECTORS + [('receipt.portal', 'b', 'G-PG', 'Challan / payment portal (Bharatkosh, GRAS, GRIPS ...)'),
                                               ('treasury.scroll', 'a', 'G-PFMS', 'Bank / RBI e-scroll'),
                                               ('receipt.refund', 'c', 'G-PG', 'Refund of a deposit')])
    p = pk.proc('sangam-ifms-receipt', 'Receipt (challan)', '', start={'materialFields': 'challanNo,receiptHead,amount'})
    s = p.root
    st = s.start('rc_start', 'Challan generated', form='ifms-receipts/challan')
    p.forms.append(dict(key='ifms-receipts/challan', name='Challan | चालान', decision=None,
                        fields=['receiptHead*', 'amount*', 'payee*', 'challanNo', 'documents'], doc=None))
    d = s.setv('rc_defaults', 'Configuration', defaults='challanSeries=CHALLAN;amount=0;receiptDeskSeat=AAO-1')
    num = s.conn('rc_number', 'Challan number (series)', 'config.series', 'series.next', 'submit',
                 'challanSeries>series,receiptHead>unit', 'chl', step='number')
    paid = s.catch_msg('rc_paid', 'Payment confirmed by the portal (CIN / UTR)', 'sangam.ifms.challanPaid')
    # SL-115: the e-scroll match fails closed (cleared before the query; no default books a receipt): only a completed
    # MATCHED answer books it, anything else goes to the receipt desk
    se, sc = checked_query(s, 'rc_scroll', 'Match with the e-scroll', 'treasury.scroll', 'match', 'challanNo,amount,utr',
                           'scroll', ['scrollMatch', 'scrollAmount'])
    s.seq(st, d, num, paid, se)
    g = s.xgw('rc_matchGw', 'Matched?')
    s.flow(sc, g)
    book = s.svc('rc_book', 'Receipt voucher', C['DOC'], {'template': 'receipt-voucher'})
    scroll_unconfirmed, scroll_matched = check_conditions([('scroll', ['scrollMatch'])], "scrollMatch == 'MATCHED'")
    s.flow(g, book, scroll_matched, 'matched')
    e1, x1 = task(s, 'rc_resolve', 'Resolve receipt discrepancy | प्राप्ति विसंगति का निवारण', 'receiptDeskSeat',
                  'ifms-receipts/resolve', ('receiptDecision', ['book', 'refund', 'unaccounted']),
                  ['challanNo', 'utr', 'discrepancyCause*', 'remarks'], '3WD')
    s.flow(g, e1, scroll_unconfirmed, 'match not confirmed')
    s.flow(g, e1, None, 'short / unmatched', default=True)
    rg = s.xgw('rc_resGw')
    s.flow(x1, rg)
    s.flow(rg, book, "receiptDecision == 'book'", 'book')
    rf = s.conn('rc_refund', 'Refund', 'receipt.refund', 'refund', 'submit', 'challanNo,amount', 'refund', step='refund')
    s.flow(rg, rf, "receiptDecision == 'refund'", 'refund')
    s.flow(rg, s.end('rc_unacc', 'Unaccounted: SOP case'), None, 'unaccounted', default=True)
    s.flow(rf, s.end('rc_refunded', 'Refunded'))
    s.flow(book, end_ok(p, s, 'rc_end', 'Accounted'))
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'rc')


# ================================================================================================ pension, GPF, advances
def gpf_advances():
    pk = Pack('gov.ifms.gpf', 'ifms-gpf', 'GPF advance, withdrawal and final payment', 'जीपीएफ अग्रिम, आहरण और अंतिम भुगतान',
              'IFMS', 'GPF advance / withdrawal by DMN (purpose, balance share, service), sanction within the profile SLA '
              '(15 days [U]), payment as a gov.ifms.bill of type GPF; final payment on retirement; subscription ceiling '
              'from the profile.',
              ['IFC-171', 'IFC-026', 'IFC-254', 'IFS-NL-002'] + SIDE, connectors=CONFIG_CONNECTORS,
              depends=['sangam.core', 'gov.ifms.pao-chain', 'gov.ifms.bill'])
    p = pk.proc('sangam-ifms-gpf', 'GPF advance / withdrawal', '', start={'materialFields': 'employeeId,gpfAccount,amount,gpfPurpose,payeeAccount,currency,purpose'})
    p.office_from_posting = True  # EV-M-1501: the subscriber's own request takes his posting's office
    s = p.root
    st = s.start('gp_start', 'Application', form='ifms-gpf/application')
    p.forms.append(dict(key='ifms-gpf/application', name='GPF application | जीपीएफ आवेदन', decision=None,
                        fields=['employeeId*', 'gpfAccount*', 'gpfPurpose*', 'amount*', 'gpfBalance', 'qualifyingService', 'documents'], doc=None))
    d = s.setv('gp_defaults', 'Configuration', defaults='amount=0;gpfBalance=0;qualifyingService=0;gpfPurpose=OTHER;'
               'billType=GPF_WITHDRAWAL;caseType=GPF;routingDecisionKey=ifms-gpf-authority;powersDecisionKey=ifms-gpf-powers;scrutinySeat=DDO-1;'
               'sanctionSla=15D;appealAllowed=false;outputTemplate=gpf-sanction')
    r = s.rule('gp_rules', 'GPF eligibility (DMN)', 'gpf-withdrawal')
    s.seq(st, d, r)
    g = s.xgw('gp_okGw')
    s.flow(r, g)
    s.flow(g, reject_with(p, s, 'gp_rjRule', 'GPF_NOT_ELIGIBLE'), 'gpfEligible == false', 'not eligible')
    san = core(s, 'gp_sanction', 'Sanction (core)', 'sanction')
    s.flow(g, san, None, 'eligible', default=True)
    rej = rejection(p, s, 'gp_rj')
    b = s.call('gp_bill', 'GPF bill', 'sangam-ifms-bill')
    # IFT-4 (IFMS answer, JOINT-LEDGER-SANGAM-IFMS "[ANSWER] IFT-4"; Odisha FD revised procedure 19582 of 11-07-2023
    # p.15, verified for final payment, inferred for advance and withdrawal; Rajasthan open as IFMS OQ-276): a return is
    # not a rejection. It goes back to the preparer (pack setting gpfReturnSeat, default the DDO maker DDO-1) for
    # rework, with a mandatory reason, and the resubmitted application is checked and sanctioned again (the
    # budget-allocation rework pattern). A rejection stays terminal. Which levels may reject is not a pack setting
    # yet: refusing a rejection at the sanction task needs a guard in the core sanction block (open, integrator).
    rt = s.rule('gp_returnTarget', 'Return target by returning level (DMN)', 'ifms-gpf-return-target')
    rg = s.xgw('gp_retGw', 'Reason given?')
    s.flow(rt, rg)
    rw, rwx = task(s, 'gp_rework', 'Rework and resubmit | संशोधन कर पुनः प्रस्तुत करें', 'gpfReturnSeat', 'ifms-gpf/rework',
                   ('reworkDecision', ['resubmit']), ['returnReason', 'amount', 'gpfPurpose', 'remarks*'], '5WD')
    ver = s.svc('gp_version', 'New application version (same case, GP-50)', C['CASE'], {'op': 'RESUBMIT'})
    s.flow(rg, rw, "execution.getVariable('returnReason') != null && execution.getVariable('returnReason') != ''",
           'reason given')
    s.flow(rg, san, None, 'no reason: the authority is asked again', default=True)
    s.seq(rwx, ver, r)
    outcome(s, 'gp_sanGw', 'sanctionOutcome', {'SANCTIONED': b, 'RETURNED': rt}, rej)
    s.flow(san, 'gp_sanGw')
    s.flow(b, end_ok(p, s, 'gp_end'))
    s.side_exits('gp')
    pk.dmn('gpf-withdrawal', 'GPF advance / withdrawal eligibility', 'FIRST',
           [('Purpose', 'gpfPurpose', 'string'), ('Amount', 'amount', 'money'), ('Balance', 'gpfBalance', 'money'),
            ('Qualifying service', 'qualifyingService', 'number')],
           [('gpfEligible', 'Eligible', 'boolean'), ('ruleRef', 'Rule', 'string')],
           [(['-', '-', '<= 0', '-'], ['false', q('no balance')], ''),
            (['-', '> gpfBalance', '-', '-'], ['false', q('GPF (CS) Rules 1960: not above the balance')], ''),
            (['-', '-', '-', '-'], ['true', q('GPF (CS) Rules 1960 [U: purpose-wise limits to load]')], 'placeholder limits')])
    # IFT-4 follow-up (IFMS answer, Odisha FD revised procedure 19582 of 11-07-2023 p.15): the return target depends on
    # the level that returns; the Head of Office returns to the Operator (DDO-1), the external authoriser (A.G.) to the
    # HoO approver (HOO-1), verified; the 0.1.0 pack has no A.G. level (a later State-pack extension, OQ-276), so that
    # row is unused; DDO-1 for any other internal level is INFERRED. A tenant overrides this DMN
    # (Rajasthan seats open, IFMS OQ-276).
    pk.dmn('ifms-gpf-return-target', 'GPF return target by returning level', 'FIRST',
           [('Returning level', 'competentRole', 'string')],
           [('gpfReturnSeat', 'Return to seat', 'string'), ('ruleRef', 'Rule', 'string')],
           [([q('HOO')], [q('DDO-1'), q('Odisha FD 19582 (11-07-2023) p.15: HoO returns to the Operator')], ''),
            ([q('AG')], [q('HOO-1'), q('Odisha FD 19582 (11-07-2023) p.15: A.G. returns to the HoO approver (unused in 0.1.0)')], ''),
            (['-'], [q('DDO-1'), q('[INFERRED] other internal levels return to the Operator')], 'inferred')])
    authority(pk, 'ifms-gpf-authority', [('-', 'HOO', 'Head of Office sanctions GPF withdrawals [U: department order]')], '')
    ifms_powers(pk, 'ifms-gpf-powers', 'GPF',
                [('HOO', None, 'Head of Office sanctions GPF advances / withdrawals within gpf-withdrawal (pack default)')],
                unverified='the GPF (CS) Rules 1960 sanctioning authority is not read (corpus IFC-171 [U: department '
                           'order]); confirm and deploy it as a tenant DMN override')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'gp')

    pk2 = Pack('gov.ifms.loans-advances', 'ifms-loans-advances', 'Loans and advances to employees', 'कर्मचारियों को ऋण और अग्रिम',
               'IFMS', 'HBA, computer and short-term advances: eligibility and amount by DMN, sanction, payment bill, '
               'recovery schedule as a RECEIVABLE ledger (instalments, interest), closure on full recovery.',
               ['IFC-180', 'IFC-107', 'IFC-210', 'IFC-025'] + SIDE,
               connectors=CONFIG_CONNECTORS + [ledger_conn('allocate', 'Raise the recovery demand (RECEIVABLE)')],
               depends=['sangam.core', 'gov.ifms.pao-chain', 'gov.ifms.bill'])
    p = pk2.proc('sangam-ifms-advance', 'Employee advance', '', start={'materialFields': 'employeeId,advanceKind,amount,instalments,payeeAccount,currency,purpose'})
    s = p.root
    st = s.start('av_start', 'Application', form='ifms-loans-advances/application')
    p.forms.append(dict(key='ifms-loans-advances/application', name='Advance application | अग्रिम आवेदन', decision=None,
                        fields=['employeeId*', 'advanceKind*', 'amount*', 'instalments*', 'documents'], doc=None))
    d = s.setv('av_defaults', 'Configuration', defaults='amount=0;instalments=1;advanceKind=COMPUTER;basicPay=0;'
               'billType=HBA;caseType=ADVANCE;routingDecisionKey=ifms-advance-authority;powersDecisionKey=ifms-advance-powers;scrutinySeat=DDO-1;'
               'appealAllowed=false;outputTemplate=advance-sanction;ledgerId=RECOVERY')
    r = s.rule('av_rules', 'Advance limits (DMN)', 'ifms-advance-limits')
    san = core(s, 'av_sanction', 'Sanction (core)', 'sanction')
    rej = rejection(p, s, 'av_rj')
    b = s.call('av_bill', 'Advance bill', 'sangam-ifms-bill')
    dem = s.conn('av_demand', 'Recovery schedule (RECEIVABLE demand)', 'ledger.allocate', 'allocate', 'submit',
                 'ledgerId,amount,instalments', 'dem', step='demand')
    s.seq(st, d, r)
    g = s.xgw('av_okGw')
    s.flow(r, g)
    s.flow(g, reject_with(p, s, 'av_rjRule', 'ADVANCE_LIMIT'), 'advanceAllowed == false', 'above limit')
    s.flow(g, san, None, 'within limit', default=True)
    outcome(s, 'av_sanGw', 'sanctionOutcome', {'SANCTIONED': b}, rej)
    s.flow(san, 'av_sanGw')
    s.seq(b, dem, end_ok(p, s, 'av_end'))
    s.side_exits('av')
    pk2.dmn('ifms-advance-limits', 'Advance limits', 'FIRST', [('Kind', 'advanceKind', 'string'), ('Amount', 'amount', 'money')],
            [('advanceAllowed', 'Allowed', 'boolean'), ('ruleRef', 'Rule', 'string')],
            [([q('COMPUTER'), '> 50000'], ['false', q('[U] computer advance ceiling to confirm')], 'placeholder'),
             ([q('HBA'), '> 2500000'], ['false', q('[U] HBA ceiling (34 x basic pay, max 25 lakh) to confirm')], 'placeholder'),
             (['-', '-'], ['true', q('Compendium of Rules on Advances [U]')], '')])
    authority(pk2, 'ifms-advance-authority', [('-', 'HOO', 'Head of Office [U]')], '')
    ifms_powers(pk2, 'ifms-advance-powers', 'ADVANCE',
                [('HOO', None, 'Head of Office sanctions advances within ifms-advance-limits (pack default)')],
                unverified='the Compendium of Rules on Advances is not read (corpus IFC-025 / IFC-180 [U]); confirm the '
                           'sanctioning authority and its limit and deploy it as a tenant DMN override')
    seeds(pk2, 'PAO-OFFICE', PAO_SEATS, 'av')


# ================================================================================================ accounts
def accounts():
    pk = Pack('gov.ifms.monthly-accounts', 'ifms-monthly-accounts', 'Monthly accounts compilation and rendition',
              'मासिक लेखा संकलन और प्रस्तुति', 'IFMS',
              'Monthly on the profile day: PAO compiles (period lock on the ledger), pre-submission checks (expenditure '
              'without budget, suspense, mixed heads), Pr.AO consolidates and renders to the target (CGA / AG) by the '
              'profile due day (8th GOI, 5th WB / ML), e-DO by the 12th; DDO-level reconciliation.',
              ['IFC-140', 'IFC-199', 'IFC-200', 'IFC-201', 'IFC-206', 'IFC-207', 'IFC-208', 'IFC-209', 'IFC-211', 'IFC-212',
               'IFC-214', 'IFS-074', 'IFS-036', 'IFS-WB-005', 'IFS-WB-009', 'IFS-ML-008', 'IFS-CT-004', 'IFS-DL-002',
               'GA-24', 'GP-30'],
              connectors=CONFIG_CONNECTORS + [('accounts.render', 'a', 'G-AG', 'Render accounts (CGA / AG VLC / e-voucher / SFTP)')])
    p = pk.proc('sangam-ifms-monthly-accounts', 'Monthly accounts', '', start={'materialFields': 'accountsMonth'})
    s = p.root
    t = s.start('ma_timer', 'Monthly on the 1st', timer_cycle='0 0 6 1 * ?', initiator=None)
    m = s.start('ma_manual', 'Run now (message)', msg='sangam.ifms.compileNow', initiator=None)
    j = s.xgw('ma_join')
    s.flow(t, j)
    s.flow(m, j)
    d = s.setv('ma_defaults', 'Configuration', defaults='accountsMonth=previous;paoSeat=PAO-1;prAoSeat=PRAO-1;dueSpec=8D;'
               'executionConnector=accounts.render;executionStep=render;reconcileRequired=false;'
               'outputTemplate=monthly-accounts-rendition;appealAllowed=false')
    e1, x1 = task(s, 'ma_compile', 'Compile and check the monthly account | मासिक लेखा संकलन', 'paoSeat',
                  'ifms-monthly-accounts/compile', ('compileDecision', ['compiled']), ['accountsMonth', 'remarks'], '5WD')
    e2, x2 = task(s, 'ma_consolidate', 'Consolidate and approve | समेकन और अनुमोदन', 'prAoSeat',
                  'ifms-monthly-accounts/consolidate', ('consDecision', ['approve', 'returnBill']), ['remarks'], '2WD', sod=True, bind='approve')
    ex = core(s, 'ma_render', 'Render to CGA / AG (core execution)', 'execution')
    s.seq(j, d, e1)
    s.seq(x1, e2)
    g = s.xgw('ma_consGw')
    s.flow(x2, g)
    s.flow(g, e1, "consDecision == 'returnBill'", 'returned')
    s.flow(g, ex, None, 'approved', default=True)
    # IFT-1 / IFT-2 (R8-ifms-tests): the Pr.AO's approval is bound at ma_consolidate (bind, the core sanction pattern), so
    # core execution's approval check passes; the rendition's outcome is checked and the case closes (core closure)
    cl = core(s, 'ma_close', 'Rendition record and closure (core)', 'closure')
    rej = rejection(p, s, 'ma_rj')
    outcome(s, 'ma_exGw', 'executionOutcome', {'DONE': cl}, rej)
    s.flow(ex, 'ma_exGw')
    s.flow(cl, end_ok(p, s, 'ma_end', 'Rendered'))
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'ma')

    pk2 = Pack('gov.ifms.year-end-closing', 'ifms-year-end-closing', 'Year-end closing and annual accounts',
               'वर्षांत समापन और वार्षिक लेखे', 'IFMS',
               'March cuts from the profile (preliminary, supplementary I / II) as extra fiscal periods, statement of '
               'central transactions, Appropriation Accounts per grant from the ledger (original, supplementary, '
               're-appropriation, actuals, savings / excess) with explanatory notes, CAA signature, audit; Finance '
               'Accounts data; excess-grant regularisation input.',
               ['IFC-202', 'IFC-203', 'IFC-204', 'IFC-205', 'IFC-051', 'IFC-213', 'IFC-250', 'IFS-043', 'IFS-SK-004', 'GA-25'],
               connectors=CONFIG_CONNECTORS + [('accounts.render', 'a', 'G-AG', 'Render annual accounts')])
    p = pk2.proc('sangam-ifms-year-end-closing', 'Year-end closing', '', start={'materialFields': 'fiscalYear,closingCut'})
    s = p.root
    st = s.start('yc_start', 'Closing cut opened', form='ifms-year-end-closing/cut')
    p.forms.append(dict(key='ifms-year-end-closing/cut', name='Closing cut | समापन चरण', decision=None,
                        fields=['fiscalYear*', 'closingCut*', 'remarks'], doc=None))
    d = s.setv('yc_defaults', 'Configuration', defaults='closingCut=MARCH_PRELIM;paoSeat=PAO-1;caaSeat=SECY-1;'
               'executionConnector=accounts.render;executionStep=render;reconcileRequired=false;'
               'outputTemplate=annual-accounts-rendition;appealAllowed=false')
    e1, x1 = task(s, 'yc_compile', 'Compile the cut | चरण का संकलन', 'paoSeat', 'ifms-year-end-closing/compile',
                  ('compileDecision', ['compiled']), ['closingCut', 'remarks'], '10WD')
    appr = s.svc('yc_appr', 'Appropriation Accounts from the ledger', C['DOC'], {'template': 'appropriation-accounts'})
    e2, x2 = task(s, 'yc_sign', 'Sign Appropriation Accounts (CAA) | विनियोग लेखों पर हस्ताक्षर', 'caaSeat',
                  'ifms-year-end-closing/sign', ('signDecision', ['signed', 'returnBill']), ['dscSerial', 'remarks'], '10WD', bind='signed')
    ex = core(s, 'yc_render', 'Render (core execution)', 'execution')
    s.seq(st, d, e1)
    s.seq(x1, appr, e2)
    g = s.xgw('yc_signGw')
    s.flow(x2, g)
    s.flow(g, e1, "signDecision == 'returnBill'", 'returned')
    s.flow(g, ex, None, 'signed', default=True)
    # IFT-1 / IFT-2: the CAA's signature binds the approval (yc_sign), the rendition's outcome is checked, closure
    cl = core(s, 'yc_close', 'Rendition record and closure (core)', 'closure')
    rej = rejection(p, s, 'yc_rj')
    outcome(s, 'yc_exGw', 'executionOutcome', {'DONE': cl}, rej)
    s.flow(ex, 'yc_exGw')
    s.flow(cl, end_ok(p, s, 'yc_end'))
    seeds(pk2, 'PAO-OFFICE', PAO_SEATS, 'yc')


# ================================================================================================ scheme appraisal
def appraisal():
    pk = Pack('gov.ifms.scheme-appraisal', 'ifms-scheme-appraisal', 'Scheme / project appraisal and approval',
              'योजना / परियोजना मूल्यांकन और अनुमोदन', 'IFMS',
              'Appraisal forum and approval authority by total outlay (ladder DMN; thresholds are profile data: FA up to '
              '100 cr, SFC to 500 cr, EFC above; Secretary / Minister / Minister + FM / Cabinet), appraisal timeline with '
              'comments and final memo, committee meeting, approvals, Cabinet note above the top band; sunset with the '
              'Finance Commission cycle; outcome framework link.',
              ['IFC-080', 'IFC-081', 'IFC-082', 'IFC-083', 'IFC-053', 'IFC-054', 'IFC-076', 'IFC-084', 'GP-03', 'GP-06'] + SIDE,
              connectors=CONFIG_CONNECTORS)
    p = pk.proc('sangam-ifms-scheme-appraisal', 'Scheme appraisal', '', start={'materialFields': 'schemeName,totalOutlay'})
    s = p.root
    st = s.start('sa_start', 'Proposal (DPR / memo)', form='ifms-scheme-appraisal/proposal')
    p.forms.append(dict(key='ifms-scheme-appraisal/proposal', name='Scheme proposal | योजना प्रस्ताव', decision=None,
                        fields=['schemeName*', 'totalOutlay*', 'justification*', 'documents'], doc=None))
    d = s.setv('sa_defaults', 'Configuration', defaults='totalOutlay=0;amount=0;faSeat=FA-1;committeeSeats=FA-1,SECY-1;'
               'quorumRule=MAJORITY;committeeWindow=P10D;caseType=SCHEME;routingDecisionKey=ifms-scheme-approval;powersDecisionKey=ifms-scheme-powers;'
               'scrutinySeat=FA-1;outputTemplate=scheme-approval;appealAllowed=false;appraisalForum=FA')
    r = s.rule('sa_ladder', 'Appraisal forum and approval authority (DMN)', 'ifms-scheme-appraisal')
    amt = s.setv('sa_amount', 'Amount', values='amount=@totalOutlay')
    s.seq(st, d, r, amt)
    e1, x1 = task(s, 'sa_comments', 'Comments of DoE / NITI / ministries | टिप्पणियाँ', 'faSeat', 'ifms-scheme-appraisal/comments',
                  ('commentsDecision', ['forwardNext']), ['remarks*'], '20WD')
    s.flow(amt, e1)
    fg = s.xgw('sa_forumGw', 'Committee (SFC / EFC)?')
    s.flow(x1, fg)
    com = core(s, 'sa_committee', 'Appraisal committee (core)', 'committee')
    san = core(s, 'sa_sanction', 'Approval by the authority (core)', 'sanction')
    s.flow(fg, com, "appraisalForum != 'FA'", 'committee')
    s.flow(fg, san, None, 'FA appraisal', default=True)
    s.flow(com, san)
    rej = rejection(p, s, 'sa_rj')
    cl = core(s, 'sa_close', 'Approval order (core closure)', 'closure')
    outcome(s, 'sa_sanGw', 'sanctionOutcome', {'SANCTIONED': cl}, rej)
    s.flow(san, 'sa_sanGw')
    s.flow(cl, end_ok(p, s, 'sa_end'))
    s.side_exits('sa')
    # SL-102: bands, forums and authorities are the GOI profile appraisal.ladder (one source); the citations stay here
    ladder = _GOI_PROFILE['appraisal']['ladder']
    cites = ['OM 05-08-2016: up to 100 cr', 'OM 05-08-2016: 100-500 cr', 'OM 05-08-2016: 500-1000 cr',
             'OM 05-08-2016: above 1000 cr']
    if len(ladder) != len(cites) or any('upTo' not in b for b in ladder[:-1]) or 'upTo' in ladder[-1]:
        raise ValueError('GOI profile appraisal.ladder: expected 3 bands with upTo and an open top band, got ' + repr(ladder))
    if ladder[0]['approval'] != 'SECRETARY':
        raise ValueError('GOI profile appraisal.ladder: the first band is the Secretary power, got ' + repr(ladder[0]))
    secretary = profile_major(pk, ladder[0]['upTo'])
    pk.dmn('ifms-scheme-appraisal', 'Scheme appraisal ladder (DoE OM 05-08-2016)', 'FIRST',
           [('Total outlay (INR)', 'totalOutlay', 'money')],
           [('appraisalForum', 'Appraisal forum', 'string'), ('approvalAuthority', 'Approval authority', 'string'),
            ('ruleRef', 'Rule', 'string')],
           [(['<= ' + profile_major(pk, b['upTo']) if 'upTo' in b else '-'], [q(b['appraisal']), q(b['approval']), q(c)], '')
            for b, c in zip(ladder, cites)],
           doc='Thresholds mirror the GOI profile appraisal.ladder; a State loads its own ladder as a tenant override.')
    authority(pk, 'ifms-scheme-approval', [('<= ' + secretary, 'CAA', 'Secretary'), ('-', 'FA', 'routed to the authority of the ladder')], '')
    ifms_powers(pk, 'ifms-scheme-powers', 'SCHEME',
                [('CAA', int(secretary), 'Secretary approves schemes up to 100 cr (ladder ifms-scheme-appraisal)')],
                unverified='the corpus verifies the appraisal forum by outlay (IFC-080) but not the approval thresholds '
                           '(Secretary / Minister / FM / Cabinet are not modelled, IFMS-CENTRAL gap 7); confirm from DFPR '
                           'App. III and deploy it as a tenant DMN override')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'sa')


# ================================================================================================ audit para settlement
def audit():
    pk = Pack('gov.ifms.audit-para-settlement', 'ifms-audit-para-settlement', 'Audit para settlement (ATN / internal audit)',
              'लेखापरीक्षा पैरा निपटान (एटीएन / आंतरिक लेखापरीक्षा)', 'IFMS',
              'C&AG para / internal-audit objection / e-bill post-check finding: action taken note within the profile '
              'deadline (4 months [U]), FA vetting, submission (APMS adapter), settlement or further action; recoveries '
              'ordered are linked to the next bill.',
              ['IFC-113', 'IFC-215', 'IFC-216', 'IFC-217', 'IFC-218', 'IFC-219', 'IFC-220', 'IFC-221', 'IFC-109', 'GP-21'] + SIDE,
              connectors=CONFIG_CONNECTORS + [('audit.apms', 'b', 'G-CAG', 'Audit para monitoring system')])
    p = pk.proc('sangam-ifms-audit-para', 'Audit para / ATN', '', start={'materialFields': 'paraNo'})
    s = p.root
    st = s.start('ap_start', 'Para / objection received', form='ifms-audit-para-settlement/para')
    p.forms.append(dict(key='ifms-audit-para-settlement/para', name='Audit para | लेखापरीक्षा पैरा', decision=None,
                        fields=['paraNo*', 'remarks*', 'documents'], doc=None))
    d = s.setv('ap_defaults', 'Configuration', defaults='ownerSeat=HOO-1;faSeat=FA-1;executionConnector=audit.apms;'
               'executionStep=atn;reconcileRequired=false')
    e1, x1 = task(s, 'ap_atn', 'Prepare action taken note | की गई कार्रवाई टिप्पणी', 'ownerSeat', 'ifms-audit-para-settlement/atn',
                  ('atnDecision', ['forwardNext']), ['atnText*', 'documents'], '80WD')
    e2, x2 = task(s, 'ap_fa', 'FA vetting | वित्तीय सलाहकार द्वारा जाँच', 'faSeat', 'ifms-audit-para-settlement/fa',
                  ('faDecision', ['faConcur', 'faNotConcur']), ['remarks*'], '5WD', bind='faConcur')
    ex = core(s, 'ap_submit', 'Submit ATN (core execution)', 'execution')
    res = s.catch_msg('ap_result', 'Audit decision', 'sangam.ifms.paraDecision')
    e3, x3 = task(s, 'ap_close', 'Record audit decision | लेखापरीक्षा निर्णय दर्ज करें', 'ownerSeat',
                  'ifms-audit-para-settlement/decision', ('paraDecision', ['settlePara', 'furtherAction']), ['remarks'], '5WD')
    s.seq(st, d, e1)
    s.seq(x1, e2)
    g = s.xgw('ap_faGw')
    s.flow(x2, g)
    s.flow(g, e1, "faDecision == 'faNotConcur'", 'revise')
    s.flow(g, ex, None, 'vetted', default=True)
    # IFT-1: FA concurrence binds the approval (ap_fa); the ATN goes on to wait for the audit decision only when submitted
    rej = rejection(p, s, 'ap_rj')
    outcome(s, 'ap_exGw', 'executionOutcome', {'DONE': res}, rej)
    s.flow(ex, 'ap_exGw')
    s.flow(res, e3)
    g2 = s.xgw('ap_decGw')
    s.flow(x3, g2)
    s.flow(g2, e1, "paraDecision == 'furtherAction'", 'further action')
    s.flow(g2, end_ok(p, s, 'ap_end', 'Settled'), None, 'settled', default=True)
    s.side_exits('ap')
    seeds(pk, 'PAO-OFFICE', PAO_SEATS, 'ap')


def build():
    pao_chain()
    bill()
    allocation()
    reappropriation()
    formulation()
    supplementary()
    surrender()
    gia_uc()
    sna_sparsh()
    receipts()
    gpf_advances()
    accounts()
    appraisal()
    audit()
