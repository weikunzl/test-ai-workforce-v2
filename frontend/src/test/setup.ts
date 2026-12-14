/// <reference types="vitest/globals" />
import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";

// 每个用例结束后卸载组件，避免 DOM 在用例之间串扰
afterEach(() => {
  cleanup();
});
