@echo off
rem Lanzador Windows para DirectorioCM — Contactos y referencias Comunidad de Madrid (delega en el .ps1 de esta carpeta)
setlocal
powershell -ExecutionPolicy Bypass -File "%~dp0directorio-contactos-comunidad-madrid.ps1" %*
exit /b %ERRORLEVEL%
