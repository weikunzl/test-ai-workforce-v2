import { expect, test, type Locator, type Page } from "@playwright/test";
import { expectLoginPage, loginAs, logout } from "./login-flow";

const TITLE = "Xem trước định dạng số tiền VND";
const INPUT_LABEL = "Số tiền (VND)";
const EMPTY_PREVIEW = "Nhập số tiền để xem trước định dạng.";
const NEGATIVE_MESSAGE = "Số tiền không được là số âm. Vui lòng nhập số nguyên không âm.";
const DECIMAL_MESSAGE =
  "Chỉ hỗ trợ số nguyên VND. Vui lòng không nhập dấu thập phân hoặc dấu phân cách.";
const ILLEGAL_MESSAGE = "Chỉ được nhập chữ số 0-9. Vui lòng xóa các ký tự không hợp lệ.";
const COPY_SUCCESS = "Đã sao chép";

const amountInput = (page: Page) => page.getByLabel(INPUT_LABEL, { exact: true });
const preview = (page: Page) => page.getByTestId("vnd-amount-preview");
const clearButton = (page: Page) => page.getByRole("button", { name: "Xóa", exact: true });
const copyButton = (page: Page) => page.getByRole("button", { name: "Sao chép", exact: true });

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

async function expectNoHorizontalScroll(page: Page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(
    true,
  );
}

