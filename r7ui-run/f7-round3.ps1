# One heavy-lock hold: the fixed tree's sangam-packs suites (with the new test) and the sangam-compliance tests.
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$root = 'D:\sgw\r7-ui\sangam'
$mvnArgs = @('-B', '-ntp', '-o', '-Dsurefire.failIfNoSpecifiedTests=false', '-Dsangam.target=target-r7ui-f7', '-Duser.timezone=UTC')
python $lock acquire customwf-r7-ui-f7 "UI-DEMO-7 packs/compliance suites on the fixed tree"
try {
    Set-Location $root
    & .\mvnw.cmd @mvnArgs test -pl sangam-packs,sangam-compliance -am '-Dtest=StartCatalogueStartFormTest,AllPacksSmokeTest,PackVersionImmutabilityTest,PackVersionConsistencyTest,Compliance*Test' *> D:\sgw\r7ui-run\f7-suites3.log
    "suites EXIT $LASTEXITCODE" | Out-File -Encoding utf8 D:\sgw\r7ui-run\f7-round3.txt
} finally {
    python $lock release customwf-r7-ui-f7
}
