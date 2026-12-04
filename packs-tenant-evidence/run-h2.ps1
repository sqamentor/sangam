# PACKS-TENANT (E-25): one targeted Maven run on H2 under the shared heavy lock.
#   pwsh -File run-h2.ps1 -Tests "<surefire -Dtest value>" -Log <name> [-What "<lock note>"]
param([Parameter(Mandatory)][string]$Tests, [Parameter(Mandatory)][string]$Log, [string]$What = "packs-tenant E-25 targeted mvn", [string]$Root = "D:\sgw\packs-tenant")
$ErrorActionPreference = 'Continue'
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$owner = "customwf-packs-tenant"
$evidence = "D:\sgw\packs-tenant-evidence"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
python -I $lock acquire $owner "$What ($Tests)"
if ($LASTEXITCODE -ne 0) { Write-Output "LOCK NOT ACQUIRED"; exit 2 }
try {
    Set-Location "$Root\sangam"
    $out = Join-Path $evidence "$Log.log"
    & .\mvnw.cmd -B -ntp -o -pl sangam-server -am "-Dsangam.target=target-x" "-Duser.timezone=UTC" "-Dsangam.db=h2" -DskipITs "-Dsangam.it.skip=true" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=$Tests" verify *> $out
    $code = $LASTEXITCODE
    Write-Output "MAVEN EXIT $code"
    Get-ChildItem "$Root\sangam\sangam-server\target-x\surefire-reports" -Filter "TEST-*.xml" -ErrorAction SilentlyContinue | ForEach-Object {
        Copy-Item $_.FullName (Join-Path $evidence ("$Log-" + $_.Name)) -Force
        $h = (Select-String -Path $_.FullName -Pattern '<testsuite ' | Select-Object -First 1).Line
        Write-Output ($h -replace '.* name="([^"]+)" time="([^"]+)" tests="([^"]+)" errors="([^"]+)" skipped="([^"]+)" failures="([^"]+)".*', '$1 time=$2 tests=$3 errors=$4 skipped=$5 failures=$6')
    }
    exit $code
} finally {
    python -I $lock release $owner
}
