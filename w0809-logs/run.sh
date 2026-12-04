#!/bin/bash
# W-08/W-09 (EV-M-1501/1502) regression on core/w-08-09 in D:/sgw/wt-w0809: H2 suites, then the Oracle server IT lane
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/w0809-logs; cd /d/sgw/wt-w0809/sangam
python -I "$L" acquire coreness-sd659 "W-08/W-09 EV-M-1501/1502: H2 core engine rest-core rest packs server GetHandlers + Oracle server IT lane in D:/sgw/wt-w0809"
rc=$?; echo "lock=$rc" > $O/rc
if [ $rc != 0 ]; then exit 9; fi
mvn -o -B -fae verify -DskipITs -pl sangam-core,sangam-engine,sangam-rest-core,sangam-rest,sangam-packs,sangam-server -am > $O/h2-reactor.log 2>&1; echo "h2reactor=$?" >> $O/rc
b=0
if [ $b = 0 ]; then
  mvn -o -B -fae test -pl sangam-server -am -Dtest=GetHandlersNeverWriteTest -Dsurefire.failIfNoSpecifiedTests=false > $O/h2-gethandlers.log 2>&1; echo "gethandlers=$?" >> $O/rc
  export SANGAM_ACCEPT_ORACLE_FREE_TERMS=Y SANGAM_IT_IMAGE_ORACLE='gvenzl/oracle-free:23-slim-faststart' SANGAM_IT_DB=oracle
  echo "START $(date -Iseconds) mvn -B -ntp -o -fae verify -Psangam-db-it,sangam-it-only,oracle-it -Dsangam.db=oracle" > $O/oracle.log
  mvn -B -ntp -o -fae verify -Psangam-db-it,sangam-it-only,oracle-it -Dsangam.db=oracle >> $O/oracle.log 2>&1; echo "oracle=$?" >> $O/rc
  echo "END $(date -Iseconds)" >> $O/oracle.log
fi
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/rc
