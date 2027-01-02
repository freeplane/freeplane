# Task: Revert local formatting defined by the assigned style chain

- **Task Identifier:** 2026-12-18-style-chain

- **Scope:** Revert overriding local formatting using the assigned style
  chain and name the methods that collect style chains.

- **Motivation:** Assignment needs to distinguish properties contributed
  by the assigned style chain from properties supplied independently.
  That distinction also matters at the call sites.

- **Scenario:** Two selected nodes have local background colors, bold
  settings and font sizes. Warning defines a red background. A rule on
  Warning applies Emphasis only to the first node. Emphasis defines
  bold. Only the implicit Default style defines font size.

  Assign Warning with **Assign and remove overriding local formatting**.
  Both nodes lose their local background color. Only the first loses
  its local bold setting because only its assigned style chain includes
  Emphasis. Both keep their local font size.

- **Glossary:**
  - Assigned style chain: the assigned style and the styles reached
    recursively through active, matching rules on its style nodes.
    - Match each rule against the node receiving the assignment.
    - The implicit Default style is outside the chain.
  - Overriding local formatting: local values for properties defined
    anywhere in the assigned style chain.
    - A local value counts even when it equals the style value.
    - A definition outside the chain alone does not count.

  ```mermaid
  flowchart TD
    Chain[Assigned style chain] -->|defines which local values count as| Local[Overriding local formatting]
  ```

- **Constraints:** Keep property resolution, conditional style rules,
  selection, node contents, undo and redo, and layout notifications
  intact. Do not change controls, shortcuts or labels.

- **Briefing:** In the `freeplane` module, `MLogicalStyleController`
  handles assignment. Its nested `StyleRemover` listens for changes to
  the explicit style. The extension copiers own the rules for removing
  individual properties under `LogicalStyleKeys.NODE_STYLE`.

## Subtask: Revert overriding local formatting across the assigned style chain
- **Status:** review
- **Scope:** Extend removal of overriding local formatting during style
  assignment to include matching conditional styles of the assigned
  style, recursively. Keep assignment that preserves local formatting
  and removal of all local formatting distinct.

- **Motivation:** Moving a property from a style to an unconditional
  rule on its style node currently changes which local values survive
  assignment, even when both definitions supply the same formatting.

