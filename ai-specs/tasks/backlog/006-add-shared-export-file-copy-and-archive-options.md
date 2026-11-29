# Task: Add shared HTML export file-copy and ZIP options

- **Task Identifier:** 2026-11-13-export-options
- **Scope:** Add shared options for HTML, Branch as HTML,
  XHTML (JavaScript version), XHTML (Clickable map image version), and
  Dynamic SVG (HTML) exports:
  - Optional ZIP output containing the generated HTML and accompanying
    files, while retaining the existing non-ZIP output.
  - An independent setting for including regular files directly
    referenced by relative hyperlinks, applicable with or without ZIP.
  - An independent setting for downloading HTTP(S) images still
    referenced by URL in generated HTML and rewriting those references
    to the included copies, applicable with or without ZIP.
  - Configure all three new options in Preferences. Add a button in the
    export dialog that opens their preferences section, rather than
    adding option checkboxes to the file chooser.
  - Files needed to display the exported content remain included
    independently of hyperlink-target copying. HTTP(S) images still
    referenced by URL follow the separate download setting. Already
    embedded images remain included. Image references can come from
    node properties or from HTML or Markdown in node core, details, or
    notes included by the selected exporter.
  - Include the supporting automated tests and any required translation
    and documentation updates in this task.
- **Motivation:** Allow HTML and accompanying files to be distributed
  together without requiring ZIP, and allow linked local documents to be
  included explicitly rather than automatically. Shared options avoid
  implementing different file-copy and archive behavior in each HTML
  exporter.
- **Scenario:** The export dialog provides a button to open the
  preferences section for these options. Saved preference values apply
  to subsequent exports rather than being reset for each export. An
  HTML export can be written as ordinary HTML with its accompanying
  files, or as a ZIP containing that output. Independently
  of ZIP, including directly referenced relative hyperlink targets can
  be enabled or left disabled. Independently of both choices, HTTP(S)
  images still referenced by URL in generated HTML can be downloaded
  into the output and their references rewritten to those copies.
  When downloading is disabled, those HTTP(S) URLs remain unchanged.
  Local files needed to display the exported content and already
  embedded images remain included regardless of either setting.
  Copied hyperlink targets remain inside the directory containing the
  exported HTML, with their source directory structure preserved
  rather than flattened. Exported references are rewritten as needed to address
  those copies using relative paths; the original map remains
  unchanged. A local image displayed by exported node core, details,
  or notes remains included when hyperlink-target copying is disabled,
  whether its reference comes from a node property, HTML, or Markdown.
  An image referenced only as a hyperlink target follows the
  hyperlink-target copy setting. If a local file cannot be copied,
  export continues with at most a warning; the image or hyperlink
  target may remain unavailable. A ZIP recipient extracts the output
  before opening its HTML.
- **Constraints:**
  - Keep each HTML export's existing non-ZIP output available. ZIP is
    optional, not a replacement for that output.
  - Leave Java Applet and user-defined XSLT exports unchanged.
  - Use saved preferences for the three new options; do not reset them
    when opening the export dialog. Do not duplicate their controls in
    the file chooser or relocate existing preferences.
  - Determine image requirements from content included by the selected
    exporter; do not copy images from content that the exporter omits.
  - Default the setting for including relative hyperlink targets to
    disabled. It is independent of ZIP and HTTP(S) image downloading.
  - When HTTP(S) image downloading is disabled, leave HTTP(S) image
    URLs in generated HTML unchanged. The setting does not remove
    images already embedded by the exporter.
  - Limit hyperlink-target copying to directly referenced regular local
    files. Do not recursively follow links inside those files or include
    whole directories.
  - Keep copied files inside the directory containing the exported
    HTML. Preserve their source directory structure rather than
    flattening. Rewrite exported references to those copies as needed,
    keeping the references relative. Do not change the original map.
  - Recipients extract ZIP output before opening its HTML in a browser.
  - The options must be useful for existing HTML exports independently of
    the dynamic SVG exporter. Neither task requires the other to ship.
