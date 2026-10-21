#!/bin/bash

echo "正在构建Spring Boot应用..."
cd /Users/mac/Documents/java/questionnaire/questionnaire

# 清理并构建项目
./mvnw clean package -DskipTests

echo "构建完成！"
echo "启动应用命令：java -jar target/questionnaire-0.0.1-SNAPSHOT.jar"