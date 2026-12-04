#!/bin/bash
# $1 = label (red|green), runs the lane's tests under the shared heavy lock.
# NOT to be run before the integrator sends UNFREEZE (EV-M-1008); HEAVY_LOCK is the path from that message.
LOCK="${HEAVY_LOCK:?set HEAVY_LOCK to the lock path from the integrator UNFREEZE message}"
OUT="/d/sgw/onboard-tenant-evidence/local-$1.log"

# no lock, no build; and nothing is released that was not acquired
python -I "$LOCK" acquire customwf-onboard-tenant "onboard-tenant $1: mvnw -o -pl sangam-onboarding,sangam-server -am test (3 test classes)" || exit 2
trap 'python -I "$LOCK" release customwf-onboard-tenant' EXIT

cd /d/sgw/onboard-tenant/sangam || exit 2
git log --oneline -1 > "$OUT"
cmd //c "D:/sgw/onboard-tenant/sangam/mvnw.cmd" -o -B -pl sangam-onboarding,sangam-server -am test \
  -Dtest="${2:-OnboardingPacksTargetTenantH2Test,OnboardingPacksAuditTest,OnboardingMakerScopeTest}" \
  -Dsurefire.failIfNoSpecifiedTests=false -DfailIfNoTests=false -Djacoco.skip=true -Dmaven.test.failure.ignore=true >> "$OUT" 2>&1
rc=$?
echo "exit=$rc" >> "$OUT"
exit $rc
