# SEAT-LEFTOVERS: turns the validated working tree into one commit pair per register item (fail-first test commit,
# then fix commit). Files shared by several items are committed in intermediate versions built from the final text
# by taking out the parts of later items; the working tree is never changed. Run once, from a clean index.
$ErrorActionPreference = 'Stop'
Set-Location D:\sgw\seat-left
$BASE = '42439c36'
$trailer = "`n`nCo-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>"
$T = 'sangam/sangam-server/src/test/java/org/sangam/server'
$M = 'sangam/sangam-server/src/main/java/org/sangam/server'
$WS = 'sangam/sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/OperatonWorkspaceAdapter.java'
$PS1 = 'sangam/sangam-security/src/main/java/org/sangam/security/org/PostingService.java'
$SW = "$M/config/SecurityWiring.java"

function Lf([string]$s) { return $s -replace "`r`n", "`n" }
function Final([string]$path) { return Lf ([IO.File]::ReadAllText((Join-Path (Get-Location) $path))) }
function Base([string]$path) {
    $tmp = Join-Path $env:TEMP ("seat-left-base-" + [Guid]::NewGuid().ToString('N'))
    cmd /c "git show ${BASE}:$path > `"$tmp`""
    $text = Lf ([IO.File]::ReadAllText($tmp))
    Remove-Item $tmp
    return $text
}
function Need([string]$text, [string]$part, [string]$what) { if (-not $text.Contains($part)) { throw "marker not found: $what" } }
function Between([string]$text, [string]$from, [string]$to, [string]$what) {
    Need $text $from "$what (from)"; Need $text $to "$what (to)"
    $a = $text.IndexOf($from); $b = $text.IndexOf($to, $a)
    return $text.Substring($a, $b - $a)
}
function Stage-Text([string]$path, [string]$text) {
    $tmp = Join-Path $env:TEMP ("seat-left-" + [Guid]::NewGuid().ToString('N'))
    [IO.File]::WriteAllText($tmp, $text, (New-Object Text.UTF8Encoding($false)))
    $sha = (git hash-object -w --path $path $tmp).Trim()
    Remove-Item $tmp
    git update-index --add --cacheinfo "100644,$sha,$path"
    if ($LASTEXITCODE -ne 0) { throw "update-index failed for $path" }
}
function Commit([string]$message) {
    git commit -q -m ($message + $trailer)
    if ($LASTEXITCODE -ne 0) { throw "commit failed: $message" }
    Write-Output ((git log --oneline -1) -join '')
}

if ((git diff --cached --name-only) -ne $null) { throw 'the index is not clean' }

# ---------------------------------------------------------------- intermediate versions
$wsFinal = Final $WS
$wsLeaveNew = "        // AJ-04 step 5, S14: a request, pending until another person decides it (POST /admin/assignments/{id}/approve)`n        AdminPort.Assignment created = admin.requestLeaveSubstitute(ctx, new AdminPort.Assignment(null, ctx.tenantId(),"
$wsLeaveOld = "        AdminPort.Assignment created = admin.createAssignment(ctx, new AdminPort.Assignment(null, ctx.tenantId(),"
Need $wsFinal $wsLeaveNew 'workspace adapter: leave request line'
$wsV1 = $wsFinal.Replace($wsLeaveNew, $wsLeaveOld)

$psFinal = Final $PS1
$psBase = Base $PS1
$mLeave = "    /** A leave row with what a decision needs"
$mHolder = "    /**`n     * The person whose regular posting to the seat is in force"
$mExpire = "    /**`n     * Sweeper: emits"
$mQueries = "    // ------------------------------------------------------------------ queries (SeatDirectory)"
$leaveBlock = Between $psFinal $mLeave $mHolder 'posting service: leave block'
$holderBlock = Between $psFinal $mHolder $mExpire 'posting service: holder block'
$expireFinal = Between $psFinal $mExpire $mQueries 'posting service: expire block'
$expireBase = Between $psBase $mExpire $mQueries 'posting service base: expire block'
$pre = $psFinal.Substring(0, $psFinal.IndexOf($mLeave))
$post = $psFinal.Substring($psFinal.IndexOf($mQueries))
if (($pre + $expireBase + $post) -ne $psBase) { throw 'posting service: base cannot be rebuilt from the final text' }
$psV1 = $pre + $holderBlock + $expireBase + $post
$psV2 = $pre + $leaveBlock + $holderBlock + $expireBase + $post
if (($pre + $leaveBlock + $holderBlock + $expireFinal + $post) -ne $psFinal) { throw 'posting service: final cannot be rebuilt' }

$swFinal = Final $SW
$swBase = Base $SW
$swScheduler = Between $swFinal "    /**`n     * Register E-31(b): the timer at valid-to" "    @Bean`n    public SangamSecurityEnginePlugin" 'security wiring: scheduler bean'
$swV3 = $swFinal.Replace($swScheduler, '')
$swDenialNew = "                        ProductionEnvironment.developmentDefaultsAllowed(env)),`n                // E-32(g): a seat refused by the token's seats claim is written to the audit trail too`n                new org.sangam.server.bridge.SeatDenialAudit(sangamProductTransactions, security));"
$swDenialOld = "                        ProductionEnvironment.developmentDefaultsAllowed(env)));"
Need $swV3 $swDenialNew 'security wiring: seat denial argument'
$swV2 = $swV3.Replace($swDenialNew, $swDenialOld)
$swAuditNew = "        return new SecurityIdentityAdminBridge(security, tx, fallback, props, audit);"
$swAuditOld = "        return new SecurityIdentityAdminBridge(security, tx, fallback, props);"
Need $swV2 $swAuditNew 'security wiring: audit argument'
$swV1 = $swV2.Replace($swAuditNew, $swAuditOld)
$swHoldersNew = "`n                // E-32(c), E-31(a): the officer acted for and the holder of a substitute seat, without the admin directory`n                w.setSeatHolders(new org.sangam.server.bridge.SeatHolderDirectory(security, tx));"
Need $swV1 $swHoldersNew 'security wiring: seat holders'
if ($swV1.Replace($swHoldersNew, '') -ne $swBase) { throw 'security wiring: base cannot be rebuilt from the final text' }

# ---------------------------------------------------------------- E-32(c)
git add "$T/deploy/SeatLeftoversHarness.java" "$T/deploy/ActedForHolderNameAgainstServerTest.java"
Commit @'
SEAT-LEFTOVERS E-32(c), fail-first: GET /me names the officer whose seat the caller acts for

NEW SeatLeftoversHarness (the server of the seat tests: demo fragment settings, production mode, H2, tokens
without a seats claim; seats, persons and postings over REST) and ActedForHolderNameAgainstServerTest (4).
Red on 42439c36 (local H2, checkout D:\sgw\seat-left-red, red-1.log): 4 tests, 2 failures
(actingForPersonName is null for the leave substitute, with and without a display name of the officer on leave).
'@
Stage-Text $WS $wsV1
Stage-Text $PS1 $psV1
Stage-Text $SW $swV1
git add "$M/bridge/SeatHolderDirectory.java" sangam/sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/WorkspaceSeatHolders.java
Commit @'
SEAT-LEFTOVERS E-32(c): GET /me names the acted-for officer from the seat directory, not from the administrators' posting list

- OperatonWorkspaceAdapter: NEW hook setSeatHolders (the substantive holder of a seat: person id and display
  name). seats() asks it for the caller's own acting holdings only; the display name, else the person id, is
  actingForPersonName; a vacant seat names nobody. Unbound: the admin port as before. The substitute seat of a
  leave request is resolved through the same hook.
- NEW WorkspaceSeatHolders (sangam-rest-core): the adapter's seat lookups (own holdings, a seat's assignments,
  its substantive holder) moved out of OperatonWorkspaceAdapter unchanged, with the new hook; the adapter is at
  788 lines (class-size gate M-098: 800).
- PostingService.regularHolderAt: the person whose regular posting to the seat is in force, on leave or not.
- NEW bridge SeatHolderDirectory (PostingService.regularHolderAt at database time, PersonService.find for the
  name), bound in SecurityWiring next to OwnSeatHoldings. SecurityDirectoryService.postings (READ on POSTING)
  is not used and stays closed to an officer (asserted).
'@

# ---------------------------------------------------------------- E-31(a)
git add "$T/deploy/LeaveOverRestAgainstServerTest.java"
Commit @'
SEAT-LEFTOVERS E-31(a), fail-first: leave with a substitute over REST (administrator records; officer requests, another approves)

NEW LeaveOverRestAgainstServerTest (7). Red on 42439c36 (red-1.log): 7 tests, 5 failures:
POST /admin/assignments LEAVE_SUBSTITUTE by an administrator for another officer = 422 SOD_VIOLATION;
POST /me/leave-requests by an officer = 403 ACTION_NOT_PERMITTED (ADMIN on POSTING), by an administrator =
422 SOD_VIOLATION, with substituteSeatId = 422 SUBSTITUTE_UNKNOWN. The two that pass are controls that stay:
an administrator recording his own leave is 422 SOD_VIOLATION; a request for a seat held by another is 403.
'@
Stage-Text $WS $wsFinal
Stage-Text $PS1 $psV2
Stage-Text $SW $swV2
git add sangam/sangam-rest-core/src/main/java/org/sangam/rest/port/AdminPort.java sangam/sangam-security-bridge/src/main/java/org/sangam/server/bridge/SecurityAdminBridge.java "$M/bridge/SecurityIdentityAdminBridge.java"
Commit @'
SEAT-LEFTOVERS E-31(a): leave with a substitute works over REST as AJ-04 step 5 describes; a real four-eyes violation stays refused

Root cause: SecurityAdminBridge passed the caller as the requester AND as the approver of the leave, which
PostingService.recordLeave refuses, so no administrator could record a leave; an officer's own request went
the same way and needed the posting admin right.
- POST /admin/assignments kind LEAVE_SUBSTITUTE (A03): the officer on leave (substantive holder of the seat) is
  the requester, the administrator the approver. An administrator recording a leave of his own seat is still
  422 SOD_VIOLATION.
- POST /me/leave-requests (S14): AdminPort gets ONE default method requestLeaveSubstitute (default =
  createAssignment, so the default adapter is unchanged). On sangam-security it stores a REQUESTED leave of the
  caller (PostingService.requestLeave; SEC_LEAVE.status, no table change; every reader acts on APPROVED rows
  only), so nothing takes effect.
- POST /admin/assignments/{id}/approve and /reject: SecurityIdentityAdminBridge decides a requested leave
  (PostingService.decideLeave): posting admin right, approver neither the requester nor the officer on leave
  (422 SOD_VIOLATION), decided once (409 INVALID_TRANSITION); approval makes the leave effective as recordLeave
  does (policy version, LEAVE_RECORDED, substitute postings); the decision is recorded as the default adapter
  records it (ASSIGNMENT_APPROVED / ASSIGNMENT_REJECTED with the reason). Any other id: the default adapter.
- GET /admin/assignments/{id} finds the leave by the id the answers gave.
No REST path, body or response shape changes; the contract already describes the pending request and the
four-eyes decision.
'@

# ---------------------------------------------------------------- E-32(f)
git add "$T/deploy/SeatDraftOwnerAgainstServerTest.java"
Commit @'
SEAT-LEFTOVERS E-32(f), fail-first: a draft written while acting for a seat belongs to that seat

NEW SeatDraftOwnerAgainstServerTest (2). Red on 42439c36 (red-1.log): 2 tests, 1 failure: under the header pair
(X-Sangam-Seat = own seat, X-Sangam-Acting-For-Seat = the seat acted for) the draft of a task of the acted-for
seat is owned by the own seat (expected SEAT DR-AC, was SEAT DR-OWN). The control (own seat) passes.
'@
git add sangam/sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/OperatonFormAdapter.java
Commit @'
SEAT-LEFTOVERS E-32(f): a SEAT draft belongs to the seat the caller acts in (X.2.5.8 rule 3)

OperatonFormAdapter: the owner seat of a SEAT draft, the seat its list is read for and the visibility check use
RequestContext.effectiveSeatId() (the acted-for seat when one is named, else the seat), as the task list does
since E-24. A draft written while acting for a seat is found by that seat's next holder, attributed to its
writer (T77); under the own seat alone it is not listed.
'@

# ---------------------------------------------------------------- E-32(g)
git add "$T/deploy/SeatsClaimRefusalAuditAgainstServerTest.java"
Commit @'
SEAT-LEFTOVERS E-32(g), fail-first: a seat refused by the token's seats claim is written as AUTH_DENIED

NEW SeatsClaimRefusalAuditAgainstServerTest (2). Red on 42439c36 (red-1.log): 2 tests, 1 failure: the refusal
by PrincipalAttributeFilter answers 403 SEAT_NOT_HELD and writes no AUTH_DENIED (expected 1, was 0).
'@
Stage-Text $SW $swV3
git add "$M/security/PrincipalAttributeFilter.java" "$M/bridge/SeatDenialAudit.java" "$M/bridge/SecurityChainContributions.java" "$M/bridge/SecurityIdentityFilter.java" "$M/config/SecurityConfig.java"
Commit @'
SEAT-LEFTOVERS E-32(g): the token seats-claim refusal writes AUTH_DENIED like every other refused seat

- NEW bridge SeatDenialAudit: the one writer of AUTH_DENIED for a refused seat context (payload unchanged:
  action, seat_id, acted_for_seat_id, person_id, outcome, reason SEAT_NOT_HELD; denial chain of sec:<tenant>).
  SecurityIdentityFilter uses it.
- PrincipalAttributeFilter: optional SeatRefusal callback (new constructor overload; the two existing
  constructors are kept), called before the 403 of a seat the token's seats claim does not name.
- SecurityChainContributions: third component seatRefusal (the 2-argument constructor is kept); SecurityWiring
  binds SeatDenialAudit, SecurityConfig hands it to PrincipalAttributeFilter when the security module is on.
  Without the module (development) there is no audit trail to write to and nothing changes.
'@

# ---------------------------------------------------------------- E-31(b)
git add "$T/deploy/SubstituteValidToAgainstServerTest.java"
Commit @'
SEAT-LEFTOVERS E-31(b), fail-first: after valid-to the substitute is refused and DELEGATION_EXPIRED is written

NEW SubstituteValidToAgainstServerTest (1). The 'delegate' of SANGAM.md J-P1-E06 is the holder of an acting
posting (additional charge, leave substitute). Acting within the dates and the refusal after valid-to hold on
42439c36; red there (red-1.log): 1 test, 1 failure: no DELEGATION_EXPIRED is ever written (expected 1, was 0;
PostingService.expireDue has no caller).
'@
Stage-Text $PS1 $psFinal
Stage-Text $SW $swFinal
git add "$M/bridge/PostingExpiryScheduler.java" "$T/bridge/PostingLeaveAndExpiryH2Test.java"
Commit @'
SEAT-LEFTOVERS E-31(b): the timer at valid-to of an acting posting writes DELEGATION_EXPIRED, once

- NEW bridge PostingExpiryScheduler, bean in SecurityWiring: every sangam.security.posting-expiry-interval
  (NEW key, default PT1M) it runs PostingService.expireDue for every tenant with an ended acting posting.
- PostingService.expireDue: only the sweep that flips expiry_notified writes the event (two nodes may sweep
  at one time; no leader needed); NEW expireDue(Connection) over all tenants.
- The authority never depends on the timer: the seat is refused from valid-to on by the K7 check of every
  request (unchanged, asserted).
- NEW PostingLeaveAndExpiryH2Test (5): PostingService without a server: request/decide leave (pending has no
  effect, requester cannot approve, decided once, rejection, refusals, other tenant), regularHolderAt,
  expireDue (once, per tenant, not for a regular posting or a charge in force).
'@

# ---------------------------------------------------------------- E-31(e)
git add "$T/deploy/ApiTokenSeatAgainstServerTest.java"
Commit @'
SEAT-LEFTOVERS E-31(e), fail-first: an API token is offered no seat

NEW ApiTokenSeatAgainstServerTest (1). An API token holds no seat and a seat header from one is refused and
audited (holds on 42439c36). Red there (red-2.log): GET /me with the API token offers the owner's seats, each of
which the server then refuses.
'@
git add "$M/bridge/OwnSeatHoldings.java"
Commit @'
SEAT-LEFTOVERS E-31(e): GET /me offers an API token no seat

OwnSeatHoldings answers no seat for an API-token identity (authMethod API_KEY): SecurityIdentityFilter refuses
every seat header from one, and what GET /me offers must be what is accepted when it is sent back (S02).
'@

# ---------------------------------------------------------------- facts and documentation
git add "$T/deploy/SeatFactsAgainstServerTest.java" "$T/security/StartWithoutSecurityModuleFactsH2Test.java" sangam/sangam-server/README.md
Commit @'
SEAT-LEFTOVERS E-31(d), E-32(a)(b)(e): measured facts for the open points; README for the changed seat behaviour

- NEW SeatFactsAgainstServerTest (2): what each inbox section lists and counts under the own seat and under the
  acting pair (GET /tasks ignores section; lists and counts disagree), and the cost of 1000 refused requests
  (one AUTH_DENIED each). Lines 'SEAT-LEFT | ... | INFO'. These wait for a decision (sync board REQUESTs of
  2026-11-21); no product change.
- NEW StartWithoutSecurityModuleFactsH2Test (1): the development start without the security module and with the
  ops module on; passes when it starts or when it fails for the one known reason (OpsWiring.sangamSecretAdmin
  needs the security module's FieldEncryptor).
- sangam-server/README.md: acted-for officer name, seat drafts, AUTH_DENIED for a seats-claim refusal, expiry of
  acting postings, leave with a substitute.
'@
git status --short
git log --oneline "$BASE..HEAD"
