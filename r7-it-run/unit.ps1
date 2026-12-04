param([string]$Modules, [string]$Tests, [string]$Tag)
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:TZ = "UTC"
$log = "D:\GITHUB  Project\sangam-handoff\2026-11-16\r7-it-unit-$Tag-$(Get-Date -Format yyyyMMdd-HHmmss).log"
Set-Location D:\sgw\r7-it\sangam
python $lock acquire customwf-r7-it "r7-it unit tests $Tag ($Modules)"
try {
  "CMD: .\mvnw.cmd -B -ntp -o test -pl $Modules -am -Dtest=$Tests -Dsurefire.failIfNoSpecifiedTests=false -Dsangam.target=target-it -Duser.timezone=UTC" | Out-File $log -Encoding utf8
  & .\mvnw.cmd -B -ntp -o test -pl $Modules -am "-Dtest=$Tests" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dsangam.target=target-it" "-Duser.timezone=UTC" 2>&1 | Out-File $log -Append -Encoding utf8
  "EXIT: $LASTEXITCODE" | Out-File $log -Append -Encoding utf8
} finally {
  python $lock release customwf-r7-it
}
