# Task: Show unselected style node formatting in the Styles tab

- **Task Identifier:** 2026-12-18-style-previews

- **Scope:** Use the formatting of each unselected style node in the style
  editor for its preview in the Styles tab. Keep the compact row layout,
  controls, hover and keyboard focus. Do not change style assignment, the
  style editor, or ordinary map rendering.

- **Motivation:** Users reported that selecting another node changes how
  the same style looks. They cannot tell which formatting belongs to the
  style and which comes from the selected node.

- **Scenario:** A style defines bold text but no font size. Selecting a
  node with a local font size of 42 and then one with a local font size
  of 12 leaves the preview bold at the size shown on the unselected style
  node. With no node selected, the preview still shows that formatting.
  The current style marker, assignment source icons and local modification
  marker still reflect the selection.

- **Constraints:** Do not change the selected node or its formatting to
  compute a preview. Use the same scaled font for measurement and painting.
  Keep the existing set of preview properties.

- **Briefing:** In the freeplane module, `StylesPanel` paints Swing list
  rows. `StyleLookReader` supplies their formatting. The style editor uses
  ordinary node views; `NodeViewFactory` resolves the shape for those views.

- **Research:**

  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleLookReader
  participant NodeStyleController
  participant LogicalStyleController
  StylesPanel -> StyleLookReader : readPreview(map, style, selected node)
  alt node selected
    StyleLookReader -> LogicalStyleController : withStylesForPreview(node, style, read)
    LogicalStyleController -> StyleLookReader : read on the selected node
    StyleLookReader -> NodeStyleController : getFont(node, FOR_PREVIEW)
    NodeStyleController -> LogicalStyleController : getStyles(node, FOR_PREVIEW)
    LogicalStyleController --> NodeStyleController : style, local values, remaining styles
    NodeStyleController --> StyleLookReader : font
    StyleLookReader -> StyleLookReader : blend over selected node's ancestor clouds
  else no selection
    StyleLookReader -> StyleLookReader : read on the style node with FOR_PREVIEW
    StyleLookReader -> StyleLookReader : blend direct cloud and background over map
  end
  StyleLookReader --> StylesPanel : StyleLook for sizing and painting
  @enduml
  ```

  The first defined value wins per property. A conditional style evaluated
  against the selected node can supply a missing value. With no selection,
  the preview still handles strikethrough differently from ordinary nodes
  and substitutes a bubble for `as_parent` and `combined`.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features {
    package styles {
      class LogicalStyleController {
        + getStyles(NodeModel, StyleOption): List<IStyle>
        + <T> withStylesForPreview(NodeModel, IStyle, Supplier<T>): T
        + isPreviewedStyle(NodeModel, IStyle): boolean
      }
      enum "LogicalStyleController.StyleOption" as StyleOption {
        FOR_PREVIEW
        FOR_UNSELECTED_NODE
      }
      class "LogicalStyleController.PreviewStyles" as PreviewStyles {
        ~ node: NodeModel
        ~ style: IStyle
        ~ order: List<IStyle>
      }
      package mindmapmode.stylespane {
        class StylesPanel
        class StyleLookReader {
          + readPreview(MapModel, IStyle, NodeModel): StyleLook
        }
      }
    }
    package nodestyle {
      class NodeStyleController {
        + getFont(NodeModel, StyleOption): Font
      }
    }
    package edge {
      class EdgeController {
        + getColor(NodeModel, StyleOption): Color
      }
    }
  }
  StylesPanel --> StyleLookReader : row formatting
  StyleLookReader --> LogicalStyleController : temporary order
  LogicalStyleController +-- StyleOption
  LogicalStyleController +-- PreviewStyles
  EdgeController -up--> LogicalStyleController : previewed style
  NodeStyleController -up-> StyleOption : font lookup
  @enduml
  ```

  Only `StyleLookReader` requests that temporary order in production.
  It also uses `CloudController.getCloud(NodeModel, StyleOption)` for the
  selected node. The edge lookup exempts the previewed style's direct
  color from suppression when automatic edge coloring is enabled.
  `StylesPanelPreviewTest` expects local font sizes, borders, ancestor
  clouds and conditional styles. `LogicalStyleControllerPreviewTest`
  checks isolation and cleanup of the temporary order.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class NodeViewFactory {
        ~ updateViewPainter(NodeView): void
      }
      class NodeView {
        + getStyleOption(): StyleOption
        + isFolded(): boolean
      }
    }
    package features.nodestyle {
      class NodeStyleController {
        + getShapeConfiguration(\nNodeModel,\nStyleOption\n)\n: NodeGeometryModel
      }
      class NodeGeometryModel {
        {static} + DEFAULT_ROOT_OVAL: NodeGeometryModel
        {static} + FORK: NodeGeometryModel
        + withShape(NodeStyleShape): NodeGeometryModel
      }
    }
  }
  NodeViewFactory -right-> NodeView : folding and parent view
  NodeViewFactory --> NodeStyleController : configured shape
  NodeViewFactory --> NodeGeometryModel : resolves combined and as_parent
  @enduml
  ```

  The shape rules are private to the view factory. A Styles tab row
  has a style node but no `NodeView`. The style editor uses a
  `StyleMapModel` sharing the map's `MapStyleModel`. Normal style lookup
  skips map conditional styles on that style map. `StylePreviewTestFixture`
  instead puts style definitions and the selected node in one ordinary map.
  `PredefinedStyleTestSupport` creates a node in a real style map.

  `README.md` links to external documentation but lists no local
  specification for this behavior. No project glossary or relevant
  architecture decision was found.

- **Analysis:**
  - Use the unselected style node's resolved formatting so that the Styles
    tab and style editor agree even for inherited properties.
  - Keep the Styles tab's compact layout because a preview must fit a row,
    not reproduce the style editor's node dimensions.

- **Design:**

  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleLookReader
  participant NodeStyleController
  participant NodeGeometryModel
  participant EdgeController
  participant CloudController
  StylesPanel -> StyleLookReader : readPreview(style node)
  StyleLookReader -> NodeStyleController : unselected font, colors,\nborder and shape configuration
  StyleLookReader -> NodeGeometryModel : resolve shape from folding and parent
  StyleLookReader -> EdgeController : unselected style node edge
  StyleLookReader -> CloudController : unselected style node and ancestor clouds
  StyleLookReader --> StylesPanel : StyleLook
  StylesPanel -> StylesPanel : measure and paint preview
  StylesPanel -> StylesPanel : show markers for selected node
  @enduml
  ```

  Use the definition already obtained for the row. If absent, keep the
  existing plain row fallback. Read all properties with
  `StyleOption.FOR_UNSELECTED_NODE` in the style node's map, including its
  normal conditional styles and Default inheritance. Resolve border color,
  width and dash independently, honoring each match-edge setting. Blend
  translucent colors over the style map background, outermost to innermost
  ancestor clouds, the resolved style node cloud and then its background.
  Only the style node's resolved cloud supplies the preview cloud shape.

  On selection, deselection or local formatting changes, refresh the
  markers and action availability as before. Ignore the selected node's
  local values, assignments and ancestor clouds for formatting. Marker
  space can still affect how much content fits. Refresh the preview when
  the style changes. Preserve the existing style icons, expanded contents,
  display scaling, hit testing and assignment actions.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features {
    package styles.mindmapmode.stylespane {
      class "<plain>**±**</plain> StylesPanel" as StylesPanel
      class "<plain>**±**</plain> StyleLookReader" as StyleLookReader {
        + <plain>**±**</plain> readPreview(NodeModel): StyleLook
      }
    }
    package nodestyle {
      class "<plain>**±**</plain> NodeStyleController" as NodeStyleController {
        + <plain>**=**</plain> getFont(NodeModel, StyleOption): Font
        + <plain>**=**</plain> getShapeConfiguration(\nNodeModel,\nStyleOption\n)\n: NodeGeometryModel
      }
    }
    package edge {
      class "<plain>**±**</plain> EdgeController" as EdgeController {
        + <plain>**=**</plain> getColor(NodeModel, StyleOption): Color
      }
    }
    package cloud {
      class "<plain>**=**</plain> CloudController" as CloudController {
        + <plain>**=**</plain> getCloud(NodeModel, StyleOption): CloudModel
      }
    }
  }
  StylesPanel --> StyleLookReader : style node only
  StyleLookReader --> NodeStyleController : text, border and shape
  StyleLookReader --> EdgeController : edge
  StyleLookReader -right-> CloudController : cloud
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles {
    class "<plain>**±**</plain> LogicalStyleController" as LogicalStyleController {
      + <plain>**±**</plain> getStyles(NodeModel, StyleOption): List<IStyle>
      + <plain>**-**</plain> <T> withStylesForPreview(NodeModel, IStyle, Supplier<T>): T
      + <plain>**-**</plain> isPreviewedStyle(NodeModel, IStyle): boolean
    }
    enum "<plain>**±**</plain> LogicalStyleController.StyleOption" as StyleOption {
      <plain>**=**</plain> FOR_UNSELECTED_NODE
      <plain>**-**</plain> FOR_PREVIEW
    }
    class "<plain>**-**</plain> LogicalStyleController.PreviewStyles" as PreviewStyles {
      ~ <plain>**-**</plain> node: NodeModel
      ~ <plain>**-**</plain> style: IStyle
      ~ <plain>**-**</plain> order: List<IStyle>
    }
  }
  LogicalStyleController +-- StyleOption
  @enduml
  ```

  Remove the temporary style order, its thread-local storage and the
  preview-only exceptions for font attributes and automatic edge color.
  Keep ordinary lookup unchanged, including its existing strikethrough
  behavior. Do not retain a selected-node preview overload.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class "<plain>**±**</plain> NodeViewFactory" as NodeViewFactory {
        ~ <plain>**=**</plain> updateViewPainter(NodeView): void
      }
    }
    package features {
      package styles.mindmapmode.stylespane {
        class "<plain>**±**</plain> StyleLookReader" as StyleLookReader
      }
      package nodestyle {
        class "<plain>**±**</plain> NodeGeometryModel" as NodeGeometryModel {
          {static} + <plain>**=**</plain> DEFAULT_ROOT_OVAL: NodeGeometryModel
          {static} + <plain>**=**</plain> FORK: NodeGeometryModel
          + <plain>**+**</plain> resolveShape(\nboolean,\nSupplier<NodeGeometryModel>\n)\n: NodeGeometryModel
        }
      }
    }
  }
  NodeViewFactory --> NodeGeometryModel : view folding and parent
  StyleLookReader --> NodeGeometryModel : style node folding and parent
  @enduml
  ```

  Share the shape rules between the two callers. Leave explicit shapes
  unchanged. For `combined`, keep the configured geometry with a bubble
  when folded and use `FORK` otherwise. Request parent geometry only for
  `as_parent`: a missing parent gives `DEFAULT_ROOT_OVAL`; inheriting that
  specific instance gives `FORK`. Otherwise inherit the resolved parent
  geometry, including an explicit oval.

  The view factory keeps its existing inputs: the view's folded state and
  parent view geometry, resolving a selected parent as unselected. The
  preview uses the style node's folded state and recursively resolves its
  style map parents as unselected, without requiring an open style editor.

  - **Living documents:** None affected

