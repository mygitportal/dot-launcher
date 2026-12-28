# Usage (Windows PowerShell): powershell -ExecutionPolicy Bypass -File scripts\build-test.ps1 -Code 49 -Name 4.1-dev6
# Builds the "Dot Test" APK (package id.dot.launcher.uitest) into build\DotLauncher-uitest.apk; see handoff section 7.
# Needs ANDROID_HOME (default C:\android) with build-tools 35.0.0 and platforms android-35, a JDK and zip on PATH, and the
# test key in %USERPROFILE%\.dot-test-key (test.jks, alias dottest, password in the file "pass"). Never a release key.
param([Parameter(Mandatory)][int]$Code, [Parameter(Mandatory)][string]$Name, [string]$Sdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { 'C:\android' }))
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot; Set-Location $repo
$BT = "$Sdk\build-tools\35.0.0"; $PL = "$Sdk\platforms\android-35\android.jar"; $KEY = "$env:USERPROFILE\.dot-test-key"
# A new folder per build: the owner's permission rules block recursive deletes.
$O = "$repo\build\test-apk\" + (Get-Date -Format 'yyyyMMdd-HHmmss')
New-Item -ItemType Directory -Force "$O\classes", "$O\dex", "$O\gen" | Out-Null
$m = (Get-Content -Raw app\src\main\AndroidManifest.xml) -replace '<manifest ', "<manifest package=`"id.dot.launcher`" android:versionCode=`"$Code`" android:versionName=`"$Name`" " -replace 'android:label="Dot Launcher"', 'android:label="Dot Test"'
[IO.File]::WriteAllText("$O\AndroidManifest.xml", $m)
& "$BT\aapt2.exe" compile --dir app\src\main\res -o "$O\res.zip"; if ($LASTEXITCODE) { throw 'aapt2 compile' }
& "$BT\aapt2.exe" link -I $PL --manifest "$O\AndroidManifest.xml" --rename-manifest-package id.dot.launcher.uitest -o "$O\base.apk" --java "$O\gen" "$O\res.zip"; if ($LASTEXITCODE) { throw 'aapt2 link' }
$src = Get-ChildItem -Recurse app\src\main\java, "$O\gen" -Filter *.java | % FullName
[IO.File]::WriteAllLines("$O\sources.txt", ($src | % { '"' + ($_ -replace '\\', '/') + '"' }))
& javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$PL;$BT\core-lambda-stubs.jar" -d "$O\classes" "@$O\sources.txt"; if ($LASTEXITCODE) { throw 'javac' }
[IO.File]::WriteAllLines("$O\classes.txt", (Get-ChildItem -Recurse "$O\classes" -Filter *.class | % FullName))
& "$BT\d8.bat" --release --lib $PL --min-api 26 --output "$O\dex" "@$O\classes.txt"; if ($LASTEXITCODE) { throw 'd8' }
Copy-Item "$O\base.apk" "$O\unsigned.apk"
Push-Location "$O\dex"; & zip -q ..\unsigned.apk classes.dex; Pop-Location; if ($LASTEXITCODE) { throw 'zip' }
& "$BT\zipalign.exe" -f 4 "$O\unsigned.apk" "$O\aligned.apk"; if ($LASTEXITCODE) { throw 'zipalign' }
& "$BT\apksigner.bat" sign --ks "$KEY\test.jks" --ks-key-alias dottest --ks-pass "file:$KEY\pass" --out "$repo\build\DotLauncher-uitest.apk" "$O\aligned.apk"; if ($LASTEXITCODE) { throw 'apksigner' }
"Built build\DotLauncher-uitest.apk ($Name, $Code)"
