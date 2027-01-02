# Task: Eliminate remaining exceptions in menu and plugin tests

- **Task Identifier:** 2026-12-29-plugin-tests
- **Scope:** Address the 47 stack traces and two single-line exception
  warnings from the successful `gradle build --info` at `0fa4a99887`.
  Cover SVG preferences, menu construction, SVG export and AI recovery.
  Javadoc errors and browser test coverage are separate concerns.
- **Motivation:** Passing tests can take the wrong path when a required
  service is missing. Other tests deliberately cause failures but run
  through application reporting. Both make new failures harder to spot.
- **Constraints:**
  - Refactor untestable code first, then test the resulting decisions.
    Keep integration coverage where the interaction itself matters.
    Do not depend on desktop focus, timing or test order.
  - Preserve production behavior and diagnostics. Do not suppress
    exceptions, filter output, skip tests or weaken assertions. Verify
    the intended cause, recovery and absence of unintended effects.
  - Run each affected group independently and together with related
    tests. Save both output streams from the final `gradle build --info`
    run and use targeted searches for failures, stack frames and
    single-line exceptions. Confirm the affected tests actually ran.
    A passing build alone does not demonstrate clean test output.

## Subtask: Verify SVG preferences without unrelated language controls

- **Status:** review
- **Scope:** Verify loading, migration and saving of SVG text output
  and replacement fonts in `SvgReplacementFontPropertyTest` without
  initializing unrelated preferences. Verify separately that a failed
  font lookup preserves the saved replacement.
- **Motivation:** Five tests produced 36 null pointer exceptions because
  the language control tried to split a missing `locales` property.
  The font discovery failure produced one additional trace. These are
  different failures even though they occur in the same test class.
- **Briefing:** The two SVG controls follow the PDF text option under
  Environment / export. Discovery can finish after the panel opens.
- **Research:** The fixture loads every control for each edit, including
  the language list. The asynchronous fallback logs before it returns an
  empty list. No README or architecture decision changes are needed.

  ```plantuml
  @startuml
  participant OptionPanelBuilder as Builder
  participant SvgTextOutputProperty as Text
  participant SvgReplacementFontProperty as Font
  participant LogUtils as Log
  Builder -> Builder : read all declarations, including languages
  Text -> Builder : register after PDF text
  Font -> Builder : register after SVG text
  Font -> Log : report failed discovery
  @enduml
  ```