- **Research:**

  ```plantuml
  @startuml
  participant MLogicalStyleController
  participant MapController
  participant StyleRemover
  participant MapStyleModel
  participant ModeController
  MLogicalStyleController -> MapController : explicit style changed or reapplied
  MapController -> StyleRemover : nodeChanged
  StyleRemover -> MapStyleModel : getStyleNode(new style)
  MapStyleModel --> StyleRemover : assigned style node
  StyleRemover -> ModeController : undoableRemoveExtensions(NODE_STYLE, node, assigned style node)
  @enduml
  ```

  The task Address Styles tab and Format panel review findings limits
  overriding local formatting to directly defined properties.
  `AssignStyleAction`, the shared toolbar and Format style box in
  `MUIFactory`, and the Styles tab commands with removal all use this
  listener. The command to remove all local modifications then passes
  the receiving node itself as the removal source.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles {
    class LogicalStyleController {
      + getStyles(\nnode: NodeModel,\noption: StyleOption\n)\n: List<IStyle>
      + add(\nnode: NodeModel,\ncurrentValue: Collection<IStyle>,\nstyle: IStyle,\nsource: StyleAssignmentSource\n)\n: void
    }
    class MapStyleModel {
      + getStyleNode(style: IStyle): NodeModel
    }
    class ConditionalStyleModel {
      + getStyles(node: NodeModel): Collection<IStyle>
    }
  }
  LogicalStyleController --> MapStyleModel : looks up each definition
  LogicalStyleController --> ConditionalStyleModel : checks rules on each style node
  @enduml
  ```

  The full style order includes sources independent of the assignment.
  Expansion from a single style key already follows matching rules
  recursively and stops when the destination set rejects a duplicate.

  `ConditionalStyleModel` skips inactive rules, stops at a matching
  last rule and temporarily disables itself during evaluation.
  `StyleContainsCondition` can request style resolution during a check.
  `LogicalStyleController` clears its cache on node changes.

  `StyleAssignmentTestFixture` connects assignment to real extension
  copiers and undo. `AssignStyleActionTest` covers direct edge and child
  gap properties. `StylesPanelAssignmentTest` checks the row button,
  menu, keyboard and preservation of a map-only property.
  `StylesPanelLocalModificationTest` covers removal of all local values.

  `README.md` links to external documentation but lists no local
  specification for assignment. No project glossary or relevant
  architecture decision was found.

- **Analysis:**
  - Include direct and recursively matched properties so that extracting
    a definition into a matching conditional style preserves removal.
  - Exclude properties supplied only by the implicit Default style,
    receiving node rules, map rules or automatic layout because those
    sources apply independently of the assignment.
  - Use existing condition evaluation per receiving node because the
    same rule can match only part of a selection.
  - Determine all properties after assigning the style and before any
    removal on that node so that removal order cannot change which
    conditions count.

- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features {
    package styles {
      package mindmapmode {
        class "<plain>**±**</plain> MLogicalStyleController" as Assignment {
          + <plain>**=**</plain> setStyle(node: NodeModel, style: IStyle): void
        }
        class "<plain>**±**</plain> StyleRemover" as Removal {
          + <plain>**±**</plain> nodeChanged(event: NodeChangeEvent): void
        }
      }
      class "<plain>**=**</plain> LogicalStyleController" as Resolver {
        + <plain>**=**</plain> add(\nnode: NodeModel,\ncurrentValue: Collection<IStyle>,\nstyle: IStyle,\nsource: StyleAssignmentSource\n)\n: void
      }
      class "<plain>**=**</plain> MapStyleModel" as Definitions {
        + <plain>**=**</plain> getStyleNode(style: IStyle): NodeModel
      }
    }
    package mode {
      class "<plain>**=**</plain> ModeController" as Mode {
        + <plain>**=**</plain> undoableRemoveExtensions(\nkey: Object,\nfrom: NodeModel,\nwhich: NodeModel\n)\n: void
      }
    }
  }
  Resolver <|-- Assignment
  Assignment *-- Removal : registers
  Removal --> Resolver : assigned style chain
  Removal --> Definitions : style nodes
  Removal --> Mode : overriding local formatting
  @enduml
  ```

  ```plantuml
  @startuml
  participant StyleRemover
  participant LogicalStyleController
  participant ConditionalStyleModel
  participant ModeController
  group Explicit style already assigned or reapplied
    StyleRemover -> LogicalStyleController : expand only the assigned style for this node
    loop Each reached style node with rules
      LogicalStyleController -> ConditionalStyleModel : getStyles(receiving node)
      ConditionalStyleModel --> LogicalStyleController : active matches in rule order
    end
    LogicalStyleController --> StyleRemover : assigned style chain complete
  end
  group One layout change check
    loop Each distinct existing style node in the chain
      StyleRemover -> ModeController : remove overriding local formatting\nusing this style node
    end
  end
  @enduml
  ```

  Apply the same rule to the Style menu and shortcuts, toolbar style
  selection, Format style selector, Styles tab **Apply style**,
  **Assign and remove overriding local formatting** and Shift+Enter.
  Preserve local formatting on preview click and Enter. **Apply style
  and remove local modifications** still clears all local formatting.

  Keep the existing listener guards, including preservation, undo/redo
  and a missing assigned style node. For each receiving node, pass an
  empty `LinkedHashSet<IStyle>`, the new style key and a null source to
  the existing expansion. Do not start from the node's full style order.
  Stop at already visited keys and skip missing definitions. Include
  Default when explicitly assigned or reached by a matching rule, not
  merely because it supplies defaults.

  Finish collecting the style nodes before clearing any values. Their
  direct definitions together determine all properties to revert. Use
  the existing undoable `NODE_STYLE` removal for each, without merging
  definitions or reevaluating conditions to decide later removals.
  Keep all other local values. One undo restores the assignment and all
  removed values; redo restores the result for the whole selection.

  - **Living documents:** None affected

