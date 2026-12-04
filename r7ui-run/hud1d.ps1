# R7-ui UI-DEMO-1: before-fix proof for OperatonFormAdapter alone (allow-list fix kept), one hold (<= 30 min),
# restored in finally. The after-fix run is after3.log. No git write command.
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$run = 'D:\GITHUB  Project\sangam-handoff\2026-11-17\r7-ui-evidence\ui-demo-1'
$root = 'D:\sgw\r7-ui\sangam'
function Note([string]$t) { "$((Get-Date).ToUniversalTime().ToString('o')) $t" | Out-File -Append "$run\status.txt" }
$f = 'sangam-rest-core/src/main/java/org/sangam/rest/adapter/operaton/OperatonFormAdapter.java'
Note 'WAITING ud1d'
python $lock acquire customwf-r7-ui 'R7-ui UI-DEMO-1 before-fix proof, form adapter alone (sangam-server)'
if ($LASTEXITCODE -ne 0) { Note 'LOCK NOT GRANTED ud1d'; exit 1 }
Note 'LOCK HELD ud1d'
$dst = Join-Path $run 'bak\OperatonFormAdapter.java'
try {
  New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
  Copy-Item (Join-Path $root $f) $dst -Force
  try {
    cmd /c "git -C `"$root`" show `"HEAD:sangam/$f`" > `"$(Join-Path $root $f)`""
    (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date
    Note 'REVERTED form adapter'
    Set-Location $root
    & .\mvnw.cmd -B -ntp -o -pl sangam-server -am test '-Dtest=PackStartFormH2Test' '-Dsurefire.failIfNoSpecifiedTests=false' '-Dsangam.target=target-r7ui' '-Duser.timezone=UTC' *> "$run\before4.log"
    "EXIT $LASTEXITCODE" | Out-File -Append "$run\before4.log"
    Note "before4.log EXIT $LASTEXITCODE"
  } finally {
    Copy-Item $dst (Join-Path $root $f) -Force; (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date
    Note 'RESTORED'
  }
} finally { python $lock release customwf-r7-ui; Note 'RELEASED ud1d' }
