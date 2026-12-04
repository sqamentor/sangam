# R7-ui F7-2 (decision 400 (2)): one hold (<= 30 min): after-fix pack tests, then the before-fix proof (the generated
# pack resources reverted to HEAD in place, the new test kept), restored in finally. No git write command.
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$run = 'D:\GITHUB  Project\sangam-handoff\2026-11-17\r7-ui-evidence\f7-2'
$root = 'D:\sgw\r7-ui\sangam'
New-Item -ItemType Directory -Force $run | Out-Null
function Note([string]$t) { "$((Get-Date).ToUniversalTime().ToString('o')) $t" | Out-File -Append "$run\status.txt" }
function Mvn([string]$Log, [string[]]$MvnArgs) {
  Set-Location $root
  & .\mvnw.cmd -B -ntp -o @MvnArgs "-Dsangam.target=target-r7ui" "-Duser.timezone=UTC" *> $Log
  "EXIT $LASTEXITCODE" | Out-File -Append $Log
  Note "$(Split-Path -Leaf $Log) EXIT $LASTEXITCODE"
}
$files = @(git -C $root diff --name-only HEAD -- 'sangam-packs/src/main/resources' | % { $_ -replace '^sangam/', '' })
Note "WAITING f72 ($($files.Count) generated files)"
python $lock acquire customwf-r7-ui 'R7-ui F7-2 profile binding hold after and before fix (sangam-packs)'
if ($LASTEXITCODE -ne 0) { Note 'LOCK NOT GRANTED f72'; exit 1 }
Note 'LOCK HELD f72'
$bak = Join-Path $run 'bak'
try {
  Mvn "$run\after.log" @('-pl', 'sangam-packs', '-am', 'test', '-Dtest=BillProfileBindingHoldTest,FundsCheckFailClosedTest,ConnectorCallInvalidAnswerTest', '-Dsurefire.failIfNoSpecifiedTests=false')
  try {
    foreach ($f in $files) {
      $dst = Join-Path $bak $f; New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
      Copy-Item (Join-Path $root $f) $dst
      cmd /c "git -C `"$root`" show `"HEAD:sangam/$f`" > `"$(Join-Path $root $f)`""
      (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date
    }
    Note "REVERTED $($files.Count) files"
    Mvn "$run\before.log" @('-pl', 'sangam-packs', '-am', 'test', '-Dtest=BillProfileBindingHoldTest', '-Dsurefire.failIfNoSpecifiedTests=false')
  } finally {
    foreach ($f in $files) { $s = Join-Path $bak $f; if (Test-Path $s) { Copy-Item $s (Join-Path $root $f) -Force; (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date } }
    Note 'RESTORED'
  }
} finally { python $lock release customwf-r7-ui; Note 'RELEASED f72' }
