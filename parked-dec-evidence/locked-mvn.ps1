$ErrorActionPreference='Continue'
$hl="C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$what=$args[0]; $log=$args[1]; $mvnargs=$args[2..($args.Count-1)]
python -I $hl acquire customwf-parked-dec $what
try { Set-Location D:\sgw\parked-dec\sangam; "START $(Get-Date -Format o) :: $($mvnargs -join ' ')" | Out-File $log -Encoding utf8; & .\mvnw.cmd @mvnargs *>> $log; "EXIT $LASTEXITCODE $(Get-Date -Format o)" | Out-File $log -Append -Encoding utf8 }
finally { python -I $hl release customwf-parked-dec }
Get-Content $log -Tail 3
