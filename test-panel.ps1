$d='192.168.2.125:5555'
function front { (adb -s $d shell 'dumpsys window windows | grep mCurrentFocus') -match 'cn.shutong.kerneltest/cn.shutong.tvreader.Main' }
function nativeTree {
 if(!(front)){throw 'Not in ShuTong A'}
 adb -s $d shell 'uiautomator dump /sdcard/st-panel.xml'|Out-Null
 $tree=[xml]((adb -s $d exec-out cat /sdcard/st-panel.xml) -join '')
 $app=$tree.SelectNodes('//node[@package="cn.shutong.kerneltest"]')
 if(!$app.Count -or $tree.SelectNodes('//node[contains(@class,"WebView")]').Count){throw 'Not on native UI'}
 $script:labels=@($app|Where-Object {$_.text}|ForEach-Object {$_.text})
 $script:focusLabel=@($app|Where-Object {$_.focused -eq 'true'}|ForEach-Object {if($_.text){$_.text}else{$_.'content-desc'}})
 Write-Host "focus: $focusLabel"; Write-Host ($labels -join ' / ')
}
function keys([int[]]$codes){if(!(front)){throw 'Not in ShuTong A'};foreach($key in $codes){adb -s $d shell input keyevent $key;if($LASTEXITCODE){throw 'key failed'}}}
function shot([string]$id){if(!(front) -or $id -notmatch '^folio[0-9]+(menu|filter|rank)$'){throw 'Unexpected screen'};adb -s $d shell "screencap -p /sdcard/$id.png";adb -s $d pull /sdcard/$id.png "$id.png"}
function logs {adb -s $d logcat -d -s ShuTongA:I|Select-String '(rank ready=|rank request=|rank options=|genres |list |account status=|filter |desk item=|folio )' | Select-Object -Last 10}
