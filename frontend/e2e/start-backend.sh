#!/usr/bin/env bash
# 端到端冒烟（L5）用的后端启动脚本，由 playwright.config.ts 的 webServer 拉起并在用例结束后被一并停掉。
#
# 做三件事：
#   1. backend/build/libs/fake-h2-demo.jar 不在时（例如 ./gradlew clean 之后）用 ./gradlew bootJar 重新打包；
#   2. 在一个新的临时目录里用 init-admin 命令造出端到端账号（环境变量 E2E_ADMIN_NAME / E2E_ADMIN_EMAIL / E2E_ADMIN_PASSWORD）；
#   3. 以前台进程启动同一个制品的 Web 方式。主配置需要 MySQL 与 Spring Cloud Config，本机没有，所以用
#      PropertiesLauncher 替换数据源为 H2 文件库并关掉配置客户端；H2 只在测试运行期类路径里，用 -Dloader.path 挂上。
#      不改主配置，不装系统软件，不起共享服务。
#
# 用法：E2E_ADMIN_NAME=… E2E_ADMIN_EMAIL=… E2E_ADMIN_PASSWORD=… SERVER_PORT=<端口> e2e/start-backend.sh <临时目录>
# 需要先把工具链环境准备好（JDK 17、LANG=C.UTF-8、GRADLE_USER_HOME），与跑 ./gradlew 时相同。
# 从干净检出重跑整套端到端：cd frontend && pnpm install --frozen-lockfile && pnpm test:e2e
set -euo pipefail

SCRATCH="${1:?usage: start-backend.sh <scratch dir>}"
# `:-` 把空串也按未设置处理
PORT="${SERVER_PORT:-18080}"
for name in E2E_ADMIN_NAME E2E_ADMIN_EMAIL E2E_ADMIN_PASSWORD; do
  if [[ -z "${!name:-}" ]]; then
    echo "start-backend.sh: $name is not set" >&2
    exit 1
  fi
done

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
JAR="$REPO/backend/build/libs/fake-h2-demo.jar"
if [[ ! -f "$JAR" ]]; then
  echo "start-backend.sh: $JAR is missing, running ./gradlew bootJar" >&2
  (cd "$REPO/backend" && ./gradlew bootJar --console=plain -q)
fi

# Spring Boot 2.3.3 的 BOM 管理的 H2 版本，与测试运行期类路径一致
H2_JAR="$(ls "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/com.h2database/h2/1.4.200/*/h2-1.4.200.jar 2>/dev/null | head -n 1)"
if [[ -z "$H2_JAR" ]]; then
  echo "start-backend.sh: h2-1.4.200.jar not found in the Gradle cache; run ./gradlew testClasses once to resolve it" >&2
  exit 1
fi

# 每次都用全新的库，init-admin 才能每次都成功
rm -rf "$SCRATCH"
mkdir -p "$SCRATCH/db"
echo "scratch: $SCRATCH" > "$SCRATCH/run.info"
echo "jar: $JAR ($(sha256sum "$JAR" | cut -c1-16)…)" >> "$SCRATCH/run.info"
echo "backend port: $PORT" >> "$SCRATCH/run.info"

OVERRIDES=(
  "--spring.datasource.url=jdbc:h2:file:$SCRATCH/db/e2e"
  "--spring.datasource.driver-class-name=org.h2.Driver"
  "--spring.datasource.username=sa"
  "--spring.datasource.password="
  "--spring.cloud.config.enabled=false"
)

# 2. 造账号：标准输入喂四行，首次退出码 0；输出留在临时目录，密码不回显
if ! printf '%s\n%s\n%s\n%s\n' "$E2E_ADMIN_NAME" "$E2E_ADMIN_EMAIL" "$E2E_ADMIN_PASSWORD" "$E2E_ADMIN_PASSWORD" \
  | java -Dfile.encoding=UTF-8 -Dloader.path="$H2_JAR" -cp "$JAR" org.springframework.boot.loader.PropertiesLauncher \
      init-admin "${OVERRIDES[@]}" >"$SCRATCH/init-admin.out" 2>"$SCRATCH/init-admin.err"; then
  echo "start-backend.sh: init-admin failed, see $SCRATCH/init-admin.err" >&2
  grep -v -E '^[0-9]{2}:[0-9]{2}:[0-9]{2}\.[0-9]{3}' "$SCRATCH/init-admin.err" >&2 || true
  exit 1
fi
echo "init-admin exit: 0 ($(grep -h '已创建系统管理员' "$SCRATCH/init-admin.out" | tail -n 1))" >> "$SCRATCH/run.info"

# 3. Web 方式启动同一制品；exec 让 java 接替本进程，Playwright 停掉进程组时后端一起退出
exec java -Dfile.encoding=UTF-8 -Dloader.path="$H2_JAR" -cp "$JAR" org.springframework.boot.loader.PropertiesLauncher \
  "--server.port=$PORT" "${OVERRIDES[@]}" >>"$SCRATCH/backend.log" 2>&1
