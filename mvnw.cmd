@echo off
rem ---------------------------------------------------------------------------
rem Maven-Bootstrap-Skript (Windows): laedt Apache Maven beim ersten Aufruf
rem nach %USERPROFILE%\.m2\wrapper und ruft es anschliessend mit allen
rem uebergebenen Argumenten auf. Es ist keine lokale Maven-Installation noetig.
rem ---------------------------------------------------------------------------
setlocal

set "MAVEN_VERSION=3.9.16"
set "MAVEN_SHA512=ed41650d42485cfc243fad22158caf9cbb5dc408ce7a09ddb94dd42a019de929ca43065bfa450612cf12bf78b5cafa3884b96c090de326ff590448c933454af3"
set "WRAPPER_DIR=%USERPROFILE%\.m2\wrapper\dists"
set "MAVEN_HOME=%WRAPPER_DIR%\apache-maven-%MAVEN_VERSION%"

if exist "%MAVEN_HOME%\bin\mvn.cmd" goto run

echo Lade Apache Maven %MAVEN_VERSION% herunter (einmalig)...
rem Aus PowerShell 7 aufgerufen (z. B. GitHub-Runner) erbt Windows PowerShell 5.1 sonst
rem dessen PSModulePath und findet Cmdlets wie Get-FileHash nicht. Leer = Standardpfade.
set "PSModulePath="
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference = 'Stop';" ^
  "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12;" ^
  "New-Item -ItemType Directory -Force '%WRAPPER_DIR%' | Out-Null;" ^
  "$zip = Join-Path '%WRAPPER_DIR%' 'apache-maven-%MAVEN_VERSION%-bin.zip';" ^
  "Invoke-WebRequest -Uri 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile $zip;" ^
  "$sha = [Security.Cryptography.SHA512]::Create(); $strom = [IO.File]::OpenRead($zip);" ^
  "try { $ist = [BitConverter]::ToString($sha.ComputeHash($strom)).Replace('-', '') } finally { $strom.Dispose() };" ^
  "if ($ist -ne '%MAVEN_SHA512%') { Remove-Item -LiteralPath $zip; throw 'Maven-Pruefsumme stimmt nicht ueberein' };" ^
  "Expand-Archive -Path $zip -DestinationPath '%WRAPPER_DIR%' -Force;" ^
  "Remove-Item $zip"
if errorlevel 1 (
  echo FEHLER: Maven konnte nicht heruntergeladen werden.
  exit /b 1
)

:run
"%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
