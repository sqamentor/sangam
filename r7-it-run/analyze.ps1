param([string]$File)
$t = Get-Content $File -Raw
$blocks = $t -split "(?m)^(?=`")"
$waiting = $blocks | ? { $_ -match "HikariPool\.getConnection" -and $_ -match "parkNanos|TIMED_WAITING|SynchronousQueue|ConcurrentBag\.borrow" }
"file: $File  threads=$($blocks.Count)  waitingForConnection=$($waiting.Count)"
foreach ($b in $waiting) {
  $lines = $b -split "`n"
  $name = $lines[0].Substring(0, [Math]::Min(60, $lines[0].Length))
  $idx = 0; for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match "HikariPool\.getConnection") { $idx = $i; break } }
  $outer = $lines[($idx + 1)..($lines.Count - 1)] | ? { $_ -match "org\.sangam" }
  $nested = $outer | ? { $_ -match "OperatonEngineAdapter\.once|Transactions.*inTransaction|CommandContextInterceptor|SpringTransactionInterceptor|inEngineTransaction|TransactionTemplate" }
  $first = ($outer | select -First 4 | % { $_.Trim() -replace "^at ", "" }) -join " <- "
  "{0} | nestedOuterTx={1} | {2}" -f $name, ($nested.Count -gt 0), $first
}
