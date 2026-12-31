# Navigate via breadcrumb segments

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** An offscreen parent can take several navigation steps to reach, especially in a deep map. Clicking a path segment depends on the [status-line path](3086-status-path.md) being visible. Display alone does not require clickable segments.

![Select a visible ancestor   /   June — illustration](images/3086-path-navigation.svg)

**Proposal and assessment.** The shared formatter uses measured widths and node indices rather than matching labels, so repeated names are distinct. A click selects and scrolls the target. An omitted middle segment has no target. #3095 adds a click hint. The mouse handler does not restrict the button.

**Merge · [PR #3086](https://github.com/freeplane/freeplane/pull/3086) ❓** — Check whether the displayed path follows a rename or map switch without a fresh selection event.

**Merge · [PR #3095](https://github.com/freeplane/freeplane/pull/3095) ❓** — The copy command is promising, but this PR also includes the status display. Check path refresh and icon enablement when switching views.

**Verification.** Source review only; no local run. Index and ellipsis tests support the mapping. Check scaled fonts, a right click and navigation above a jumped-in root.

[Local MModeControllerFactory](../../freeplane/src/main/java/org/freeplane/main/mindmapmode/MModeControllerFactory.java) · PR: [BreadcrumbFormatter](https://github.com/freeplane/freeplane/blob/1606829a7cec70cfd39abc37dd4cfd6067f37f34/freeplane/src/main/java/org/freeplane/features/map/breadcrumb/BreadcrumbFormatter.java) · [BreadcrumbFormatterTest](https://github.com/freeplane/freeplane/blob/1606829a7cec70cfd39abc37dd4cfd6067f37f34/freeplane/src/test/java/org/freeplane/features/map/breadcrumb/BreadcrumbFormatterTest.java) · [#3095 presenter](https://github.com/freeplane/freeplane/blob/7709fbe5552daa693048e7bd0ed83e7bb1ddb89d/freeplane/src/main/java/org/freeplane/features/map/breadcrumb/BreadcrumbStatusPresenter.java) · [Issue #2145](https://github.com/freeplane/freeplane/issues/2145)

[Diff #3086](https://github.com/freeplane/freeplane/pull/3086/files) · Reviewed PR head: `1606829a7cec70cfd39abc37dd4cfd6067f37f34`

[Diff #3095](https://github.com/freeplane/freeplane/pull/3095/files) · Reviewed PR head: `7709fbe5552daa693048e7bd0ed83e7bb1ddb89d`
