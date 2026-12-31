# Hide the notes panel when leaving the editor

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Run the note action while editing. Local HEAD returns focus to the map while preserving the visible note. Keeping the panel open may be deliberate for reference. This is a workflow preference, not a bug.

![Run the note command while editing — illustration](images/3071-note-toggle.svg)

**Proposal and assessment.** The new branch calls `hideNotesPanel` before returning focus, without an option to retain the old interaction. It is not a general visibility toggle: when the panel is visible but not editing, the action still enters the editor. Do not bundle this with [opening a note by clicking its icon](3071-note-click.md).

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. No focused test added. Check an in-progress edit, undo and invoking the action with the panel visible but unfocused.

[Local SelectNoteAction](../../freeplane/src/main/java/org/freeplane/features/note/mindmapmode/SelectNoteAction.java) · PR: [SelectNoteAction](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/note/mindmapmode/SelectNoteAction.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
