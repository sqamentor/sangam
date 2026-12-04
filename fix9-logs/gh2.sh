#!/bin/bash
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/fix9-logs; cd /d/sgw/wt-fix9/sangam
python -I "$L" acquire coreness-sd659 "EV-M-1431 fix9: GetHandlersNeverWriteTest (H2) in D:/sgw/wt-fix9"
mvn -o -B test -pl sangam-server -Dtest=GetHandlersNeverWriteTest > $O/gh3.log 2>&1; echo "gh=$?" >> $O/gh3rc
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/gh3rc
