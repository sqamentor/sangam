$ErrorActionPreference = "Continue"
$lock = "C:\Users\Lokendra Singh\AppData\Local\Temp\claude\D--GITHUB--Project-IFMS\ff9f2caf-1246-4228-ae70-82a16cf209ae\scratchpad\heavy_lock.py"
$java = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8\bin\java.exe"
$log = "D:\GITHUB  Project\sangam-handoff\2026-11-16\r7-it-postgres-decision388-halt-probe-$(Get-Date -Format yyyyMMdd-HHmmss).log"
$cp = (Get-Content D:\sgw\r7-it-run\lbcp.txt -Raw).Trim()
$name = "r7it-pg-halt-probe"
function L($m) { $m | Tee-Object -FilePath $log -Append }
python $lock acquire customwf-r7-it "decision 388 PostgreSQL halt probe (one postgres:17 container, local image)"
try {
  L "CMD: docker run postgres:17 ($name); java Probe old baseline (HEAD) then new baseline on the same database"
  docker run -d --rm --name $name -e POSTGRES_PASSWORD=probe -p 55432:5432 postgres:17 | Out-Null
  for ($i = 0; $i -lt 90; $i++) { $n = (docker logs $name 2>&1 | Select-String "ready to accept connections").Count; if ($n -ge 2) { break }; Start-Sleep 2 }
  L "postgres ready lines: $n"; Start-Sleep 2
  $url = "jdbc:postgresql://127.0.0.1:55432/postgres"
  L "== step 1: OLD baseline (before the fix)"
  & $java -Duser.timezone=UTC -cp $cp D:\sgw\r7-it-run\pgprobe\Probe.java $url postgres probe D:\sgw\r7-it-run\pgprobe\old 2>&1 | % { "$_" } | ? { $_ -match "PROBE|Exception" } | Select-Object -First 4 | % { L $_ }
  L "== DATABASECHANGELOG after the halt"
  docker exec $name psql -U postgres -At -c "SELECT 'applied=' || COUNT(*) FROM databasechangelog" 2>&1 | % { L $_ }
  docker exec $name psql -U postgres -At -c "SELECT 'last=' || id FROM databasechangelog ORDER BY orderexecuted DESC LIMIT 1" 2>&1 | % { L $_ }
  docker exec $name psql -U postgres -At -c "SELECT 'id ' || i || ' applied=' || EXISTS(SELECT 1 FROM databasechangelog WHERE id = i) FROM unnest(ARRAY['0025-01-pg_config','0036-25-cf_reference_move-shared-tenant','0036-26-pg_config-shared-tenant','0036-27-pg_programme-shared-tenant']) i" 2>&1 | % { L $_ }
  docker exec $name psql -U postgres -At -c "SELECT 'pg_config relations: ' || string_agg(n.nspname || '.' || c.relname || '(' || c.relkind::text || ')', ', ') FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE c.relname = 'pg_config'" 2>&1 | % { L $_ }
  docker exec $name psql -U postgres -At -c "SELECT 'to_regclass(PG_CONFIG) -> ' || to_regclass('PG_CONFIG')::oid::regclass::text || ' in ' || (SELECT n.nspname FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE c.oid = to_regclass('PG_CONFIG'))" 2>&1 | % { L $_ }
  L "== step 2: NEW baseline on the same halted database (after the fix)"
  & $java -Duser.timezone=UTC -cp $cp D:\sgw\r7-it-run\pgprobe\Probe.java $url postgres probe D:\sgw\r7-it-run\pgprobe\new 2>&1 | % { "$_" } | ? { $_ -match "PROBE|Exception" } | Select-Object -First 4 | % { L $_ }
  docker exec $name psql -U postgres -At -c "SELECT 'applied=' || COUNT(*) FROM databasechangelog" 2>&1 | % { L $_ }
  docker exec $name psql -U postgres -At -c "SELECT 'id ' || i || ' applied=' || EXISTS(SELECT 1 FROM databasechangelog WHERE id = i) FROM unnest(ARRAY['0046-01-pg_config-rename','0036-26-pg_config-shared-tenant','0036-53-hrm_task-shared-tenant']) i" 2>&1 | % { L $_ }
  docker exec $name psql -U postgres -At -c "SELECT 'PG_PROGRAMME_CONFIG -> ' || (SELECT n.nspname FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE c.oid = to_regclass('PG_PROGRAMME_CONFIG')) || ', public.pg_config exists=' || (to_regclass('public.pg_config') IS NOT NULL)" 2>&1 | % { L $_ }
  L "== step 3: NEW baseline on a fresh database"
  docker exec $name psql -U postgres -At -c "CREATE DATABASE fresh" 2>&1 | % { L $_ }
  & $java -Duser.timezone=UTC -cp $cp D:\sgw\r7-it-run\pgprobe\Probe.java "jdbc:postgresql://127.0.0.1:55432/fresh" postgres probe D:\sgw\r7-it-run\pgprobe\new 2>&1 | % { "$_" } | ? { $_ -match "PROBE|Exception" } | Select-Object -First 4 | % { L $_ }
  docker exec $name psql -U postgres -d fresh -At -c "SELECT 'fresh applied=' || COUNT(*) FROM databasechangelog" 2>&1 | % { L $_ }
} finally {
  docker stop $name 2>&1 | Out-Null
  L "EXIT: done"
  python $lock release customwf-r7-it
}



