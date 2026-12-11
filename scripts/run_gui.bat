@echo off
rem Versao mais recente compilada: o nome do JAR muda a cada actualizacao.
set "JAR_PATH="
for /f "delims=" %%F in ('dir /b /o:d "C:\Users\miran\Desktop\manager\desktop\target\multicore-desktop-*.jar" 2^>nul ^| findstr /v /i "original sources"') do set "JAR_PATH=C:\Users\miran\Desktop\manager\desktop\target\%%F"
cd /d "C:\Users\miran\Desktop\manager"
"C:\Users\miran\.jdks\ms-21.0.10\bin\javaw.exe" -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -Djava.awt.headless=false -Dspring.profiles.active=desktop -Dmulticore.demo-login=true -jar "%JAR_PATH%" --desktop.api.base-url=http://127.0.0.1:8080 > "C:\Users\miran\Desktop\manager\desktop.log" 2>&1

