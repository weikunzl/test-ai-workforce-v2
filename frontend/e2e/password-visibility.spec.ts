import { devices, expect, test, type Locator, type Page } from "@playwright/test";
import { adminAccount } from "./environment";
import { expectLoggedInHome, expectLoginPage, loginForm, logout } from "./login-flow";

const SYNTHETIC_PASSWORD = "Synthetic-Only-01";
const WRONG_SYNTHETIC_PASSWORD = "Synthetic-Wrong-01";
const UNVERIFIED_MANUAL_NOTE =
  "未自动化验证：真实 iOS/Android 软键盘与自动填充、桌面 Edge 原生眼睛图标外观、真实 NVDA/VoiceOver 播报；已用 Chromium 移动模拟与 375×812/320×568 视口佐证布局与触控。";

const passwordInput = (page: Page) => page.getByLabel("密码", { exact: true });
const toggleButton = (page: Page) => page.getByRole("button", { name: /^(显示密码|隐藏密码)$/ });
const showButton = (page: Page) => page.getByRole("button", { name: "显示密码", exact: true });
const hideButton = (page: Page) => page.getByRole("button", { name: "隐藏密码", exact: true });

interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

async function boxOf(locator: Locator): Promise<Box> {
  const box = await locator.boundingBox();
  expect(box, "element must have a bounding box").not.toBeNull();
  return box!;
}

async function expectLayout(page: Page, viewport: { width: number; height: number }) {
  const input = passwordInput(page);
  const toggle = toggleButton(page);
  const inputBox = await boxOf(input);
  const buttonBox = await boxOf(toggle);

  expect(buttonBox.width).toBeGreaterThanOrEqual(44);
  expect(buttonBox.height).toBeGreaterThanOrEqual(44);
  expect(Math.abs(buttonBox.y + buttonBox.height / 2 - (inputBox.y + inputBox.height / 2))).toBeLessThanOrEqual(2);
  expect(buttonBox.x).toBeGreaterThanOrEqual(inputBox.x + inputBox.width - 60);
  expect(buttonBox.x + buttonBox.width).toBeLessThanOrEqual(inputBox.x + inputBox.width + 1);

  const paddingRight = await input.evaluate((el) => Number.parseFloat(getComputedStyle(el).paddingRight));
  expect(paddingRight).toBeGreaterThanOrEqual(48);
  expect(inputBox.x + inputBox.width - paddingRight).toBeLessThanOrEqual(buttonBox.x + 1);

  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  return { inputBox, buttonBox };
}

interface StyleSnapshot {
  backgroundColor: string;
  color: string;
  cursor: string;
  touchAction: string;
  outlineStyle: string;
  outlineWidth: string;
  outlineColor: string;
  outlineOffset: string;
}

async function styleOf(locator: Locator): Promise<StyleSnapshot> {
  return locator.evaluate((el) => {
    const style = getComputedStyle(el);
    return {
      backgroundColor: style.backgroundColor,
      color: style.color,
      cursor: style.cursor,
      touchAction: style.touchAction,
      outlineStyle: style.outlineStyle,
      outlineWidth: style.outlineWidth,
      outlineColor: style.outlineColor,
      outlineOffset: style.outlineOffset,
    };
  });
}

