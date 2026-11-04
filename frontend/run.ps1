$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force -Path 'out' | Out-Null
    $sources = @(Get-ChildItem -LiteralPath 'src','../src/common' -Filter '*.java' -Recurse | ForEach-Object FullName)
    & javac --release 17 -encoding UTF-8 -d out $sources
    if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
    & java -cp out chatchat.client.ChatClientMain
    if ($LASTEXITCODE -ne 0) { throw 'ChatChat exited with an error.' }
} finally { Pop-Location }
