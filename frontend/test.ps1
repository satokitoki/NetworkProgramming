param([switch]$Capture)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force -Path 'out-test' | Out-Null
    $sources = @(Get-ChildItem -LiteralPath 'src','tests','../src/common','../src/server' -Filter '*.java' -Recurse | ForEach-Object FullName)
    & javac --release 17 -encoding UTF-8 -Xlint:all -d out-test $sources
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
    $javaOptions = @()
    if ($Capture) { $javaOptions += '-Dchatchat.capture=true' }
    foreach ($test in @('ConnectionIntegrationTest','WindowIntegrationTest','DollGameIntegrationTest')) {
        & java @javaOptions -cp out-test "chatchat.client.$test"
        if ($LASTEXITCODE -ne 0) { throw "$test failed." }
    }
} finally { Pop-Location }
