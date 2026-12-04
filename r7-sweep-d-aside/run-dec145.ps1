param([ValidateSet('before','after')][string]$Mode)
$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$owner = 'customwf-r7-sweep-d'
$root = 'D:\sgw\r7-sweep-d\sangam'
$aside = 'D:\sgw\r7-sweep-d-aside\fixed'
$log = "D:\GITHUB  Project\sangam-handoff\2026-11-16\r7-sweep-d-$Mode.log"
$files = Get-ChildItem -Recurse -File $aside | ForEach-Object { $_.FullName.Substring($aside.Length + 1) }
Set-Location $root
python $lock acquire $owner "DEC-145 $Mode run (engine, flowable-ports, server H2 tests)"
if ($LASTEXITCODE -ne 0) { throw "lock acquire failed" }
try {
    if ($Mode -eq 'before') {
        foreach ($f in $files) {
            if ($f -like '*ConnectorTenants.java') { Remove-Item $f -Force }
            else { git checkout HEAD -- $f }
        }
        "BEFORE-FIX: main sources reverted to HEAD in place; new tests present" | Out-File $log -Encoding utf8
        git status --short | Out-File $log -Append -Encoding utf8
    } else {
        "AFTER-FIX: DEC-145 sources" | Out-File $log -Encoding utf8
        git status --short | Out-File $log -Append -Encoding utf8
    }
    $tests = 'ConnectorTenantSourceH2Test,ConnectorDelegateAuditDeadlockH2Test,CallerVariableWritePathsTest,FlowableWorkerCompatTest,WorkPropertiesH2Test,WorkCompleteAcknowledgementH2Test'
    & .\mvnw.cmd -B -ntp -o -pl sangam-engine,sangam-flowable-ports,sangam-server -am "-Dsangam.target=target-r7sw-d" "-Duser.timezone=UTC" "-Dsangam.db=h2" -DskipITs "-Dsangam.it.skip=true" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=$tests" verify 2>&1 | Out-File $log -Append -Encoding utf8
    "MAVEN EXIT $LASTEXITCODE" | Out-File $log -Append -Encoding utf8
} finally {
    if ($Mode -eq 'before') {
        foreach ($f in $files) { Copy-Item (Join-Path $aside $f) $f -Force }
        "RESTORED fixed sources" | Out-File $log -Append -Encoding utf8
    }
    python $lock release $owner
}
