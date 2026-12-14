import { useEffect, type ReactNode } from "react";
import { Navigate, useLocation } from "react-router-dom";
import { LOGIN_PATH, useAuth, type LoginRedirectState } from "@/features/auth";

/**
 * 路由守卫：会话状态未知时向服务端确认一次；已登录渲染子页面；未登录跳到登录页。
 * `state.from` 记住原本要去的站内路径；会话失效造成的跳转再带 `state.reason = 'expired'`。
 */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { status, sessionExpired, refresh } = useAuth();
  const location = useLocation();

  useEffect(() => {
    if (status === "unknown") void refresh();
  }, [status, refresh]);

  if (status === "authenticated") return children;

  if (status === "anonymous") {
    const state: LoginRedirectState = sessionExpired
      ? { from: location.pathname + location.search, reason: "expired" }
      : { from: location.pathname + location.search };
    return <Navigate to={LOGIN_PATH} replace state={state} />;
  }

  return (
    <p role="status" className="p-6 text-sm text-slate-500">
      正在确认登录状态…
    </p>
  );
}
