$s='D:\GITHUB  Project\sangam-handoff\2026-11-17\r7-ui-evidence\d394b\status.txt'
while (-not (Select-String -Path $s -Pattern 'RELEASED|NOT GRANTED' -Quiet)) { Start-Sleep 15 }
& pwsh -NoProfile -File D:\sgw\r7ui-run\hud1.ps1
