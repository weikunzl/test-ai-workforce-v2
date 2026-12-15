#!/usr/bin/env bash
# 统一 OpenSpec 确定性校验入口：优先调用 openspec CLI（如已安装），并必跑仓库内置规则校验器。
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if command -v openspec >/dev/null 2>&1; then
  openspec validate --strict
fi

python3 "${ROOT_DIR}/scripts/verify_openspec.py" --root "${ROOT_DIR}" "$@"
