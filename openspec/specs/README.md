# Living Spec

本目录保存系统当前可观察行为的唯一真相源（Living Spec），按持久业务能力组织：

```text
openspec/specs/
└── <capability-path>/
    └── spec.md
```

- 活跃变更统一放在 `openspec/changes/<change-id>/`，每个 Change 目录自包含 `.openspec.yaml`、`proposal.md`、`specs/<capability-path>/spec.md`、按需 `design.md` 与 `tasks.md`。
- G3 验收通过后，将各 Change 的 Delta Spec 合并回本目录，并把变更目录迁入 `openspec/changes/archive/YYYY-MM-DD-<change-id>/`。
- 本仓库不存放平台侧数字员工 Skill。