- **Test specification:**
  - **Automated tests:**
    - **±** `AssignStyleActionTest`
      - **+** `clearsOnlyPropertiesInEachNodesAssignedStyleChain`:
        assign Warning through the action to the two nodes in Scenario.
        Assert the explicit style and the stored local values on both,
        including a local bold setting equal to Emphasis. Also keep
        local properties supplied only by receiving node rules, map
        rules and automatic layout. Undo once and redo once; check both
        assignments and all local values after each operation.
      - **+** `resolvesNestedRulesBeforeClearingAnyLocalValue`:
        assign a style defining background color. Its unconditional
        style defines bold. A rule there matches only when the new
        explicit style and both original local values are present.
        Check that the local background, bold and the nested rule's
        text color are all cleared. Keep a local value from a rule
        matching only after removal.
      - **+** `reapplyingAStyleClearsOverridesDespiteACycle`:
        reapply a style with two paths to one style and a cycle back
        to the assigned style. Check that the shared style's override
        clears and undo restores it. Keep values defined only by an
        inactive rule or a rule after a matching last rule.
      - **+** `explicitlyAssigningDefaultClearsItsLocalOverrides`:
        assign Default itself and check that its font size clears a
        local font size while an unrelated local value remains.
      - **+** `aMatchingRuleCanIncludeDefaultInTheAssignedStyleChain`:
        a rule includes Default for one of two nodes. Check that only
        that node loses its local font size.
      - **+** `toolbarSelectionClearsMatchingConditionalOverrides`:
        change the selection in the actual toolbar style box on the
        event dispatch thread. Check the assigned style, removal of a
        matching rule's local override and retention of an unrelated
        local value.
    - **±** `StylesPanelAssignmentTest`
      - **±** `applyStyleClearsTheSameLocalValuesAsTheAssignmentButton`:
        add a property supplied only by a matching rule and check it
        clears through both the row button and menu. Retain the direct
        property and unrelated local value checks.
      - **±** `shiftEnterAssignsAndRemovesOverridingLocalFormatting`:
        include a matching conditional style and check removal of its
        local override alongside the existing keyboard assertions.
      - **±** `clickingPreviewAssignsTheRowsStyleAndKeepsLocalFormatting`:
        include a matching conditional style defining the local edge
        line type and verify preservation through assignment and redo.
      - **=** `movesKeyboardFocusWithoutSelectingAndAssignsOnEnter`:
        Enter assigns the focused style and preserves local edge color.
    - **=** `StylesPanelLocalModificationTest`
      - **=** `appliesStyleAndClearsEachSelectedNodesOwnLocalValues`:
        the separate menu command clears even unrelated local values
        on selected nodes, preserves contents and supports undo.

## Subtask: Name the methods that collect style chains
- **Status:** review
- **Scope:** Rename the style chain methods and their parameters in
  `LogicalStyleController` and update their callers. Keep the behavior
  of the first subtask unchanged.
- **Motivation:** The current names do not distinguish expanding a
  supplied style from resolving the full style order of a node.
- **Constraints:** Keep this refactoring in a separate commit. Preserve
  method visibility, parameter order, return types and style order.
  Keep `getStyles` unchanged.

- **Briefing:** The shared assignment flow is described in the first
  subtask. `LogicalStyleController` also collects styles for automatic
  layout and for the Format panel's conditional style lists.

- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles {
    class LogicalStyleController {
      # getResursively(\nnode: NodeModel,\ncollection: Collection<IStyle>\n)\n: Collection<IStyle>
      # addAll(\nnode: NodeModel,\nstyleModel: MapStyleModel,\ncurrentValue: Collection<IStyle>,\ncollection: Collection<IStyle>,\nsource: StyleAssignmentSource\n)\n: void
      + add(\nnode: NodeModel,\ncurrentValue: Collection<IStyle>,\nstyle: IStyle,\nsource: StyleAssignmentSource\n)\n: void
      # add(\nnode: NodeModel,\nstyleModel: MapStyleModel,\ncurrentValue: Collection<IStyle>,\nstyleKey: IStyle,\nsource: StyleAssignmentSource\n)\n: void
      - addConditionalStyles(\nnode: NodeModel,\nstyleModel: MapStyleModel,\ncurrentValue: Collection<IStyle>,\nstyleNode: NodeModel,\nsource: StyleAssignmentSource\n)\n: void
    }
    class AutomaticLayoutController
    package mindmapmode {
      class MLogicalStyleController
      class StyleRemover {
        + nodeChanged(event: NodeChangeEvent): void
      }
    }
  }
  MLogicalStyleController --|> LogicalStyleController
  MLogicalStyleController *-- StyleRemover : registers
  StyleRemover --> LogicalStyleController : assigned style chain
  AutomaticLayoutController --> LogicalStyleController : automatic level
  @enduml
  ```

  The two single-style overloads share one recursive implementation.
  The collection-returning method creates a fresh ordered set for
  `getConditionalMapStyles` and `getConditionalNodeStyles`. The latter
  removes the explicitly assigned style from the result.

  `freeplane/build.gradle` lists the styles package in `bundleExports`;
  the root build uses it for the OSGi `Export-Package` header.
  External callers and subclasses can therefore depend on these names.
  No such dependency outside the repository was verified.

  The assignment tests cover nested rules, cycles and assignment
  sources. No direct tests of the two conditional style lists were
  found. The first subtask's README, glossary and architecture decision
  findings also apply here.

- **Analysis:**
  - Name the operations after the style chains they collect so that
    callers can distinguish them from full style resolution.
  - Keep the refactoring separate so that the behavior change can be
    reviewed without the renames.

- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles {
    class "<plain>**±**</plain> LogicalStyleController" as LogicalStyleController {
      # <plain>**±**</plain> collectStyleChains(\nnode: NodeModel,\nstyles: Collection<IStyle>\n)\n: Collection<IStyle>
      # <plain>**±**</plain> addStyleChains(\nnode: NodeModel,\nstyleModel: MapStyleModel,\ncollectedStyles: Collection<IStyle>,\nstyles: Collection<IStyle>,\nassignmentSource: StyleAssignmentSource\n)\n: void
      + <plain>**±**</plain> addStyleChain(\nnode: NodeModel,\ncollectedStyles: Collection<IStyle>,\nstyle: IStyle,\nassignmentSource: StyleAssignmentSource\n)\n: void
      # <plain>**±**</plain> addStyleChain(\nnode: NodeModel,\nstyleModel: MapStyleModel,\ncollectedStyles: Collection<IStyle>,\nstyle: IStyle,\nassignmentSource: StyleAssignmentSource\n)\n: void
      - <plain>**±**</plain> addMatchingConditionalStyleChains(\nnode: NodeModel,\nstyleModel: MapStyleModel,\ncollectedStyles: Collection<IStyle>,\nstyleNode: NodeModel,\nassignmentSource: StyleAssignmentSource\n)\n: void
    }
    class "<plain>**±**</plain> AutomaticLayoutController" as AutomaticLayoutController
    package mindmapmode {
      class "<plain>**±**</plain> MLogicalStyleController" as MLogicalStyleController
      class "<plain>**±**</plain> StyleRemover" as StyleRemover {
        + <plain>**±**</plain> nodeChanged(event: NodeChangeEvent): void
      }
    }
  }
  MLogicalStyleController --|> LogicalStyleController
  MLogicalStyleController *-- StyleRemover : registers
  StyleRemover --> LogicalStyleController : assigned style chain
  AutomaticLayoutController --> LogicalStyleController : automatic level
  @enduml
  ```

  Rename the same methods in place. The singular operation expands one
  starting style. The plural operation expands each supplied style into
  the same collection. The conditional operation follows matching rules
  on the style node. The collection-returning operation starts with a
  fresh ordered set. Preserve rule order, duplicate handling, recursion
  guards, assignment sources and cache invalidation.

  Update all calls, including the node, map and Default style handlers,
  both conditional style lists, automatic layout and assignment with
  revert. Use `explicitStyle` for the local explicit style where the new
  parameter name `style` would conflict. In the removal listener use
  `style` for the assigned style and `chainStyle` for the loop element.

  Do not retain forwarding methods. External code calling or overriding
  renamed public or protected methods must update those references and
  rebuild. No changes to the OSGi exports or the `freeplane_api` module.

  - **Living documents:** None affected

- **Test specification:**
  - **Automated tests:**
    - **+** `LogicalStyleControllerTest`
      - **+** `conditionalStyleListsKeepTheirOwnOrderWithoutDuplicates`:
        use the existing style preview fixture. Give the explicit style,
        a node rule and a map rule a shared nested style. Check the
        exact node and map lists, including first occurrence order, no
        duplicate styles and exclusion of the explicit style from the
        node list. Check each list again after reading the other.
    - **=** `AssignStyleActionTest`
      - **=** `clearsOnlyPropertiesInEachNodesAssignedStyleChain`:
        preserve the assignment and removal results for each node,
        including undo and redo.
      - **=** `resolvesNestedRulesBeforeClearingAnyLocalValue`:
        preserve the timing of nested rule evaluation.
      - **=** `reapplyingAStyleClearsOverridesDespiteACycle`:
        preserve cycle handling and the inactive and last rule checks.
    - **=** `StylesPanelAssignmentTest`
      - **=** `showsAllFourAssignmentSourcesWithoutSelectingOtherRows`:
        preserve the explicit, node, map and automatic level sources.
      - **=** `keepsFirstAssignmentSourceWhenLaterRulesAddTheSameStyle`:
        retain the first source when rules reach the same style.
