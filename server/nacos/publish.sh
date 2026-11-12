#!/usr/bin/env bash
# 把一个环境的模板批量发布到对应的 Nacos 命名空间
#
#   NACOS_PASSWORD=xxx ./publish.sh dev
#   NACOS_PASSWORD=xxx NACOS_ADDR=nacos.prod:8848 ./publish.sh prod
#
# 可选环境变量：NACOS_ADDR / NACOS_USERNAME / NACOS_GROUP / NACOS_NAMESPACE

set -euo pipefail

ENV=${1:?用法: $0 <dev|prod>}
case "$ENV" in dev|prod) ;; *) echo "环境必须是 dev 或 prod" >&2; exit 1 ;; esac
DIR="$(cd "$(dirname "$0")" && pwd)/$ENV"

[ -d "$DIR" ] || { echo "没有这个环境的模板目录：$DIR" >&2; exit 1; }

NACOS_ADDR=${NACOS_ADDR:-127.0.0.1:8848}
NACOS_USERNAME=${NACOS_USERNAME:-nacos}
NACOS_PASSWORD=${NACOS_PASSWORD:?请先设置 NACOS_PASSWORD 环境变量}
NACOS_GROUP=${NACOS_GROUP:-survey}
NACOS_NAMESPACE=${NACOS_NAMESPACE:-survey-$ENV}
if [ "$ENV" = dev ] && { [ "$NACOS_NAMESPACE" != survey-dev ] || [[ "$NACOS_ADDR" != 127.0.0.1:* && "$NACOS_ADDR" != localhost:* ]]; }; then
  echo "dev 发布仅允许本机地址和 survey-dev 命名空间" >&2
  exit 1
fi

TOKEN=$(curl -s -X POST "http://$NACOS_ADDR/nacos/v1/auth/login" \
  -d "username=$NACOS_USERNAME" -d "password=$NACOS_PASSWORD" \
  | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')

[ -n "$TOKEN" ] || { echo "登录 Nacos 失败：$NACOS_ADDR" >&2; exit 1; }

echo "发布到 $NACOS_ADDR → 命名空间 $NACOS_NAMESPACE → 分组 $NACOS_GROUP"

for f in "$DIR"/*.yaml "$DIR"/*.json; do
  [ -e "$f" ] || continue
  name=$(basename "$f")
  case "$name" in
    survey-gateway-sentinel-*.json) id=${name%.json}; type=json ;;
    *.json) id=$name; type=json ;;
    *)      id=$name;        type=yaml ;;
  esac
  result=$(curl --fail --silent --show-error -X POST "http://$NACOS_ADDR/nacos/v1/cs/configs" \
    --data-urlencode "dataId=$id" \
    --data-urlencode "group=$NACOS_GROUP" \
    --data-urlencode "tenant=$NACOS_NAMESPACE" \
    --data-urlencode "type=$type" \
    --data-urlencode "content@$f" \
    --data-urlencode "accessToken=$TOKEN")
  [ "$result" = true ] || { echo "发布失败：$id" >&2; exit 1; }
  echo "  $id ($type)"
done

echo "完成"
