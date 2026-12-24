import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { LOGIN_PATH, useAuth } from "@/features/auth";
import { VndAmountPreview } from "@/features/vnd-amount-preview";

/** 登录后的应用壳：标题、当前登录人姓名、登出入口 */
export function HomePage() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();
  const [signingOut, setSigningOut] = useState(false);

  async function handleSignOut() {
    setSigningOut(true);
    try {
      await signOut();
      navigate(LOGIN_PATH, { replace: true });
    } catch {
      // 登出请求失败时停留在当前页，用户可以重试
    } finally {
      setSigningOut(false);
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-3xl flex-col gap-6 px-6 py-16">
      <header className="flex items-center justify-between gap-4">
        <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
          test-ai-workforce
        </h1>
        <div className="flex items-center gap-3 text-sm text-slate-700">
          <span data-testid="current-user-name">{user?.displayName}</span>
          <button type="button" onClick={handleSignOut} disabled={signingOut}>
            登出
          </button>
        </div>
      </header>
      <section className="rounded-lg border border-slate-200 bg-white p-6 text-slate-600">
        <p lang="vi" className="mb-2 font-medium text-slate-900">Đơn vị tiền tệ: VND</p>
        这里是登录后才能访问的业务页面。
      </section>
      <VndAmountPreview />
    </main>
  );
}
