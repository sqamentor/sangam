param([int]$TestPid, [string]$Log, [string]$OutDir = "D:\sgw\r7-it-run\dumps", [int]$Max = 6)
$jdk = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8\bin"
New-Item -ItemType Directory -Force $OutDir | Out-Null
$seen = (Select-String $Log -Pattern "Connection is not available").Count
$n = 0
while ($n -lt $Max -and (Get-Process -Id $TestPid -ErrorAction SilentlyContinue)) {
  Start-Sleep 1
  $c = (Select-String $Log -Pattern "Connection is not available").Count
  if ($c -gt $seen) {
    $seen = $c; $n++
    $o = Join-Path $OutDir ("td-" + (Get-Date -Format "HHmmss") + ".txt")
    & "$jdk\jcmd.exe" $TestPid Thread.print -l > $o 2>&1
    "dump $o"
    Start-Sleep 20
    $seen = (Select-String $Log -Pattern "Connection is not available").Count
  }
}
