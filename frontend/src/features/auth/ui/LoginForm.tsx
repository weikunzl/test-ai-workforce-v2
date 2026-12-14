import { useState, type FormEvent } from "react";
import { isAxiosError } from "axios";
import type { CurrentUser, LoginCredentials } from "../api";
import { useAuth } from "../model/AuthContext";

/** 服务端没有给出文案时的兜底提示 */
const FALLBACK_MESSAGE = "登录失败，请稍后重试";

export interface LoginFormProps {
  /** 登录成功后的回调；导航等由上层决定 */
  onSuccess?: (user: CurrentUser) => void;
}

interface FormState {
  email: string;
  password: string;
  keepLogin: boolean;
}

function getServerMessage(error: unknown): string {
  if (!isAxiosError(error)) return FALLBACK_MESSAGE;
  return error.response?.data?.message ?? FALLBACK_MESSAGE;
}

/** 登录表单：邮箱、密码、保持登录、登录按钮；失败后清空密码、保留邮箱 */
export function LoginForm({ onSuccess }: LoginFormProps) {
  const { signIn } = useAuth();
  const [form, setForm] = useState<FormState>({ email: "", password: "", keepLogin: false });
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  function update<K extends keyof FormState>(field: K, value: FormState[K]) {
    setForm((prev) => ({ ...prev, [field]: value }));
  }

  function validate(): string | null {
    if (!form.email.trim() && !form.password) return "请填写邮箱和密码";
    if (!form.email.trim()) return "请填写邮箱";
    if (!form.password) return "请填写密码";
    return null;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;

    const prompt = validate();
    if (prompt) {
      setError(prompt);
      return;
    }

    setSubmitting(true);
    setError(null);
    const credentials: LoginCredentials = {
      email: form.email,
      password: form.password,
      keepLogin: form.keepLogin,
    };
    try {
      const user = await signIn(credentials);
      onSuccess?.(user);
    } catch (err) {
      setError(getServerMessage(err));
      setForm((prev) => ({ ...prev, password: "" }));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex w-full max-w-sm flex-col gap-4">
      <div className="flex flex-col gap-1">
        <label htmlFor="login-email" className="text-sm font-medium text-slate-700">
          邮箱
        </label>
        <input
          id="login-email"
          name="email"
          type="email"
          autoComplete="username"
          value={form.email}
          onChange={(e) => update("email", e.target.value)}
          disabled={submitting}
        />
      </div>
      <div className="flex flex-col gap-1">
        <label htmlFor="login-password" className="text-sm font-medium text-slate-700">
          密码
        </label>
        <input
          id="login-password"
          name="password"
          type="password"
          autoComplete="current-password"
          value={form.password}
          onChange={(e) => update("password", e.target.value)}
          disabled={submitting}
        />
      </div>
      <label className="flex items-center gap-2 text-sm text-slate-700">
        <input
          type="checkbox"
          checked={form.keepLogin}
          onChange={(e) => update("keepLogin", e.target.checked)}
          disabled={submitting}
        />
        保持登录
      </label>
      {error && (
        <p role="alert" className="text-sm text-red-600">
          {error}
        </p>
      )}
      <button type="submit" disabled={submitting} aria-busy={submitting}>
        登录
      </button>
    </form>
  );
}
