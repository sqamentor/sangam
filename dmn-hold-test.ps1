$ErrorActionPreference='Continue'
$L="C:/Users/Lokendra Singh/AppData/Local/Temp/claude/D--GITHUB--Project-IFMS/ff9f2caf-1246-4228-ae70-82a16cf209ae/scratchpad/heavy_lock.py"
python -I $L acquire dmn-money-hold "mvn test sangam-packs -am (fix/dmn-money-hold)"
$env:JAVA_HOME="D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"; $env:Path="$env:JAVA_HOME\bin;$env:Path"; $env:TZ="UTC"
Set-Location D:\sgw\dmn-hold\sangam
.\mvnw.cmd -B -ntp -pl sangam-packs -am test 2>&1 | Out-File -Encoding utf8 D:\sgw\dmn-hold-test.log
"EXIT=$LASTEXITCODE" | Out-File -Append -Encoding utf8 D:\sgw\dmn-hold-test.log
python -I $L release dmn-money-hold
