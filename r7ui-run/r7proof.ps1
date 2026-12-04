function Proof([string]$Name, [string[]]$Files, [string]$Tests, [string]$Pl, [hashtable]$Swap = @{}) {
  $bak = Join-Path $run "bak-$Name"
  if (Test-Path $bak) { Remove-Item -Recurse -Force $bak }
  try {
    foreach ($f in $Files) {
      $dst = Join-Path $bak $f
      New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
      Copy-Item (Join-Path $root $f) $dst
      $target = Join-Path $root $f
      cmd /c "git -C `"$root`" show `"HEAD:sangam/$f`" > `"$target`""
      if ($LASTEXITCODE -ne 0) { throw "git show failed for $f" }
      (Get-Item $target).LastWriteTime = Get-Date
    }
    foreach ($k in $Swap.Keys) {
      $dst = Join-Path $bak "swap-$($k -replace '[\\/]', '_')"
      Copy-Item (Join-Path $root $k) $dst
      Copy-Item $Swap[$k] (Join-Path $root $k) -Force
    }
    Note "REVERTED $Name ($($Files.Count) files)"
    Mvn "$run\proof-$Name.log" @('-pl', $Pl, '-am', 'test', "-Dtest=$Tests", '-Dsurefire.failIfNoSpecifiedTests=false')
  } finally {
    foreach ($f in $Files) {
      $src = Join-Path $bak $f
      if (Test-Path $src) { Copy-Item $src (Join-Path $root $f) -Force; (Get-Item (Join-Path $root $f)).LastWriteTime = Get-Date }
    }
    foreach ($k in $Swap.Keys) {
      $src = Join-Path $bak "swap-$($k -replace '[\\/]', '_')"
      if (Test-Path $src) { Copy-Item $src (Join-Path $root $k) -Force; (Get-Item (Join-Path $root $k)).LastWriteTime = Get-Date }
    }
    Note "RESTORED $Name"
  }
}
