# Print every conflict region (with context) of a file inside a merge-tree result tree. Read-only.
param([string]$Tree, [string]$Path, [int]$Ctx = 4, [int]$MaxLine = 400)
$g = "D:/sgw/next-image"
$lines = @(git -C $g show "${Tree}:${Path}")
$regions = @()
$start = -1
for ($i = 0; $i -lt $lines.Count; $i++) {
  if ($lines[$i] -match '^<<<<<<< ') { $start = $i }
  elseif ($lines[$i] -match '^>>>>>>> ' -and $start -ge 0) { $regions += ,@($start, $i); $start = -1 }
}
"$Path : $($regions.Count) conflict region(s), $($lines.Count) lines"
foreach ($r in $regions) {
  $s = [Math]::Max(0, $r[0] - $Ctx); $e = [Math]::Min($lines.Count - 1, $r[1] + $Ctx)
  "----- region lines $($r[0]+1)-$($r[1]+1)"
  for ($i = $s; $i -le $e; $i++) {
    $t = $lines[$i]; if ($t.Length -gt $MaxLine) { $t = $t.Substring(0, $MaxLine) + " ...[cut]" }
    "{0,5}: {1}" -f ($i + 1), $t
  }
}
