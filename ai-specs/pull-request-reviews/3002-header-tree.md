# Group columns under hierarchical headers

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** A flat list cannot distinguish “Cost” under both Planned and Actual by name alone. This was an explicit concern in the discussion of the [TreeTable](3002-branch-table.md). HEAD has no such column associations.

![Two groups   /   both include “Cost” — illustration](images/3002-header-tree.svg)

**Proposal and assessment.** The later implementation keys named columns by escaped header path. Splitting passes values to the first leaf. Rename and deletion guards catch collisions, but move and insertion paths can warn after a collision. Better than leaf-only identity, not proof values survive every reorganization.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests cover same-named leaves, escaping, splits and collisions. Move a populated group into another with a matching leaf, undo, save and reopen.

[Local MTextController](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/MTextController.java) · PR: [TreeTableHeader](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableHeader.java) · [TreeTableHeaderTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableHeaderTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
