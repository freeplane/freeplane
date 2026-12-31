# Pass the current map to a file manager

**New functionality, New option · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Open current map directory passes only the parent URI. In a crowded folder the map must still be found manually. This adds value only where the file manager understands extra arguments.

![Tools   /   Open current map directory — illustration](images/3090-map-folder-command.svg)

**Proposal and assessment.** Consider separately from the [general folder command](3090-folder-command.md). The map-specific command receives directory, filename, path and stem. When blank or unable to start it falls back to the folder command, then normal opening. The action now calls Browser directly instead of routing through LinkController.

**Merge · [PR #3090](https://github.com/freeplane/freeplane/pull/3090) ❓** — The parser is tested, but command fallback and dispatch through the current Windows launcher path remain unverified.

**Verification.** Source review only; no local run. Tests cover multi-dot filenames and missing map variables. Verify actual fallback order and folders whose names contain placeholder text.

[Local OpenCurrentMapDirAction](../../freeplane/src/main/java/org/freeplane/features/url/mindmapmode/OpenCurrentMapDirAction.java) · PR: [Browser](https://github.com/freeplane/freeplane/blob/ffe3ef6209163020a9c506ebfbe0e0e9f0e62104/freeplane/src/main/java/org/freeplane/main/application/Browser.java) · [FolderOpenCommandTest](https://github.com/freeplane/freeplane/blob/ffe3ef6209163020a9c506ebfbe0e0e9f0e62104/freeplane/src/test/java/org/freeplane/main/application/FolderOpenCommandTest.java) · [Issue #3089](https://github.com/freeplane/freeplane/issues/3089)

[Diff #3090](https://github.com/freeplane/freeplane/pull/3090/files) · Reviewed PR head: `ffe3ef6209163020a9c506ebfbe0e0e9f0e62104`
