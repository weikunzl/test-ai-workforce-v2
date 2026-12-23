import { relative } from "node:path";
import { stripVTControlCharacters } from "node:util";

const states = new Map([
  ["passed", "通过"], ["failed", "失败"], ["skipped", "跳过"],
  ["pending", "未完成"], ["todo", "待实现"],
]);

function text(value) {
  return stripVTControlCharacters(String(value))
    .replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;");
}

function failure(message) {
  if (!message) return "";
  const [reason] = message.split(/\n\s*at /, 1);
  return `<pre>${text(reason)}</pre>`;
}

function renderCase(item) {
  const status = states.get(item.status) ?? "未知";
  const duration = Number.isFinite(item.duration) ? `${item.duration.toFixed(1)} ms` : "—";
  const error = item.failureMessages?.join("\n") || (item.status === "failed" ? "未返回错误详情，请核查本次执行。" : "");
  return `<li><span class="${item.status === "failed" ? "bad" : ""}">${status}</span>
    <div>${text(item.fullName || item.title)}${failure(error)}</div><time>${duration}</time></li>`;
}

function renderFile(file) {
  const cases = file.assertionResults;
  const passed = cases.filter(item => item.status === "passed").length;
  const failed = file.status === "failed" || cases.some(item => item.status === "failed");
  const name = relative(process.cwd(), file.name);
  return `<details${failed ? " open" : ""}>
    <summary><span class="${failed ? "bad" : ""}">${failed ? "失败 · " : ""}${text(name)}</span>
      <small>通过 ${passed} / ${cases.length}</small></summary>
    ${failure(file.message)}
    <ul>${cases.map(renderCase).join("")}</ul>
  </details>`;
}

export function renderReport(data, { sha, build, passed }) {
  const counts = [
    ["总计", data.numTotalTests], ["通过", data.numPassedTests],
    ["失败", data.numFailedTests], ["跳过或未完成", data.numPendingTests],
    ["待实现", data.numTodoTests],
  ];
  const allPassed = passed && data.numTotalTests === data.numPassedTests;
  const result = !passed ? "未通过" : allPassed ? "全部通过" : "存在未执行用例";
  const files = data.testResults.toSorted((a, b) => Number(b.status === "failed") - Number(a.status === "failed"));
  return `<!doctype html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>前端自测 · #${text(build)} · ${result}</title>
  <link rel="stylesheet" href="report.css">
</head>
<body><main>
  <header>研发交付　/　构建 #${text(build)}</header>
  <h1>前端自测报告 <span class="${!passed ? "bad" : allPassed ? "ok" : "partial"}">${result}</span></h1>
  <p>提交 <code>${text(sha)}</code></p>
  <dl>${counts.map(([name, n]) => `<div><dt>${name}</dt><dd>${text(n)}</dd></div>`).join("")}</dl>
  <p>本报告覆盖组件和应用路由测试。接口使用模拟响应，真实环境验证以部署回执和独立实测为准。</p>
  <h2>用例明细 · ${files.length} 个文件</h2>
  ${files.map(renderFile).join("")}
  <footer><a href="vitest.json">查看原始测试数据</a></footer>
</main></body></html>\n`;
}
