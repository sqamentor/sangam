# SEAT-LEFTOVERS (E-29, E-31, E-32): one targeted Maven run on H2 under the shared heavy lock.
#   pwsh -File run-h2.ps1 -Tests "<surefire -Dtest value>" -Log <name> [-What "<lock note>"] [-Modules "<-pl value>"]
param([Parameter(Mandatory)][string]$Tests, [Parameter(Mandatory)][string]$Log, [string]$What = "seat-left targeted mvn",
      [string]$Modules = "sangam-server", [string]$Root = "D:\sgw\seat-left")
$ErrorActionPreference = 'Continue'
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$owner = "customwf-seat-left"
$evidence = "D:\sgw\seat-left-evidence"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
python -I $lock acquire $owner "$What ($Tests)"
if ($LASTEXITCODE -ne 0) { Write-Output "LOCK NOT ACQUIRED"; exit 2 }
try {
    Set-Location "$Root\sangam"
    $out = Join-Path $evidence "$Log.log"
    Get-ChildItem "$Root\sangam" -Directory | ForEach-Object { Remove-Item (Join-Path $_.FullName "target-x\surefire-reports") -Recurse -Force -ErrorAction SilentlyContinue }
    & .\mvnw.cmd -B -ntp -o -pl $Modules -am "-Dsangam.target=target-x" "-Duser.timezone=UTC" "-Dsangam.db=h2" -DskipITs "-Dsangam.it.skip=true" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=$Tests" verify *> $out
    $code = $LASTEXITCODE
    Write-Output "MAVEN EXIT $code"
    Get-ChildItem "$Root\sangam" -Directory | ForEach-Object {
        Get-ChildItem (Join-Path $_.FullName "target-x\surefire-reports") -Filter "TEST-*.xml" -ErrorAction SilentlyContinue | ForEach-Object {
            Copy-Item $_.FullName (Join-Path $evidence ("$Log-" + $_.Name)) -Force
            $h = (Select-String -Path $_.FullName -Pattern '<testsuite ' | Select-Object -First 1).Line
            Write-Output ($h -replace '.* name="([^"]+)" time="([^"]+)" tests="([^"]+)" errors="([^"]+)" skipped="([^"]+)" failures="([^"]+)".*', '$1 time=$2 tests=$3 errors=$4 skipped=$5 failures=$6')
        }
    }
    Select-String -Path $out -Pattern "SEAT-LEFT \|" | ForEach-Object { $_.Line } | Set-Content (Join-Path $evidence "$Log-facts.txt")
    Select-String -Path $out -Pattern "ERROR\] +[A-Za-z]+.*(Test|IT)\.|Tests run:.*Fail|BUILD|COMPILATION ERROR|ERROR.*\.java" | Select-Object -Last 60 | ForEach-Object { $l = $_.Line; if ($l.Length -gt 420) { $l.Substring(0, 420) } else { $l } }
    exit $code
} finally {
    python -I $lock release $owner
}
