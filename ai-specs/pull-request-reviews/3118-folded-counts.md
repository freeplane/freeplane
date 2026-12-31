# [PR #3118 — #1320 Show the number of nodes in folded nodes](https://github.com/freeplane/freeplane/pull/3118)

**New functionality, New option, Behavior change · Medium priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3118/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `5e51d1dceb523e96ab8b3e56b92fd202555037fe`

**A folding mark gives no indication of branch size.** [#1320](https://github.com/freeplane/freeplane/issues/1320) describes the cost of exploring unfamiliar maps. A [script](https://github.com/freeplane/freeplane/discussions/2956) already provides counts, but [the built-in painter](../../freeplane/src/main/java/org/freeplane/view/swing/map/MainViewPainter.java) does not.

![Folded branch · schematic at two zoom levels](images/3118-folded-counts.svg)

- **Counts · New functionality, New option, Behavior change · Medium.** On by default; switching off restores the old mark. All descendants count, including filtered nodes but excluding hidden summary nodes themselves. The PR paints in the existing control bounds without reserving layout space. The author reports overlap with adjacent text for vertically directed branches with stacked siblings.
- **Color limits · New option · Low.** White, yellow and orange upper limits default to 10, 99 and 999. Larger branches are red. Limits are independent, so reversed thresholds can skip a band. At small sizes color may be the only cue.

**Recommendation.** The count is useful, but the overlap argues against adopting the default presentation as submitted. The script and native badge also occupy the same space. Counting recursively on every paint makes deep or very large branches worth checking.

**Verification.** The author reports 197 tests including counting, abbreviation, color and bounds, plus Windows checks. Staying inside the badge bounds does not establish clearance from neighboring nodes.
