$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if(!$env:ANDROID_SDK_ROOT){$env:ANDROID_SDK_ROOT="$env:USERPROFILE\android-sdk"}
if(!$env:JAVA_HOME){$env:JAVA_HOME='C:\Program Files\Java\jdk-21'}
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
$bt="$env:ANDROID_SDK_ROOT\build-tools\34.0.0";$jar="$env:ANDROID_SDK_ROOT\platforms\android-34\android.jar"
function run($cmd){ & $cmd @args; if($LASTEXITCODE){throw "$cmd failed: $LASTEXITCODE"} }
$dir='out/'+[guid]::NewGuid().ToString('N');New-Item -Type Directory "$dir/classes","$dir/dex"|Out-Null
run "$bt/aapt.exe" package -f -M AndroidManifest.xml -I $jar -S res -A assets -F "$dir/base.apk"
run javac -parameters -encoding UTF-8 --release 8 -classpath $jar -d "$dir/classes" src/Main.java src/Pages.java
run jar cf "$dir/app.jar" '-C' "$dir/classes" .
run "$bt/d8.bat" --lib $jar --min-api 21 --output "$dir/dex" "$dir/app.jar"
run jar uf "$dir/base.apk" '-C' "$dir/dex" classes.dex
run "$bt/zipalign.exe" -f 4 "$dir/base.apk" "$dir/aligned.apk"
if(!(Test-Path private)){mkdir private|Out-Null}
if(!(Test-Path private/key.jks)){
 $env:STPASS=[guid]::NewGuid().ToString('N');$env:STPASS|ConvertTo-SecureString -AsPlainText -Force|ConvertFrom-SecureString|Set-Content private/pass.dpapi
 run keytool -genkeypair -alias reader -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=ShuTong TV' -keystore private/key.jks '-storepass:env' STPASS '-keypass:env' STPASS
}else{$env:STPASS=[System.Net.NetworkCredential]::new('',((Get-Content private/pass.dpapi)|ConvertTo-SecureString)).Password}
try{run "$bt/apksigner.bat" sign --ks private/key.jks --ks-pass env:STPASS --out ShuTong-TV.apk "$dir/aligned.apk"}finally{$env:STPASS=$null}
run "$bt/apksigner.bat" verify --verbose ShuTong-TV.apk
Get-FileHash ShuTong-TV.apk
