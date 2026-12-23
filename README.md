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

### 构建自测报告

在 `frontend/` 安装锁定的依赖之后，传入实际受测的完整 Git 提交号和本次构建号。

```bash
npm run test:ci -- "$TESTED_SHA" "$BUILD_NUMBER"
```

同一次测试输出 `test-results/report/index.html`、`report.css` 和 `vitest.json`。报告无需执行脚本。构建失败时仍保留已生成的结果，测试进程异常退出且缺少结果时构建报错。报告目录单独归档，不打入发布制品。

Jenkins 在测试阶段的 `post { always { … } }` 中归档整个目录。例如在工作区的 `source/frontend` 下运行测试时使用以下配置。

```groovy
archiveArtifacts artifacts: 'source/frontend/test-results/report/**', fingerprint: true
```

G2 的 `self_test_url` 使用 `${BUILD_URL}artifact/source/frontend/test-results/report/index.html`。用评审身份确认可直接打开，核对构建号、提交和测试范围。若归档服务强制下载，由项目提供经授权的静态报告页。GitHub Actions 的下载包仅用于留档。

## 后端

```bash
cd backend
./gradlew bootRun
```

具体端口与配置以 `backend/` 内 Gradle / Spring 配置为准。
