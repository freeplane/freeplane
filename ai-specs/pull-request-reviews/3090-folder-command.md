# Choose a file manager for folders

**New option · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local folder links use the normal document-opening path. An alternative file manager can be set system-wide, but not just for Freeplane. Mainly useful to people switching between file managers.

![Open a link to “Project notes” — illustration](images/3090-folder-command.svg)

**Proposal and assessment.** A reasonable opt-in. Browser checks for a local directory, splits the template before substituting the path, and falls back on a blank value or launch exception. An unmatched quote is silently accepted. A program that starts and then fails does not trigger fallback. Local Browser now separates the Windows failure callback from the public entry point, unlike this diff’s base.

**Merge · [PR #3090](https://github.com/freeplane/freeplane/pull/3090) ❓** — The parser is tested, but command fallback and dispatch through the current Windows launcher path remain unverified.

**Verification.** Source review only; no local run. Tests cover spaces, quoted executables and blank templates, not dispatch to a real application or the Windows helper.

[Local Browser](../../freeplane/src/main/java/org/freeplane/main/application/Browser.java) · PR: [FolderOpenCommand](https://github.com/freeplane/freeplane/blob/ffe3ef6209163020a9c506ebfbe0e0e9f0e62104/freeplane/src/main/java/org/freeplane/main/application/FolderOpenCommand.java) · [FolderOpenCommandTest](https://github.com/freeplane/freeplane/blob/ffe3ef6209163020a9c506ebfbe0e0e9f0e62104/freeplane/src/test/java/org/freeplane/main/application/FolderOpenCommandTest.java) · [Issue #3089](https://github.com/freeplane/freeplane/issues/3089)

[Diff #3090](https://github.com/freeplane/freeplane/pull/3090/files) · Reviewed PR head: `ffe3ef6209163020a9c506ebfbe0e0e9f0e62104`
