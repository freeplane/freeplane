# Task: Address Styles tab and Format panel review findings

- **Ticket:** [#3034](https://github.com/freeplane/freeplane/issues/3034)
- **Scope:** Address the Styles tab and Format review findings in
  [PR #3074](https://github.com/freeplane/freeplane/pull/3074) at `1e178d128c`
  and the confirmed Styles tab icon, preview font, preview background,
  and rectangle color behavior. Cover style assignment, including removal
  of local Edge line type and child gaps, local modifications, style
  selection, style and template updates, collapsible sections, and
  clearing Edge color from the Default style.
- **Motivation:** The Styles tab preview should show what the style
  defines and what local formatting it would leave in place. Its
  commands must affect the nodes, styles, and templates they describe.
- **Constraints:** Do not add the Edge position control, map-format change,
  or map edge rendering changes in this task. Keep the local modifications
  badge and restore actions shared by Styles and Format, independent of
  Edge position. Plan and approve all ten subtasks together. Implement
  and run the targeted tests for each on
  `feature/styles-pane-without-edge-position` before proceeding to the
  next; run `:freeplane:test` after all ten subtasks. Commit each subtask
  separately with its implementation, tests, and changes to this task
  file. Leave the Edge position task untracked and unstaged. Run
  `format_translation` after translation edits and `git diff --check`
  before review.
- **Briefing:** The `freeplane` module contains the Swing panels and
  style controllers. Tests use JUnit 4. The English UI strings are in
  `freeplane/src/viewer/resources/translations/Resources_en.properties`.
- **Research:** `README.md` describes the app and links to the separate
  user documentation; it does not specify these panel behaviors. No
  project glossary or living-document list was found in the repository.
  The existing Styles tab and Format panel code and tests are the sources
  for the starting behavior and terms below.

## Subtask: Resolve Styles tab previews from the style and the selected node
- **Status:** review
- **Scope:** Resolve each previewed property independently: use the
  previewed style's directly defined value first, then the primary
  selected node's local value, then the remaining styles. Use that order
  for the Font family, Font size, Bold, Italic, Underline, Strikethrough,
  text color, node background, cloud, node shape, border, and edge
  properties shown in the Styles tab preview. Evaluate conditional rules
  against the current assignment. Account for ancestor clouds, the map
  background, and translucency. Do not use the panel background behind
  the preview text. Size each row to fit the resolved font vertically.
  Leave section headings, shortcut text, the Format style selector, and
  function-key previews unchanged. Do not add properties to the preview.
- **Motivation:** The Styles tab shows the font family, Bold, Italic, and
  text color, but uses the list's font size and drops Underline and
  Strikethrough. A style with no opaque node background can be hard to
  read in the Styles tab even when its text color is legible on the map.
  A single precedence order makes it clear which local formatting the
  previewed style would override.
- **Scenario:** A style defines Bold and a translucent blue background
  but defines neither Font size nor cloud. The primary selected node has
  a local Font size, a local yellow background, and a local cloud. The
  preview shows Bold at the node's local Font size, with blue over the
  local cloud. A style without a background keeps the local yellow
  background in its preview.
- **Constraints:** Preview without changing the map. This subtask does not
  depend on Edge position or change how styles are assigned.
- **Briefing:** The Styles tab paints style rows from `StyleLook`. Format
  and the function-key buttons also use that representation but keep
  their own font sizing.
- **Research:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleLookReader
  participant NodeStyleController
  participant StyleLookPainter
  StylesPanel -> StyleLookReader : read(map, style)
  StyleLookReader -> NodeStyleController : read the style node's font and colors
  StylesPanel -> StyleLookPainter : fontFor(look, list font)
  StyleLookPainter --> StylesPanel : family and bold/italic at list font size
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles {
    class LogicalStyleController {
      + getStyles(NodeModel, StyleOption): List<IStyle>
    }
    enum "LogicalStyleController.StyleOption" as StyleOption {
      FOR_SELECTED_NODE
      FOR_UNSELECTED_NODE
      STYLES_ONLY
    }
    LogicalStyleController +-- StyleOption
    package mindmapmode.stylespane {
      class StyleLookReader {
        + read(MapModel, IStyle): StyleLook
      }
      class StyleLook {
        + fontFamily: String
        + bold: boolean
        + italic: boolean
      }
      StyleLookReader --> StyleLook : builds
    }
  }
  @enduml
  ```

  `StyleLookPainterTest` checks backgrounds, shape outlines and the
  list-size font contract that other consumers still rely on.
  `NodeView.getBlendedBackgroundColor()` blends translucent clouds over
  ancestor clouds and the map. `StyleLookReader.read` is also used by
  `StyleComboBoxRenderer` and `AssignStyleAction` for the function keys.
  The node, cloud, and edge property handlers use the style order from
  `LogicalStyleController`. Adding the `StyleNode` introduces the
  node's local values, then expands its explicit and conditional styles.
  `StyleCondition` and `StyleContainsCondition` use the normal order
  when evaluating a conditional rule.
  `NodeStyleController.getStyleFont` reads each font attribute separately,
  but it can stop before it finds Strikethrough, and `createFont` can
  return the base font when only Strikethrough is defined.
  `EdgeController` can skip Default and automatic level style colors
  when automatic edge coloring is enabled. The preview already draws
  Edge style, width, dash, and color, and border color and width. Its
  border width can follow the edge width; it does not draw border dash.
- **Analysis:**
  - Use the previewed style's directly defined value first for each
    previewed property, then the local value, then the remaining styles,
    so the preview shows what the style defines and keeps the local
    values that **assign and remove overriding local formatting** would
    keep. Apply this order to each font attribute, not to the font as a
    whole.
  - Evaluate conditional rules against the current assignment so the
    preview does not need to simulate assignment. When assignment would
    change which conditional rules match, the preview can differ.
- **Design:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleLookReader
  participant LogicalStyleController
  participant NodeStyleController
  participant CloudController
  participant EdgeController
  StylesPanel -> StyleLookReader : readPreview(map, style, node)
  StyleLookReader -> LogicalStyleController : withStylesForPreview(node, style, read)
  LogicalStyleController -> LogicalStyleController : build order using current conditional matches
  group read using FOR_PREVIEW
    LogicalStyleController -> StyleLookReader : read
    StyleLookReader -> NodeStyleController : font, colors, shape and border
    StyleLookReader -> CloudController : node cloud
    StyleLookReader -> EdgeController : edge color, width, dash and style
  end
  LogicalStyleController -> LogicalStyleController : discard preview order
  StyleLookReader -> CloudController : ancestor clouds using FOR_UNSELECTED_NODE
  StyleLookReader --> StylesPanel : resolved preview look
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles {
    class "<plain>**±**</plain> LogicalStyleController" as LogicalStyleController {
      + <plain>**±**</plain> getStyles(NodeModel, StyleOption): List<IStyle>
      + <plain>**+**</plain> <T> withStylesForPreview(NodeModel, IStyle, Supplier<T>): T
    }
    enum "<plain>**±**</plain> LogicalStyleController.StyleOption" as StyleOption {
      <plain>**=**</plain> FOR_SELECTED_NODE
      <plain>**=**</plain> FOR_UNSELECTED_NODE
      <plain>**=**</plain> STYLES_ONLY
      <plain>**+**</plain> FOR_PREVIEW
    }
    LogicalStyleController +-- StyleOption
    package mindmapmode.stylespane {
      class "<plain>**±**</plain> StyleLookReader" as StyleLookReader {
        + <plain>**=**</plain> read(MapModel, IStyle): StyleLook
        + <plain>**+**</plain> readPreview(MapModel, IStyle, NodeModel): StyleLook
      }
      class "<plain>**±**</plain> StyleLook" as StyleLook {
        + <plain>**+**</plain> font: Font
        + <plain>**-**</plain> fontFamily: String
        + <plain>**-**</plain> bold: boolean
        + <plain>**-**</plain> italic: boolean
      }
      StyleLookReader --> StyleLook : builds
    }
    StyleLookReader --> LogicalStyleController : reads with the preview order
  }
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features {
    package styles {
      class "<plain>**±**</plain> LogicalStyleController" as LogicalStyleController {
        + <plain>**+**</plain> isPreviewedStyle(NodeModel, IStyle): boolean
      }
    }
    package nodestyle {
      class "<plain>**±**</plain> NodeStyleController" as NodeStyleController
    }
    package edge {
      class "<plain>**±**</plain> EdgeController" as EdgeController
    }
    NodeStyleController --> LogicalStyleController : reads style order
    EdgeController --> LogicalStyleController : checks previewed style
  }
  @enduml
  ```

  Share the existing property lookups for font, colors, shape, border,
  cloud, and edge. Build the preview order by placing the previewed
  style and the selected node's `StyleNode` first, in that order. Then
  expand the previewed style's conditional styles and the node's
  conditional styles, followed by the normal map conditional,
  automatic-level, and Default style handlers. Skip expansion of the
  node's old explicit assignment; it may still contribute through
  another applicable source. Evaluate the rules before installing the
  preview order, using the original node and its unchanged assignment.

  `withStylesForPreview` passes the order to lookups for the selected
  node during its synchronous callback, in thread-local state restored
  in `finally`. Only `FOR_PREVIEW` reads can use this order. A
  `FOR_PREVIEW` read for a different node, including an ancestor that
  supplies an edge value, uses the normal `FOR_UNSELECTED_NODE` order.
  Do not change the map, fire change events, or use the preview order
  as the node's normal cached style order.

  A defined `false` font attribute or translucent color takes
  precedence just like any other defined value. In the preview font
  lookup, continue across styles until Strikethrough has also been
  resolved, and apply it even when it is the only defined attribute.
  Preserve non-preview font behavior. Preserve the edge color lookup
  rules for the remaining styles and the existing `EdgeController`
  fallback when no color is specified. Under `FOR_PREVIEW`, do not
  suppress the previewed style's directly defined edge color when the
  previewed style is Default or an automatic level style. Keep standard
  map edge color resolution unchanged. Resolve the border width's
  match-edge setting before choosing the drawn width. Keep the existing
  preview shape substitutions and edge and border painters. Do not
  add border dash, Edge position, or other undrawn properties.

  Blend from the map background through the outermost to innermost
  ancestor clouds, the resolved node cloud, and the resolved node
  background, using `ColorUtils`. A translucent value does not fall
  back to a different value for the same property. With a map but no
  selected node, read the style node with `FOR_PREVIEW` and no scoped
  style order, so its definition supplies the full font. Layer its
  directly defined cloud and background over the map background. With
  no map there are no style rows.

  Use the same resolved font for painting and measuring a style row.
  Invalidate the list's cached row sizes when the primary selected node
  or formatting changes so both taller and shorter rows are measured
  again. Headings and shortcut text still use the panel font. Keep the
  definition-only `read` for the Format selector and function keys;
  their `StyleLookPainter.fontFor(StyleLook, Font)` still derives
  family, bold, and italic at the supplied base size.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `StylesPanelPreviewTest`
      - **+** `paintsTheFullStyleFontAndFitsTheRow`: render a style with
        explicit family, size, Bold, Italic, Underline, Strikethrough,
        and text color; assert the text attributes and unclipped row
        height. Headings and shortcuts still use the panel font.
      - **+** `resolvesFontAttributesIndependently`: use a style with
        Bold set explicitly to false, a selected node with a local
        Font size and Bold enabled, and Strikethrough from a remaining
        style. Assert the explicit false, local size, and fallback
        Strikethrough. Also exercise a style defining only Strikethrough.
      - **+** `remeasuresRowsWhenTheSelectedNodesFontSizeChanges`: preview
        a style without Font size, select a node with a larger local
        Font size, then clear it. Assert the row grows and shrinks.
      - **+** `usesDirectStyleValuesBeforeLocalValuesForBackgroundAndCloud`:
        render cases where both values are present, where the previewed
        style defines only a node background, and where it defines only
        a cloud. Assert the independently resolved layers, including a
        translucent background, a translucent cloud and ancestor clouds.
      - **+** `resolvesEachDrawnShapeBorderAndEdgeProperty`: render a row
        with a directly defined shape and Edge dash, a local border
        color and Edge width, and Edge style from a remaining style.
        Verify the preview uses each value, and that border width
        follows the resolved edge width when set to match it.
      - **+** `showsDirectStyleEdgeColorWithAutomaticEdgeColorEnabled`:
        preview a style whose direct color is normally suppressed by
        automatic edge coloring. The preview uses its color and the
        selected node's normal edge color does not change.
      - **+** `evaluatesFallbackRulesAgainstTheCurrentAssignment`:
        use a conditional rule keyed to the current assignment. Assert
        that the rule supplies values when the previewed style and local
        formatting leave them unset, but that a value from the old
        explicit style alone does not carry over. Assert that the map,
        selected node, and normal style resolution are unchanged.
      - **+** `usesTheMapBackgroundWhenNoNodeIsSelected`: render the
        directly defined cloud and background over the map background,
        not the panel background.
    - **+** `LogicalStyleControllerPreviewTest`
      - **+** `usesThePreviewOrderOnlyForPreviewReadsOfTheSelectedNode`:
        inside the callback, a preview read of the selected node uses
        the preview order, a normal read uses its actual assignment,
        and a preview read of an ancestor uses its normal order.
      - **+** `clearsThePreviewOrderWhenTheReadFails`: throw during the
        callback and verify that a subsequent lookup uses the normal
        order and that a later preview can use a different style.
    - **±** `StyleLookPainterTest`
      - **±** `derivesFontFromStyleKeepingBaseSize`: keep this expectation
        with the new `StyleLook` font representation; other consumers
        retain the base size and do not gain Underline or Strikethrough.
      - **±** `fillsShapeWithBackgroundColor`: keep the existing shape
        fill assertion after updating the `StyleLook` fixture.
      - **±** `leavesRoundedCornersTransparent`: keep its corner alpha
        assertion after updating the fixture.
      - **±** `rectangleFillsCorners`: keep its rectangular fill assertion.
      - **±** `drawsBorderAroundShape`: keep its border assertion.
      - **±** `forkOnlyUnderlinesWithBorderColor`: keep its underline assertion.
      - **±** `unfilledShapeWithoutBorderPaintsNothing`: keep its alpha assertion.
      - **±** `forkUnderlineFollowsBorderWidth`: keep its geometry assertion.
      - **±** `limitsPaintedBorderWidth`: keep its upper- and lower-bound assertions.

## Subtask: Preserve local Edge line type and child gaps not defined by the assigned style
- **Status:** review
- **Scope:** Fix the existing removal of overriding local formatting
  during style assignment. Clear a local Edge line type or child gap
  only when the assigned style directly defines that property. Apply the
  fixes to all callers of the existing removal, not just the Styles tab.
- **Motivation:** Assigning a style can discard a local Edge line type or
  child gap that the style does not define, or keep a local horizontal
  gap that the style does define.
- **Constraints:** Put the fixes and their regression tests in one
  separate commit before implementing the assignment buttons. Keep the
  two-argument removal methods, undo, and layout notifications unchanged.
- **Briefing:** `MLogicalStyleController` owns explicit style assignment;
  `ModeController` owns undoable updates to node extensions.
- **Research:**
  ```plantuml
  @startuml
  participant MLogicalStyleController
  participant StyleRemover
  participant ModeController
  participant IExtensionCopier
  MLogicalStyleController -> StyleRemover : LogicalStyleModel change
  StyleRemover -> ModeController : undoableRemoveExtensions(NODE_STYLE, node, styleNode)
  ModeController -> IExtensionCopier : remove(NODE_STYLE, node, styleNode)
  @enduml
  ```

  The Style menu and style shortcuts use `AssignStyleAction`; the Format
  selector and the Styles tab **Apply style** also reach `setStyle` and
  `StyleRemover`. `MEdgeController.ExtensionCopier` drops the local Edge
  line type when it rebuilds the edge, even if the style does not define
  Edge line type. `MLocationController.StyleCopier` clears both gaps if
  the style defines a vertical gap and ignores a horizontal gap defined
  alone.
- **Analysis:**
  - Fix the existing removal of overriding local formatting for all
    callers, so that assigning the same style with removal clears the
    same local values regardless of the command used.
- **Design:**
  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features {
    package mode {
      class "<plain>**=**</plain> ModeController" as ModeController {
        + <plain>**=**</plain> undoableRemoveExtensions(Object, NodeModel, NodeModel): void
      }
    }
    package map {
      interface "<plain>**=**</plain> IExtensionCopier" as IExtensionCopier {
        + <plain>**=**</plain> remove(Object, NodeModel, NodeModel): void
      }
    }
    package edge.mindmapmode {
      class "<plain>**±**</plain> MEdgeController.ExtensionCopier" as EdgeCopier {
        + <plain>**±**</plain> remove(Object, NodeModel, NodeModel): void
      }
    }
    package nodelocation.mindmapmode {
      class "<plain>**±**</plain> MLocationController.StyleCopier" as LocationCopier {
        + <plain>**±**</plain> remove(Object, NodeModel, NodeModel): void
      }
    }
    ModeController --> IExtensionCopier : remove overriding local formatting
    IExtensionCopier <|.. EdgeCopier
    IExtensionCopier <|.. LocationCopier
  }
  @enduml
  ```

  Correct `MEdgeController.ExtensionCopier.remove` to preserve the local
  Edge line type unless the style defines it, and keep the independent
  color, style, and explicit width checks. Correct
  `MLocationController.StyleCopier.remove` to clear the local horizontal
  and vertical gaps independently, only when the corresponding style
  value is defined. Keep other local values and the node's contents.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `AssignStyleActionTest`
      - **+** `assigningThroughTheStyleMenuClearsOnlyDefinedEdgeValues`:
        invoke the action used by the Style menu with a style defining
        Edge color but not Edge line type, then with a style defining
        Edge line type. Verify that only the defined local values are
        removed in each case.
      - **+** `assigningThroughTheStyleMenuClearsEachDefinedChildGap`:
        invoke the action with a style defining only each gap in turn.
        In each case assert that the defined gap is cleared and the
        other local gap is retained.

## Subtask: Assign styles from their rows in the Styles tab
- **Status:** review
- **Scope:** Click a style preview to assign it and keep local formatting.
  Each style row has one small **Assign and remove** button beside its
  menu arrow. It assigns that row's style and removes overriding local
  formatting. Do not put assignment buttons above the list.
- **Motivation:** Clicking a preview should apply the visible style without
  clearing local formatting. A separate button makes removal deliberate.
- **Scenario:** The list selection and rectangle mark the primary node's
  current style. Clicking another preview explicitly assigns that style to
  the selected nodes and keeps their local formatting. The row button can
  assign the same style and remove overriding local formatting. Arrow keys
  move focus without changing the map or the list selection. Enter assigns
  the focused style; Shift+Enter assigns it and removes overriding local
  formatting. **Edit styles** opens on the current style; **Edit** in a row
  menu opens on that row's style.
- **Glossary:**
  - Overriding local formatting: local values for properties defined
    directly in the style being assigned.
    - A local value counts even when it equals the style's value.
    - A property defined only by another style does not count.

  ```mermaid
  flowchart LR
    Style[Style being assigned] -->|defines which properties count as| Local[Overriding local formatting]
    Button[Assign and remove] -->|clears| Local
  ```

- **Constraints:** Reuse the removal behavior from Preserve local Edge
  line type and child gaps not defined by the assigned style. Do not
  change existing row menu assignment commands or map shortcuts.
  **Apply style and remove local modifications** remains a separate menu
  command that clears all local modifications. Keep the row menu arrow,
  the local modifications badge, and the style accelerator labels.
- **Briefing:** `StylesPanel` handles row interaction, `StyleRowLayout`
  places the row targets, `MLogicalStyleController` controls explicit
  assignment, and `EditStylesAction` opens the style editor.
- **Research:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant MLogicalStyleController
  participant StyleRemover
  participant ModeController
  participant EditStylesAction
  StylesPanel -> MLogicalStyleController : setStyle(style) on row press
  MLogicalStyleController -> StyleRemover : LogicalStyleModel change
  StyleRemover -> ModeController : undoableRemoveExtensions(NODE_STYLE, node, styleNode)
  StylesPanel -> EditStylesAction : open from Edit styles without a style
  StylesPanel -> EditStylesAction : edit(style) from the pencil or row menu
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package features {
      package styles.mindmapmode {
        class MLogicalStyleController {
          + setStyle(IStyle): void
          + setStyle(NodeModel, IStyle): void
        }
        package stylespane {
          class StylesPanel
          class StyleRowLayout {
            ~ edit: Rectangle
            {static} ~ EDIT_GAP: int
          }
          enum "StyleRowLayout.Target" as Target {
            STYLE
            EDIT
            MENU
          }
          StylesPanel --> StyleRowLayout : resolves row target
          StyleRowLayout +-- Target
        }
      }
      package mode {
        class ModeController {
          + undoableRemoveExtensions(Object, NodeModel, NodeModel): void
        }
      }
      package map {
        interface IExtensionCopier {
          + remove(Object, NodeModel, NodeModel): void
        }
      }
      MLogicalStyleController --> ModeController : undoable style updates
      ModeController --> IExtensionCopier : extension removal
    }
    package main.mindmapmode.stylemode {
      class EditStylesAction {
        + edit(IStyle): void
      }
    }
    StylesPanel --> EditStylesAction : opens the style editor
  }
  @enduml
  ```

  `StyleRowLayoutTest` covers the pencil target and row bounds.
  The map binds Shift+Enter to `NewPreviousSiblingAction` in
  `mindmapmodemenu.xml`. The repository documentation check is recorded
  at task level.
- **Analysis:**
  - Assign directly from the preview, keeping local formatting; use one
    small button in the pencil's position for assignment with removal.
    The row supplies the style, so no separate list selection is needed.
  - Keep the selection and rectangle on the primary node's current
    style. Show **Explicit** or **Conditional** so assigning the same
    style explicitly is visible even if the rectangle does not move.
  - Arrow keys move focus only; Enter and Shift+Enter run the two
    assignment actions on the focused row only when the list owns focus.
  - **Edit styles** opens the current style; **Edit** in the row menu
    opens that row's style so editing does not require assigning it.
  - Use the front palette from the Styles tab icon. The rounded outline
    uses the accent color; the neutral Revert glyph is centered on its
    lower-right curve so it reads as part of the same icon.
- **Design:**
  ```plantuml
  @startuml
  actor User
  participant StylesPanel
  participant MLogicalStyleController
  participant StyleRemover
  participant ModeController
  participant EditStylesAction
  User -> StylesPanel : Up or Down while the Styles list has focus
  StylesPanel --> User : move focus only
  alt click preview or press Enter
    User -> StylesPanel : assign the row's style and keep local formatting
    StylesPanel -> MLogicalStyleController : assignStyle(style, false)
  else click Assign and remove or press Shift+Enter
    User -> StylesPanel : assign the row's style and remove overriding local formatting
    StylesPanel -> MLogicalStyleController : assignStyle(style, true)
    MLogicalStyleController -> StyleRemover : LogicalStyleModel change
    StyleRemover -> ModeController : undoableRemoveExtensions(NODE_STYLE, node, styleNode)
  end
  StylesPanel --> User : selection and rectangle show the primary node's current style
  User -> StylesPanel : Edit styles or row menu Edit
  StylesPanel -> EditStylesAction : edit(current style or row's style)
  @enduml
  ```

  Click a preview to assign its style explicitly to all selected nodes.
  Click the row button to make the same assignment and remove overriding
  local formatting from each selected node. The same operations apply
  when a node already uses that style. With no selected map node, the
  button is disabled and neither a preview click nor an assignment key
  changes the map. Headings, separators, the badge, and the menu arrow
  are not assignment targets.

  Recompute selection and the rectangle from the primary node's first
  style on map selection, map changes, and style changes, including when
  that style changes without a new primary node. Clear selection if
  there is no primary node or no row for its first style. Mark the
  primary node's current style **Explicit** when explicitly assigned
  and **Conditional** when first supplied by an applicable conditional
  rule. Automatic or Default fallback shows neither label.

  On focus entering the list, start on the current style row or, if
  absent, the first style row. Up and Down move keyboard focus to the
  preceding or following style row, skip headings and separators, and
  scroll the focused row into view. Show keyboard focus separately
  from selection only while the list has focus. Enter and Shift+Enter
  act on the focused row, not the current style row. Neither the
  navigation nor the assignment keys change bindings outside the list.
  Existing map and style shortcuts are unchanged.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package features.styles.mindmapmode {
      class "<plain>**±**</plain> MLogicalStyleController" as MLogicalStyleController {
        + <plain>**=**</plain> setStyle(IStyle): void
        + <plain>**±**</plain> setStyle(NodeModel, IStyle): void
        + <plain>**+**</plain> assignStyle(IStyle, boolean): void
      }
      package stylespane {
        class "<plain>**±**</plain> StylesPanel" as StylesPanel
        class "<plain>**±**</plain> StyleRowLayout" as StyleRowLayout {
          ~ <plain>**-**</plain> edit: Rectangle
          {static} ~ <plain>**-**</plain> EDIT_GAP: int
          ~ <plain>**+**</plain> assignAndRemove: Rectangle
        }
        enum "<plain>**±**</plain> StyleRowLayout.Target" as Target {
          <plain>**=**</plain> STYLE
          <plain>**-**</plain> EDIT
          <plain>**+**</plain> ASSIGN_AND_REMOVE
          <plain>**=**</plain> MENU
        }
        StylesPanel --> StyleRowLayout : paints and handles the same row targets
        StyleRowLayout +-- Target
      }
      StylesPanel --> MLogicalStyleController : assigns the row's style
    }
    package main.mindmapmode.stylemode {
      class "<plain>**=**</plain> EditStylesAction" as EditStylesAction {
        + <plain>**=**</plain> edit(IStyle): void
      }
    }
    StylesPanel --> EditStylesAction : opens with the current or menu row's style
  }
  @enduml
  ```

  Replace the pencil target with `assignAndRemove` immediately to the
  left of the menu arrow. Keep accelerator and preview bounds separate
  from both targets. Use
  `freeplane/src/editor/resources/images/stylePaneAssignAndRemove.svg`
  with `useAccentColor=true`. Keep the front palette and Revert glyph
  neutral and use the accent color only for the rounded outline. Center
  the Revert glyph on the outline's lower-right curve, with transparent
  clearance so the glyph does not merge with the outline. Check the
  drawing at the real row icon size in Freeplane's SVG renderer. Use
  `styles_panel.assign_and_remove_overriding_local_formatting` for the
  tooltip **Assign and remove overriding local formatting**. Keep the
  **Edit styles** control and rename `styles_panel.edit_style` to **Edit**
  in the English row menu, with the corresponding French wording.
  With no current style, **Edit styles** still opens without a style
  preselected.

  Share the explicit-style change actor and its notifications.
  Bypass `StyleRemover` only when keeping local formatting, including
  on undo and redo. Use the existing `setStyle` and removal path for
  **Assign and remove** and existing callers. Keep the node's contents,
  undo, layout notifications, and the existing handling of a cloud as
  one local modification.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `StylesPanelAssignmentTest`
      - **+** `clickingPreviewAssignsTheRowsStyleAndKeepsLocalFormatting`:
        click the preview with a heterogeneous multi-selection; every
        node receives the explicit style and keeps its local values,
        including after undo and redo.
      - **+** `followsThePrimaryNodesCurrentStyle`: change primary node,
        change the first style without changing the primary node, then
        clear map selection; check the selected row and absence of an
        assignment with no selected node.
      - **+** `assignAndRemoveClearsOnlyValuesDefinedByTheRowsStyle`:
        click its row button with differing local values on multiple
        selected nodes. Cover equal explicit values, edge dash, child
        gaps, a property supplied only by another style, and undo.
      - **+** `showsPrimaryNodeBecomingExplicitWithoutMovingCurrentMarker`:
        start with a conditional current style, assign it explicitly,
        and verify the source label and unchanged current rectangle.
      - **+** `applyStyleClearsTheSameLocalValuesAsTheAssignmentButton`:
        compare identical input with the row menu command and the row
        button. Keep local Edge line type and a child gap when the style
        does not define them.
      - **+** `movesKeyboardFocusWithoutSelectingAndAssignsOnEnter`:
        move focus across a heading or separator; the map and list
        selection stay unchanged. Enter assigns the focused style and
        preserves local formatting. The list bindings do not act when
        the list does not own keyboard focus.
      - **+** `shiftEnterAssignsAndRemovesOverridingLocalFormatting`:
        focus a row other than the current style, use Shift+Enter, and
        verify removal matches the row button. The map shortcut is not
        replaced.
      - **+** `editStylesOpensTheCurrentStyleAndEditOpensTheMenuRowsStyle`:
        activate the top control and a different row's **Edit** command;
        verify their respective style arguments and unchanged map styles.
    - **±** `StyleRowLayoutTest`
      - **-** `placesEditIconJustLeftOfMenuArrow`: the pencil is removed.
      - **-** `identifiesEditIconByPosition`: the pencil is removed.
      - **+** `identifiesAssignAndRemoveByPosition`: distinguish the small
        button from the preview and menu arrow.
      - **±** `reservesRoomForAcceleratorBetweenStyleAndMenuArrow`: keep
        shortcut bounds separate from the preview and both row controls.
      - **±** `styleFillsAllRoomWhenThereIsNoAccelerator`: the preview
        ends at the gap before the row button.
    - **+** `AssignAndRemoveStyleIconTest`
      - **+** `rendersFrontPaletteAndRevertAtRowIconSize`: render the
        resource through `FreeplaneIconFactory` on light and dark Look
        and Feels; check the accent outline, neutral glyph, transparent
        clearance, and distinct palette and Revert shapes.
- **Implementation notes:**
  - **Tradeoffs:**
    - Draw the Revert glyph before clipping the palette and its outline.
      This keeps the clearance transparent and avoids clipping the glyph
      in Freeplane's SVG renderer.

## Subtask: Restore local modifications on the intended nodes
- **Status:** review
- **Scope:** Keep the badge count and list based on the primary selected
  node. Make it explicit that a single-property restore clears that
  property's local value on all selected nodes and that **Restore the
  style** clears only the listed properties' local values on all selected
  nodes. Make **Apply style and remove local modifications** apply the
  style and remove each selected node’s own local modifications, even when
  selected nodes have different local modifications. Align the badge text
  with what is counted and expose the zero-count tooltip in Format.
  Distinguish a local value from a value that makes the node look different
  from its style.
- **Motivation:** The badge describes one node but does not state that its
  restore actions apply to all selected nodes. Applying a style and
  removing local modifications can leave local modifications on nodes other
  than the primary selected node.
- **Scenario:** The primary node has a local font size and another
  selected node has a local font size and edge color. The badge lists
  only Font size. **Revert** for that row or **Restore the style** clears
  both local font sizes, but not the edge color. **Apply style and remove
  local modifications** also clears the other node's edge color.
- **Briefing:** The Styles and Format badges open the same
  `LocalModificationMenu`. Format publishes the count and entries for
  the primary node to `LocalModificationTracker`.
- **Research:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant LocalModificationPublisher
  participant LocalModificationTracker
  participant LocalModificationMenu
  LocalModificationPublisher -> LocalModificationTracker : publish primary node, count, items, revertAll
  LocalModificationMenu -> LocalModificationTracker : revertAll(primary node)
  StylesPanel -> LocalModificationTracker : revertAll(primary node) after applying style
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.styleeditorpanel {
    class LocalModificationPublisher
    class LocalModificationTracker {
      {static} + publish(NodeModel, int, List<Item>, Runnable): void
      {static} + revertAll(NodeModel): void
      {static} + itemsFor(NodeModel): List<Item>
    }
    class LocalModificationCounter {
      {static} ~ revertAll(Container): void
      {static} ~ revert(JComponent): void
    }
    class LocalModificationMenu
    LocalModificationPublisher --> LocalModificationTracker : publishes popup state
    LocalModificationPublisher --> LocalModificationCounter : counts and supplies bulk revert
    LocalModificationMenu --> LocalModificationTracker : reads items and triggers bulk revert
  }
  @enduml
  ```

  Format Revert already applies to the selected nodes. The badge list
  and tracker callback reflect the controls for the primary node only.
  `StyleBoxModificationLayer` releases pointer handling when the count
  is zero, but does not publish a zero-count tooltip.
- **Analysis:**
  - Keep badge restore consistent with Format panel **Revert** because the
    same property restore should apply to the same selection in both places.
- **Design:**
  ```plantuml
  @startuml
  participant LocalModificationMenu
  participant LocalModificationTracker
  participant ControlGroupChangeListener
  participant StylesPanel
  participant ModeController
  LocalModificationMenu -> LocalModificationTracker : itemsFor(primary node)
  LocalModificationMenu -> ControlGroupChangeListener : Revert one listed property or all remaining entries
  ControlGroupChangeListener -> ControlGroupChangeListener : clear local values on selected nodes
  StylesPanel -> ModeController : after Apply style, clear each node's NODE_STYLE values
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.styleeditorpanel {
    class "<plain>**±**</plain> LocalModificationPublisher" as LocalModificationPublisher
    class "<plain>**±**</plain> LocalModificationTracker" as LocalModificationTracker {
      {static} + <plain>**±**</plain> publish(NodeModel, int, List<Item>): void
      {static} + <plain>**-**</plain> revertAll(NodeModel): void
      {static} + <plain>**=**</plain> itemsFor(NodeModel): List<Item>
    }
    class "<plain>**±**</plain> LocalModificationCounter" as LocalModificationCounter {
      {static} ~ <plain>**-**</plain> revertAll(Container): void
      {static} ~ <plain>**=**</plain> revert(JComponent): void
    }
    class "<plain>**±**</plain> LocalModificationMenu" as LocalModificationMenu
    LocalModificationPublisher --> LocalModificationTracker : publishes popup state
    LocalModificationPublisher --> LocalModificationCounter : counts
    LocalModificationMenu --> LocalModificationTracker : reads displayed items
  }
  @enduml
  ```

  Build both badge menus from the published items for the primary node.
  Capture the list displayed in the popup; **Restore the style** invokes
  each still-listed property's existing Revert action rather than scanning
  the controls again. Clear only local values; keep unset properties
  unset and do not invoke setters that take inherited values as input.
  Keep the individual Format **Revert** selection behavior. For
  **Apply style and remove local modifications**, use the selected map
  nodes, not the badge list. Apply the style and remove each selected
  node's own `LogicalStyleKeys.NODE_STYLE` values with
  `ModeController.undoableRemoveExtensions`, preserving the explicit style
  assignment, node contents, and linked behavior. Reuse layout-change
  notification for local layout changes. Remove unused bulk-Revert paths
  from `LocalModificationCounter` and `LocalModificationTracker`; keep
  `Item.revert()` and `itemsFor(NodeModel)` as the shared popup mechanism.

  Keep the keys `format_panel.local_modifications_none`,
  `format_panel.local_modifications_one` and
  `format_panel.local_modifications_many`. Use **The primary selected
  node has no local modifications**, **The primary selected node has 1
  local modification** and **The primary selected node has {0} local
  modifications**, respectively. In `format_panel.local_modifications_hint`,
  state that local values count even when they match the style. For a
  popup row, use `format_panel.local_modifications_revert_one` with
  **Revert: clear this local value on all selected nodes**. For
  `format_panel.local_modifications_revert_all`, use **Restore the style:
  clear the listed local values on all selected nodes**. Expose the
  zero-count tooltip on the existing Format style selector without
  painting a count or making a zero-count area intercept clicks.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `LocalModificationMenuTest`
      - **+** `countsAndListsOnlyThePrimaryNodesLocalValues`: show the
        shared popup with a heterogeneous selection and include a local
        value equal to its style. No property local only to a secondary
        node is counted or listed.
      - **+** `revertsOneListedPropertyOnAllSelectedNodes`: click Revert
        from both badges; matching local values clear, missing values
        stay unset, and unrelated and unselected values stay unchanged.
      - **+** `restoresOnlyTheRemainingListedProperties`: click Restore
        the style after reverting a row; only the remaining listed
        properties are cleared across the selection.
    - **±** `StyleBoxModificationLayerTest`
      - **+** `exposesZeroCountTooltipWithoutInterceptingTheSelector`: move
        over the Format selector with count zero and verify tooltip and
        normal click routing.
    - **+** `StylesPanelLocalModificationTest`
      - **+** `appliesStyleAndClearsEachSelectedNodesOwnLocalValues`: select
        nodes with different local properties, including one not listed
        in the badge, and click the existing menu command. Assert that
        all selected nodes get the style and lose all their local values,
        and that unselected nodes and node contents are unchanged.
    - **±** `LocalModificationTrackerTest`
      - **±** `returnsPublishedCountForPublishedNodeOnly`: preserve the
        assertion through the revised publish signature.
      - **±** `notifiesListenersOnlyOnChange`: retain notification behavior.
      - **±** `returnsPublishedItemsForPublishedNodeOnly`: retain item scoping.
      - **±** `notifiesWhenOnlyLabelsChange`: retain label-only updates.
      - **-** `revertsAllOnlyForPublishedNode`: replaced by popup coverage.
    - **±** `LocalModificationCounterTest`
      - **=** `countsLogicalStateEvenWhenButtonIsHiddenByCollapsedSection`:
        count is independent of panel collapse.
      - **-** `revertAllClicksOnlyLocallySetButtonsEvenInHiddenSections`:
        bulk functionality moves to the popup and node command tests.
      - **-** `revertAllPrefersTheRevertActionOverClicking`: the bulk
        method is removed; `revertPrefersTheRevertActionOverClicking`
        preserves the assertion for one property.
      - **+** `revertPrefersTheRevertActionOverClicking`: Revert uses the
        existing action for the property when one is present.

## Subtask: Select nodes that use the style from the row menu
- **Status:** review
- **Scope:** Replace **Select all nodes using** in the Styles tab with two
  actions for the style whose row menu is open:
  - **Select nodes whose first style is « {0} »** matches the style the
    Styles tab would mark as current for each node.
  - **Select nodes whose styles include « {0} »** also matches that style
    at any later position in the node's styles.
  Both actions consider explicit, conditional, automatic, and default
  styles. A conditional style that does not apply to a node is not a match.
- **Motivation:** The command currently checks explicit assignment only. It
  cannot find nodes by their first style when that style is not explicitly
  assigned, or by a style that applies later in their styles.
- **Scenario:** A style can be first on one node and apply after another
  style on a second node. The first command selects only the first node;
  the inclusive command selects both. An inapplicable conditional rule
  does not add a match.
- **Briefing:** `LogicalStyleController` defines the style order and
  `StyleNodeCollector` traverses the map for the row menu.
- **Research:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleNodeCollector
  participant LogicalStyleModel
  StylesPanel -> StyleNodeCollector : nodesUsing(root, style)
  StyleNodeCollector -> LogicalStyleModel : getStyle(node) for each node
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.stylespane {
    class StylesPanel
    class StyleNodeCollector {
      {static} ~ nodesUsing(NodeModel, IStyle): List<NodeModel>
    }
    StylesPanel --> StyleNodeCollector : collects explicitly styled nodes
  }
  @enduml
  ```

  `StyleNodeCollectorTest` covers traversal and matching explicit
  assignments, not effective styles or the menu commands.
- **Analysis:**
  - Provide separate actions for the first style and any style because a
    style can apply to a node without being its first style.
- **Design:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleNodeCollector
  participant LogicalStyleController
  participant IMapSelection
  StylesPanel -> StyleNodeCollector : nodesMatching(root, matches)
  loop each node
    alt first style
      StyleNodeCollector -> StylesPanel : matches(node)
      StylesPanel -> LogicalStyleController : getFirstStyle(node)
    else styles include
      StyleNodeCollector -> StylesPanel : matches(node)
      StylesPanel -> LogicalStyleController : getStyles(node, STYLES_ONLY)
    end
  end
  opt at least one match
    StylesPanel -> IMapSelection : replaceSelection(matches)
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.stylespane {
    class "<plain>**±**</plain> StylesPanel" as StylesPanel
    class "<plain>**±**</plain> StyleNodeCollector" as StyleNodeCollector {
      {static} ~ <plain>**-**</plain> nodesUsing(NodeModel, IStyle): List<NodeModel>
      {static} ~ <plain>**+**</plain> nodesMatching(\nNodeModel,\nPredicate<NodeModel>\n)\n: List<NodeModel>
    }
    StylesPanel --> StyleNodeCollector : collects nodes matching the row's style
  }
  @enduml
  ```

  Keep the traversal order and match style identity, not translated
  names. Bind the two menu actions to `styles_panel.select_first_style`
  and `styles_panel.select_including_style`; remove `styles_panel.select_all`.
  Both use the style whose row menu is open, even when it is not the
  current style. Keep the existing no-match and disabled menu behavior. The inclusive predicate excludes the node itself and
  the selection-specific style.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `StyleNodeCollectorTest`
      - **±** `collectsNodesUsingStyleIncludingNestedOnes`: traverse root
        and nested nodes in the existing order with the supplied predicate.
      - **±** `returnsNothingWhenStyleIsUnused`: return an empty list when
        no node matches the predicate.
    - **+** `StylesPanelSelectionTest`
      - **+** `selectsFirstStyleOrAnyStyleFromTheRowMenu`: activate both
        menu commands with explicit, applicable conditional, automatic,
        and Default styles; assert the two exact sets. Include an
        inapplicable conditional rule and a lower-priority applicable rule.
      - **+** `keepsSelectionWhenNoNodeUsesTheStyle`: activate each command
        with no match; the existing selection is unchanged.
      - **+** `matchesTheMenuRowsStyleInsteadOfTheCurrentStyle`: invoke
        selection from the menu of a row other than the current style;
        select nodes matching the menu row's style.

## Subtask: Clarify the labels for style and template updates
- **Status:** review
- **Scope:** Use these menu labels and tooltips in the Styles tab:
  - **Update style « {0} »** — tooltip: Update style « {0} » from the
    selected node's local formatting.
  - **Update style « {0} » in map and template** — tooltip: Update style
    « {0} » from the selected node's local formatting, also in the
    associated template.
  - **Copy style « {0} » to template** — tooltip: Copy style « {0} » from
    this map to the associated template.
  Make the confirmation text describe the existing actions, including
  the template chooser when no template is associated and the removal of
  local formatting when updating the selected node's first style. Do not
  change the actions.
- **Motivation:** **To match the selected node** implies that formatting
  from other styles is copied, but the action copies local formatting.
  The template-only label does not identify the existing map style as
  its source.
- **Scenario:** The user chooses where to update a style and can tell
  whether the source is the selected node or the existing map style
  before accepting the confirmation.
- **Briefing:** The three menu commands are in `StylesPanel`. They use
  `MapStyle` for updates and `TemplateManager` for template resolution.
- **Research:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant MapStyle
  participant TemplateManager
  alt update from the selected node
    StylesPanel -> MapStyle : redefineStyle(node, style, copyToTemplate)
    MapStyle -> MapStyle : copy local values to the map style
    opt updating the node's first style
      MapStyle -> MapStyle : clear the node's local formatting
    end
  else template only
    StylesPanel -> MapStyle : copyStyleToAssociatedTemplate(map, style)
  end
  opt also writing to the template
    MapStyle -> TemplateManager : resolve template or open chooser
  end
  @enduml
  ```

  The chooser opens when the associated template cannot be resolved,
  including when none is set. Canceling it skips the template write;
  a requested map update has already happened. Choosing a template
  associates it with the map. No change to those effects is approved.
- **Analysis:**
  - Keep copying only the selected node's local formatting because values
    supplied by other styles should not become part of the target style.
- **Design:** Update the existing three command labels in `StylesPanel`
  through their translation keys. Set their tooltips using
  `styles_panel.update_style.tooltip`,
  `styles_panel.update_style_and_template.tooltip`, and
  `styles_panel.update_template.tooltip` with the wording in Scope.
  Keep the existing confirmation keys for the three destinations; add
  `styles_panel.confirm_clear_local_formatting` with **This removes the
  local formatting from the selected node.** Append it only to the
  node-source confirmations when the target is the selected node's
  first style. Use these confirmations:
  - `styles_panel.confirm_update`: **Update style « {0} » in this map
    from the local formatting of node « {1} »?**
  - `styles_panel.confirm_update_template`: **Update style « {0} » in
    this map and its associated template from the local formatting of
    node « {1} »? If no associated template can be found, choose one.
    Canceling that chooser skips the template update, not the map update.**
  - `styles_panel.confirm_update_template_only`: **Copy style « {0} »
    from this map to its associated template? If no associated template
    can be found, choose one. Canceling that chooser skips the copy.**

  Keep the existing call paths, asset references and enablement.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `StylesPanelStyleUpdateTest`
      - **+** `statesSourceAndDestinationForEachUpdateCommand`: inspect the
        three menu items and click each in turn; assert its exact label,
        tooltip, confirmation source and destination, and unchanged action
        arguments. Cancel the confirmation and assert no action runs.
      - **+** `describesClearingLocalFormattingOnlyWhenUpdatingFirstStyle`:
        exercise both node-source commands for matching and different
        first styles; the template-only command never claims a node clear.
      - **+** `describesTemplateChooserBeforeTemplateWrite`: both template
        confirmations explain the chooser and cancellation without claiming
        that cancellation undoes a map-style update.

## Subtask: Preserve property state when reopening collapsed sections
- **Status:** review
- **Scope:** Keep collapsible sections in Format and Preferences and keep
  their collapsed state across sessions. When a Format section reopens
  after selection or property changes, show restore buttons for the current
  node and its current local modifications.
- **Motivation:** Reopening a section can show a restore button for a
  property that is no longer set locally.
- **Scenario:** Collapse the Edge section in Format, choose a node with
  different local values, and reopen it. The controls and Revert buttons
  reflect the newly selected node. Preferences and Format still restore
  their own collapsed state in a new session.
- **Briefing:** Format and Preferences use the same `CollapsibleSections`
  code for showing and hiding rows; their storage keys are separate.
- **Research:**
  ```plantuml
  @startuml
  participant CollapsibleSections
  participant StyleEditorPanel
  participant RevertingProperty
  CollapsibleSections -> RevertingProperty : hide a visible Revert button
  StyleEditorPanel -> RevertingProperty : setValue(false) for a new node
  CollapsibleSections -> RevertingProperty : restore previous visibility on reopen
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class CollapsibleSections {
        {static} + install(JComponent, String): void
        {static} + expandSectionContaining(Component): void
      }
      class OptionPanel
    }
    package features.styles.mindmapmode.styleeditorpanel {
      class StyleEditorPanel
    }
    OptionPanel --> CollapsibleSections : installs Preferences sections
    StyleEditorPanel --> CollapsibleSections : installs Format sections
  }
  @enduml
  ```

  `CollapsedSectionsTest` verifies storage reads and writes and separate
  keys for Format and Preferences. It does not reopen a section after
  a property's local state changes.
- **Design:**
  ```plantuml
  @startuml
  participant CollapsibleSections
  participant StyleEditorPanel
  participant ControlGroup
  CollapsibleSections -> CollapsibleSections : restore row and component visibility
  CollapsibleSections -> StyleEditorPanel : refresh after Format section expands
  StyleEditorPanel -> ControlGroup : setStyle(current primary node, canEdit)
  CollapsibleSections -> CollapsibleSections : revalidate and repaint
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class "<plain>**±**</plain> CollapsibleSections" as CollapsibleSections {
        {static} + <plain>**±**</plain> install(JComponent, String, Runnable): void
        {static} + <plain>**=**</plain> expandSectionContaining(Component): void
      }
      class "<plain>**±**</plain> OptionPanel" as OptionPanel
    }
    package features.styles.mindmapmode.styleeditorpanel {
      class "<plain>**±**</plain> StyleEditorPanel" as StyleEditorPanel
    }
    OptionPanel --> CollapsibleSections : installs Preferences sections with an empty callback
    StyleEditorPanel --> CollapsibleSections : installs Format sections with refresh callback
  }
  @enduml
  ```

  Refresh once from the current selection after restoring row visibility
  on expansion, whether by a section click or `expandSectionContaining`.
  Do not refresh when hiding rows. If there is no selected node, keep
  controls disabled. Replace the two-argument signature: Format passes
  its refresh callback and Preferences passes `() -> {}`. Keep the
  `CollapsedSections` keys and storage unchanged for both panels.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `StyleEditorPanelCollapsedSectionTest`
      - **+** `reopeningUsesLocalValuesOfTheNewlySelectedNode`: click a
        Format section to collapse it, change selection, and click to
        reopen it. Assert that an obsolete Revert button is hidden and
        a property now set locally has a visible Revert button.
      - **+** `reopeningReflectsAChangeToTheSameNode`: clear a local value
        while collapsed; reopening must not restore its Revert button.
    - **=** `CollapsedSectionsTest`
      - **=** `keepsContextsApart`: Format and Preferences use independent
        state for the same section name.
      - **=** `readsCollapsedKeysFromStorage`: persisted states are restored.
      - **=** `writesCollapsedKeysToStorage`: expansion removes the stored
        collapsed state without changing other sections.

## Subtask: Allow clearing Edge color from the Default style
- **Status:** review
- **Scope:** In the style editor, allow **Revert** to clear an explicitly
  set **Edge color** from the **Default** style. When no edge color is set,
  leave it unset when opening or refreshing the editor.
- **Motivation:** The Default style can have no edge color, but its **Edge
  color** Revert button is disabled. Other edge properties on the Default
  style can already be cleared.
- **Scenario:** In the style editor, the user clears an explicitly set
  Edge color from Default. Reopening the editor leaves the color unset.
- **Constraints:** Change editing of the Default style itself. Do not
  change how edge colors are assigned or resolved on map nodes.
- **Briefing:** `StylePropertyAdjuster` applies the style editor's
  special rules for Default. Format property controls are reused in
  the style editor.
- **Research:**
  ```plantuml
  @startuml
  participant EdgeColorControlGroup
  participant StylePropertyAdjuster
  participant RevertingProperty
  EdgeColorControlGroup -> StylePropertyAdjuster : adjustPropertyControl(node, Revert)
  opt Default and generic revert
    StylePropertyAdjuster -> RevertingProperty : setValue(true) and disable
  end
  @enduml
  ```

  Edge color uses the generic `revert` name. Width, style, and dash use
  `revert-edge`. Reusing that name for Edge color would also change the
  rules for other predefined styles, where the generic name can be
  enabled even though `revert-edge` is not. The existing listener clears
  the model color through `MEdgeController.setColor(node, null)`.
- **Design:**
  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.styleeditorpanel {
    class "<plain>**±**</plain> EdgeColorControlGroup" as EdgeColorControlGroup
    class "<plain>**±**</plain> StylePropertyAdjuster" as StylePropertyAdjuster {
      {static} ~ <plain>**±**</plain> adjustPropertyControl(\nNodeModel,\nIPropertyControl,\nboolean\n)\n: void
    }
    EdgeColorControlGroup --> StylePropertyAdjuster : permits Edge color Revert on Default
  }
  @enduml
  ```

  The boolean allows a generic Revert control to remain enabled on
  Default without forcing its value true. Replace the two-argument
  signature and update all callers. Pass `true` only for `mSetEdgeColor`;
  pass `false` for all other controls to preserve their behavior. Keep
  the generic control name, all rules for other styles, and the existing
  listener, value handling, and undo path.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `EdgeColorControlGroupTest`
      - **+** `revertsEdgeColorOnDefaultStyle`: open the controls on
        Default with an explicit edge color and activate Revert; assert
        that it is enabled before activation and clears the local color.
      - **+** `keepsUnsetEdgeColorOnDefaultStyleWhenRefreshed`: open or
        refresh Default with no local color; assert no model write and
        no visible Revert button for Edge color.
      - **+** `preservesExistingEdgeColorRevertRulesForOtherStyles`:
        refresh a predefined style other than Default whose generic
        Revert control was enabled; confirm the same enablement.

