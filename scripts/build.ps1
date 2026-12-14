$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path "out" | Out-Null
$sources = Get-ChildItem -Path "src\main\java" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
if (-not $sources) { throw "No Java source files found." }
& javac -encoding UTF-8 -cp "lib\*" -d "out" $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "SONORA compiled successfully ($($sources.Count) files)." -ForegroundColor Green
