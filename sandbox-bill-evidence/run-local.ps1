# SANDBOX-BILL lane: one local Maven run under the shared heavy lock (owner customwf-sandbox-bill). Offline, never install.
param([string]$Modules, [string]$Tests, [string]$Log, [string]$What)
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
python -I $lock acquire customwf-sandbox-bill $What | Out-Null
try {
    Set-Location D:\sgw\sandbox-bill\sangam
    & .\mvnw.cmd -B -ntp -o -pl $Modules -am "-Dsangam.target=target-sbill" "-Duser.timezone=UTC" "-Dsangam.db=h2" -DskipITs "-Dsangam.it.skip=true" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=$Tests" verify *> $Log
    "maven exit $LASTEXITCODE" | Add-Content $Log
} finally {
    python -I $lock release customwf-sandbox-bill | Out-Null
}
Select-String -Path $Log -Pattern "Tests run:.*Fail|BUILD|maven exit|ERROR\].*(Test|FAIL)" | Select-Object -Last 25 | ForEach-Object { $_.Line.Substring(0, [Math]::Min(300, $_.Line.Length)) }
