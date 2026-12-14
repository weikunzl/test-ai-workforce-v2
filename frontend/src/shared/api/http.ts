import axios, { type AxiosError } from "axios";

/** 统一 HTTP 客户端，业务 api 切片复用 */
export const http = axios.create({
  baseURL: "/api",
  timeout: 30_000,
});

/** 后端约定的「需要先登录」错误码；其他错误码原样抛给调用方 */
const UNAUTHENTICATED_ERROR_CODE = "unauthenticated";

type UnauthenticatedListener = () => void;
const unauthenticatedListeners = new Set<UnauthenticatedListener>();

function isUnauthenticated(error: unknown): boolean {
  if (!axios.isAxiosError(error)) return false;
  return (
    error.response?.status === 401 &&
    error.response.data?.error_code === UNAUTHENTICATED_ERROR_CODE
  );
}

/**
 * 注册「收到未认证响应」的监听。本层只认识 401 + `error_code=unauthenticated`，
 * 不知道登录页的存在；返回取消订阅的函数。
 */
export function onUnauthenticated(listener: UnauthenticatedListener): () => void {
  unauthenticatedListeners.add(listener);
  return () => {
    unauthenticatedListeners.delete(listener);
  };
}

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError) => {
    if (isUnauthenticated(error)) {
      unauthenticatedListeners.forEach((listener) => listener());
    }
    return Promise.reject(error);
  },
);
