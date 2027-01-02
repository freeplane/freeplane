# Task: Cache formula results by node instance

- **Task Identifier:** 2026-12-31-formula-cache
- **Scope:** Separate cache configuration from evaluation, then isolate
  cached results and recorded accesses by node instance and script. Cover
  node text, attributes and script conditions, including map and node
  conditional styles. Exclude changes to how other formulas track lookups
  of missing or reassigned node IDs.
- **Motivation:** [PR #3111](https://github.com/freeplane/freeplane/pull/3111)
  reports a plausible but stale child count after cut and paste. A node ID
  can be reused while the cached result still belongs to the original node.
  Even a node without a formula can have cached conditional style results.
- **Scenario:** With caching enabled, cut a node containing
  `=children.size()` and one child. Paste it back into the same map. It
  still displays 1. Delete its only child: the count must change to 0
  without **Evaluate all formulas**. A conditional style that requires
  children must also stop matching. Two clones under different parents
  must evaluate `=parent.text` independently.
- **Constraints:** Preserve normal invalidation on moves, disabled caching,
  error handling, formula result types and live precedent and dependent
  information. Do not depend on garbage collection for correct results or
  prompt invalidation.
- **Briefing:** The script plugin owns evaluation and dependency tracking.
  The formula plugin listens for map changes and displays relationships.
  Both map and node conditional styles evaluate scripts against the node
  being styled, not the node or map storing the rule.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.script {
    class FormulaCache {
      {static} ~ ENABLE_CACHING: boolean
      {static} ~ getOrThrowCachedResult(\nscriptContext: ScriptContext,\ncomputation: Supplier<Object>\n)\n: Object
      ~ getAccessedValues(\nnode: NodeModel,\nscript: String\n)\n: RelatedElements
      ~ remove(node: NodeModel): void
    }
    class CachedResult {
      ~ returnedValue: Object
      ~ relatedElements: RelatedElements
    }
    package dependencies {
      class RelatedElements {
        - relatedNode: NodeModel
        - relatedElements: Map<Object, NodeModel>
        - relatedMaps: Set<MapModel>
        + getElements(): Collection<Object>
        + getRelatedNodes(): Collection<NodeModel>
        + entrySet(): Set<Entry<Object, NodeModel>>
        + isEmpty(): boolean
      }
      class EvaluationDependencies {
        + accessNode(\naccessingNode: NodeModel,\naccessedNode: NodeModel\n)\n: void
      }
    }
    class ScriptContext
    FormulaCache --> CachedResult : node ID then script
    CachedResult --> RelatedElements : retains nodes and attributes
    ScriptContext --> RelatedElements : records values
    ScriptContext ..> EvaluationDependencies : via FormulaDependencies\nweak node keys and dependents
  }
  @enduml
  ```

  `NodeScript.equals` compares node instances. Clones have distinct
  instances but share the extension container in `SharedNodeData`.
  `FormulaDependencyTracer` and `DependentsSearchStrategy` consume live
  node and attribute references, not just IDs.

  The root README covers documentation access and features, not cache
  internals. No project glossary or matching architecture decision exists.

## Subtask: Make formula caching testable without an application controller

- **Status:** backlog
- **Scope:** Separate the decision to enable caching from result lookup,
  storage and invalidation. Verify cache hits, bypass, cached failures and
  invalidation with isolated automated tests that need no global services.
- **Motivation:** Loading the cache currently requires application state
  even for a test of a single lookup. This makes regression coverage for
  node replacement depend on the controller installed at first use.
- **Constraints:** Preserve the meaning and lifetime of
  `formula_disable_caching`, ID-based lookup and all observable behavior.
  Do not add test-only switches or mock global services.
- **Research:**
  `FormulaCache` reads the current controller at class initialization.
  `FormulaUtilsTest` uses static controller mocks for evaluation;
  `FormulaUtilsValidationTest` checks that validation bypasses caching.
  Neither checks a replacement node or a subsequent dependency change.
- **Analysis:**
  - Verify the configuration refactoring independently so that changes
    in cache behavior can be attributed to the later identity fix.

## Subtask: Isolate cached formulas by node instance with weak references

- **Status:** backlog
- **Scope:** Use node instances for cache lookup, storage and invalidation.
  Stop cache keys and relationship data from keeping otherwise unreachable
  nodes alive. Verify the cut-and-paste scenario, conditional styles, clone
  isolation and live dependency tracing with automated tests.
- **Motivation:** A cache hit for a replacement node skips registration
  of its dependencies. Strong references in the recorded accesses also
  keep the original node reachable even with a weak cache key.
- **Constraints:** Use the isolated cache logic from the first subtask to
  test replacement without application state. Do not traverse a deleted
  subtree just to clear the cache.
- **Research:**

  ```plantuml
  @startuml
  participant MMapClipboardController as Clipboard
  participant FormulaUtils as Formula
  participant FormulaCache as Cache
  participant FormulaUpdateChangeListener as Listener
  participant EvaluationDependencies as Dependencies
  group Original node with one child
    Formula -> Cache : evaluate children.size()
    Cache -> Dependencies : script accesses original node\nvia ScriptContext and FormulaDependencies
    Cache --> Formula : 1
  end
  Clipboard -> Listener : cut: check former parent
  Clipboard -> Clipboard : paste new node with original ID
  Formula -> Cache : same ID and script
  Cache --> Formula : 1 without evaluation
  group Delete the pasted node's only child
    Listener -> Dependencies : find dependents of pasted node\nvia FormulaDependencies
    Dependencies --> Listener : none registered for this instance
    Formula -> Cache : read count again
    Cache --> Formula : stale 1
  end
  @enduml
  ```

  The reported sequence is supported by source inspection, not a local
  reproduction. `ScriptConditionExecution` uses the same cache as formulas.
  A map URL change or **Evaluate all formulas** clears it. Ordinary
  invalidation empties the inner script map but retains the ID.
- **Analysis:**
  - Use a `WeakHashMap` keyed by `NodeModel` with script text as the second
    key so that reuse of a node ID cannot transfer a previous evaluation.
  - Use weak references for owners, related nodes, attributes and maps in
    `RelatedElements` because strong paths through a value defeat weak keys.
    Ignore cleared references when reporting relationships.
  - Keep calculated results strongly referenced so that live cache entries
    retain their values. An arbitrary script result or exception can itself
    retain nodes. This change does not guarantee collection in that case
    or while undo history still retains a node.
