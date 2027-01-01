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
rem JUnit 5 tests (Exercise 6, item 2c). Only for building and testing, not put in the JAR.
set "JUNIT=lib\junit-platform-console-standalone-1.11.4.jar"

if exist build rmdir /s /q build
mkdir build\classes build\test build\lib

rem Relative paths on purpose: a full path with Hebrew folder names breaks in cmd.
rem If you add a package, add it to these lists.
"%BIN%javac" --release 17 -encoding UTF-8 -cp "%H2%" -d build\classes src\Model\*.java src\View\*.java src\Controller\*.java src\Network\*.java || exit /b 1
xcopy /e /i /q src\View\images build\classes\View\images >nul
xcopy /e /i /q src\View\sounds build\classes\View\sounds >nul
xcopy /e /i /q src\View\fonts build\classes\View\fonts >nul

"%BIN%javac" --release 17 -encoding UTF-8 -cp "build\classes;%H2%;%JUNIT%" -d build\test test\Model\*.java test\View\*.java test\Network\*.java || exit /b 1
"%BIN%java" -cp "build\classes;build\test;%H2%" Model.ModelTests || exit /b 1

rem Every JUnit class in test (a class with @Test). A failing test stops the build.
"%BIN%java" -jar "%JUNIT%" execute --class-path "build\classes;build\test;%H2%" --scan-class-path build\test --disable-banner --disable-ansi-colors --details=tree --details-theme=ascii || exit /b 1

rem Unpack H2 into the JAR, without its MANIFEST
pushd build\lib
"%BIN%jar" xf ..\..\%H2% || exit /b 1
del /q META-INF\MANIFEST.MF
popd
(echo Main-Class: Controller.Main& echo Multi-Release: true)> build\manifest.txt
"%BIN%jar" cfm Ludo-Zebra.jar build\manifest.txt -C build\classes . -C build\lib . || exit /b 1
echo Built Ludo-Zebra.jar