## Subtask: Replace the Styles tab icon with two overlapping palettes
- **Status:** review
- **Scope:** Replace the two A’s in `stylesTab.svg` with option F from
  `freeplane-styles-tab-icon-options.svg` (`palettes-diagonal`): two
  diagonally overlapping Format palettes with a rounded selection
  outline around the front palette.
- **Motivation:** The two palettes connect the Styles tab to Format, and
  the selection outline distinguishes choosing a style from editing
  formatting in the neighboring Format tab.
- **Constraints:** Keep the existing tab icon size and transparent
  background. Preserve Look and Feel color replacement for the palette
  outlines, paint dots, and selection outline. Keep the selection outline
  stroke at `#0071bc` before replacement so it remains the color reference
  for the current style rectangle. Leave the Format icon and other tab
  icons unchanged.
- **Scenario:** The Styles tab shows option F next to the unchanged
  Format palette on both light and dark Look and Feels.
- **Briefing:** `FreeplaneIconFactory` loads the SVG through
  `SVGIconCreator`, which resolves Look and Feel color replacements.
- **Research:** `MModeControllerFactory` loads the existing 36 by 36 icon
  with `useAccentColor=true`. Option F in the comparison SVG uses CSS
  color variables and a filled rounded rectangle to cover the rear
  palette where it is occluded. The comparison SVG was verified in
  Firefox, not with Freeplane's SVG renderer.
