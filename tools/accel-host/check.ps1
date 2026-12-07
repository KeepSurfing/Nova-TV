# Compiles graph.c and cpu.c with MSVC and runs them on the fixtures written by the unit tests:
#   .\gradlew.bat :app:testDebugUnitTest --tests dev.plume.accel.AccelCoreTest
#   powershell -File tools\accel-host\check.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path (Split-Path $PSScriptRoot)
$jni = Join-Path $root 'app\src\main\jni'
$fixtures = Get-ChildItem (Join-Path $root 'app\build\accel-fixtures') -Filter *.bin
$out = Join-Path $root 'app\build\accel-host'
New-Item -ItemType Directory -Force $out | Out-Null
# Only an installation that really holds the compiler: an IDE without the C++ tools is skipped.
$vcvars = Get-Item "$env:ProgramFiles\Microsoft Visual Studio\*\*\VC\Auxiliary\Build\vcvars64.bat",
    "${env:ProgramFiles(x86)}\Microsoft Visual Studio\*\*\VC\Auxiliary\Build\vcvars64.bat" -ErrorAction SilentlyContinue |
    Select-Object -First 1 -ExpandProperty FullName
if (-not $vcvars) { throw 'No Visual Studio C++ build tools found.' }
$sources = "`"$PSScriptRoot\check.c`" `"$jni\graph.c`" `"$jni\cpu.c`""
cmd /c "`"$vcvars`" >nul && cd /d `"$out`" && cl /nologo /std:c17 /O2 /fp:precise /W3 /D_CRT_SECURE_NO_WARNINGS /I`"$PSScriptRoot\include`" /I`"$jni`" $sources /Fe:check.exe >compile.log"
if ($LASTEXITCODE -ne 0) { Get-Content (Join-Path $out 'compile.log'); exit 1 }
Push-Location $fixtures[0].DirectoryName
try { & (Join-Path $out 'check.exe') $fixtures.Name } finally { Pop-Location }
exit $LASTEXITCODE
