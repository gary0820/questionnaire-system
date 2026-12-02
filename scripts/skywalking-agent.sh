#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 && ${1:-} != --prepare ]]; then
  echo "用法: $0 <service-name> <command> [args...]" >&2
  echo "准备 IDEA 使用的 Agent 和网关插件: $0 --prepare" >&2
  echo "示例: $0 survey-gateway-service mvn -f server/pom.xml -pl survey-gateway-service spring-boot:run" >&2
  exit 2
fi

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# 按版本缓存完整发行包，Agent 会从 JAR 旁边加载配置与插件。
agent_version="${SKYWALKING_AGENT_VERSION:-9.8.0}"
agent_root="$repo_root/.tmp/skywalking-agent/$agent_version"
agent_dir="$agent_root/skywalking-agent"
agent_jar="$agent_dir/skywalking-agent.jar"
archive_url="${SKYWALKING_AGENT_URL:-https://dlcdn.apache.org/skywalking/java-agent/$agent_version/apache-skywalking-java-agent-$agent_version.tgz}"
archive_path="$agent_root/apache-skywalking-java-agent-$agent_version.tgz"

if [[ ! -f "$agent_jar" ]]; then
  mkdir -p "$agent_root"
  echo "下载 SkyWalking Java Agent $agent_version ..." >&2
  if ! curl --fail --location --connect-timeout 15 --max-time 300 --retry 3 --retry-delay 2 --output "$archive_path" "$archive_url"; then
    archive_url="https://archive.apache.org/dist/skywalking/java-agent/$agent_version/apache-skywalking-java-agent-$agent_version.tgz"
    echo "当前下载镜像不可用，切换到 Apache 归档地址 ..." >&2
    curl --fail --location --connect-timeout 15 --max-time 900 --retry 3 --retry-delay 2 --output "$archive_path" "$archive_url"
  fi
  tar -xzf "$archive_path" -C "$agent_root"
  rm -f "$archive_path"
fi

gateway_plugin="apm-spring-cloud-gateway-4.x-plugin-$agent_version.jar"
# 网关插件随发行包提供，但默认不加载。放入 plugins 后，下次启动 JVM 时生效。
if [[ "$1" == --prepare || "$1" == survey-gateway-service ]]; then
  if [[ ! -f "$agent_dir/plugins/$gateway_plugin" ]]; then
    cp "$agent_dir/optional-plugins/$gateway_plugin" "$agent_dir/plugins/"
  fi
fi

if [[ "$1" == --prepare ]]; then
  echo "$agent_jar"
  exit
fi

service_name="$1"
shift
agent_options="-javaagent:$agent_jar -Dskywalking.agent.service_name=$service_name -Dskywalking.collector.backend_service=${SKYWALKING_OAP_ADDRESS:-127.0.0.1:11800}"

# Maven 启动的应用 JVM 也会继承此变量，已有 JVM 参数继续生效。
if [[ " ${JAVA_TOOL_OPTIONS:-} " != *" -javaagent:$agent_jar "* ]]; then
  export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} $agent_options"
fi

echo "SkyWalking Agent: $service_name -> ${SKYWALKING_OAP_ADDRESS:-127.0.0.1:11800}" >&2
exec "$@"
