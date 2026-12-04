# Read-only pairwise merge-tree matrix of lane tips (objects only, no refs).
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
$names = @($tips.Keys)
$log = @()
# sandbox-bill is based on 2c07f047; first merge it onto the base so every pair is judged on top of 42439c36
$sbTree = @(git -C $g merge-tree --write-tree $base $tips["sandbox-bill"])[0]
$sbOnBase = git -C $g commit-tree $sbTree -p $base -p $tips["sandbox-bill"] -m "dry-run sandbox-bill on base"
$log += "sandbox-bill merged onto base: tree=$sbTree commit=$sbOnBase"
for ($i = 0; $i -lt $names.Count; $i++) {
  for ($j = $i + 1; $j -lt $names.Count; $j++) {
    $a = $names[$i]; $b = $names[$j]
    $ta = $tips[$a]; if ($a -eq "sandbox-bill") { $ta = $sbOnBase }
    $tb = $tips[$b]; if ($b -eq "sandbox-bill") { $tb = $sbOnBase }
    $res = @(git -C $g merge-tree --write-tree --name-only --messages $ta $tb 2>&1)
    $code = $LASTEXITCODE
    if ($code -eq 0) { $log += "PAIR $a x $b => CLEAN" }
    elseif ($code -eq 1) {
      $files = @(); foreach ($l in $res[1..($res.Count-1)]) { if ($l -eq "") { break }; $files += $l }
      $log += "PAIR $a x $b => CONFLICT tree=$($res[0]) files: $($files -join '; ')"
    } else { $log += "PAIR $a x $b => ERROR $code $($res -join ' / ')" }
  }
}
$log | Set-Content -Encoding utf8 "$out/pairs.txt"
$log
