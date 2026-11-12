#!/bin/bash
# MySQL 容器首次启动（空数据卷）时由官方 entrypoint source 执行。
#
# 为什么不让 entrypoint 直接跑 sql/*.sql：
#   官方 entrypoint 用 `mysql` 客户端时不带 --default-character-set，
#   在 8.4 镜像里取到的是 latin1；仓库里的 SQL 是 UTF-8，且用了未加反引号的中文列别名
#   （survey_auth.sql 第 327 行 `AS 密码形态`），latin1 解读后第 327 行直接 1064，
#   导致后两个库根本不执行。
#
# 所以：sql/ 挂到 /sql，这里显式用 utf8mb4 客户端字符集逐个导入。

for f in /sql/survey_auth.sql /sql/survey_question.sql /sql/survey_exam.sql; do
    if [ ! -f "$f" ]; then
        echo "[init] 缺少 $f" >&2
        return 1
    fi
    echo "[init] 导入 $f"
    mysql --default-character-set=utf8mb4 -uroot -p"${MYSQL_ROOT_PASSWORD}" < "$f" || {
        echo "[init] 导入失败：$f" >&2
        return 1
    }
done

echo "[init] 三个库导入完成"
