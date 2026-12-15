#!/usr/bin/env python3
"""OpenSpec 目录结构、文档格式与 AI4SE 限额确定性校验器（零第三方依赖）。"""

from __future__ import annotations

import argparse
import re
import sys
from collections import defaultdict
from pathlib import Path

MAX_CHANGES_PER_FEATURE = 10
MAX_TASKS_PER_CHANGE = 30
MAX_REQUIREMENT_DESC_CHARS = 500
MIN_NEW_CAPABILITY_PURPOSE_CHARS = 50

KEBAB_CASE_RE = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")
CAPABILITY_ITEM_RE = re.compile(r"^\s*-\s*`([a-z0-9][a-z0-9/-]*)`\s*:")
DELTA_SECTION_HEADINGS = frozenset(
    {
        "ADDED Requirements",
        "MODIFIED Requirements",
        "REMOVED Requirements",
        "RENAMED Requirements",
    }
)
TASK_CHECKBOX_RE = re.compile(r"^\s*-\s*\[([ xX])\]\s+(\d+\.\d+)\s+(.+)$", re.MULTILINE)
TASK_GROUP_RE = re.compile(r"^##\s+\d+\.\s+.+$", re.MULTILINE)
ALLOWED_CHANGE_TYPES = frozenset({"FEATURE", "BUG", "TECH"})
ALLOWED_DELIVERY_MODES = frozenset({"NORMAL", "HOTFIX"})


def parse_simple_yaml(text: str) -> dict[str, object]:
    """解析 .openspec.yaml 的扁平键值与字符串列表（避免依赖 PyYAML）。"""
    result: dict[str, object] = {}
    current_list_key: str | None = None
    for raw_line in text.splitlines():
        line = raw_line.split("#", 1)[0].rstrip()
        if not line.strip():
            continue
        if line.startswith("  -") or line.startswith("- "):
            if current_list_key is not None:
                item = line.lstrip()[1:].strip().strip("\"'")
                if item:
                    cast_list = result.setdefault(current_list_key, [])
                    assert isinstance(cast_list, list)
                    cast_list.append(item)
            continue
        current_list_key = None
        if ":" not in line:
            continue
        key, raw_val = line.split(":", 1)
        key = key.strip()
        val = raw_val.strip()
        if not val:
            result[key] = []
            current_list_key = key
        elif val.startswith("[") and val.endswith("]"):
            inner = val[1:-1].strip()
            result[key] = (
                [part.strip().strip("\"'") for part in inner.split(",") if part.strip()]
                if inner
                else []
            )
        elif val.lower() in ("true", "false"):
            result[key] = val.lower() == "true"
        else:
            result[key] = val.strip("\"'")
    return result


def extract_h2_sections(markdown: str) -> dict[str, str]:
    """按二级标题 `## ` 切分 Markdown 正文。"""
    sections: dict[str, str] = {}
    current: str | None = None
    buf: list[str] = []
    for line in markdown.splitlines():
        if line.startswith("## "):
            if current is not None:
                sections[current] = "\n".join(buf).strip()
            current = line[3:].strip()
            buf = []
        elif current is not None:
            buf.append(line)
    if current is not None:
        sections[current] = "\n".join(buf).strip()
    return sections


def validate_proposal(change_dir: Path, skip_specs: bool, errors: list[str]) -> list[str]:
    """校验 proposal.md 必填章节并返回声明的 capability 路径列表。"""
    proposal_path = change_dir / "proposal.md"
    if not proposal_path.is_file():
        errors.append(f"{change_dir.name}: 缺少 proposal.md")
        return []

    sections = extract_h2_sections(proposal_path.read_text(encoding="utf-8"))
    for heading in ("Why", "What Changes", "Capabilities", "Impact"):
        if heading not in sections or not sections[heading]:
            errors.append(f"{change_dir.name}/proposal.md: 缺少或为空的 `## {heading}` 章节")

    capabilities: list[str] = []
    cap_body = sections.get("Capabilities", "")
    for line in cap_body.splitlines():
        match = CAPABILITY_ITEM_RE.match(line)
        if match:
            capabilities.append(match.group(1))

    if not skip_specs and not capabilities:
        errors.append(
            f"{change_dir.name}/proposal.md: 未声明任何 capability（纯重构请将 .openspec.yaml 中 skip_specs 设为 true）"
        )
    return capabilities


