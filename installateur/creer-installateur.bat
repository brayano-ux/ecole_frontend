@echo off
rem Fabrique l'installateur d'École Numérique (voir creer-installateur.ps1).
rem Usage : creer-installateur.bat [version]   ex. creer-installateur.bat 1.0.0
chcp 65001 >nul
set VERSION=%~1
if "%VERSION%"=="" set VERSION=1.0.0
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0creer-installateur.ps1" -Version %VERSION%
pause
