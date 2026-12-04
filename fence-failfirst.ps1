$ErrorActionPreference='Continue'
$L="C:/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
$env:JAVA_HOME="D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"; $env:Path="$env:JAVA_HOME\bin;$env:Path"; $env:TZ="UTC"
$files=@("sangam/sangam-core/src/main/java/org/sangam/core/layer/Inbox.java","sangam/sangam-core/src/main/java/org/sangam/core/layer/Tombstones.java","sangam/sangam-case/src/main/java/org/sangam/casefile/deadline/DeadlineService.java","sangam/sangam-channels/src/main/java/org/sangam/channels/messenger/InboundMediaQueue.java","sangam/sangam-integration/src/main/java/org/sangam/integration/reconciliation/ReconciliationEngine.java","sangam/sangam-integration/src/main/java/org/sangam/integration/connector/gov/DltDeliveryStatusPoller.java","sangam/sangam-resources/src/main/java/org/sangam/resources/booking/BookingService.java","sangam/sangam-resources/src/main/java/org/sangam/resources/booking/WaitlistService.java")
$tests="InboxSkipLockedFenceH2Test,TombstonesSkipLockedFenceH2Test,SkipLockedRecheckH2Test,DeadlineServiceSkipLockedFenceH2Test,InboundMediaQueueSkipLockedFenceH2Test,ReconciliationEngineSkipLockedFenceH2Test,DltDeliveryStatusPollerSkipLockedFenceH2Test,BookingServiceSkipLockedFenceH2Test,WaitlistServiceSkipLockedFenceH2Test"
$mods="sangam-core,sangam-case,sangam-channels,sangam-integration,sangam-resources"
python -I $L acquire dmn-money-hold "fail-first fence tests core/case/channels/integration/resources (D:\sgw\oracle-fence)"
Set-Location D:\sgw\oracle-fence
try {
  foreach($f in $files){ git checkout bce8c0ee -- $f }
  Set-Location sangam
  .\mvnw.cmd -B -ntp -pl $mods -am test "-Dtest=$tests" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dmaven.test.failure.ignore=true" 2>&1 | Out-File -Encoding utf8 D:\sgw\fence-base.log
  Set-Location ..
} finally {
  foreach($f in $files){ git checkout HEAD -- $f }
}
Set-Location sangam
.\mvnw.cmd -B -ntp -pl $mods -am test "-Dtest=$tests" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dmaven.test.failure.ignore=true" 2>&1 | Out-File -Encoding utf8 D:\sgw\fence-fix.log
python -I $L release dmn-money-hold
