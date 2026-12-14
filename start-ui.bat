@echo off
rem ============================================================
rem  Test Runner UI - double-click to start, close this window to stop.
rem  Builds runner-ui (only what changed), then opens http://localhost:8080
rem  Other port:  start-ui.bat --port=8081
rem ============================================================
setlocal
cd /d "%~dp0"
title Test Runner UI

where java >nul 2>nul || (echo [LOI] Khong tim thay Java 17+. Cai JDK roi mo lai. & pause & exit /b 1)
where mvn  >nul 2>nul || (echo [LOI] Khong tim thay Maven. Cai Maven roi mo lai. & pause & exit /b 1)

echo Dang build Test Runner UI...
call mvn -q -B -f runner-ui\pom.xml package -DskipTests
if errorlevel 1 (echo [LOI] Build that bai - xem thong bao o tren. & pause & exit /b 1)

echo Dang khoi dong... (dong cua so nay de tat dashboard)
java -jar runner-ui\target\runner-ui.jar --open %*
if errorlevel 1 pause
