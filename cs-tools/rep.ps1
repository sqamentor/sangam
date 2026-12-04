function Rep([string]$f,[string]$old,[string]$new){
  $p=(Resolve-Path $f).Path; $t=[IO.File]::ReadAllText($p)
  $nl = if($t.Contains("`r`n")){"`r`n"}else{"`n"}
  $old=$old.Replace("`r`n","`n").Replace("`n",$nl); $new=$new.Replace("`r`n","`n").Replace("`n",$nl)
  $i=$t.IndexOf($old); if($i -lt 0){ throw "anchor not found in $f" }
  if($t.IndexOf($old,$i+1) -ge 0){ throw "anchor not unique in $f" }
  [IO.File]::WriteAllText($p,$t.Remove($i,$old.Length).Insert($i,$new),(New-Object Text.UTF8Encoding($false)))
  "edited $f"
}
