@echo off
setlocal
cd /d "%~dp0"
set "LABFLOW_JAVA=java"
if exist "runtime\bin\java.exe" set "LABFLOW_JAVA=%~dp0runtime\bin\java.exe"
if not exist "labflow.jar" (
  if exist "backend\target\labflow-1.0.0.jar" (
    "%LABFLOW_JAVA%" -jar "backend\target\labflow-1.0.0.jar" %*
  ) else (
    echo Please build first: cd backend ^&^& mvn package
  )
) else (
  echo LabFlow: http://127.0.0.1:8080
  "%LABFLOW_JAVA%" -jar "labflow.jar" %*
)
pause
