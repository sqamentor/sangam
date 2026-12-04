#!/bin/bash
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/w0809-logs; cd /d/sgw/wt-w0809/sangam
python -I "$L" acquire coreness-sd659 "W-08/W-09 FieldPull root fix: server test-compile, class x3, H2 reactor, Oracle 3 ITs in D:/sgw/wt-w0809"
echo "lock=$?" > $O/run7-rc
mvn -o -B -q test-compile -pl sangam-server -am > $O/run7-compile.log 2>&1; rc=$?; echo "compile=$rc" >> $O/run7-rc
if [ $rc = 0 ]; then
  for i in 1 2 3; do
    mvn -o -B test -pl sangam-server -am -Dtest=FieldPullWritesOnlyLastSeenH2Test -Dsurefire.failIfNoSpecifiedTests=false > $O/run7-fieldpull-$i.log 2>&1; echo "fieldpull$i=$?" >> $O/run7-rc
  done
  mvn -o -B -fae verify -DskipITs -pl sangam-core,sangam-engine,sangam-rest-core,sangam-rest,sangam-packs,sangam-server -am > $O/run7-h2.log 2>&1; echo "h2reactor=$?" >> $O/run7-rc
  export SANGAM_ACCEPT_ORACLE_FREE_TERMS=Y SANGAM_IT_IMAGE_ORACLE='gvenzl/oracle-free:23-slim-faststart' SANGAM_IT_DB=oracle
  mvn -B -ntp -o -fae verify -pl sangam-server -am -Psangam-db-it,sangam-it-only,oracle-it -Dsangam.db=oracle -Dit.test='IfmsPacksIT,PlugAndPlayIT,E5OutboxInboxIT' -Dfailsafe.failIfNoSpecifiedTests=false > $O/run7-oracle.log 2>&1; echo "oracle=$?" >> $O/run7-rc
fi
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/run7-rc