- **Design:** Replace only the drawing in
  `freeplane/src/editor/resources/images/panelTabs/stylesTab.svg`.
  Preserve F's geometry and round outline; omit the occluded rear marks
  rather than painting a fixed background. Use `#333333` for the palette
  contours and `#0071bc` for the dots and selection outline. Keep the
  `viewBox`, resource URL, and color replacement query unchanged. Do not
  copy the comparison sheet, its CSS variables, or any of options A–E,
  G, or H into the runtime asset.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `StylesTabIconTest`
      - **+** `rendersDiagonalPalettesWithTransparentBackground`: render
        the resource through `FreeplaneIconFactory` at the tab icon size
        into ARGB; verify both palettes, the rounded outline, and
        transparency outside the painted marks and within the front frame.
      - **+** `usesLookAndFeelColorsForPaletteAndSelectionOutline`: verify
        the resolved foreground and accent colors used by the painted icon
        on light and dark Look and Feels.
- **Implementation notes:**
  - **Tradeoffs:**
    - Paint the front palette and frame first, then clip the rear palette
      to the outside of the frame. Freeplane's SVG renderer also clipped
      the front palette when the clipped rear palette was painted first.

## Subtask: Use Freeplane’s accent color for the current style rectangle
- **Status:** review
- **Scope:** Draw the rectangle around the current style in the same color
  as the Styles tab SVG icon's `#0071bc` stroke after Look and Feel color
  replacement. Change only the rectangle's color, not its shape or which
  style it marks.
