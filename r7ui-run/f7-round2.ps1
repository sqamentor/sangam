# One heavy-lock hold: (1) before-fix proof of the new test on the HEAD BPMN, restored after; (2) the fixed tree's
# sangam-packs suites that read the regenerated models; (3) the sangam-compliance tests of its models.
$env:JAVA_HOME = 'D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$lock = 'C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py'
$root = 'D:\sgw\r7-ui\sangam'
$save = 'C:\Users\LOKEND~2\AppData\Local\Temp\claude\5cef910d4d286f64\898f1ff7-0dcc-4d95-b425-830a9a5ead44\scratchpad\f7-fixed'
$mvnArgs = @('-B', '-ntp', '-o', '-Dsurefire.failIfNoSpecifiedTests=false', '-Dsangam.target=target-r7ui-f7', '-Duser.timezone=UTC')
python $lock acquire customwf-r7-ui-f7 "UI-DEMO-7 before-fix proof + packs/compliance suites"
try {
    Set-Location $root
    & .\mvnw.cmd @mvnArgs test -pl sangam-packs -am '-Dtest=StartCatalogueStartFormTest' *> D:\sgw\r7ui-run\f7-after2.log
    "after EXIT $LASTEXITCODE" | Out-File -Encoding utf8 D:\sgw\r7ui-run\f7-round2.txt
    Copy-Item -Force (Join-Path $root 'sangam-packs\target-r7ui-f7\surefire-reports\org.sangam.packs.StartCatalogueStartFormTest.txt') D:\sgw\r7ui-run\f7-after2-report.txt -ErrorAction SilentlyContinue
    $files = git diff --name-only --relative -- '*.bpmn'
    New-Item -ItemType Directory -Force $save | Out-Null
    foreach ($f in $files) { Copy-Item (Join-Path $root $f) (Join-Path $save ($f -replace '[\\/]', '__')) -Force }
    "saved $($files.Count) files" | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-round2.txt
    try {
        foreach ($f in $files) {
            $rel = $f -replace '\\', '/'
            cmd /c "git show HEAD:sangam/$rel > `"$(Join-Path $root $f)`""
        }
        "before: bpmn differing from HEAD = $((git diff --name-only -- '*.bpmn' | Measure-Object).Count)" | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-round2.txt
        & .\mvnw.cmd @mvnArgs test -pl sangam-packs -am '-Dtest=StartCatalogueStartFormTest' *> D:\sgw\r7ui-run\f7-before.log
        "before EXIT $LASTEXITCODE" | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-round2.txt
        Copy-Item -Force (Join-Path $root 'sangam-packs\target-r7ui-f7\surefire-reports\org.sangam.packs.StartCatalogueStartFormTest.txt') D:\sgw\r7ui-run\f7-before-report.txt -ErrorAction SilentlyContinue
    } finally {
        foreach ($f in $files) { Copy-Item (Join-Path $save ($f -replace '[\\/]', '__')) (Join-Path $root $f) -Force }
        "restored: bpmn differing from HEAD = $((git diff --name-only -- '*.bpmn' | Measure-Object).Count)" | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-round2.txt
    }
    & .\mvnw.cmd @mvnArgs test -pl sangam-packs,sangam-compliance -am '-Dtest=StartCatalogueStartFormTest,AllPacksSmokeTest,PackVersionImmutabilityTest,PackVersionConsistencyTest,Compliance*Test' *> D:\sgw\r7ui-run\f7-suites.log
    "suites EXIT $LASTEXITCODE" | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-round2.txt
} finally {
    python $lock release customwf-r7-ui-f7
}