- **Analysis:** Creating controls directly removes the unrelated settings
  dependency. A separate registration check retains the placement contract.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgTextOutputProperty" as Text {
      {static} ~ <plain>**±**</plain> register(options: OptionPanelBuilder): void
      {static} ~ <plain>**+**</plain> create(): SvgTextOutputProperty
    }
    class "<plain>**±**</plain> SvgReplacementFontProperty" as Font {
      {static} ~ <plain>**±**</plain> register(\noptions: OptionPanelBuilder,\nfamilies: CompletableFuture<List<String>>\n)\n: void
      {static} ~ <plain>**+**</plain> creator(\nfamilies: CompletableFuture<List<String>>\n)\n: IPropertyControlCreator
      {static} ~ <plain>**+**</plain> discoverFamilies(\ndiscover: Supplier<List<String>>,\nonFailure: Consumer<Throwable>\n)\n: CompletableFuture<List<String>>
    }
    Font --> Text : registration path
  }
  @enduml
  ```

  Share the factories between registration and editing. Keep the existing
  one-argument discovery method as the production warning policy. Notify
  the caller once before returning an empty list, without changing worker
  dispatch or event-thread updates.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `SvgReplacementFontPropertyTest`
      - **+** `registersTextOutputAndReplacementAfterPdfText`: use the
        actual PDF declaration and check both neighboring controls.
      - **±** `loadsSvgTextOutputFromSettingsFiles`: retain imported choices.
      - **±** `migratesTheSavedEmbeddingChoiceBeforeOpeningPreferences`:
        retain migration before editing.
      - **±** `savesEachSvgTextOutputWithoutChangingTheReplacement`:
        preserve the replacement on each edit and reopen.
      - **±** `usesInstalledFontsForAnUnknownSvgTextOutput`: keep fallback.
      - **±** `savesOneReplacementFontForBothSvgFormats`: share the choice.
      - **±** `opensPreferencesWhileReplacementFontsAreBeingDiscovered`:
        retain asynchronous choice updates and edits.
      - **±** `keepsTheSavedReplacementWhenDiscoveryFails`: require one
        failure wrapping the injected cause and preserve the saved choice.

## Subtask: Verify menu construction without an unimplemented operation

- **Status:** review
- **Scope:** Identify why `MenuBuilderAcceptanceTest.test` reaches an
  unimplemented operation and verify that the intended menu is built
  without relying on a failed call to expand a UI component.
- **Motivation:** The menu count assertion passed despite a single-line
  `RuntimeException: Method not implemented` warning from
  `OneTouchCollapseResizer.setExpanded`.
- **Briefing:** The desktop mind map and style modes request the scroll
  pane. The headless mode needs the actions but not the pane.
- **Research:** Startup constructs the resizer even for a hidden toolbar.
  Its request to move focus fails on the headless map view manager.
  Startup isolation checks also run here and must remain in place.
  No README or architecture decision changes are needed.

  ```plantuml
  @startuml
  participant HeadlessMModeControllerFactory as Mode
  participant MIconController as Icons
  participant OneTouchCollapseResizer as Resizer
  participant HeadlessMapViewController as Views
  Mode -> Icons : install icon actions
  Icons -> Resizer : wrap toolbar
  Resizer -> Views : moveFocusFromDescendantToSelection
  Views --> Resizer : unsupported operation
  @enduml
  ```
- **Analysis:** Defer only the scroll pane and its listeners. The toolbar
  remains available to the menu builder regardless of construction order.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.icon.mindmapmode {
    class "<plain>**±**</plain> MIconController" as Icons {
      + <plain>**±**</plain> MIconController(modeController: MModeController)
      + <plain>**±**</plain> getIconToolBarScrollPane(): JComponent
    }
  }
  @enduml
  ```

  Create and cache the original scroll pane, scrollbar settings and
  collapsible box on first request. Keep focus and error handling intact.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `MenuBuilderAcceptanceTest`
      - **±** `test`: build the real menu structure, verify that the
        main menu owns the populated bar and retain startup isolation.

## Subtask: Verify SVG export recovery and preservation of existing data

- **Status:** review
- **Scope:** In `SvgExportFontLayoutTest`, verify that failed font or
  glyph handling leaves destination files intact and that painting
  failures restore the original fonts and layout. In
  `ExportDynamicSvgTest`, verify that a note rendering error is
  reported without preventing export.
- **Motivation:** Failed replacement, glyph encoding and painting cases
  produced seven traces. An invalid note formula produced a separate
  single-line exception warning. Successful export alone cannot show
  whether the intended error reached the caller.
- **Briefing:** A static export writes SVG. A dynamic export writes HTML
  and can continue with an error message in one note.
- **Research:** Both exporters open error dialogs, but only static export
  logs the full exception. Dynamic note rendering logs just the message.
  The tests mock dialogs to inspect symptoms. No README or architecture
  decision changes are needed.

  ```plantuml
  @startuml
  participant ExportSvg as Static
  participant ExportDynamicSvg as Dynamic
  participant LogUtils as Log
  participant UITools as UI
  Static -> Log : export failure
  Static -> UI : error
  Dynamic -> UI : formatted error
  Dynamic -> Log : note failure
  Dynamic -> Dynamic : render error in note
  @enduml
  ```
