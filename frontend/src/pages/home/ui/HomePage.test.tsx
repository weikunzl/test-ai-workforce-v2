import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import { HomePage } from "./HomePage";

describe("HomePage", () => {
  // 4.1 的冒烟用例：只用来确认组件测试基线（Vitest + RTL + jsdom）能跑通
  it("test_rendersHeading_when_homePageOpened", () => {
    render(<HomePage />);

    expect(
      screen.getByRole("heading", { level: 1 }),
    ).toHaveTextContent("前端脚手架已就绪");
  });
});
