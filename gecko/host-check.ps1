param([string]$JavaHome = 'C:\Program Files\Java\jdk-21')
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$sourceRoot = Join-Path $PSScriptRoot 'src\main\java\cn\shutong\tvreader'
$classes = Join-Path $repo 'out\host-tests'
$json = Join-Path $repo 'out\json-20240303.jar'
$javac = Join-Path $JavaHome 'bin\javac.exe'
$java = Join-Path $JavaHome 'bin\java.exe'
foreach ($required in @($json,$javac,$java)) { if (-not (Test-Path -LiteralPath $required -PathType Leaf)) { throw "Required offline dependency missing: $required" } }
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$names = @('MiMoSpeech','MiMoVoices','SpeechText','ReaderKeys','ShelfSort','SpeechConnection','SpeechTiming','LoginRoute')
$sources = @($names | ForEach-Object { Join-Path $sourceRoot ($_+'.java') })
$sources += Join-Path $PSScriptRoot 'ThemePalette.java'
$tests = @('MiMoSpeechTest','MiMoVoicesTest','SpeechTextTest','ReaderKeysTest','ShelfSortTest','SpeechConnectionTest','SpeechTimingTest','LoginRouteTest','ThemePaletteTest')
$testSources = @($tests | ForEach-Object { Join-Path $PSScriptRoot ($_+'.java') })
$testSources += Join-Path $PSScriptRoot 'SpeechPrefetchTest.java'
$testSources += Join-Path $repo 'test\PagesTest.java'
$sources += Join-Path $repo 'src\Pages.java'
& $javac -encoding UTF-8 -cp $json -d $classes @sources @testSources
if ($LASTEXITCODE -ne 0) { throw "Host regression compilation failed: $LASTEXITCODE" }
$cp = $classes + [IO.Path]::PathSeparator + $json
foreach ($test in ($tests + @('SpeechPrefetchTest','PagesTest'))) {
 $package = if ($test -eq 'SpeechTimingTest') { '' } else { 'cn.shutong.tvreader.' }
 & $java -ea -cp $cp ($package+$test)
 if ($LASTEXITCODE -ne 0) { throw "${test} failed: $LASTEXITCODE" }
}
foreach ($test in @('bridge-test.cjs','shelf-test.cjs','theme-test.cjs')) {
 & node (Join-Path $PSScriptRoot $test)
 if ($LASTEXITCODE -ne 0) { throw "${test} failed: $LASTEXITCODE" }
}
& (Join-Path $PSScriptRoot 'playback-tests\run.ps1') -JavaHome $JavaHome -JsonJar $json
Write-Host 'Host offline regression suite passed; no device connected or modified.'
