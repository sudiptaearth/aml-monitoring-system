@echo off
rem Builds and runs FD-AML without Docker, from PowerShell or the Command Prompt.
rem Usage: .\run-local.cmd [check | start | demo-data | status | logs | stop | reset | build | help]
setlocal
cd /d "%~dp0"

rem Look for Java 21 or newer: JAVA_HOME, the PATH, the usual install folders, an earlier download.
if not defined JAVA_HOME goto path_java
set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
call :is_java21
if not errorlevel 1 goto run
:path_java
set "JAVA_EXE=java"
call :is_java21
if not errorlevel 1 goto run
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk*" "%ProgramFiles%\Java\jdk*" "%ProgramFiles%\Microsoft\jdk*" "%ProgramFiles%\Amazon Corretto\jdk*" "%ProgramFiles%\Zulu\zulu*" "%~dp0.run-local\jdk\jdk*") do (
  set "JAVA_EXE=%%~D\bin\java.exe"
  call :is_java21
  if not errorlevel 1 goto run
)

echo Java 21 or newer was not found. Downloading Eclipse Temurin 21, about 200 MB, for this folder only.
echo From https://api.adoptium.net
if not exist .run-local\jdk mkdir .run-local\jdk
set "JDK_URL=https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
rem Company networks often block the servers that say whether a certificate was withdrawn, and curl then gives up. The
rem first try accepts a missing answer. The second, for an older curl, does not ask. Both still check the certificate.
"%SystemRoot%\System32\curl.exe" --fail --location --ssl-revoke-best-effort --output .run-local\jdk.zip %JDK_URL%
if not errorlevel 1 goto unpack_java
echo That did not work. Trying once more without asking whether the certificate was withdrawn.
"%SystemRoot%\System32\curl.exe" --fail --location --ssl-no-revoke --output .run-local\jdk.zip %JDK_URL%
if errorlevel 1 goto no_java
:unpack_java
"%SystemRoot%\System32\tar.exe" -xf .run-local\jdk.zip -C .run-local\jdk
if errorlevel 1 goto no_java
del .run-local\jdk.zip
for /d %%D in ("%~dp0.run-local\jdk\jdk*") do set "JAVA_EXE=%%~D\bin\java.exe"
call :is_java21
if not errorlevel 1 goto run
:no_java
echo ERROR: Java 21 could not be downloaded. Install it with
echo     winget install EclipseAdoptium.Temurin.21.JDK
echo then open a new window and try again. Without winget: unpack a JDK 21 zip file into the folder .run-local\jdk
exit /b 1

:run
rem A long-running IDE may not inherit settings added to the Windows user environment after it started.
for %%V in (FDAML_MONITORING_RISK_KEY FDAML_MONITORING_RISK_ENABLED FDAML_EVIDENCE_STORAGE_ENABLED FDAML_EVIDENCE_STORAGE_TYPE FDAML_EVIDENCE_STORAGE_LOCAL_PATH) do call :load_user_setting %%V
"%JAVA_EXE%" tools\run-local\RunLocal.java %*
exit /b %ERRORLEVEL%

:load_user_setting
if defined %~1 exit /b
for /f "tokens=1,2,*" %%A in ('reg query "HKCU\Environment" /v "%~1" 2^>nul') do if /i "%%A"=="%~1" set "%~1=%%C"
exit /b

:is_java21
rem The dot stands for the quote in: openjdk version "21.0.4"
"%JAVA_EXE%" -version 2>&1 | findstr /r /c:"version .2[1-9]" /c:"version .[3-9][0-9]" >nul
if errorlevel 1 exit /b 1
rem A JRE cannot build, or run a source file.
"%JAVA_EXE%" --list-modules 2>nul | findstr /b /c:"jdk.compiler" >nul
exit /b %ERRORLEVEL%
