$out="D:\sgw\parked-dec-evidence\e3-cwd-probe.log"; "probe $(Get-Date -Format o)" | Out-File $out -Encoding utf8
$root="D:\sgw\parked-dec"
foreach($dir in "sangam\deploy\licence","sangam\deploy\helm","sangam\deploy\airgap",".github\scripts","tools\provenance","sangam\sdks\codegen"){
  foreach($t in Get-ChildItem "$root\$dir" -Filter "test_*.py"){
    $cwd=Join-Path $env:TEMP ("e3probe_"+[guid]::NewGuid().ToString("N")); New-Item -ItemType Directory $cwd | Out-Null
    Push-Location $cwd
    $r = & python -I -m unittest discover -s "$root\$dir" -p $t.Name 2>&1 | Select-Object -Last 3
    Pop-Location
    $left = Get-ChildItem $cwd -Force -Recurse | ForEach-Object { $_.FullName.Substring($cwd.Length) }
    "$dir\$($t.Name) :: $(($r -join ' | ')) :: LEFT=[$($left -join ', ')]" | Out-File $out -Append -Encoding utf8
    Remove-Item -Recurse -Force $cwd
  }
}
"done" | Out-File $out -Append -Encoding utf8
