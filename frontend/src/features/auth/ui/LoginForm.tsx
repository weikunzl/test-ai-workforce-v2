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

function EyeIcon({ className }: { className?: string }) {
  return (
    <svg
      aria-hidden="true"
      focusable="false"
      className={className}
      width="20"
      height="20"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d="M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0" />
      <circle cx="12" cy="12" r="3" />
    </svg>
  );
}

function EyeOffIcon({ className }: { className?: string }) {
  return (
    <svg
      aria-hidden="true"
      focusable="false"
      className={className}
      width="20"
      height="20"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d="M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49" />
      <path d="M14.084 14.158a3 3 0 0 1-4.242-4.242" />
      <path d="M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143" />
      <path d="m2 2 20 20" />
    </svg>
  );
}

/** 登录表单：邮箱、密码、保持登录、登录按钮；失败后清空密码、保留邮箱 */
export function LoginForm({ onSuccess }: LoginFormProps) {
  const { signIn } = useAuth();
  const [form, setForm] = useState<FormState>({ email: "", password: "", keepLogin: false });
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [passwordVisible, setPasswordVisible] = useState(false);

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

    setPasswordVisible(false);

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
      setPasswordVisible(false);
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
          className="min-h-11"
        />
      </div>
      <div className="flex flex-col gap-1">
        <label htmlFor="login-password" className="text-sm font-medium text-slate-700">
          密码
        </label>
        <div className="relative">
          <input
            id="login-password"
            name="password"
            type={passwordVisible ? "text" : "password"}
            autoComplete="current-password"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            value={form.password}
            onChange={(e) => update("password", e.target.value)}
            disabled={submitting}
            className="min-h-11 w-full pr-12"
          />
          <button
            type="button"
            aria-label={passwordVisible ? "隐藏密码" : "显示密码"}
            title={passwordVisible ? "隐藏密码" : "显示密码"}
            aria-controls="login-password"
            disabled={submitting}
            onClick={() => setPasswordVisible((visible) => !visible)}
            className="absolute inset-y-0 right-0 inline-flex w-11 min-h-11 cursor-pointer touch-manipulation items-center justify-center rounded-r-md text-slate-600 hover:bg-slate-100 hover:text-slate-900 active:bg-slate-200 active:text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600 disabled:cursor-not-allowed disabled:text-slate-500 disabled:hover:bg-transparent disabled:active:bg-transparent"
          >
            {passwordVisible ? (
              <EyeOffIcon className="size-5" />
            ) : (
              <EyeIcon className="size-5" />
            )}
          </button>
        </div>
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