- **Analysis:** Keep real rendering and files to catch data loss. Bind
  reporting to each exporter so tests can require the original failure
  and the message without intercepting application services.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> ExportSvg" as Static {
      ~ <plain>**±**</plain> ExportSvg()
      ~ <plain>**+**</plain> ExportSvg(onFailure: BiConsumer<String, Exception>)
      + <plain>**±**</plain> export(branches: List<NodeModel>, chosenFile: File): void
    }
    class "<plain>**±**</plain> ExportDynamicSvg" as Dynamic {
      ~ <plain>**±**</plain> ExportDynamicSvg()
      ~ <plain>**+**</plain> ExportDynamicSvg(\nonFailure: BiConsumer<String, Exception>,\nonNoteFailure: Consumer<Exception>\n)
      + <plain>**±**</plain> export(branches: List<NodeModel>, chosenFile: File): void
      - <plain>**±**</plain> captureNote(\nrecord: JsonObject,\nmodel: NodeModel,\nvisible: boolean,\ntext: TextController,\nnoteView: JLabel\n)\n: void
    }
  }
  @enduml
  ```

  Bind the existing logs and dialogs in the default constructors. Preserve
  cursor restoration, graphics disposal, summary warnings and error text.
  Deliver a transformation failure once before writing the note fallback.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `SvgExportFontLayoutTest`
      - **±** `restoresOriginalFontsAndLayoutAfterExport`: check the exact
        paint failure and restoration after both success and failure.
      - **±** `leavesDestinationUnchangedWhenTheReplacementIsUnavailable`:
        check the invalid choice, guidance, original bytes and absent file.
      - **±** `leavesDestinationUnchangedWhenAGlyphImageCannotBeEncoded`:
        verify the graphics failure and encoding attempts without losing
        data in either format or text mode.
    - **±** `ExportDynamicSvgTest`
      - **±** `reportsNoteRenderingErrorsWithoutFailingTheExport`: verify
        the exact transformation failure, note fallback and sibling.
      - **=** `reportsWriteFailureWithoutReportingSuccess`: keep the
        production dialog and cursor checks.

## Subtask: Verify AI fallback behavior without invoking error reporting

- **Status:** in-progress
- **Scope:** Verify that `Java8BootstrapActivatorTest` detects registration
  of the incompatible mode when startup fails, that
  `ChatHistoryHyperlinkHandlerTest` rejects malformed links without
  loading them and that `AiPromptStoreTest` gets empty state for the
  obsolete array format.
- **Motivation:** These three recovery cases each printed a trace.
  The tests need to distinguish their intended failure from an unrelated
  error that produces the same fallback.
- **Briefing:** The Java 8 bootstrap loads the runtime on supported Java
  versions. Link activation can fail before navigation. Prompt files
  now store an object, not the old top-level array.
- **Research:** The current checks exercise production logging and assert
  only the fallback. No README or architecture decision changes are needed.

  ```plantuml
  @startuml
  participant Java8BootstrapActivator as Startup
  participant ChatHistoryHyperlinkHandler as Link
  participant AiPromptStore as Store
  participant LogUtils as Log
  Startup -> Log : severe before incompatible registration
  Link -> Log : warn on failure to create or open link
  Store -> Log : severe before returning empty state
  @enduml
  ```
- **Analysis:** Each operation owns its own recovery policy. Pass the
  original failure to its caller rather than replacing the global logger.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    package bootstrap {
      class "<plain>**±**</plain> Java8BootstrapActivator" as Startup {
        + <plain>**±**</plain> start(context: BundleContext): void
        ~ <plain>**+**</plain> start(\ncontext: BundleContext,\nonFailure: Consumer<Exception>\n)\n: void
      }
    }
    package chat.ui {
      class "<plain>**±**</plain> ChatHistoryHyperlinkHandler" as Link {
        ~ <plain>**±**</plain> createListener(): HyperlinkListener
        ~ <plain>**+**</plain> createListener(\nonFailure: Consumer<Exception>\n)\n: HyperlinkListener
      }
    }
    package prompt {
      class "<plain>**±**</plain> AiPromptStore" as Store {
        ~ <plain>**±**</plain> loadState(): PersistedState
        ~ <plain>**+**</plain> loadState(onFailure: Consumer<IOException>): PersistedState
      }
    }
  }
  @enduml
  ```

  Bind the existing severity, message and exception in the application
  entry points. Keep the existing catch boundaries and order of recovery.
  Do not reinterpret the obsolete format as a valid empty prompt list.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `Java8BootstrapActivatorTest`
      - **±** `startRegistersIncompatibleModeExtensionWhenRuntimeActivatorInstantiationFails`:
        verify the exact reflection failure, one attempt and the correct
        incompatible registration message.
    - **±** `ChatHistoryHyperlinkHandlerTest`
      - **±** `malformedDescriptionDoesNotLoadUri`: require one failure
        creating the link and no navigation.
    - **±** `AiPromptStoreTest`
      - **±** `loadState_returnsEmptyStateForObsoleteArrayShape`: verify
        a type mismatch for the persisted state and empty prompts, draft
        and selection.
