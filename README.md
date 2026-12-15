# test-ai-workforce

**项目类型：** 单公司会计系统（越南，通告 200）

面向越南企业财务团队，兼顾课堂演示与日常核算。第一期只做一家公司、一个越南盾账套的地基：公司与职责、会计期间、通告 200 科目。

完整背景见 [docs/业务背景.md](docs/业务背景.md)。

- `backend/`：基于 `fake-h2-demo` 的 Java / Spring Boot 工程
- `frontend/`：Vite + React 19 + TypeScript + Tailwind 4 精简脚手架（FSD 目录约定）

## 前端

```bash
cd frontend
pnpm install
pnpm dev
```

开发服务器默认 `http://localhost:5173`，`/api` 与 `/ws` 代理到 `http://127.0.0.1:8080`。

```bash
pnpm build
```

## 后端

```bash
cd backend
./gradlew bootRun
```

具体端口与配置以 `backend/` 内 Gradle / Spring 配置为准。
