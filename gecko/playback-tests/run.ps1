param(
    [string]$JavaHome = "C:\Program Files\Java\jdk-21",
    [string]$JsonJar = ""
)
$ErrorActionPreference = "Stop"
$repo = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$sourceRoot = Join-Path $repo "gecko\src\main\java\cn\shutong\tvreader"
$output = Join-Path $repo "out\playback-tests"
$classes = Join-Path $output "classes"
if (-not $JsonJar) { $JsonJar = Join-Path $repo "out\json-20240303.jar" }
if (-not (Test-Path -LiteralPath $JsonJar -PathType Leaf)) { throw "JSON jar missing: $JsonJar. Supply -JsonJar or restore out/json-20240303.jar; this runner downloads nothing." }
$javac = Join-Path $JavaHome "bin\javac.exe"
$java = Join-Path $JavaHome "bin\java.exe"
if (-not (Test-Path -LiteralPath $javac -PathType Leaf)) { throw "JDK not found: $javac. Pass -JavaHome." }
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$production = @("SpeechReader.java", "SpeechText.java", "SpeechConnection.java", "SpeechTiming.java", "MiMoSpeech.java") | ForEach-Object { Join-Path $sourceRoot $_ }
$testSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot "src") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName })
& $javac -encoding UTF-8 -cp $JsonJar -d $classes @production @testSources
if ($LASTEXITCODE -ne 0) { throw "Playback test compilation failed (exit $LASTEXITCODE)" }
$classPath = $classes + [IO.Path]::PathSeparator + $JsonJar
& $java -ea "-Dplayback.test.output=$output" -cp $classPath cn.shutong.tvreader.SpeechReaderPlaybackTest
if ($LASTEXITCODE -ne 0) { throw "Playback regression failed (exit $LASTEXITCODE)" }