def validate_delta_spec(
    change_dir: Path,
    cap_path: str,
    spec_file: Path,
    living_specs_root: Path,
    errors: list[str],
) -> None:
    """校验单份 specs/<capability-path>/spec.md 的 OpenSpec 语法与品位红线。"""
    text = spec_file.read_text(encoding="utf-8")
    sections = extract_h2_sections(text)
    rel = f"{change_dir.name}/specs/{cap_path}/spec.md"

    is_existing_cap = (living_specs_root / cap_path / "spec.md").is_file()
    if is_existing_cap:
        if "Purpose" in sections:
            errors.append(f"{rel}: 已有能力禁止重复编写 `## Purpose`")
    else:
        purpose = sections.get("Purpose", "")
        if len(purpose) < MIN_NEW_CAPABILITY_PURPOSE_CHARS:
            errors.append(
                f"{rel}: 新能力必须包含 `## Purpose` 且正文不少于 {MIN_NEW_CAPABILITY_PURPOSE_CHARS} 字符"
            )

    delta_found = False
    for heading, body in sections.items():
        if heading == "Purpose":
            continue
        if heading not in DELTA_SECTION_HEADINGS:
            errors.append(
                f"{rel}: 非法二级标题 `## {heading}`，仅允许 ADDED/MODIFIED/REMOVED/RENAMED Requirements"
            )
            continue
        delta_found = True
        _validate_requirements_block(rel, heading, body, errors)

    if not delta_found:
        errors.append(f"{rel}: 至少需要一个 ADDED/MODIFIED/REMOVED/RENAMED Requirements 章节")


def _validate_requirements_block(
    rel: str, section_heading: str, body: str, errors: list[str]
) -> None:
    """校验单节 Requirements 下的 Requirement 描述长度、SHALL/MUST 与 4# Scenario。"""
    req_chunks = re.split(r"(?m)^### Requirement:\s*", body)
    if len(req_chunks) <= 1:
        errors.append(f"{rel} (`## {section_heading}`): 至少需要一条 `### Requirement: <名称>`")
        return

    for chunk in req_chunks[1:]:
        lines = chunk.splitlines()
        req_name = lines[0].strip() if lines else "<未命名>"
        rest = "\n".join(lines[1:])

        if section_heading == "REMOVED Requirements":
            if "**Reason**" not in rest or "**Migration**" not in rest:
                errors.append(
                    f"{rel} (Requirement `{req_name}`): REMOVED 必须包含 `**Reason**` 与 `**Migration**`"
                )
            continue

        scenario_parts = re.split(r"(?m)^#### Scenario:\s*", rest)
        desc = scenario_parts[0].strip()
        if len(desc) > MAX_REQUIREMENT_DESC_CHARS:
            errors.append(
                f"{rel} (Requirement `{req_name}`): 描述超过 {MAX_REQUIREMENT_DESC_CHARS} 字符，请拆分为单行为 Requirement"
            )
        if not re.search(r"\b(SHALL|MUST)\b", desc):
            errors.append(
                f"{rel} (Requirement `{req_name}`): 规范描述必须使用 `SHALL` 或 `MUST`"
            )

        if len(scenario_parts) <= 1:
            errors.append(
                f"{rel} (Requirement `{req_name}`): 缺少严格 4 个 # 的 `#### Scenario:`"
            )
            continue

        for sc_chunk in scenario_parts[1:]:
            sc_lines = sc_chunk.splitlines()
            sc_name = sc_lines[0].strip() if sc_lines else "<未命名>"
            sc_body = "\n".join(sc_lines[1:])
            has_trigger = bool(re.search(r"\b(WHEN|GIVEN)\b", sc_body))
            has_outcome = bool(re.search(r"\bTHEN\b", sc_body))
            if not (has_trigger and has_outcome):
                errors.append(
                    f"{rel} (Scenario `{sc_name}`): 必须同时包含 WHEN/GIVEN 与 THEN"
                )


