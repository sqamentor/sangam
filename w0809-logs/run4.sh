#!/bin/bash
L="/c/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
export JAVA_HOME="/d/GITHUB  Project/.tools/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8/jdk-25.0.5+8"
export PATH="$JAVA_HOME/bin:/d/GITHUB  Project/.tools/apache-maven-3.10.0/bin:$PATH"
O=/d/sgw/w0809-logs; cd /d/sgw/wt-w0809/sangam
python -I "$L" acquire coreness-sd659 "W-08/W-09 EV-M-1521: sangam-packs unit tests (H2) in D:/sgw/wt-w0809"
echo "lock=$?" > $O/run4-rc
mvn -o -B -fae test -pl sangam-packs -am > $O/run4-packs.log 2>&1; echo "packs=$?" >> $O/run4-rc
python -I "$L" release coreness-sd659; echo "released=$?" >> $O/run4-rc
