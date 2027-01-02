# Rename prototype table styles when opening maps

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** HEAD has no need to migrate prototype table styles. Compatibility is relevant only to earlier adopters, but users may already have ordinary styles named TreeNode or TreeHeader. This gives a low-priority request a broad regression risk.

![Ordinary map   /   TreeNode and TreeRow both exist — illustration](images/3002-style-migration.svg)

**Proposal and assessment.** Do not adopt as written. The load listener calls style renaming before checking for tables. Renaming a definition is skipped if its destination exists, yet references can still change, including conditional styles. A normal map with both TreeNode and TreeRow can therefore acquire different formatting.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The style migration can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests cover a definition collision and reference rewriting separately. Check a map without a table containing both names and different formatting before and after a save.

[Local MLogicalStyleController](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/MLogicalStyleController.java) · PR: [TreeTableStyleRenaming](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableStyleRenaming.java) · [TreeTableStyleRenamingTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableStyleRenamingTest.java) · [TreeTableCellMigrationOnLoad](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/mindmapmode/TreeTableCellMigrationOnLoad.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
