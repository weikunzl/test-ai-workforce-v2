import { expect, type Page } from "@playwright/test";
import { adminAccount, baseURL } from "./environment";

/** 登录页上能找到的元素 */
export const loginForm = {
  email: (page: Page) => page.getByLabel("邮箱"),
  password: (page: Page) => page.getByLabel("密码", { exact: true }),
  keepLogin: (page: Page) => page.getByLabel("保持登录"),
  submit: (page: Page) => page.getByRole("button", { name: "登录" }),
};

/** 首页上当前登录人的姓名 */
export function currentUserName(page: Page) {
  return page.getByTestId("current-user-name");
}

/** 已登录的首页：路径是 `/`（查询串不管），头部显示账号的姓名 */
export async function expectLoggedInHome(page: Page) {
  await expect(page).toHaveURL((url) => url.pathname === "/");
  await expect(currentUserName(page)).toHaveText(adminAccount.name);
}

/** 已被带回登录页：路径是 `/login`，登录表单可见，页面上没有登录人的姓名 */
export async function expectLoginPage(page: Page) {
  await expect(page).toHaveURL((url) => url.pathname === "/login");
  await expect(loginForm.submit(page)).toBeVisible();
  await expect(currentUserName(page)).toHaveCount(0);
}

/** 站内路径对应的完整地址（launchPersistentContext 起的浏览器不继承 config 里的 baseURL） */
export function url(pathname: string): string {
  return new URL(pathname, baseURL).href;
}

/** 在已经打开的登录页上填入端到端账号并提交，等到首页显示姓名；不改变登录页上已有的跳转信息 */
export async function submitLogin(page: Page, options: { keepLogin?: boolean } = {}) {
  await loginForm.email(page).fill(adminAccount.email);
  await loginForm.password(page).fill(adminAccount.password);
  if (options.keepLogin) await loginForm.keepLogin(page).check();
  await loginForm.submit(page).click();
  await expectLoggedInHome(page);
}

/** 打开登录页，用端到端账号登录，等到首页显示姓名 */
export async function loginAs(page: Page, options: { keepLogin?: boolean } = {}) {
  await page.goto("/login");
  await submitLogin(page, options);
}

/** 点击首页的「登出」，等到回到登录页 */
export async function logout(page: Page) {
  await page.getByRole("button", { name: "登出" }).click();
  await expectLoginPage(page);
}
