# Switch maps in recent-use order

**New functionality, New option · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Next Map and Previous Map step through neighboring tabs. Comparing a working map with a distant reference map takes repeated keystrokes, often many times a day. Local docking already wraps at the end of the current tab group. The PR instead tracks activated view components.

![Tabs A · B · C   /   last used B, now C — illustration](images/3069-recent-tabs.svg)

**Proposal and assessment.** Worth adopting as an option. With the preference on, cycling freezes view order until a key release promotes the chosen view. This fits held-key navigation, but the dispatcher has no corresponding end event for repeated menu clicks.

**Merge · [PR #3069](https://github.com/freeplane/freeplane/pull/3069) ❓** — Confirm how a cycle ends when commands are invoked from menus rather than by releasing a modifier.

**Verification.** Source review only; no local run. Tests cover reversal, view closure and modifier release. Check menu invocation and two views of one map.

[Local MapViewDockingWindows](../../freeplane/src/main/java/org/freeplane/main/application/MapViewDockingWindows.java) · PR: [MapViewRecency](https://github.com/freeplane/freeplane/blob/f714ae20f30883479afb29e6ecf8f46444d94735/freeplane/src/main/java/org/freeplane/main/application/MapViewRecency.java) · [MapViewRecencyTest](https://github.com/freeplane/freeplane/blob/f714ae20f30883479afb29e6ecf8f46444d94735/freeplane/src/test/java/org/freeplane/main/application/MapViewRecencyTest.java) · [Issue #3062](https://github.com/freeplane/freeplane/issues/3062)

[Diff #3069](https://github.com/freeplane/freeplane/pull/3069/files) · Reviewed PR head: `f714ae20f30883479afb29e6ecf8f46444d94735`