- **Briefing:** Core export registration and destination selection use
  `ExportController`, `ExportDialog`, and `IExportEngine`. HTML writers
  include `ExportToHTML`, `ExportBranchesToHTML`, the configured
  `ExportWithXSLT` actions, and discovered `XsltExportEngine` instances.
  `ExportDynamicSvg` is in `freeplane_plugin_svg` and already produces a
  self-contained HTML file.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "features.export.mindmapmode" {
      class ExportDialog {
        ~ export(Component parentframe, List<NodeModel> branches): void
      }
      interface IExportEngine {
        + export(List<NodeModel> nodes, File toFile): void
      }
      class ExportToHTML
      class ExportBranchesToHTML
      class ExportWithXSLT
      class XsltExportEngine
    }
    package "plugin.svg" {
      abstract class ExportVectorGraphic
      class ExportDynamicSvg
    }
    ExportDialog --> IExportEngine : invokes selected exporter
    ExportToHTML ..|> IExportEngine
    ExportBranchesToHTML ..|> IExportEngine
    ExportWithXSLT ..|> IExportEngine
    XsltExportEngine ..|> IExportEngine
    ExportVectorGraphic ..|> IExportEngine
    ExportDynamicSvg --|> ExportVectorGraphic
  }
  @enduml
  ```

  - `ExportDialog` chooses an exporter by its file filter, proposes an
    extension, confirms overwriting the selected destination, and calls
    `IExportEngine.export`. The interface returns no output-file list
    or success result. The inspected HTML exporters handle errors
    internally rather than returning an outcome to the dialog.
  - `ExportToHTML` and `ExportBranchesToHTML` call
    `MapClipboardController.saveHTML`, which uses `MindMapHTMLWriter`.
    Both open the generated HTML after writing. The map exporter also
    copies icons when `export_icons_in_html` is enabled.
  - `freeplane/src/editor/resources/xml/ExportWithXSLT.xml` configures
    HTML actions for `toxhtml.xsl`, `freeplane2html.xsl`, and
    `freeplane2applet.xsl`. Their accompanying files are declared using
    `files_to_copy`, `file_prefix`, `copy_icons`, and related properties.
    `ExportWithXSLT` writes these into `<HTML filename>_files`; some
    actions also generate an image or copy a map.
  - `XsltExportEngineFactory` discovers additional stylesheet-based
    exports from configured directories. `XsltExportEngine` writes the
    transformed output directly to the selected file.
  - `ExportDynamicSvg` writes one HTML file through
    `DynamicSvgDocument`, preserves relative hyperlinks as written,
    and does not open the generated file automatically. Its existing
    tests use native capture and parameterized browser verification.
  - `README.md` links to external documentation. It contains no project
    document list or instructions for these export options. No project
    glossary was found in the inspected `freeplane`,
    `freeplane_plugin_svg`, or `ai-specs` paths.
- **Analysis:**
  - Use three implementation subtasks: local file copying, optional
    HTTP(S) image downloading, then optional ZIP output, so that each
    option is independently usable and testable and ZIP can reuse the
    preceding file handling.
  - Limit the options to the five built-in HTML export variants listed
    in Scope, so that they do not add applet or user-defined stylesheet
    requirements.
  - Put all three new options in Preferences and provide a button in
    the export dialog that opens their section, so that the file
    chooser does not duplicate the preference controls.
  - Treat local images used to display exported content as required
    display files regardless of whether their references come from
    node properties, HTML, or Markdown in node core, details, or notes.
    Hyperlink-target copying does not control their inclusion.
  - Make downloading HTTP(S) images still referenced by URL in generated
    HTML a separate option, independent of hyperlink-target copying
    and ZIP, so that including local files does not implicitly enable
    HTTP(S) image downloading.
  - Keep copied files beneath the directory containing the exported
    HTML and rewrite exported references as needed, so that parent
    directory references cannot cause copying outside that directory.

## Subtask: Copy files referenced by relative hyperlinks
- **Status:** in-progress
- **Scope:** Add the shared preference for copying directly referenced
  regular local files with ordinary non-ZIP HTML output and an export
  dialog button that opens its preferences section. Include HTML
  exporter integration and handling of required local display images
  from exported node properties, HTML, and Markdown in node core,
  details, and notes. Include automated tests and required translation
  and documentation updates. HTTP(S) image downloading and ZIP output
  are not part of this subtask.
- **Motivation:** Allow HTML and directly linked local documents to be
  distributed together without requiring ZIP output.
- **Constraints:**
  - Failure to copy a local display file or a relative hyperlink target
    selected for copying must not fail the export. Continue copying
    other files; report copy failures with at most warning severity.
- **Research:**

  ```plantuml
  @startuml
  participant MindMapHTMLWriter
  participant TextController
  loop Exported HTML or enabled Markdown in node core, details, and notes
    MindMapHTMLWriter -> TextController : getTransformedObjectNoFormattingNoThrow(node, nodeProperty, content)
    TextController -> TextController : Apply registered content transformations\n(MarkdownRenderer when enabled)
    TextController --> MindMapHTMLWriter : Transformed content
    MindMapHTMLWriter -> MindMapHTMLWriter : Write HTML content, including image references
  end
  @enduml
  ```

  - `MarkdownRenderer` uses `Marked.marked` to produce HTML. The
    Markdown plugin registers the transformer and the content types
    for details and notes. `MindMapHTMLWriter` writes the transformed
    HTML body directly; it does not discover or copy image files from
    that body. Node hyperlink and image properties alone therefore do
    not account for the image references in this output.
  - `MindMapHTMLWriter` reads node hyperlinks through
    `NodeLinks.getLinkAsString`. It changes links ending in `.mm` to
    `.mm.html`; it also writes icon references under `icons/`.
    Copying a referenced map file is therefore not automatically the
    same operation as supplying the file addressed by the written link.
- **Analysis:**
  - Continue export after local file-copy failures and treat them as
    warnings at most.

## Subtask: Add optional HTTP(S) image downloading
- **Status:** backlog
- **Scope:** Add an independent option for downloading HTTP(S) images
  still referenced by URL in generated HTML and rewriting those
  references to the included copies. When disabled, leave those URLs
  unchanged. Preserve already embedded images. Include automated tests
  and required translation and documentation updates. ZIP output is
  not part of this subtask.
- **Motivation:** Allow exported HTML to display those images without
  network access, without coupling downloads to hyperlink-target
  copying.

## Subtask: Add optional ZIP output for HTML exports
- **Status:** backlog
- **Scope:** Add optional ZIP output containing the generated HTML and
  accompanying files. Preserve the independent choices for
  hyperlink-target copying and HTTP(S) image downloading, retain
  ordinary non-ZIP output, and include automated tests and required
  translation and documentation updates.
- **Motivation:** Distribute HTML and accompanying files in one archive
  that recipients extract before opening the HTML.
