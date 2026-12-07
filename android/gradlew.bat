@echo off
setlocal
set "APP_HOME=%~dp0"
set "VERSION=9.6.0"
set "GRADLE_HOME_DIR=%USERPROFILE%\.gradle\apex-wrapper\gradle-%VERSION%"
if not exist "%GRADLE_HOME_DIR%\bin\gradle.bat" (
  set "APEX_GRADLE_VERSION=%VERSION%"
  set "APEX_GRADLE_HOME=%GRADLE_HOME_DIR%"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $version=$env:APEX_GRADLE_VERSION; $target=$env:APEX_GRADLE_HOME; $zip=Join-Path $env:TEMP ('gradle-' + $version + '-bin.zip'); $url='https://services.gradle.org/distributions/gradle-' + $version + '-bin.zip'; Invoke-WebRequest -Uri $url -OutFile $zip; Expand-Archive -Path $zip -DestinationPath $env:TEMP -Force; $parent=Split-Path $target -Parent; New-Item -ItemType Directory -Force -Path $parent | Out-Null; if (Test-Path $target) { Remove-Item -Recurse -Force $target }; Move-Item (Join-Path $env:TEMP ('gradle-' + $version)) $target; Remove-Item $zip -Force"
  if errorlevel 1 exit /b %ERRORLEVEL%
)
call "%GRADLE_HOME_DIR%\bin\gradle.bat" -p "%APP_HOME%" %*
exit /b %ERRORLEVEL%
