$ErrorActionPreference = "Continue"
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$java = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8\bin\java.exe"
$log = "D:\GITHUB  Project\sangam-handoff\2026-11-16\r7-it-mysql-auth-probe-$(Get-Date -Format yyyyMMdd-HHmmss).log"
$cp = "C:\Users\Lokendra Singh\.m2\repository\org\mariadb\jdbc\mariadb-java-client\3.5.11\mariadb-java-client-3.5.11.jar"
$name = "r7it-mysql-auth-probe"
function L($m) { $m | Tee-Object -FilePath $log -Append }
python $lock acquire customwf-r7-it "MySQL 8.4 auth probe (one mysql:8.4 container, local image, about 2 minutes)"
try {
  L "CMD: docker run --pull=never mysql:8.4 as Testcontainers configures it (MYSQL_USER/PASSWORD/ROOT_PASSWORD=sangam); MariaDB Connector/J 3.5.11"
  docker run -d --rm --pull=never --name $name -e MYSQL_DATABASE=sangam -e MYSQL_USER=sangam -e MYSQL_PASSWORD=sangam -e MYSQL_ROOT_PASSWORD=sangam -p 53306:3306 mysql:8.4 --character-set-server=utf8mb4 --collation-server=utf8mb4_bin --transaction-isolation=READ-COMMITTED | Out-Null
  for ($i = 0; $i -lt 90; $i++) { $n = (docker logs $name 2>&1 | Select-String "ready for connections").Count; if ($n -ge 2) { break }; Start-Sleep 2 }
  L "mysql ready lines: $n"; Start-Sleep 3
  & $java -cp $cp D:\sgw\r7-it-run\myprobe\MyProbe.java "jdbc:mariadb://127.0.0.1:53306/sangam?permitMysqlScheme" 2>&1 | % { "$_" } | ? { $_ -match "PROBE|Exception" } | % { L $_ }
  L "EXIT: done"
} finally {
  docker rm -f $name 2>&1 | Out-Null
  python $lock release customwf-r7-it
}
