@echo off
setlocal
cd /d "%~dp0"
set "LABFLOW_JAVA=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "LABFLOW_JAVA=%JAVA_HOME%\bin\java.exe"
set "LABFLOW_JAR=backend\target\labflow-1.0.0.jar"
if not exist "%LABFLOW_JAR%" (
  echo Please build first with JDK 25: mvn -f backend\pom.xml package
  pause
  exit /b 1
)
echo LabFlow: http://127.0.0.1:8081
"%LABFLOW_JAVA%" -jar "%LABFLOW_JAR%" %*
set "LABFLOW_EXIT=%ERRORLEVEL%"
pause
exit /b %LABFLOW_EXIT%