test.describe("login password visibility (task 4.1)", () => {
  test.beforeEach(async ({}, testInfo) => {
    testInfo.annotations.push({ type: "未验证项", description: UNVERIFIED_MANUAL_NOTE });
  });

  test("test_preservesDefaultHiddenAndTogglesWithoutSubmit_when_desktop", async ({ page }, testInfo) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    const loginRequests: string[] = [];
    page.on("request", (request) => {
      if (request.method() === "POST" && request.url().includes("/api/auth/login")) {
        loginRequests.push(request.url());
      }
    });
    await page.goto("/login");

    const input = passwordInput(page);
    await expect(input).toHaveAttribute("type", "password");
    await expect(input).toHaveAttribute("id", "login-password");
    await expect(input).toHaveAttribute("name", "password");
    await expect(input).toHaveAttribute("autocomplete", "current-password");
    await expect(input).toHaveAttribute("autocapitalize", "none");
    await expect(input).toHaveAttribute("autocorrect", "off");
    await expect(input).toHaveAttribute("spellcheck", "false");
    await expect(showButton(page)).toBeVisible();
    await expect(showButton(page)).toHaveAttribute("type", "button");
    await expect(showButton(page)).toHaveAttribute("aria-controls", "login-password");
    await expect(showButton(page)).toHaveAttribute("title", "显示密码");
    await expect(showButton(page)).not.toHaveAttribute("aria-pressed", /.*/);
    await expect(showButton(page).locator("svg")).toHaveAttribute("aria-hidden", "true");
    await expect(showButton(page).locator("svg")).toHaveAttribute("focusable", "false");
    await expect(page.locator("[aria-live]")).toHaveCount(0);

    const before = await expectLayout(page, { width: 1280, height: 800 });

    await input.fill(SYNTHETIC_PASSWORD);
    await input.focus();
    await page.keyboard.press("Tab");
    await expect(showButton(page)).toBeFocused();
    const outline = await showButton(page).evaluate((el) => {
      const style = getComputedStyle(el);
      return {
        style: style.outlineStyle,
        width: style.outlineWidth,
        color: style.outlineColor,
        offset: style.outlineOffset,
      };
    });
    expect(outline).toEqual({ style: "solid", width: "2px", color: "oklch(0.546 0.245 262.881)", offset: "2px" });

    await page.keyboard.press("Space");
    await expect(input).toHaveAttribute("type", "text");
    await expect(input).toHaveValue(SYNTHETIC_PASSWORD);
    await expect(hideButton(page)).toBeFocused();
    await expect(page.getByRole("alert")).toHaveCount(0);
    expect(loginRequests).toHaveLength(0);

    await page.keyboard.press("Enter");
    await expect(input).toHaveAttribute("type", "password");
    await expect(input).toHaveValue(SYNTHETIC_PASSWORD);
    await expect(showButton(page)).toBeFocused();
    await expect(page.getByRole("alert")).toHaveCount(0);
    expect(loginRequests).toHaveLength(0);

    await showButton(page).click();
    await expect(input).toHaveAttribute("type", "text");
    await expect(hideButton(page)).toBeVisible();
    const after = await expectLayout(page, { width: 1280, height: 800 });
    expect(after.inputBox.width).toBeCloseTo(before.inputBox.width, 0);
    expect(after.inputBox.height).toBeCloseTo(before.inputBox.height, 0);
    expect(after.buttonBox.width).toBeCloseTo(before.buttonBox.width, 0);
    expect(after.buttonBox.height).toBeCloseTo(before.buttonBox.height, 0);
    await expect(page.getByRole("alert")).toHaveCount(0);
    expect(loginRequests).toHaveLength(0);

    const pageState = await page.evaluate(() => ({
      localStorageKeys: Object.keys(localStorage),
      sessionStorageKeys: Object.keys(sessionStorage),
      href: window.location.href,
      cookie: document.cookie,
    }));
    expect(pageState.localStorageKeys).toEqual([]);
    expect(pageState.sessionStorageKeys).toEqual([]);
    expect(pageState.href).not.toContain(SYNTHETIC_PASSWORD);
    expect(pageState.cookie).not.toContain(SYNTHETIC_PASSWORD);

    const screenshotPath = testInfo.outputPath("visible-synthetic-desktop-1280x800.png");
    await page.screenshot({ path: screenshotPath });
    await testInfo.attach("visible-synthetic-desktop-1280x800", {
      path: screenshotPath,
      contentType: "image/png",
    });
  });

  test("test_appliesHoverActiveFocusAndDisabledStyles_when_toggling", async ({ page }, testInfo) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/login");
    const toggle = showButton(page);

    expect(await styleOf(toggle)).toMatchObject({
      color: "oklch(0.446 0.043 257.281)",
      cursor: "pointer",
      touchAction: "manipulation",
    });
    expect((await styleOf(toggle)).backgroundColor).toMatch(/rgba\(0, 0, 0, 0\)|oklch\(0 0 0 \/ 0\)/);

    await toggle.hover();
    expect(await styleOf(toggle)).toMatchObject({
      backgroundColor: "oklch(0.968 0.007 247.896)",
      color: "oklch(0.208 0.042 265.755)",
    });
    const hoverShot = testInfo.outputPath("style-hover.png");
    await page.screenshot({ path: hoverShot });
    await testInfo.attach("style-hover", { path: hoverShot, contentType: "image/png" });

    const box = await boxOf(toggle);
    await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
    await page.mouse.down();
    expect(await styleOf(toggle)).toMatchObject({
      backgroundColor: "oklch(0.929 0.013 255.508)",
      color: "oklch(0.208 0.042 265.755)",
    });
    const activeShot = testInfo.outputPath("style-active.png");
    await page.screenshot({ path: activeShot });
    await testInfo.attach("style-active", { path: activeShot, contentType: "image/png" });
    await page.mouse.move(1, 1);
    await page.mouse.up();

    await passwordInput(page).focus();
    await page.keyboard.press("Tab");
    await expect(toggle).toBeFocused();
    expect(await styleOf(toggle)).toMatchObject({
      outlineStyle: "solid",
      outlineWidth: "2px",
      outlineColor: "oklch(0.546 0.245 262.881)",
      outlineOffset: "2px",
    });
    const focusShot = testInfo.outputPath("style-focus-visible.png");
    await page.screenshot({ path: focusShot });
    await testInfo.attach("style-focus-visible", { path: focusShot, contentType: "image/png" });

    let release!: () => void;
    const gate = new Promise<void>((resolve) => {
      release = resolve;
    });
    await page.route("**/api/auth/login", async (route) => {
      await gate;
      await route.continue();
    });
    await loginForm.email(page).fill(adminAccount.email);
    await passwordInput(page).fill(adminAccount.password);
    await showButton(page).click();
    await loginForm.submit(page).click();
    const disabled = showButton(page);
    await expect(disabled).toBeDisabled();
    expect(await styleOf(disabled)).toMatchObject({
      backgroundColor: "rgba(0, 0, 0, 0)",
      color: "oklch(0.554 0.046 257.417)",
      cursor: "not-allowed",
    });
    await disabled.hover({ force: true });
    expect((await styleOf(disabled)).backgroundColor).toBe("rgba(0, 0, 0, 0)");
    const disabledShot = testInfo.outputPath("style-disabled.png");
    await page.screenshot({ path: disabledShot });
    await testInfo.attach("style-disabled", { path: disabledShot, contentType: "image/png" });
    release();
    await expectLoggedInHome(page);
  });

  for (const viewport of [
    { width: 375, height: 812 },
    { width: 320, height: 568 },
  ]) {
    test(`test_keeps44pxToggleAndNoOverflow_when_viewport_${viewport.width}x${viewport.height}`, async ({ page }, testInfo) => {
      await page.setViewportSize(viewport);
      await page.goto("/login");
      await loginForm.submit(page).click();
      await expect(page.getByRole("alert")).toHaveText("请填写邮箱和密码");

      await passwordInput(page).fill(SYNTHETIC_PASSWORD);
      await expectLayout(page, viewport);
      await showButton(page).click();
      await expect(passwordInput(page)).toHaveAttribute("type", "text");
      await expect(passwordInput(page)).toHaveValue(SYNTHETIC_PASSWORD);
      await expectLayout(page, viewport);

      await passwordInput(page).focus();
      await page.keyboard.press("Tab");
      await expect(hideButton(page)).toBeFocused();
      const focusedBox = await boxOf(hideButton(page));
      expect(focusedBox.x + focusedBox.width + 2).toBeLessThanOrEqual(viewport.width);
      const alertBox = await boxOf(page.getByRole("alert"));
      expect(alertBox.x + alertBox.width).toBeLessThanOrEqual(viewport.width);

      await passwordInput(page).fill(`${SYNTHETIC_PASSWORD}-long-${SYNTHETIC_PASSWORD}`);
      await hideButton(page).click();
      await expect(passwordInput(page)).toHaveAttribute("type", "password");
      await passwordInput(page).fill(SYNTHETIC_PASSWORD);
      await showButton(page).click();
      await expectLayout(page, viewport);

      const screenshotPath = testInfo.outputPath(`visible-synthetic-${viewport.width}x${viewport.height}.png`);
      await page.screenshot({ path: screenshotPath });
      await testInfo.attach(`visible-synthetic-${viewport.width}x${viewport.height}`, {
        path: screenshotPath,
        contentType: "image/png",
      });
    });
  }

  test("test_restoresHiddenAndSendsSingleRequest_when_submittingVisiblePassword", async ({ page }) => {
    await page.goto("/login");
    const bodies: unknown[] = [];
    let releaseGate!: () => void;
    const gate = new Promise<void>((resolve) => {
      releaseGate = resolve;
    });
    await page.route("**/api/auth/login", async (route) => {
      bodies.push(route.request().postDataJSON());
      await gate;
      await route.continue();
    });

    await loginForm.email(page).fill(adminAccount.email);
    await passwordInput(page).fill(adminAccount.password);
    await loginForm.keepLogin(page).check();
    await showButton(page).click();
    await expect(passwordInput(page)).toHaveAttribute("type", "text");

    await loginForm.submit(page).click();
    await expect(passwordInput(page)).toHaveAttribute("type", "password");
    await expect(showButton(page)).toBeDisabled();
    await expect.poll(() => bodies.length).toBe(1);
    releaseGate();

    await expectLoggedInHome(page);
    expect(bodies).toHaveLength(1);
    expect(bodies[0]).toEqual({
      email: adminAccount.email,
      password: adminAccount.password,
      keepLogin: true,
    });
  });

  test("test_restoresHiddenAndSendsSingleRequest_when_enterPressedInVisiblePassword", async ({ page }) => {
    await page.goto("/login");
    const bodies: unknown[] = [];
    let releaseGate!: () => void;
    const gate = new Promise<void>((resolve) => {
      releaseGate = resolve;
    });
    await page.route("**/api/auth/login", async (route) => {
      bodies.push(route.request().postDataJSON());
      await gate;
      await route.continue();
    });

    await loginForm.email(page).fill(adminAccount.email);
    await passwordInput(page).fill(adminAccount.password);
    await showButton(page).click();
    await expect(passwordInput(page)).toHaveAttribute("type", "text");
    await passwordInput(page).press("Enter");
    await expect(passwordInput(page)).toHaveAttribute("type", "password");
    await expect(showButton(page)).toBeDisabled();
    await expect.poll(() => bodies.length).toBe(1);
    releaseGate();

    await expectLoggedInHome(page);
    expect(bodies).toHaveLength(1);
    expect(bodies[0]).toEqual({
      email: adminAccount.email,
      password: adminAccount.password,
      keepLogin: false,
    });
  });

  test("test_showsExistingErrorClearsPasswordAndStaysHidden_when_loginRejected", async ({ page }) => {
    await page.goto("/login");
    await loginForm.email(page).fill(adminAccount.email);
    await passwordInput(page).fill(WRONG_SYNTHETIC_PASSWORD);
    await loginForm.keepLogin(page).check();
    await showButton(page).click();
    await expect(passwordInput(page)).toHaveAttribute("type", "text");

    await loginForm.submit(page).click();

    await expect(page.getByRole("alert")).toHaveText("邮箱或密码错误");
    await expect(passwordInput(page)).toHaveValue("");
    await expect(passwordInput(page)).toHaveAttribute("type", "password");
    await expect(showButton(page)).toBeEnabled();
    await expect(loginForm.email(page)).toHaveValue(adminAccount.email);
    await expect(loginForm.keepLogin(page)).toBeChecked();
  });

  test("test_defaultsToHidden_when_reenteringByReloadLogoutOrSessionExpiry", async ({ page }) => {
    await page.goto("/login");
    await passwordInput(page).fill(SYNTHETIC_PASSWORD);
    await showButton(page).click();
    await expect(passwordInput(page)).toHaveAttribute("type", "text");
    await page.reload();
    await expect(passwordInput(page)).toHaveAttribute("type", "password");
    await expect(passwordInput(page)).toHaveValue("");
    await expect(showButton(page)).toBeVisible();

    await loginForm.email(page).fill(adminAccount.email);
    await passwordInput(page).fill(adminAccount.password);
    await showButton(page).click();
    await loginForm.submit(page).click();
    await expectLoggedInHome(page);
    await logout(page);
    await expect(passwordInput(page)).toHaveAttribute("type", "password");
    await expect(passwordInput(page)).toHaveValue("");
    await expect(showButton(page)).toBeVisible();

    await loginForm.email(page).fill(adminAccount.email);
    await passwordInput(page).fill(adminAccount.password);
    await showButton(page).click();
    await loginForm.submit(page).click();
    await expectLoggedInHome(page);
    await page.route("**/api/auth/logout", (route) =>
      route.fulfill({
        status: 401,
        contentType: "application/json",
        body: JSON.stringify({ error_code: "unauthenticated", message: "请先登录" }),
      }),
    );
    await page.getByRole("button", { name: "登出" }).click();
    await expectLoginPage(page);
    await expect(page.getByRole("alert")).toHaveText("登录已失效，请重新登录");
    await expect(passwordInput(page)).toHaveAttribute("type", "password");
    await expect(passwordInput(page)).toHaveValue("");
    await expect(showButton(page)).toBeVisible();
  });
});

