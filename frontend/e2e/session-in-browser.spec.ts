import { rm } from "node:fs/promises";
import { chromium, expect, test, type BrowserContext, type Page } from "@playwright/test";
import { adminAccount, profileDir } from "./environment";
import {
  expectLoggedInHome,
  expectLoginPage,
  loginAs,
  logout,
  submitLogin,
  url,
} from "./login-flow";

/**
 * 任务 5.2：在真实浏览器里验证凭据的可见性与保持登录（L5）。
 */

/** 页面脚本能读到的浏览器存储内容 */
interface PageReadableStorage {
  cookie: string;
  localStorage: Record<string, string>;
  sessionStorage: Record<string, string>;
}

function readPageStorage(page: Page): Promise<PageReadableStorage> {
  return page.evaluate(() => {
    const entries = (storage: Storage): Record<string, string> => {
      const result: Record<string, string> = {};
      for (let i = 0; i < storage.length; i += 1) {
        const key = storage.key(i)!;
        result[key] = storage.getItem(key)!;
      }
      return result;
    };
    return {
      cookie: document.cookie,
      localStorage: entries(window.localStorage),
      sessionStorage: entries(window.sessionStorage),
    };
  });
}

/**
 * 在用户数据目录上启动一个持久化上下文（关闭浏览器后 Cookie 是否保留，只有这种上下文才能观察）。
 * `fresh` 为 true 时先清空目录，保证每次运行都从全新的浏览器开始。
 */
async function openPersistentBrowser(profile: string, options: { fresh: boolean }) {
  if (options.fresh) await rm(profile, { recursive: true, force: true });
  const context = await chromium.launchPersistentContext(profile, { headless: true });
  const page = context.pages()[0] ?? (await context.newPage());
  return { context, page };
}

test.describe("credentials and keep-login in a real browser (task 5.2)", () => {
  test("test_keepsCredentialsOutOfPageScripts_when_loggedIn", async ({ page }, testInfo) => {
    // Arrange
    await loginAs(page);

    // Act：在该业务页面上用页面脚本读取 Cookie、localStorage、sessionStorage
    const readable = await readPageStorage(page);
    const sessionCookie = (await page.context().cookies()).find((c) => c.name === "AUTH_SESSION");
    const observed = JSON.stringify(
      {
        documentCookie: readable.cookie,
        localStorageKeys: Object.keys(readable.localStorage),
        sessionStorageKeys: Object.keys(readable.sessionStorage),
        authSessionCookie: sessionCookie && {
          httpOnly: sessionCookie.httpOnly,
          sameSite: sessionCookie.sameSite,
          path: sessionCookie.path,
          domain: sessionCookie.domain,
          expires: sessionCookie.expires,
        },
      },
      null,
      2,
    );
    console.log(`page-readable storage:\n${observed}`);
    await testInfo.attach("page-readable-storage", { body: observed, contentType: "application/json" });

    // Assert：Cookie 由浏览器保管且脚本读不到；本地存储里没有任何凭据
    expect(sessionCookie, "AUTH_SESSION cookie must exist in the browser jar").toBeDefined();
    expect(readable.cookie, "document.cookie must not expose AUTH_SESSION").not.toContain("AUTH_SESSION");
    expect(sessionCookie?.httpOnly).toBe(true);
    const secrets = [adminAccount.password, sessionCookie?.value ?? "", adminAccount.email];
    for (const [store, entries] of [
      ["localStorage", readable.localStorage],
      ["sessionStorage", readable.sessionStorage],
    ] as const) {
      for (const [key, value] of Object.entries(entries)) {
        for (const secret of secrets) {
          expect(key, `${store} key must not contain a credential`).not.toContain(secret);
          expect(value, `${store}[${key}] must not contain a credential`).not.toContain(secret);
        }
      }
    }
  });

  test("test_requiresLoginAfterBrowserReopen_when_notKeepLogin", async ({}, testInfo) => {
    // Arrange：未保持登录，在持久化上下文里登录
    const profile = profileDir(testInfo.testId);
    const first = await openPersistentBrowser(profile, { fresh: true });
    await loginAs(first.page);
    await first.context.close();

    // Act：在同一个用户数据目录上重新打开浏览器，访问业务页面
    const second = await openPersistentBrowser(profile, { fresh: false });
    try {
      await second.page.goto(url("/"));

      // Assert：会话 Cookie 随浏览器关闭而消失，被带到登录页
      await expectLoginPage(second.page);
    } finally {
      await second.context.close();
    }
  });

  test("test_staysLoggedInAfterBrowserReopen_when_keepLogin", async ({}, testInfo) => {
    // Arrange：保持登录，在持久化上下文里登录
    const profile = profileDir(testInfo.testId);
    const first = await openPersistentBrowser(profile, { fresh: true });
    await loginAs(first.page, { keepLogin: true });
    await first.context.close();

    // Act：在同一个用户数据目录上重新打开浏览器，访问业务页面
    const second = await openPersistentBrowser(profile, { fresh: false });
    try {
      await second.page.goto(url("/"));

      // Assert：仍是登录状态，直接进入业务页面
      await expectLoggedInHome(second.page);
    } finally {
      await second.context.close();
    }
  });

  test("test_keepsOtherContextLoggedIn_when_loggingOutInOneContext", async ({ page, browser }) => {
    // Arrange：同一账号在两个浏览器上下文里都已登录
    await loginAs(page);
    const otherContext: BrowserContext = await browser.newContext();
    const otherPage = await otherContext.newPage();
    await loginAs(otherPage);

    // Act：在第一个上下文登出，然后在第二个上下文操作
    await logout(page);
    await otherPage.reload();

    // Assert：一处登出，另一处仍是登录状态
    await expectLoggedInHome(otherPage);
    await otherContext.close();
  });

  test("test_returnsToDeepLinkAfterLogin_when_openedUnauthenticated", async ({ page }) => {
    // Arrange：未登录直接打开带参数的业务页面地址
    const deepLink = "/?tab=dashboard";
    await page.goto(deepLink);
    await expectLoginPage(page);

    // Act
    await submitLogin(page);

    // Assert：回到刚才要访问的那个页面（地址原样），页面显示登录人
    await expect(page).toHaveURL(url(deepLink));
    await expect(page.getByText("这里是登录后才能访问的业务页面。")).toBeVisible();
    await expect(page.getByTestId("current-user-name")).toHaveText(adminAccount.name);
  });
});
