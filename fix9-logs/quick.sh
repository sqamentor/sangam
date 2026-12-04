#!/bin/bash
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/fix9-logs; cd /d/sgw/wt-fix9/sangam
python -I "$L" acquire coreness-sd659 "EV-M-1429/1430/1431 fix9: build + 4 server classes (H2) in D:/sgw/wt-fix9"
mvn -o -B install -DskipTests -pl sangam-server -am > $O/qbuild.log 2>&1; b=$?; echo "qbuild=$b" > $O/qrc
[ $b = 0 ] && { mvn -o -B test -pl sangam-server -Dtest='GetHandlersNeverWriteTest,OfficeSeatFailClosedAgainstServerTest,LoaderWalkthroughAgainstServerTest,GiaFundsThroughEveryStageAgainstServerTest' > $O/quick.log 2>&1; echo "quick=$?" >> $O/qrc; }
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/qrc
