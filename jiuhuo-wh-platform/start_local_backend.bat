@echo off
cd /d D:\code\jiuhuo-wh-platform
set JAVA_HOME=C:\Program Files\Java\jdk-17
"C:\Program Files\Java\jdk-17\bin\java.exe" -Dfile.encoding=UTF-8 -jar target\jiuhuo-wh-platform.jar --spring.profiles.active=local > backend_run.log 2>&1
