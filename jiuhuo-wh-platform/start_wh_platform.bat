@echo off
cd /d D:\code\jiuhuo-wh-platform
"C:\Program Files\Java\jdk-17\bin\java.exe" -jar target\jiuhuo-wh-platform.jar --spring.profiles.active=local > backend_out.log 2>&1
