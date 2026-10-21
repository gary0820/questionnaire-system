@echo off
chcp 65001 >nul
title questionnaire-frontend :8084
cd /d %~dp0questionnaire-vue
echo ==============================================
echo   启动问卷系统前端 (端口 8084)
echo   启动后浏览器访问: http://localhost:8084
echo   关闭本窗口 = 停止服务
echo ==============================================
echo.
call "D:\Software\Node\npm.cmd" run serve
pause
