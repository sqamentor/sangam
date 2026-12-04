$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:TZ = "UTC"
$stamp = Get-Date -Format yyyyMMdd-HHmmss
$dir = "D:\GITHUB  Project\sangam-handoff\2026-11-16"
$src = "D:\sgw\r7-it\sangam\sangam-security\src\main\java\org\sangam\security\policy\AuthorizationService.java"
$bak = "D:\sgw\r7-it-run\AuthorizationService.java.fixed"
Set-Location D:\sgw\r7-it\sangam
python $lock acquire customwf-r7-it "system-identity list predicate: before/after unit tests (sangam-security, H2)"
try {
  Copy-Item $src $bak -Force
  $text = [IO.File]::ReadAllText($src)
  $reverted = [regex]::Replace($text, '(?s)        if \(identity\.system\(\)\) \{\r?\n            // the list form of the system rule.*?return compiler\.tenantScope\(identity, resourceType, Permission\.parse\(permission\), alias\);\r?\n        \}\r?\n', '')
  if ($reverted -eq $text) { throw "revert pattern did not match" }
  [IO.File]::WriteAllText($src, $reverted)
  $log = "$dir\r7-it-unit-sysvis-before-$stamp.log"
  "CMD (fix reverted in place): test -pl sangam-security -am -Dtest=SystemIdentityVisibilityH2Test" | Out-File $log -Encoding utf8
  & .\mvnw.cmd -B -ntp -o test -pl sangam-security -am "-Dtest=SystemIdentityVisibilityH2Test" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dsangam.target=target-it" "-Duser.timezone=UTC" 2>&1 | Out-File $log -Append -Encoding utf8
  "EXIT: $LASTEXITCODE" | Out-File $log -Append -Encoding utf8
} finally {
  Copy-Item $bak $src -Force; (Get-Item $src).LastWriteTime = Get-Date  # newer than the class compiled from the reverted text
}
try {
  $log = "$dir\r7-it-unit-sysvis-after-$stamp.log"
  "CMD (fix restored): test -pl sangam-security -am -Dtest=org/sangam/security/**/*" | Out-File $log -Encoding utf8
  & .\mvnw.cmd -B -ntp -o test -pl sangam-security -am "-Dtest=org/sangam/security/**/*" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dsangam.target=target-it" "-Duser.timezone=UTC" 2>&1 | Out-File $log -Append -Encoding utf8
  "EXIT: $LASTEXITCODE" | Out-File $log -Append -Encoding utf8
} finally {
  python $lock release customwf-r7-it
}
