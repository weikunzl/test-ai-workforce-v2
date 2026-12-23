import { spawnSync } from "node:child_process";
import { copyFileSync, mkdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { renderReport } from "./test-report.mjs";

const output = "test-results/report";
const json = `${output}/vitest.json`;
const [sha, build] = process.argv.slice(2);

// A reused workspace must never publish a previous build's result.
rmSync(output, { recursive: true, force: true });
if (!/^[a-f0-9]{40}$/.test(sha ?? "") || !/^[0-9]+(?:\.[0-9]+)?$/.test(build ?? "")) {
  throw new Error("Expected npm run test:ci -- <commit SHA> <build number>");
}
mkdirSync(output, { recursive: true });
const cli = new URL("vitest.mjs", import.meta.resolve("vitest/package.json"));
const run = spawnSync(process.execPath, [
  fileURLToPath(cli), "run", "--reporter=json", `--outputFile=${json}`,
], { stdio: "inherit" });
if (run.error) throw run.error;

const data = JSON.parse(readFileSync(json, "utf8"));
const passed = run.status === 0 && data.success && data.numTotalTests > 0 && data.numFailedTests === 0;
copyFileSync(new URL("report.css", import.meta.url), `${output}/report.css`);
writeFileSync(`${output}/index.html`, renderReport(data, { sha, build, passed }));
process.exitCode = passed ? 0 : run.status || 1;
