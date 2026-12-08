@echo off
rem Builds Ludo-Zebra.jar on Windows and runs the model tests (same steps as build.sh).
rem Needs JDK 17 or newer. If javac is not on PATH, set JAVA_HOME to the JDK folder.
setlocal
cd /d "%~dp0"

set "BIN="
if defined JAVA_HOME set "BIN=%JAVA_HOME%\bin\"

"%BIN%javac" -version >nul 2>nul
if errorlevel 1 (
  echo javac was not found. Install JDK 17 or newer from https://adoptium.net or set JAVA_HOME.
  exit /b 1
)

rem The questions database (H2, NFR-14). It goes inside the JAR, so there is still one file to run (NFR-08).
set "H2=lib\h2-2.3.232.jar"

if exist build rmdir /s /q build
mkdir build\classes build\test build\lib

rem Relative paths on purpose: a full path with Hebrew folder names breaks in cmd.
rem If you add a package, add it to these lists.
"%BIN%javac" --release 17 -encoding UTF-8 -cp "%H2%" -d build\classes src\Model\*.java src\View\*.java src\Controller\*.java || exit /b 1
xcopy /e /i /q src\View\images build\classes\View\images >nul

"%BIN%javac" --release 17 -encoding UTF-8 -cp "build\classes;%H2%" -d build\test test\Model\*.java || exit /b 1
"%BIN%java" -cp "build\classes;build\test;%H2%" Model.ModelTests || exit /b 1

rem Unpack H2 into the JAR, without its MANIFEST
pushd build\lib
"%BIN%jar" xf ..\..\%H2% || exit /b 1
del /q META-INF\MANIFEST.MF
popd
(echo Main-Class: Controller.Main& echo Multi-Release: true)> build\manifest.txt
"%BIN%jar" cfm Ludo-Zebra.jar build\manifest.txt -C build\classes . -C build\lib . || exit /b 1
echo Built Ludo-Zebra.jar
