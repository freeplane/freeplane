# Task: Prevent backward bends and sibling overlap in sharp edges

- **Ticket:** [#3050](https://github.com/freeplane/freeplane/issues/3050)
- **Scope:** Correct two independent problems with sharp edges: backward
  bends in sharp bezier edges and edges that cross siblings of their parent
  in compact layout.
- **Motivation:** The edge from Core Principles to Superposition can cross
  the root text or the text of siblings of Core Principles. A curve can
  cross a sibling even when it never bends backwards.

## Subtask: Constrain sharp bezier control points to prevent backward bends

- **Status:** review
- **Scope:** Limit the bend of sharp bezier edges in horizontal and vertical
  layouts, with or without compact layout, including edges from the root.
  Apply the limit to Simulate edge connectors using this edge style too.
  Do not change starting points, node positions, compact layout, sharp linear
  edges or other edge styles.
- **Motivation:** A long edge can bend back across the root text even when
  compact layout is off. Moving the starting point in compact layout would
  not fix this case.
- **Scenario:** In a horizontal layout, Superposition is far to the right of
  Core Principles and only slightly below it. The red edge should approach
  Superposition from above without first arching above Core Principles and
  crossing the text of Introduction to Quantum Mechanics. It may overlap
  other red edges from Core Principles. The same rule applies when the map
  is mirrored or the children are arranged vertically.
- **Constraints:** Preserve the base inside the parent, the taper, the child
  border thickness and the one-pixel overlap at the child. Do not change
  connector clipping or attempt to avoid arbitrary obstacles.
- **Briefing:** The Freeplane Swing map renders Sharply curved (bezier)
  edges in `org.freeplane.view.swing.map.edge`. The two borders need not
  have the same length. The center line used for hit detection is a third
  curve, not the average of the painted borders.
- **Research:**
  - In `SharpBezierGeometry`, each curve has its first control point 20%
    of the way from its own start to its end. The second lies outward from
    the target by the larger of 30% of the curve's endpoint distance and
    the minimum control distance. `SharpBezierEdgeView` supplies 12 times
    the map zoom as that minimum. Neither distance accounts for how little
    room the curve may have in the direction of the bend.
  - The non-compact example has an approximate center line from (644, 733)
    to (1638, 783), entering the top of Superposition. The first control
    point has y = 743. The current second control point has y near 484.
    The lower half of `3050-horizontal-non-compact-sharp-bezier-comparison.png`
    is a simulation of the red edges, not a Freeplane rendering.
  - `EdgeViewFactory` selects the same sharp bezier geometry for a branch
    and for a Simulate edge connector with this edge style. Their starting
    points and source clipping differ. `SharpEdgeViewTest` paints both.
    `SharpBezierGeometryTest` covers taper and joins but its existing cases
    all approach the left side of the child with ample horizontal room.
  - `README.md` points to external user documentation. No project glossary,
    document list or architecture decision covering this calculation was
    found.
- **Analysis:**
  - Limit each curve separately so that it cannot turn back along the
    direction in which it approaches the child. Use the same rule for
    both layouts and for root edges because the bend depends on the
    endpoints, not on compaction or the parent's position in the tree.
  - Keep the existing bend wherever it fits so that ordinary sharp bezier
    edges retain the appearance intended by #3050.
  - Allow edges from the same parent to overlap. Separating them is not
    required to keep the red edges clear of the root text in this example.
- **Design:**
  - Change only the control point calculation in `SharpBezierGeometry`.
    For each border and the center line, use that curve's own endpoints.
    Keep the first control point at 20% and calculate the second with the
    existing distance and direction before applying the limit.
  - Use the actual target side, not a layout flag. For TOP or BOTTOM,
    constrain y; for LEFT or RIGHT, constrain x. Set the second control
    point's coordinate to the nearest value in the closed interval between
    the first control point and the end on that axis. Keep the other
    coordinate at the end. With no end direction, the second control point
    stays at the end.
  - The limit takes precedence over the zoomed minimum. Equality is valid,
    including a zero gap. In the example the second y becomes 743, not
    733 or 783. The one-pixel overlap is outside the curve and unchanged.
  - On each paint after a move, zoom or layout change, draw the constrained
    borders. Use the constrained center line for hit detection before and
    after painting, including Simulate edge. Keep existing base and end
    geometry, clipping and node placement. No new setting or map data.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `SharpBezierGeometryTest`
      - **+** `longEdgesBendTowardTheChildWithoutTurningBack`: use the
        example above, both reflections and exchanged axes to cover all
        four target sides. Read both cubic borders in start-to-end order
        and the center line. Check that the first control point stays at
        20%. The second control point matches the first on the constrained
        axis and the end on the other. Check y = 743 for both center line
        control points in the original example.
      - **+** `shortEdgesLimitTheMinimumBendToTheAvailableSpace`: for a
        10-pixel straight span and minimum 12, the second control point
        is 8 pixels from the end. Include a zero gap on the constrained
        axis and a wide base with one border starting past the target:
        the second control point must stop at the end in those cases.
      - **+** `eachCurveKeepsItsBendWhenItFits`: verify the original
        second control point for a 200-pixel straight span and a 30-pixel
        span with minimum 12 (center line bends of 60 and 12). Include a
        diagonal from (0, 0) to (90, 200) entering the left side with
        half widths 15 and 0.5. Only the border starting at positive x
        needs limiting. Check that the other border and center line keep
        their original bends. With no end direction, the second control
        point remains at the end.
      - **=** `startsWithFullWidthAndEndsWithBorderWidth`: retain the
        straight edge base and tip widths.
    - **±** `SharpEdgeViewTest`
      - **+** `longSharpBezierEdgesStayOutOfTheRowAboveTheParent`:
        paint a scaled version of the example with the child far right
        and slightly below. Check for paint along the constrained edge
        and none in the row crossed by the old bend. Cover root and
        non-root sources, compact layout on and off and non-unit zoom.
        Verify the center start and target join do not move.
      - **+** `sharpBezierConnectorHitsFollowThePaintedBend`: with
        Simulate edge and a steep approach to the left side, check
        hits on the constrained center line and misses at the old bend
        before and after painting. Check paint at the new bend, not at
        the old one. Choose points outside the source and farther apart
        than the hit tolerance.
      - **=** `wideSharpEdgesKeepTheirBasesInsideRoundedAndHexagonalNodes`:
        the painted base stays inside the parent at edge width 100.

## Subtask: Keep edges clear of the parent's siblings in compact layout

- **Status:** review
- **Scope:** In horizontal and vertical compact layouts, shift the common
  starting point of edges that normally start at the center of a non-root
  parent toward its children. Include sharp bezier and sharp linear edges
  to all children, including freely positioned and stacked children, and
  regression tests for both styles. Keep the edges clear of the parent's
  siblings, including their text and attributes.
- **Motivation:** In the compact layout shown in the 17:47:29 screenshot
  of 2026-12-25, the edge from Core Principles to Superposition still
  crosses Key Phenomena and Mathematical Framework. Limiting the bend
  does not prevent an edge from leaving the parent toward a sibling.
- **Scenario:** With compact layout enabled, the sharp edges from Core
  Principles to children on the right leave from the same point near
  its right side. The edge to Superposition passes to the right of Key
  Phenomena and Mathematical Framework. Folding a sibling or moving
  Superposition farther down on the same side does not move the starting
  point on Core Principles. The same applies on the other three sides.
- **Constraints:**
  - Use one starting point per side, inside the parent. Always shift it
    in compact layout, regardless of available space or folding state.
    Folding a sibling must not make it jump relative to the parent.
  - Keep the entire edge base inside the painted parent shape. Preserve
    the limit on the second bezier control point and the joins at the
    child.
  - Keep compact layout and node positions unchanged. Do not shift edges
    from the root, edges outside compact layout, or edges that do not
    normally start at the node center.
  - Overlap with a folding mark is less critical than overlap with the
    sibling's text or attributes.
- **Briefing:** The Swing map creates sharp branch edges and Simulate
  edge connectors in `org.freeplane.view.swing.map.edge`. They share
  geometry classes but differ in how they select and clip the start.
  The painted parent shape must stay in the same coordinates as the
  edge when the starting point moves.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.view.swing.map.edge {
    abstract class EdgeView {
      # createStart(): void
      # getStartConnectorLocation(): ConnectorLocation
      + getShapeStart(): Point
      + setShapeStart(Point shapeStart): void
    }
    abstract class SharpEdgeView {
      # SharpEdgeView(\nNodeView source,\nNodeView target,\nComponent paintedComponent,\nboolean highlightsAscendantEdge,\nboolean startsAtNodeCenter\n)
      # startPoint(): Point2D.Float
      # endPoint(): Point2D.Float
      # sourceShape(): Shape
    }
    class SharpBezierEdgeView {
      # draw(Graphics2D g): void
      + detectCollision(Point p): boolean
    }
    class SharpBezierGeometry {
      ~ SharpBezierGeometry(\nPoint2D.Float start,\nPoint2D.Float end,\nint endDirectionX,\nint endDirectionY,\nfloat startHalfWidth,\nfloat endHalfWidth,\nfloat minimumControlDistance,\nShape sourceShape\n)
      ~ shape(): GeneralPath
      ~ centerLine(): Path2D
    }
    class SharpLinearEdgeView {
      # draw(Graphics2D g): void
      + detectCollision(Point p): boolean
    }
    class SharpLinearGeometry {
      ~ SharpLinearGeometry(\nPoint2D.Float start,\nPoint2D.Float end,\nint endDirectionX,\nint endDirectionY,\nfloat startHalfWidth,\nfloat endHalfWidth,\nShape sourceShape\n)
      ~ shape(): Path2D
    }
    class SharpEdgeBase {
      {static} ~ startOffset(\nPoint2D.Float start,\nPoint2D.Float end,\nfloat requestedHalfWidth,\nShape sourceShape,\nfloat outlineRadius\n)\n: Point2D.Float
    }
    EdgeView <|-- SharpEdgeView
    SharpEdgeView <|-- SharpBezierEdgeView
    SharpBezierEdgeView ..> SharpBezierGeometry : paint and hit detection
    SharpBezierGeometry ..> SharpEdgeBase : base offset
    SharpEdgeView <|-- SharpLinearEdgeView
    SharpLinearEdgeView ..> SharpLinearGeometry : paint and hit detection
    SharpLinearGeometry ..> SharpEdgeBase : base offset
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant EdgeViewFactory
  participant SharpEdgeView
  participant EdgeView
  participant MainView
  EdgeViewFactory -> SharpEdgeView : sharp branch or Simulate edge
  SharpEdgeView -> EdgeView : construct with startsAtNodeCenter
  EdgeView -> MainView : select parent side and child endpoint
  alt sharp branch
    EdgeView -> EdgeView : replace start and shapeStart with parent center
    SharpEdgeView -> SharpEdgeView : derive source origin from center
  else Simulate edge
    EdgeView -> EdgeView : keep connector start and align
    SharpEdgeView -> MainView : convert origin for clipping
  end
  @enduml
  ```

  - The map's compact layout setting is available on the parent even
    when stacked or free children are positioned separately. In
    `SharpEdgeViewTest`, the long horizontal example selects BOTTOM for
    a non-root parent in compact layout. The rectangle extends to y = 119
    but the child endpoint is (360, 115), to its right.
  - `MainView.getPaintedShape()` supplies the border shape, or the node
    bounds for a Fork. The shared base calculation limits width along
    the perpendicular to the line from start to end. Bezier borders
    reserve half an outline stroke at both ends of the base. The first
    control point lies 20% along each curve's straight line to its end.
  - The edge view tests paint both styles and Simulate edge. The long
    horizontal case expects a center start even in compact layout.
    The geometry tests cover base containment, taper and child joins.
  - `README.md` points to external documentation. No project glossary,
    document list or architecture decision covering this geometry was
    found.
- **Analysis:**
  - Apply the shift whenever compact layout is enabled for a non-root
    parent's sharp edges, regardless of child positioning or alignment,
    because a freely positioned or stacked child can have an edge that
    crosses the parent's siblings too.
  - If the child endpoint lies behind the selected parent side, use the
    side facing the actual endpoint so that the edge does not start back
    into the parent. Use the same rule for all children.
  - Place the common starting point one logical pixel inside the painted
    parent boundary on the side facing the children so that edges leave
    the parent close to that side.
  - Keep the edge base parallel to that side because a base perpendicular
    to a steep edge can become very thin near the boundary.
  - Limit the full edge base width to the parent node height on the left
    and right, and to the parent node width on the top and bottom. Reduce
    it further if needed so that the entire base fits inside the painted
    parent shape.
  - For shifted sharp bezier edges, place the first control point of
    each border and the center line directly outward from its own start,
    perpendicular to the parent side, so that the edge initially moves
    away from the parent's siblings before bending toward the child.
  - For the first control point, keep 20% of the displacement to each
    curve's end perpendicular to the selected side and zero parallel to
    it. This preserves the limit on the second control point when the
    two sides face each other.
  - For sharp linear edges, use the same shifted starting point and
    parallel base. Draw straight to the child without an initial
    perpendicular segment so that the edge has no extra corner.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.view.swing.map.edge {
    abstract class "<plain>**=**</plain> EdgeView" as EdgeView {
      # <plain>**=**</plain> createStart(): void
      # <plain>**=**</plain> getStartConnectorLocation(): ConnectorLocation
      + <plain>**=**</plain> getShapeStart(): Point
      + <plain>**=**</plain> setShapeStart(Point shapeStart): void
    }
    abstract class "<plain>**±**</plain> SharpEdgeView" as SharpEdgeView {
      # <plain>**±**</plain> SharpEdgeView(\nNodeView source,\nNodeView target,\nComponent paintedComponent,\nboolean highlightsAscendantEdge,\nboolean startsAtNodeCenter\n)
      # <plain>**+**</plain> compactStartSide: ConnectorLocation
      # <plain>**=**</plain> startPoint(): Point2D.Float
      # <plain>**=**</plain> endPoint(): Point2D.Float
      # <plain>**=**</plain> sourceShape(): Shape
    }
    class "<plain>**±**</plain> SharpBezierEdgeView" as SharpBezierEdgeView {
      # <plain>**=**</plain> draw(Graphics2D g): void
      + <plain>**=**</plain> detectCollision(Point p): boolean
    }
    class "<plain>**±**</plain> SharpBezierGeometry" as SharpBezierGeometry {
      ~ <plain>**±**</plain> SharpBezierGeometry(\nPoint2D.Float start,\nPoint2D.Float end,\nint endDirectionX,\nint endDirectionY,\nfloat startHalfWidth,\nfloat endHalfWidth,\nfloat minimumControlDistance,\nShape sourceShape,\nConnectorLocation compactStartSide\n)
      ~ <plain>**=**</plain> shape(): GeneralPath
      ~ <plain>**=**</plain> centerLine(): Path2D
    }
    class "<plain>**±**</plain> SharpLinearEdgeView" as SharpLinearEdgeView {
      # <plain>**=**</plain> draw(Graphics2D g): void
      + <plain>**=**</plain> detectCollision(Point p): boolean
    }
    class "<plain>**±**</plain> SharpLinearGeometry" as SharpLinearGeometry {
      ~ <plain>**±**</plain> SharpLinearGeometry(\nPoint2D.Float start,\nPoint2D.Float end,\nint endDirectionX,\nint endDirectionY,\nfloat startHalfWidth,\nfloat endHalfWidth,\nShape sourceShape,\nConnectorLocation compactStartSide\n)
      ~ <plain>**=**</plain> shape(): Path2D
    }
    class "<plain>**±**</plain> SharpEdgeBase" as SharpEdgeBase {
      {static} ~ <plain>**±**</plain> startOffset(\nPoint2D.Float start,\nPoint2D.Float end,\nfloat requestedHalfWidth,\nShape sourceShape,\nfloat outlineRadius,\nConnectorLocation compactStartSide\n)\n: Point2D.Float
    }
    EdgeView <|-- SharpEdgeView
    SharpEdgeView <|-- SharpBezierEdgeView
    SharpBezierEdgeView ..> SharpBezierGeometry : paint and hit detection
    SharpBezierGeometry ..> SharpEdgeBase : base offset
    SharpEdgeView <|-- SharpLinearEdgeView
    SharpLinearEdgeView ..> SharpLinearGeometry : paint and hit detection
    SharpLinearGeometry ..> SharpEdgeBase : base offset
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant SharpEdgeView
  participant EdgeView
  participant MainView
  SharpEdgeView -> EdgeView : construct and select both connector locations
  alt sharp branch, non-root parent, compact layout enabled
    SharpEdgeView -> MainView : get painted parent shape
    SharpEdgeView -> EdgeView : get selected side and child endpoint
    opt endpoint behind selected side or no side selected
      SharpEdgeView -> SharpEdgeView : select side facing endpoint
    end
    SharpEdgeView -> EdgeView : set common starting point for that side
  else root, compact layout off or Simulate edge
    SharpEdgeView -> SharpEdgeView : keep existing start and base direction
  end
  @enduml
  ```

  - On each branch creation, use the map's compact layout setting,
    not whether compaction saved space. Keep the parent origin computed
    before shifting. Use the same coordinates for the translated shape,
    starting point and child endpoint. Do not change the child endpoint,
    including the right end of a Fork underline.
  - Keep the selected side if the endpoint is on or beyond the starting
    point in its outward direction. Otherwise select the side facing
    the endpoint. Compare the endpoint with the painted bounds, testing
    top/bottom first for horizontal layout and left/right first for
    vertical layout, as in `MainView.getConnectorLocation`. For example,
    switch from BOTTOM to RIGHT for (360, 115) in the horizontal example.
    A change of side changes the starting point; neither folding nor
    sibling bounds enter the calculation.
  - Start at the middle of that side, one logical pixel inward, using
    the painted shape rather than the content including attributes.
    Use the same integer coordinates for painting and hit detection.
    The inset does not increase with map zoom. Keep the normal edge
    width calculation and limit the full base to parent height for
    LEFT/RIGHT or width for TOP/BOTTOM. Center it on the starting point
    parallel to the side. Use the existing shape containment check,
    including the bezier outline, to reduce the width further if needed.
  - Pass the selected side through both geometry constructors to the
    shared base calculation. Replace the old signatures and update all
    callers. With no shift, pass null and keep the original geometry,
    including the base perpendicular to the line to the child. Keep
    Simulate edge clipping and hit detection unchanged.
  - For a shifted sharp bezier edge, set the first control point of
    each border and the center line to its own start plus 20% of its
    own displacement toward the end in x only for LEFT/RIGHT or y only
    for TOP/BOTTOM. Apply the existing second control point limit using
    that first point and the actual target side. For (1276, 703) to
    (1311, 840) from RIGHT to LEFT the center line control points are
    (1283, 703) and (1283, 840).
  - For a shifted sharp linear edge, join the two base ends directly
    to the existing child join without an extra segment at the parent.
    Keep the order of the borders consistent at both ends for both
    styles. Preserve taper, child border thickness and one-pixel overlap.
  - Use the resulting geometry for paint and hit detection before and
    after painting. Recompute on edge creation after layout, movement,
    folding or zoom changes. No change to layout, map data or settings.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `SharpEdgeViewTest`
      - **+** `compactSharpEdgesClearSiblingTextAndAttributes`: paint
        both styles with the Fork parent and the child in the scenario.
        Use approximate screenshot coordinates offset by (-1000, -650):
        parent bounds (7, 38, 270, 30), child underline at (311, 190).
        Check start (276, 53), paint between the parent and child and
        at the child join. Check no paint over the sibling text areas
        at x = 14..253, y = 83..105 and x = 14..274, y = 120..141.
        Also check the area x = 14..253, y = 106..118 representing
        sibling attributes. Verify the old center start crosses the
        sibling areas in the regression case before the fix.
        Confirm hits on the new edge and misses on the old path more
        than eight pixels away, before and after painting. Repeat with
        children below the parent and sibling content on the right.
      - **+** `compactSharpEdgesShareOneStartPerParentSide`: for each
        side, paint branches to different children using both styles.
        Check a common start one logical pixel inside the painted
        boundary at unit and non-unit zoom. Vary the gap and folding
        state with fixed parent bounds. Include free children and
        stacked alignment. With compact layout off or a root source,
        check the original center and unchanged child endpoints.
      - **±** `longSharpBezierEdgesStayOutOfTheRowAboveTheParent`:
        retain all root and non-compact assertions. For the compact
        non-root case expect a right-side start instead of the center.
        Check paint on the new curve, the same endpoint (360, 115)
        and no paint in the row above the parent.
      - **+** `sharpEdgesUseTheSideFacingTheChildEndpoint`: check the
        bottom-to-right case for both styles and its reflection.
        Preserve the selected side when the endpoint is beyond it,
        even if the child is much farther away along the other axis.
      - **+** `wideCompactSharpEdgesStayInsideTheParentAtTheBase`:
        paint both styles at width 100 on rectangular, oval, bubble
        and both hexagonal parents. Check the base stays within the
        translated shape without losing the visible edge to the child.
      - **±** `sharpEdgeLikeConnectorsLeaveTheSourceContentUnpainted`:
        exercise both compact settings and styles. Keep the same paint
        outside the source and preserve source content.
      - **=** `sharpBezierConnectorHitsFollowThePaintedBend`: retain
        connector hit detection before and after painting.
    - **±** `SharpEdgeBaseTest`
      - **+** `compactBasesAreParallelToTheParentSide`: use a non-square
        rectangle and all four sides. Check centered offsets, requested
        widths that fit and widths capped by height or width, including
        the outline. Check narrower limits near a curved boundary.
    - **±** `SharpBezierGeometryTest`
      - **+** `compactCurvesLeavePerpendicularToTheParentSide`: check
        both borders and the center line of the (1276, 703) example,
        reflections and exchanged axes. Check the 20% displacement,
        zero parallel displacement and the two exact center line control
        points. Include a short gap where the minimum bend must yield,
        a zero gap and a target on a perpendicular side.
      - **±** `longEdgesBendTowardTheChildWithoutTurningBack`: pass no
        shifted side and preserve the original control point checks.
      - **±** `eachCurveKeepsItsBendWhenItFits`: retain the unshifted
        bend checks including the case without an end direction.
      - **±** `baseStaysInsideSourceNode`: retain the unshifted
        diagonal base containment check.
      - **=** `startsWithFullWidthAndEndsWithBorderWidth`: retain the
        original widths when there is no shift.
    - **±** `SharpLinearGeometryTest`
      - **+** `compactEdgesRunStraightFromTheBaseToTheChildJoin`:
        verify both straight borders without an extra corner, the
        parallel base, child thickness and one-pixel overlap on mirrored
        and transposed examples.
      - **=** `baseIsCenteredOnStartAcrossTheChord`: retain the
        unshifted base direction.
      - **=** `narrowsToTheOnePixelBorderAndOverlapsItByOnePixel`:
        preserve the unshifted child join.
