$ErrorActionPreference = "Stop"
if (-not (Test-Path "out")) { & "$PSScriptRoot\build.ps1" }
& java -cp "out;lib\*" com.sonora.SonoraApplication
