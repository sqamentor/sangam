param([string]$Dir='D:\sgw\w38-run', [string]$Tag='merge', [string]$Dbs='oracle,sqlserver', [string]$Extra='')
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:PATH = "$env:JAVA_HOME\bin;D:\GITHUB  Project\.tools\apache-maven-3.10.0\bin;$env:PATH"
$env:SANGAM_ACCEPT_ORACLE_FREE_TERMS='Y'; $env:SANGAM_ACCEPT_MSSQL_EULA='Y'
$env:SANGAM_IT_IMAGE_ORACLE='gvenzl/oracle-free:23-slim-faststart'
$env:SANGAM_IT_IMAGE_SQLSERVER='mcr.microsoft.com/mssql/server:2022-latest'
Set-Location "$Dir\sangam"
python -I $lock acquire coreness-sd659 "W-38 EV-M-1468 dialect ITs ($Tag $Dbs) in $Dir"
if ($LASTEXITCODE -ne 0) { "LOCK FAIL" | Out-File "D:\sgw\w38-logs\$Tag-lock.log"; exit 9 }
try {
 foreach ($db in $Dbs.Split(',')) {
  $env:SANGAM_IT_DB=$db
  $p='sangam-db-it,sangam-it-only'; if ($db -eq 'oracle') { $p="$p,oracle-it" }
  $a=@('-B','-ntp','-o','-fae','verify',"-P$p","-Dsangam.db=$db")
  if ($Extra) { $a += $Extra.Split(' ') }
  $log="D:\sgw\w38-logs\$Tag-$db.log"
  "START $(Get-Date -Format o) cwd=$Dir\sangam mvn $($a -join ' ')" | Out-File $log -Encoding utf8
  & mvn @a *>> $log
  "END $(Get-Date -Format o) rc=$LASTEXITCODE" | Out-File $log -Append -Encoding utf8
 }
} finally { python -I $lock release coreness-sd659 }
