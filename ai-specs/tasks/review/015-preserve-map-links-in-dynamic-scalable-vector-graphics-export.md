# Task: Preserve links between Dynamic SVG (HTML) exports

- **Task Identifier:** 2026-12-04-map-links
- **Scope:** In Dynamic SVG (HTML), rewrite relative, `file:`, and
  `freeplane:/%20/` node links to other `.mm` maps to point to their
  corresponding `.html` exports. Write a relative link when it can
  reach the target export from the source HTML file. Otherwise write
  an absolute `.html` link. Where feasible, links to specific nodes
  navigate to those nodes in the exported target map.
- **Motivation:** When linked maps are exported, readers should be able
  to follow those links in the browser without opening the source maps.
- **Scenario:** A node in `Plan.mm` links to `../details/Tasks.mm#ID_42`.
  The maps are exported as `Plan.html` and `../details/Tasks.html`, with
  the same relative directory structure. Clicking the link icon in
  `Plan.html` opens `Tasks.html`, unfolds the branch containing `ID_42`,
  and centers and selects that node. An absolute link to the same
  target in Freeplane's `freeplane:/%20/` format also becomes
  `../details/Tasks.html#ID_42` in `Plan.html`. If the absolute link
  points to another Windows drive, the HTML link stays absolute. If the
  target node was filtered out, `Tasks.html` opens with its usual initial
  view.
- **Constraints:** Keep links within the exported map, absolute web
  URLs, and links to destinations other than mind maps unchanged. Do not
  rebase relative links, change the source maps, change link interaction
  in the source export, or change any other export format. Keep each
  export a single HTML file that can open locally in Chrome, Firefox,
  Safari, and Edge.
- **Briefing:** `ExportDynamicSvg` writes the node link to `linkHref` in
  the embedded manifest. The bundled `dynamic-svg.html` handles node
  selection and link-icon clicks. The SVG plugin's headless export and
  Selenium tests use `DynamicSvgTestMap`.
