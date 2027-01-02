# Copy a full breadcrumb path

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Copy node URI creates a link to a saved map, not a human-readable route. Reporting a location otherwise means transcribing each ancestor. Useful when exchanging references outside Freeplane.

![Selected node   /   Work > Projects > June — illustration](images/3095-copy-path.svg)

**Proposal and assessment.** Keep this distinct from Copy node URI. For a single selection the Edit action joins the full transformed labels, without numbering. Only its icon depends on the [status-line path](3086-status-path.md). A literal “ > ” in a label remains ambiguous: the result is for readers, not a reversible identifier.

**Merge · [PR #3095](https://github.com/freeplane/freeplane/pull/3095) ❓** — The copy command is promising, but this PR also includes the status display. Check path refresh and icon enablement when switching views.

**Verification.** Source review only; no local run. Tests cover long labels and line endings, not clipboard integration. Check a hidden breadcrumb, an unsaved map and multiple selection.

[Local CopyNodeURIAction](../../freeplane/src/main/java/org/freeplane/features/map/clipboard/CopyNodeURIAction.java) · PR: [CopyBreadcrumbPathAction](https://github.com/freeplane/freeplane/blob/7709fbe5552daa693048e7bd0ed83e7bb1ddb89d/freeplane/src/main/java/org/freeplane/features/map/breadcrumb/CopyBreadcrumbPathAction.java) · [BreadcrumbPathTextTest](https://github.com/freeplane/freeplane/blob/7709fbe5552daa693048e7bd0ed83e7bb1ddb89d/freeplane/src/test/java/org/freeplane/features/map/breadcrumb/BreadcrumbPathTextTest.java) · [Issue #3092](https://github.com/freeplane/freeplane/issues/3092)

[Diff #3095](https://github.com/freeplane/freeplane/pull/3095/files) · Reviewed PR head: `7709fbe5552daa693048e7bd0ed83e7bb1ddb89d`
