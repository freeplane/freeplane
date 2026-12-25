# Task: Prevent backward bends and sibling overlap in sharp edges

- **Ticket:** [#3050](https://github.com/freeplane/freeplane/issues/3050)
- **Status:** in-progress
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

- **Status:** in-progress
- **Scope:** In horizontal and vertical compact layouts, shift the common
  starting point of edges that normally start at the center of a non-root
  parent toward its children. Include sharp bezier and sharp linear edges
  and regression tests for both. Keep the edges clear of the parent's
  siblings, including their text and attributes.
- **Motivation:** In the compact layout shown in the 17:47:29 screenshot
  of 2026-12-25, the edge from Core Principles to Superposition still
  crosses Key Phenomena and Mathematical Framework. Limiting the bend
  does not prevent an edge from leaving the parent toward a sibling.
- **Constraints:**
  - Use one starting point per side, inside the parent. Always shift it
    in compact layout, regardless of available space or folding state.
    Folding a sibling must not make it jump relative to the parent.
  - Keep the entire edge base inside the painted parent shape. Preserve
    the constrained sharp bezier bends and the joins at the child.
  - Keep compact layout and node positions unchanged. Do not shift edges
    from the root, edges outside compact layout, or edges that do not
    normally start at the node center.
  - Overlap with a folding mark is less critical than overlap with the
    sibling's text or attributes.