- **Research:**

  ```plantuml
  @startuml
  participant NodeLinks
  participant ExportDynamicSvg
  participant "dynamic-svg.html" as Viewer
  participant Browser
  actor Reader
  ExportDynamicSvg -> NodeLinks : Read the node link as written
  ExportDynamicSvg -> Viewer : Supply linkHref and node IDs in the manifest
  Reader -> Viewer : Activate the link icon
  alt Fragment identifies a node with visible content
    Viewer -> Viewer : Unfold ancestors, center and select target
  else Browser handles navigation
    Viewer -> Browser : Allow the link to open in a new tab
  end
  Reader -> Viewer : Open an export with a fragment in its URL
  Viewer -> Viewer : Lay out and fit the map without reading the fragment
  @enduml
  ```

  - `NodeLinks.getValidLink` returns a `Hyperlink` with a parsed URI and
    the link text that `getLinkAsString` returns. `ExportDynamicSvg`
    already preserves existing node IDs in the manifest. `MapModel`
    exposes the source map URL when it has one.
  - `CopyNodeURIAction` creates absolute links to nodes in saved maps.
    `FreeplaneUriConverter.freeplaneUriForFile` replaces `file:` with
    `freeplane:/%20` and leaves the rest of the URI, including the node
    fragment, intact. `freeplaneUrl` opens the decoded file path but
    does not return the raw path, query, and fragment together.
  - `NodeAndMapReference` and `MapExplorerController` accept both node
    IDs and Freeplane `at(...)` references. The HTML viewer has an ID
    lookup and does not have Freeplane's map explorer.
  - `DynamicSvgBrowserTest` already checks that a same-map link icon
    reveals and centers its target, and that an ordinary relative link
    works after moving the directory tree. Neither case opens a second
    Dynamic SVG (HTML) export at a node ID.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.plugin.svg" {
    class ExportDynamicSvg {
      ~ capture(\ncapture: MapViewExportCapture,\nexportText: SvgExportText\n)\n: DynamicSvgDocument
    }
    class DynamicSvgDocument {
      ~ write(destination: Path): void
    }
  }
  ExportDynamicSvg --> DynamicSvgDocument : write to the chosen export path
  @enduml
  ```

  - The exporter knows the chosen HTML output path before capture but
    does not pass it to `capture`. Add dynamic SVG export specifies
    that links that are already relative are not rebased.
  - `README.md` points to external user documentation. Repository
    documentation and the architecture decisions do not define how
    this export rewrites links. No project glossary exists.
- **Analysis:**
  - Rewrite relative links, `file:` links, and links in the
    `freeplane:/%20/` format that represents an absolute `file:` link.
    Leave absolute web URLs unchanged because they can point to
    downloadable maps with no HTML export at the same address.
  - Keep a path that is already relative. For an absolute target, first
    try to write its `.html` path relative to the directory containing
    the source export. Use an absolute `.html` URL when no relative
    path can reach the target, such as across Windows drives.
  - Defer Chrome, Safari, and Edge verification of relative and `file:`
    links until after handoff for review. The browser support
    requirement is unchanged.
- **Design:**

  ```plantuml
  @startuml
  participant ExportDynamicSvg as Export
  participant "Source HTML export" as Source
  participant Browser
  participant "Target HTML export" as Target
  actor Reader
  Export -> Export : Make the link relative to the source HTML directory when possible
  Export -> Source : Write the .html link to the other export
  Reader -> Source : Activate its link icon
  Source -> Browser : Allow browser navigation
  Browser -> Target : Open .html link in a new tab
  Target -> Target : Lay out and fit the map
  opt URL fragment matches an exported node with visible content
    Target -> Target : Unfold ancestors, center and select target node
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.plugin.svg" {
    class "<plain>**±**</plain> ExportDynamicSvg" as ExportDynamicSvg {
      ~ <plain>**±**</plain> capture(\ncapture: MapViewExportCapture,\nexportText: SvgExportText,\noutputFile: Path\n)\n: DynamicSvgDocument
    }
    class "<plain>**=**</plain> DynamicSvgDocument" as DynamicSvgDocument {
      ~ <plain>**=**</plain> write(destination: Path): void
    }
  }
  ExportDynamicSvg --> DynamicSvgDocument : write to the same output path used during capture
  @enduml
  ```

  - Pass the chosen HTML output path through `ExportDynamicSvg.capture`.
    Use the normalized absolute parent directory of that path to make
    absolute targets relative. Direct test callers of `capture` pass
    their output paths too.
  - In `ExportDynamicSvg`, use the parsed URI from `NodeLinks.getValidLink`
    to decide whether to rewrite each exported node's `linkHref`. For a
    `freeplane:` URI without an authority whose raw path starts with
    `/%20/`, replace the initial `freeplane:/%20` with `file:` for the
    eligibility and same-map checks. Keep the remaining URI text, not
    the decoded path, so spaces and escaped delimiters keep their
    meaning. If the resulting URI is not a valid absolute file URI,
    leave the original link unchanged. A link qualifies if its URI
    after this step is hierarchical with either the `file:`
    scheme or no scheme and no authority, and its raw path ends in
    `.mm` (case-insensitive). A fragment-only link has no such path.
    For a saved local source map, resolve eligible relative paths
    against the source map URL solely to identify links back to that
    map. Compare the normalized file scheme, authority, and path,
    ignoring query and fragment. Do not rewrite links back to the
    source map. An unsaved map has no source file to compare against.
  - Replace the qualifying link's `.mm` suffix with `.html`. Keep a
    path that is already relative as written apart from the suffix. For
    an absolute target, use the corresponding `file:` URL. Resolve a
    slash-rooted link against the source HTML file URL, keeping its
    Windows drive if the link does not specify another drive.
  - Compute a relative filesystem path from the source HTML directory
    to the target HTML path, without checking that the target exists.
    Encode the path as a relative URI, with `/` separators. Preserve
    the target filename and keep the raw query and fragment unchanged.
    If the filesystem roots differ or an equivalent relative file URI
    cannot be formed, write the absolute `.html` file URL instead.
    Write nonqualifying links unchanged, including non-map and same-map
    `freeplane:` links.
    Still omit links on nodes without visible content. Do not check
    whether the other `.html` file exists; the reader must export the
    target map to the corresponding path. Do not change the manifest
    schema.
  - In `dynamic-svg.html`, once fonts are ready and the initial layout
    and fit have run, look up a nonempty URL fragment as a node ID.
    Decode URI escapes as for a same-map link. If the ID matches an
    exported node with visible content, use the existing reveal,
    center, and select behavior, including the usual **Notes** update.
    A folded node can be revealed; a node without exported content
    cannot. If there is no match, keep the initial view unchanged.
    Keep `at(...)` fragments in the URL but do not evaluate them.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `ExportDynamicSvgTest`
      - **+** `rewritesLinksToOtherLocalMaps`: Export relative and
        `file:` links with and without a node fragment, and a
        `freeplane:/%20/` link with a node fragment, escaped path and
        query. Check the manifest suffix change, including uppercase
        `.MM`, and the path from the source HTML directory for absolute
        links. Export the source map to a different directory to check
        that absolute links use the chosen HTML location, not the
        source map location. Verify the unchanged directory for links
        that were already relative, URI escaping, query, and fragment.
        Check that the source node links still point to `.mm`.
      - **+** `keepsAbsoluteHtmlLinkWhenRelativePathIsUnavailable`:
        Export a local map with a link to another map on a network file
        share. Verify that `linkHref` is an absolute `file:` URL with
        the `.html` suffix, the original query, and the node fragment.
      - **+** `keepsOtherLinkDestinationsUnchanged`: Check manifest
        values for a fragment-only link, relative, `file:`, and
        `freeplane:/%20/` links that resolve back to the source map,
        HTTP(S) links to `.mm`, other schemes, `freeplane:` links not
        in the supported format, and non-map paths (including a
        `freeplane:/%20/` link).
    - **±** `DynamicSvgBrowserTest`
      - **+** `opensTargetNodeInAnotherExport`: In one local export,
        click the icons for a relative link and a `freeplane:/%20/` link
        to a folded node in a second export after moving both exports
        without changing their relative locations. For each, verify
        that the new tab opens the moved `.html` path with the node ID,
        the target branch unfolds, the target centers and is selected,
        and the source selection does not change.
      - **+** `keepsInitialViewWhenLinkedNodeIsNotExported`: Open a
        local export at a fragment identifying a filtered-out node, a
        fragment identifying an unknown node, and an `at(...)`
        fragment. Check that the export opens without error and that
        initial folding, fit, and selection are the same as when the
        export is opened without a fragment.
      - **=** `internalLinksRevealAndCenterTargets`: A same-map link
        icon still unfolds, centers, and selects its target in the
        current tab.
      - **=** `relativeLinksWorkAfterMovingTheDirectoryTree`: A link to
        an existing `.html` file still opens from the moved directory.