test.describe("home VND amount preview", () => {
  test("test_formatsAmountAndUpdatesPreview_whenTyping", async ({ page }) => {
    await loginAs(page);

    await expect(page.getByRole("heading", { name: TITLE, level: 2 })).toBeVisible();
    await expect(amountInput(page)).toBeVisible();
    await expect(preview(page)).toHaveText(EMPTY_PREVIEW);
    await expect(clearButton(page)).toBeDisabled();
    await expect(copyButton(page)).toBeDisabled();

    await amountInput(page).fill("1234567");
    await expect(preview(page)).toHaveText("1.234.567 ₫");
    await expect(clearButton(page)).toBeEnabled();
    await expect(copyButton(page)).toBeEnabled();

    for (const [raw, formatted] of [
      ["0", "0 ₫"],
      ["999", "999 ₫"],
      ["1000", "1.000 ₫"],
      ["123456", "123.456 ₫"],
      ["12345678", "12.345.678 ₫"],
      ["000123", "123 ₫"],
      ["000", "0 ₫"],
    ]) {
      await amountInput(page).fill(raw);
      await expect(preview(page)).toHaveText(formatted);
    }
  });

  test("test_clearsAndCopiesFormattedAmount", async ({ page }) => {
    await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
    await loginAs(page);

    await amountInput(page).fill("1234567");
    await expect(preview(page)).toHaveText("1.234.567 ₫");
    const previewText = (await preview(page).textContent()) ?? "";
    expect(previewText).toBe("1.234.567\u0020\u20ab");

    await copyButton(page).click();
    await expect(page.getByTestId("vnd-amount-copy-feedback")).toHaveText(COPY_SUCCESS);
    expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(previewText);
    await expect(amountInput(page)).toHaveValue("1234567");
    await expect(preview(page)).toHaveText("1.234.567 ₫");

    await clearButton(page).click();
    await expect(amountInput(page)).toHaveValue("");
    await expect(preview(page)).toHaveText(EMPTY_PREVIEW);
    await expect(preview(page)).not.toContainText("₫");
    await expect(page.getByTestId("vnd-amount-copy-feedback")).toHaveText("");
    await expect(clearButton(page)).toBeDisabled();
    await expect(copyButton(page)).toBeDisabled();
    await expect(amountInput(page)).toBeFocused();
  });

  test("test_showsErrorsAndRemovesPreviousResult", async ({ page }) => {
    await loginAs(page);

    await amountInput(page).fill("123");
    await expect(preview(page)).toHaveText("123 ₫");

    await amountInput(page).fill("123a");
    await expect(page.getByRole("alert")).toHaveText(ILLEGAL_MESSAGE);
    await expect(preview(page)).toHaveText("—");
    await expect(preview(page)).not.toContainText("123 ₫");
    await expect(copyButton(page)).toBeDisabled();

    await amountInput(page).fill("-12");
    await expect(page.getByRole("alert")).toHaveText(NEGATIVE_MESSAGE);
    await expect(copyButton(page)).toBeDisabled();

    await amountInput(page).fill("12,5");
    await expect(page.getByRole("alert")).toHaveText(DECIMAL_MESSAGE);
    await expect(preview(page)).not.toContainText("₫");
    await expect(copyButton(page)).toBeDisabled();

    await amountInput(page).fill("1234");
    await expect(page.getByRole("alert")).toHaveCount(0);
    await expect(preview(page)).toHaveText("1.234 ₫");
    await expect(copyButton(page)).toBeEnabled();
  });

  test("test_keepsDesktopLayout_when_1280x800", async ({ page }, testInfo) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await loginAs(page);
    await amountInput(page).fill("1234567");

    await expectNoHorizontalScroll(page);
    const inputBox = await boxOf(amountInput(page));
    const clearBox = await boxOf(clearButton(page));
    const copyBox = await boxOf(copyButton(page));
    const previewBox = await boxOf(preview(page));
    const sectionBox = await boxOf(page.getByRole("region", { name: TITLE }));

    for (const box of [inputBox, clearBox, copyBox, previewBox, sectionBox]) {
      expect(box.x).toBeGreaterThanOrEqual(0);
      expect(box.x + box.width).toBeLessThanOrEqual(1280);
    }
    expect(clearBox.x + clearBox.width <= copyBox.x + 1 || copyBox.x + copyBox.width <= clearBox.x + 1).toBe(true);
    expect(inputBox.y + inputBox.height).toBeLessThanOrEqual(previewBox.y + 1);
    expect(clearBox.y + clearBox.height).toBeLessThanOrEqual(previewBox.y + 1);
    expect(inputBox.height).toBeGreaterThanOrEqual(44);
    expect(clearBox.height).toBeGreaterThanOrEqual(44);
    expect(copyBox.height).toBeGreaterThanOrEqual(44);
    await expect(preview(page)).toHaveText("1.234.567 ₫");

    const screenshotPath = testInfo.outputPath("vnd-preview-desktop-1280x800.png");
    await page.screenshot({ path: screenshotPath, fullPage: true });
    await testInfo.attach("vnd-preview-desktop-1280x800", {
      path: screenshotPath,
      contentType: "image/png",
    });
  });

  test("test_keepsMobileLayoutAnd44pxTargets_when_375x667_and_320x568", async ({ page }, testInfo) => {
    await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
    for (const viewport of [
      { width: 375, height: 667 },
      { width: 320, height: 568 },
    ]) {
      await page.setViewportSize(viewport);
      if (viewport.width === 375) await loginAs(page);

      await amountInput(page).fill("123456789012345678901234567890");
      await expect(preview(page)).toHaveText(
        "123.456.789.012.345.678.901.234.567.890 ₫",
      );
      await expectNoHorizontalScroll(page);

      const inputBox = await boxOf(amountInput(page));
      const clearBox = await boxOf(clearButton(page));
      const copyBox = await boxOf(copyButton(page));
      const previewBox = await boxOf(preview(page));

      for (const box of [inputBox, clearBox, copyBox]) {
        expect(box.height).toBeGreaterThanOrEqual(44);
        expect(box.width).toBeGreaterThanOrEqual(44);
        expect(box.x).toBeGreaterThanOrEqual(0);
        expect(box.x + box.width).toBeLessThanOrEqual(viewport.width);
      }
      expect(previewBox.x + previewBox.width).toBeLessThanOrEqual(viewport.width);
      expect(previewBox.height).toBeGreaterThan(44);

      await copyButton(page).click();
      await expect(page.getByTestId("vnd-amount-copy-feedback")).toHaveText(COPY_SUCCESS);
      await clearButton(page).click();
      await expect(amountInput(page)).toHaveValue("");
      await expect(preview(page)).toHaveText(EMPTY_PREVIEW);

      const suffix = `${viewport.width}x${viewport.height}`;
      const screenshotPath = testInfo.outputPath(`vnd-preview-mobile-${suffix}.png`);
      await page.screenshot({ path: screenshotPath, fullPage: true });
      await testInfo.attach(`vnd-preview-mobile-${suffix}`, {
        path: screenshotPath,
        contentType: "image/png",
      });
    }
  });

  test("test_followsKeyboardOrderAndReturnsFocus_whenClearing", async ({ page }) => {
    await loginAs(page);

    const input = amountInput(page);
    await input.focus();
    await page.keyboard.type("1234567");
    await expect(preview(page)).toHaveText("1.234.567 ₫");

    await page.keyboard.press("Tab");
    await expect(clearButton(page)).toBeFocused();
    await page.keyboard.press("Tab");
    await expect(copyButton(page)).toBeFocused();
    await page.keyboard.press("Shift+Tab");
    await expect(clearButton(page)).toBeFocused();
    await page.keyboard.press("Enter");

    await expect(amountInput(page)).toHaveValue("");
    await expect(amountInput(page)).toBeFocused();
    await expect(preview(page)).toHaveText(EMPTY_PREVIEW);

    await amountInput(page).fill("12a");
    await expect(amountInput(page)).toHaveAttribute("aria-invalid", "true");
    await expect(amountInput(page)).toHaveAttribute(
      "aria-describedby",
      "vnd-amount-error vnd-amount-help",
    );
    await expect(page.getByRole("alert")).toHaveAttribute("id", "vnd-amount-error");
  });

  test("test_resetsAfterLogoutAndRelogin", async ({ page }) => {
    await loginAs(page);

    await amountInput(page).fill("1234567");
    await expect(preview(page)).toHaveText("1.234.567 ₫");

    await logout(page);
    await expect(page.getByRole("heading", { name: TITLE })).toHaveCount(0);

    await loginAs(page);
    await expect(amountInput(page)).toHaveValue("");
    await expect(preview(page)).toHaveText(EMPTY_PREVIEW);
    await expect(copyButton(page)).toBeDisabled();

    await amountInput(page).fill("999");
    await page.reload();
    await expect(amountInput(page)).toHaveValue("");
    await expect(preview(page)).toHaveText(EMPTY_PREVIEW);
  });

  test("test_makesNoExtraRequestsOrStorage_whenPreviewing", async ({ page }) => {
    await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
    await loginAs(page);

    const requests: string[] = [];
    page.on("request", (request) => requests.push(`${request.method()} ${request.url()}`));
    const before = await page.evaluate(() => ({
      cookie: document.cookie,
      localStorage: JSON.stringify(window.localStorage),
      sessionStorage: JSON.stringify(window.sessionStorage),
    }));

    await amountInput(page).fill("1234567");
    await copyButton(page).click();
    await expect(page.getByTestId("vnd-amount-copy-feedback")).toHaveText(COPY_SUCCESS);
    await amountInput(page).fill("123a");
    await amountInput(page).fill("1234");
    await clearButton(page).click();
    await amountInput(page).fill("999");
    await expect(preview(page)).toHaveText("999 ₫");

    expect(requests).toEqual([]);
    const after = await page.evaluate(() => ({
      cookie: document.cookie,
      localStorage: JSON.stringify(window.localStorage),
      sessionStorage: JSON.stringify(window.sessionStorage),
    }));
    expect(after).toEqual(before);

    await page.reload();
    await expect(amountInput(page)).toHaveValue("");
    await expect(preview(page)).toHaveText(EMPTY_PREVIEW);
  });
});
