# R7-ui ArchitectureGuardTest size gate: after (adapter split), then before (adapter at HEAD, 851 lines, new class
# removed, guard file at HEAD), restored in finally. One hold (<= 30 min). No git write command.
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$run = 'D:\GITHUB  Project\sangam-handoff\2026-11-17\r7-ui-evidence\size-gate'
$root = 'D:\sgw\r7-ui\sangam'
New-Item -ItemType Directory -Force $run | Out-Null
function Note([string]$t) { "$((Get-Date).ToUniversalTime().ToString('o')) $t" | Out-File -Append "$run\status.txt" }
function Mvn([string]$Log, [string[]]$MvnArgs) {
  Set-Location $root
  & .\mvnw.cmd -B -ntp -o @MvnArgs "-Dsangam.target=target-r7ui" "-Duser.timezone=UTC" *> $Log
  "EXIT $LASTEXITCODE" | Out-File -Append $Log
  Note "$(Split-Path -Leaf $Log) EXIT $LASTEXITCODE"
}
$a = 'sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/OperatonProcessAdapter.java'
$g = 'sangam-core/src/test/java/org/sangam/core/arch/ArchitectureGuardTest.java'
$n = 'sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/OperatonProcessDefinitions.java'
Note 'WAITING size'
python $lock acquire customwf-r7-ui 'R7-ui OperatonProcessAdapter split, size gate after and before (sangam-core, sangam-rest-core)'
if ($LASTEXITCODE -ne 0) { Note 'LOCK NOT GRANTED size'; exit 1 }
Note 'LOCK HELD size'
$bak = Join-Path $run 'bak'
try {
  Mvn "$run\after.log" @('-pl', 'sangam-core,sangam-server', '-am', 'test', '-Dtest=ArchitectureGuardTest,ProcessDefinitionCountsH2Test,PackStartFormH2Test', '-Dsurefire.failIfNoSpecifiedTests=false')
  try {
    New-Item -ItemType Directory -Force $bak | Out-Null
    foreach ($f in @($a, $g, $n)) { Copy-Item (Join-Path $root $f) (Join-Path $bak (Split-Path -Leaf $f)) -Force }
    foreach ($f in @($a, $g)) { cmd /c "git -C `"$root`" show `"HEAD:sangam/$f`" > `"$(Join-Path $root $f)`""; (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date }
    Remove-Item (Join-Path $root $n)
    Note 'REVERTED adapter and guard to HEAD, new class removed'
    Mvn "$run\before.log" @('-pl', 'sangam-core', 'test', '-Dtest=ArchitectureGuardTest', '-Dsurefire.failIfNoSpecifiedTests=false')
  } finally {
    foreach ($f in @($a, $g, $n)) { $s = Join-Path $bak (Split-Path -Leaf $f); if (Test-Path $s) { Copy-Item $s (Join-Path $root $f) -Force; (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date } }
    Note 'RESTORED'
  }
} finally { python $lock release customwf-r7-ui; Note 'RELEASED size' }