- **Test specification:**
  - **Automated tests:**
    - **±** `StylesPanelPreviewTest`
      - **±** `keepsPreviewFormattingWhenSelectionChanges` (was
        `remeasuresRowsWhenTheSelectedNodesFontSizeChanges`): paint the
        same unassigned style after changing local formatting, switching
        between differently formatted nodes and clearing the selection.
        Compare the preview pixels and row height, not selection markers
        or buttons. Editing the style font must still resize the row.
      - **±** `resolvesFontAttributesIndependently`: use explicit false
        and inherited attributes. Compare with the ordinary unselected
        style node font, including a strikethrough-only definition.
      - **±** `blendsStyleBackgroundOverStyleMapClouds` (was
        `usesDirectStyleValuesBeforeLocalValuesForBackgroundAndCloud`):
        check translucent direct and inherited values over style map
        ancestors. Exclude the selected node's cloud and ancestor clouds.
      - **±** `resolvesEachDrawnShapeBorderAndEdgeProperty`: use the
        style node's own and inherited values despite conflicting local
        shape, border and edge settings. Verify matching edge width.
      - **±** `ignoresConditionsMatchingOnlyTheSelectedNode` (was
        `evaluatesFallbackRulesAgainstTheCurrentAssignment`): use a
        style map node and a rule matching the selected node. Check that
        only the style node's applicable styles supply preview values
        and that selection, assignment and ordinary style order survive.
      - **+** `paintsCombinedAndInheritedStyleNodeShapes`: check the
        rendered fork underline versus a closed border, including an
        inherited shape, without opening the style editor.
      - **±** `resolvesBorderColorAndDashIndependently`: retain both
        combinations of matching and explicit values with the new input.
      - **±** `usesTheMapBackgroundWhenNoNodeIsSelected`: clear the
        selection and check the blended preview over the map background.
      - **±** `showsTheExpansionMarkOnlyWhenExpansionRevealsContent`:
        measure with the style node font and check the fit boundary.
      - **=** `paintsTheFullStyleFontAndFitsTheRow`: retain the full
        font, visible text and room for the scaled font.
      - **=** `showsDirectStyleEdgeColorWithAutomaticEdgeColorEnabled`:
        show Default's edge color without changing ordinary edge lookup.
      - **=** `keepsTheExpandedStyleWhenSelectingAnotherNode`: keep the
        expanded style content while the current style changes.
    - **+** `NodeGeometryModelTest`
      - **+** `resolvesCombinedShapeFromFolding`: folded gives a bubble
        with configured margins and uniformity; unfolded gives a fork.
      - **+** `inheritsParentGeometryExceptForTheDefaultRootOval`:
        cover no parent, the default root oval, an explicit oval and
        another inherited shape.
      - **+** `keepsExplicitShapesWithoutReadingTheParent`: preserve an
        explicit shape and margins without invoking the parent supplier.
    - **+** `NodeViewFactoryTest`
      - **+** `keepsTheUnselectedParentShapeForInheritedViews`: update
        the ordinary view painter with a selected and an unselected
        parent. Check the resulting geometry, excluding selection styling.
      - **+** `updatesCombinedShapeWhenTheViewFolds`: update the painter
        in both folding states and check the resulting shape.
    - **-** `LogicalStyleControllerPreviewTest`
      - **-** `usesThePreviewOrderOnlyForPreviewReadsOfTheSelectedNode`:
        no temporary order remains. The conditional style case above
        checks that previewing does not change ordinary style lookup.
      - **-** `clearsThePreviewOrderWhenTheReadFails`: removal of the
        temporary order eliminates the cleanup requirement.
    - **=** `StylesPanelAssignmentTest`
      - **=** `refreshesAssignmentSourcesWhenThePrimaryNodeChanges`:
        assignment source icons still follow selection and deselection.
      - **=** `clickingPreviewAssignsTheRowsStyleAndKeepsLocalFormatting`:
        a click still preserves local formatting.
      - **=** `keyboardFocusFollowsMouseOverStyles`: hover still moves
        existing focus and Enter assigns the focused style.
    - **=** `StylesPanelCurrentStyleMarkerTest`
      - **=** `drawsCurrentStyleRectangleInTheResolvedAccentColor`:
        only the current style gets the accent rectangle.
    - **=** `StylesPanelDisplayScaleTest`
      - **=** `scalesStylesTabAndFormatBadge`: check painted text,
        border, edge, hover, local modification marker and clicks at
        display scales 1 and 1.5.
