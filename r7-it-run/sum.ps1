param([string]$Log)
$all = Select-String $Log -Pattern 'Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+$|^EXIT' | % Line
$all
Select-String $Log -Pattern '^\[ERROR\]   \w' | Select -First 8 | % { $_.Line.Substring(0, [Math]::Min(300, $_.Line.Length)) }
