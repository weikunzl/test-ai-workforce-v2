import { defineConfig, devices } from "@playwright/test";
import { adminAccount, backendPort, baseURL, frontendPort, scratchDir } from "./e2e/environment";

/**
 * 端到端冒烟（L5）：真 Chromium + 真后端制品 + 构建后的前端。
 *
 * 两个 webServer 由 Playwright 拉起、用例跑完后停掉：
 *   - backend：`e2e/start-backend.sh`，缺 jar 时重新打包，用 init-admin 造账号后以前台进程启动；
 *   - frontend：`pnpm build` 之后 `vite preview` 提供构建产物，`/api` 按 vite.config.ts 的 preview.proxy 转到后端。
 * 不进 CI（CI 的 runner 没有浏览器）；本地跑：`pnpm test:e2e`。
 */
export default defineConfig({
  testDir: "./e2e",
  // 用例共用同一个后端和账号，顺序执行
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    baseURL,
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],

  webServer: [
    {
      name: "backend",
      command: `bash e2e/start-backend.sh "${scratchDir}"`,
      url: `http://127.0.0.1:${backendPort}/api/health/liveness`,
      // 重新打包 + init-admin + Web 启动，本机实测约 1–2 分钟
      timeout: 300_000,
      reuseExistingServer: false,
      gracefulShutdown: { signal: "SIGTERM", timeout: 10_000 },
      env: {
        SERVER_PORT: String(backendPort),
        E2E_ADMIN_NAME: adminAccount.name,
        E2E_ADMIN_EMAIL: adminAccount.email,
        E2E_ADMIN_PASSWORD: adminAccount.password,
      },
      // 制品日志在 scratchDir 里，只有脚本自己的失败信息走 stderr
      stdout: "ignore",
      stderr: "pipe",
    },
    {
      name: "frontend",
      command: `pnpm build && pnpm exec vite preview --host 127.0.0.1 --port ${frontendPort} --strictPort`,
      url: baseURL,
      timeout: 180_000,
      reuseExistingServer: false,
      gracefulShutdown: { signal: "SIGTERM", timeout: 5_000 },
      // vite.config.ts 用 SERVER_PORT 决定 /api 代理的目标
      env: { SERVER_PORT: String(backendPort) },
      // tsc 的类型错误走 stdout，所以也转出来
      stdout: "pipe",
      stderr: "pipe",
    },
  ],
});
