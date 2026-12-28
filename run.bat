@echo off
cd /d "%~dp0"
if not exist gradle-8.8\bin\gradle.bat powershell -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest https://services.gradle.org/distributions/gradle-8.8-bin.zip -OutFile g.zip; Expand-Archive g.zip . -Force; Remove-Item g.zip"
call gradle-8.8\bin\gradle.bat runClient
pause
