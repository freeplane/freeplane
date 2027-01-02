# Clear stale status-line links

**Bug fix · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Select linked A, then unlinked B. The local listener writes only non-null links and does nothing on deselection. The old URL can therefore outlive its selection. A short-lived but misleading cue during navigation.

![Select A with a link, then select B — illustration](images/3088-stale-link.svg)

**Proposal and assessment.** The report is supported, but the patch misses the issue’s preservation requirement. It calls `out("")` whenever A has a valid link. FrameController has one status label: intervening save feedback can disappear even when it replaced A’s URL.

**Merge · [PR #3088](https://github.com/freeplane/freeplane/pull/3088) 👎** — The proposed clear can erase an unrelated status message, contrary to issue #3083.

**Verification.** Source review only; no local run. No regression test added. Check A → B with and without a newer message, then A → another linked node.

[Local LinkController](../../freeplane/src/main/java/org/freeplane/features/link/LinkController.java) · PR: [LinkController](https://github.com/freeplane/freeplane/blob/4d543ae8833fc1d1e429d1df4a4ac3bc11ab6bec/freeplane/src/main/java/org/freeplane/features/link/LinkController.java) · [Local status label](../../freeplane/src/main/java/org/freeplane/features/ui/FrameController.java) · [Issue #3083](https://github.com/freeplane/freeplane/issues/3083)

[Diff #3088](https://github.com/freeplane/freeplane/pull/3088/files) · Reviewed PR head: `4d543ae8833fc1d1e429d1df4a4ac3bc11ab6bec`
