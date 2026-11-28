# Task: Search and navigate Preferences

- **Ticket:** [#3037](https://github.com/freeplane/freeplane/issues/3037)
- **Scope:** Add the **search preferences** button to Preferences and support
  navigation from its results. Regular Command Search is out of scope.
- **Motivation:** A search started in Preferences should help find a preference
  without leaving the dialog or interfering with changes being edited there.
- **Scenario:** Click **search preferences** in Preferences and type a query in
  the dialog titled **search preferences**. Results are preferences only;
  there are no **Preferences**, **Menu items**, or **Icons** scope checkboxes.
  Press Enter or double-click a result. The search dialog closes, and the same
  Preferences dialog selects the matching tab and highlights the selected
  preference. Pending edits remain intact.
- **Constraints:** Searching and selecting a result must not write shared
  Command Search settings or apply or discard Preferences edits.
- **Briefing:** The `freeplane` module owns the Swing Preferences dialog and
  Command Search. `OptionPanel` owns the tab and property controls;
  `CommandSearchDialog` owns search input and result activation.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class OptionPanel {
        + highlight(String selectedProperty): void
      }
      class PreferencesDialogLauncher
      PreferencesDialogLauncher --> OptionPanel : builds
    }
    package features.commandsearch {
      class CommandSearchAction {
        + actionPerformed(ActionEvent e): void
      }
      class CommandSearchDialog {
        ~ CommandSearchDialog(\nFrame parent,\nDefaultComboBoxModel<String> sharedSearchHistory\n)
      }
      class PreferencesItem {
        ~ execute(InputEvent event): void
        + openPreferences(): void
      }
      CommandSearchAction --> CommandSearchDialog : owns
      CommandSearchDialog --> PreferencesItem : activates
    }
    PreferencesItem ..> PreferencesDialogLauncher : opens new Preferences via MModeController
  }
  @enduml
  ```

  ```plantuml
  @startuml
  actor User
  participant "Command Search" as Search
  participant "Preferences" as NewPreferences
  User -> Search : activate a Preferences result
  Search -> NewPreferences : open a new dialog on the matching tab\nand highlight the preference
  @enduml
  ```

  On `1.13.x`, Preferences has no **Search** button. The reviewed fork commit
  `ee63f095c1721897fdfd7a50871245636bc19dcf` does not pass `git apply --check`
  on `1.13.x`; its parent `1a80010fb08cad4cf22ae7bf3b5e1b0620a49e69` does.
  The parent adds the button and same-dialog navigation. The reviewed commit
  adds shared property writes on opening and restores values from the
  `windowClosed` event. That event can overwrite a change applied by
  Preferences **OK**. The parent does not contain that override.

  `OptionPanelTest` checks pending Preferences edits and resets but does not
  exercise a displayed dialog. `PreferencesDialogLauncherTest` checks how
  those edits are applied. `FrameResynchronizerPopupFactoryTest` provides an
  existing example of Swing tests running with a display. The README's
  Command Search screenshot shows regular Command Search, which is unchanged.
  No project glossary is tracked.
- **Analysis:**
  - Fix the scope to Preferences because this entry point is for finding a
    preference, not for finding menus or icons.
  - Close Command Search on result selection so that control returns to the
    same Preferences dialog. Do not show **Close after execute** for this
    entry point.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class "<plain>**±**</plain> OptionPanel" as OptionPanel {
        + <plain>**=**</plain> highlight(String selectedProperty): void
      }
      interface "<plain>**+**</plain> PreferencesNavigator" as PreferencesNavigator {
        + <plain>**+**</plain> show(String tabIdentifier, String propertyName): void
      }
      OptionPanel ..> PreferencesNavigator : supplies callback
    }
    package features.commandsearch {
      class "<plain>**±**</plain> CommandSearchAction" as CommandSearchAction {
        {static} + <plain>**±**</plain> KEY: String
        + <plain>**=**</plain> actionPerformed(ActionEvent e): void
        + <plain>**+**</plain> showForPreferences(\nWindow owner,\nPreferencesNavigator preferencesNavigator\n)\n: void
      }
      class "<plain>**±**</plain> CommandSearchDialog" as CommandSearchDialog {
        ~ <plain>**±**</plain> CommandSearchDialog(\nFrame parent,\nDefaultComboBoxModel<String> sharedSearchHistory\n)
        ~ <plain>**+**</plain> CommandSearchDialog(\nWindow parent,\nDefaultComboBoxModel<String> sharedSearchHistory,\nPreferencesNavigator preferencesNavigator\n)
      }
      class "<plain>**=**</plain> PreferencesItem" as PreferencesItem {
        ~ <plain>**=**</plain> getTabIdentifier(): String
        ~ <plain>**=**</plain> getPropertyName(): String
      }
      CommandSearchAction --> CommandSearchDialog : owns
      CommandSearchDialog --> PreferencesItem : reads selected tab and property
    }
    OptionPanel ..> CommandSearchAction : opens with owner and callback
    CommandSearchDialog --> PreferencesNavigator : navigates within owner
  }
  @enduml
  ```

  ```plantuml
  @startuml
  actor User
  participant "Preferences" as Preferences
  participant "search preferences" as Search
  User -> Preferences : click search preferences
  Preferences -> Search : open owned dialog
  User -> Search : enter query
  Search -> User : show matching Preferences results
  User -> Search : press Enter or double-click a preference
  Search -> Preferences : select tab and highlight preference
  destroy Search
  @enduml
  ```

  Keep the button's existing placement and `FindAction.icon`. Use the
  button's preferred size rather than stretching it to fill its container.
  Use `OptionPanel.search_button` for both the button text and the dialog
  title, in English and French. Regular Command Search retains its title.
  Use the fork parent's tab selection and highlighting in `OptionPanel`; pass a
  `PreferencesNavigator` callback directly rather than looking it up through
  the focus or ownership chain. Keep one Command Search dialog per entry
  point; repeated clicks in the same Preferences dialog raise its search
  window rather than opening another.

  For Command Search opened from Preferences, use `PreferencesIndexer`
  without consulting or writing the shared scope properties. Keep
  **Search whole words only** as a dialog-local checkbox, initially cleared;
  its state affects matching only in that dialog. Use the selected
  `PreferencesItem`'s tab identifier and property name for navigation and
  dispose of Command Search in the same event. A query without a selected
  preference, including selection of the result-limit message, does not
  navigate. Escape and the window close button dismiss search without
  navigating. Do not route a Preferences result through accelerator
  assignment. Keep regular Command Search's existing matching, activation,
  and property handling.

  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `PreferencesSearchTest`
      - **+** `searchPreferencesButtonKeepsItsPreferredSize`: Widen Preferences
        under FlatLaf. Verify that the button keeps its preferred size and does
        not fill the width of the dialog.
      - **+** `searchPreferencesTitleMatchesButtonText`: Click
        **search preferences** and verify that the dialog has the same title.
      - **+** `searchFromPreferencesShowsOnlyPreferences`: Click
        **search preferences** with the saved Preferences scope disabled and
        the other scopes enabled. Check the matching results and the absence
        of scope and close controls. Click **search preferences** again and
        verify that the same search window is used.
      - **+** `enterShowsPreferenceInSameDialogWithPendingEdits`: Edit a
        preference, search for a preference on another tab, and press Enter.
        Check that Command Search closes, only the original Preferences dialog
        remains, the matching tab and preference are shown, and the pending
        edit has not been discarded or applied.
      - **+** `doubleClickShowsPreferenceInSameDialog`: Double-click a
        preference result and check that Command Search closes and highlights
        the preference on the matching tab in the original dialog.
      - **+** `enterWithoutSelectedPreferenceDoesNotNavigate`: Press Enter
        without a result and with the result-limit message selected; assert no
        navigation or dismissal in either case.
      - **+** `dismissingSearchReturnsWithoutNavigating`: Dismiss Command Search
        with Escape or the window close control and check that the original
        Preferences dialog stays on its current tab.
      - **+** `okAppliesCloseAfterExecuteEditWhileSearchIsOpen`: With the saved
        **Close after execute** value off, open search, turn that preference on
        in Preferences, and click **OK**. Check the new value after the child
        dialog's `windowClosed` event has run.
      - **+** `wholeWordsOnlyAffectsSearchOpenedFromPreferences`: Toggle
        **Search whole words only** and verify that results change only in the
        search opened from Preferences. After it closes, verify that regular
        Command Search retains its title, still uses its saved options, and
        leaves unset properties unset.
