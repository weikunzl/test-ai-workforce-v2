import { http, HttpResponse } from "msw";
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from "vitest";
import { server } from "@/test/server";
import { http as client, onUnauthenticated } from "./http";

const UNAUTHENTICATED_401 = () =>
  HttpResponse.json(
    { error_code: "unauthenticated", message: "请先登录" },
    { status: 401 },
  );

describe("http client: unauthenticated notification", () => {
  beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
  afterEach(() => server.resetHandlers());
  afterAll(() => server.close());

  it("test_notifiesSubscriberOnce_when_responseIs401Unauthenticated", async () => {
    const listener = vi.fn();
    const unsubscribe = onUnauthenticated(listener);
    server.use(http.get("*/api/auth/me", UNAUTHENTICATED_401));

    await expect(client.get("/auth/me")).rejects.toMatchObject({
      response: { status: 401 },
    });
    unsubscribe();

    expect(listener).toHaveBeenCalledTimes(1);
  });

  it("test_doesNotNotify_when_errorCodeIsInvalidCredentials", async () => {
    const listener = vi.fn();
    const unsubscribe = onUnauthenticated(listener);
    server.use(
      http.post("*/api/auth/login", () =>
        HttpResponse.json(
          { error_code: "invalid_credentials", message: "邮箱或密码错误" },
          { status: 401 },
        ),
      ),
    );

    await expect(
      client.post("/auth/login", { email: "a@b.com", password: "x" }),
    ).rejects.toMatchObject({ response: { status: 401 } });
    unsubscribe();

    expect(listener).not.toHaveBeenCalled();
  });

  it("test_doesNotNotify_when_statusIs400", async () => {
    const listener = vi.fn();
    const unsubscribe = onUnauthenticated(listener);
    server.use(
      http.post("*/api/auth/login", () =>
        HttpResponse.json(
          { error_code: "invalid_parameter", message: "参数错误" },
          { status: 400 },
        ),
      ),
    );

    await expect(
      client.post("/auth/login", { email: "", password: "" }),
    ).rejects.toMatchObject({ response: { status: 400 } });
    unsubscribe();

    expect(listener).not.toHaveBeenCalled();
  });

  it("test_doesNotNotify_when_statusIs500", async () => {
    const listener = vi.fn();
    const unsubscribe = onUnauthenticated(listener);
    server.use(
      http.get("*/api/auth/me", () =>
        HttpResponse.json({ error_code: "internal_error", message: "系统错误" }, { status: 500 }),
      ),
    );

    await expect(client.get("/auth/me")).rejects.toMatchObject({
      response: { status: 500 },
    });
    unsubscribe();

    expect(listener).not.toHaveBeenCalled();
  });

  it("test_rejectsWithOriginalError_when_noSubscriberAndResponseIs401Unauthenticated", async () => {
    server.use(http.get("*/api/auth/me", UNAUTHENTICATED_401));

    await expect(client.get("/auth/me")).rejects.toMatchObject({
      isAxiosError: true,
      response: { status: 401, data: { error_code: "unauthenticated" } },
    });
  });

  it("test_stopsNotifying_when_subscriberUnsubscribes", async () => {
    const listener = vi.fn();
    const unsubscribe = onUnauthenticated(listener);
    unsubscribe();
    server.use(http.get("*/api/auth/me", UNAUTHENTICATED_401));

    await expect(client.get("/auth/me")).rejects.toMatchObject({
      response: { status: 401 },
    });

    expect(listener).not.toHaveBeenCalled();
  });
});
