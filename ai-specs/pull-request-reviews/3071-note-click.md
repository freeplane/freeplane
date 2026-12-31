# Open a note from its icon

**New functionality, Behavior change · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local note view handles a double-click for dialog editing. Reaching the panel directly from an icon is useful for frequent reading and annotation, unrelated to image storage.

![Click the note icon on node B — illustration](images/3071-note-click.svg)

**Proposal and assessment.** The new plain-click handler selects the clicked node if necessary and requests panel focus. The note view retains its double-click path. A first click may therefore activate the panel before the second opens a dialog. Check the interaction before adopting it as a default.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. No focused gesture test added. Check double-click, a multi-selection and switching from a different note with unsaved edits.

[Local NoteViewMouseListener](../../freeplane/src/main/java/org/freeplane/view/swing/map/NoteViewMouseListener.java) · PR: [MNoteController](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/note/mindmapmode/MNoteController.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
