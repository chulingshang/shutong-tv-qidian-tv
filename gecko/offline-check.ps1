param(
 [string]$Device = '',
 [string]$JavaHome = 'C:\Program Files\Java\jdk-21'
)
$ErrorActionPreference = 'Stop'
if (-not $Device) {
 & (Join-Path $PSScriptRoot 'host-check.ps1') -JavaHome $JavaHome
 return
}
$d=$Device;adb connect $d
function key($k){if(!((adb -s $d shell 'dumpsys window windows | grep mCurrentFocus') -match 'cn.shutong.kerneltest/cn.shutong.tvreader.Main')){throw 'focus changed'};adb -s $d shell input keyevent $k}
function selected(){adb -s $d shell uiautomator dump /sdcard/sta.xml | Out-Null; if($LASTEXITCODE){throw 'dump'};adb -s $d pull /sdcard/sta.xml ../out/sta.xml 2>$null|Out-Null;if($LASTEXITCODE){throw 'pull'};$text=python -c "import xml.etree.ElementTree as e;print(next((x.get('text') for x in e.parse('../out/sta.xml').iter() if x.get('text') and x.get('selected')=='true'),'-'))";Write-Host $text;return $text}
for($i=0;$i -lt 6;$i++){ $t=selected; if($t -eq '离线试读'){break};if($t -in @('我的书架','搜索','月票榜')){key 20}elseif($t -in @('畅销榜','推荐榜','-')){key 22}else{throw 'unexpected selection'}}
if($t -ne '离线试读'){throw 'not demo'};key 23;$t=selected;if($t -notin @('开始试读','继续阅读')){throw 'not detail'};key 23;key 22;key 21;key 20;adb -s $d logcat -d -s ShuTongA:I|select -Last 18
