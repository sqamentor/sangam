#!/bin/bash
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/flaky-logs; cd /d/sgw/wt-flaky/sangam
python -I "$L" acquire coreness-sd659 "EV-M-1503 W-24/W-12: build, H2 core integration rest-core rest packs server, GiaFunds x10, Oracle server IT lane in D:/sgw/wt-flaky"
mvn -o -B install -DskipTests -pl sangam-server -am > $O/build.log 2>&1; b=$?; echo "build=$b" > $O/rc
if [ $b = 0 ]; then
for i in 1 2 3 4 5 6 7 8 9 10; do mvn -o -B test -pl sangam-server -Dtest=GiaFundsThroughEveryStageAgainstServerTest > $O/giafunds-$i.log 2>&1; echo "gia$i=$?" >> $O/rc; done
for m in sangam-core sangam-integration sangam-rest-core sangam-rest sangam-packs sangam-server; do n=${m#sangam-}; mvn -o -B test -pl $m > $O/$n.log 2>&1; echo "$n=$?" >> $O/rc; done
export SANGAM_ACCEPT_ORACLE_FREE_TERMS=Y SANGAM_IT_IMAGE_ORACLE=gvenzl/oracle-free:23-slim-faststart SANGAM_IT_DB=oracle
mvn -o -B -ntp verify -pl sangam-server -Psangam-db-it,sangam-it-only,oracle-it -Dsangam.db=oracle > $O/oracle-server.log 2>&1; echo "oracle=$?" >> $O/rc
fi
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/rc
