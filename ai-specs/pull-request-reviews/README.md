# Freeplane pull request reviews

**Last updated:** `2026-12-31T14:12:27+01:00` · 23 open PRs · Excludes PRs opened by JeanGarf

Priority reflects the problem or opportunity, not whether to merge the PR.
Select a priority for the review and diagram. For mixed priorities, the
highest determines the row's position.

**Merge** (whole PR): 👍 Merge as submitted · 👎 Do not merge as submitted · ❓ Insufficient evidence.

| Pull request | Categories | Priority | Merge | Description |
|---|---|---|:---:|---|
| [PR #3104](https://github.com/freeplane/freeplane/pull/3104) — Fix file extensions, add-on files and filter buttons in Turkish locale | Bug fix | [High](3104-turkish-locale.md) | 👍 | High: preserve add-on state. Medium: normalize map values and image extensions. Low: restore filter button keys. |
| [PR #3111](https://github.com/freeplane/freeplane/pull/3111) — Keep dependencies of formula nodes after cut and paste | Bug fix | [High](3111-formula-dependencies.md) | 👍 | A pasted formula can silently stop updating when its children change. |
| [PR #3114](https://github.com/freeplane/freeplane/pull/3114) — &#35;2263 Ask before removing many nodes or nodes matching a filter | New functionality, New option | [High](3114-removal-warnings.md) | ❓ | High: warn before large cuts or deletions. Medium: warn on a filter match. Both are off by default. |
| [PR #3125](https://github.com/freeplane/freeplane/pull/3125) — &#35;3124 Keep the map visible after folding above the jumped-in node | Bug fix | [High](3125-folded-root-parent.md) | 👍 | Undo can leave the map blank after Jump in. Discard the obsolete parent view when an ancestor folds. |
| [PR #3129](https://github.com/freeplane/freeplane/pull/3129) — &#35;3128 Release closed maps from the hidden Styles list | Bug fix, Memory leak | [High](3129-hidden-styles.md) | 👎 | The hidden Styles list can retain closed maps. Local HEAD already addresses this leak. |
| [PR #3133](https://github.com/freeplane/freeplane/pull/3133) — &#35;3132 Keep the branch intact when a sibling of the jumped-in node is hidden | Bug fix | [High](3133-root-siblings.md) | 👍 | Prevent duplicate or missing node views after hiding a sibling of the current view root. |
| [PR #2764](https://github.com/freeplane/freeplane/pull/2764) — Feature/encryption quality improvements | Bug fix, Maintenance | [Medium](2764-encryption-cleanup.md) | 👎 | Medium: release temporary decrypters on exceptions. Low: revise legacy tests and remove coverage. |
| [PR #2992](https://github.com/freeplane/freeplane/pull/2992) — Display tag usage counts in the tag panel | New functionality, Behavior change | [Medium](2992-tag-usage.md) | 👎 | Medium: show usage counts in Tag Categories. Low: fade unused tags without hiding them. |
| [PR #3056](https://github.com/freeplane/freeplane/pull/3056) — Fix hyperlink type setting (rel/abs) for image links (&#35;951) | Bug fix | [Medium](3056-image-link-paths.md) | 👎 | Honor relative image paths on drop and replacement. The node-text change does not rewrite the image source. |
| [PR #3117](https://github.com/freeplane/freeplane/pull/3117) — &#35;3116 Insert moved nodes as the first child while holding Shift | New functionality, Behavior change | [Medium](3117-first-child.md) | 👎 | Medium: Shift-drop as first child and preview placement. Low: keyboard variant reassigns two navigation shortcuts. |
| [PR #3118](https://github.com/freeplane/freeplane/pull/3118) — &#35;1320 Show the number of nodes in folded nodes | New functionality, New option, Behavior change | [Medium](3118-folded-counts.md) | 👎 | Medium: show counts by default on folded nodes. Low: customize color thresholds. Badges can obscure neighbors. |
| [PR #3120](https://github.com/freeplane/freeplane/pull/3120) — &#35;3119 Display tooltips of nodes selected without the mouse | New functionality, New option, Behavior change | [Medium](3120-selection-tooltips.md) | ❓ | Show delayed tooltips after non-mouse selection by default, including bookmark and script navigation. |
| [PR #3122](https://github.com/freeplane/freeplane/pull/3122) — &#35;3121 Keep the jump in when its branch is moved in another view | Behavior change | [Medium](3122-move-view-root.md) | ❓ | Keep a second view focused on a moved branch. Jump out follows its new location. |
| [PR #3127](https://github.com/freeplane/freeplane/pull/3127) — &#35;3126 Speed up painting of maps with connectors | Speed up | [Medium](3127-connector-painting.md) | ❓ | Reduce repaint time on large maps with connectors without changing which connectors appear. |
| [PR #3130](https://github.com/freeplane/freeplane/pull/3130) — Align the inline editor with the node text baseline | Bug fix | [Medium](3130-inline-baseline.md) | 👍 | Keep text on the same baseline when an inline edit is committed, especially in empty nodes. |
| [PR #3131](https://github.com/freeplane/freeplane/pull/3131) — Prevent a brief map jump when inserting, deleting or moving nodes | Bug fix | [Medium](3131-viewport-anchor.md) | ❓ | Correct the viewport before the first paint after a node edit, without losing the pending selection scroll. |
| [PR #3135](https://github.com/freeplane/freeplane/pull/3135) — &#35;3134 Keep the jump in when opening a new map view | Behavior change | [Medium](3135-new-view-root.md) | ❓ | New map view inherits the current branch and Jump out history instead of opening the whole map. |
| [PR #1432](https://github.com/freeplane/freeplane/pull/1432) — Create GitHub Action CI workflow to keep Gradle Wrapper up-to-date | Maintenance | [Low](1432-gradle-wrapper.md) | 👎 | Schedule Gradle Wrapper update PRs, but neither branch tracks a wrapper. |
| [PR #2591](https://github.com/freeplane/freeplane/pull/2591) — Import of Freeplane script globals to script classpath | Behavior change, New functionality, Maintenance | [Low](2591-script-classpath.md) | 👎 | Make classpath imports explicit and document script globals. Existing utilities may stop compiling. |
| [PR #2749](https://github.com/freeplane/freeplane/pull/2749) — Update README.md | Maintenance | [Low](2749-translation-links.md) | 👎 | Point contributors to Freeplane on Weblate and show translation status. |
| [PR #3112](https://github.com/freeplane/freeplane/pull/3112) — &#35;2163 Close map tabs with the middle mouse button | New functionality | [Low](3112-middle-click-tabs.md) | ❓ | Middle-click an inactive map tab to close it in one step instead of using its menu. |
| [PR #3113](https://github.com/freeplane/freeplane/pull/3113) — Add option to use the Windows title bar with FlatLaf | New option | [Low](3113-windows-title-bar.md) | ❓ | Let Windows draw the FlatLaf title bar. Opting in moves the menu to a separate row. |
| [PR #3115](https://github.com/freeplane/freeplane/pull/3115) — checkbox on/off for notes panel in Dynamic SVG (HTML) | Behavior change | [Low](3115-svg-notes.md) | 👎 | Collapse Notes to a checkbox in Dynamic SVG exports. The CSS also drops the active zoom highlight. |

## Review baseline

Merge recommendations checked against local HEAD `dbee4c3f1e0d97eda8bcdf093ffc76c1c7a2a11f`.
Only unrelated Japanese translations changed since the individual reviews.

Review baseline: `eff0a438ee3532e2310e89ee2824996847bb7148`. GitHub targets:
[`1.13.x` at `b6523072a4`](https://github.com/freeplane/freeplane/tree/b6523072a420e1d1287d98de66f6bbf9e526e7e9),
[`1.12.x` at `64d510ec0b`](https://github.com/freeplane/freeplane/tree/64d510ec0b661a5033b0e59b236e88c041d1bd86),
[`1.11.x` at `66effa9440`](https://github.com/freeplane/freeplane/tree/66effa9440f7d0f5e1666d5b94c48bf45be0232f).

These are source reviews. Test results and measurements are contributor
reports, not local runs. The diagrams illustrate behavior, not screenshots.
For follow-up reviews, compare the recorded PR head and local baseline with
their current revisions and check for discussion since the last update.
