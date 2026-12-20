@echo off
chcp 65001 >nul
echo === Subir CyberClean a GitHub (proyecto completo) ===
where git >nul 2>nul || (echo Instala Git desde https://git-scm.com y vuelve a ejecutar este archivo. & pause & exit /b 1)
set /p REPO=Pega la URL de tu repositorio (ej. https://github.com/usuario/CyberClean.git): 
echo.
echo AVISO: esto REEMPLAZA el contenido actual del repositorio por este proyecto.
set /p OK=Escribe SI para continuar: 
if /i not "%OK%"=="SI" exit /b 0
if exist .git rmdir /s /q .git
git init
git add -A
git commit -m "CyberClean: proyecto completo"
git branch -M main
git remote add origin %REPO%
git push -u origin main --force
echo.
echo Listo. Entra a la pestana Actions de tu repositorio para ver la compilacion.
pause
