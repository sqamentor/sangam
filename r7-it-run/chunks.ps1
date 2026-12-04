param([string]$Lane, [string]$Only = "")
# One lock hold per chunk (run-db.ps1 acquires and releases), so each hold stays near or under 30 minutes.
$chunks = [ordered]@{
  "A-contracts" = "AuditChainIT,AuthorizationPolicyIT,DialectSchemaIT,E4IdempotencyIT,E5OutboxInboxIT,E7DeleteIT,IdempotencyStoreIT,InboxIT,OperationLedgerIT,OutboxRelayIT,TenantQuotaIT,TombstonesIT,UtcConversionVendorIT,WebhookRelayIT,WorkApiLedgerIT,UnverifiedPaymentVendorIT,NullBindDialectIT,ExplicitOnlyPermissionDialectIT,MysqlUtf8mb4PatchIT,ServerStartsIT,NowPlusMillisDialectIT"
  "B-engine" = "E1CorpusCoverageIT,E10PlatformFitIT,E11GapSetIT,E8DstTimerIT,DecimalVariableIT,FetchLockVerificationIT,FlowableMigrationStoreIT,FwtWorkerCompatIT,MultiInstanceCompensationIT,E46ConformanceIT,IfmsPacksIT,E3LeaseIT"
  "B2-e2" = "E2AuthorizationIT"
  "C-e16a" = "E16aPatternsIT"
  "D-e16bc" = "E16bPatternsIT,E16cPatternIT"
  "E-e17" = "E17aDomainsIT,E17bDomainIT,E17cDomainIT"
  "F-platform" = "CrossTenantIsolationIT,PlugAndPlayIT,T08PoisonOutboxIT,T35RestoreIT,ScimAcceptanceIT,TScaleLoadIT"
}
foreach ($k in $chunks.Keys) {
  if ($Only -and ($Only -split "," -notcontains $k)) { continue }
  & D:\sgw\r7-it-run\run-db.ps1 -Lane $Lane -Tag $k -Extra "-pl sangam-server -am -Dit.test=$($chunks[$k]) -Dfailsafe.failIfNoSpecifiedTests=false"
  $f = Get-ChildItem "D:\GITHUB  Project\sangam-handoff\2026-11-16" -Filter "r7-it-$Lane-$k-*.log" | sort LastWriteTime | select -Last 1
  $dst = "D:\GITHUB  Project\sangam-handoff\2026-11-16\r7-it-$Lane-$k-failsafe-reports"
  Copy-Item D:\sgw\r7-it\sangam\sangam-server\target-it\failsafe-reports $dst -Recurse -Force -ErrorAction SilentlyContinue
}
