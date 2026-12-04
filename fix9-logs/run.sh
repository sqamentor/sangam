#!/bin/bash
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/fix9-logs
cd /d/sgw/wt-fix9/sangam
python -I "$L" acquire coreness-sd659 "EV-M-1429 fix9: build + full packs + full server (H2) + GiaFunds x3 in D:/sgw/wt-fix9"
mvn -o -B install -DskipTests -pl sangam-server -am > $O/build.log 2>&1; b=$?
echo "build=$b" > $O/rc
if [ $b = 0 ]; then
mvn -o -B test -pl sangam-packs > $O/packs.log 2>&1; echo "packs=$?" >> $O/rc
mvn -o -B test -pl sangam-server > $O/server.log 2>&1; echo "server=$?" >> $O/rc
for i in 1 2 3; do mvn -o -B test -pl sangam-server -Dtest=GiaFundsThroughEveryStageAgainstServerTest > $O/giafunds-$i.log 2>&1; echo "gia$i=$?" >> $O/rc; done
fi
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/rc
