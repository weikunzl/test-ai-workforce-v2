import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { onUnauthenticated } from "@/shared/api";
import { login, logout, me, type CurrentUser, type LoginCredentials } from "../api";

/** `unknown`：尚未向服务端确认；`authenticated` / `anonymous`：已确认 */
export type AuthStatus = "unknown" | "authenticated" | "anonymous";

/** 守卫跳转到登录页时附带的信息 */
export interface LoginRedirectState {
  /** 站内路径，登录成功后回到这里 */
  from?: string;
  /** `expired` 只在「之前已登录、之后才收到 401」时设置 */
  reason?: "expired";
}

export const LOGIN_PATH = "/login";

interface AuthContextValue {
  user: CurrentUser | null;
  status: AuthStatus;
  /** 当前「未登录」是否由会话失效（已登录后收到 401）造成 */
  sessionExpired: boolean;
  signIn(credentials: LoginCredentials): Promise<CurrentUser>;
  signOut(): Promise<void>;
  /** 向服务端确认当前会话；并发调用合并为一次请求 */
  refresh(): Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

/**
 * 当前用户状态。挂载时订阅 shared 层的未认证通知：
 * 只有「之前已登录、之后才收到 401」才把状态改为未登录并标记会话失效；
 * 跳转由 `RequireAuth` 守卫完成，本层不依赖路由。
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [status, setStatus] = useState<AuthStatus>("unknown");
  const [sessionExpired, setSessionExpired] = useState(false);

  const statusRef = useRef(status);
  statusRef.current = status;

  useEffect(() =>
    onUnauthenticated(() => {
      if (statusRef.current !== "authenticated") return;
      setUser(null);
      setSessionExpired(true);
      setStatus("anonymous");
    }), []);

  const inflightRefresh = useRef<Promise<void> | null>(null);
  const refresh = useCallback(() => {
    if (inflightRefresh.current) return inflightRefresh.current;
    inflightRefresh.current = me()
      .then((current) => {
        setUser(current);
        setSessionExpired(false);
        setStatus("authenticated");
      })
      .catch(() => {
        // 确认不到有效会话：按未登录处理，由守卫带去登录页
        setUser(null);
        setSessionExpired(false);
        setStatus("anonymous");
      })
      .finally(() => {
        inflightRefresh.current = null;
      });
    return inflightRefresh.current;
  }, []);

  const signIn = useCallback(async (credentials: LoginCredentials) => {
    const current = await login(credentials);
    setUser(current);
    setSessionExpired(false);
    setStatus("authenticated");
    return current;
  }, []);

  const signOut = useCallback(async () => {
    await logout();
    setUser(null);
    setSessionExpired(false);
    setStatus("anonymous");
  }, []);

  const value = { user, status, sessionExpired, signIn, signOut, refresh };
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used within AuthProvider");
  return context;
}
