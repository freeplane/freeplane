# [PR #3122 — #3121 Keep the jump in when its branch is moved in another view](https://github.com/freeplane/freeplane/pull/3122)

**Behavior change · Medium priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3122/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `8675123dd2c4331a04c89d94cd31c4bf56348ff3`

**Moving a branch can reset another view.** In view 2, jump into X under A. In view 1, move A under B. [NodeModel](../../freeplane/src/main/java/org/freeplane/features/map/NodeModel.java) sends removal and insertion notifications for a move. [NodeView](../../freeplane/src/main/java/org/freeplane/view/swing/map/NodeView.java) currently restores the whole map during removal. [#3121](https://github.com/freeplane/freeplane/issues/3121) documents the lost context; it does not establish a prior guarantee that a move preserves it.

![Two views · X is the view root under A](images/3122-move-view-root.svg)

**Assessment.** A moved node already has a parent; a deleted node does not. The PR uses that distinction and reconnects the view root after insertion, discarding history entries that no longer contain it. A folded destination has no child component to reconnect yet. Cut and paste still counts as deletion followed by creation.

**Recommendation.** Favor preserving context. This changes the default with no preference; users wanting the whole map must jump out. The implementation fits the event order, but check synchronized selections before adoption. [Issue #1416](https://github.com/freeplane/freeplane/issues/1416) concerns a different deletion sequence, not proof of the same defect.

**Verification.** The author reports nine new tests covering moves, reordering, history, folded targets and true deletions, plus Windows checks. Synchronized split views were not exercised.
