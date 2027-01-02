# Create reminders from imported due dates

**New functionality, Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Preserving a deadline in a task attribute during [MindManager 2002 import](3072-mm2002.md) is distinct from scheduling a notification. Archived projects often have past deadlines. No corresponding local binary import exists.

![Legacy task   /   due date in the past — illustration](images/3072-import-reminders.svg)

**Proposal and assessment.** Do not infer reminder intent from the date alone. The writer emits a reminder hook for a task with a nonnegative converted timestamp, resolving the date in the current system time zone. The condition checks neither completion nor whether the date has passed. No separate opt-in is shown.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Writer tests check date conversion and reminder XML. Actual notification scheduling, completed tasks and time-zone changes remain unverified.

[Local ImportMindmanagerFiles](../../freeplane/src/main/java/org/freeplane/features/export/mindmapmode/ImportMindmanagerFiles.java) · PR: [FreeplaneMapWriter](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/mindmanager2002/FreeplaneMapWriter.java) · [FreeplaneMapWriterTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/features/mindmanager2002/FreeplaneMapWriterTest.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
