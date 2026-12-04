# Before-fix proof for UI-DEMO-7: put the HEAD versions of the generated BPMN back, run the new test, restore.
$root = 'D:\sgw\r7-ui\sangam'
$save = 'C:\Users\LOKEND~2\AppData\Local\Temp\claude\5cef910d4d286f64\898f1ff7-0dcc-4d95-b425-830a9a5ead44\scratchpad\f7-fixed'
Set-Location $root
$files = git diff --name-only --relative -- '*.bpmn'
New-Item -ItemType Directory -Force $save | Out-Null
foreach ($f in $files) {
    $dst = Join-Path $save ($f -replace '[\\/]', '__')
    Copy-Item (Join-Path $root $f) $dst -Force
}
"saved $($files.Count) files" | Out-File -Encoding utf8 D:\sgw\r7ui-run\f7-before.files.txt
$files | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-before.files.txt
try {
    foreach ($f in $files) {
        $rel = $f -replace '\\', '/'
        cmd /c "git show HEAD:sangam/$rel > `"$(Join-Path $root $f)`""
    }
    & D:\sgw\r7ui-run\f7-test.ps1 -Tests 'StartCatalogueStartFormTest' -Log D:\sgw\r7ui-run\f7-before.log
} finally {
    foreach ($f in $files) {
        Copy-Item (Join-Path $save ($f -replace '[\\/]', '__')) (Join-Path $root $f) -Force
    }
    Set-Location $root
    "restored; diff vs fixed:" | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-before.files.txt
    (git diff --name-only -- '*.bpmn' | Measure-Object).Count | Out-File -Append -Encoding utf8 D:\sgw\r7ui-run\f7-before.files.txt
}
