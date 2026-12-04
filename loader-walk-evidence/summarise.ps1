# LOADER-WALKTHROUGH: per-class and per-test results of this lane's test classes from the surefire XML of a CI run.
#   pwsh -File summarise.ps1 -Dir <ci-reports dir> [-Lines]   (-Lines: also the LOADER-WALK lines the tests printed)
param([Parameter(Mandatory)][string]$Dir, [switch]$Lines)
$mine = 'LoaderResumeTest|DemoPreflightAndFragmentTest|DemoHandoverTextsTest|FrontFontManifestTest|GiaFundsThroughEveryStage|LoaderWalkthroughAgainstServer|DemoLoaderSequence|DemoComposeFragmentStartupTest|UiNginxConfTest|PresentationSeedAgainstServerTest'
$all = Get-ChildItem $Dir -Recurse -Filter 'TEST-*.xml'
$tot = 0; $fail = 0; $err = 0; $skip = 0
foreach ($f in $all) {
    $h = (Select-String -Path $f.FullName -Pattern '<testsuite ' | Select-Object -First 1).Line
    if ($h -match 'tests="(\d+)" errors="(\d+)" skipped="(\d+)" failures="(\d+)"') { $tot += [int]$Matches[1]; $err += [int]$Matches[2]; $skip += [int]$Matches[3]; $fail += [int]$Matches[4] }
    if ($h -match 'failures="[1-9]|errors="[1-9]' -and $f.Name -notmatch $mine) { "OTHER CLASS NOT GREEN: $($f.Name)" }
}
"all suites in ${Dir}: files=$($all.Count) tests=$tot failures=$fail errors=$err skipped=$skip"
foreach ($f in ($all | Where-Object { $_.Name -match $mine })) {
    [xml]$x = Get-Content $f.FullName -Raw; $s = $x.testsuite
    "{0}: tests={1} failures={2} errors={3} skipped={4}" -f ($s.name -replace '.*\.', ''), $s.tests, $s.failures, $s.errors, $s.skipped
    foreach ($tc in $s.testcase) {
        $m = if ($tc.failure) { 'FAIL: ' + [string]$tc.failure.message } elseif ($tc.error) { 'ERROR: ' + [string]$tc.error.message } else { $null }
        if ($m) { "   {0} -> {1}" -f $tc.name, (($m -replace '\s+', ' ').Substring(0, [Math]::Min(420, ($m -replace '\s+', ' ').Length))) }
    }
    if ($Lines) { Select-String -Path $f.FullName -Pattern 'LOADER-WALK \|' | ForEach-Object { '   ' + $_.Line.Substring(0, [Math]::Min(900, $_.Line.Length)) } }
}
