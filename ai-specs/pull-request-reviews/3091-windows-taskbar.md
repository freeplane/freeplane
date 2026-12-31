# Group windows under the pinned launcher

**Bug fix · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The report concerns a pinned freeplane.exe on Windows 11, not the installer’s jpackage build. The local Launch4j configuration leaves the jar external and the starter supplies no matching taskbar identity. The duplicate icon is reported, not reproduced. Scope is narrow and launching still works.

![Windows 11   /   start from the pinned icon — illustration](images/3091-windows-taskbar.svg)

**Proposal and assessment.** Plausible but not ready to endorse. The PR passes the executable path to a Windows-only process and window identity setup. It sets relaunch metadata but does not update the existing pinned shortcut or check all native return codes.

**Merge · [PR #3091](https://github.com/freeplane/freeplane/pull/3091) ❓** — The path tests cannot establish whether the running window groups with an already pinned shortcut.

**Verification.** Source review only; no local run. Tests verify launcher detection and quoted paths, not Windows shell behavior. Check old and newly pinned shortcuts and relaunch.

[Local FreeplaneGUIStarter](../../freeplane/src/main/java/org/freeplane/main/application/FreeplaneGUIStarter.java) · PR: [WindowsTaskbarIdentity](https://github.com/freeplane/freeplane/blob/ded00d19ea26fcde45e88f621711f35b3f76c915/freeplane/src/main/java/org/freeplane/main/application/WindowsTaskbarIdentity.java) · [TaskbarIdentityTest](https://github.com/freeplane/freeplane/blob/ded00d19ea26fcde45e88f621711f35b3f76c915/freeplane/src/test/java/org/freeplane/main/application/TaskbarIdentityTest.java) · [Issue #3087](https://github.com/freeplane/freeplane/issues/3087)

[Diff #3091](https://github.com/freeplane/freeplane/pull/3091/files) · Reviewed PR head: `ded00d19ea26fcde45e88f621711f35b3f76c915`
