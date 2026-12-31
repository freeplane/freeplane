# [PR #3111 — Keep dependencies of formula nodes after cut and paste](https://github.com/freeplane/freeplane/pull/3111)

**Bug fix · High priority** · midichef · [Diff](https://github.com/freeplane/freeplane/pull/3111/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:10+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `e6afd71ea78e29946ad423caec546f5e631d50c0`

**A stale count looks like a valid result.** With formula caching enabled,
cut a node containing `=children.size()` and one child, paste it back into
the same map, then delete its child. The author reports that Freeplane
1.13.5 still shows **1** instead of **0**. Local code permits this failure.
[Evaluate all](../../freeplane_plugin_script/src/main/java/org/freeplane/plugin/script/FormulaUtils.java)
clears the cache, but only helps if someone notices the error.

![Why the same count immediately after paste hides a missing dependency](images/3111-formula-dependencies.svg)

**Why the fix fits.** [Paste](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/MMapClipboardController.java)
creates a new node that can reclaim the old ID.
[FormulaCache](../../freeplane_plugin_script/src/main/java/org/freeplane/plugin/script/FormulaCache.java) looks up results by ID and script, but
[EvaluationDependencies](../../freeplane_plugin_script/src/main/java/org/freeplane/plugin/script/dependencies/EvaluationDependencies.java)
tracks node objects. A cache hit skips registration for the new object.

**Recommendation.** Adopt the identity check. The PR checks both the result
and the recorded accesses against the original node via
`RelatedElements.belongTo`. This preserves same-node cache hits and requires
no setting or file format change. A replacement node now incurs a fresh
evaluation, which is necessary to track its dependencies.

**Verification.** The three proposed tests cover same-node reuse and both
lookups after ID reuse. They simulate replacement rather than cutting and
pasting. The full sequence through child deletion remains unverified;
no local tests or reproduction.
