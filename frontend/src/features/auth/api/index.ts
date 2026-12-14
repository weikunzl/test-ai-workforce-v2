import { http } from "@/shared/api";

/** 当前登录的账号（契约见 design D-6） */
export interface CurrentUser {
  id: string;
  email: string;
  displayName: string;
}

export interface LoginCredentials {
  email: string;
  password: string;
  keepLogin: boolean;
}

/** 登录成功时服务端通过 HttpOnly Cookie 建立会话，页面不保存任何凭据 */
export function login(credentials: LoginCredentials): Promise<CurrentUser> {
  return http.post<CurrentUser>("/auth/login", credentials).then((res) => res.data);
}

/** 登出幂等：无论有没有会话都返回 204 */
export function logout(): Promise<void> {
  return http.post("/auth/logout").then(() => undefined);
}

/** 用会话 Cookie 换当前账号；未登录时抛出 401 `unauthenticated` */
export function me(): Promise<CurrentUser> {
  return http.get<CurrentUser>("/auth/me").then((res) => res.data);
}
