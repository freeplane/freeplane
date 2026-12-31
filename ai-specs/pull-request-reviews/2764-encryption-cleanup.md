# [PR #2764 — Feature/encryption quality improvements](https://github.com/freeplane/freeplane/pull/2764)

**Bug fix, Maintenance · Medium priority** · oyvinrog · [Diff](https://github.com/freeplane/freeplane/pull/2764/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.12.x`

Reviewed PR head: `cfe28cd4da301178894d441b8b46e90c86ae8e15`

**An exception can bypass cleanup.** On both the 1.12.x target and local HEAD, [EncryptionController.decrypt](../../freeplane/src/main/java/org/freeplane/features/encrypt/EncryptionController.java) calls `destroy()` on the two normal exits, not if decryption or setup of the next encrypter throws. This is a resource-lifetime defect, not evidence of a growing heap.

![Resource ownership and test coverage](images/2764-encryption-cleanup.svg)

- **Cleanup · Bug fix · Medium.** The proposed `finally` covers the temporary instance. If installation fails, the new instance is also destroyed. This is useful on exceptional exits and does not change the file format. No new test forces either failure.
- **Legacy result · Maintenance · Low.** The old null-only assertion is still on the target, but local [EncryptionTest](../../freeplane/src/test/java/org/freeplane/features/encrypt/EncryptionTest.java) already covers a non-null result and [EncryptionModelDecryptionTest](../../freeplane/src/test/java/org/freeplane/features/encrypt/EncryptionModelDecryptionTest.java) checks rejection by the model. The proposed inequality assertion proves less.
- **Test removals · Maintenance · Low.** The removals include helper fallback and format checks. Round-trip tests alone do not establish those contracts.

**Recommendation.** The cleanup is worth adopting independently of the test deletions. The author reports passing automated and manual checks; those results do not demonstrate exception cleanup or equivalent coverage on local HEAD.