- **Motivation:** The rectangle uses a fixed navy color instead of the
  Look and Feel color used for the Styles tab SVG stroke.
- **Scenario:** Open Freeplane with different Look and Feels. The Styles
  tab icon and the current-style rectangle use the same accent color in
  each session. The rectangle keeps its shape and marks the same style.
- **Briefing:** `FreeplaneIconFactory` supplies SVG icons to the Swing
  tabs; the Styles list draws the rectangle separately.
- **Research:**
  ```plantuml
  @startuml
  participant FreeplaneIconFactory
  participant SVGIconCreator
  participant ReplacingInputStream
  FreeplaneIconFactory -> SVGIconCreator : load SVG
  opt useAccentColor=true
    SVGIconCreator -> ReplacingInputStream : apply resolved color rules
  end
  @enduml
  ```

  `StylesPanel.StyleRow` draws the rectangle with fixed `#000080`.
  `freeplane.properties` chooses `#0071bc` by Look and Feel; FlatLaf
  resolves a UI color and the light and dark fallbacks use fixed colors.
  `SVGIconCreator` initializes the rules once, and does not sample the
  painted tab underline.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.core.ui.svgicons {
    class FreeplaneIconFactory {
      {static} + createSVGIcon(URL): Icon
    }
    class SVGIconCreator
    FreeplaneIconFactory --> SVGIconCreator : delegates SVG loading
  }
  @enduml
  ```
- **Analysis:**
  - Match the resolved SVG stroke color, not the underline as painted in
    each focus state, because the SVG color is the reference.
- **Design:**
  ```plantuml
  @startuml
  participant StylesPanel
  participant FreeplaneIconFactory
  participant SVGIconCreator
  StylesPanel -> FreeplaneIconFactory : resolveSVGAccentColor(#0071bc)
  FreeplaneIconFactory -> SVGIconCreator : resolve the color with the same replacement as the SVG
  FreeplaneIconFactory --> StylesPanel : resolved stroke color
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.ui.svgicons {
      class "<plain>**±**</plain> FreeplaneIconFactory" as FreeplaneIconFactory {
        {static} + <plain>**=**</plain> createSVGIcon(URL): Icon
        {static} + <plain>**+**</plain> resolveSVGAccentColor(Color): Color
      }
      class "<plain>**±**</plain> SVGIconCreator" as SVGIconCreator {
        {static} ~ <plain>**+**</plain> resolveSVGAccentColor(Color): Color
      }
    }
    package features.styles.mindmapmode.stylespane {
      class "<plain>**±**</plain> StylesPanel" as StylesPanel
    }
    FreeplaneIconFactory --> SVGIconCreator : delegates SVG loading and color resolution
    StylesPanel --> FreeplaneIconFactory : resolves rectangle color
  }
  @enduml
  ```

  Share the existing `SVGIconCreator` color replacement logic between
  this method and SVG loading. Return the input color when there is no
  replacement. `StylesPanel.StyleRow` uses it only for the current-style
  rectangle. Do not change the color source to the tab underline, current
  Look and Feel replacement policy, marker geometry, or marked style.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `SVGIconAccentColorTest`
      - **+** `resolvesTheSameColorAsSvgRendering`: compare the public
        color result to an SVG using the same color under FlatLaf and the
        light and dark fallback rules.
      - **+** `preservesColorsWithoutAReplacement`: an input color absent
        from the active mapping is returned unchanged.
    - **+** `StylesPanelCurrentStyleMarkerTest`
      - **+** `drawsCurrentStyleRectangleInTheResolvedAccentColor`: render
        current and non-current rows; assert the rectangle color and
        unchanged bounds, and that only the current row has a rectangle.
- **Implementation notes:**
  - **Tradeoffs:**
    - Run the color and its closing attribute quote through the SVG
      replacement stream, rather than maintaining a second mapping. The
      row renderer caches the resolved color on its first marker paint.