def validate_design(change_dir: Path, errors: list[str]) -> None:
    """design.md 按需存在；存在时校验核心章节。"""
    design_path = change_dir / "design.md"
    if not design_path.is_file():
        return
    sections = extract_h2_sections(design_path.read_text(encoding="utf-8"))
    for heading in ("Context", "Goals / Non-Goals", "Decisions", "Risks / Trade-offs"):
        if heading not in sections or not sections[heading]:
            errors.append(f"{change_dir.name}/design.md: 缺少或为空的 `## {heading}` 章节")


def validate_tasks(
    change_dir: Path, require_tasks: bool, require_tasks_done: bool, errors: list[str]
) -> None:
    """校验 tasks.md 的分组、checkbox 格式与 ≤30 条限额。"""
    tasks_path = change_dir / "tasks.md"
    if not tasks_path.is_file():
        if require_tasks or require_tasks_done:
            errors.append(f"{change_dir.name}: 缺少 tasks.md")
        return

    text = tasks_path.read_text(encoding="utf-8")
    if not TASK_GROUP_RE.search(text):
        errors.append(f"{change_dir.name}/tasks.md: 必须包含编号分组（如 `## 1. 分组名`）")

    # 忽略 `## Workflow follow-up` 之后的参考条目
    tracked_text = text.split("## Workflow follow-up", 1)[0]
    tasks = TASK_CHECKBOX_RE.findall(tracked_text)
    if not tasks:
        errors.append(f"{change_dir.name}/tasks.md: 未找到 `- [ ] X.Y 任务描述` 格式的可追踪任务")
        return
    if len(tasks) > MAX_TASKS_PER_CHANGE:
        errors.append(
            f"{change_dir.name}/tasks.md: 任务数 {len(tasks)} 超过单 Change 上限 {MAX_TASKS_PER_CHANGE}"
        )
    if require_tasks_done:
        unfinished = [num for mark, num, _ in tasks if mark.lower() != "x"]
        if unfinished:
            errors.append(
                f"{change_dir.name}/tasks.md: 存在未完成任务 {', '.join(unfinished)}"
            )


def check_dag_cycles(feature_id: str, deps_by_change: dict[str, list[str]], errors: list[str]) -> None:
    """校验同一 Feature 下各 Change 的 x-depends-on 构成无环 DAG。"""
    state: dict[str, int] = {}  # 0=未访问, 1=访问中, 2=已完成

    def dfs(node: str) -> bool:
        state[node] = 1
        for dep in deps_by_change.get(node, []):
            if dep not in deps_by_change:
                errors.append(f"Feature `{feature_id}`: Change `{node}` 依赖不存在的 `{dep}`")
                continue
            if state.get(dep, 0) == 1:
                return True
            if state.get(dep, 0) == 0 and dfs(dep):
                return True
        state[node] = 2
        return False

    for change_id in deps_by_change:
        if state.get(change_id, 0) == 0 and dfs(change_id):
            errors.append(f"Feature `{feature_id}`: Change 依赖图存在环（涉及 `{change_id}`）")
            break


