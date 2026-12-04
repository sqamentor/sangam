param([string]$Name, [string]$Args1, [string]$Desc='W-24/W-12 run')
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:PATH = "$env:JAVA_HOME\bin;D:\GITHUB  Project\.tools\apache-maven-3.10.0\bin;$env:PATH"
$env:SANGAM_ACCEPT_ORACLE_FREE_TERMS='Y'
$env:SANGAM_IT_IMAGE_ORACLE='gvenzl/oracle-free:23-slim-faststart'
Set-Location "D:\sgw\wt-flaky\sangam"
python -I $lock acquire coreness-sd659 "$Desc ($Name) in D:\sgw\wt-flaky"
if ($LASTEXITCODE -ne 0) { "LOCK FAIL" | Out-File "D:\sgw\flaky-logs\$Name.log"; exit 9 }
try {
  $log = "D:\sgw\flaky-logs\$Name.log"
  "START $(Get-Date -Format o) mvn $Args1" | Out-File $log -Encoding utf8
  & mvn @($Args1.Split(' ')) *>> $log
  "END $(Get-Date -Format o) rc=$LASTEXITCODE" | Out-File $log -Append -Encoding utf8
} finally { python -I $lock release coreness-sd659 }
