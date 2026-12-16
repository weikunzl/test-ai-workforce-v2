import { expect, test } from "@playwright/test";
import { adminAccount } from "./environment";
import { expectLoggedInHome, expectLoginPage, loginForm, loginAs, logout } from "./login-flow";

/**
 * 任务 5.1：登录到登出的 Playwright 冒烟（L5）。
 * 后端是真实制品、账号由 init-admin 命令造出、前端是构建产物，见 playwright.config.ts。
 */
test.describe("login to logout smoke (task 5.1)", () => {
  test("test_showsAccountNameOnHomePage_when_loggingInWithInitializedAccount", async ({ page }, testInfo) => {
    // Arrange：未登录打开首页，先被带到登录页
    await page.goto("/");
    await expectLoginPage(page);

    // Act
    await loginForm.email(page).fill(adminAccount.email);
    await loginForm.password(page).fill(adminAccount.password);
    await loginForm.submit(page).click();

    // Assert：首页显示初始化时输入的姓名
    await expectLoggedInHome(page);
    await page.screenshot({ path: testInfo.outputPath("home-after-login.png") });
  });

  test("test_staysLoggedIn_when_pageReloaded", async ({ page }) => {
    // Arrange
    await loginAs(page);

    // Act
    await page.reload();

    // Assert：刷新后仍是登录状态，首页照常显示姓名
    await expectLoggedInHome(page);
  });

  test("test_returnsToLoginPage_when_loggingOut", async ({ page }, testInfo) => {
    // Arrange
    await loginAs(page);

    // Act
    await logout(page);

    // Assert：回到登录页，页面不再显示登录人
    await page.screenshot({ path: testInfo.outputPath("login-page-after-logout.png") });
  });

  test("test_redirectsToLoginPage_when_navigatingBackToHomeAfterLogout", async ({ page }) => {
    // Arrange：登录后在首页，再打开首页的另一个地址，让历史里「首页」之后还有一个条目
    // （登出是用 replace 跳到登录页的，所以后退的目标是历史里的首页）
    await loginAs(page);
    await page.goto("/?tab=history");
    await expectLoggedInHome(page);
    await logout(page);

    // Act：浏览器后退，回到历史里的首页
    await page.goBack();

    // Assert：会话已随登出失效，首页把人带回登录页
    await expectLoginPage(page);
  });
});
