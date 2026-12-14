import { useLocation, useNavigate } from "react-router-dom";
import {
  LoginForm,
  resolveRedirectTarget,
  type LoginRedirectState,
} from "@/features/auth";

/** 登录页：标题、失效提示（仅会话失效跳来时）、登录表单 */
export function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const redirectState = location.state as LoginRedirectState | null;
  const target = resolveRedirectTarget(redirectState?.from);

  return (
    <main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-6 px-6 py-16">
      <h1 className="text-2xl font-semibold tracking-tight text-slate-900">登录</h1>
      {redirectState?.reason === "expired" && (
        <p role="alert" className="rounded bg-amber-50 px-3 py-2 text-sm text-amber-800">
          登录已失效，请重新登录
        </p>
      )}
      <LoginForm onSuccess={() => navigate(target, { replace: true })} />
    </main>
  );
}
