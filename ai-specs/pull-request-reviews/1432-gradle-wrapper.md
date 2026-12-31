# [PR #1432 — Create GitHub Action CI workflow to keep Gradle Wrapper up-to-date](https://github.com/freeplane/freeplane/pull/1432)

**Maintenance · Low priority** · EwoutH · [Diff](https://github.com/freeplane/freeplane/pull/1432/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.11.x`

Reviewed PR head: `4431c72050e399e3564ca05b9615794697ddb2e6`

**There is no wrapper to update.** Both the target (1.11.x) and local HEAD lack tracked wrapper scripts and configuration. [Local CI](../../.github/workflows/ci.yml) runs installed Gradle directly.

![Which Gradle installation would change?](images/1432-gradle-wrapper.svg)

**Assessment.** The [contributor](https://github.com/freeplane/freeplane/pull/1432) clarifies that a new release would open a PR, not automatically merge an upgrade. That would retain review of breaking changes. But the job does not change the Gradle used in CI. Also, [GitHub runs schedules on the default branch](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule), currently 1.13.x, not the target of this PR.

**Recommendation.** Do not adopt this workflow for the current build. The diff adds only the scheduled and manually triggered job; no run demonstrating a usable update is supplied.
