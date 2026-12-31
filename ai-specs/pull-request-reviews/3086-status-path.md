# Show the selected node’s path

**New functionality, New option, Behavior change · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The outline already has breadcrumbs, but the map status line does not show ancestry. Select a deep node and pan its parents offscreen. The missing context is common on large maps, even though the outline can help.

![Map viewport   /   only “Release” is visible — illustration](images/3086-status-path.svg)

**Proposal and assessment.** Useful, but enabled by default via a View toggle. The presenter shortens labels to 40 characters, compresses the middle and shows a count for multiple selection. #3086 shows the uncompressed sequence of shortened labels on hover. #3095 substitutes a click hint. Neither presenter listens directly for ancestor text edits.

**Merge · [PR #3086](https://github.com/freeplane/freeplane/pull/3086) ❓** — Check whether the displayed path follows a rename or map switch without a fresh selection event.

**Merge · [PR #3095](https://github.com/freeplane/freeplane/pull/3095) ❓** — The copy command is promising, but this PR also includes the status display. Check path refresh and icon enablement when switching views.

**Verification.** Source review only; no local run. Formatter tests cover narrow widths. Check renaming a parent without changing selection and sharing space with transient messages.

[Local BreadcrumbPanel](../../freeplane/src/main/java/org/freeplane/view/swing/map/outline/BreadcrumbPanel.java) · PR: [BreadcrumbStatusPresenter](https://github.com/freeplane/freeplane/blob/1606829a7cec70cfd39abc37dd4cfd6067f37f34/freeplane/src/main/java/org/freeplane/features/map/breadcrumb/BreadcrumbStatusPresenter.java) · [BreadcrumbFormatterTest](https://github.com/freeplane/freeplane/blob/1606829a7cec70cfd39abc37dd4cfd6067f37f34/freeplane/src/test/java/org/freeplane/features/map/breadcrumb/BreadcrumbFormatterTest.java) · [#3095 presenter](https://github.com/freeplane/freeplane/blob/7709fbe5552daa693048e7bd0ed83e7bb1ddb89d/freeplane/src/main/java/org/freeplane/features/map/breadcrumb/BreadcrumbStatusPresenter.java) · [Issue #2145](https://github.com/freeplane/freeplane/issues/2145)

[Diff #3086](https://github.com/freeplane/freeplane/pull/3086/files) · Reviewed PR head: `1606829a7cec70cfd39abc37dd4cfd6067f37f34`

[Diff #3095](https://github.com/freeplane/freeplane/pull/3095/files) · Reviewed PR head: `7709fbe5552daa693048e7bd0ed83e7bb1ddb89d`
