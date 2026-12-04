param(
  [Parameter(Mandatory)][string]$Lane,
  [string]$Extra = "",
  [string]$Tag = "",
  [switch]$NoLock
)
$ErrorActionPreference = "Continue"
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$logDir = "D:\GITHUB  Project\sangam-handoff\2026-11-16"
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$name = if ($Tag) { "r7-it-$Lane-$Tag-$stamp" } else { "r7-it-$Lane-$stamp" }
$log = Join-Path $logDir "$name.log"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:TZ = "UTC"
$env:TESTCONTAINERS_RYUK_DISABLED = "false"
$env:SANGAM_IT_DB = $Lane
if ($Lane -like "sqlserver*") { $env:SANGAM_ACCEPT_MSSQL_EULA = "Y" }
if ($Lane -eq "oracle") { $env:SANGAM_ACCEPT_ORACLE_FREE_TERMS = "Y" }
$profiles = "sangam-db-it,sangam-it-only"
if ($Lane -eq "oracle") { $profiles += ",oracle-it" }
if (-not $NoLock) { python $lock acquire customwf-r7-it "r7-it Testcontainers ITs on $Lane $Tag" }
try {
  Set-Location D:\sgw\r7-it\sangam
  $args2 = @("-B","-ntp","-o","verify","-P$profiles","-Dsangam.db=$Lane","-Dsangam.target=target-it","-Duser.timezone=UTC")
  if ($Extra) { $args2 += $Extra.Split(" ", [StringSplitOptions]::RemoveEmptyEntries) }
  "CMD: mvnw.cmd $($args2 -join ' ')" | Out-File -Encoding utf8 $log
  $probe = $null
  if ($Tag -eq "B2-e2") {
    $side = $log -replace "\.log$", "-hostload.txt"
    $probe = Start-Job -ArgumentList $side -ScriptBlock { param($o) while ($true) {
      $cpu = (Get-CimInstance Win32_Processor | Measure-Object LoadPercentage -Average).Average
      "$(Get-Date -AsUTC -Format o) hostCPU=$cpu%" | Out-File -Append -Encoding utf8 $o
      docker stats --no-stream --format "{{.Name}} cpu={{.CPUPerc}} mem={{.MemUsage}} blk={{.BlockIO}}" 2>&1 | Out-File -Append -Encoding utf8 $o
      Start-Sleep -Seconds 30 } }
  }
  & .\mvnw.cmd @args2 *>&1 | Out-File -Append -Encoding utf8 $log
  if ($probe) { Stop-Job $probe; Remove-Job $probe -Force }
  "EXIT: $LASTEXITCODE" | Out-File -Append -Encoding utf8 $log
} finally {
  if (-not $NoLock) { python $lock release customwf-r7-it }
  "LOG: $log"
}

