param([string]$Pattern = "r7-it-*.log", [int]$Max = 175)
$d = "D:\GITHUB  Project\sangam-handoff\2026-11-16"
$t = 0
while ($t -lt $Max) {
  $f = Get-ChildItem $d -Filter $Pattern -ErrorAction SilentlyContinue | sort LastWriteTime | select -Last 1
  if ($f -and (Select-String $f.FullName -Pattern "^EXIT:" -Quiet)) { break }
  Start-Sleep 5; $t += 5
}
if ($f) {
  $f.Name
  Select-String $f.FullName -Pattern "Tests run:.*(Failures: [1-9]|Errors: [1-9])|<<< (FAIL|ERR)|Building .*\[\d+/\d+\]|^EXIT:|BUILD" | select -Last 6 | % { $_.Line.Substring(0, [Math]::Min(200, $_.Line.Length)) }
}
