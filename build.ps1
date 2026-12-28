# Compiles, tests and packages the plugin. Needs a JDK 25 (pass -Jdk or set JAVA_HOME).
param([string]$Jdk = $env:JAVA_HOME)

$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$server = Resolve-Path '..\..\server'
if (-not (Test-Path -LiteralPath "$Jdk\bin\javac.exe")) { throw 'JDK not found. Use -Jdk <folder>.' }

if (Test-Path -LiteralPath 'build') { Remove-Item -LiteralPath 'build' -Recurse -Force }
New-Item -ItemType Directory -Path 'build\classes', 'build\test' | Out-Null

# The server jar itself is needed for the few calls the Paper API does not offer.
$classpath = (Get-ChildItem "$server\libraries", "$server\versions" -Recurse -Filter '*.jar' | ForEach-Object FullName) -join ';'
$sources = Get-ChildItem 'src' -Recurse -Filter '*.java' | ForEach-Object FullName
& "$Jdk\bin\javac.exe" -encoding UTF-8 --release 25 -Xlint:deprecation -cp $classpath -d 'build\classes' $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }

& "$Jdk\bin\javac.exe" -encoding UTF-8 -cp 'build\classes' -d 'build\test' 'test\TreeTest.java'
if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
& "$Jdk\bin\java.exe" -ea -cp 'build\classes;build\test' TreeTest
if ($LASTEXITCODE -ne 0) { throw 'Tests failed.' }

Copy-Item 'resources\*' 'build\classes'
& "$Jdk\bin\jar.exe" --create --file 'build\LagLegalMastery.jar' -C 'build\classes' .
if ($LASTEXITCODE -ne 0) { throw 'Packaging failed.' }
'build\LagLegalMastery.jar'
