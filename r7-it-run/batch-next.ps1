& D:\sgw\r7-it-run\unit-one.ps1 -Tag payee-after -Modules sangam-config -Tests "PayeeConnectorResultNamesTest,ConfigConnectorReadOnlyTest"
foreach ($db in "postgres","oracle","sqlserver2025") { & D:\sgw\r7-it-run\chunks.ps1 -Lane $db -Only "A-contracts,B-engine,B2-e2" }
& D:\sgw\r7-it-run\chunks.ps1 -Lane mysql -Only "A-contracts,B-engine,B2-e2"
& D:\sgw\r7-it-run\chunks.ps1 -Lane sqlserver -Only "B-engine,B2-e2"
foreach ($db in "postgres","oracle","sqlserver2025","mysql") { & D:\sgw\r7-it-run\chunks.ps1 -Lane $db -Only "C-e16a,D-e16bc,E-e17,F-platform" }
"BATCH DONE"
