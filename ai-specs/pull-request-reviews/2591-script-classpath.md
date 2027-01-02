# [PR #2591 — Import of Freeplane script globals to script classpath](https://github.com/freeplane/freeplane/pull/2591)

**Behavior change, New functionality, Maintenance · Low priority** · HaaiHenkie · [Diff](https://github.com/freeplane/freeplane/pull/2591/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.12.x`

Reviewed PR head: `25eae3e4a25e4fc51a12a226d9c2943ec502fc65`

**The original configuration question has a working answer.** In [#2499](https://github.com/freeplane/freeplane/issues/2499), an add-on author confirmed that explicitly importing [GroovyStaticImports](../../freeplane_plugin_script/src/main/java/org/freeplane/plugin/script/GroovyStaticImports.java) works outside Freeplane. The installation directory is an instance property of `ConfigProperties`. The unresolved question is whether classpath code should still get implicit imports.

![Groovy script classpath and add-on compilation](images/2591-script-classpath.svg)

- **Imports · Behavior change · Low.** Both 1.12.x and local [GroovyScript](../../freeplane_plugin_script/src/main/java/org/freeplane/plugin/script/GroovyScript.java) import the existing class automatically, although the compiler setup has evolved locally. Removing that import and renaming the class break different clients: unqualified classpath references and explicit imports. Restoring runtime bindings does not resolve static compilation. No compatibility switch is implemented.
- **Globals · New functionality · Low.** Convenient access is useful, but `static final node` captures the selection at class initialization. [ScriptUtils.node()](../../freeplane_plugin_script/src/main/java/org/freeplane/plugin/script/proxy/ScriptUtils.java) reads it per call. The contributor confirms the stale selection in the issue discussion. The proposed `N`, `T` and `V` are instance methods, unavailable through a static import.
- **API map · Maintenance · Low.** A separate classpath branch in [the generator](../../freeplane_plugin_script/scripts/apiGenerator.groovy) would help discovery. The new documentation still shows an obsolete class name in `FreeplaneScriptBaseClass`.

**Recommendation.** Retain the documentation goal, not the submitted API changes. The PR explicitly lists unfinished work and adds no compilation or selection-change tests.
