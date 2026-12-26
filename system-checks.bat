@echo off
rem System checks of the SRS (NFR-02 to NFR-04) on the real Ludo-Zebra.jar: start time, new board,
rem roll result, question/surprise window, history screen, memory (512MB) and disk (100MB).
rem Run build.bat first. Opens game windows and plays by itself for two to three minutes; do not click meanwhile.
rem The result is printed and saved in build\syscheck\app\system-checks-result.txt.
setlocal
cd /d "%~dp0"
set "BIN="
if defined JAVA_HOME set "BIN=%JAVA_HOME%\bin\"
if not exist Ludo-Zebra.jar (
  echo Ludo-Zebra.jar not found: run build.bat first
  exit /b 1
)
if exist build\syscheck rmdir /s /q build\syscheck
mkdir build\syscheck\classes build\syscheck\app
rem a clean folder, so the first start is a real first run (it creates the question database)
copy /y Ludo-Zebra.jar build\syscheck\app\ >nul
"%BIN%javac" --release 17 -encoding UTF-8 -cp Ludo-Zebra.jar -d build\syscheck\classes test\Perf\SystemChecks.java || exit /b 1
cd build\syscheck\app
"%BIN%java" -Xmx512m -Dludo.noAnimations=true -cp "Ludo-Zebra.jar;..\classes" Perf.SystemChecks
