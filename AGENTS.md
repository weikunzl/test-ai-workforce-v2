## 业务背景

领域说明在 [`docs/业务背景.md`](docs/业务背景.md)。做功能前先读它，第一期范围以该文档为准。

## 仓库架构与目录职责

- `backend/`：Java / Spring Boot 后端，按 `controller`、`usecase`、`infrastructure` 和配置模块组织。
- `frontend/`：Vite、React 19、TypeScript 和 Tailwind 4 前端，按现有 FSD 目录约定组织。
- `openspec/specs/`：全局 Living Spec（`<capability-path>/spec.md`），记录已通过 G3 归档生效的系统行为契约。
- `openspec/changes/`：活跃变更目录，每个 Change 独立自包含（`openspec/changes/<change-id>/`，含 `.openspec.yaml`、`proposal.md`、`specs/<capability-path>/spec.md`、按需 `design.md`、`tasks.md`）；归档后迁入 `openspec/changes/archive/YYYY-MM-DD-<change-id>/`。
- `scripts/verify-openspec.sh`：OpenSpec 目录、文档格式、10/30 限额与 DAG 无环的统一确定性校验入口。

## 运行与验证

```bash
# 后端构建与测试
cd backend
./gradlew test
./gradlew bootRun

# 前端构建
cd ../frontend
pnpm install
pnpm build

# OpenSpec 确定性校验（S2/S3/S4/S5 提交回报前执行）
./scripts/verify-openspec.sh
./scripts/verify-openspec.sh --require-tasks        # S3+ 强制校验 tasks.md
./scripts/verify-openspec.sh --require-tasks-done   # S4 G2 前强制校验 tasks.md 全勾选
```

## 分支基线（Aoneflow）

- `main` 始终保持与生产一致，是本仓库的生产基线。
- 开发分支按 `feat/<描述>` 或 `fix/<描述>` 命名。
- 工作分支先合入 `release/vx.y.0` 进行集成与三环境验证。
- UAT 通过后将 `release/vx.y.0` 合入 `main` 并创建版本 tag。
- dev、sit、uat 部署 `release/vx.y.0` 一次性打包生成的同一制品（`artifact_id`），仅切换环境变量。
