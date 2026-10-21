@echo off
chcp 65001 >nul
title questionnaire-backend :8182
cd /d %~dp0
echo ==============================================
echo   启动问卷系统后端 (端口 8182)
echo   关闭本窗口 = 停止服务
echo ==============================================
echo.
"D:\Software\Java\jdk17\bin\java.exe" -Dfile.encoding=UTF-8 -jar questionnaire\target\questionnaire-0.0.1-SNAPSHOT.jar
pause
