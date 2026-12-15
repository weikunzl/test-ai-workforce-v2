"""verify_openspec.py 单元测试（遵循 AAA 模式与单行为断言）。"""

from __future__ import annotations

import tempfile
import unittest
from pathlib import Path

from verify_openspec import validate_repo


def _init_repo(tmp: Path) -> Path:
    (tmp / "openspec" / "specs").mkdir(parents=True)
    (tmp / "openspec" / "changes" / "archive").mkdir(parents=True)
    return tmp


def _write_valid_change(
    root: Path,
    change_id: str = "feat-01-voucher-create",
    *,
    feature_id: str = "FEAT-01",
    depends_on: list[str] | None = None,
    skip_specs: bool = False,
    tasks_done: bool = False,
) -> Path:
    change_dir = root / "openspec" / "changes" / change_id
    change_dir.mkdir(parents=True, exist_ok=True)
    deps_yaml = "[" + ", ".join(depends_on or []) + "]"
    (change_dir / ".openspec.yaml").write_text(
        f"""schema: spec-driven
created: 2026-12-10
skip_specs: {"true" if skip_specs else "false"}
x-feature-id: {feature_id}
x-card-id: card-001
x-change-type: FEATURE
x-delivery-mode: NORMAL
x-depends-on: {deps_yaml}
""",
        encoding="utf-8",
    )
    caps_block = (
        "### New Capabilities\n- `accounting/voucher-entry`: 会计凭证录入与借贷平衡校验\n"
        if not skip_specs
        else "无外部行为变更。\n"
    )
    (change_dir / "proposal.md").write_text(
        f"""# Proposal

## Why
需要支持会计凭证录入并保证借贷平衡。

## What Changes
- 新增凭证录入能力

## Capabilities
{caps_block}
## Impact
- 后端凭证模块与前端表单
""",
        encoding="utf-8",
    )
    if not skip_specs:
        spec_dir = change_dir / "specs" / "accounting" / "voucher-entry"
        spec_dir.mkdir(parents=True, exist_ok=True)
        (spec_dir / "spec.md").write_text(
            """# Spec Delta

## Purpose
提供标准化的越南会计凭证录入与借贷平衡校验能力，确保所有入账凭证满足借贷金额一致、科目有效且可审计追溯的业务约束。

## ADDED Requirements

### Requirement: Balanced voucher creation
The system SHALL reject any voucher whose total debit does not equal total credit.

#### Scenario: Unbalanced voucher rejected
- **WHEN** a user submits a voucher with debit 100 and credit 90
- **THEN** the system rejects the submission with a validation error
""",
            encoding="utf-8",
        )
    mark = "x" if tasks_done else " "
    (change_dir / "tasks.md").write_text(
        f"""# Tasks

## 1. Core

- [{mark}] 1.1 Implement voucher balance validation and verify unit test passes
""",
        encoding="utf-8",
    )
    return change_dir


class TestVerifyOpenspec(unittest.TestCase):
    def test_passes_when_change_follows_openspec_structure(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = _init_repo(Path(td))
            _write_valid_change(root)

            errors = validate_repo(root, require_tasks=True)

            self.assertEqual(errors, [])

    def test_rejects_flat_delta_spec_when_present_in_change_root(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = _init_repo(Path(td))
            change_dir = _write_valid_change(root)
            (change_dir / "delta-spec.md").write_text("# bad", encoding="utf-8")

            errors = validate_repo(root)

            self.assertTrue(any("delta-spec.md" in e for e in errors))

    def test_rejects_when_feature_exceeds_ten_changes(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = _init_repo(Path(td))
            for idx in range(11):
                _write_valid_change(root, f"feat-01-chg-{idx:02d}")

            errors = validate_repo(root)

            self.assertTrue(any("超过上限 10" in e for e in errors))

    def test_rejects_when_change_has_more_than_thirty_tasks(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = _init_repo(Path(td))
            change_dir = _write_valid_change(root)
            lines = ["# Tasks", "", "## 1. Batch"] + [
                f"- [ ] 1.{i} Task {i} and verify test" for i in range(1, 32)
            ]
            (change_dir / "tasks.md").write_text("\n".join(lines), encoding="utf-8")

            errors = validate_repo(root, require_tasks=True)

            self.assertTrue(any("超过单 Change 上限 30" in e for e in errors))

    def test_rejects_when_change_dependencies_contain_cycle(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = _init_repo(Path(td))
            _write_valid_change(root, "chg-a", depends_on=["chg-b"])
            _write_valid_change(root, "chg-b", depends_on=["chg-a"])

            errors = validate_repo(root)

            self.assertTrue(any("存在环" in e for e in errors))

    def test_passes_when_skip_specs_is_true_without_spec_files(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = _init_repo(Path(td))
            _write_valid_change(root, "chore-refactor", skip_specs=True)

            errors = validate_repo(root)

            self.assertEqual(errors, [])

    def test_rejects_unfinished_tasks_when_require_tasks_done_is_enabled(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = _init_repo(Path(td))
            _write_valid_change(root, tasks_done=False)

            errors = validate_repo(root, require_tasks_done=True)

            self.assertTrue(any("存在未完成任务" in e for e in errors))


if __name__ == "__main__":
    unittest.main()
