param([string]$Tag = "391-and-after")
# One lock hold, H2 only: (1) decision 391 before-fix proof with the HEAD table, (2) after-fix run of all
# uncommitted fixes' unit tests (packs 391, security sysvis/quota, registry, server unit tests named below).
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:TZ = "UTC"
$dir = "D:\GITHUB  Project\sangam-handoff\2026-11-16"
$stamp = Get-Date -Format yyyyMMdd-HHmmss
$before = "$dir\r7-it-unit-391-before-$stamp.log"
$after = "$dir\r7-it-unit-$Tag-$stamp.log"
$dmn = "D:\sgw\r7-it\sangam\sangam-packs\src\main\resources\packs\core\sangam-core-powers.dmn"
$fixed = "D:\sgw\r7-it-run\sangam-core-powers.dmn.fixed"
Set-Location D:\sgw\r7-it\sangam
python $lock acquire customwf-r7-it "r7-it H2 unit tests: decision 391 before/after + all uncommitted fixes"
try {
  [IO.File]::WriteAllBytes($fixed, [IO.File]::ReadAllBytes($dmn))
  $head = (& git -C D:\sgw\r7-it show "HEAD:sangam/sangam-packs/src/main/resources/packs/core/sangam-core-powers.dmn") -join "`n"
  [IO.File]::WriteAllText($dmn, $head + "`n")
  (Get-Item $dmn).LastWriteTime = Get-Date
  "CMD (before, HEAD table): clean test -pl sangam-packs -am -Dtest=CorePowersControllingLeaveTest" | Out-File $before -Encoding utf8
  & .\mvnw.cmd -B -ntp -o clean test -pl sangam-packs -am "-Dtest=CorePowersControllingLeaveTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Duser.timezone=UTC" 2>&1 | Out-File $before -Append -Encoding utf8
  "EXIT: $LASTEXITCODE" | Out-File $before -Append -Encoding utf8
} finally {
  [IO.File]::WriteAllBytes($dmn, [IO.File]::ReadAllBytes($fixed))
  (Get-Item $dmn).LastWriteTime = Get-Date
}
try {
  $t = "CorePowersControllingLeaveTest,org/sangam/security/**/*,org/sangam/registry/**/*,RegistryCustodyVaultH2Test,DialectNowPlusMillisH2Test,EngineVariablesThroughTypedVariablesTest,CallerVariableWritePathsTest"
  "CMD (after): clean test -pl sangam-packs,sangam-security,sangam-registry,sangam-server -am -Dtest=$t" | Out-File $after -Encoding utf8
  & .\mvnw.cmd -B -ntp -o clean test -pl sangam-packs,sangam-security,sangam-registry,sangam-server -am "-Dtest=$t" "-Dsurefire.failIfNoSpecifiedTests=false" "-Duser.timezone=UTC" 2>&1 | Out-File $after -Append -Encoding utf8
  "EXIT: $LASTEXITCODE" | Out-File $after -Append -Encoding utf8
} finally {
  python $lock release customwf-r7-it
}
"BEFORE: $before"
Select-String -Path $before -Pattern 'Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+|<<< FAIL|^EXIT' | % { $_.Line }
"AFTER: $after"
Select-String -Path $after -Pattern 'Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+$|<<< FAIL|ERROR\]|^EXIT' | Select -First 40 | % { $_.Line }
