#!/usr/bin/env sh
# 为本地 RabbitMQ 容器补齐应用使用的 vhost 和账号权限。
# 可重复执行；容器重建后只要仍使用同名容器即可再次运行。
set -eu

container="${RABBITMQ_CONTAINER:-rabbitmq}"
vhost="${RABBITMQ_VIRTUAL_HOST:-survey}"
user="${RABBITMQ_USERNAME:-admin}"

if ! docker inspect "$container" >/dev/null 2>&1; then
  echo "RabbitMQ 容器不存在：$container" >&2
  exit 1
fi

docker exec "$container" rabbitmq-diagnostics -q ping >/dev/null

if ! docker exec "$container" rabbitmqctl list_vhosts name |
  awk -v expected="$vhost" '$0 == expected { found = 1 } END { exit !found }'; then
  docker exec "$container" rabbitmqctl add_vhost "$vhost"
fi

docker exec "$container" rabbitmqctl set_permissions -p "$vhost" "$user" '.*' '.*' '.*'
echo "RabbitMQ vhost 已就绪：${vhost}，用户：${user}"
