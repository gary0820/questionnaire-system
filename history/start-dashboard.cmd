@echo off
chcp 65001 >nul
title questionnaire-dashboard :8080
cd /d %~dp0
echo ==============================================
echo   启动数据看板 (端口 8080)
echo   浏览器访问: http://localhost:8080
echo ==============================================
echo.
"C:\Users\11264\.workbuddy\binaries\python\envs\default\Scripts\python.exe" -m streamlit run dashboard.py --server.port 8080 --server.headless true
pause
