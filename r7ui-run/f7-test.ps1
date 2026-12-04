param([string]$Tests = 'StartCatalogueStartFormTest', [string]$Log = 'D:\sgw\r7ui-run\f7-test.log')
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
python $lock acquire customwf-r7-ui-f7 "sangam-packs tests $Tests"
try {
    Set-Location D:\sgw\r7-ui\sangam
    & .\mvnw.cmd -B -ntp -o test -pl sangam-packs -am "-Dtest=$Tests" '-Dsurefire.failIfNoSpecifiedTests=false' '-Dsangam.target=target-r7ui-f7' '-Duser.timezone=UTC' *> $Log
    "EXIT $LASTEXITCODE" | Out-File -Append -Encoding utf8 $Log
} finally {
    python $lock release customwf-r7-ui-f7
}
