$old=$env:PATH; $env:PATH='C:\Program Files\Git\bin;C:\Program Files\Git\usr\bin;'+$env:PATH
Set-Location D:\sgw\parked-dec\sangam\deploy\licence
python -I -m unittest discover -s . -p "test_*.py" *> D:\sgw\parked-dec-evidence\e3-gitbash-suite.log
Set-Location D:\sgw\parked-dec
git status --short --ignored | Where-Object { $_ -notmatch 'target/|__pycache__' } | Out-File D:\sgw\parked-dec-evidence\e3-gitbash-status.log -Encoding utf8
Get-ChildItem -Recurse -Force -File -Depth 5 . -Filter x -ErrorAction SilentlyContinue | Where-Object { $_.FullName -notmatch 'node_modules|\\target\\|\\\.git\\' } | ForEach-Object FullName | Out-File D:\sgw\parked-dec-evidence\e3-gitbash-status.log -Append -Encoding utf8
