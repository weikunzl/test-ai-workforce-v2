/**
 * 登录成功后的跳转目标：只接受以单个 `/` 开头的站内路径。
 * 外部地址（`https://…`）、协议相对地址（`//host`）以及浏览器会归一成 `//` 的 `/\host` 都回 `/`。
 */
export function resolveRedirectTarget(from: unknown): string {
  if (typeof from !== "string") return "/";
  if (!from.startsWith("/")) return "/";
  if (from.startsWith("//") || from.startsWith("/\\")) return "/";
  return from;
}
