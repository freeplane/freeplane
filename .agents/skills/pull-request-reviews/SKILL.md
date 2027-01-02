---
name: pull-request-reviews
description: Analyze Freeplane pull requests for maintainer decisions. Use for PR classification, illustrated individual assessments and the open-PR overview, not for reviewing a Spec Loop task.
---

# Freeplane pull request reviews

Assess the problem, the proposed behavior and the submitted implementation
separately. A useful idea need not imply merging the PR. Neither merging nor
reimplementing is the default. Keep alternative designs out of the review.

## Evidence

- For an overview, retrieve all open PRs from `freeplane/freeplane`, including
  drafts. Check pagination. Record the snapshot date and local `HEAD` SHA.
- Use committed local `HEAD` to decide whether the problem still exists.
  Exclude uncommitted changes. Note material differences from the PR's
  GitHub target branch, especially fixes already present locally.
- Read the description, relevant issues and discussion, commit log, actual diff
  against its base, and the affected code and tests. Record the reviewed
  PR head SHA. Distinguish the contributor's changes from unrelated branch
  differences. Use the log to find unadvertised changes and superseded
  designs; verify what remains in the final diff. Before reusing a review,
  compare head and baseline revisions and check discussion since its timestamp.
- Check the expected behavior against evidence, not the author's label.
  Distinguish a confirmed defect, intentional behavior, a limitation and
  an unresolved expectation. Show how to reproduce a reported problem when
  possible. Separate code inspection, author-reported results, and tests or
  reproduction performed during the review. State what remains unverified.

## Classification and priority

Review **one independently decidable idea** at a time, for every contributor.
Split changes that could be accepted or prioritized separately, including
side effects such as moving original files after import. Keep steps that
only make sense together in one review. Link dependencies between reviews.

When several PRs contain the same idea, assess it once. Choose the primary
PR by declared purpose, not age or number. Check each diff: shared history
alone does not prove shared behavior. Note any implementation differences.

Give each idea its own suggested priority and apply **all** relevant
categories, without choosing a primary one:

| Category | Criterion |
|---|---|
| Bug fix | Restores established expected behavior. |
| Behavior change | Deliberately revises an existing interaction, result or default beyond correcting a defect. |
| New functionality | Enables something users could not do before. |
| New option | Gives users a configurable choice. |
| Memory leak | Prevents objects from being retained after they are no longer needed. |
| Speed up | Reduces execution time or improves responsiveness. |
| Maintenance | Improves internal structure, tests, documentation, translations, build or tooling. |

For example, a new preference enabled by default can also change existing
behavior. For **Memory leak** and **Speed up**, also apply **Bug fix** when
the change restores established expected behavior. Distinguish a measured
improvement from an expected one.

Reserve **High** for **Bug fix**, **Memory leak**, or **Speed up** addressing
a critical performance issue. These are eligible, not automatically High.
Never assign **High** to **New functionality**, even in a PR that also fixes
a bug. Rate the feature separately as **Medium** or **Low**.

Choose the priority based on impact, reach and available workarounds.
Explain it briefly. Do not equate priority with implementation quality,
merge readiness or the maintainer's decision.

## Merge recommendation

Assess the **entire PR as submitted** against local HEAD, independently
of each idea’s priority. This is advice, not a maintainer decision.

- 👍 Merge as submitted: the full change is suitable without revisions.
- 👎 Do not merge as submitted: revisions are needed, only part is worth
  adopting, or the change is already addressed locally.
- ❓ Insufficient evidence: an unresolved question prevents a recommendation
  either way. Identify the missing evidence in the review.

Keep each PR’s recommendation consistent across rows. If all PRs in a row
have the same recommendation, show its symbol once. If recommendations
differ, show one symbol per PR in the order listed, separated by `<br>`.
Explain this convention in the legend above the table. Keep the reasoning
in the linked review.

## Review files

Write all review files under `ai-specs/pull-request-reviews/` at the
Freeplane repository root, not in the skill directory. All paths below
are relative to that output directory.

Use `README.md` for the overview. Sort all rows by priority (High first),
then primary PR number, even when this separates rows from the same PR.
Use one row per idea with exactly these columns:

| Pull request | Categories | Priority | Merge | Description |
|---|---|---|:---:|---|
| PR #1234 — Idea title<br>Also PR #1235 | All applicable categories | Suggested priority | 👍<br>👎 | Brief impact |

Link only each `PR #1234` label to GitHub. Include the “Also” line only
for shared ideas. Name the specific proposal, not the branch or a repeated
PR title. Describe its user impact without restating the title. Keep both
as plain text. Escape issue numbers in titles as `&#35;1234`
to prevent GitHub from linking them automatically. Link the priority to
the local review. Do not add a Review or Decision column.

Maintain a **Last updated** ISO 8601 timestamp with timezone in the overview
and each review. Change it only when that document changes. Count distinct
open PRs separately from ideas.

Use `<primary-number>-<idea-slug>.md` for each idea. Link to all source PRs,
their diffs and relevant evidence, recording each reviewed head. Keep it as
short as the decision permits. Cover:

- **Problem and impact:** current versus expected behavior, affected users
  and whether the problem is present locally.
- **Proposal:** what changes, whether it requires opting in, whether the
  previous behavior remains available, and compatibility consequences.
- **Assessment:** categories, priority and rationale, desirability of the
  behavior, whether the implementation addresses the cause, regression
  risks, test coverage and verification limits.
- **Recommendation:** what is worth adopting and whether the submitted
  implementation appears suitable. Explain the whole-PR recommendation for
  each source PR, including any blocker outside this idea.

Include a focused Spec Loop-style design diagram for each change. Embed
local SVG or PNG files from `images/` using relative links. Show current
and proposed behavior side by side where useful. Prefer a flow or sequence
for logic, a state diagram for transitions, and a class or component diagram
for changed responsibilities. For UI changes, show the visible difference;
distinguish illustrations from actual screenshots. Use real names from the
code and avoid repeating the diagram in prose.

Before delivery, reconcile the overview with the open PR snapshot, check
links, validate and inspect diagrams, and check that priorities, categories
and whole-PR recommendations agree across files. Reviewing does not authorize applying
patches, posting on GitHub, closing PRs or changing product code.
