# R7-ui server chain in holds of at most about 30 minutes each (coordinator 2026-11-16): A after-fix tests,
# B before-fix proofs (revert in place to HEAD, run, restore in finally), C F5 proof + Java SDK tests, D server jar.
# Each hold acquires and releases the heavy lock on its own. No git write command.
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$run = 'D:\sgw\r7ui-run\chain2'
$root = 'D:\sgw\r7-ui\sangam'
$f1 = 'C:\Users\LOKEND~2\AppData\Local\Temp\claude\5cef910d4d286f64\898f1ff7-0dcc-4d95-b425-830a9a5ead44\scratchpad\f1'
New-Item -ItemType Directory -Force $run | Out-Null

function Note([string]$t) { "$(Get-Date -Format o) $t" | Out-File -Append "$run\status.txt" }

function Mvn([string]$Log, [string[]]$MvnArgs) {
  Set-Location $root
  & .\mvnw.cmd -B -ntp -o @MvnArgs "-Dsangam.target=target-r7ui" "-Duser.timezone=UTC" *> $Log
  $code = $LASTEXITCODE
  "EXIT $code" | Out-File -Append $Log
  Note "$(Split-Path -Leaf $Log) EXIT $code"
}

function Hold([string]$What, [scriptblock]$Body) {
  Note "WAITING $What"
  python $lock acquire customwf-r7-ui "R7-ui $What"
  if ($LASTEXITCODE -ne 0) { Note "LOCK FAILED $What"; return }
  Note "LOCK HELD $What"
  try { & $Body } finally { python $lock release customwf-r7-ui; Note "RELEASED $What" }
}

function Proof([string]$Name, [string[]]$Files, [string]$Tests, [string]$Pl, [hashtable]$Swap = @{}) {
  $bak = Join-Path $run "bak-$Name"
  if (Test-Path $bak) { Remove-Item -Recurse -Force $bak }
  try {
    foreach ($f in $Files) {
      $dst = Join-Path $bak $f
      New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
      Copy-Item (Join-Path $root $f) $dst
      $target = Join-Path $root $f
      cmd /c "git -C `"$root`" show `"HEAD:sangam/$f`" > `"$target`""
      if ($LASTEXITCODE -ne 0) { throw "git show failed for $f" }
      (Get-Item $target).LastWriteTime = Get-Date
    }
    foreach ($k in $Swap.Keys) {
      $dst = Join-Path $bak "swap-$($k -replace '[\\/]', '_')"
      Copy-Item (Join-Path $root $k) $dst
      Copy-Item $Swap[$k] (Join-Path $root $k) -Force
    }
    Note "REVERTED $Name ($($Files.Count) files)"
    Mvn "$run\proof-$Name.log" @('-pl', $Pl, '-am', 'test', "-Dtest=$Tests", '-Dsurefire.failIfNoSpecifiedTests=false')
  } finally {
    foreach ($f in $Files) {
      $src = Join-Path $bak $f
      if (Test-Path $src) { Copy-Item $src (Join-Path $root $f) -Force; (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date }
    }
    foreach ($k in $Swap.Keys) {
      $src = Join-Path $bak "swap-$($k -replace '[\\/]', '_')"
      if (Test-Path $src) { Copy-Item $src (Join-Path $root $k) -Force; (Get-Item (Join-Path $root $k)).LastWriteTime = Get-Date }
    }
    Note "RESTORED $Name"
  }
}

# A. after-fix: every new or changed server test
Hold 'A after-fix server tests' {
  $after = 'OpenApiCompatibilityTest,DerivedRouteMediaTypeTest,RequestBodyContractTest,TenantCustomFieldControllerTest,ExternalPolicyFilterTest,WorkStepJournalH2Test,WorkCallProblemsVectorH2Test,ProcessDefinitionCountsH2Test,SlashValueRoutesH2Test,MessageCorrelateByInstanceH2Test,SecurityAdminBridgePolicyValidationH2Test,RequestValidationSweepH2Test,TaskUserWorkspaceH2Test,TypedVariables*Test,McpServer*Test'
  Mvn "$run\after.log" @('-pl', 'sangam-server,sangam-ai,sangam-ops', '-am', 'test', "-Dtest=$after", '-Dsurefire.failIfNoSpecifiedTests=false')
}

# B. one before-fix run for every fix whose test compiles against the pre-fix code (HTTP-level and same-API tests):
# UI-DEMO-1 and S9 (controllers and the pre-S9 contract), S7, S5, S8 and S15
Hold 'B before-fix proofs (UI-DEMO-1, S9, S7, S5, S8, S15)' {
  Proof 'combined' @(
    'sangam-rest/src/main/java/org/sangam/rest/modules/cases/CaseFileController.java',
    'sangam-rest/src/main/java/org/sangam/rest/modules/config/ConfigController.java',
    'sangam-rest/src/main/java/org/sangam/rest/modules/ledger/LedgerController.java',
    'sangam-rest/src/main/java/org/sangam/rest/modules/registry/web/RegistryController.java',
    'sangam-rest/src/main/java/org/sangam/rest/web/AuditExportController.java',
    'sangam-rest/src/main/java/org/sangam/rest/web/DeploymentController.java',
    'sangam-rest/src/main/java/org/sangam/rest/web/EventFormController.java',
    'sangam-rest/src/main/java/org/sangam/rest/web/HistoryAuditController.java',
    'sangam-rest/src/main/java/org/sangam/rest/web/TenantCustomFieldController.java',
    'sangam-rest/src/main/java/org/sangam/rest/web/WorkStepController.java',
    'sangam-server/src/main/java/org/sangam/server/bridge/SecurityAdminBridge.java',
    'sangam-rest/src/main/java/org/sangam/rest/modules/resources/RosterController.java',
    'sangam-rest-core/src/main/java/org/sangam/rest/support/TypedVariables.java',
    'sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/OperatonWorkspaceAdapter.java') `
    'SlashValueRoutesH2Test,DerivedRouteMediaTypeTest,SecurityAdminBridgePolicyValidationH2Test,RequestValidationSweepH2Test,TypedVariablesInvalidValueTest,TaskUserWorkspaceH2Test' `
    'sangam-server' @{ 'sangam-rest/api/sangam-api.yaml' = "$f1\api-before-s9.yaml" }
}

# C. F5 (its test reads the new ProcessDefinition fields, so it is reverted on its own) and the Java SDK tests
Hold 'C F5 before-fix proof and Java SDK tests' {
  Proof 'f5' @(
    'sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/OperatonProcessAdapter.java',
    'sangam-rest-core/src/main/java/org/sangam/rest/port/ProcessPort.java') 'ProcessDefinitionCountsH2Test' 'sangam-server'
  Mvn "$run\sdkjava.log" @('-pl', 'sdks/java', '-am', 'test')
}

# D. the server jar for the sweep re-run, tests skipped
Hold 'D server jar (tests skipped)' {
  Mvn "$run\package.log" @('-pl', 'sangam-server', '-am', 'package', '-DskipTests')
}
Note "CHAIN DONE"
