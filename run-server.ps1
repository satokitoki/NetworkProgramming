param([int]$Port = 5000)
$ErrorActionPreference = 'Stop'
if ($Port -lt 1 -or $Port -gt 65535) { throw 'Port must be between 1 and 65535.' }
Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force -Path 'out' | Out-Null
    $sources = @(Get-ChildItem -LiteralPath 'src/common','src/server' -Filter '*.java' -Recurse | ForEach-Object FullName)
    & javac --release 17 -encoding UTF-8 -d out $sources
    if ($LASTEXITCODE -ne 0) { throw 'Server compilation failed.' }
    & java -cp out server.ChatServer $Port
    if ($LASTEXITCODE -ne 0) { throw 'Server exited with an error.' }
} finally { Pop-Location }