test.describe("login password visibility on mobile emulation", () => {
  const pixel7 = devices["Pixel 7"];
  test.use({
    userAgent: pixel7.userAgent,
    screen: { width: 375, height: 812 },
    deviceScaleFactor: pixel7.deviceScaleFactor,
    isMobile: pixel7.isMobile,
    hasTouch: pixel7.hasTouch,
    viewport: { width: 375, height: 812 },
  });

  test.beforeEach(async ({}, testInfo) => {
    testInfo.annotations.push({ type: "未验证项", description: UNVERIFIED_MANUAL_NOTE });
  });

  test("test_togglesByTouchAndKeepsLayout_when_mobileEmulation", async ({ page }, testInfo) => {
    const loginRequests: string[] = [];
    page.on("request", (request) => {
      if (request.method() === "POST" && request.url().includes("/api/auth/login")) {
        loginRequests.push(request.url());
      }
    });
    await page.goto("/login");
    const emulation = await page.evaluate(() => ({
      touchPoints: navigator.maxTouchPoints,
      coarsePointer: window.matchMedia("(pointer: coarse)").matches,
      viewportWidth: window.innerWidth,
      userAgent: navigator.userAgent,
    }));
    expect(emulation.touchPoints).toBeGreaterThan(0);
    expect(emulation.coarsePointer).toBe(true);
    expect(emulation.viewportWidth).toBe(375);
    expect(emulation.userAgent).toContain("Mobile");

    const input = passwordInput(page);
    await expect(input).toHaveAttribute("type", "password");
    await expect(input).toHaveAttribute("autocapitalize", "none");
    await expect(input).toHaveAttribute("autocorrect", "off");
    await expect(input).toHaveAttribute("spellcheck", "false");
    await expectLayout(page, { width: 375, height: 812 });

    await input.fill(SYNTHETIC_PASSWORD);
    await showButton(page).tap();
    await expect(input).toHaveAttribute("type", "text");
    await expect(input).toHaveValue(SYNTHETIC_PASSWORD);
    await expect(hideButton(page)).toBeVisible();
    await expectLayout(page, { width: 375, height: 812 });
    await hideButton(page).tap();
    await expect(input).toHaveAttribute("type", "password");
    await expect(input).toHaveValue(SYNTHETIC_PASSWORD);
    expect(loginRequests).toHaveLength(0);

    await showButton(page).tap();
    const screenshotPath = testInfo.outputPath("visible-synthetic-mobile-emulation-375x812.png");
    await page.screenshot({ path: screenshotPath });
    await testInfo.attach("visible-synthetic-mobile-emulation-375x812", {
      path: screenshotPath,
      contentType: "image/png",
    });
  });
});
