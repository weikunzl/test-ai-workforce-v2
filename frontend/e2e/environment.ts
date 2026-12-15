import path from "node:path";

/**
 * 端到端（L5）环境常量，`playwright.config.ts` 与用例共用。
 *
 * 后端：真实的 `backend/build/libs/fake-h2-demo.jar`，由 `e2e/start-backend.sh` 以替换数据源的方式启动
 * （本机没有 MySQL 和 Spring Cloud Config，H2 只在测试运行期类路径里，所以用 `-Dloader.path` 挂上），
 * 并先用 `init-admin` 命令造出下面的账号。前端：`pnpm build` 的产物经 `vite preview` 提供，`/api` 代理到后端。
 * 端口沿用 `vite.config.ts` 已有的 `SERVER_PORT`；H2 数据库等临时文件放 `scratchDir`，不进仓库。
 */
// 沿用 vite.config.ts 的 SERVER_PORT；空串按未设置处理
export const backendPort = Number(process.env.SERVER_PORT || 18080);

/** `vite preview` 的端口；固定值，被占用时 Playwright 直接报错而不是复用别人的服务 */
export const frontendPort = 14173;

export const baseURL = `http://127.0.0.1:${frontendPort}`;

export const scratchDir =
  process.env.E2E_SCRATCH_DIR ?? path.resolve(import.meta.dirname, "..", ".e2e-scratch");

/** 端到端专用的账号：姓名与规格里的示例一致，邮箱在保留域名 example.com 下，密码显然是测试用的 */
export const adminAccount = {
  name: "阮文A",
  email: "admin@e2e.example.com",
  password: "E2eAdmin2026pw",
} as const;

/** 关闭再打开浏览器的用例各自的用户数据目录 */
export function profileDir(testId: string): string {
  return path.join(scratchDir, "profiles", testId);
}
