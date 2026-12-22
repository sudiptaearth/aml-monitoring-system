@echo off
rem Runs run.sh from PowerShell or the Command Prompt, with the Bash that comes with Git for Windows.
rem Usage: .\run.cmd [same arguments as run.sh]
setlocal
set "BASH_EXE="
for %%G in (git.exe) do if exist "%%~dp$PATH:G..\bin\bash.exe" set "BASH_EXE=%%~dp$PATH:G..\bin\bash.exe"
if not defined BASH_EXE if exist "%ProgramFiles%\Git\bin\bash.exe" set "BASH_EXE=%ProgramFiles%\Git\bin\bash.exe"
if not defined BASH_EXE if exist "%LocalAppData%\Programs\Git\bin\bash.exe" set "BASH_EXE=%LocalAppData%\Programs\Git\bin\bash.exe"
if not defined BASH_EXE goto nobash
cd /d "%~dp0"
"%BASH_EXE%" ./run.sh %*
exit /b %ERRORLEVEL%

:nobash
echo ERROR: Git for Windows was not found. Install it from https://git-scm.com/download/win and try again.
exit /b 1
