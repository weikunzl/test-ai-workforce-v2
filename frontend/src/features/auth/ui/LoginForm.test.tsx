import { delay, http, HttpResponse } from "msw";
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { server } from "@/test/server";
import { knownUser } from "@/test/handlers";
import { MemoryRouter } from "react-router-dom";
import type { CurrentUser } from "../api";
import { AuthProvider } from "../model/AuthContext";
import { LoginForm, type LoginFormProps } from "./LoginForm";

const LOGIN_URL = "*/api/auth/login";
const SYNTHETIC_PASSWORD = "Synthetic-Only-01";

function rejectedLogin(message = "邮箱或密码错误") {
  return HttpResponse.json({ error_code: "invalid_credentials", message }, { status: 401 });
}

function fillForm(values: { email?: string; password?: string }) {
  if (values.email !== undefined) {
    fireEvent.change(screen.getByLabelText("邮箱"), { target: { value: values.email } });
  }
  if (values.password !== undefined) {
    fireEvent.change(screen.getByLabelText("密码"), { target: { value: values.password } });
  }
}

/** 表单经 AuthProvider 提交登录，这里只补上路由与 Provider；断言不依赖它们 */
function renderForm(props: LoginFormProps = {}) {
  return render(
    <MemoryRouter>
      <AuthProvider>
        <LoginForm {...props} />
      </AuthProvider>
    </MemoryRouter>,
  );
}

