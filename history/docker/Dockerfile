# 使用 Java 作为基础镜像
FROM openjdk:21-jdk-slim


# 设置工作目录
WORKDIR /app

# 将打包后的 JAR 文件复制到容器中
COPY questionnaire-0.0.1-SNAPSHOT.jar /app/app.jar

# 容器启动时运行 JAR 文件
ENTRYPOINT ["java", "-Duser.timezone=Asia/Shanghai", "-jar", "app.jar"]

# 设置容器的暴露端口为 8182
EXPOSE 8182