def validate_repo(
    root: Path, *, require_tasks: bool = False, require_tasks_done: bool = False
) -> list[str]:
    """校验整个仓库的 openspec/ 目录并返回错误列表。"""
    errors: list[str] = []
    openspec_root = root / "openspec"
    living_specs_root = openspec_root / "specs"
    changes_root = openspec_root / "changes"

    if not living_specs_root.is_dir() or not changes_root.is_dir():
        return ["缺少 openspec/specs/ 或 openspec/changes/ 目录"]

    change_dirs = sorted(
        p for p in changes_root.iterdir() if p.is_dir() and p.name != "archive"
    )
    if not change_dirs:
        return []

    changes_by_feature: dict[str, list[str]] = defaultdict(list)
    deps_by_feature: dict[str, dict[str, list[str]]] = defaultdict(dict)

    for change_dir in change_dirs:
        if not KEBAB_CASE_RE.match(change_dir.name):
            errors.append(f"{change_dir.name}: Change 目录名必须为 kebab-case")

        if (change_dir / "delta-spec.md").exists():
            errors.append(
                f"{change_dir.name}: 禁止使用扁平 delta-spec.md，必须放到 specs/<capability-path>/spec.md"
            )

        meta_path = change_dir / ".openspec.yaml"
        if not meta_path.is_file():
            errors.append(f"{change_dir.name}: 缺少 .openspec.yaml")
            meta: dict[str, object] = {}
        else:
            meta = parse_simple_yaml(meta_path.read_text(encoding="utf-8"))

        if meta.get("schema") != "spec-driven":
            errors.append(f"{change_dir.name}/.openspec.yaml: schema 必须为 spec-driven")
        for req_key in ("created", "x-feature-id", "x-card-id"):
            if not meta.get(req_key):
                errors.append(f"{change_dir.name}/.openspec.yaml: 缺少必填键 `{req_key}`")
        if meta.get("x-change-type") not in ALLOWED_CHANGE_TYPES:
            errors.append(
                f"{change_dir.name}/.openspec.yaml: x-change-type 必须为 FEATURE/BUG/TECH"
            )
        if meta.get("x-delivery-mode") not in ALLOWED_DELIVERY_MODES:
            errors.append(
                f"{change_dir.name}/.openspec.yaml: x-delivery-mode 必须为 NORMAL/HOTFIX"
            )

        feature_id = str(meta.get("x-feature-id", "UNKNOWN"))
        changes_by_feature[feature_id].append(change_dir.name)
        raw_deps = meta.get("x-depends-on", [])
        deps_by_feature[feature_id][change_dir.name] = (
            [str(d) for d in raw_deps] if isinstance(raw_deps, list) else []
        )

        skip_specs = bool(meta.get("skip_specs", False))
        declared_caps = validate_proposal(change_dir, skip_specs, errors)

        specs_dir = change_dir / "specs"
        if specs_dir.is_dir():
            for md_file in specs_dir.rglob("*.md"):
                if md_file.name != "spec.md":
                    rel_md = md_file.relative_to(change_dir)
                    errors.append(
                        f"{change_dir.name}/{rel_md}: specs/ 下禁止非 spec.md 扁平文件"
                    )

        if not skip_specs:
            for cap_path in declared_caps:
                spec_file = specs_dir / cap_path / "spec.md"
                if not spec_file.is_file():
                    errors.append(
                        f"{change_dir.name}: proposal.md 声明的能力 `{cap_path}` 缺少对应 specs/{cap_path}/spec.md"
                    )
                else:
                    validate_delta_spec(
                        change_dir, cap_path, spec_file, living_specs_root, errors
                    )

        validate_design(change_dir, errors)
        validate_tasks(change_dir, require_tasks, require_tasks_done, errors)

    for feature_id, c_list in changes_by_feature.items():
        if len(c_list) > MAX_CHANGES_PER_FEATURE:
            errors.append(
                f"Feature `{feature_id}`: Change 数量 {len(c_list)} 超过上限 {MAX_CHANGES_PER_FEATURE}"
            )
        check_dag_cycles(feature_id, deps_by_feature[feature_id], errors)

    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description="OpenSpec + AI4SE 确定性校验器")
    parser.add_argument("--root", type=Path, default=Path.cwd(), help="仓库根目录")
    parser.add_argument("--require-tasks", action="store_true", help="强制要求存在 tasks.md（S3+）")
    parser.add_argument(
        "--require-tasks-done", action="store_true", help="强制要求 tasks.md 全部勾选完成（S4 G2 前）"
    )
    args = parser.parse_args()

    errors = validate_repo(
        args.root.resolve(),
        require_tasks=args.require_tasks,
        require_tasks_done=args.require_tasks_done,
    )
    if errors:
        print("OpenSpec 校验未通过：", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1
    print("OpenSpec 校验通过。")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
