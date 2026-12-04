param([string]$Tag, [string]$Modules, [string]$Tests)
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:TZ = "UTC"
$log = "D:\GITHUB  Project\sangam-handoff\2026-11-17\r7-it-unit-$Tag-$(Get-Date -Format yyyyMMdd-HHmmss).log"
New-Item -ItemType Directory -Force (Split-Path $log) | Out-Null
Set-Location D:\sgw\r7-it\sangam
python $lock acquire customwf-r7-it "r7-it H2 unit $Tag"
try {
  "CMD: test -pl $Modules -am -Dtest=$Tests" | Out-File $log -Encoding utf8
  & .\mvnw.cmd -B -ntp -o test -pl $Modules -am "-Dtest=$Tests" "-Dsurefire.failIfNoSpecifiedTests=false" "-Duser.timezone=UTC" 2>&1 | Out-File $log -Append -Encoding utf8
  "EXIT: $LASTEXITCODE" | Out-File $log -Append -Encoding utf8
} finally { python $lock release customwf-r7-it }
"LOG: $log"
Select-String -Path $log -Pattern 'Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+$|<<< FAIL|<<< ERR|answers the call|^EXIT|ERROR\].*\.java' | Select -First 20 | % { $_.Line }
