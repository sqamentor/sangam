# Read-only merge dry run: writes only unreferenced git objects (merge-tree trees, commit-tree commits).
# No ref, branch, index, worktree or checkout is touched.
param([string]$Order = "A")
$g = "D:/sgw/next-image"
$out = "D:/sgw/studies-2026-11-21/merge-dry-run"
$base = "42439c36f6dd1f425d8a313cfa25fd980ab06254"
$tips = [ordered]@{
  "office-fc"    = "d045e7c9e7fa712b6f34b7cf2889c99b0e1b6754"
  "sandbox-bill" = "0524cddc46836f11ae646a62ce200585d1817cf0"
  "packs-boot"   = "bbc6a7e47baad5d70816a04be891521e3da63c07"
  "seat-left"    = "926c97ceafe30184401842666f7e7dfeaa9a88ee"
  "parked-dec"   = "1cc66b2f72c8abf25f22915f02c7545c3c4eee0e"
  "loader-walk"  = "8690ade9a8e7ce6a96a68c0250528518b936bfac"
  "menu-guard"   = "7c5776113c1d3a519a5c7565149615d846fc89a2"
}
$orders = @{
  "A" = @("office-fc","sandbox-bill","packs-boot","seat-left","parked-dec","loader-walk","menu-guard")
  "B" = @("sandbox-bill","packs-boot","seat-left","parked-dec","loader-walk","menu-guard")
}
if ($args.Count -gt 0) { }
$seq = $orders[$Order]
if ($env:DRYRUN_ORDER_LIST) { $seq = $env:DRYRUN_ORDER_LIST -split "," }
$prev = $base
$log = @()
$i = 0
foreach ($lane in $seq) {
  $i++
  $tip = $tips[$lane]
  $res = @(git -C $g merge-tree --write-tree --name-only --messages $prev $tip 2>&1)
  $code = $LASTEXITCODE
  $tree = $res[0]
  $rest = @()
  if ($res.Count -gt 1) { $rest = $res[1..($res.Count-1)] }
  $conflictFiles = @()
  foreach ($l in $rest) { if ($l -eq "") { break }; $conflictFiles += $l }
  $msgs = $rest | Where-Object { $_ -match "CONFLICT" }
  if ($code -eq 0) {
    $c = git -C $g commit-tree $tree -p $prev -p $tip -m "dry-run $Order step $i $lane"
    $log += "STEP $i $lane tip=$tip prev=$prev => CLEAN tree=$tree commit=$c"
    $prev = $c
  } elseif ($code -eq 1) {
    $log += "STEP $i $lane tip=$tip prev=$prev => CONFLICT tree=$tree (lane left out; chain continues from $prev)"
    foreach ($f in $conflictFiles) { $log += "    conflicted: $f" }
    foreach ($m in $msgs) { $log += "    msg: $m" }
  } else {
    $log += "STEP $i $lane => ERROR exit=$code : $($res -join ' / ')"
  }
}
$log += "FINAL $Order commit=$prev"
$log | Set-Content -Encoding utf8 "$out/chain-$Order.txt"
$log
