import { http, HttpResponse } from "msw";
import { MemoryRouter, useLocation } from "react-router-dom";
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from "vitest";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { server } from "@/test/server";
import { knownUser } from "@/test/handlers";
import { me } from "@/features/auth";
import { AuthProvider } from "@/features/auth";
import { AppRoutes } from "./AppRoutes";

const CURRENCY = "Đơn vị tiền tệ: VND";
const LOGIN_URL = "*/api/auth/login";
const ME_URL = "*/api/auth/me";
/** 受保护首页（登录后的壳）的标题，用来判断子页面是否渲染 */
const HOME_HEADING = "test-ai-workforce";
const EXPIRED_NOTICE = "登录已失效，请重新登录";

/** 测试夹具：把当前地址渲染出来，供断言跳转结果 */
function LocationProbe() {
  const location = useLocation();
  return (
    <output data-testid="location">
      {location.pathname}
      {location.search}
    </output>
  );
}

interface TestEntry {
  pathname: string;
  search?: string;
  state?: unknown;
}

function renderApp(entry: TestEntry) {
  return render(
    <MemoryRouter
      initialEntries={[
        { pathname: entry.pathname, search: entry.search ?? "", state: entry.state },
      ]}
    >
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
      <LocationProbe />
    </MemoryRouter>,
  );
}

const currentLocation = () => screen.getByTestId("location");
const homeHeading = () => screen.getByRole("heading", { level: 1, name: HOME_HEADING });

function allowLogin() {
  server.use(http.post(LOGIN_URL, () => HttpResponse.json(knownUser, { status: 200 })));
}

function submitCredentials() {
  fireEvent.change(screen.getByLabelText("邮箱"), { target: { value: knownUser.email } });
  fireEvent.change(screen.getByLabelText("密码"), { target: { value: knownUser.password } });
  fireEvent.click(screen.getByRole("button", { name: "登录" }));
}

