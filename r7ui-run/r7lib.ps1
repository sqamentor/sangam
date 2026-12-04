# R7-ui server chain in holds of at most about 30 minutes each (coordinator 2026-11-16): A after-fix tests,
# B before-fix proofs (revert in place to HEAD, run, restore in finally), C F5 proof + Java SDK tests, D server jar.
# Each hold acquires and releases the heavy lock on its own. No git write command.
param([string]$run)
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$run = 'D:\sgw\r7ui-run\chain6'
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

