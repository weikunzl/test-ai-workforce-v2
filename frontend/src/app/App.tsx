import { BrowserRouter } from "react-router-dom";
import { AuthProvider } from "@/features/auth";
import { AppRoutes } from "./AppRoutes";

/** 应用壳：路由器、认证状态 Provider、路由表 */
export function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </BrowserRouter>
  );
}
