import { Navigate, Route, Routes } from "react-router-dom";
import { LOGIN_PATH } from "@/features/auth";
import { HomePage } from "@/pages/home";
import { LoginPage } from "@/pages/login";
import { RequireAuth } from "./RequireAuth";

/** 路由表：`/login` 公开，其余页面都在守卫之后 */
export function AppRoutes() {
  return (
    <Routes>
      <Route path={LOGIN_PATH} element={<LoginPage />} />
      <Route
        path="/"
        element={
          <RequireAuth>
            <HomePage />
          </RequireAuth>
        }
      />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
