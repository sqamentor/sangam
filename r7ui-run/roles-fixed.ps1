# Role sweeps on the fixed jar (lane R7-ui, resumed): one server per role set on 18180/18181, the UI crawl through vite 5273.
$ErrorActionPreference = 'Continue'
function StopServer { Get-NetTCPConnection -State Listen -LocalPort 18180 -ErrorAction SilentlyContinue | % { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue } }
$sets = [ordered]@{ 'user' = 'sangam-user'; 'modeller' = 'sangam-model-author,sangam-model-reviewer'; 'citizen' = 'sangam-citizen'; 'auditor' = 'sangam-auditor' }
foreach ($name in $sets.Keys) {
  StopServer
  for ($i = 0; $i -lt 30; $i++) { if (-not (Get-NetTCPConnection -State Listen -LocalPort 18180 -ErrorAction SilentlyContinue)) { break }; Start-Sleep 2 }
  $log = "D:\sgw\r7ui-run\server-fixed-$name.log"
  Remove-Item $log -ErrorAction SilentlyContinue
  Start-Process pwsh -ArgumentList '-NoProfile', '-File', 'D:\sgw\r7ui-run\start-server-role.ps1', '-Jar', 'D:\sgw\r7ui-run\fixed-b84fb884.jar', '-Log', $log, '-Groups', $sets[$name] -WindowStyle Hidden | Out-Null
  for ($i = 0; $i -lt 90; $i++) { Start-Sleep 4; if ((Test-Path $log) -and (Select-String -Path $log -Pattern 'Started SangamServerApplication in' -CaseSensitive -Quiet)) { break } }
  $env:OUT = "D:/sgw/r7ui-run/crawl-fixed-$name.json"
  node D:\sgw\r7ui-run\crawl.mjs *>> D:\sgw\r7ui-run\roles-fixed.txt
  "$name done $(Get-Date -AsUTC -Format o)" >> D:\sgw\r7ui-run\roles-fixed.txt
}
StopServer
"ALL DONE" >> D:\sgw\r7ui-run\roles-fixed.txt

