import { http, HttpResponse } from "msw";
import { useEffect } from "react";
import { MemoryRouter, useLocation } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { server } from "@/test/server";
import { knownUser } from "@/test/handlers";
import { AuthProvider, useAuth } from "@/features/auth";
import { HomePage } from "./HomePage";

const ME_URL = "*/api/auth/me";
const LOGOUT_URL = "*/api/auth/logout";

/** 测试夹具：挂载后向服务端确认会话，相当于用户已经登录 */
function ConfirmSessionOnMount() {
  const { status, refresh } = useAuth();
  useEffect(() => {
    if (status === "unknown") void refresh();
  }, [status, refresh]);
  return null;
}

function LocationProbe() {
  const location = useLocation();
  return <output data-testid="location">{location.pathname}</output>;
}

function renderShell() {
  return render(
    <MemoryRouter initialEntries={["/"]}>
      <AuthProvider>
        <ConfirmSessionOnMount />
        <HomePage />
      </AuthProvider>
      <LocationProbe />
    </MemoryRouter>,
  );
}

const currentLocation = () => screen.getByTestId("location");

describe("HomePage (post-login shell)", () => {
  beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
  afterEach(() => server.resetHandlers());
  afterAll(() => server.close());

  it("test_showsDisplayNameAndLogoutEntry_when_authenticated", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser, { status: 200 })));

    renderShell();

    await waitFor(() => expect(screen.getByText(knownUser.displayName)).toBeInTheDocument());
    expect(screen.getByRole("button", { name: "登出" })).toBeEnabled();
  });

  it("test_callsLogoutAndRedirectsToLogin_when_logoutClicked", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser, { status: 200 })));
    const logoutSpy = vi.fn(() => new HttpResponse(null, { status: 204 }));
    server.use(http.post(LOGOUT_URL, logoutSpy));
    renderShell();
    await waitFor(() => expect(screen.getByRole("button", { name: "登出" })).toBeInTheDocument());

    fireEvent.click(screen.getByRole("button", { name: "登出" }));

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/login"));
    expect(logoutSpy).toHaveBeenCalledTimes(1);
    expect(screen.queryByText(knownUser.displayName)).not.toBeInTheDocument();
  });

  it("test_doesNotShowScaffoldCopy_when_homePageRendered", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser, { status: 200 })));

    renderShell();

    await waitFor(() => expect(screen.getByText(knownUser.displayName)).toBeInTheDocument());
    expect(screen.queryByText(/脚手架|FSD|Vite|Tailwind|开发代理/)).not.toBeInTheDocument();
  });

  it("test_rendersVndAmountPreviewWithExistingShell", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser, { status: 200 })));

    renderShell();

    await waitFor(() => expect(screen.getByText(knownUser.displayName)).toBeInTheDocument());
    expect(screen.getByRole("heading", { level: 1, name: "test-ai-workforce" })).toBeVisible();
    expect(screen.getByText("Đơn vị tiền tệ: VND")).toBeVisible();
    expect(screen.getByText("这里是登录后才能访问的业务页面。")).toBeVisible();
    expect(screen.getByRole("button", { name: "登出" })).toBeVisible();

    expect(
      screen.getByRole("heading", { level: 2, name: "Xem trước định dạng số tiền VND" }),
    ).toBeVisible();
    const amountInput = screen.getByLabelText("Số tiền (VND)");
    expect(screen.getByTestId("vnd-amount-preview")).toHaveTextContent(
      "Nhập số tiền để xem trước định dạng.",
    );
    expect(screen.getByRole("button", { name: "Xóa" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Sao chép" })).toBeDisabled();

    fireEvent.change(amountInput, { target: { value: "1234567" } });
    expect(screen.getByTestId("vnd-amount-preview")).toHaveTextContent("1.234.567 ₫");
    expect(screen.queryByText(/脚手架|FSD|Vite|Tailwind|开发代理/)).not.toBeInTheDocument();
  });
});
