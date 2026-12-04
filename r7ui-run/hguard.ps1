# R7-ui decision 393 guard: after run, then a mutation proof (one ledger row removed: the guard must refuse that path
# parameter), restored in finally. One hold (<= 30 min). No git write command.
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$run = 'D:\GITHUB  Project\sangam-handoff\2026-11-17\r7-ui-evidence\d393-guard'
$root = 'D:\sgw\r7-ui\sangam'
New-Item -ItemType Directory -Force $run | Out-Null
function Note([string]$t) { "$((Get-Date).ToUniversalTime().ToString('o')) $t" | Out-File -Append "$run\status.txt" }
function Mvn([string]$Log) {
  Set-Location $root
  & .\mvnw.cmd -B -ntp -o -pl sangam-rest -am test '-Dtest=PathParameterGuardTest' '-Dsurefire.failIfNoSpecifiedTests=false' '-Dsangam.target=target-r7ui' '-Duser.timezone=UTC' *> $Log
  "EXIT $LASTEXITCODE" | Out-File -Append $Log
  Note "$(Split-Path -Leaf $Log) EXIT $LASTEXITCODE"
}
$tsv = Join-Path $root 'sangam-rest\api\path-parameters.tsv'
Note 'WAITING guard'
python $lock acquire customwf-r7-ui 'R7-ui decision 393 contract guard after and mutation proof (sangam-rest)'
if ($LASTEXITCODE -ne 0) { Note 'LOCK NOT GRANTED guard'; exit 1 }
Note 'LOCK HELD guard'
$bak = Join-Path $run 'path-parameters.tsv.bak'
try {
  Mvn "$run\after.log"
  try {
    Copy-Item $tsv $bak -Force
    $lines = Get-Content $tsv -Encoding utf8
    $victim = $lines | Where-Object { $_ -like "PENDING`t/admin/roles/{roleId}`troleId`t*" }
    Note "MUTATION: removed row [$victim]"
    [IO.File]::WriteAllLines($tsv, @($lines | Where-Object { $_ -ne $victim }), (New-Object Text.UTF8Encoding $false))
    Mvn "$run\before.log"
  } finally {
    Copy-Item $bak $tsv -Force
    Note 'RESTORED'
  }
} finally { python $lock release customwf-r7-ui; Note 'RELEASED guard' }
