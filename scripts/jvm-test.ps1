# Usage (Windows PowerShell): powershell -ExecutionPolicy Bypass -File scripts\jvm-test.ps1
# Runs every JVM test in tests\ like scripts/check.sh does, on an LF copy of the sources: a Windows checkout with
# core.autocrlf=true has CRLF files, and the tests that read source code expect LF. Needs a JDK on PATH.
param([string]$Root = (Split-Path $PSScriptRoot))
$ErrorActionPreference = 'Stop'
# A new folder per run: the owner's permission rules block recursive deletes.
$c = "$Root\build\lf-" + (Get-Date -Format 'yyyyMMdd-HHmmss')
foreach ($f in (Get-ChildItem -Recurse "$Root\app\src", "$Root\tests", "$Root\scripts", "$Root\.github" -File) + (Get-Item "$Root\README.md", "$Root\build-apk.sh", "$Root\handoff.md")) {
  $dst = Join-Path $c $f.FullName.Substring($Root.Length + 1); New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
  if ($f.Extension -in '.java', '.xml', '.md', '.sh', '.txt', '.yml') { [IO.File]::WriteAllText($dst, ([IO.File]::ReadAllText($f.FullName) -replace "`r`n", "`n")) } else { Copy-Item $f.FullName $dst }
}
Set-Location $c; $o = "$c\out"; New-Item -ItemType Directory $o | Out-Null
$pure = Get-ChildItem app\src\main\java\id\dot\launcher\*.java | ? { -not (Select-String -Path $_.FullName -Pattern '^import android\.|(^|[^.A-Za-z_])android\.[a-z]+\.' -Quiet) } | % FullName
[IO.File]::WriteAllLines("$o\src.txt", ((@($pure) + @(Get-ChildItem tests\*.java | % FullName)) | % { '"' + ($_ -replace '\\', '/') + '"' }))
$ErrorActionPreference = 'Continue'
& javac -nowarn -encoding UTF-8 -d "$o\cls" "@$o\src.txt" 2>&1 | ? { $_ -notmatch '^Note:' }
if ($LASTEXITCODE) { 'javac failed'; exit 1 }
$fail = 0; $n = 0
foreach ($t in Get-ChildItem tests\*.java) { $n++; $out = & java -cp "$o\cls" "id.dot.launcher.$($t.BaseName)" 2>&1; if ($LASTEXITCODE) { "FAIL $($t.BaseName)"; $out | Select-Object -First 4; $fail++ } }
"tests: $n failures: $fail"; if ($fail) { exit 1 }
