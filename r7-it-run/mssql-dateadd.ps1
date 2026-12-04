param([string]$Lane = "sqlserver")
# Before/after for the SQL Server DATEADD overflow: the Dialect fix reverted in place for NowPlusMillisDialectIT, then
# restored for the after run (the IT and chunk A-contracts). Each run-db.ps1 call is its own lock hold; the revert and
# the restore both happen inside the "before" hold (run-db.ps1 is called with -NoLock inside our own hold).
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$src = "D:\sgw\r7-it\sangam\sangam-core\src\main\java\org\sangam\core\layer\Dialect.java"
$bak = "D:\sgw\r7-it-run\Dialect.java.fixed"
python $lock acquire customwf-r7-it "SQL Server DATEADD overflow: before-fix NowPlusMillisDialectIT ($Lane)"
try {
  Copy-Item $src $bak -Force
  $text = [IO.File]::ReadAllText($src)
  $reverted = [regex]::Replace($text, '(?s)            // DATEADD takes an int increment:.*?case SQLSERVER -> "\(SELECT DATEADD\(millisecond, CAST\(p\.v % 1000 AS INT\), DATEADD\(second, CAST\(p\.v / 1000 AS INT\),"\r?\n\s*\+ " SYSDATETIMEOFFSET\(\)\)\) FROM \(SELECT CAST\(\? AS BIGINT\) AS v\) p\)";', '            case SQLSERVER -> "DATEADD(millisecond, ?, SYSDATETIMEOFFSET())";')
  if ($reverted -eq $text) { throw "revert pattern did not match" }
  [IO.File]::WriteAllText($src, $reverted)
  & D:\sgw\r7-it-run\run-db.ps1 -Lane $Lane -Tag "dateadd-before" -NoLock -Extra "-pl sangam-server -am -Dit.test=NowPlusMillisDialectIT -Dfailsafe.failIfNoSpecifiedTests=false"
} finally {
  Copy-Item $bak $src -Force; (Get-Item $src).LastWriteTime = Get-Date  # newer than the class compiled from the reverted text
  python $lock release customwf-r7-it
}
& D:\sgw\r7-it-run\run-db.ps1 -Lane $Lane -Tag "dateadd-after" -Extra "-pl sangam-server -am -Dit.test=NowPlusMillisDialectIT,AuditChainIT,E4IdempotencyIT,E5OutboxInboxIT,E7DeleteIT,IdempotencyStoreIT,InboxIT,TenantQuotaIT,TombstonesIT,OutboxRelayIT,OperationLedgerIT -Dfailsafe.failIfNoSpecifiedTests=false"
