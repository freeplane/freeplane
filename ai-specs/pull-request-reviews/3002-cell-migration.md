# Convert prototype table attributes on load

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** This concerns maps from an earlier PR revision, not a released feature in HEAD. The PR description still describes attributes. The later [trees inside cells](3002-cell-trees.md) representation needs a conversion only for maps using that earlier format.

![Earlier table   /   Planned and Actual both contain Cost — illustration](images/3002-cell-migration.svg)

**Proposal and assessment.** Treat migration separately from accepting the feature. At load the reader removes matched attributes and transfers values to nodes. For two groups sharing the same former leaf key it chooses the first. That deterministic result cannot recover the author’s original intent.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests explicitly check first-match assignment, unrelated attributes and existing cells. Verify an ambiguous real map, reopening and saving back to disk.

[Local NodeModel](../../freeplane/src/main/java/org/freeplane/features/map/NodeModel.java) · PR: [TreeTableCellMigration](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableCellMigration.java) · [TreeTableCellMigrationTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableCellMigrationTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
