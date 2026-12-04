#!/bin/bash
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/fix9-logs; cd /d/sgw/wt-fix9/sangam
python -I "$L" acquire coreness-sd659 "EV-M-1429/1430/1431 fix9 final: build, core, rest-core, rest, packs, server, GiaFunds x3 (H2) in D:/sgw/wt-fix9"
mvn -o -B install -DskipTests -pl sangam-server -am > $O/build.log 2>&1; b=$?; echo "build=$b" > $O/rc
if [ $b = 0 ]; then
for m in sangam-core sangam-rest-core sangam-rest sangam-packs sangam-server; do n=${m#sangam-}; mvn -o -B test -pl $m > $O/$n.log 2>&1; echo "$n=$?" >> $O/rc; done
for i in 1 2 3; do mvn -o -B test -pl sangam-server -Dtest=GiaFundsThroughEveryStageAgainstServerTest > $O/giafunds-$i.log 2>&1; echo "gia$i=$?" >> $O/rc; done
fi
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/rc