describe("App routes with RequireAuth and AuthProvider", () => {
  beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
  afterEach(() => server.resetHandlers());
  afterAll(() => server.close());

  it("test_redirectsToLoginAndCallsMeOnce_when_unauthenticatedUserOpensRoot", async () => {
    const meSpy = vi.fn(() =>
      HttpResponse.json({ error_code: "unauthenticated", message: "请先登录" }, { status: 401 }),
    );
    server.use(http.get(ME_URL, meSpy));

    renderApp({ pathname: "/" });

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/login"));
    expect(screen.queryByRole("heading", { name: HOME_HEADING })).not.toBeInTheDocument();
    expect(screen.queryByText(CURRENCY)).not.toBeInTheDocument();
    expect(meSpy).toHaveBeenCalledTimes(1);
  });

  it("test_rendersProtectedPage_when_meReturns200", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser, { status: 200 })));

    renderApp({ pathname: "/" });

    await waitFor(() => expect(homeHeading()).toBeInTheDocument());
    expect(currentLocation()).toHaveTextContent("/");
  });

  it("test_showsCurrencyOnce_when_validSessionReloadsHome", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser)));
    const firstVisit = renderApp({ pathname: "/" });
    expect(await screen.findByText(CURRENCY)).toBeVisible();

    firstVisit.unmount();
    renderApp({ pathname: "/" });

    await waitFor(() => expect(homeHeading()).toBeVisible());
    expect(screen.getByText(CURRENCY)).toBeVisible();
  });

  it("test_restoresCurrencyOnlyAfterLogin_when_userSignsOutAndBackIn", async () => {
    allowLogin();
    renderApp({ pathname: "/login" });
    await screen.findByLabelText("邮箱");
    expect(screen.queryByText(CURRENCY)).not.toBeInTheDocument();
    submitCredentials();
    expect(await screen.findByText(CURRENCY)).toBeVisible();

    fireEvent.click(screen.getByRole("button", { name: "登出" }));
    await screen.findByLabelText("邮箱");
    expect(screen.queryByText(CURRENCY)).not.toBeInTheDocument();

    submitCredentials();
    expect(await screen.findByText(CURRENCY)).toBeVisible();
  });

  it("test_returnsToOriginalPage_when_userLogsInAfterRedirect", async () => {
    allowLogin();

    renderApp({ pathname: "/", search: "?tab=1" });
    await waitFor(() => expect(currentLocation()).toHaveTextContent("/login"));

    submitCredentials();

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/?tab=1"));
    expect(homeHeading()).toBeInTheDocument();
  });

  it("test_redirectsToLoginWithExpiredNotice_when_401ArrivesAfterLogin", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser, { status: 200 })));
    renderApp({ pathname: "/" });
    await waitFor(() => expect(homeHeading()).toBeInTheDocument());

    // 已登录之后，任意接口返回 401 unauthenticated
    server.use(
      http.get(ME_URL, () =>
        HttpResponse.json({ error_code: "unauthenticated", message: "请先登录" }, { status: 401 }),
      ),
    );
    await act(async () => {
      await expect(me()).rejects.toMatchObject({ response: { status: 401 } });
    });

    expect(currentLocation()).toHaveTextContent("/login");
    expect(screen.getByRole("alert")).toHaveTextContent(EXPIRED_NOTICE);
    expect(screen.queryByText(CURRENCY)).not.toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: HOME_HEADING })).not.toBeInTheDocument();
  });

  it("test_doesNotShowExpiredNotice_when_401ArrivesWithoutLogin", async () => {
    renderApp({ pathname: "/" });

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/login"));
    expect(screen.queryByText(EXPIRED_NOTICE)).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "登录" })).toBeInTheDocument();
  });

  it("test_fallsBackToRoot_when_fromIsExternalUrl", async () => {
    allowLogin();

    renderApp({ pathname: "/login", state: { from: "https://evil.example/phish" } });
    submitCredentials();

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/"));
    expect(currentLocation()).not.toHaveTextContent("evil.example");
  });

  it("test_fallsBackToRoot_when_fromIsProtocolRelativeUrl", async () => {
    allowLogin();

    renderApp({ pathname: "/login", state: { from: "//evil.example/phish" } });
    submitCredentials();

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/"));
    expect(currentLocation()).not.toHaveTextContent("evil.example");
  });

  it("test_fallsBackToRoot_when_fromStartsWithBackslash", async () => {
    allowLogin();

    renderApp({ pathname: "/login", state: { from: "/\\evil.example" } });
    submitCredentials();

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/"));
    expect(currentLocation()).not.toHaveTextContent("evil.example");
  });

  it("test_keepsDeepLink_when_fromIsInSitePath", async () => {
    allowLogin();

    renderApp({ pathname: "/login", state: { from: "/?tab=2" } });
    submitCredentials();

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/?tab=2"));
  });

  it("test_doesNotRenderAmountPreview_whenUnauthenticated", async () => {
    renderApp({ pathname: "/" });

    await waitFor(() => expect(currentLocation()).toHaveTextContent("/login"));
    expect(
      screen.queryByRole("heading", { name: "Xem trước định dạng số tiền VND" }),
    ).not.toBeInTheDocument();
    expect(screen.queryByLabelText("Số tiền (VND)")).not.toBeInTheDocument();
    expect(screen.queryByTestId("vnd-amount-preview")).not.toBeInTheDocument();
  });

  it("test_showsEmptyAmountPreview_whenLoggedIn", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser, { status: 200 })));

    renderApp({ pathname: "/" });

    await waitFor(() => expect(homeHeading()).toBeInTheDocument());
    expect(screen.getByLabelText("Số tiền (VND)")).toHaveValue("");
    expect(screen.getByTestId("vnd-amount-preview")).toHaveTextContent(
      "Nhập số tiền để xem trước định dạng.",
    );
    expect(screen.getByRole("button", { name: "Xóa" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Sao chép" })).toBeDisabled();
  });

  it("test_resetsAmountPreview_whenSigningOutAndBackIn", async () => {
    allowLogin();

    renderApp({ pathname: "/login" });
    await screen.findByLabelText("邮箱");
    expect(screen.queryByLabelText("Số tiền (VND)")).not.toBeInTheDocument();

    submitCredentials();
    const amountInput = await screen.findByLabelText("Số tiền (VND)");
    fireEvent.change(amountInput, { target: { value: "1234567" } });
    expect(screen.getByTestId("vnd-amount-preview")).toHaveTextContent("1.234.567 ₫");

    fireEvent.click(screen.getByRole("button", { name: "登出" }));
    await screen.findByLabelText("邮箱");
    expect(screen.queryByLabelText("Số tiền (VND)")).not.toBeInTheDocument();

    submitCredentials();
    const reopened = await screen.findByLabelText("Số tiền (VND)");
    expect(reopened).toHaveValue("");
    expect(screen.getByTestId("vnd-amount-preview")).toHaveTextContent(
      "Nhập số tiền để xem trước định dạng.",
    );
    expect(screen.getByRole("button", { name: "Sao chép" })).toBeDisabled();
  });

  it("test_resetsAmountPreview_whenHomeRemounts", async () => {
    server.use(http.get(ME_URL, () => HttpResponse.json(knownUser)));

    const firstVisit = renderApp({ pathname: "/" });
    const amountInput = await screen.findByLabelText("Số tiền (VND)");
    fireEvent.change(amountInput, { target: { value: "1234567" } });
    expect(screen.getByTestId("vnd-amount-preview")).toHaveTextContent("1.234.567 ₫");

    firstVisit.unmount();
    renderApp({ pathname: "/" });

    await waitFor(() => expect(homeHeading()).toBeVisible());
    expect(screen.getByLabelText("Số tiền (VND)")).toHaveValue("");
    expect(screen.getByTestId("vnd-amount-preview")).toHaveTextContent(
      "Nhập số tiền để xem trước định dạng.",
    );
  });
});