describe("LoginForm", () => {
  beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
  afterEach(() => server.resetHandlers());
  afterAll(() => server.close());

  it("test_showsRequiredControls_when_rendered", () => {
    renderForm();

    expect(screen.getByLabelText("邮箱")).toBeInTheDocument();
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    expect(screen.getByRole("checkbox", { name: "保持登录" })).not.toBeChecked();
    expect(screen.getByRole("button", { name: "登录" })).toBeEnabled();
  });

  it("test_showsPromptAndSendsNoRequest_when_submittedWithBothFieldsEmpty", () => {
    const loginSpy = vi.fn(() => rejectedLogin());
    server.use(http.post(LOGIN_URL, loginSpy));
    renderForm();

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    expect(screen.getByRole("alert")).toHaveTextContent("请填写邮箱和密码");
    expect(loginSpy).not.toHaveBeenCalled();
  });

  it("test_showsPromptAndSendsNoRequest_when_submittedWithoutPassword", () => {
    const loginSpy = vi.fn(() => rejectedLogin());
    server.use(http.post(LOGIN_URL, loginSpy));
    renderForm();
    fillForm({ email: knownUser.email });

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    expect(screen.getByRole("alert")).toHaveTextContent("请填写密码");
    expect(loginSpy).not.toHaveBeenCalled();
  });

  it("test_showsServerMessageAndKeepsEmail_when_loginRejected", async () => {
    server.use(http.post(LOGIN_URL, () => rejectedLogin()));
    renderForm();
    fillForm({ email: knownUser.email, password: "Wrong1234" });

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("邮箱或密码错误"));
    expect(screen.getByLabelText("密码")).toHaveValue("");
    expect(screen.getByLabelText("邮箱")).toHaveValue(knownUser.email);
  });

  it("test_disablesSubmitButton_while_loginInProgress", async () => {
    server.use(
      http.post(LOGIN_URL, async () => {
        await delay(300);
        return HttpResponse.json(knownUser, { status: 200 });
      }),
    );
    const onSuccess = vi.fn();
    renderForm({ onSuccess });
    fillForm({ email: knownUser.email, password: knownUser.password });

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    expect(screen.getByRole("button", { name: "登录" })).toBeDisabled();
    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith(knownUser));
    expect(screen.getByRole("button", { name: "登录" })).toBeEnabled();
  });

  it("test_callsLoginWithEnteredCredentials_when_submitted", async () => {
    let receivedBody: unknown;
    server.use(
      http.post(LOGIN_URL, async ({ request }) => {
        receivedBody = await request.json();
        return HttpResponse.json(knownUser, { status: 200 });
      }),
    );
    const onSuccess = vi.fn<(user: CurrentUser) => void>();
    renderForm({ onSuccess });
    fillForm({ email: knownUser.email, password: knownUser.password });
    fireEvent.click(screen.getByRole("checkbox", { name: "保持登录" }));

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith(knownUser));
    expect(receivedBody).toEqual({
      email: knownUser.email,
      password: knownUser.password,
      keepLogin: true,
    });
  });

  it("test_rendersPasswordHiddenByDefault_when_loginPageOpens", () => {
    renderForm();

    const password = screen.getByLabelText("密码");
    expect(password).toHaveAttribute("type", "password");
    const toggle = screen.getByRole("button", { name: "显示密码" });
    expect(toggle).toHaveAttribute("type", "button");
    expect(toggle).toHaveAttribute("aria-controls", "login-password");
    expect(toggle).toHaveAttribute("title", "显示密码");
    const icon = toggle.querySelector("svg");
    expect(icon).not.toBeNull();
    expect(icon).toHaveAttribute("aria-hidden", "true");
    expect(icon).toHaveAttribute("focusable", "false");
    expect(document.querySelector("[aria-live]")).toBeNull();
    expect(toggle).not.toHaveAttribute("aria-pressed");
  });

  it("test_exposesToggleSemantics_when_passwordHiddenOrVisible", () => {
    renderForm();

    const hidden = screen.getByRole("button", { name: "显示密码" });
    expect(hidden).toHaveAccessibleName("显示密码");
    expect(hidden).toHaveAttribute("aria-label", "显示密码");
    expect(hidden).toHaveAttribute("title", "显示密码");
    expect(hidden).toHaveAttribute("aria-controls", "login-password");

    fireEvent.click(hidden);

    const visible = screen.getByRole("button", { name: "隐藏密码" });
    expect(visible).toHaveAccessibleName("隐藏密码");
    expect(visible).toHaveAttribute("aria-label", "隐藏密码");
    expect(visible).toHaveAttribute("title", "隐藏密码");
    expect(visible).toHaveAttribute("aria-controls", "login-password");
    expect(visible).not.toHaveAttribute("aria-pressed");
    expect(visible.querySelector("svg")).toHaveAttribute("aria-hidden", "true");
    expect(visible.querySelector("svg")).toHaveAttribute("focusable", "false");
    expect(document.querySelector("[aria-live]")).toBeNull();
    expect(screen.getByLabelText("密码")).toHaveAccessibleName("密码");
  });

  it("test_togglesPasswordVisibility_keepingValueAndNotSubmitting", () => {
    const loginSpy = vi.fn(() => rejectedLogin());
    server.use(http.post(LOGIN_URL, loginSpy));
    renderForm();
    const password = screen.getByLabelText("密码");
    const form = password.closest("form")!;
    const submitListener = vi.fn();
    form.addEventListener("submit", submitListener);
    fireEvent.change(password, { target: { value: SYNTHETIC_PASSWORD } });
    expect(password).toHaveAttribute("type", "password");

    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));

    expect(password).toHaveAttribute("type", "text");
    expect(password).toHaveValue(SYNTHETIC_PASSWORD);
    expect(screen.getByRole("button", { name: "隐藏密码" })).toBeInTheDocument();
    expect(submitListener).not.toHaveBeenCalled();
    expect(loginSpy).not.toHaveBeenCalled();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "隐藏密码" }));

    expect(password).toHaveAttribute("type", "password");
    expect(password).toHaveValue(SYNTHETIC_PASSWORD);
    expect(screen.getByRole("button", { name: "显示密码" })).toBeInTheDocument();
    expect(submitListener).not.toHaveBeenCalled();
    expect(loginSpy).not.toHaveBeenCalled();
  });

  it("test_doesNotValidateOrRequest_when_togglingWithExistingError", () => {
    const loginSpy = vi.fn(() => rejectedLogin());
    server.use(http.post(LOGIN_URL, loginSpy));
    renderForm();

    fireEvent.click(screen.getByRole("button", { name: "登录" }));
    expect(screen.getByRole("alert")).toHaveTextContent("请填写邮箱和密码");

    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "text");
    expect(screen.getByRole("alert")).toHaveTextContent("请填写邮箱和密码");
    expect(loginSpy).not.toHaveBeenCalled();

    fillForm({ email: knownUser.email });
    fireEvent.click(screen.getByRole("button", { name: "隐藏密码" }));
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    expect(screen.getByRole("alert")).toHaveTextContent("请填写邮箱和密码");

    fillForm({ password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "text");
    expect(screen.getByRole("alert")).toHaveTextContent("请填写邮箱和密码");
    expect(loginSpy).not.toHaveBeenCalled();
  });

  it("test_switchesWithNativeButtonActivation_keepingFocus_when_buttonFocused", () => {
    const loginSpy = vi.fn(() => rejectedLogin());
    server.use(http.post(LOGIN_URL, loginSpy));
    renderForm();
    const toggle = screen.getByRole("button", { name: "显示密码" });
    toggle.focus();
    expect(toggle).toHaveFocus();

    fireEvent.click(toggle);

    const visible = screen.getByRole("button", { name: "隐藏密码" });
    expect(visible).toHaveFocus();
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "text");
    expect(loginSpy).not.toHaveBeenCalled();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("test_movesFocusInExpectedOrder_when_tabbing", () => {
    renderForm();

    const order = [
      screen.getByLabelText("邮箱"),
      screen.getByLabelText("密码"),
      screen.getByRole("button", { name: "显示密码" }),
      screen.getByRole("checkbox", { name: "保持登录" }),
      screen.getByRole("button", { name: "登录" }),
    ];
    for (const element of order) {
      expect(element).not.toHaveAttribute("tabindex", "-1");
    }
    for (const [current, next] of order.slice(1).map((element, index) => [order[index]!, element] as const)) {
      expect(current.compareDocumentPosition(next) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    }
  });

  it("test_disablesToggleButton_when_submitting", async () => {
    server.use(
      http.post(LOGIN_URL, async () => {
        await delay(150);
        return HttpResponse.json(knownUser, { status: 200 });
      }),
    );
    renderForm();
    fillForm({ email: knownUser.email, password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    expect(screen.getByRole("button", { name: "显示密码" })).toBeDisabled();
    expect(screen.getByLabelText("密码")).toBeDisabled();
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    await waitFor(() => expect(screen.getByRole("button", { name: "登录" })).toBeEnabled());
    expect(screen.getByRole("button", { name: "显示密码" })).toBeEnabled();
  });

  it("test_restoresHiddenState_when_submittingVisiblePassword", async () => {
    let calls = 0;
    let receivedBody: unknown;
    server.use(
      http.post(LOGIN_URL, async ({ request }) => {
        calls += 1;
        receivedBody = await request.json();
        return HttpResponse.json(knownUser, { status: 200 });
      }),
    );
    const onSuccess = vi.fn<(user: CurrentUser) => void>();
    renderForm({ onSuccess });
    fillForm({ email: knownUser.email, password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("checkbox", { name: "保持登录" }));
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));
    const password = screen.getByLabelText("密码");
    expect(password).toHaveAttribute("type", "text");

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    expect(password).toHaveAttribute("type", "password");
    expect(screen.getByRole("button", { name: "显示密码" })).toBeInTheDocument();
    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith(knownUser));
    expect(calls).toBe(1);
    expect(receivedBody).toEqual({
      email: knownUser.email,
      password: SYNTHETIC_PASSWORD,
      keepLogin: true,
    });
  });

  it("test_keepsMaskedValue_when_validationFailsAfterVisibleSubmit", () => {
    const loginSpy = vi.fn(() => rejectedLogin());
    server.use(http.post(LOGIN_URL, loginSpy));
    renderForm();
    fillForm({ password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    expect(screen.getByRole("alert")).toHaveTextContent("请填写邮箱");
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    expect(screen.getByLabelText("密码")).toHaveValue(SYNTHETIC_PASSWORD);
    expect(screen.getByRole("button", { name: "显示密码" })).toBeEnabled();
    expect(loginSpy).not.toHaveBeenCalled();
  });

  it("test_clearsPasswordAndStaysHidden_when_loginRejectedAfterVisibleSubmit", async () => {
    server.use(http.post(LOGIN_URL, () => rejectedLogin()));
    renderForm();
    fillForm({ email: knownUser.email, password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("checkbox", { name: "保持登录" }));
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("邮箱或密码错误"));
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    expect(screen.getByLabelText("密码")).toHaveValue("");
    expect(screen.getByLabelText("邮箱")).toHaveValue(knownUser.email);
    expect(screen.getByRole("checkbox", { name: "保持登录" })).toBeChecked();
    expect(screen.getByRole("button", { name: "显示密码" })).toBeEnabled();
  });

  it("test_showsFallbackMessage_when_errorHasNoServerMessage", async () => {
    server.use(http.post(LOGIN_URL, () => HttpResponse.json({ error_code: "x" }, { status: 401 })));
    renderForm();
    fillForm({ email: knownUser.email, password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("登录失败，请稍后重试"));
    expect(screen.getByLabelText("密码")).toHaveValue("");
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    expect(screen.getByRole("button", { name: "显示密码" })).toBeEnabled();
  });

  it("test_restoresHiddenState_when_networkFailsAfterVisibleSubmit", async () => {
    server.use(http.post(LOGIN_URL, () => HttpResponse.error()));
    renderForm();
    fillForm({ email: knownUser.email, password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));

    fireEvent.click(screen.getByRole("button", { name: "登录" }));

    await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("登录失败，请稍后重试"));
    expect(screen.getByLabelText("密码")).toHaveValue("");
    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    expect(screen.getByRole("button", { name: "显示密码" })).toBeEnabled();
  });

  it("test_resetsToHidden_when_formRemountsAfterSuccessfulLogin", async () => {
    server.use(http.post(LOGIN_URL, () => HttpResponse.json(knownUser, { status: 200 })));
    const onSuccess = vi.fn();
    const first = renderForm({ onSuccess });
    fillForm({ email: knownUser.email, password: SYNTHETIC_PASSWORD });
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));
    fireEvent.click(screen.getByRole("button", { name: "登录" }));
    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith(knownUser));
    first.unmount();

    renderForm();

    expect(screen.getByLabelText("密码")).toHaveAttribute("type", "password");
    expect(screen.getByLabelText("密码")).toHaveValue("");
    expect(screen.getByRole("button", { name: "显示密码" })).toBeInTheDocument();
  });

  it("test_preservesAutofillAttributesAndValue_when_toggling", () => {
    renderForm();
    const password = screen.getByLabelText("密码");
    expect(password).toHaveAttribute("id", "login-password");
    expect(password).toHaveAttribute("name", "password");
    expect(password).toHaveAttribute("autocomplete", "current-password");
    expect(password).toHaveAttribute("autocapitalize", "none");
    expect(password).toHaveAttribute("autocorrect", "off");
    expect(password).toHaveAttribute("spellcheck", "false");

    fireEvent.change(password, { target: { value: SYNTHETIC_PASSWORD } });
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));

    expect(password).toHaveAttribute("type", "text");
    expect(password).toHaveValue(SYNTHETIC_PASSWORD);
    expect(password).toHaveAttribute("autocomplete", "current-password");
    expect(password).toHaveAttribute("name", "password");
    expect(screen.getByLabelText("密码")).toBe(password);
  });

  it("test_writesNoStorageOrUrlAndLogsNothing_when_toggling", () => {
    const logSpy = vi.spyOn(console, "log").mockImplementation(() => {});
    const errorSpy = vi.spyOn(console, "error").mockImplementation(() => {});
    const warnSpy = vi.spyOn(console, "warn").mockImplementation(() => {});
    const href = window.location.href;
    localStorage.clear();
    sessionStorage.clear();
    try {
      renderForm();
      fillForm({ password: SYNTHETIC_PASSWORD });
      fireEvent.click(screen.getByRole("button", { name: "显示密码" }));
      fireEvent.click(screen.getByRole("button", { name: "隐藏密码" }));

      expect(localStorage.length).toBe(0);
      expect(sessionStorage.length).toBe(0);
      expect(window.location.href).toBe(href);
      expect(document.cookie).not.toContain(SYNTHETIC_PASSWORD);
      expect(logSpy).not.toHaveBeenCalled();
      expect(errorSpy).not.toHaveBeenCalled();
      expect(warnSpy).not.toHaveBeenCalled();
    } finally {
      logSpy.mockRestore();
      errorSpy.mockRestore();
      warnSpy.mockRestore();
    }
  });

  it("test_makesNoRequest_when_togglingVisibility", () => {
    const loginSpy = vi.fn(() => rejectedLogin());
    server.use(http.post(LOGIN_URL, loginSpy));
    renderForm();
    fillForm({ email: knownUser.email, password: SYNTHETIC_PASSWORD });

    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));
    fireEvent.click(screen.getByRole("button", { name: "隐藏密码" }));
    fireEvent.click(screen.getByRole("button", { name: "显示密码" }));
    fireEvent.click(screen.getByRole("button", { name: "隐藏密码" }));

    expect(loginSpy).not.toHaveBeenCalled();
  });

  it("test_hasNoPasswordRecoveryEntry_when_rendered", () => {
    renderForm();

    expect(
      screen.queryByRole("link", { name: /找回|忘记|重置密码|forgot/i }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: /找回|忘记|重置密码|forgot/i }),
    ).not.toBeInTheDocument();
    expect(screen.queryByText(/找回密码|忘记密码|重置密码|forgot password/i)).not.toBeInTheDocument();
  });
});
