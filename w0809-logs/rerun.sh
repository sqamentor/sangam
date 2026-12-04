#!/bin/bash
# targeted reruns after the negative-test fix and the CallerVariableWritePaths entry (W-08/W-09)
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/w0809-logs; cd /d/sgw/wt-w0809/sangam
python -I "$L" acquire coreness-sd659 "W-08/W-09 targeted reruns (H2 2 classes, Oracle IfmsPacksIT+E5OutboxInboxIT) in D:/sgw/wt-w0809"
echo "lock=$?" > $O/rerun-rc
mvn -o -B -fae test -pl sangam-server -am -Dtest=CallerVariableWritePathsTest,FieldPullWritesOnlyLastSeenH2Test -Dsurefire.failIfNoSpecifiedTests=false > $O/rerun-h2.log 2>&1; echo "h2=$?" >> $O/rerun-rc
export SANGAM_ACCEPT_ORACLE_FREE_TERMS=Y SANGAM_IT_IMAGE_ORACLE='gvenzl/oracle-free:23-slim-faststart' SANGAM_IT_DB=oracle
mvn -B -ntp -o -fae verify -pl sangam-server -am -Psangam-db-it,sangam-it-only,oracle-it -Dsangam.db=oracle -Dit.test=IfmsPacksIT,E5OutboxInboxIT -Dfailsafe.failIfNoSpecifiedTests=false > $O/rerun-oracle.log 2>&1; echo "oracle=$?" >> $O/rerun-rc
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/rerun-rc
