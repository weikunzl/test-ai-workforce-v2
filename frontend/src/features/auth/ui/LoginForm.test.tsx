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
