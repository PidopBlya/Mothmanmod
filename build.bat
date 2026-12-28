@echo off
setlocal
cd /d "%~dp0"
if not exist jdk17\bin\java.exe (
  echo Downloading Java 17, please wait...
  powershell -NoProfile -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile jdk.zip; Expand-Archive jdk.zip jdktmp -Force; Move-Item (Get-ChildItem jdktmp)[0].FullName jdk17; Remove-Item jdk.zip, jdktmp -Recurse -Force"
)
if not exist jdk17\bin\java.exe goto fail
set "JAVA_HOME=%~dp0jdk17"
set "PATH=%~dp0jdk17\bin;%PATH%"
if not exist gradle-8.8\bin\gradle.bat (
  echo Downloading Gradle, please wait...
  powershell -NoProfile -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest https://services.gradle.org/distributions/gradle-8.8-bin.zip -OutFile g.zip; Expand-Archive g.zip . -Force; Remove-Item g.zip"
)
call gradle-8.8\bin\gradle.bat build > build_log.txt 2>&1
if errorlevel 1 goto fail
copy /y build\libs\mothman-1.20.1-2.0.0.jar MOTHMAN.jar
echo.
echo DONE: MOTHMAN.jar is next to this file. Put it into the mods folder.
pause
exit /b 0
:fail
echo.
echo BUILD FAILED. Send the file build_log.txt to Claude.
pause
exit /b 1
