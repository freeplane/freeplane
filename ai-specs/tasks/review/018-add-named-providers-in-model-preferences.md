# Task: Add named providers in AI models preferences

- **Ticket:** [#3084](https://github.com/freeplane/freeplane/issues/3084)
- **Scope:** Let users add a provider with settings supplied by Freeplane
  or add their own named OpenAI-compatible provider. Let users show or
  hide provider names in model selectors. In Preferences → Plugins → AI,
  the **Configure** button on the **AI providers** row opens the
  Configure providers dialog. In Select provider, group OpenAI,
  OpenRouter, Requesty and Custom under OpenAI-compatible. They share
  one chat API format. Their predefined configurations supply defaults
  for discovery settings that users can change independently. Gemini
  also supplies editable discovery and supplementary metadata settings.
  Check text output and tool calling only during model discovery.
  One Capability source setting selects the source of capability
  information or disables checks without disabling discovery.
  Manually choosing None keeps the discovery filter visible, editable
  and active until the user changes or clears it.
  When published discovery settings omit the source, use the supplied
  supplementary catalog, or OpenRouter if no such catalog is supplied.
  Reject a pasted supplementary catalog if the same JSON explicitly
  selects a different source or disables capability checks.
  Show the discovery URL even when derived from the service address.
  Manually clearing that URL disables discovery but preserves the
  other discovery settings. Reset restores the default URL.
  In that dialog, let users paste one JSON object to create a provider
  configuration or update an explicitly selected configuration. An
  update keeps the reference to the predefined configuration. The
  chat API format must already be supported. The publisher need not be
  listed in Freeplane. Store a display name for each configuration in
  the new properties.
- **Motivation:** AI models repeats the service address, key, and models
  fields even for providers the user has never used. Issue #3084 shows
  why a provider name is useful in the model selector without requiring
  another settings block to be visible to everyone.
- **Constraints:** A predefined configuration supplied by Freeplane has a
  stable provider identifier. Each user configuration has its own stable
  UUID. Use that UUID, not the provider identifier or editable display
  name, for saved model selections. The display name may be empty.
  The service address shown in Configure providers is the address
  used for requests. An explicitly blank address disables use of the
  configuration. Never carry an existing API key to a different chat
  service origin. Use one key deletion question when a key is present
  and the service address gains, loses or changes origin.
  An interrupted save must not pair a changed service address with
  an earlier API key on restart.
  Preserve existing keys when both key UUIDs are absent. Do not assign
  them until the first key replacement or clearing. Keep the core
  property-file writer unchanged.
  Do not integrate AI/ML API into Freeplane, list it under Select provider,
  or promote it in bundled examples or user documentation.
- **Analysis:**
  - Protect API keys before making discovery configurable so that new
    discovery destinations cannot receive a key from another origin.
  - Make discovery configurable before adding JSON creation and updates
    so that users can inspect and edit the same settings manually. Each
    subtask includes its own tests and documentation.
- **Design:**

  **Configure providers — UI mockups**

  Views 01–04 show manual configuration through the OpenAI-compatible
  submenu, including existing configurations and Add another.
  Views 05–08 show creation
  through Select provider → Paste JSON…, a validation error, the corrected
  JSON, and the editable configuration. The selected configuration's
  header shows Update from JSON… beside Copy UUID and Delete. The
  example uses a fictional service. Its JSON illustrates the UI,
  not a finalized file format.

  ![Manual configuration and Paste JSON](../../mockups/configure-providers.svg)

## Subtask: Add providers by name and show only their settings

- **Status:** review
- **Scope:** Open Configure providers from the AI providers row in the AI
  section. List configurations on the left and edit only the selected
  configuration on the right.
  Offer preconfigured providers and user-named OpenAI-compatible providers
  under Select provider. Show provider names by default in the chat,
  assistant profile and prompt model selectors. Let users hide them
  with one preference. Allow users to choose among multiple configurations
  of the same preconfigured provider, add another configuration, or
  delete an individual one.
  Store an editable display name for each configuration, including Custom,
  in the new properties. Preserve existing configurations and saved model
  selections on upgrade. Let a plugin supply its own Preferences control
  for multiple properties. Exclude every property registered for
  `secrets.properties` from Preferences Save.
- **Motivation:** Users can configure more than one unlisted provider
  without adding unused providers' fields to Preferences.
- **Scenario:** In Preferences → Plugins → AI, a user with an OpenRouter
  key clicks **Configure** next to **AI providers**. Configure providers
  opens with OpenRouter in the list on the left. Clicking it shows its
  settings on the right. OpenAI has only Freeplane defaults:
  it appears under Select provider but not in the list. Choosing OpenAI adds
  it to the list and shows its settings before the user enters a key.
  Choosing OpenRouter under Select provider lets the user click an existing
  name or choose Add another. The latter selects a new configuration
  with an unused suggested name such as OpenRouter 2. The user can keep,
  change, or clear the name. Switching between configurations preserves
  edits. Copy UUID copies the selected configuration's UUID for a script.
  Renaming the configuration does not change its UUID.

  OK in Configure providers returns to Preferences. Reopening Configure
  providers shows the pending edits. The user changes the name again,
  then cancels Configure providers. Only the second change is discarded.
  After Preferences OK, the list and, by default, the model selector
  show the saved names.
  An empty name uses the provider's default name. Two unlisted
  OpenAI-compatible providers with different names and service addresses
  appear under their respective names rather than under Custom.

  The user clears **Show provider name in model selector** just below
  the AI providers row and clicks Preferences OK. Instead of
  `OpenRouter: openai/gpt-4.1-mini`, the selector shows
  `openai/gpt-4.1-mini`. The selection still uses the same account.

  The user selects an OpenRouter configuration and clicks Delete.
  Cancelling the confirmation changes nothing. Confirming removes it from
  the list. Even after OK in Configure providers, Preferences Cancel keeps
  the saved configuration, API key and model selection. Preferences OK
  applies the deletion. OpenRouter remains under Select provider. A selected
  model from the deleted configuration stays visible as unavailable until
  the user selects another model.
- **Glossary:**
  - **Configuration UUID:** the persistent identity of one provider
    configuration, not the provider identifier or editable display name.
    - A saved model selection pairs this UUID with the model ID.
    - Copy UUID exposes it to scripts without exposing the API key.
  - **Configuration display name:** the editable name of one configuration.
    - A blank name uses the provider's default name for display. Numbering
      distinguishes matching labels without changing the saved names.

  ```mermaid
  flowchart LR
    selection[Saved model selection] -->|references| id[Configuration UUID]
    id -->|identifies| config[Provider configuration]
    config -->|has editable| name[Display name]
    config -->|uses| provider[Provider]
  ```

- **Briefing:** The AI plugin owns provider settings, model discovery,
  script selection, and request routing. Freeplane core owns the shared
  Preferences dialog, clipboard access, and property storage. A provider
  identifier selects provider behavior; a configuration UUID selects one
  account. The same model ID can be offered by more than one account.
- **Research:**

  ```plantuml
  @startuml
  participant OptionPanel as P
  participant PreferencesDialogLauncher as L
  participant ApplicationPropertyStore as S
  P -> L : OK: changed values and removals
  L -> S : via ResourceController: save OpenRouter properties
  @enduml
  ```

  ```plantuml
  @startuml
  participant ChatModelSelector as M
  participant AIModelCatalog as C
  participant AIProviderConfiguration as R
  M -> C : getAvailableModels(allowsRefresh)
  C -> R : getOpenAICompatibleConfigurations()
  C --> M : descriptors with provider name and model name
  M -> R : setSelectedModelValue(openrouter|model)
  @enduml
  ```

  ```plantuml
  @startuml
  participant AIChatModelFactory as F
  participant AIProviderConfiguration as R
  participant OpenAiChatModel as O
  F -> R : getOpenAICompatibleConfiguration(openrouter)
  R --> F : OpenRouter service address and API key
  F -> O : build with baseUrl, apiKey and modelName
  @enduml
  ```

  `Activator` loads the plugin's `preferences.xml` and fixed defaults.
  It protects the plugin properties and registers `ai_openrouter_key`
  for separate persistence. `ApplicationPropertyStore.isPropertySetByUser`
  checks normal and secret properties, not inherited defaults. Preferences
  Cancel closes without calling `writeProperties`. OK collects changes and
  removals from `PropertyBean` controls; `OptionPanelBuilder.addCreator`
  can register a plugin control, but that alone does not collect multiple
  properties from it. Preferences Save is separate from OK:
  `OptionPanel.saveOptionsToFile()` writes all non-null `PropertyBean`
  values to a `.freeplaneoptions` file. `SecretProperty.getValue()` returns
  the password field's contents even while the field is masked.
  `ApplicationPropertyStore.persistedInSecretsFilePropertyKeys` records
  registrations independently of saved values. `Activator` registers all
  six provider keys and `ai_mcp_token`. `ResourceController` exposes
  registration but no membership check. Separate persistence in the
  secrets file does not filter this export. Preferences
  Load sets values on controls; applying the values still requires OK.
  `ApplicationPropertyStoreTest` separately verifies that registering a
  secret for separate persistence does not itself protect it from reads.
  The existing Defaults button calls `resetToDefault()` on every
  `PropertyBean`. `PreferencePropertyResetControl` sets its default value
  in the dialog and marks the user override for removal on OK. This
  includes the fixed provider fields; there is no configuration UUID list
  in the current dialog.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    class AIModelSelection {
      - String providerName
      - String modelName
      + getProviderName(): String
    }
    class AIModelDescriptor {
      + getSelectionValue(): String
    }
    class AIProviderConfiguration {
      + getOpenAICompatibleConfiguration(\nString providerName\n)\n: OpenAICompatibleProviderConfiguration
    }
    class OpenAICompatibleProviderConfiguration {
      + getProvider(): OpenAICompatibleProvider
      + getServiceAddress(): String
      + getModelsAddress(): String
      + getApiKey(): String
    }
    enum OpenAICompatibleProvider
    AIModelDescriptor --> AIModelSelection : encodes selection
    AIProviderConfiguration --> OpenAICompatibleProviderConfiguration : reads one per provider
    OpenAICompatibleProviderConfiguration --> OpenAICompatibleProvider : identifies provider
  }
  @enduml
  ```

  Chat, assistant profiles and prompts use `AIModelSelector`. Its editor
  takes the selected text from the caller. The drop-down, sort order and
  filter use `AIModelDescriptor.getDisplayName()` directly. Changing only
  the editor would leave provider names in the drop-down.

  `AIModelCatalog` uses the provider name in descriptors for both explicit
  and discovered models. `AiRequestConfigurationResolver` validates that
  provider; `AIChatServiceFactory` calls `AIChatModelFactory` to build the
  client. `AIChatPanel` recognizes changes to fixed provider properties.
  `AIChatModelFactoryTest.createsEachOpenAICompatibleProviderWithOwnConfiguration`
  checks client fields for one account per provider, not requests to two
  accounts of the same provider.

  ```plantuml
  @startuml
  participant Activator as A
  participant AIModelListPreferenceMigration as M
  participant ResourceController as R
  participant AIChatPanel as C
  A -> R : add plugin defaults
  A -> M : migrate older model lists
  M -> R : copy overrides and remove older names
  A -> R : protect properties and register secret names
  A -> C : construct chat panel
  @enduml
  ```

  `AIProviderConfiguration` reads a valid `ai_selected_model` first,
  then the older pair `ai_provider_name` and `ai_model_name`.
  `ChatModelSelector` can write a missing default during list refresh.
  The fixed fields appear in `preferences.xml` in OpenAI, OpenRouter,
  Requesty, Custom, Gemini, Ollama order. Only Custom can override the
  model-list address. Ollama uses the suffix `api_key`, not `key`.

  `AssistantProfileStore` reads `ai-assistant-profiles.json`.
  `AiPromptStore` reads saved prompts and the dialog draft in
  `ai-prompts.json`. `ChatTranscriptStore` reads individual compressed
  records under `ai-chats` when listing or opening chats. Its normal
  save updates the timestamp and can move a record. The stores write
  independently of Preferences. `AiPromptStoreTest` and
  `ChatTranscriptRecordTest` also exercise string selections predating
  the nested `modelSelection` object.

  `ApplicationPropertyStore.saveProperties` opens `auto.properties`
  and then `secrets.properties` for direct overwrite. Each write catches
  exceptions without reporting failure to the caller. A return from
  `ResourceController.saveProperties()` does not prove that either
  write succeeded. Registering a key for secret persistence can move a
  value from normal properties to secret properties in memory before
  either file changes.

  The public scripting API `AiModelSelection.explicit(providerName,
  modelName)` accepts a provider identifier rather than a configuration
  UUID. `AiRequestMappings` copies it into the plugin selection. Unlike a
  saved profile, a new script request has no saved configuration to migrate.
  `freeplane_plugin_ai/README.md` documents the current OpenRouter and
  Ollama property names. No project `glossary.md` or `glossary.adoc` was
  found.
- **Analysis:**
  - Label the menu button **Select provider ▾** because choosing a provider
    can open an existing configuration or add a new one.
  - Offer all preconfigured providers under Select provider so that users
    can find them without seeing every provider's settings at once.
  - When a preconfigured provider already has configurations, show their
    names as clickable choices. Opening one requires no typing. Offer a
    separate choice to add another so that opening an existing
    configuration does not create a duplicate.
  - The AI plugin supplies the AI providers label and Configure button
    text because the button edits provider configurations.
  - Place Show provider name in model selector immediately below that
    row. Enable it by default so that the chat, assistant profile and
    prompt model selectors show the configuration display name unless
    the user chooses to hide it.
  - Open a separate dialog so that the configuration list
    stays visible on the left while the user edits one configuration on
    the right. Switching configurations must not discard edits.
  - Give a new configuration its own UUID and select it immediately so
    that naming is not a prerequisite for editing settings. Suggest an
    unused name without requiring confirmation.
  - Accept edits into Preferences on Configure providers OK. Cancel in
    Configure providers discards only that opening's edits so that earlier
    pending changes in Preferences survive.
  - Store display names in the new properties from the first subtask so
    that each configuration can show a user-chosen name instead of a fixed
    label such as Custom. Changing or clearing the name must not change
    the UUID, selected model, service address, or API key.
  - Distinguish identical configuration labels with numbers in the
    clickable list and wherever the model selector shows those labels
    so that users can tell the configurations apart.
    Do not write the numbered labels into the editable name fields.
  - Allow multiple named OpenAI-compatible providers so that adding one
    unlisted provider does not replace another.
  - Show settings when the user explicitly adds a provider or already
    has user settings for it, even if incomplete, so that configuration
    can be resumed. Freeplane defaults alone do not make settings visible.
  - Put Copy UUID in the selected configuration's editor so that a script
    author can identify that specific account even when names are identical.
  - For new explicit script requests, resolve a UUID to that configuration.
    For a name, prefer an exact configuration display name over a built-in
    provider identifier. At the same lookup step, use the first match in
    Preferences order so that duplicate names do not prompt or fail.
  - On upgrade, preserve existing user settings, even if incomplete. Bind
    saved model selections to the UUID of the corresponding configuration
    so that adding another account cannot redirect the selection. This
    applies to the default model, assistant profiles, prompts, and model
    overrides in saved chats. Without a corresponding configuration, keep
    the model unavailable; never match a later configuration by name.
  - Keep core file writing unchanged. Make provider migration repeatable
    in the AI plugin because a restart between the two writes can leave
    UUID-based settings with API keys still under their old names.
    Recover a missing key only for its original configuration.
  - Put Delete in the selected configuration's editor so that its target
    is clear. Require confirmation before removing it from the list.
  - Apply configuration additions, edits, and confirmed deletions only on
    Preferences OK so that Preferences Cancel discards all pending changes,
    including changes to stored API keys.
  - Exclude provider configurations from the dialog-wide Defaults action
    so that resetting unrelated preferences cannot clear account settings
    or keys. Keep individual field resets and confirmed Delete available.
  - Use a separate interface with required methods for controls managing
    multiple properties so that single-property controls need no optional
    methods and the plugin owns its UI and pending edits.
  - Export provider settings and UUIDs. Exclude every property registered
    for `secrets.properties` from Preferences Save so that sharing a
    `.freeplaneoptions` file does not share registered secrets, including
    provider API keys and the MCP token.
  - Skip provider settings from older `.freeplaneoptions` files and tell
    the user they were not loaded because those files have no configuration
    UUIDs and do not distinguish user settings from exported defaults.
    Load unrelated preferences as before.
  - Merge loaded configurations by UUID so that Load neither deletes
    accounts omitted from the file nor reorders existing accounts.
  - For a matching UUID on Preferences Load, retain the local API key only
    if the provider, service address, and effective model-discovery address
    are unchanged, so an import cannot redirect the key to another service.
  - Keep a model selected from a deleted configuration visible as
    unavailable so that deletion does not silently switch accounts, even
    if another configuration offers the same model.

- **Design:**

  ```plantuml
  @startuml
  participant "Configure providers" as E
  participant AIProviderConfigurationControl as P
  participant OptionPanel as D
  participant ResourceController as R
  D -> P : AI providers: Configure
  P -> E : open a copy of pending configurations
  E -> E : select, add, edit or confirm deletion
  alt Configure providers OK
    E --> P : replace pending configurations
  else Configure providers Cancel
    E --> P : leave pending configurations unchanged
  end
  alt Preferences Load
    D -> P : loadProperties: merge into pending edits
  else Preferences Save
    D -> P : getProperties: all current values
    D -> R : check secret registration for each property
    D -> D : export only non-secret properties
  else Preferences Cancel
    D -> P : discard pending values and removals
  else Preferences OK
    D -> P : getChangedProperties and getRemovedProperties
    D -> R : via PreferencesDialogLauncher:\napply changes including keys and removals
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      interface "<plain>**=**</plain> IPropertyControl" as Single
      interface "<plain>**+**</plain> IMultiPropertyControl" as Multi {
        + <plain>**+**</plain> getChangedProperties(): Map<String, String>
        + <plain>**+**</plain> getRemovedProperties(): Set<String>
        + <plain>**+**</plain> getProperties(): Map<String, String>
        + <plain>**+**</plain> loadProperties(Properties properties): void
      }
      class "<plain>**±**</plain> OptionPanel" as Panel
    }
    package plugin.ai {
      class "<plain>**+**</plain> AIProviderConfigurationControl" as Control
    }
    Multi --|> Single : extends
    Control ..|> Multi : implements
    Panel --> Multi : collects and loads properties
  }
  @enduml
  ```

  `Activator` registers `AIProviderConfigurationControl` with
  `OptionPanelBuilder.addCreator` in place of the fixed provider fields.
  Register the control under `plugins/ai`. Remove the `ai_models`
  separator from `preferences.xml`. The AI plugin supplies the translation
  keys `OptionPanel.ai_providers` for the **AI providers** row label and
  `OptionPanel.ai_configure_providers` for the **Configure** button to
  its right. Use the existing Freeplane translation resources. Keep the
  dialog title **Configure providers**. No provider text belongs in core
  Preferences code.

  Immediately after the button row, the plugin registers **Show provider
  name in model selector** with `OptionPanelBuilder.addBooleanProperty`
  under the same `plugins/ai` parent. Use the preference
  `ai_show_provider_name_in_model_selector` with default `true` in the
  plugin's `defaults.properties`. Use the usual Preferences OK, Cancel,
  Defaults, Save and Load behavior for a boolean, independently of the
  pending provider configurations.

  The provider control holds a working copy of the saved configurations
  for the lifetime of Preferences. The button opens a modal dialog owned
  by Preferences.
  Each opening starts from the control's current values, including edits
  accepted on earlier openings and values merged by Preferences Load.
  Closing the provider dialog without OK has the same effect as cancelling
  it. Neither accepting nor cancelling that dialog changes stored
  properties, starts discovery, or changes the selected model.

  All four interface methods are required. For Preferences OK, report
  additions and edits relative to the saved state, excluding
  unchanged values and names pending removal. Return removals separately,
  not as null or empty values. `OptionPanel` combines both results with
  those of existing controls for `PreferencesDialogLauncher`. Save reads
  the complete current values, including unchanged and pending values,
  without applying or clearing edits. Load passes the file properties to
  the control, which handles only its own settings.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources {
      abstract class "<plain>**±**</plain> ResourceController" as R {
        {abstract} + <plain>**+**</plain> isPropertyPersistedInSecretsFile(String key): boolean
      }
    }
    package main {
      package application {
        class "<plain>**±**</plain> ApplicationResourceController" as App {
          + <plain>**+**</plain> isPropertyPersistedInSecretsFile(String key): boolean
        }
        class "<plain>**±**</plain> ApplicationPropertyStore" as Store {
          ~ <plain>**+**</plain> isPropertyPersistedInSecretsFile(String key): boolean
        }
      }
      package applet {
        class "<plain>**±**</plain> AppletResourceController" as Applet {
          + <plain>**+**</plain> isPropertyPersistedInSecretsFile(String key): boolean
        }
      }
    }
    App --|> R : extends
    Applet --|> R : extends
    App --> Store : checks existing registration
  }
  @enduml
  ```

  In `OptionPanel.saveOptionsToFile()`, filter the export from all controls
  before writing the file. Check registration, not the field type, read
  protection, or presence of a saved value. Use the existing set in
  `ApplicationPropertyStore`, not another list. The applet does not
  register secrets and returns false. Do not filter the OK change set.

  ```plantuml
  @startuml
  participant ChatModelSelector as M
  participant AIModelCatalog as C
  participant AIProviderConfiguration as R
  M -> C : refresh after provider configurations are applied
  C --> M : configuration UUID, model name and label
  M -> R : save selected UUID and model name
  @enduml
  ```

  ```plantuml
  @startuml
  participant ResourceController as R
  participant AIChatPanel as P
  participant ChatModelSelector as C
  participant AIModelSelector as S
  participant AIProviderConfiguration as A
  R -> P : provider name preference changed on Preferences OK
  P -> C : refreshModelDisplay()
  C -> S : refreshModelDisplay()
  S -> A : showsProviderNameInModelSelector()
  S -> S : redisplay selected text and drop-down entries
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    package chat.ui {
      class "<plain>**±**</plain> AIChatPanel" as P
      class "<plain>**±**</plain> ChatModelSelector" as C {
        ~ <plain>**+**</plain> refreshModelDisplay(): void
      }
    }
    package prompt.ui {
      class "<plain>**±**</plain> AIModelOverrideSelector" as O
    }
    package model {
      class "<plain>**±**</plain> AIProviderConfiguration" as A {
        + <plain>**+**</plain> showsProviderNameInModelSelector(): boolean
      }
      package ui {
        class "<plain>**±**</plain> AIModelSelector" as S {
          + <plain>**+**</plain> refreshModelDisplay(): void
        }
      }
    }
    P --> C : refreshes chat text
    C --> S : displays chat models
    O --> S : displays prompt and profile models
    S --> A : reads display preference
  }
  @enduml
  ```

  Use one display rule in `AIModelSelector` instead of passing separate
  selected-text functions from `ChatModelSelector` and
  `AIModelOverrideSelector`. Read the preference when showing a selection
  or a drop-down entry. Refresh chat text on the Swing event thread after
  Preferences OK. Changing only this preference must not start discovery,
  replace the selected descriptor or notify a model selection listener.
  Keep the existing sort order, filter text and filter matching.

  ```plantuml
  @startuml
  participant AIChatModelFactory as F
  participant AIProviderConfiguration as R
  participant "Selected service address" as S
  F -> R : resolve selected UUID, not provider or label
  F -> S : via provider client: model and account key
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    class "<plain>**±**</plain> AIModelSelection" as S {
      - <plain>**-**</plain> String providerName
      - <plain>**+**</plain> UUID configurationId
      - <plain>**=**</plain> String modelName
      + <plain>**-**</plain> getProviderName(): String
      + <plain>**+**</plain> getConfigurationId(): UUID
    }
    class "<plain>**±**</plain> AIModelDescriptor" as D {
      + <plain>**±**</plain> getSelectionValue(): String
    }
    D --> S : encodes UUID and model name
  }
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    enum "<plain>**-**</plain> OpenAICompatibleProvider" as OldProvider
    class "<plain>**-**</plain> OpenAICompatibleProviderConfiguration" as OldConfig
    enum "<plain>**+**</plain> AIProvider" as Provider {
      <plain>**+**</plain> OPENAI
      <plain>**+**</plain> OPENROUTER
      <plain>**+**</plain> REQUESTY
      <plain>**+**</plain> CUSTOM
      <plain>**+**</plain> GEMINI
      <plain>**+**</plain> OLLAMA
    }
    class "<plain>**+**</plain> AIProviderSettings" as Settings {
      - <plain>**+**</plain> UUID configurationId
      - <plain>**+**</plain> String displayName
      - <plain>**+**</plain> AIProvider provider
      - <plain>**+**</plain> String serviceAddress
      - <plain>**+**</plain> String modelsAddress
      - <plain>**+**</plain> String apiKey
      - <plain>**+**</plain> AIModelListConfiguration modelListConfiguration
      + <plain>**+**</plain> isConfigured(): boolean
    }
    class "<plain>**±**</plain> AIProviderConfiguration" as Store {
      + <plain>**-**</plain> getOpenAICompatibleConfigurations()\n: List<OpenAICompatibleProviderConfiguration>
      + <plain>**-**</plain> getOpenAICompatibleConfiguration(\nString providerName\n)\n: OpenAICompatibleProviderConfiguration
      + <plain>**+**</plain> getConfigurations(): List<AIProviderSettings>
      + <plain>**+**</plain> getConfiguration(UUID configurationId): AIProviderSettings
    }
    Store --> Settings : reads in Preferences order
    Settings --> Provider : selects defaults and behavior
  }
  @enduml
  ```

  - Replace the OpenAI-compatible-only configuration value and enum with
    `AIProviderSettings` (one configuration) and `AIProvider` (the six
    built-in identifiers). Keep `AIProviderConfiguration` as the property
    reader. Remove its singleton Gemini and Ollama accessors; pass the
    selected settings to their discovery and chat clients. Do not copy
    accounts into per-provider fields. Incomplete settings are editable,
    not necessarily usable: Custom and Ollama need a service address;
    OpenAI, OpenRouter, Requesty, and Gemini need a key. Preserve existing
    provider-specific headers, model filtering, and request parameters.
  - `DiscoveredAIModel` and `AIModelDescriptor` carry the configuration
    UUID alongside the model ID. Construct model-catalog cache keys with
    the UUID, effective addresses and existing authentication fingerprint;
    keep the shared OpenRouter metadata catalog independent of accounts.
    Construct labels from current settings, not cached account names.
    In `AIChatPanel`, replace fixed-property checks with UUID-property and
    configuration-list checks. Coalesce changes on the Swing event thread;
    do not discard a refresh that arrives during a model-list load. Apply
    results only for the current configuration set.
  - Store added configurations in `ai_provider_configuration_ids`, a
    comma-separated list of UUIDs in display order. An empty list means no
    configurations. Under `ai_provider_<uuid>_`, store `provider` (the
    fixed provider identifier), `name`, `service_address`, `models`, and
    `models_address` for the existing Custom model-list override. Retain
    the existing provider defaults and model-list syntax. Only `key`
    uses the secrets file; register its property name before the first
    Preferences Save or Preferences OK, including for newly added or
    loaded UUIDs. Registration must not persist the pending value. Apply
    the existing read and modification protections to UUID-based
    properties on startup and before exposing new properties. Never use
    a display name in a property key. A rename changes only `name`.
    Keep the UUID list even for configurations with no fields set.
    On Preferences OK, use `ResourceController.removeUserProperty` for
    deleted fields rather than writing empty placeholders.
  - In `OptionPanel.resetAllPropertiesToDefaults()`, leave the provider
    configuration list and all its fields unchanged in Preferences,
    including pending edits. Reset unrelated preferences as before. An
    individual field reset affects only that field in that configuration;
    it does not delete the configuration or change its UUID. Field resets
    follow the same OK and Cancel rules as other edits.
  - Preferences Save writes the current configuration UUID list and the
    non-secret fields of each configuration to `.freeplaneoptions`.
    Loading this export on a fresh installation restores the UUIDs and
    settings but supplies no API keys.
  - When a `.freeplaneoptions` file contains fixed provider fields but no
    `ai_provider_configuration_ids` property, Load skips those fields,
    including API keys, and tells the user that provider settings were not
    loaded. Leave saved configurations and pending account edits unchanged;
    load unrelated preferences into the dialog as before. This rule applies
    to Preferences Load, not to upgrading the installation's own settings.
  - For a file with `ai_provider_configuration_ids`, Preferences Load
    merges into the control's pending configurations.
    Update matching UUIDs in place. Keep existing UUIDs in their current
    order, leaving configurations absent from the file unchanged. Append
    new UUIDs in file order. Do not match by display name. Preferences OK
    saves the merged list; Preferences Cancel discards the merge.
  - For a matching UUID, compare the provider identifier and both effective
    addresses before and after Preferences Load. Resolve defaults and any
    model-list address override before comparing. If all three match,
    retain the local key even when the display name or model list changes.
    Otherwise clear the pending key. Load alone does not write to the
    secrets file or start discovery against the imported address.
    Preferences Cancel keeps the saved settings and key. Preferences OK
    applies the imported settings without a key unless the user entered
    a replacement.

  - In Configure providers, list explicitly added configurations and
    existing user settings, including incomplete configurations, on the
    left in Preferences order. Show only the selected configuration's
    fields on the right. Clicking a name switches the editor by UUID
    without creating a configuration or losing changes to the previous
    one. With no configurations, show no account fields.
  - Use the translation key `ai_select_provider` for **Select provider**
    and append a single ▾ to the button label in the AI plugin.
    The menu lists all preconfigured providers and Custom. If there
    are existing configurations for the chosen provider, offer clickable
    names and Add another. Clicking a name selects the existing list entry.
    For the first configuration or Add another, append and select a new
    UUID and suggest an unused name such as OpenRouter 2. Allow an empty
    or duplicate name.
  - Delete in the editor removes the selected configuration only after
    confirmation. Preferences Cancel discards pending additions, edits and
    deletions, including key changes. On Preferences OK, remove deleted
    UUIDs and their properties, including keys. Refresh model choices from
    the complete saved configuration set, not from partial updates.
  - If `name` is empty use the provider's default display name. Number
    colliding labels consistently in the list, Select provider choices and
    model selectors that show provider names. Never store display numbering
    in names or selections.
    Persist `ai_selected_model` as `<uuid>|<model>`; split at the first
    separator. Explicit models and discovery results must both carry the
    originating configuration UUID through the catalog and selector.
  - Apply the display preference in `AIModelSelector` to the selected
    value and the drop-down entries in chat, assistant profiles and
    prompts. When enabled, show the configuration display name followed
    by a colon, a space and the complete model ID. When disabled, omit
    that prefix. Never strip any part of the model ID, including text
    before a slash. Preserve the free model indicator, unavailable models
    and Use current model. When two configurations offer the same model,
    keep both entries even when hiding the prefix makes their text
    identical. Changing the preference affects only display, not saved
    names, UUIDs, selection, routing or provider configuration.
  - Copy UUID in the editor copies only the selected configuration's
    UUID to the clipboard as plain text, with no label or
    quotes. Use the existing `MapClipboardController.setClipboardContents`
    text-copy path with `StringSelection`, as `CopyIDAction` does. Copy
    only the UUID, never the API key. Copying neither applies pending
    edits nor selects a model. Keep UUIDs out of the model selector.
  - Keep `AiModelSelection.explicit(String providerName, String modelName)`.
    For a new script request, a UUID string identifies only that UUID.
    For a name, first look for an exact configuration display name across
    all configurations. Only if none matches, look for a built-in provider
    identifier. In each name lookup, use the first match in the saved
    `ai_provider_configuration_ids` order, without prompting. Pass the
    resolved UUID to request processing. Do not apply name lookup to a
    saved model selection, including one whose configuration was deleted.
  - Validate a request and construct its chat client against the selected
    UUID. Use the fixed provider identifier only to choose the protocol,
    discovery behavior, defaults, and activation rule. Two accounts of the
    same provider can have different addresses, keys, and model lists.
    Renaming one must not change its route. If its UUID is missing, report
    the model unavailable without sending a request. Apply the same rule
    to Gemini and Ollama while retaining their existing clients.

  **Upgrade of the installation's own properties**

  ```plantuml
  @startuml
  participant Activator as A
  participant AIModelListPreferenceMigration as L
  participant AIProviderConfiguration as P
  participant ResourceController as R
  A -> R : add provider defaults
  A -> L : migrate historical model lists
  A -> P : migrate provider settings before chat and prompt initialization
  alt No migration UUID
    P -> R : inspect user properties including secrets
    P -> R : register and protect UUID properties
    P -> R : migrate settings, keys and default selection
  else Migration UUID present
    P -> R : restore protections and secret registrations
    loop Each remaining fixed API-key property
      P -> P : derive original UUID from migration UUID and provider
      alt Original UUID listed, provider unchanged and UUID key absent
        P -> R : copy key to its registered UUID property
      end
      P -> R : remove obsolete fixed key property
    end
  end
  @enduml
  ```

  - Run the existing model-list migration first. It maps
    `ai_openrouter_model_allowlist`, `ai_gemini_model_list` and
    `ai_ollama_model_allowlist` to the corresponding `ai_<provider>_models`.
    A user-set destination takes precedence. Continue discarding known
    historical defaults, not user overrides.
  - Keep one installation-local UUID in `ai_provider_migration_id` in
    `auto.properties`. Its presence means the configuration list has
    migrated, even when `ai_provider_configuration_ids` is empty. It does
    not prove that `secrets.properties` was written. Do not give it an
    inherited default. Protect it against reading and modification like
    the other AI properties. Exclude it from Preferences Save, Load,
    Defaults and configuration deletion.
  - Generate this UUID once. For the original configuration of each
    provider, use `UUID.nameUUIDFromBytes` on the UTF-8 bytes of the
    migration UUID, a colon and the trimmed provider identifier in
    lowercase (`Locale.ROOT`). Use the same calculation when reading an
    old reference, not the current provider list or display names. Only
    the UUIDs in the configuration list represent actual accounts.
    Without an original account the calculated UUID has no settings.
    Newly added accounts always get fresh random UUIDs, never calculated
    ones. A provider identifier alone must not produce the same account
    UUID on two independent installations.
  - If the migration UUID is absent, inspect the six fixed prefixes with
    `ResourceController.isPropertySetByUser`. Include a configuration if
    any listed source field is user-set, including a key alone or an
    incomplete configuration. Neither inherited defaults nor a saved model
    selection alone creates a configuration. Preserve the original
    Preferences order, skipping absent providers.

    | Fixed prefix | `provider` | Key suffix | Extra suffix |
    |---|---|---|---|
    | `ai_openai_` | `openai` | `key` | — |
    | `ai_openrouter_` | `openrouter` | `key` | — |
    | `ai_requesty_` | `requesty` | `key` | — |
    | `ai_custom_` | `custom` | `key` | `models_address` |
    | `ai_gemini_` | `gemini` | `key` | — |
    | `ai_ollama_` | `ollama` | `api_key` | — |

  - For each included row, use one UUID for all fields. Under
    `ai_provider_<uuid>_`, set `provider` as shown. Leave `name` unset
    to display the provider default. Copy user-set `service_address` and
    `models` from every prefix and `models_address` from Custom with the
    same suffix. Do not materialize inherited values as user overrides.
    Register the destination `key` for secret persistence before copying
    the key suffix shown above, including `ai_ollama_api_key`. Preserve
    raw field values and model-list syntax. Leave `ai_mcp_token`,
    `ai_thinking_effort`, `ai_temperature` and unrelated settings alone.
  - On first upgrade, convert the default before the first selector
    refresh. Prefer a valid `ai_selected_model` over the older provider
    and model pair. Preserve an existing UUID reference. Otherwise split
    at the first `|` and
    replace only the provider identifier with the original configuration
    UUID. Use the complete older pair only when no valid selection exists.
    Without either input, do not manufacture a default during migration.
  - Once the UUID properties and selection are prepared in memory, remove
    the old user properties with `ResourceController.removeUserProperty`.
    Include the fixed fields in the table, their API keys, Custom's extra
    field and the superseded `ai_provider_name` and `ai_model_name` pair.
    Keep defaults available for field resets. Use the existing property
    save mechanism without changing the order or handling of file writes.
  - With a migration UUID, do not rebuild the configuration list or
    reconvert the default. Before any discovery or requests, check the
    six old API-key names for user-set values. For each, derive the
    original UUID as above. Copy the old value only if that UUID is in
    the current list, its `provider` matches the source provider and
    `isPropertySetByUser` is false for its UUID-based `key`. An explicitly
    stored empty key counts as present. Never search for another account
    by provider or name. Remove the obsolete fixed key after handling it,
    even when no copy is needed. A second restart with both files updated
    must leave all configurations, keys and selections unchanged.
    This handles interruption between completed file writes, not loss or
    corruption of either file.
  - Convert saved selections in memory when their containing record is
    read. Do not scan or rewrite the chat directory on upgrade. Reading
    or listing records must not change files, timestamps or chat IDs.
    Write the UUID representation on the next normal save of each record.
    Already converted selections bypass conversion on every subsequent
    read, including after a rename, deletion or new account creation.
  - For stored `AIModelConfiguration` JSON, write `modelSelection` with
    `configurationId` (a UUID string) and `modelName`. Handle the older
    `modelSelection.providerName` in assistant profiles, prompts, prompt
    drafts, chat overrides and assistant profile entries within chats.
    Also convert `AiPrompt.modelSelectionValue` and
    `ChatTranscriptRecord.selectedModelOverride` from their old string
    forms. Normalize the prompt's selection string and nested selection
    together. In `ScriptAiRequestService`, pass the resolved UUID for a
    saved prompt, never a provider name for fresh script lookup.
    Preserve thinking effort, temperature and absent overrides. An
    unresolved explicit reference remains unavailable, never inherited
    or matched by a later provider identifier or display name.

  - **Living documents:**
    - `freeplane_plugin_ai/README.md` — users configuring OpenRouter or
      Ollama; update: show AI providers and Configure in Preferences →
      Plugins → AI, Select provider, separate configurations, service address
      and key fields, the two OK actions and the provider name checkbox.
    - `freeplane_api/src/main/java/org/freeplane/api/ai/AiModelSelection.java`
      — script authors; update: document the accepted UUID and name inputs,
      the lookup order, the first-match rule, and how to reach Copy UUID
      via AI providers → Configure in Preferences → Plugins → AI.

- **Test specification:**
  - **Automated tests:**
    - **±** `OptionPanelTest`
      - **+** `okCombinesSingleAndMultiplePropertyChanges`: edit a single
        property and load values into a control managing several properties.
        Click OK. Check the feedback receives only additions and changes,
        including a changed secret, with removals in a separate set.
      - **+** `saveExcludesRegisteredSecretsFromAllControls`: use Save with
        a registered secret in each kind of control. Check neither name
        nor value appears in the file. Check unchanged and edited non-secret
        values are present and pending changes still apply on OK.
    - **±** `ApplicationPropertyStoreTest`
      - **+** `secretRegistrationDoesNotRequireASavedValue`: register a
        property before setting it. Verify the registration check is true
        before the first write and after removal, and false for a property
        protected only against reading and modification.
    - **+** `ProviderConfigurationPreferencesTest`
      - **+** `copyUuidCopiesOnlyTheChosenConfigurationUuid`: select the
        second of two configurations with the same display name, click its
        Copy UUID button, and assert the clipboard text equals its UUID.
        Rename the configuration and repeat; the copied UUID is unchanged.
      - **+** `addProviderShowsOnlyTheChosenConfiguration`: with defaults
        only, verify that the AI section shows AI providers to the left
        of Configure and no separate AI models section. Click Configure
        and verify that Configure providers opens with an empty list and
        no account fields. Click **Select provider ▾** and choose OpenRouter.
        Its entry is selected on the left and its fields appear on the right
        before a key is entered. No other provider appears in the list.
      - **+** `providerNameCheckboxFollowsConfigureAndDefaultsToChecked`:
        verify the checked Show provider name in model selector checkbox
        is on the very next row. Clear it and cancel Preferences; it stays
        checked. Clear it and click OK; it stays unchecked after restart.
        Verify Save and Load preserve the choice and Defaults restores
        the checked state without changing the configurations.
      - **+** `customConfigurationsKeepSeparateNamesAndModelListAddresses`:
        verify that Select provider ▾ is fully visible at non-default scale.
        Add two Custom configurations with distinct names and model-list
        addresses. Verify both names and addresses after restart.
      - **+** `choosingAnExistingConfigurationDoesNotAddAnother`: click an
        existing name under Select provider. Verify the list is unchanged
        and the editor shows that account. Choose Add another. Verify the
        new entry is selected and suggests an unused name. Edit its name
        and key, switch accounts and back using the list, and verify both
        edits survived and the original account was not changed.
      - **+** `providerDialogCancelKeepsPreviouslyAcceptedEdits`: edit a
        name and key, click OK in Configure providers and verify storage
        and selection are unchanged. Reopen, verify the edits, then change
        the name and confirm deletion. Cancel Configure providers. Reopen
        and verify the first name and key remain. Click OK in both dialogs
        and verify only those accepted edits persisted.
      - **+** `emptyAndDuplicateNamesRemainDistinctAfterReopening`: commit
        two configurations with the same label. With provider names shown,
        check both numbered choices and model prefixes, unchanged editable
        names, and distinct UUIDs.
        Repeat with empty names and the default provider label.
      - **+** `dialogDefaultsLeaveProviderConfigurationsUnchanged`: with
        two accounts, edit one name, click OK in Configure providers and
        change an unrelated preference. Click Preferences Defaults. Verify
        the unrelated field resets but the pending name remains. Click
        Preferences OK and reopen; verify both UUIDs, order, names,
        addresses, keys and model lists.
      - **+** `fieldResetAffectsOnlyTheChosenAccountField`: reset one
        account's service address to its provider default. Accept the edit
        in Configure providers. Verify Preferences Cancel keeps the saved
        override; repeat with Preferences OK and verify only that address
        changes, not either UUID, API key or the other account.
      - **+** `preferencesExportContainsConfigurationsButNotApiKeys`: use
        Preferences Save after accepting a newly added account and key in
        Configure providers, with another key already saved. Also enter an
        MCP token. Inspect the exported file for the UUIDs, provider
        settings and an unrelated non-secret preference. Verify the file
        contains neither the names nor the values of the API-key and MCP
        token properties. Load the file on a fresh installation and click
        Preferences OK. Verify the same UUIDs and settings were restored
        without provider keys.
      - **+** `loadingOlderPreferencesSkipsProviderSettingsAndTellsTheUser`:
        rename an account and click OK in Configure providers. Load an
        older export containing a different address and key under fixed
        provider fields and an unrelated preference. Verify the notice,
        the pending name and the loaded unrelated value. After Preferences
        OK and reopen, verify the name and unrelated value were saved,
        no account was added, and the
        original UUID, address and key are unchanged.
      - **+** `loadUpdatesMatchingUuidsAndAppendsNewOnesInFileOrder`:
        start with UUIDs A, B, C. Load D, C, E, A with edited names for
        C and A. After OK and reopen, the order is A, B, C, D, E. The
        edited names belong to A and C; B and its key are unchanged.
        Repeat from the original setup with Cancel instead of OK: A, B, C
        retain their original settings and neither D nor E is saved.
      - **+** `loadKeepsTheKeyWhenOnlyNameAndModelsChange`: load an export
        with the same UUID, provider and effective addresses but a new name
        and model list. Click OK and reopen: the new settings use the
        original key.
      - **+** `loadClearsTheKeyWhenProviderOrAddressChanges`: for a matching
        UUID, change just the provider, just the service address, or just
        the model-discovery address. Reopen Configure providers after Load.
        Verify the key field is blank and the old key was neither sent nor
        removed from storage. Cancel Preferences and reopen: the original
        settings and key remain. Repeat with Preferences OK: the
        imported settings persist without the old key.
      - **+** `newAccountKeyIsStoredOnlyInSecretsFile`: enter different
        test keys for two accounts and click OK in both dialogs. Inspect
        the normal and secrets files: only the secrets file has the keys,
        under the respective UUIDs. Reopen, delete one account and accept
        both dialogs; its secret is absent and the other key is unchanged.
      - **+** `cancelKeepsSavedConfigurationsAndKeys`: add, rename, change
        a key, and confirm a deletion. Click OK in Configure providers,
        then cancel Preferences. Reopen and compare the saved fields,
        UUIDs, keys and selection.
      - **+** `onlyConfirmedDeletionAppliedWithOkRemovesTheConfiguration`:
        cancel Delete once and verify the selected entry remains. Confirm
        deletion and click OK in both dialogs. Verify only the chosen
        entry and key are gone, its model remains unavailable, and the
        provider is still offered under Select provider.
    - **±** `AIChatPanelScriptRequestTest`
      - **+** `providerNamePreferenceRefreshesOnlyTheChatDisplay`: change
        the saved preference with the chat panel listener registered.
        Check that the open selector updates without a model list reload.
    - **±** `ChatModelSelectorTest`
      - **+** `hidingProviderNameKeepsTheCompleteSelectedModelId`:
        apply the preference to an existing chat selector. Check the
        selected text and drop-down with names shown, hidden and shown
        again. Preserve the complete model ID, free model indicator and
        selection UUID without triggering a new selection or discovery.
        With two accounts offering the same model, keep both choices and
        verify that selecting the second still saves its UUID.
    - **±** `AIModelSelectorTest`
      - **+** `hidingProviderNamesPreservesSortingAndFiltering`: verify
        the same order and matching entries before and after the change,
        including an active filter matching a configuration display name.
    - **±** `AIModelOverrideSelectorTest`
      - **+** `promptAndProfileSelectorsRespectProviderNameVisibility`:
        check the selected text and drop-down of the selector shared by
        prompts and assistant profiles in both states. Preserve Use current
        model, unavailable model text and the selected UUID.
    - **+** `ProviderConfigurationRequestTest`
      - **+** `nativeProviderAccountsUseTheirOwnAddressesAndCredentials`:
        exercise Gemini and Ollama separately with two accounts offering
        the same model. Via the catalog and selector, choose each account
        and assert discovery and chat reach only its service using the
        existing provider protocol, including Ollama without a key.
      - **+** `oldDiscoveryResultDoesNotRestoreADeletedAccount`: hold an
        account's discovery response, delete that configuration and apply,
        then release the response. Its models must not reappear; a saved
        selection of one of them remains unavailable.
      - **+** `scriptSelectsByProviderNameOrConfigurationUuidString`: with
        one OpenRouter configuration, submit the same explicit script
        request first with `openrouter`, then with its UUID as a string.
        Both requests reach that configuration's test service and model.
      - **+** `scriptPrefersDisplayNameToBuiltInProviderIdentifier`: put
        an OpenRouter configuration first and a Custom configuration named
        `openrouter` second. A script requesting `openrouter` reaches only
        the Custom configuration's service. Requesting the first UUID
        reaches only the OpenRouter configuration's service.
      - **+** `scriptUsesFirstMatchInPreferencesOrder`: exercise duplicate
        display names and, separately, two configurations with the same
        built-in provider identifier but no matching display name. In each
        case only the first matching account receives the script request.
      - **+** `renamedAccountSendsTheRequestOnlyToItsOwnServiceAddress`:
        configure two OpenRouter accounts on separate loopback HTTP servers
        with distinct test keys and the same model. Select the second model
        in the selector, rename that account, apply, and send a chat
        request. Only the second server receives it; assert the bearer key
        and model in its HTTP request, not just fields of the chat client.
      - **+** `hiddenProviderNamesKeepRequestsOnTheSelectedAccount`: with
        names hidden, offer the same model from two accounts. Choose the
        second entry in the drop-down and send a request. Verify the saved
        UUID, model ID, destination and key, and no call to the first service.
      - **+** `deletedAccountDoesNotSendThroughAnotherAccount`: commit
        deletion of the selected account. Attempt a request with the saved
        selection; neither server receives it.
      - **+** `discoveredModelsKeepTheirOriginatingAccount`: discover the
        same model at both test services. Check each GET uses its own key
        and selecting either result routes chat to the matching service.
    - **=** `AIModelListPreferenceMigrationTest`
      - **=** `discardsEveryKnownHistoricalDefault`: ignore bundled lists
        from earlier versions, including an empty Ollama allowlist.
      - **=** `copiesDifferentLegacyOverrideAndRemovesOldKey`: preserve an
        edited OpenRouter allowlist before assigning UUIDs.
      - **=** `preservesExistingNewValueAndRemovesOldKey`: prefer a user-set
        Gemini models value over its older list.
    - **+** `ProviderConfigurationUpgradeTest`
      - **+** `upgradeMapsAllSixProvidersInPreferencesOrder`: start with
        distinct addresses, lists and keys at the six fixed prefixes.
        Include Custom's model-list address and Ollama's API key. Upgrade
        and restart. Verify six distinct UUIDs in the original order,
        default display names, exact field values, and every key under
        its own UUID only in the secrets file. Check both files for
        obsolete fields, including the old selection pair. Verify
        unrelated settings and the MCP token are unchanged.
      - **+** `restartBetweenPropertyWritesRecoversOnlyTheOriginalKey`:
        start with migrated `auto.properties` and the previous complete
        `secrets.properties`. Include two accounts of the same provider.
        Restart and verify the fixed key goes only to the original UUID
        before discovery. Persist both property files and restart again.
        Verify the old name is
        gone, the key is only in the secrets file, and the migration UUID,
        account UUIDs, order, other keys and selection have not changed.
      - **+** `retryPreservesAnExistingUuidKey`: supply both a fixed key
        and a different UUID key. Repeat with an explicitly stored empty
        UUID key. After restart and save, verify the UUID value is unchanged
        in each case and the obsolete key is absent.
      - **+** `retrySkipsMissingOrMismatchedAccounts`: leave a fixed
        key without its original provider configuration. Exercise an
        empty list, another account with the same provider and name, and
        the original UUID with a different provider. Verify no account is
        added, no key is copied and the obsolete key is removed.
      - **+** `independentUpgradesDoNotShareAccountUuids`: upgrade two
        independent installations with the same provider. Verify distinct
        account UUIDs. Save and Load preferences between them; the imported
        UUID is appended, the local migration ID is neither exported nor
        changed, and each original selection still resolves locally.
      - **+** `oldChatFirstOpenedAfterRestartUsesTheOriginalAccount`:
        leave a compressed chat unopened through upgrade, rename the
        original account and add another with the original name. Restart.
        List and open the chat. Verify the override and assistant profile
        entry reference the original UUID, with no change to the file,
        timestamp or chat ID. Save normally and inspect the resulting
        compressed JSON for UUID references instead of provider names.
        Repeat with the original account deleted before the first read:
        neither reference may use the replacement account.
      - **+** `olderStringSelectionsBecomeUuidReferencesOnSave`: load
        `modelSelectionValue` in a prompt and its draft and
        `selectedModelOverride` in a chat. Verify the correct UUIDs in
        memory and in nested JSON after saving, with the old string
        fields absent. Run the saved prompt through the scripting API
        with a conflicting display name and verify the original route.
      - **+** `keyAloneCreatesAnAccountButHistoricalDefaultsDoNot`:
        migrate a key-only account, an edited historical list and a known
        historical default for three different providers. Verify only the
        first two have UUIDs and inherited addresses remain inherited.
      - **+** `defaultSelectionUsesStoredValueBeforeTheOlderPair`: set
        conflicting valid choices, including a model ID containing `|`.
        Verify the stored choice keeps the entire model ID. Repeat with
        only the older pair, with neither input and with an existing
        UUID selection. Verify the pair, absence and UUID respectively.
      - **+** `upgradePreservesIncompleteSettingsButNotDefaultsAlone`:
        a user-entered model list without a key survives reopening;
        a provider with only Freeplane defaults has no configuration.
      - **+** `savedSelectionsKeepTheirAccountAfterAnotherIsAdded`:
        load a pre-upgrade default model, assistant profile, prompt, and
        saved chat override. Add a second configuration offering the same
        model. Reopen each selection and verify its original model and
        configuration UUID, not the UUID of the second account.
      - **+** `upgradedAccountIsNotRecreatedAfterDeletion`: upgrade a
        legacy account, restart and verify its UUID did not change. Delete
        the only account, apply and restart. Verify the list is empty,
        the migration ID is unchanged and the key has not returned.
      - **+** `upgradingOnlyChangesExplicitModelReferences`: reopen saved
        configurations with explicit and inherited model choices. Verify the
        rewritten explicit choice contains its UUID and model name, the
        inherited choice is still absent, and thinking effort and
        temperature are unchanged in both cases.
      - **+** `missingConfigurationStaysUnavailableAfterAddingSameProvider`:
        upgrade a saved model selection without a corresponding
        configuration. Add the same provider and model afterward; the old
        selection remains unavailable until the user selects a model.

- **Implementation notes:**
  - **Tradeoffs:**
    - Preferences applies changed properties before removing old keys.
      A background read between those steps could pair an imported address
      with the previous key. Discovery and chat workers therefore wait for
      the Swing event thread to read the configuration properties together.
      Only the property read requires that wait, not the network request.

## Subtask: Protect API keys when service addresses change

- **Status:** review
- **Scope:** Protect the API key of each existing or manually added
  configuration when editing or resetting its service address, saving
  settings, restarting Freeplane and requesting model lists.
  Manual creation and address reset show the predefined service
  address, if any. Manually clearing the address leaves it blank for
  every provider. The configuration remains editable and can be saved,
  but offers no models and makes no requests until an address is set.
  With an existing key, ask the same question about deleting it when
  setting the first service address, changing the origin or clearing
  the address. Declining keeps the previous pending address and key.
  Check a manual address edit when it ends, not while typing. Check
  a reset immediately. Cancel and window close discard the current
  dialog's edits without prompting for key deletion.
  Preserve existing keys on upgrade when neither file has a key UUID.
  Once a key is assigned, replaced or cleared, check for matching
  UUIDs across the two files on restart. Never send or restore a
  mismatched key.
  Never send the chat API key to another discovery origin.
- **Motivation:** The editor can retain a key after changing its
  destination. A visibly empty address can also conceal a request
  to a predefined service.
- **Scenario:** A user changes an OpenRouter configuration to another
  service and supplies that service's key. Resetting the address would restore
  OpenRouter's origin. Freeplane asks before clearing the new key.
  Declining leaves the other service's address and key intact. Confirming
  restores the OpenRouter address with an empty key field. Manually
  entering the OpenRouter address has the same effect. No prompt
  appears during typing. When the user moves to the key field, Freeplane
  asks before the user enters a replacement. Clicking Cancel or closing
  Configure providers directly from the address field instead discards
  the edit without asking.

  An OpenRouter configuration initially shows
  `https://openrouter.ai/api/v1`. The user enters a key, then deletes
  the address. Typing a replacement at the same origin before leaving
  the field keeps the key without prompting. Leaving the field blank
  instead prompts to clear the key. Declining restores the address and
  key. Confirming leaves both blank. After saving and restarting, the
  address is still blank and the configuration makes no requests.
  Resetting the address visibly restores the OpenRouter address.
  For Custom and Ollama, reset shows an empty address because neither
  has a predefined service address. If the user enters a key first
  and then sets the address, Freeplane asks the same question:
  **Delete the API key?** No leaves the address blank and keeps the key.
  Yes accepts the address and clears the key. The user can then enter
  the key for that address.

  After upgrading, the user can still use the existing key without
  entering it again. Renaming the configuration and restarting does
  not change the key. The user then confirms a new chat origin and
  clears the old key for the first time. Saving
  stops after the new address is saved but before the old key is
  removed from the secrets file. On restart Freeplane treats the key
  as absent. It never sends the old key to the new origin. If a key
  is required, the user must enter one before using the configuration.
  Other configurations with matching settings and keys still work.
- **Glossary:**
  - **Origin:** the scheme, host and effective port of a URL.
    - An omitted port uses the scheme's default port. Different paths
      on the same origin do not change where the key may be sent.
    - Compare each discovery request with the chat service address of
      the same configuration.
    - Compare the current and proposed chat service origins when a
      manual edit or reset would change the address of an entry with
      a key. The same rule applies to the later JSON update action.
    - A blank address has no origin. Setting the first address or
      clearing the address is not a same-origin edit.

  ```mermaid
  flowchart LR
    chat[Chat service address] -->|defines| origin[Chat service origin]
    request[Discovery request] -->|has| target[Request origin]
    origin -->|compared with| target
    target -->|different| omit[Omit chat API key]
    target -->|same| use[Use configured chat API key if present]
  ```

  ```mermaid
  flowchart TD
    paste[Validated JSON update] -->|proposes address| key{Existing API key}
    edit[Manual edit] -->|when editing ends| key
    edit -->|cancel or close| discard[Discard edits without prompting]
    reset[Address reset] -->|check default immediately| key
    key -->|no| accept[Accept address without prompting]
    key -->|yes| change{Origin added or changed or removed}
    change -->|no| keep[Accept address and keep key]
    change -->|yes| ask{Delete the API key?}
    ask -->|Yes| clear[Accept address and clear key]
    ask -->|No| retain[Keep current address and key]
  ```

- **Constraints:** Keep the existing provider choices, key requirements
  and model discovery behavior except for address and key protection.
  Preferences Load keeps its own rules for retaining a local key.
  The later discovery and JSON subtasks reuse these protections.
- **Briefing:** The AI plugin owns the Configure providers dialog, the
  settings for each configuration UUID, model discovery and chat clients.
  Preferences Load merges by configuration UUID. Installation properties
  and secrets are saved in two separate writes.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    class "AIProviderConfigurationControl" as P {
      + loadProperties(Properties properties): void
    }
    package model {
      enum "AIProvider" as A {
        + fields(): List<String>
      }
      class "AIProviderConfiguration" as C {
        + savedProperties(): Map<String, String>
        + getConfigurations(): List<AIProviderSettings>
      }
      class "AIProviderSettings" as S {
        + getServiceAddress(): String
        + getModelsAddress(): String
        + sameService(AIProviderSettings other): boolean
      }
      class "AIModelListConfiguration" as L {
        {static} + parse(String value): AIModelListConfiguration
        + isExplicit(): boolean
        + accepts(String modelName): boolean
      }
      P --> A : editable and imported fields
      P --> C : pending copy of saved settings
      P --> S : compares addresses on Load
      C --> S : reads each listed UUID
      S --> L : model list
    }
  }
  @enduml
  ```

  The editor displays the provider default for an absent service
  address property but displays an explicitly blank value as blank.
  Reset displays the default and removes the property. In contrast,
  `AIProviderConfiguration.settings()` passes an empty string for an
  absent property. `AIProviderSettings` substitutes the provider
  default for any blank address. Only Custom and Ollama have an empty
  default. The editor writes edits to a copy of the pending properties.
  Reset of a service address leaves the pending key unchanged.
  The document listener writes each service address change
  and leaves the API key in that copy. The Configure button handler
  transfers the copy to Preferences only on `JOptionPane.OK_OPTION`.
  Preferences Load replaces the pending properties for each imported UUID
  and restores the local key only for an unchanged provider and unchanged
  effective service and discovery addresses.
  `ProviderConfigurationPreferencesTest` exercises both dialogs, Load,
  Save and restart. The Configure providers section of
  `freeplane_plugin_ai/README.md` describes manual setup. No project
  glossary or living document list was found.

  `ApplicationPropertyStore.saveProperties()` writes `auto.properties`
  and then `secrets.properties` in separate try blocks. A failed
  write does not prevent the other attempt. The configuration UUID
  stays unchanged when the user replaces a key or changes origin.
  It cannot distinguish an old key from its replacement. The existing
  event-thread snapshot prevents a partial in-memory read, not a
  mismatch between the files at restart.
  `ResourceController.persistPropertyInSecretsFile(String key)` routes
  a named property to the secrets file. Both files are read through
  the same property names, so the two copies need distinct names.
  `OptionPanel` uses `getProperties()` for Save and separate changes and
  removals for OK. `ProviderConfigurationUpgradeTest` already simulates
  an interrupted save by restoring an earlier complete secrets file.

  `AIProviderSettings.isConfigured()` checks the service address for
  Custom and Ollama and the key for all other providers.
  `AiRequestConfigurationResolver` uses `AIProvider.requiresAddress()`
  to choose the missing setting in its error. `AIModelCatalog` and
  `AIChatModelFactory` both check `isConfigured()`. The existing test
  `AIProviderConfigurationTest.providerActivationUsesItsOwnRequiredField`
  covers provider defaults. `AIProviderConfiguration.migrateAccounts()`
  also uses `AIProvider.fields()` to find fixed properties on upgrade.

  OpenAI-compatible discovery sends a nonempty key as a bearer token
  to the model-list address. Gemini sends `x-goog-api-key` and pages
  through results. Ollama lists models at `api/tags` and checks each
  model at `api/show` under the service address, using an optional
  bearer token. The discovery clients do not set a redirect policy on
  their HTTP connections.
- **Analysis:**
  - Always ask whether to delete the key, never whether to keep it,
    so that Yes and No have the same meaning for every address change
    requiring confirmation. Include a first address because a key
    entered or migrated without an address has no known origin.
  - Distinguish clearing a service address from resetting it so that
    the editor shows the address Freeplane actually uses. An explicit
    blank disables use of the configuration rather than silently
    redirecting requests to the predefined service.
  - Require confirmation to clear the key when the effective address
    becomes blank so that a later address cannot inherit a key left
    without its original origin.
  - Check a manual address change when editing ends so that intermediate
    text does not prompt and the user can supply a replacement key
    before saving. Check resets immediately. Do not prompt on Cancel
    or window close because neither accepts the edit.
  - Declining key deletion preserves the complete pending address and
    key so that the user's previous edits are not lost.
  - On key assignment, replacement or clearing, store the same new
    random UUID in both files because they can contain different saves
    for the same configuration. Never use a mismatched key. This needs
    neither a stored hash of the key nor another copy of the origin.
  - Preserve an existing key with both UUIDs absent until its first
    replacement or clearing because an interruption while assigning
    UUIDs on upgrade could otherwise disable an unchanged key.
  - Send the chat API key only for discovery at the chat service origin
    so that a publisher cannot direct it to a different origin. Do not
    offer a permission override or a separate discovery key.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    class "<plain>**±**</plain> AIProviderConfigurationControl" as Control {
      + <plain>**±**</plain> loadProperties(Properties properties): void
      + <plain>**±**</plain> getProperties(): Map<String, String>
      + <plain>**±**</plain> getChangedProperties(): Map<String, String>
      + <plain>**±**</plain> getRemovedProperties(): Set<String>
    }
    class "<plain>**±**</plain> AIProviderConfigurationControl.Editor" as Editor
    package model {
      class "<plain>**±**</plain> AIProviderConfiguration" as Configuration {
        + <plain>**±**</plain> register(UUID id): void
        + <plain>**±**</plain> savedProperties(): Map<String, String>
        {static} + <plain>**±**</plain> settings(\nMap<String, String> values,\nUUID id\n)\n: AIProviderSettings
        + <plain>**±**</plain> migrate(): void
      }
      class "<plain>**±**</plain> AIProviderSettings" as Settings {
        + <plain>**=**</plain> getProvider(): AIProvider
        + <plain>**±**</plain> isConfigured(): boolean
      }
    }
    package chat.request {
      class "<plain>**±**</plain> AiRequestConfigurationResolver" as Resolver {
        + <plain>**±**</plain> resolve(String selectedModelOverride): Issue
      }
    }
    Resolver --> Settings : missing setting
    Control --> Editor : copy per opening
    Editor --> Configuration : preview by UUID
    Configuration --> Settings : resolve overrides
  }
  @enduml
  ```

  - In `AIProviderConfigurationControl.Editor`, apply one origin check
    to manual service address edits and resets. Compare the effective
    address of the selected pending entry with the proposed effective
    address before accepting the change. For reset, use the referenced
    predefined configuration's default address. Keep Preferences Load
    separate. Keep the key without prompting on same-origin changes,
    including path changes. Without a key, do not prompt.
  - Keep the service address text being edited separate from the last
    accepted pending address for that UUID. Do not check intermediate
    document changes. Finish the edit when leaving the field for another
    field or action. Resolve the origin check before accepting a key
    edit, switching configurations or transferring the editor's values
    on OK, including keyboard actions. Check once
    per completed edit, not again on the subsequent action.
  - Check a reset immediately against the last accepted address. Do
    not first accept intermediate text that the reset replaces. On
    Configure providers Cancel or window close, discard the editor copy
    without checking an unfinished edit. Focus changes caused by
    dismissal must not trigger confirmation.
  - Distinguish absence of `ai_provider_<uuid>_service_address` from
    an explicit empty value in the editor and
    `AIProviderConfiguration.settings()`. Use the referenced provider's
    default only for an absent property. Manual creation displays it.
    Reset displays it and removes the override. `AIProviderSettings`
    must not replace a blank address with a default.
  - On completion of a manual edit, represent empty or whitespace-only
    input by an explicit empty string for every provider. Keep it
    distinct from a removal through selection changes, both OK actions,
    restart and Preferences Save and Load. Never substitute a default
    for it in discovery or chat. Reset remains available.
  - Clearing means changing a previously nonblank address to blank
    through a completed manual edit or a reset to an empty default.
    A reset to a nonblank default requires the ordinary origin check.
    An invalid nonblank URL is not a cleared address.
  - With an existing key, ask **Delete the API key?** when setting the
    first address, changing the origin or clearing the address. Use
    this exact question for manual edits and resets. Show the previous
    and proposed origins above it. For a blank address, state that
    the address is or will be empty instead of displaying an origin.
    Never display the key. Do not prompt if both addresses are blank.
  - Yes applies the address change and clears the key together in
    the pending entry. Allow a replacement key before committing.
  - No preserves the complete previous pending address and
    key, including unsaved edits. Restore the address field and its
    reset state. A manual edit or reset changes nothing else.
    Use only the retained address after refusal. If it is blank, make
    no requests. Only Configure providers OK followed by Preferences OK
    commits the update.
  - Require a nonblank address in `AIProviderSettings.isConfigured()`
    for every provider in addition to its current key requirement.
    Do not offer literal or cached models, run discovery or send chat
    requests without an address. Report a missing address before
    a missing key in `AiRequestConfigurationResolver`.

  ```plantuml
  @startuml
  participant AIProviderConfigurationControl as Control
  participant OptionPanel as Preferences
  participant ApplicationPropertyStore as Store
  database "auto.properties" as Ordinary
  database "secrets.properties" as Secrets
  group Preferences OK after key replacement or clearing
    Preferences -> Control : getChangedProperties()
    Control --> Preferences : same new random UUID for both files
    Preferences -> Control : getRemovedProperties()
    Preferences -> Preferences : pass values and removals to feedback
  end
  group Normal save
    Store -> Ordinary : settings and key UUID
    Store -> Secrets : key or removal and matching key UUID
  end
  @enduml
  ```

  ```plantuml
  @startuml
  participant AIProviderConfiguration as Config
  participant ResourceController as Resources
  loop each listed configuration on restart
    Config -> Resources : read both local key UUID properties
    alt both absent
      Config -> Config : preserve existing key and fixed-key recovery rules
    else both valid and equal
      Config -> Config : use only the current key if present
    else one absent, either malformed or values unequal
      Config -> Config : treat key as absent and skip fixed-key recovery
    end
  end
  @enduml
  ```

  - Under `ai_provider_<uuid>_`, store `key_uuid` in `auto.properties`
    and `secret_key_uuid` alongside `key` in `secrets.properties`.
    In `AIProviderConfiguration.register()`, protect both properties
    for reading and modification and register the latter for secrets
    persistence. Neither has a default. Use a random UUID independent
    of the configuration UUID, migration UUID, key and service origin.
  - If neither UUID property exists, preserve the existing key. Apply
    the first subtask's fixed-key migration and recovery rules only
    in this case. Migrating or recovering a key is not a new assignment.
    Leave both properties absent through ordinary saves, restarts and
    edits that keep the key. An empty UUID property is not absent.
  - Assign the same new UUID to both properties when the user supplies,
    replaces or clears a key, including the first replacement or
    clearing after upgrade. Keep both values after clearing, even when the
    key property is removed. This distinguishes a confirmed deletion
    from the previous save. Include resets, confirmed origin changes
    and key removal during Preferences Load. Re-entering the same key
    after a confirmed clear still needs a new UUID. Preserve both
    values when retaining a key, including after a declined change.
    Delete both with the configuration.
  - Keep changes together in the pending copy. Do not generate UUIDs
    on each property read. Only Preferences OK applies changes and
    removals. Neither Cancel nor Preferences Save commits them. Exclude
    both local UUID properties from `getProperties()` for export and
    ignore both on Load. Preserve the local pair when Load retains
    the key or the key was already absent. Compare provider identifier
    and both effective addresses for retention, not just the origin.
  - Before recovery of fixed keys, editor display, discovery or chat,
    check the pair per listed configuration in `AIProviderConfiguration`.
    When at least one property exists, never recover an obsolete fixed
    key, even if a matching pair records a clearing. Keep the existing
    obsolete-key cleanup. Use a stored UUID-based key only if both UUIDs
    are valid and equal. For an incomplete, malformed or unequal
    pair, treat the key as absent even for optional authentication.
    Never repair a mismatch by copying one UUID to the other, pairing
    the old key with a fresh UUID or recovering an obsolete fixed key.
    A subsequent user-supplied key establishes a new matching pair.
    This checks consistency between complete file writes. It does not
    protect against deliberate modification of both files.
  - Retain the event-thread snapshot of settings before background
    discovery. Keep network traffic out of both dialogs.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    class "<plain>**±**</plain> OpenAICompatibleModelDiscovery" as OpenAI {
      + <plain>**±**</plain> discover(\nAIProviderSettings configuration\n)\n: AIModelDiscoveryResult
    }
    class "<plain>**±**</plain> GeminiModelDiscovery" as Gemini {
      + <plain>**±**</plain> discover(\nAIProviderSettings configuration\n)\n: AIModelDiscoveryResult
    }
    class "<plain>**±**</plain> OllamaModelDiscovery" as Ollama {
      + <plain>**±**</plain> discover(\nAIProviderSettings configuration\n)\n: AIModelDiscoveryResult
    }
    class "<plain>**+**</plain> AIDiscoveryRequest" as Request {
      {static} ~ <plain>**+**</plain> configure(\nHttpURLConnection connection,\nAIProviderSettings configuration\n)\n: void
      {static} + <plain>**+**</plain> sameOrigin(String first, String second): boolean
    }
    OpenAI --> Request : model list
    Gemini --> Request : each page
    Ollama --> Request : each request
  }
  @enduml
  ```

  - For every configuration, compare the effective chat service origin
    with each discovery destination, including supplementary metadata.
    Compare schemes and hosts case-insensitively and compare numeric
    ports using HTTP 80 and HTTPS 443 when omitted. Do not compare
    paths or resolve DNS aliases.
  - Keep the existing authentication headers for a matching origin.
    Otherwise send the discovery request without the chat API key.
    Never forward the key to a different origin through a redirect or
    retry, including when discovery requires authentication. Do not clear
    the configured chat key merely because discovery omits it. This rule
    governs requests, not key retention on Preferences Load.
  - Use the same origin comparison for address edits and all discovery
    requests. Configure each connection before sending it, including
    each Gemini page and Ollama details request. Use the actual request
    URL, not the initial discovery URL. Send no authentication header
    for an empty key. For same-origin authentication use the provider's
    existing header. Prevent automatic forwarding of credentials.
  - **Living documents:**
    - `freeplane_plugin_ai/README.md` — users configuring providers;
      update: explain when discovery omits the chat API key.
      Describe the same key deletion question and both answers when
      setting the first address with a key already present, changing
      origins or clearing the address. Explain that an upgrade preserves
      existing keys, but an interrupted key change can require re-entry.
      Explain that clearing the service address disables the configuration
      while reset displays the default.

- **Test specification:**
  - **Automated tests:**
    - **±** `ProviderConfigurationPreferencesTest`
      - **+** `replacingOrClearingAKeyChangesBothLocalUuids`:
        start without a key and separately with an upgraded key and
        neither key UUID. Enter a key or clear the upgraded key as
        the first change. Accept both dialogs and inspect both files.
        Verify two equal UUIDs distinct from the configuration UUID.
        Replace the key and then clear it. Check a fresh matching pair
        after each save, including with the key removed. Check Cancel,
        a path-only edit and declined deletion leave the saved pair
        unchanged. Confirm an origin change and re-enter the same text
        before saving; the UUID must change. Delete the configuration
        and check both UUID properties are gone.
      - **+** `preferencesFilesCannotSupplyKeyUuids`: verify Save omits
        the key and both local UUIDs. Load a file supplying all three.
        On an unchanged service preserve only the local values. When
        Load drops a local key, expect a new matching local pair and
        no key after both files are saved.
      - **±** `fieldResetAffectsOnlyTheChosenAccountField`: use an
        address differing from its default only by path. Reset it and
        verify no prompt, the key and all other fields unchanged, and
        the usual Preferences Cancel and OK behavior.
      - **+** `firstServiceAddressRequiresConfirmationToClearTheKey`:
        start with a migrated Custom key and no service address. Repeat
        with a key just entered while the address is blank. Enter the
        first address. Check the prompt identifies the blank previous
        address and new origin without revealing the key. Expect the
        same question as for a change of origin: **Delete the API key?**
        No keeps the blank address and key. Retry and answer Yes.
        Verify the new address and empty key survive both OK actions
        and restart. Repeat with an OpenRouter configuration with an
        explicitly blank address and a key, using address reset to
        restore its nonblank default.
      - **+** `resetToAnotherOriginRequiresConfirmationToClearTheKey`:
        update an OpenRouter entry to another service and enter a new
        key. Click the service address reset. Check both origins appear
        without the key. Check the same deletion question. Answer No
        and verify address, reset availability
        and key are unchanged. Retry and confirm. Verify the default
        address and blank key, with no change to other fields or entries.
        Check Cancel discards the reset and both OK actions followed by
        restart persist the reset without the previous key.
      - **+** `clearingTheEffectiveAddressRequiresConfirmationWithAKey`:
        start with entries for all six providers with addresses and
        keys. Delete the address or enter only spaces and leave the
        field. For Custom and Ollama also repeat with reset. Verify
        the prompt asks the same deletion question and identifies the old
        origin and empty destination without showing the key. Decline to keep
        both values. Confirm to clear both, accept both dialogs and
        restart to check neither returns. Repeat without a key and
        verify no prompt.
      - **+** `clearingAnAddressKeepsItBlankUntilReset`: create an
        OpenRouter entry and verify its predefined address is visible.
        Clear the address. Switch entries, save and restart. Verify the
        field and stored value are empty, not absent. Repeat through
        Preferences Save and Load. Click
        reset and verify the default is visible and used after saving.
      - **+** `blankServiceAddressBlocksModelsAndRequests`: clear a
        predefined address. Save and restart.
        Verify no literal or cached models, no discovery or metadata
        requests and no chat client for a saved selection. Check the
        error identifies the missing address.
      - **+** `manualAddressCheckWaitsUntilEditingEnds`: type a new
        origin into the focused service address field in several steps
        with an existing key. Delete all text and retype a same-origin
        address without leaving the field. Expect no prompt. Change
        the origin and check for exactly one prompt before entering
        a replacement key. Repeat with a selection
        change and keyboard acceptance of the dialog.
        Verify each action sees only the resolved address and key for
        the correct UUID. Click reset during an edit and verify only
        the reset destination is checked, immediately.
      - **+** `discardingAnAddressEditDoesNotPromptForKeyDeletion`:
        with an existing key, type a new origin and directly click
        Cancel or close the window. Verify no prompt. Reopen Configure
        providers and check the previous pending address and key.
      - **+** `manualOriginChangeRequiresConfirmationToClearTheKey`:
        edit the service address with a pending key. Change only the
        path and verify no prompt. Change the port, verify the question
        is **Delete the API key?** and answer No.
        Check the edited path, original port and key remain. Retry and
        confirm. Verify the new port and cleared key, then enter a
        replacement key and verify only that key reaches the new origin
        after both OK actions. Repeat without a key and verify no prompt.
    - **±** `ProviderConfigurationUpgradeTest`
      - **=** `restartBetweenPropertyWritesRecoversOnlyTheOriginalKey`:
        verify interrupted fixed-key migration still restores the
        original key only to its original configuration.
      - **+** `upgradeKeepsExistingKeysWithoutAssigningKeyUuids`:
        upgrade a fixed key and separately an existing UUID-based key
        without either key UUID. Rename the configuration and save.
        Restart twice. Verify the key still works, both UUID properties
        remain absent and the configuration UUID is stable.
      - **+** `matchingKeyUuidsAfterClearingPreventFixedKeyRecovery`:
        after a confirmed clear, leave a matching pair, no UUID-based
        key and an obsolete fixed key for the original account. Verify
        restart removes the obsolete key without restoring it.
      - **+** `inconsistentKeyUuidsPreventKeyRecovery`: combine
        complete ordinary and secrets files from opposite sides of a
        key change, in both orders. Also try one missing or malformed
        UUID. Include an obsolete fixed key for the original account.
        Restart twice with a save between restarts. Verify no key in
        the editor or effective settings for this UUID, no fixed-key
        recovery and no effect on another matching configuration.
        Supply a replacement key and verify it survives restart.
      - **=** `independentUpgradesDoNotShareAccountUuids`: verify
        independent installations using the same provider get distinct
        UUIDs and Preferences Load appends rather than overwrites.
    - **±** `AIProviderConfigurationTest`
      - **+** `onlyAnAbsentServiceAddressUsesThePredefinedDefault`:
        compare OpenRouter configurations with a supplied key and an
        absent, empty or whitespace-only address property. Verify only
        the first resolves to the predefined address and can be used.
    - **±** `ProviderConfigurationRequestTest`
      - **+** `interruptedOriginChangeNeverSendsThePreviousKey`:
        save a confirmed origin change to another loopback server and
        restore the previous complete secrets file. Cover both an
        upgraded key without UUIDs and a key with a matching pair.
        Restart. With a required key verify no discovery or chat
        requests. For Custom with an optional key, verify discovery
        and chat at the new origin carry no authentication.
        Repeat after a replacement key was entered
        before the interrupted save. Never transmit the old key.
      - **+** `discoveryOnAnotherPortOmitsTheChatKey`: use two loopback
        servers on different ports and a Custom model-list URL.
        Return a model with text and tool support in the second server's
        response. Verify discovery reaches that server without the key,
        the model is offered and authenticated chat reaches only the first.
      - **+** `discoveryRedirectCannotForwardTheChatKeyToAnotherOrigin`:
        redirect a discovery request from the chat origin to a second
        server. Verify the first receives the key and no request to the
        second carries it. Check bearer and Gemini API key headers.
    - **±** `OpenAICompatibleModelDiscoveryTest`
      - **+** `discoverySendsTheKeyOnlyToTheChatServiceOrigin`: inspect
        outgoing requests. Vary only the scheme, host or port and verify
        the key is absent. Verify it is sent for different paths, host
        case and omitted versus explicit default ports on the same origin.

- **Implementation notes:**
  - **Interpretations:**
    - A nonblank address with no identifiable HTTP or HTTPS origin
      appears as **Unknown origin** in the deletion question. It does
      not count as an empty address or establish a same-origin match.
    - A key hidden by a UUID mismatch can still exist in the secrets
      file. Clearing a replacement must remove that stored key before
      a new matching pair can make it usable. Loading a deleted
      configuration whose key survived an interrupted deletion also
      records a clearing, not a new association with that key.
  - **Tradeoffs:**
    - Authenticated discovery does not follow automatic redirects,
      including same-origin redirects. This prevents the HTTP client
      from forwarding authentication headers before Freeplane can
      compare the next destination with the chat service origin.

## Subtask: Make model discovery configurable

- **Status:** review
- **Scope:** In Select provider, group OpenAI,
  OpenRouter, Requesty and Custom under OpenAI-compatible. Gemini and
  Ollama remain top-level choices. Keep existing configurations and Add
  another under the corresponding provider.
  Check API key required by default for every new configuration.
  Let users uncheck it independently of the chat API format. Preserve
  the current requirement for existing configurations on upgrade.
  A configuration missing a required key can be saved and edited, but
  offers no models and makes no discovery or chat requests.
  Let users edit literal model IDs and wildcard patterns in Models.
  Let them edit the discovery URL and metadata filter separately.
  Show the default discovery URL derived from the current service
  address. Clearing Discovery URL disables discovery without disabling
  chat or changing Models. Keep the metadata filter, additional headers
  and supplementary metadata settings inactive until a discovery URL
  is supplied again. Reset visibly restores the derived URL.
  Let users edit catalog headers, metadata filters, capability sources,
  supplementary metadata and lookup prefixes independently. Apply
  conditions case-sensitively to each original entry before extracting
  IDs. Never infer the source from metadata or retry via another source.
  On upgrade, preserve each existing Custom configuration's discovery
  URL and model list. Use OpenRouter as the default source of
  capability information, as for new Custom configurations.

  Once the service address and any required key are present:

  - A nonempty list containing only literal IDs: offer exactly those IDs
    without discovery or capability checks. Keep all configured
    discovery settings for later use.
  - Discovery absent or disabled: offer only literal IDs without
    capability checks. Keep wildcard patterns in Models but leave them
    inactive. An empty list or a list of patterns alone offers no models.
  - Discovery configured and the list empty: offer all discovered models
    that pass the configured discovery conditions.
  - Discovery configured and the list contains at least one wildcard
    pattern: run discovery. Offer only models that pass the checks and
    match any literal ID or pattern. Do not fall back to literal IDs if
    no models pass.

  Keep public headers separate for each catalog. Never forward the
  chat API key to another origin.
- **Motivation:** The chat API format does not determine how a service
  describes models. A literal ID in a mixed list currently prevents
  discovery and makes all wildcard patterns inactive.
- **Scenario:** A user chooses Select provider → OpenAI-compatible →
  OpenRouter. Freeplane starts a configuration with OpenRouter settings.
  The user can later follow the same path to open that configuration
  or choose Add another. Both user configurations reference the same
  predefined configuration, OpenRouter, identified by `openrouter`.
  Each has its own UUID. Renaming one does not change either identifier.
  Requesty and OpenAI have their own predefined configurations under
  the same chat API format. Custom starts without a service address.

  Both OpenRouter configurations use their own discovery responses
  as the source of capability information, not a second catalog.
  The first configuration's metadata filter checks for `text` in
  `architecture.output_modalities` and `tools` in `supported_parameters`.
  An array containing only `Tools` does not match `tools`.
  The user changes Capability source from Discovery response to None.
  Both conditions remain visible and editable. A model with text output
  but no tool support is still excluded. The user removes the `tools`
  condition. The model now passes the remaining text condition.
  Clearing the filter removes that condition too.

  The second uses a catalog with different metadata. Its filter is
  `"match": {"output": "text", "features.functions": true}`. An entry
  with text output but `functions` set to false is excluded. Only the
  second configuration uses these conditions.
  The second catalog requires an additional header. The user
  configures `X-Catalog-Version` with the value `2`.
  Freeplane sends it when requesting that catalog, not in chat.
  The user then selects Supplementary metadata as the capability
  source. The supplementary catalog specifies the same header with value
  `1`. Its requests carry only `1`, not `2`. Without that supplementary
  header, those requests carry neither value.
  The user can also change supplementary metadata lookup and
  the model ID prefix for that lookup without changing the ID sent to chat.

  An OpenAI configuration discovers `gpt-example` and looks up
  `openai/gpt-example` in the supplementary catalog. The discovery
  catalog lists the ID without capabilities. The supplementary metadata
  must indicate both text output and tool calling. If the matching
  entry is absent, Freeplane does not offer the model. If it passes,
  the model selector and chat use `gpt-example`, not the prefixed ID.

  A user opens Gemini after upgrading. The discovery filter requires
  `generateContent` in `supportedGenerationMethods`. For a matching
  entry named `models/gemini-example`, Freeplane checks the text and
  tool conditions on `google/gemini-example` in OpenRouter. Chat
  uses `gemini-example`.

  A user adds Ollama. Freeplane lists installed models using `/api/tags`
  and checks each model's capabilities using `/api/show`. If that
  request fails or supplies no capabilities, Freeplane does not offer
  the model or contact OpenRouter. The user changes Capability source
  from Ollama model details to None.
  Discovery still lists installed models but no longer requests
  `/api/show`. The user then clears Discovery URL and enters a literal
  ID. Freeplane offers that ID without either request.

  A user adds two Custom configurations. API key required is checked
  for both. The user unchecks it for the second service, which accepts
  requests without a key. With no key, the first configuration can be
  saved but cannot supply models or send requests. The second can.
  An existing Ollama configuration that worked without a key before
  upgrade still works without one. Adding another Ollama configuration
  starts with API key required checked.

  A manually created OpenRouter configuration shows
  `https://openrouter.ai/api/v1/models` in Discovery URL. The user
  edits the filter, selects Supplementary metadata, supplies the
  catalog URL and conditions, then clears only
  Discovery URL and saves. After restart the field is still blank.
  With `chat-*, special` in Models, only `special` is offered. Neither
  catalog is contacted. Resetting Discovery URL displays the derived
  URL. After both OK actions, discovery uses the retained filter,
  headers, supplementary metadata settings and model list.

  An existing Custom configuration has a model-list address and
  `chat-*, special` in Models. After upgrade, discovery uses that
  catalog and the default OpenRouter capability check. If OpenRouter
  confirms both capabilities for `chat-small` but has no entry for
  `special`, Freeplane offers only `chat-small`.
  Neither the discovery URL nor the list changes. With only `special`
  in the saved list at upgrade, Freeplane offers it without a request.

- **Glossary:**
  - **Chat API format:** the protocol used to send chat requests.
    - OpenAI, OpenRouter, Requesty and Custom default to OpenAI-compatible
      Chat Completions. Gemini and Ollama default to their native formats.
    - A shared format does not imply a shared service address, key
      requirement, discovery behavior or configuration UUID.
  - **Predefined configuration:** the defaults Freeplane supplies
    for a provider choice, including editable discovery settings.
    - Its provider identifier is stable across installations. It has
      no UUID. Its identifier is distinct from the chat API format:
      for example, `openrouter` defaults to the format `openai`.
  - **User configuration:** an editable entry in Configure providers.
    - Its UUID identifies one entry, even when several entries refer
      to the same predefined configuration.
    - A JSON update can change the effective chat API format without
      changing that reference. A field reset uses the defaults of the
      referenced predefined configuration. Clearing the service address
      manually is not a reset.

  ```mermaid
  flowchart LR
    id[Configuration UUID] -->|identifies| user[User configuration]
    user -->|references| predefined[Predefined configuration]
    predefined -->|supplies default| format[Chat API format]
    user -->|uses effective| format
  ```

  - **API key required:** whether Freeplane requires a nonblank key to
    use this configuration.
    - New configurations require a key by default, including Custom
      and Ollama. Unchecking the checkbox makes the key optional.
    - The checkbox and the JSON boolean `apiKeyRequired` specify the
      requirement, not the key.
    - An optional key can still be supplied. The requirement does not
      change which discovery requests may carry the key.

  - **Discovery URL:** the address used to request the model list.
    - The editor displays the derived URL or the explicitly supplied
      URL. A cleared field disables discovery, not the configuration.
    - Manual clearing preserves the other discovery settings. A JSON
      update replaces them with the complete supplied `modelDiscovery`
      object or removes them if the object is absent.
    - Reset restores derivation from the current service address.

  - **Capability source:** the setting that selects where Freeplane
    obtains information about text output and tool calling, or disables
    capability checks.
    - None disables the check.
    - Discovery response requires at least one condition in
      `modelDiscovery.match`. Supplementary metadata as the source
      requires at least one in `modelDiscovery.supplementaryMetadata.match`.
      Neither filter can replace the other.
    - Metadata filters select entries. They never select the source.
  - **Capability check:** conditions for text output and tool calling
    evaluated against the selected source. A failed check or request
    does not change that source.
    - No discovery means no capability check, even for a literal ID.
    - None disables the capability check, not the discovery filter.
      A condition on tool support still applies until edited or removed.
      Omitting the source does not disable checks.

  - **Discovery filter:** conditions that must all match the same
    entry in the discovery catalog before its ID can be offered.
    - The supplementary catalog has a separate filter. A condition
      cannot be satisfied by combining entries with the same ID.
  - **Model ID prefix:** text prepended to the discovered ID for
    lookup in OpenRouter or a supplied supplementary catalog.
    - The selector, Models, scripts and chat use the original ID.
  - **Supplementary metadata:** model information from a second catalog
    specified by `modelDiscovery.supplementaryMetadata` or supplied
    by the default OpenRouter capability check.
    - The supplementary catalog has its own filter and additional
      headers. Neither catalog inherits the other's headers.
    - With a capability check on discovery and no supplementary
      catalog, Freeplane does not consult a second catalog.
    - A configured supplementary catalog can exclude a discovered model
      but cannot add one or replace its ID.
    - `modelDiscovery.modelIdPrefix` changes the lookup ID only, for
      either OpenRouter or a supplied supplementary catalog. For Gemini,
      the predefined prefix `google/` applies after removing the Gemini
      response's leading `models/` from the name.

  ```mermaid
  flowchart LR
    user[User configuration] -->|specifies| key[API key required]
    user -->|uses for model discovery| url[Discovery URL]
    user -->|filters entries with| filter[Discovery filter]
    user -->|selects| source[Capability source]
  ```

  ```mermaid
  flowchart TD
    source[Capability source] -->|selects data for or disables| check[Capability check]
    filter[Discovery filter] -->|provides conditions for| check
    metadata[Supplementary metadata] -->|can supply data for| check
    prefix[Model ID prefix] -->|applies only to lookups in| metadata
  ```

- **Constraints:** Depends on Protect API keys when service addresses
  change. Reuse its origin check for every configurable destination
  and retain its handling of cleared service addresses. This subtask
  covers manual configuration, upgrades and Preferences Save and Load,
  not the JSON actions.
- **Briefing:** The AI plugin owns the Configure providers dialog, the
  settings for each configuration UUID, model discovery and chat clients.
  Chat and model override selectors use separate catalog instances
  with shared cached results. Settings are read on the Swing event
  thread and discovery runs on workers.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    class "AIProviderConfigurationControl.Editor" as Editor
    class "AIProviderConfigurationControl" as Control {
      + loadProperties(Properties properties): void
    }
    package model {
      enum "AIProvider" as Provider {
        + fields(): List<String>
        + requiresAddress(): boolean
        + getDefaultAddress(): String
      }
      class "AIProviderConfiguration" as Configuration {
        + savedProperties(): Map<String, String>
        {static} + settings(\nMap<String, String> values,\nUUID id\n)\n: AIProviderSettings
      }
      class "AIProviderSettings" as Settings {
        + getProvider(): AIProvider
        + isConfigured(): boolean
        + getModelsAddress(): String
      }
      class "AIChatModelFactory" as Factory
      class "AIModelCatalog" as Catalog
      class "AIDiscoveryRequest" as Request {
        {static} ~ configure(\nHttpURLConnection connection,\nAIProviderSettings configuration\n)\n: void
      }
    }
    Control --> Editor : pending settings
    Editor --> Provider : fields and defaults
    Control --> Provider : import fields
    Configuration --> Provider : fixed fields
    Configuration --> Settings : resolve by UUID
    Settings --> Provider : key requirement
    Factory --> Settings : chat client
    Catalog --> Settings : discovery client
    Request --> Settings : service origin and key
  }
  @enduml
  ```

  `AIProviderConfigurationControl.Editor` builds Select provider choices
  in `providerMenu()` by iterating over `AIProvider.values()` at one
  level. It finds existing entries by provider, not by chat API format.
  `AIProviderConfiguration.resolveScriptConfiguration()` looks up
  display names before provider identifiers. The stored `provider`
  property also identifies the original provider on migration retries.
  Only Custom exposes `models_address`.
  `AIProviderSettings` uses that value when nonblank. Otherwise, for
  Custom it appends `/models` to a nonempty service address, avoiding
  a duplicate slash. An empty service address gives no derived URL.

  The editor and Load iterate over `AIProvider.fields()`, which also
  determines the fixed properties examined by migration. In contrast,
  registration and reading saved UUID properties use a separate list
  in `AIProviderConfiguration`. Extending the former list for the
  editor would also change which old installations create entries.
  The discovery clients already use Jackson for JSON.

  The editor uses the provider for the header and field reset defaults.
  The Configure providers section of `freeplane_plugin_ai/README.md`
  covers manual setup and origin protection. There is no project
  glossary or living document list. In `Resources_en.properties`,
  `OptionPanel.ai_provider_models_address` reads Model-list address.
  `OptionPanel.ai_provider_models.tooltip` says mixed wildcards are
  ignored. The editor uses these shared labels, not the fixed fields.

  `AIProviderConfigurationControl.Editor` creates a field per property
  and replaces the selected form on account changes. The configuration
  list scrolls but the selected form has a fixed preferred size and no
  enclosing scroll pane. The dialog currently accepts
  OK via a `JOptionPane` value change; that event also closes the
  dialog. The editor has no validation step that can keep invalid
  input on screen. Preferences Load changes the pending map as it
  iterates over imported UUIDs.

  `AIProviderSettings.isConfigured()` already requires an address.
  `AIProvider.requiresAddress()` distinguishes Custom and Ollama,
  which do not require a key. `AiRequestConfigurationResolver.resolve()`
  already reports a missing address first, then a missing key.
  `AIDiscoveryRequest` selects the authentication header by provider
  and checks the actual URL for each discovery request. It has no
  parameter for public headers.

  ```plantuml
  @startuml
  participant AIModelCatalog as C
  participant AIModelListConfiguration as L
  participant AIModelCatalogState as S
  participant OpenAICompatibleModelDiscovery as D
  participant OpenRouterModelMetadataCatalog as M
  C -> L : isExplicit()
  alt explicit
    C -> L : getLiteralModelNames()
  else automatic, OpenAI-compatible
    C -> S : getFresh(key)
    alt cache miss and refresh allowed
      C -> D : discover(account)
      D --> C : IDs and native capabilities
      opt unknown capability and none unsupported
        C -> M : find(metadataId)
      end
      C -> S : record success or failure
    end
    C -> L : accepts(modelName) for tool-capable text models
  end
  @enduml
  ```

  `AIModelListConfigurationTest.literalEntryMakesWholeValueExplicit`
  covers the existing comma- or newline-separated Models field: one
  literal ID makes all wildcard entries inactive. Empty and wildcard-only
  values use discovery. A Custom configuration can therefore have both
  a saved model-list address and literal IDs without making a discovery
  request. `AIModelCatalogTest.explicitProviderSkipsDiscoveryAndMetadata`
  checks the explicit case.

  `AIChatModelFactory` uses `OpenAiChatModel` for OpenAI, OpenRouter,
  Requesty and Custom, `GoogleAiGeminiChatModel` for Gemini and
  `OllamaChatModel` for Ollama. The four OpenAI-compatible providers
  differ in how discovery interprets capabilities. Custom checks for
  OpenRouter and Requesty metadata in the response. The OpenAI-compatible
  parser reads the `data` array into `OpenAIModelItem` objects. It does not
  filter arbitrary top-level fields before extracting IDs. The discovery
  cache key includes the UUID, provider, addresses and a fingerprint of
  the key, but no metadata filter.

  `OpenAICompatibleModelDiscovery` adds `HTTP-Referer` and `X-Title`
  only for OpenRouter. `OpenRouterModelMetadataCatalog` sets the same
  two headers on its own requests. The OpenRouter interpreter checks
  for `text` in
  `architecture.output_modalities` and `tools` in `supported_parameters`.
  Requesty uses `api` and `supports_tool_calling`. Both interpreters
  currently use `equalsIgnoreCase` for string values. Their respective
  tests use lowercase `tools`, `text` and `chat` and do not test case
  differences. OpenAI supplies no capabilities from the direct response.
  For supplementary lookup,
  `AIModelCatalog.metadataId()` prepends `openai/` only for OpenAI.
  `OpenRouterModelMetadataCatalog` fetches the catalog without the
  chat key and looks up the resulting ID locally. In
  `AIModelCatalog.discoverOpenAICompatibleModels()` an unknown capability
  triggers this lookup unless another capability is unsupported.
  `GeminiModelDiscovery` accepts only `models` entries whose
  `supportedGenerationMethods` includes `generateContent`. It strips
  a leading `models/` from the name and looks up each candidate with
  a `google/` prefix. Its response type discards unknown metadata fields.
  `GeminiModelDiscoveryTest` verifies pagination, key transmission and
  exact supplementary IDs but supplies no supplementary match for the
  entry missing `generateContent`, so either check could exclude it.
  `OllamaModelDiscovery` checks for `completion` and `tools` in
  `api/show`. A failed request or missing or empty capabilities cause
  a lookup in OpenRouter. `OllamaModelDiscoveryTest` verifies this
  behavior in `showFailureUsesExactOpenRouterFallback`.

  Only the model discovery and catalog code consumes the separate
  capability values. `AIModelCatalog` always requires both, even after
  the client has already checked them. `OpenAIModelItem.isFreeModel()`
  also reads the two prices; that behavior is independent of capabilities.
  `OpenRouterModelMetadataCatalog` caches by URL without a UUID or
  authentication fingerprint and indexes entries by ID before filtering.
  `AIModelCatalogState` keeps results for 30 minutes. Changing the key
  does not evict the earlier entry. `ChatModelSelector` schedules a
  pending refresh rather than displaying a superseded worker result.
  The generic cache methods also store the separate OpenRouter catalog.
  `ProviderTestAccounts.localCatalog()` substitutes that catalog to
  keep the request tests offline. The discovery tests already supply
  response bodies through each client's `openConnection(URL)`.

- **Analysis:**
  - Group OpenAI, OpenRouter, Requesty and Custom under OpenAI-compatible
    in Select provider and use one internal chat API format because
    their differences concern predefined settings and discovery, not
    the chat protocol.
  - Use the existing stable provider identifiers for predefined
    configurations because they already distinguish Freeplane's choices
    across installations and preserve script compatibility. Reserve
    UUIDs for individual user configurations.
  - Preserve the discovery URL and model list on Custom upgrades
    because they are user settings. Do not infer a configured check
    from the format of a catalog response.
  - Allow provider-defined discovery headers so that a publisher can
    specify public request metadata without a Freeplane release.
    Exclude authentication, cookies, transport and routing headers so
    that these settings cannot override Freeplane's credential handling
    or HTTP request destination.
  - Configure additional headers separately for each catalog because
    their requirements can differ even on the same origin. Never copy
    headers from one catalog to the other.
  - Make discovery settings editable in Configure providers because the
    source of a configuration does not determine how the user can edit it.
  - Show the derived discovery URL so that users can see the catalog
    destination. An explicit clear disables discovery; only a reset
    restores derivation. A blank field must not hide a catalog request.
  - Preserve the other discovery settings when the user manually clears
    Discovery URL because editing one field should not erase independent
    edits. Do not use the retained settings while discovery is disabled.
  - Make additional discovery headers, capability interpretation,
    supplementary metadata lookup and its model ID mapping independently
    configurable because the chat API format does not determine how a
    service describes models. Predefined configurations supply defaults
    rather than forcing those settings by provider identifier.
  - Supply Gemini's generation method filter and OpenRouter lookup as
    editable defaults so that existing configurations keep both checks
    and a publisher can replace either without a Gemini-specific schema.
  - Choose the source of capability information from the configuration,
    independently of metadata filters, because field names do not tell
    Freeplane which service should supply that information. Never
    switch sources after a failed check or request.
  - Use one Capability source selector and the corresponding
    `modelDiscovery.capabilitySource` field so that selecting `none`
    disables checks without a separate boolean that could contradict
    the selected source.
  - Run capability checks only during discovery because manually
    listed IDs offered without discovery do not depend on catalog data.
  - Let users and publishers disable checks independently of discovery
    so that private models can be offered without capability metadata
    or a request to an external source.
  - Keep Capability source independent of manual edits to other fields
    so that changing a catalog setting never changes the selected source.
  - Keep the complete discovery filter when switching from Discovery
    response to None because Freeplane cannot distinguish conditions
    about capabilities from other publisher-defined conditions.
  - Use Ollama's own `/api/show` as its predefined source so that
    installed models can be checked without contacting OpenRouter.
  - Compare metadata field names, string values and array elements
    case-sensitively in all `match` filters because the provider can
    assign different meanings to differently capitalized values.
    Do not add a case-sensitivity setting.
  - Give discovery and supplementary metadata independent `match`
    conditions because the catalogs can use different fields. Require
    both catalogs to match whenever supplementary metadata is configured
    so that a complete discovery entry cannot bypass the second filter.
  - Use the same field comparisons for capability checks and other
    metadata conditions because both inspect a catalog entry. Allow
    publisher-defined fields and expected values without a Freeplane
    release.
  - Make API key required editable per configuration because services
    sharing a chat API format can have different key requirements.
  - Require a key by default for every new configuration so that all
    providers start with the same requirement. Preserve the previous
    requirement on upgrade so that existing Custom and Ollama
    configurations continue to work without a key.
  - Require a nonempty `modelDiscovery.match` when the capability source
    is `discovery` because otherwise no condition would distinguish the
    check from `none`. Keep the discovery filter optional for other sources.
  - Require a nonempty `modelDiscovery.supplementaryMetadata.match`
    when the supplied catalog is the capability source because a model
    ID alone does not establish text output and tool calling. The same
    rule applies whether the source is explicit or inferred.
  - Without discovery, offer only literal IDs because wildcard patterns
    filter discovered IDs. Keep the patterns so that configuring
    discovery later activates them without another edit to Models.
  - When discovery is configured, an empty list or any wildcard pattern
    calls for discovery because a single literal must not suppress the
    patterns in a mixed list.
  - When discovery runs, accept a match against any literal ID or
    wildcard pattern so that users can select model families and
    individual models in a single list. A match cannot add models or
    bypass discovery checks.
  - Match metadata before extracting model IDs because entries for
    different APIs can share the same ID. A match such as
    `{"type":"openai/chat-completions"}` identifies a chat entry;
    it does not establish tool-calling support.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    class "<plain>**±**</plain> AIProviderConfigurationControl" as Control {
      + <plain>**±**</plain> loadProperties(Properties properties): void
      + <plain>**=**</plain> getProperties(): Map<String, String>
      + <plain>**=**</plain> getChangedProperties(): Map<String, String>
      + <plain>**=**</plain> getRemovedProperties(): Set<String>
    }
    class "<plain>**±**</plain> AIProviderConfigurationControl.Editor" as Editor
    package model {
      class "<plain>**±**</plain> AIProviderConfiguration" as Configuration {
        + <plain>**±**</plain> register(UUID id): void
        + <plain>**±**</plain> savedProperties(): Map<String, String>
        {static} + <plain>**±**</plain> settings(\nMap<String, String> values,\nUUID id\n)\n: AIProviderSettings
      }
      class "<plain>**±**</plain> AIProviderSettings" as Settings {
        + <plain>**=**</plain> getProvider(): AIProvider
        + <plain>**+**</plain> getChatApiFormat(): AIChatApiFormat
        + <plain>**+**</plain> isApiKeyRequired(): boolean
        + <plain>**±**</plain> isConfigured(): boolean
        + <plain>**+**</plain> getDiscovery(): AIModelDiscoverySettings
        + <plain>**±**</plain> getModelsAddress(): String
      }
      enum "<plain>**±**</plain> AIProvider" as Provider {
        + <plain>**-**</plain> requiresAddress(): boolean
        + <plain>**=**</plain> fields(): List<String>
        + <plain>**+**</plain> getDefaultChatApiFormat(): AIChatApiFormat
      }
      enum "<plain>**+**</plain> AIChatApiFormat" as Format {
        <plain>**+**</plain> OPENAI
        <plain>**+**</plain> GEMINI
        <plain>**+**</plain> OLLAMA
      }
    }
    Control --> Editor : copy per opening
    Editor --> Configuration : preview by UUID
    Configuration --> Settings : resolve overrides
    Settings --> Provider : predefined configuration
    Provider --> Format : default
    Settings --> Format : effective
  }
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    package chat.request {
      class "<plain>**=**</plain> AiRequestConfigurationResolver" as Resolver {
        + <plain>**=**</plain> resolve(String selectedModelOverride): Issue
      }
    }
    package model {
      class "<plain>**±**</plain> AIChatModelFactory" as Factory {
        {static} + <plain>**±**</plain> createChatLanguageModel(\nAIProviderConfiguration configuration,\nAIModelConfiguration requestConfiguration\n)\n: ChatModel
      }
      class "<plain>**±**</plain> AIProviderSettings" as Settings {
        + <plain>**+**</plain> getChatApiFormat(): AIChatApiFormat
        + <plain>**±**</plain> isConfigured(): boolean
        + <plain>**+**</plain> getDiscovery(): AIModelDiscoverySettings
      }
    }
    Resolver --> Settings : missing setting
    Factory --> Settings : activation and format
  }
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
      class "<plain>**±**</plain> AIProviderSettings" as Settings
      class "<plain>**+**</plain> AIModelDiscoverySettings" as Discovery {
        ~ <plain>**+**</plain> AIModelCatalogSettings discovery
        ~ <plain>**+**</plain> AICapabilitySource capabilitySource
        ~ <plain>**+**</plain> String modelIdPrefix
        ~ <plain>**+**</plain> AIModelCatalogSettings supplementaryMetadata
      }
      class "<plain>**+**</plain> AIModelCatalogSettings" as Catalog {
        ~ <plain>**+**</plain> String url
        ~ <plain>**+**</plain> Map<String, String> headers
        ~ <plain>**+**</plain> JsonNode match
        ~ <plain>**+**</plain> matches(JsonNode entry): boolean
      }
      enum "<plain>**+**</plain> AICapabilitySource" as Source {
        <plain>**+**</plain> OPENROUTER
        <plain>**+**</plain> DISCOVERY
        <plain>**+**</plain> OLLAMA
        <plain>**+**</plain> SUPPLEMENTARY_METADATA
        <plain>**+**</plain> NONE
      }
      class "<plain>**±**</plain> AIModelCatalogCacheKey" as Key {
        + <plain>**±**</plain> AIModelCatalogCacheKey(AIProviderSettings settings)
        + <plain>**-**</plain> getProviderName(): String
        + <plain>**-**</plain> getModelsAddress(): String
        + <plain>**-**</plain> getMetadataAddress(): String
        + <plain>**=**</plain> getAuthenticationFingerprint(): String
        + <plain>**±**</plain> equals(Object object): boolean
        + <plain>**±**</plain> hashCode(): int
      }
      Key -down-> Settings : snapshot without key text
      Settings *-- Discovery
      Discovery *-- Catalog : discovery and supplementary metadata
      Discovery --> Source : one choice
  }
  @enduml
  ```

  - Keep `AIProvider.fields()` confined to identifying the original fixed
    fields. Use one UUID property list for registration and saved values.
    Load only importable fields. Never import or export the key or
    either local key UUID. Retain UUID order,
    secret registration and event-thread snapshot before background
    discovery. Keep network traffic out of both dialogs.
  - Under `ai_provider_<uuid>_`, store `models_address` for an explicit
    URL. Use `discovery_disabled=true` with no URL for an explicit clear
    of Discovery URL. With neither, derive the address. A legacy
    blank Custom model-list address therefore still means derive.
    Entering a URL or resetting it removes the disabled flag.
  - Store `discovery_match`, `discovery_headers`, `model_id_prefix`,
    `supplementary_url`, `supplementary_match` and `supplementary_headers`
    under the same prefix. Store filters and headers as JSON objects,
    never as comma-separated strings. Removing an override by reset
    restores its default. Do not copy resolved defaults into unrelated
    fields.
  - Represent the three chat API formats in `AIChatApiFormat`.
    `AIProvider` identifies predefined configurations, not a separate
    chat implementation per provider. Group menu choices by their
    default formats, not by the effective formats of user configurations.
  - Resolve the format from the predefined configuration in this
    subtask. The later JSON subtask introduces the stored format
    override. Use the effective chat API format in
    `AIChatModelFactory` and `AIModelCatalog` for client selection and in
    `AIModelCatalogCacheKey` to separate discovery results by format.
  - Keep `ai_provider_<uuid>_provider` as the reference from a user
    configuration to its predefined configuration. The six provider
    identifiers remain `openai`, `openrouter`, `requesty`, `custom`,
    `gemini` and `ollama`. Do not assign UUIDs to predefined
    configurations. Preserve the existing migration and script lookup
    rules. Preferences Load still matches user configurations by UUID,
    never by provider identifier.
  - Do not merge UUIDs or reorder accounts.
  - In `AIProviderConfigurationControl.Editor.providerMenu()`, show
    OpenAI-compatible, Gemini and Ollama. The submenu contains
    OpenAI, OpenRouter, Requesty and Custom in that order. Do not
    duplicate them at the top level. For each of the six choices, keep
    direct creation when absent and otherwise show its existing entries
    in Preferences order followed by Add another. Never group accounts
    just because they share a chat API format.
  - Show API key required below API key in Configure providers.
    Set the non-secret `ai_provider_<uuid>_api_key_required` property
    to `true` in the pending entry on manual creation, including Add
    another. Unchecking stores `false`. Reset restores checked by
    setting `true`, not by removing the property. Neither action
    changes the key. Use the usual pending edits, OK, Cancel and
    Preferences Save and Load rules.
  - For saved configurations without this property, preserve the
    previous requirement: optional for Custom and Ollama, required
    for OpenAI, OpenRouter, Requesty and Gemini.
    Apply this in `AIProviderConfiguration.settings(...)` for migrated
    fixed properties, existing UUIDs and older UUID-based Preferences
    exports. An explicit boolean always wins. No new fixed property
    or migration marker is needed.
  - `AIProviderSettings.isConfigured()` requires a nonblank effective
    service address and, only if API key required is checked, a nonblank
    key. Check this before offering any models, including literal IDs
    and cached results, or making discovery or chat requests.
    `AiRequestConfigurationResolver` reports the missing address or
    required key based on the actual values, not the provider type.
    A supplied optional key follows the same authentication and origin
    rules as a required key. With an absent optional key send no
    authentication, including in Gemini chat requests.
  - In Configure providers show the effective Chat API format in the
    selected configuration's header. Keep the existing configuration
    list, header actions and dialog buttons accessible while scrolling
    the selected settings. Use the existing display scale for spacing
    and the available screen bounds for the dialog. Do not include
    the later JSON actions shown in the shared mockups.
  - Under Model discovery, show Discovery URL, the discovery filter
    and headers, Capability source, then the supplementary URL, filter,
    headers and model ID prefix for external lookups. Keep Models
    editable independently of discovery. Inactive settings do not
    trigger requests. Display the effective values, not just overrides.
  - Use the same editable rows for both catalogs. Each filter row
    has a Match field path and a Value. Preserve the comparison type:
    string equality, boolean equality or array membership with a string
    or boolean. Let the user specify the comparison and operand type
    explicitly. Do not infer the type from the text: boolean `true`
    differs from the string `"true"`. Each header row has a name and
    a literal string value. Support adding, editing and removing rows.
    Reject duplicate paths within each filter and duplicate header
    names within each catalog before converting rows to a map.
    Apply the same checks to stored objects on Preferences Load.
  - Clearing the last row stores an explicit empty object, not a reset.
    Clearing the prefix stores an empty string. Reset removes only the
    chosen override. Keep the other fields, the selected source and
    other configurations unchanged. Preserve pending rows by UUID when
    switching entries, including edits in the focused cell.
  - In Configure providers show Discovery URL for every provider.
    Use the same URL in the editor and `AIProviderSettings.getModelsAddress()`.
    For the default, append `/models` for OpenAI-compatible and Gemini
    formats or `/api/tags` for Ollama to the current service address
    with one separating slash. With no service address there is no
    derived URL. Display the result without storing a manual override.
  - Keep three cases distinct across edits, both OK actions, restart
    and Preferences Save and Load. The derived URL follows accepted
    service address changes. An explicit URL, including one supplied
    by JSON, stays fixed. An explicitly cleared URL stays blank with
    discovery disabled even if the service address changes. Reset
    removes the override or disabled state and shows the current
    derived URL. Do not start discovery from the editor or clear the
    chat key on a discovery URL change.
  - Manual clearing changes only the discovery URL. Preserve the filter,
    both catalogs' headers, supplementary URL, prefix and supplementary
    filter, including pending edits. Persist them through both OK actions,
    restart and Preferences Save and Load. While disabled, consult
    neither catalog nor its cache. Reuse the retained settings when
    a manual URL entry or reset supplies a URL and discovery runs.
  - Show one Capability source selector in Configure providers.

    | Value | Capability source | Information used |
    |---|---|---|
    | `openrouter` | OpenRouter | OpenRouter catalog |
    | `discovery` | Discovery response | The discovery entry |
    | `ollama` | Ollama model details | The model's `/api/show` response |
    | `supplementaryMetadata` | Supplementary metadata | Configured catalog |
    | `none` | None | No capability check |

    Store the choice as the non-secret UUID property
    `ai_provider_<uuid>_capability_source`. Preserve the selection
    through editing, both OK actions, restart and Preferences Save and
    Load. Reset restores the predefined source. Manual clearing of
    Discovery URL retains the source inactive. Editing or resetting
    a URL, filter, header or model ID prefix never changes the selection.
  - On a manual switch from Discovery response to None, keep the
    discovery filter visible, editable and unchanged, including pending
    edits and predefined conditions. Accept an empty filter with None.
    Apply every remaining condition, even one testing text output or
    tool calling. Do not classify or remove conditions by field name.
  - With None, run configured discovery and apply its filter and Models.
    Require no additional capability evidence. Do not fetch capability
    information or reuse cached capability exclusions.
  - When checks are enabled, resolve the source of capability information
    before discovery. Use the same source in the editor and at runtime.
    Do not inspect `match` or model metadata to choose it. Changing
    the source invalidates cached and pending results from the old
    source even if the discovery URL and filters stay unchanged.
    Use these predefined sources for manual creation and upgrades:

    | Predefined configuration | Source of capability information |
    |---|---|
    | OpenAI, Gemini, Custom | `openrouter` |
    | OpenRouter, Requesty | `discovery` |
    | Ollama | `ollama` |

    An absent source property uses the predefined source.
  - Finish the active field or cell before checking all edited
    configurations on Configure providers OK, including keyboard OK.
    If validation fails, select the affected UUID and scroll to the
    field without losing any edits or transferring values to Preferences.
    Cancel and window close discard this opening without validation.
    Keep invalid text editable. Identify the configuration and field
    in the error. Do not rebuild effective settings from incomplete
    text on each keystroke.
    Use the same validators for discovery conditions and headers in
    the manual editor and Preferences Load. Validate imported provider
    values on a copy before merging by UUID. Reject invalid provider
    data without applying a partial provider merge or clearing local
    keys. Load unrelated preferences normally. Retain the existing
    Load rule for the local key.
  - Require a nonempty discovery filter for Discovery response and
    a nonempty supplementary filter and URL for Supplementary metadata.
    Validate the conditions without guessing which provider fields
    describe capabilities.
  - Accept `modelDiscovery.headers` and
    `modelDiscovery.supplementaryMetadata.headers` as independent
    optional objects mapping HTTP field names to literal string values.
    Check duplicates separately in each object. Compare header names
    case-insensitively for duplicates and exclusions. Reject invalid
    HTTP field names, line breaks in values, non-string values and
    headers for authentication, cookies, HTTP transport or routing.
    Use HTTP field name syntax (RFC 9110 §5.1). Exclude at least
    `Authorization`, `Proxy-Authorization`, `X-Goog-Api-Key`, `Cookie`,
    `Host`, `Content-Length`, `Transfer-Encoding` and `Connection`.
    Apply the same restrictions to manual edits and Preferences Load.
    Identify the header without echoing its value.
  - Use only the requested catalog's additional headers. Do not merge
    the two sets or forward either to chat. Keep both editable and
    persist them independently for each configuration. Separate cached
    catalog results for different header values, even at the same URL.
    Treat headers as non-secret configuration values. Do not substitute
    credentials into them. Only Freeplane supplies authentication,
    subject to the origin check. The OpenRouter discovery defaults are
    `HTTP-Referer: https://github.com/freeplane/freeplane` and
    `X-Title: Freeplane`.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    class "<plain>**±**</plain> AIModelCatalog" as Catalog {
      + <plain>**±**</plain> getAvailableModels(\nboolean allowsRefresh\n)\n: List<AIModelDescriptor>
    }
    class "<plain>**±**</plain> AIModelListConfiguration" as ListConfig {
      {static} + <plain>**±**</plain> parse(String value): AIModelListConfiguration
      + <plain>**=**</plain> isExplicit(): boolean
      + <plain>**±**</plain> accepts(String modelName): boolean
    }
    class "<plain>**±**</plain> AIModelCatalogState" as Cache {
      ~ <plain>**+**</plain> activate(AIModelCatalogCacheKey key): AIModelCatalogCacheKey
      ~ <plain>**+**</plain> invalidate(UUID id): void
      + <plain>**±**</plain> getFresh(\nAIModelCatalogCacheKey cacheKey\n)\n: AIModelDiscoveryResult
      ~ <plain>**-**</plain> <T> getFreshValue(\nAIModelCatalogCacheKey cacheKey,\nClass<T> valueType\n)\n: T
      ~ <plain>**-**</plain> recordValue(\nAIModelCatalogCacheKey cacheKey,\nObject value\n)\n: void
      + <plain>**±**</plain> recordSuccess(\nAIModelCatalogCacheKey cacheKey,\nList<DiscoveredAIModel> models\n)\n: void
      + <plain>**±**</plain> recordFailure(AIModelCatalogCacheKey cacheKey): void
    }
    Catalog --> ListConfig : literal IDs or filter
    Catalog --> Cache : eligible models by UUID
  }
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    class "<plain>**±**</plain> AIModelCatalog" as Catalog
    class "<plain>**±**</plain> OpenAICompatibleModelDiscovery" as OpenAI {
      + <plain>**±**</plain> discover(\nAIProviderSettings configuration\n)\n: AIModelDiscoveryResult
      ~ <plain>**+**</plain> supplementaryIds(\nAIProviderSettings configuration\n)\n: Set<String>
    }
    class "<plain>**±**</plain> GeminiModelDiscovery" as Gemini {
      + <plain>**±**</plain> discover(\nAIProviderSettings configuration\n)\n: AIModelDiscoveryResult
    }
    class "<plain>**±**</plain> OllamaModelDiscovery" as Ollama {
      + <plain>**±**</plain> discover(\nAIProviderSettings configuration\n)\n: AIModelDiscoveryResult
      ~ <plain>**+**</plain> supportsTextAndTools(\nAIProviderSettings configuration,\nString modelName\n)\n: boolean
    }
    class "<plain>**±**</plain> AIDiscoveryRequest" as Request {
      {static} ~ <plain>**±**</plain> configure(\nHttpURLConnection connection,\nAIProviderSettings configuration,\nMap<String, String> headers\n)\n: void
      {static} + <plain>**=**</plain> sameOrigin(String first, String second): boolean
    }
    Catalog --> OpenAI : data entries
    Catalog --> Gemini : pages
    Catalog --> Ollama : tags or model details
    OpenAI --> Request : each catalog
    Gemini --> Request : each page
    Ollama --> Request : each request
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant AIModelCatalog as C
  participant AIModelCatalogState as Cache
  participant OpenAICompatibleModelDiscovery as Data
  participant GeminiModelDiscovery as Gemini
  participant OllamaModelDiscovery as Ollama
  loop each configured UUID
    alt literal-only list or no discovery URL
      C -> Cache : invalidate(UUID) without reading results
      C -> C : offer literal IDs only
    else discovery
      C -> Cache : activate(key), then getFresh(active key)
      alt fresh
        Cache --> C : eligible models
      else refresh allowed
        alt OpenAI-compatible
          C -> Data : discover(settings)
        else Gemini
          C -> Gemini : discover(settings)
        else Ollama
          C -> Ollama : discover(settings)
        end
        opt successful discovery with matching entries
          alt OpenRouter or Supplementary metadata
            C -> Data : supplementaryIds(settings)
            C -> C : intersect using lookup IDs only
          else Ollama model details
            C -> Ollama : supportsTextAndTools(settings, modelName) per candidate
          else Discovery response or None
            C -> C : no further request
          end
        end
        C -> Cache : record current result or failure
      end
      C -> C : filter original IDs by Models
    end
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    interface "<plain>**-**</plain> OpenAIModelMetadataInterpreter" as Interpreter {
      + <plain>**-**</plain> interpret(OpenAIModelItem modelItem): AIModelCapabilities
    }
    class "<plain>**-**</plain> OpenRouterModelMetadataInterpreter" as Router
    class "<plain>**-**</plain> RequestyModelMetadataInterpreter" as Requesty
    class "<plain>**-**</plain> OpenRouterModelMetadataCatalog" as Metadata {
      {static} + <plain>**-**</plain> String MODELS_ADDRESS
      + <plain>**-**</plain> find(String providerQualifiedModelId): OpenAIModelItem
    }
    class "<plain>**-**</plain> OpenAIModelItem" as Item {
      + <plain>**-**</plain> getId(): String
      + <plain>**-**</plain> isFreeModel(): boolean
    }
    class "<plain>**-**</plain> AIModelCapabilities" as Capabilities {
      + <plain>**-**</plain> isToolCapableTextModel(): boolean
      + <plain>**-**</plain> hasUnknownCapability(): boolean
      + <plain>**-**</plain> hasUnsupportedCapability(): boolean
    }
    enum "<plain>**-**</plain> CapabilitySupport" as Support
    class "<plain>**±**</plain> DiscoveredAIModel" as Model {
      + <plain>**±**</plain> DiscoveredAIModel(\nUUID configurationId,\nString modelName,\nboolean freeModel\n)
      + <plain>**-**</plain> getCapabilities(): AIModelCapabilities
      + <plain>**-**</plain> withCapabilities(\nAIModelCapabilities replacementCapabilities\n)\n: DiscoveredAIModel
    }
  }
  @enduml
  ```

  - Apply conditions to Jackson trees before extracting IDs. The three
    discovery clients read their respective list formats. Use one
    reader for both OpenAI-compatible and supplementary `data` arrays.
    Preserve the free-model indication from the discovery entry alone:
    both `pricing.prompt` and `pricing.completion` must parse as zero.
    Do not copy prices or IDs from supplementary metadata.
  - Check capabilities in one place in `AIModelCatalog` after the list
    request succeeds. Discovery response needs no second pass over
    entries already filtered. For an external source, fetch one catalog
    per refresh with candidates and compare against its matching IDs
    locally. A missing or malformed required array or failed list or
    catalog request fails discovery for this UUID only. A successful
    empty array is not a request failure. Neither case triggers a retry
    with another source. Do not represent unchecked models as having
    known capabilities. Remove the fixed interpreters and the separate
    OpenRouter-only cache and lookup.
  - Pass each connection's additional headers to `AIDiscoveryRequest`.
    Keep the per-request origin check and use the effective chat API
    format's authentication header. Do not copy additional list headers
    into Ollama details.
  - Cache only the resulting eligible models, before filtering by Models.
    Compare UUID, chat API format, service address, key fingerprint,
    discovery URL, source, applicable lookup prefix and both effective
    catalogs' URLs, conditions and headers by value. Do not retain the
    key or a mutable reference to the editor. Keep the existing expiry
    and cache-only reads. A changed identity replaces the active key
    instance for this UUID. Reuse that instance only while unchanged.
    Invalidate on deactivation, deletion or bypass of discovery.
    Accept success or failure only for the still-active instance, even
    after a change back to equal settings. Keep the pending refresh
    check in `ChatModelSelector` before displaying worker results.
  - In `OllamaModelDiscovery`, when using Ollama's own capability
    information, list models at the discovery URL and request
    `/api/show` under the service address for each candidate. Require
    `completion` and `tools` by default. A failed request or absent
    capabilities exclude that candidate without an OpenRouter lookup.
    Do not request `/api/show` when checks are disabled or another
    source is selected.
  - Express OpenAI's
    supplementary lookup as explicit settings in the predefined
    configuration: `https://openrouter.ai/api/v1/models`, prefix
    `openai/`, the OpenRouter filter and the two OpenRouter headers
    on the supplementary request only. Configure the same headers
    independently on OpenRouter's own discovery request. Preserve the
    OpenRouter and Requesty filters as defaults.
  - For manually created Gemini configurations and upgrades from fixed
    or UUID settings, default to the derived discovery URL and
    `"match": {"supportedGenerationMethods": {"contains": "generateContent"}}`.
    Use the same supplementary URL, filter and headers as OpenAI with
    `modelDiscovery.modelIdPrefix` set to `google/` instead of `openai/`.
    Expose each setting for editing and reset. Do not infer either check
    from the effective chat format.
  - In `GeminiModelDiscovery`, keep pagination and apply authentication
    and discovery headers to each page under the same origin and header
    rules as the first page. Evaluate the configured discovery filter
    on each original `models` entry, including fields not previously
    mapped. Remove the hardcoded generation method check and OpenRouter
    lookup. Require a nonblank model name, remove a leading `models/`
    and skip empty IDs. Use this ID for Models, selection and chat.
    Apply the configured prefix only for supplementary lookup.
  - For Custom, keep the existing effective discovery URL and the
    stored Models value when migrating fixed properties or loading
    existing UUID configurations. Preserve the distinction between an
    explicit URL and the URL derived from the service address. Use
    OpenRouter by default. Do not infer the source from OpenRouter
    or Requesty fields in the response.
  - Apply the effective discovery settings of each UUID in
    `OpenAICompatibleModelDiscovery`, `GeminiModelDiscovery` and
    `AIModelCatalog`. Keep additional headers separate
    from authentication. Apply model ID mapping only to supplementary
    lookup, never to the selected or requested model ID.
  - Each `match` is an object. Require nonempty path segments and
    either a string, a boolean or an object containing only `contains`
    with a string or boolean operand. Reject other comparisons at
    the offending path. Use exact array element equality for `contains`.
  - Evaluate each catalog's `match` independently before collecting IDs.
    Use each `data` entry for OpenAI-compatible discovery and supplementary
    catalogs, and each `models` entry for Gemini and Ollama discovery.
    For Ollama, use its nonblank `name` as the ID. Require all
    specified fields on the same entry. A missing field fails the
    condition. A dot in a field path separates nested object
    fields. Compare a string or boolean directly without converting
    between types. Use `{"contains":"tools"}` to require an array
    element, not a substring. Match every field path segment and string
    value, including array elements, case-sensitively in both catalogs.
    Never use one catalog to satisfy the
    other catalog's conditions.
  - Apply the optional prefix only to lookups in OpenRouter or a
    supplied supplementary catalog. Prepend the string to
    the discovered ID for exact comparison with IDs passing the external
    catalog's filter. With no prefix, compare IDs unchanged. Require a
    matching entry even when discovery already confirms both capabilities.
    A supplementary entry alone cannot add a model. Keep the original
    ID for Models, selection, saved references, script requests and chat.
  - Use the same editable prefix for both catalog choices. Include it
    in the effective discovery cache key. Reset restores the predefined
    prefix.
  - With OpenRouter selected, use the same supplementary defaults as
    OpenAI's lookup. Show the effective URL, headers, filter and prefix.
    Use explicit edits for that configuration until reset. Do not copy
    another catalog's headers or ID mapping. Apply both filters and
    require matching IDs. Use the displayed URL for the lookup; never
    contact the default URL behind a blank or edited field.
  - When the resolved source is not `openrouter`, do not add a default
    catalog.
    Missing fields, rejected entries and failed requests never trigger
    an alternative lookup. With no effective supplementary catalog,
    neither request one nor use cached or late results from one.
  - Represent the OpenRouter and Requesty defaults with the same
    case-sensitive `match` conditions available to publishers and users.
    OpenRouter uses both array conditions:
    `"architecture.output_modalities": {"contains": "text"}` and
    `"supported_parameters": {"contains": "tools"}`.
    Requesty uses `"api": "chat"` and `"supports_tool_calling": true`.
  - For every configuration, `AIModelListConfiguration` treats the list
    as explicit only if it has at least one literal ID and no wildcard
    patterns. Retain both kinds of entries in a mixed list. Do not
    rewrite existing lists on upgrade.
  - `AIModelCatalog` checks for an explicit list or disabled discovery
    before consulting the discovery cache. In either case, offer only
    the literal IDs without capability checks, discovery or metadata
    lookup, including on refresh and after restart. Never invoke a
    capability check for a literal ID offered without discovery, even
    when a source is configured. Ignore late results.
    An explicit list does not remove configured discovery settings.
    With discovery disabled, retain patterns in the editable and saved
    list, never offer them as IDs and offer no models if the list has
    no literal IDs. Use those patterns when discovery is configured.
  - Otherwise use configured discovery for empty, wildcard-only and
    mixed lists, including after clearing an explicit list or adding a
    wildcard pattern. For each model passing the configured discovery
    conditions, accept an empty list or a match against any entry. Compare
    the complete discovered ID, not the configuration display name.
    Keep literal ID and wildcard matching case-sensitive.
    Multiple matches for one model do not create additional entries.
  - In `Resources_en.properties`, change
    `OptionPanel.ai_provider_models_address` to Discovery URL.
    Replace `OptionPanel.ai_provider_models.tooltip` with the rules for
    literal-only, mixed, wildcard-only and empty lists, including when
    Discovery URL is blank. Keep comma and newline separators, `*` for
    zero or more characters and `?` for one character.
  - **Living documents:**
    - `freeplane_plugin_ai/README.md` — users configuring providers;
      update: show the OpenAI-compatible submenu and its four choices,
      distinguish the predefined configuration used for field resets
      from the effective chat API format used for requests. Explain
      that API key required starts checked for all new configurations,
      that unchecking it does not delete a key and that upgrades keep
      the existing requirement. Explain discovery, including how to
      use `match` for nested fields, boolean values
      and array membership to check text output and tool calling.
      State that `match` is case-sensitive, including the predefined
      OpenRouter and Requesty filters.
      Explain that discovery headers are public, saved and exported,
      not a place for API keys or other credentials. Describe excluded
      headers and show how to configure OpenRouter headers separately
      for discovery and supplementary metadata.
      List the five choices and each predefined configuration's source.
      Show the required conditions for Discovery response and
      Supplementary metadata.
      Explain when the default check contacts OpenRouter. Show how
      to edit and reset individual conditions and headers. Editing
      other fields does not change Capability source.
      Show how to set a prefix for either external catalog. Distinguish
      the lookup ID from the ID used in Models and chat.
      Show how to disable checks in Configure providers while
      retaining discovery. Explain that selecting None leaves the
      discovery filter active. Use OpenRouter to show how to remove
      its tool condition to include models without tool support.
      Without discovery there are no capability checks.
      Explain the same Models rules as the tooltip, including the
      change for existing mixed lists.
      Explain why a failed Ollama check no longer contacts OpenRouter.
      Show how to replace that check, including for Gemini, and
      distinguish it from retrying a failed check.
      Distinguish clearing the service address from clearing Discovery
      URL, which disables only discovery. Explain how resetting or
      entering a URL reuses retained settings.
      Explain how the default check affects upgraded Custom configurations.

- **Test specification:**
  - **Automated tests:**
    - **±** `ProviderConfigurationPreferencesTest`
      - **+** `selectProviderGroupsOnlyTheOpenAiCompatibleChoices`:
        open Select provider. Verify the top level contains only
        OpenAI-compatible, Gemini and Ollama in order. Open the submenu
        and check OpenAI, OpenRouter, Requesty and Custom in order.
        Create a configuration for each of the six providers. Check
        its service address and verify API key required starts checked
        for all six. Verify Gemini and Ollama remain directly selectable.
      - **±** `choosingAnExistingConfigurationDoesNotAddAnother`:
        open OpenAI-compatible → OpenRouter with another provider of
        that format configured. Verify only OpenRouter entries appear.
        Select one and check its UUID, then use Add another and rename
        the new entry. Accept both dialogs and restart. Verify both
        entries reference `openrouter` with distinct UUIDs and separate
        settings. Check the original selection still refers to its UUID.
      - **±** `customConfigurationsKeepSeparateNamesAndModelListAddresses`:
        select Custom and Add another through OpenAI-compatible at
        non-default scale. Verify separate names and discovery URLs
        survive restart.
      - **+** `apiKeyRequiredIsEditablePerConfiguration`: add two
        Custom configurations. Uncheck API key required for the first
        before choosing Add another. Verify the second starts checked.
        Reset the first and verify it is checked again after restart.
        Verify neither action changes the other entry or either key.
        Load an older UUID-based export without the requirement and
        check that Custom and Ollama still work without keys.
        Check Cancel, OK, restart and Preferences Save and Load preserve
        the distinction between the exported requirement and the secret.
      - **±** `clearingAnAddressKeepsItBlankUntilReset`: repeat with
        API key required unchecked for OpenRouter.
      - **±** `blankServiceAddressBlocksModelsAndRequests`: repeat with
        API key required unchecked for a predefined address.
      - **+** `editingCatalogRowsPreservesTypesAndOtherConfigurations`:
        at non-default scale, scroll to the supplementary settings.
        Verify the rendered labels and edit the visible rows. Use
        `true`, `"true"` and array membership in the same filter.
        Enter a header value of `2` as text. Switch entries while
        editing a cell and check the pending value on return. Remove
        rows, clear and reset individual overrides. Check the effective
        values, comparison types and unchanged source after both OK
        actions, restart and Preferences Save and Load.
      - **+** `invalidCatalogEditsStayWithTheirConfiguration`:
        leave an invalid condition in one configuration and edit
        another. Use keyboard OK. Verify the dialog stays open at
        the offending field with both edits intact. Correct it and
        accept. Repeat with Cancel and window close instead of OK;
        neither validates nor transfers edits.
      - **+** `invalidImportedCatalogLeavesPendingProvidersUnchanged`:
        import a changed address for one UUID and an invalid filter or
        forbidden header for another. Check the error identifies the
        field without exposing header values. Verify no partial merge,
        key deletion or UUID changes. Check unrelated preferences load.
      - **+** `discoveryLabelsDescribeMixedListsAndDisabledDiscovery`:
        verify Discovery URL and the Models tooltip on the rendered
        editor. Check the tooltip distinguishes literal-only lists from
        mixed lists and explains what a blank Discovery URL disables.
      - **+** `discoveryResponseRequiresAFilterInConfigureProviders`:
        select Discovery response, clear the discovery conditions and
        click OK. Verify the editor identifies the missing filter and
        stays open. Add a valid condition and verify OK accepts it.
      - **+** `selectingNoneKeepsTheDiscoveryFilterUntilEdited`:
        start with OpenRouter's predefined Discovery response filter.
        Select None. Verify both conditions remain visible and editable.
        Accept both dialogs and restart. Return text models with and
        without tools and a model without text. Verify only the text
        model with tools is offered. Remove the tools condition, switch
        to Discovery response and back to None before saving. Verify
        the pending text condition alone remains. After saving, both
        text models are offered. Clear the filter, save and restart.
        Verify all three are offered, with no supplementary requests.
      - **+** `geminiDiscoveryDefaultsCanBeEditedIndependently`: add
        Gemini, check the derived URL, generation method filter and
        OpenRouter settings. Edit and reset the supplementary URL,
        headers, filter and model ID prefix individually. Verify
        Capability source stays OpenRouter after each edit and reset.
        Select None manually and verify the discovery filter remains.
        Reset the source and verify OpenRouter returns.
      - **+** `supplementaryMetadataRequiresAFilterInConfigureProviders`:
        with Supplementary metadata selected, clear its filter while
        keeping the discovery filter. Verify OK identifies the missing
        supplementary filter and leaves the editor open. Add a valid
        condition and verify OK accepts the settings.
      - **+** `discoveryOverridesApplyOnlyToTheEditedConfiguration`:
        create two OpenRouter configurations. Change the additional
        headers, capability interpretation, supplementary lookup and
        model ID mapping for one. Verify the other retains its defaults.
        Check Cancel discards the edits and both OK actions followed
        by restart preserve them. Verify manual edits and Preferences
        Load cannot send excluded headers, for either catalog.
      - **+** `discoveryUrlShowsTheDerivedAddressUntilOverridden`:
        verify the displayed URLs for OpenAI-compatible, Gemini and
        Ollama configurations with service addresses with and without
        trailing slashes. Change the service address and check the
        derived URL follows it. Enter a separate URL and verify it stays
        fixed through another address change. Reset and verify the
        displayed URL and actual discovery destination agree.
      - **+** `clearingDiscoveryUrlKeepsOtherDiscoverySettingsInactive`:
        clear Discovery URL with a key and `chat-*, special` in Models.
        Check Cancel discards the edit. Repeat and accept both dialogs.
        Restart, change the service path and round-trip Preferences
        Save and Load. Verify the field stays blank, only `special`
        is offered, no catalog is requested and the key is unchanged.
        Reset and check the derived URL is visible before saving.
        Verify discovery resumes only after both OK actions.
      - **+** `restoringDiscoveryUrlReusesTheRetainedSettings`:
        edit both filters, supplementary URL, prefix and both sets of
        headers before manually clearing Discovery URL. Save, restart
        and exercise Preferences Save and Load. Check no cached models
        appear and neither catalog is contacted. Restore discovery by
        reset and, separately, by entering a URL. Check actual headers,
        supplementary lookup ID and offered IDs reflect retained edits.
    - **±** `ProviderConfigurationUpgradeTest`
      - **+** `upgradePreservesTheExistingApiKeyRequirement`: upgrade
        fixed and UUID-based configurations for all six providers with
        addresses and no keys. Verify only Custom and Ollama remain
        usable without keys after two restarts. Repeat with explicit
        requirements opposite to the previous ones on existing UUIDs.
        Verify the explicit values survive.
      - **+** `geminiUpgradeKeepsBothDiscoveryChecks`: upgrade fixed
        and existing UUID Gemini settings. Verify the derived URL uses
        the configured service, both filters match the predefined
        settings and the supplementary catalog uses OpenRouter with
        its headers and `google/` prefix. Replace the lookup with a
        discovery capability check and restart. Verify the upgrade
        does not restore the lookup.
      - **+** `customUpgradePreservesDiscoveryAndUsesTheDefaultCapabilityCheck`:
        start with fixed Custom properties and, separately, existing
        UUID properties. Use a mixed model list and test both an explicit
        model-list address and an address derived from the service.
        Upgrade and restart twice. Verify the same effective URL,
        explicit or derived as before, including a previously blank
        Custom model-list address that meant derive from the service.
        Check the unchanged stored list, stable UUID and default
        OpenRouter check after each restart. No discovery filter is
        inferred from provider metadata.
    - **±** `AIProviderConfigurationTest`
      - **+** `catalogSettingsRejectInvalidConditionsAndHeaders`:
        check both catalogs with empty path segments, unsupported
        operands, extra comparisons and duplicate fields. Check
        invalid HTTP names, non-string values, line breaks, mixed-case
        forbidden names and duplicates differing only by case. Allow
        the same header name once per catalog. Verify errors identify
        the path or header without its value.
      - **+** `predefinedConfigurationsChooseTheirCapabilitySources`:
        check OpenAI, Gemini and Custom use OpenRouter, OpenRouter
        and Requesty use their discovery responses and Ollama uses
        its own model details. Verify editing a filter alone cannot
        change the source.
      - **+** `missingApiKeyRequiredKeepsLegacyProviderDefaults`: load
        all six providers with addresses, no keys and no stored
        requirement. Verify only Custom and Ollama are configured.
        Override each requirement and verify the opposite result.
        Verify an empty effective address still prevents use.
    - **±** `AiRequestConfigurationResolverTest`
      - **+** `customConfigurationReportsMissingRequiredKey`: select
        a Custom configuration with an address and a required but blank
        key. Check the configuration error identifies the key, not the
        address. Make the key optional and verify the error disappears.
    - **±** `AIModelListConfigurationTest`
      - **±** `literalEntryMakesWholeValueExplicit`: rename to
        `mixedListUsesDiscoveryAndMatchesLiteralIdsAndPatterns`. Parse
        `openai/*, exact-model, exact-model, other?model`. Check automatic
        mode, matches for the literal and both patterns, and rejection
        of an unrelated ID, `Exact-model` and `OpenAI/gpt-5`.
      - **=** `emptyAndWildcardOnlyValuesUseAutomaticMode`: verify
        automatic mode and wildcard matching for existing lists.
    - **-** `OpenRouterModelMetadataInterpreterTest`
      - **-** `requiresToolsAndTextOutput`: replaced by
        `configuredFieldsCanDescribeOpenRouterAndRequestyMetadata`.
    - **-** `RequestyModelMetadataInterpreterTest`
      - **-** `requiresChatApiAndToolCalling`: replaced by
        `configuredFieldsCanDescribeOpenRouterAndRequestyMetadata`.
    - **-** `OpenRouterModelMetadataCatalogTest`
      - **-** `matchesOnlyExactProviderQualifiedIds`: covered by
        `metadataIdMappingLeavesTheDiscoveredIdUnchanged` with exact,
        unqualified and partial IDs.
      - **-** `failedRefreshMakesMetadataUnavailable`: replaced by
        `failedSupplementaryRefreshDoesNotReuseExpiredResults`.
    - **±** `AIModelCatalogCacheKeyTest`
      - **±** `authenticationFingerprintIsNonReversibleCacheIdentity`:
        construct keys from settings. Retain equality for identical
        settings, separation for changed credentials and the 64-digit
        fingerprint without the secret.
    - **±** `AIModelCatalogTest`
      - **±** `clearingTheChatAddressBlocksCachedModelsAndDiscoveryAtAnExplicitUrl`:
        keep the explicit URL and the existing assertions when replacing
        the fixed metadata catalog. Verify neither catalog is requested
        after clearing the service address.
      - **+** `changingBackToTheSameSettingsRejectsTheEarlierRefresh`:
        hold a discovery response, change the filter, refresh, then
        restore the original filter and refresh again. Release the first
        request last. Verify neither its success nor its failure can
        replace the newest result, including on a cache-only read.
        Repeat with discovery disabled and re-enabled between requests.
      - **+** `disabledDiscoveryOffersOnlyLiteralIds`: with a cleared
        Discovery URL check empty, wildcard-only, mixed and literal-only
        lists. Verify only distinct literal IDs are offered. Check no
        catalog or model details request occurs even with a cached
        result for that UUID.
      - **+** `failedSupplementaryRefreshDoesNotReuseExpiredResults`:
        expire a successful lookup, then fail only the supplementary
        request. Verify the previously eligible ID is absent on refresh
        and on a cache-only read. An unrelated UUID stays available.
      - **±** `automaticOpenAIUsesExactDirectAndMetadataIntersection`:
        verify only `openai/gpt-visible` matches `gpt-visible` with
        the predefined prefix. Exclude an ID missing from OpenRouter.
      - **±** `automaticOpenRouterAndRequestyUseNativeMetadata`:
        verify each predefined filter rejects the incompatible entries
        and no supplementary catalog is requested.
      - **±** `automaticCustomPrefersNativeMetadataThenOpenRouter`:
        rename to `customDiscoveryDefaultsToOpenRouter`.
        With a discovery URL alone and then with only a `type` filter,
        require matching OpenRouter metadata for both capabilities.
        Reject missing IDs and entries failing either catalog's filter.
        Respond with capability fields in discovery and verify their
        presence does not change the source. Add conditions matching
        those fields and check OpenRouter is still the source.
      - **+** `disablingCapabilityChecksIgnoresCachedAndLateExclusions`:
        discover an ID absent from the capability catalog. Disable
        checks, keeping discovery and filters unchanged. Verify the ID
        appears without a capability lookup and a late exclusion does
        not hide it. Re-enable checks and verify the unchecked result
        cannot bypass the check.
      - **+** `changingOnlyTheCapabilitySourceRechecksModels`: with
        identical discovery responses and filters, change the source
        from OpenRouter to the discovery response. Use a model passing
        the filter but missing from OpenRouter. Verify it becomes
        available and neither cached nor late results reverse the change.
      - **+** `failedCapabilityChecksDoNotTriggerOpenRouterLookup`:
        configure capability checks on discovery. Return entries with
        matching, missing and contradictory fields. Verify only the
        matching entry is offered and no OpenRouter request occurs.
        Repeat with failed discovery and verify no OpenRouter request.
      - **+** `differentSupplementaryHeadersKeepCatalogResultsSeparate`:
        use the same supplementary URL with different header values
        returning disjoint IDs. Verify each configuration offers only
        the IDs matched with its own headers, including on cache hits.
      - **+** `removingSupplementaryMetadataIgnoresCachedAndLateResults`:
        start with Supplementary metadata and a discovery filter that
        a model passes. The supplementary catalog excludes it. Select
        Discovery response with the same discovery filter and remove
        the supplementary catalog. Verify the model appears, no
        external lookup runs and a late result cannot exclude it again.
      - **+** `changingCapabilitySettingsRechecksCachedModels`: discover
        a model, then change only the capability interpretation so that
        the response no longer establishes tool support. With no
        supplementary metadata, verify the model is no longer offered.
      - **+** `configuredSupplementaryMetadataRequiresBothCatalogsToMatch`:
        use independent filters and discovery entries that already
        confirm both capabilities. Include one ID passing both filters,
        one absent from each catalog and one failing each filter in
        turn. Repeat with a required field missing from each catalog.
        Vary the case of a field name, string value and array element
        in each catalog separately. Reject each case mismatch. Only
        the ID passing both filters is offered. With Supplementary
        metadata selected as the capability source, repeat without a
        discovery filter. Require the ID in both catalogs and reject
        an ID present in both if its supplementary conditions fail.
      - **+** `metadataIdMappingLeavesTheDiscoveredIdUnchanged`: use
        OpenRouter and then a supplied supplementary catalog. For
        each, change only `modelDiscovery.modelIdPrefix` with a cached
        result. Check the new lookup ID determines eligibility and
        the original ID is filtered and offered. Also verify omission
        of the prefix compares unchanged IDs.
      - **±** `explicitProviderSkipsDiscoveryAndMetadata`: use only
        literal IDs for the explicit lists. With OpenAI, Gemini and
        Ollama checks enabled, verify the catalog offers the listed IDs
        without discovery, capability checks or metadata requests.
      - **+** `mixedModelListCannotBypassDiscoveryChecks`: enable
        discovery with a filter requiring tool support and a list of
        `chat-*`, `special` and `missing`. Return only `chat-image` and
        `special`, both without tool support. Verify
        discovery runs and the catalog offers no models, including no
        fallback to either literal ID.
    - **±** `ProviderConfigurationRequestTest`
      - **+** `sharedChatFormatPreservesProviderLookupAndRouting`:
        configure OpenAI, OpenRouter, Requesty and Custom with distinct
        names, keys and loopback addresses. Resolve each by its provider
        identifier. Verify each request uses OpenAI-compatible Chat
        Completions with that entry's UUID, address, key and model ID.
      - **+** `missingRequiredKeyBlocksModelsDiscoveryAndChat`: use a
        loopback service with a required key. Verify no literal or
        discovered models are offered and no requests reach the server
        with a blank key, including for a saved selection. Supply a key
        and verify authenticated discovery and chat. Make it optional
        and check the key still travels to that origin. Remove it and
        verify the service receives requests without authentication.
        Cover each chat API format. Check both request headers and
        Gemini's query string for the absence of authentication.
      - **+** `existingCustomConfigurationDiscoversOnlyForNonliteralOrEmptyLists`:
        load existing Custom settings with a loopback model-list address.
        Check a literal-only list makes no request. For empty, wildcard-only
        and mixed lists, return IDs with missing metadata, an empty
        `supported_parameters` array or `supports_tool_calling: false`.
        Supply matching OpenRouter metadata for only some IDs using
        a test catalog. Verify the model list and the default check
        both apply regardless of the discovery capability fields.
        Verify the saved list is unchanged.
      - **±** `discoveryOnAnotherPortOmitsTheChatKey`: repeat with
        None selected for capability checks.
      - **+** `editingOpenRouterSettingsUsesOnlyTheDisplayedCatalog`:
        keep OpenRouter selected and override its supplementary URL,
        filter and headers with loopback settings. Verify only the
        displayed catalog receives the lookup, its filter determines
        eligibility and the chat key stays at the chat origin. Supply
        the default catalog through a test connection that records
        any unintended request instead of contacting OpenRouter.
      - **+** `eachCatalogReceivesOnlyItsOwnHeaders`: configure two
        loopback catalog URLs with distinct values for the same header
        and a separate header unique to each. Check both requests and
        verify chat receives none of these headers. Repeat on the same
        origin and with headers omitted from either catalog. Verify the
        other catalog's headers are never inherited.
      - **+** `supplementaryLookupKeepsTheChatKeyAtTheChatService`:
        select `"capabilitySource": "supplementaryMetadata"` and
        configure supplementary conditions for text output and tool
        calling. Serve discovery at the chat origin and supplementary
        metadata on another port. Verify the second server receives no key.
        Set `modelDiscovery.modelIdPrefix` to `openai/`. Match
        `gpt-example` to `openai/gpt-example` and check the selection,
        script request and authenticated chat request use `gpt-example`.
        Verify no additional OpenRouter lookup.
      - **+** `removingGeminiSupplementaryMetadataStopsCatalogRequests`:
        serve two Gemini pages with one ID each and a supplementary
        catalog on another port matching just one prefixed ID. Check
        both pages receive the key, the other port receives no key,
        and only the matched ID is offered. Replace supplementary
        metadata with a discovery capability check both models pass
        and refresh. Check both IDs appear with no further
        supplementary request. Verify chat uses the unprefixed ID.
    - **±** `OllamaModelDiscoveryTest`
      - **±** `retainsCompletionModelsWithTools`: use the predefined
        source and require both capabilities without a second catalog.
      - **±** `showFailureUsesExactOpenRouterFallback`: rename to
        `missingOllamaCapabilitiesExcludeOnlyThatModelWithoutOpenRouter`.
        Return a failed details request, absent and empty capabilities,
        then both capabilities for another model. Verify only the last
        model is offered and no OpenRouter lookup occurs.
      - **+** `ollamaFiltersTagsBeforeRequestingModelDetails`: return
        two named entries with different metadata. Only the matching
        entry triggers a details request. Verify the list headers are
        absent on that request and same-origin authentication remains.
      - **+** `disabledCapabilityChecksRequestOnlyOllamaTags`: disable
        checks and return a named model from `/api/tags`. Verify it
        is offered without `/api/show` or OpenRouter requests.
      - **+** `openRouterSourceSkipsOllamaModelDetails`: choose
        OpenRouter for capabilities. Verify the list is requested,
        no details request is sent and the OpenRouter check determines
        which listed models remain.
    - **±** `GeminiModelDiscoveryTest`
      - **±** `discoversAllPagesAndUsesExactGoogleMetadata`: exercise
        the predefined filters. Preserve checks for pagination,
        authentication and exact IDs. Supply matching supplementary
        metadata for a model lacking `generateContent` and check it
        is still excluded. Also exclude a model passing the first
        filter but missing from the supplementary catalog.
      - **±** `failedListRequestFailsDiscovery`: keep the failure and
        absence of supplementary lookup with the configurable catalog.
      - **+** `geminiUsesOnlyTheConfiguredDiscoveryFilter`: keep
        a supplementary capability check that passes. Replace the
        generation method filter with a condition on a different field,
        then omit it. Check an entry without `supportedGenerationMethods`
        can match, a mismatched field excludes it only with the filter,
        and missing names never yield models.
      - **+** `crossOriginGeminiPagesReceiveHeadersWithoutTheKey`:
        check each page receives the configured discovery headers
        without `x-goog-api-key` or supplementary headers.
    - **±** `OpenAICompatibleModelDiscoveryTest`
      - **±** `parsesStandardModelResponseForEveryProviderIdentity`:
        with no discovery filter, keep each UUID, skip null entries
        and missing IDs and ignore unrelated fields. Verify both prices
        zero mark a model free; missing or nonzero prices do not.
      - **+** `matchRequiresAllConditionsOnTheSameEntry`: return
        two entries with the same ID. One supports only text output,
        the other only tool calling. Check neither matches. Include
        another entry with both array elements and verify it matches.
        Verify `"tools-extra"` does not match `{"contains":"tools"}`.
      - **+** `configuredFieldsCanDescribeOpenRouterAndRequestyMetadata`:
        apply each predefined `match` filter to a Custom configuration.
        Vary one condition at a time and verify which entries match
        for arrays, strings and booleans. Check `Text`, `Tools` and
        `Chat` fail where the defaults require `text`, `tools` and
        `chat`. Repeat with the predefined configurations.
      - **+** `discoveryHeadersFollowTheConfiguration`: compare two
        OpenRouter configurations, one with the default `HTTP-Referer`
        and `X-Title` and one without them. Verify the outgoing headers
        differ as configured and same-origin authentication still works.

- **Implementation notes:**
  - **Interpretations:**
    - With OpenRouter selected and its supplementary URL explicitly
      cleared, discovery cannot confirm any candidate. It makes no
      supplementary request. Reset restores the OpenRouter URL.
    - A filter row's Comparison choice specifies both the comparison
      and the operand type. This keeps boolean and string values
      distinct even when the displayed text is identical.
  - **Tradeoffs:**
    - A pending chat selector refresh reads the catalog without network
      access to activate the current settings immediately. The worker
      can then discard a superseded list before starting a capability
      lookup. This does not cancel requests already in flight.
    - Discovery requests with additional headers do not follow automatic
      redirects, even within the same origin. This keeps those headers
      at the configured destination.

## Subtask: Add or update a provider configuration by pasting its settings

- **Status:** review
- **Scope:** A provider publishes one JSON object outside Freeplane. In
  Configure providers, Select provider → Paste JSON… creates a new
  configuration. Update from JSON… in the selected configuration's
  header updates only that configuration. Provide a publisher guide and
  a machine-readable JSON Schema alongside the AI plugin. Link to them
  from the instructions for Freeplane users.

  Require `chatApiFormat` and `serviceAddress`. Allow a change of
  format or origin without changing the configuration UUID, name or
  predefined configuration. Apply the same Models and discovery rules
  as in Make model discovery configurable. Validate the entire object
  before applying any field. Replace Models and API key required only
  when supplied. Replace discovery settings as a whole; omission
  disables discovery and removes even inactive settings.
  Creating adds and selects a new entry with no API key. Unless the
  JSON specifies `"apiKeyRequired": false`, the key is required.
  Updating changes only the selected entry. If a JSON update sets
  the first address or changes the origin with an existing key, ask
  the same key deletion question as for a manual change. On refusal,
  keep the current service address and API key but apply the other settings
  eligible for update.
  Keep the key if the chat service origin is unchanged. Show the settings
  on the right for review. The user enters their own API key if needed.
  Apply the same Configure providers and Preferences OK and Cancel rules
  as for manual edits. Leave all other configurations and unrelated
  preferences alone.
- **Motivation:** A provider can give its users working settings without
  requiring Freeplane to distribute or advertise the provider.
- **Scenario:** A provider publishes settings for its OpenAI-compatible
  service. In Configure providers, the user chooses Select provider →
  Paste JSON…, pastes the settings and clicks OK.
  With `"chatApiFormat": "openai"`
  and `"name": "Example"`, Freeplane adds a Custom configuration named
  Example. Whether the provider omits `apiKeyRequired` or specifies
  `true`, the editor shows API key required checked and the key empty.
  If the user saves now, Example offers no models until the user enters
  a key. Another OpenAI-compatible service that needs no key can use
  the same chat API format with `"apiKeyRequired": false`.
  The user renames Example to Work. Later, the user selects Work,
  clicks Update from JSON… beside Copy UUID and Delete, and pastes
  revised JSON that still names Example but omits `apiKeyRequired`.
  Work keeps its name and UUID, and API key required stays checked.
  A later update with `"apiKeyRequired": false` unchecks it without
  deleting the user's key.

  If a revision misspells `modelDiscovery` as `modelDiscovey`, Freeplane
  identifies the unknown field instead of removing discovery settings.
  If the revision contains two `serviceAddress` fields, Freeplane reports
  the duplicate instead of choosing one address. The user can correct
  the JSON without losing pending edits.

  A pasted service address or discovery URL such as
  `http://api.example.org/v1` produces a validation error. The user can
  correct it to `https://api.example.org/v1`. A local service address
  such as `http://localhost:11434` is also accepted.

  The provider specifies `["chat-*"]` and publishes its catalog at a
  different origin from its chat service. The user reviews the settings,
  enters a key and accepts Configure providers and Preferences. Freeplane
  requests the catalog without the key. The provider specifies only
  `"match": {"type": "chat"}` and omits both `capabilitySource` and
  `supplementaryMetadata`.
  Two IDs match the pattern, but only one has type `chat`. Capability
  source shows OpenRouter. Freeplane offers that ID
  only if OpenRouter confirms text output and tool calling. Neither
  catalog receives the chat key. Chat still uses the key at the chat
  service. The separate OpenRouter configuration is
  unchanged. Cancelling Preferences instead would discard the new
  configuration and key.

  The publisher adds `"headers": {"X-Catalog-Version": "2"}` in
  `modelDiscovery`. Freeplane sends it to the discovery catalog only.
  A pasted `Authorization` header is rejected before the update takes
  effect.

  The publisher adds a supplementary catalog at
  `https://example.org/metadata` but still omits `capabilitySource`.
  With only the URL, Freeplane reports that
  `modelDiscovery.supplementaryMetadata.match` is missing. The existing
  discovery filter on `type` does not supply the missing conditions.
  The user adds `"match": {"supportsText": true, "supportsTools": true}`
  inside `supplementaryMetadata`. Capability source now shows
  Supplementary metadata. Freeplane uses
  the two published catalogs without also contacting OpenRouter.
  If the publisher keeps that catalog but selects OpenRouter, Discovery
  response, Ollama model details or None, Freeplane identifies the
  conflicting fields and leaves the JSON editable without changing the
  selected configuration.

  A private catalog lists `chat-local` without capability information.
  The publisher sets `"capabilitySource": "none"`, retaining the
  `chat` type filter and `chat-*` pattern. Capability source shows
  None. Freeplane offers `chat-local` if it
  matches both, without consulting OpenRouter. It still excludes
  entries of another type and IDs outside the pattern.

  An OpenRouter configuration has a discovery filter, headers,
  supplementary catalog settings and `chat-*, special` in Models.
  The user then accepts a JSON update with only a URL inside
  `modelDiscovery` and no `models` field. Discovery now uses that URL
  without the previous filter, additional headers or supplementary
  catalog settings. The default OpenRouter capability check applies.
  Models still contains `chat-*, special`.

  The user pastes a revision with the same discovery settings and two
  literal IDs instead of the pattern. Freeplane keeps the discovery URL
  and metadata filter but offers both IDs without requesting the catalog.
  Clearing Models or adding a wildcard pattern would resume discovery.

  With the two IDs still in Models, the user pastes a revision with
  `"modelDiscovery": {}`. Freeplane reports that `modelDiscovery.url`
  is required and leaves the configuration unchanged. The user removes
  the entire `modelDiscovery` field. The revision now omits both
  `models` and `modelDiscovery`. Freeplane removes the discovery URL
  and metadata filter, keeps both IDs and offers them without requesting
  the catalog, even after restart. The user changes Models to
  `chat-*, special`. Only `special` is offered.

  A later revision supplies `modelDiscovery` but omits `models`.
  Freeplane resumes discovery with the user's list. Of three models
  passing the checks, `chat-small` matches the retained pattern,
  `special` matches the literal ID and `other` is not offered.
  The user's API key and saved model references stay unchanged.

  The user pastes the same discovery settings with
  `"models": ["chat-*, special"]`. Freeplane identifies the invalid
  entry and leaves the pending list unchanged. The user corrects it to
  `"models": ["chat-*", "special"]`. A later revision with the same
  discovery settings and `"models": []` clears the list. All three
  discovered models passing the checks are now offered.

  The provider changes `chatApiFormat` from `openai` to `gemini` at the
  same origin. Work remains under Custom with the same UUID, but chat
  uses Gemini. Freeplane keeps the key without asking, just as it does
  for a path change from `/v1` to `/v2`. If the selected model is no
  longer offered, it remains selected but unavailable.

  A later update changes the host. Freeplane shows the old and new
  origins and asks for confirmation before clearing the key. After
  confirmation the editor shows the new address and an empty key field.
  If the user declines instead, the editor keeps the current address
  and key but applies the revised model list and discovery URL.
  Cancelling Preferences discards the entire pending update in either case.

  Another publisher can specify Gemini's predefined OpenRouter lookup by
  setting `"capabilitySource": "openrouter"` and
  `"modelIdPrefix": "google/"` directly in `modelDiscovery`, without
  supplying a second catalog URL. Chat uses `gemini-example`.
  The user pastes an update selecting `"capabilitySource": "discovery"`
  with a discovery URL but no `match`. Freeplane identifies the missing
  `modelDiscovery.match` instead of reusing the old generation method
  filter. The user adds conditions for text output and tool calling.
  Freeplane now offers `gemini-example` if it satisfies those conditions,
  without contacting OpenRouter.
  If a required field is missing, Freeplane excludes the model
  rather than trying OpenRouter.

- **Glossary:**
  - **Capability source:** use the choices defined in Make model
    discovery configurable. For published settings:
    - The selector corresponds to `modelDiscovery.capabilitySource`.
      If omitted in a discovery object, the source is the supplied
      supplementary catalog or, in its absence, OpenRouter. The value
      `none` disables the check.
    - With a supplied supplementary catalog, the only permitted explicit
      choice is Supplementary metadata. None also conflicts with a
      supplied catalog.

  ```mermaid
  flowchart TD
    catalog[Supplementary metadata] -->|when supplied, determines| source[Capability source]
    source -->|Discovery response requires a nonempty| filter[Discovery filter]
    source -->|None disables| check[Capability check]
  ```

- **Constraints:** Use JSON, not Java properties, for pasting. Services
  that use the same chat API format use the same value. Differences in
  model discovery do not create separate chat API formats. The JSON
  contains neither a UUID nor an API key. Creation assigns a new UUID.
  An update keeps the selected configuration's UUID and provider
  identifier. Never use a pasted name or address to choose an existing
  configuration. Do not ship the publisher's configuration or merge
  provider-specific code from issue #3084.
  Depends on Make model discovery configurable for the editable
  settings, their persistence and discovery behavior. Reuse Protect
  API keys when service addresses change for address changes and key
  clearing, including interrupted saves.
- **Briefing:** The AI plugin owns Configure providers. Its editor
  keeps pending properties and unfinished table rows by configuration
  UUID. Preferences Load merges configurations by UUID. Pasting a
  publisher's JSON is a separate operation. The predefined configuration
  currently supplies both the chat API format and field reset defaults.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    class "AIProviderConfigurationControl" as Control {
      + getProperties(): Map<String, String>
      + loadProperties(Properties properties): void
      + getRemovedProperties(): Set<String>
    }
    class "AIProviderConfigurationControl.Editor" as Editor
    package model {
      class "AIProviderConfiguration" as Config {
        {static} + FIELDS: List<String>
        {static} + settings(\nMap<String, String> values,\nUUID id\n)\n: AIProviderSettings
        + register(UUID id): void
      }
      class "AIProviderSettings" as Account {
        + getProvider(): AIProvider
        + getChatApiFormat(): AIChatApiFormat
        + sameService(AIProviderSettings other): boolean
      }
      enum "AIProvider" as Provider {
        + getDefaultChatApiFormat(): AIChatApiFormat
      }
      class "AIModelDiscoverySettings" as Discovery {
        {static} ~ resolve(\nAIProvider provider,\nString address,\nboolean disabled,\nFunction<String, String> value\n)\n: AIModelDiscoverySettings
        + validate(): void
      }
    }
    Control --> Editor : copy per opening
    Editor --> Config : selected UUID
    Config --> Account : builds
    Config --> Discovery : resolves settings
    Account --> Provider : delegates format
    Discovery --> Provider : derives URL by default format
  }
  @enduml
  ```

  - The UUID field list drives registration, saved properties and
    Preferences Load. Save excludes the key and both local key UUIDs.
    Load validates a copy before merging. Keeping a local key requires
    equal provider identifiers and equal effective service and discovery
    addresses. Load is not an update from a publisher.
  - The header, chat client, discovery client, authentication and cache
    key already read the effective format. There is no format override.
    Menu grouping and script lookup use the predefined configuration.
  - Jackson already checks duplicates and trailing tokens in stored
    catalog objects. Catalog validation identifies a property and
    offending name, not a location in a publisher's JSON document.

  ```plantuml
  @startuml
  actor User
  participant "Configure providers" as Editor
  participant "Preferences" as Prefs
  User -> Editor : select or add a configuration
  Editor -> Editor : show format, Copy UUID and Delete
  User -> Editor : edit a catalog cell
  User -> Editor : switch configurations
  Editor -> Editor : finish edits and keep rows by UUID
  User -> Editor : OK
  Editor -> Editor : serialize edited rows into a copy
  Editor -> Editor : validate every configuration
  alt invalid
    Editor --> User : show affected configuration and field
  else valid
    Editor -> Prefs : transfer pending settings
  end
  @enduml
  ```

  - Edited rows are separate from the property map. Replacing just the
    properties leaves those rows able to overwrite the replacement on
    OK. Manual address confirmation currently updates the visible key
    field, whose listener changes the key and both local key UUIDs.
  - `ProviderConfigurationPreferencesTest` exercises the modal editor,
    focused cells, Save, Load and restart. Its menu assertion ends at
    Ollama. `ProviderConfigurationRequestTest` captures chat and catalog
    requests on loopback servers.
  - `freeplane_plugin_ai/README.md`: Configure providers, Models and
    discovery, Capability source, and Filters and headers describe
    manual editing only. The repository has no provider configuration
    schema or JSON Schema validator dependency. The AI plugin tests
    already inspect schema data. No project glossary or living document
    list was found.
- **Analysis:**
  - Keep the JSON Schema and publisher guide with the AI plugin so
    that publishers can refer to the contract for a specific release.
    Keep the user instructions in the plugin README.
  - Keep creation under Select provider → Paste JSON… and put Update
    from JSON… beside Copy UUID and Delete so that users choose the
    operation and its target before pasting. Updating preserves the
    configuration referenced by saved model selections.
  - Use the pasted `name` only on creation so that a provider update
    cannot overwrite names users choose to distinguish configurations.
  - Require `chatApiFormat` and `serviceAddress` for both creation and
    updates so that the provider can publish one configuration for both
    operations without relying on existing settings.
  - Accept exactly `openai`, `gemini` and `ollama` because these identify
    the three supported chat API formats. OpenRouter and Requesty use
    `openai`, not separate provider-specific values.
  - Keep the predefined configuration reference on every JSON update
    so that changing the service origin or chat API format does not
    move the entry in Select provider, redirect provider identifier
    lookup or change field reset defaults. Apply the JSON update rules
    independently of that reference.
  - Create a Custom configuration for `openai` because Custom supports
    OpenAI-compatible chat without inferring a predefined service from
    a name or address.
  - Reject unknown fields so that misspelled settings cannot silently
    trigger the rules for omitted fields. Allow provider-defined names
    in each catalog's `match` because they identify catalog metadata.
  - Reject duplicate fields in every object so that no value silently
    overrides another.
  - Require HTTPS for all pasted addresses except
    that HTTP is allowed for `localhost` and loopback addresses so that
    local services can use HTTP without accepting unencrypted remote
    addresses from a publisher.
  - Allow a change of `chatApiFormat` independently of key retention
    because one origin can support multiple chat API formats with the
    same key.
  - Apply the same key deletion confirmation to JSON updates, manual
    address edits and address resets in Configure providers because
    any of these can redirect a key to another chat service origin.
  - If the user declines key deletion, keep the current chat service
    address and key so that the rest of the update can still be applied.
  - Retain `supplementaryMetadata` because publishers may need a
    different external catalog. Do not require this object for
    `openrouter` because Freeplane already supplies the catalog URL,
    headers and capability conditions.
  - Put `modelIdPrefix` directly in `modelDiscovery` because both
    OpenRouter and a supplied supplementary catalog can use a lookup
    prefix, but an explicit OpenRouter choice excludes the
    `supplementaryMetadata` object.
  - Reject a supplied `supplementaryMetadata` catalog with any explicit
    `capabilitySource` other than `supplementaryMetadata` because a
    configuration has only one source. Do not silently ignore the
    catalog or perform a check the publisher disabled.
  - When a publisher omits `capabilitySource`, use the supplied
    supplementary catalog so that Freeplane does not contact a third
    catalog. Default to OpenRouter only when both settings are absent.
  - Use the same default as manual creation when a publisher omits
    `apiKeyRequired`. Preserve the current requirement on update so
    that unrelated changes do not override the user's setting.
  - Only the user supplies or replaces the API key because the provider
    publishes the JSON for multiple users.
  - Require one nonblank string per ID or pattern in the JSON array
    because Models would split an entry containing a comma or line
    break. Accept an empty array so a publisher can clear the list
    without changing the meaning of omission.
  - Keep the model list editable after every paste. Replace even a
    user-edited list when the provider supplies `models`; otherwise
    preserve it so that unrelated updates keep the user's choices.
  - Replace all discovery settings with a supplied `modelDiscovery`
    object so that previous headers, filters and supplementary metadata
    cannot silently affect the publisher's configuration.
  - When the JSON omits `modelDiscovery`, disable discovery and remove
    its settings so that a later discovery configuration cannot reuse
    an obsolete URL or filter.
  - Require a nonempty `modelDiscovery.url` whenever `modelDiscovery`
    is present because discovery needs an explicit destination. Neither
    an empty object nor a metadata filter alone specifies a URL.
  - Use only `models` for literal IDs and wildcard patterns so that
    discovery has one model-ID filter, not two independent filters.
  - A nonempty literal-only list skips discovery even when the JSON
    supplies `modelDiscovery` so that literal IDs work the same way
    in pasted, manual and existing configurations. Retain the discovery
    settings for later changes to the list.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai {
    class "<plain>**±**</plain> AIProviderConfigurationControl" as Control
    class "<plain>**±**</plain> AIProviderConfigurationControl.Editor" as Editor
    package model {
      class "<plain>**+**</plain> AIProviderJson" as Json {
        {static} + <plain>**+**</plain> parse(String json): AIProviderJson
        + <plain>**+**</plain> create(UUID id): Map<String, String>
        + <plain>**+**</plain> update(\nUUID id,\nMap<String, String> pending\n)\n: Map<String, String>
      }
      class "<plain>**=**</plain> AIModelCatalogSettings" as Catalog {
        {static} ~ <plain>**=**</plain> parse(\nString prefix,\nString url,\nString headers,\nString conditions\n)\n: AIModelCatalogSettings
      }
      enum "<plain>**=**</plain> AICapabilitySource" as Source {
        {static} ~ <plain>**=**</plain> parse(String value): AICapabilitySource
      }
    }
    Control --> Editor : copy per opening
    Editor --> Json : paste
    Json --> Catalog : validate each catalog
    Json --> Source : check explicit choice
  }
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.ai.model {
    class "<plain>**±**</plain> AIProviderConfiguration" as Config {
      {static} + <plain>**±**</plain> FIELDS: List<String>
      {static} + <plain>**±**</plain> settings(\nMap<String, String> values,\nUUID id\n)\n: AIProviderSettings
      + <plain>**=**</plain> register(UUID id): void
    }
    enum "<plain>**±**</plain> AIChatApiFormat" as Format {
      <plain>**=**</plain> OPENAI
      <plain>**=**</plain> GEMINI
      <plain>**=**</plain> OLLAMA
      {static} ~ <plain>**+**</plain> parse(String value): AIChatApiFormat
    }
    class "<plain>**±**</plain> AIProviderSettings" as Account {
      + <plain>**±**</plain> AIProviderSettings(\nUUID configurationId,\nString displayName,\nAIProvider provider,\nAIChatApiFormat chatApiFormat,\nString serviceAddress,\nAIModelDiscoverySettings discovery,\nString apiKey,\nboolean apiKeyRequired,\nAIModelListConfiguration modelListConfiguration\n)
      + <plain>**=**</plain> getProvider(): AIProvider
      + <plain>**±**</plain> getChatApiFormat(): AIChatApiFormat
      + <plain>**=**</plain> sameService(AIProviderSettings other): boolean
    }
    class "<plain>**±**</plain> AIModelDiscoverySettings" as Discovery {
      {static} ~ <plain>**±**</plain> resolve(\nAIProvider provider,\nAIChatApiFormat chatApiFormat,\nString address,\nboolean disabled,\nFunction<String, String> value\n)\n: AIModelDiscoverySettings
      + <plain>**=**</plain> validate(): void
    }
    Config --> Format : resolve once per UUID
    Config --> Discovery : pass provider and format
    Config --> Account : build effective settings
    Account --> Discovery : discovery settings
  }
  @enduml
  ```

  - Add `chat_api_format` to the UUID field list. Store the exact
    JSON string, not the display label, as the non-secret property
    `ai_provider_<uuid>_chat_api_format`. Resolve a missing property
    from the predefined configuration, including on older Preferences
    Load. Reject an unrecognized stored value on Load before merging
    any provider settings. Leave fixed-property migration unchanged.
  - Keep the existing Load key checks. Compare provider identifier
    and both effective addresses, including a derived Discovery URL.
    A format change with all three unchanged retains the local key.
    Save and Load must preserve the format independently of `provider`.
  - Derive Discovery URL from the current service address and effective
    format on reset: `/api/tags` for Ollama, `/models` otherwise. Keep
    the predefined configuration for other reset defaults. Do not
    derive a URL while discovery is explicitly disabled.

  ```plantuml
  @startuml
  actor User
  participant "Configure providers" as Editor
  participant AIProviderJson as Json
  participant AIProviderConfiguration as Config
  participant "Preferences" as Prefs
  User -> Editor : Paste JSON… or\nUpdate from JSON…\nfor selected UUID
  Editor -> Editor : finish manual address\nand cell edits
  loop until accepted or cancelled
    Editor -> Json : parse(json)
    alt invalid
      Json --> Editor : location and error, no changes
    else valid
      alt create
        Editor -> Json : create(new UUID)
        Editor -> Config : register(new UUID)
        Editor -> Editor : append and select
      else update
        Editor -> Json : update(selected UUID,\npending values)
        opt existing key and (first address or changed origin)
          Editor -> User : Delete the API key?
          User --> Editor : Yes clears key\nNo retains address and key
        end
        Editor -> Editor : replace settings and discard\nthis UUID's old catalog rows
      end
    end
  end
  opt Configure providers OK after validation
    Editor -> Prefs : transfer pending values
    opt Preferences OK
      Prefs -> Prefs : apply changes\nand removals
    end
  end
  @enduml
  ```

  - Keep the paste dialog inside the AI plugin. Use a multiline JSON
    editor with scrolling and the same OK and Cancel actions for both
    operations. Use the existing display scale and available screen
    bounds. Keep the header and its actions visible without overlap,
    including at a non-default scale. Use English translation resources
    for the actions, instruction and errors. Show that the input is one
    configuration without an API key or UUID, as in views 05–08.
    OK validates exactly one object with the plugin's Jackson parser,
    strict duplicate detection and rejection of trailing tokens. Report
    syntax errors at the one-based line and column and select the
    affected line. Preserve field locations while parsing so that an
    unknown or repeated field can be located even in a nested object.
    Show the full path or array index for field errors. Use the parsed
    field name and location, not parser messages containing input
    values. Keep the text and target available for correction.
    Cancel and window close discard only this paste.
  - `AIProviderJson` has no access to Swing, the property store or
    the network. Parse without coercion. Keep absent fields distinct
    from explicit false, empty strings, objects and lists. Reject null
    rather than treating it as omission. Optional `name` is a string;
    a missing or blank name on creation uses the provider label for
    display without making the label the stored name.
  - Build a separate proposed property map for one UUID, excluding
    the order property. For an update start with that UUID's pending
    properties, including local key properties. Do not mutate the input.
    Reuse the manual origin comparison and confirmation in the editor.
    On Yes clear the key with a fresh matching pair of local key UUIDs.
    On No restore the exact pending address property, including absence
    or explicit blank. Preserve both key UUIDs whenever keeping the key.
  - Finish the focused cell into its existing draft without validating
    the old rows. Only an accepted update discards the selected UUID's
    drafts and replaces its properties, including removals. Rebuild the
    fields even if selection did not change. Creation, errors and paste
    dismissal preserve every existing draft. Retain all other UUIDs'
    drafts through the normal Configure providers validation.
  - Refresh labels and selection from the accepted values. Do not run
    discovery, issue chat requests or change model selection while
    pasting. Use the existing change and removal comparison for
    Preferences OK.
  - Use the same validators for discovery conditions and headers as
    Configure providers and Preferences Load. Never accept either local
    key UUID in published JSON.
  - Accept only `name`, `chatApiFormat`, `serviceAddress`, `apiKeyRequired`,
    `models` and `modelDiscovery` at the top level. Validate the fields
    in `modelDiscovery` by exact name: `url`, `match`, `capabilitySource`,
    `modelIdPrefix`, `headers` and `supplementaryMetadata`. Inside either
    `match`, accept provider-defined metadata names instead of a fixed list.
    Accept only `url`, `match` and `headers` in `supplementaryMetadata`.
  - Each `match` is an object. Use nonblank dot-separated path segments.
    Each operand is a string or boolean, either directly for equality
    or inside an object containing only `contains` for array membership.
    All conditions must match the same entry, case-sensitively and
    without type conversion.
  - Accept `modelDiscovery.headers` and
    `modelDiscovery.supplementaryMetadata.headers` as independent
    optional objects mapping HTTP field names to literal string values.
    Check duplicates separately in each object. Compare header names
    case-insensitively for duplicates and exclusions. Reject invalid
    HTTP field names, line breaks in values, non-string values and
    headers for authentication, cookies, HTTP transport or routing.
    Reject invalid pasted headers before applying any field or asking
    to clear a key. Identify the header without echoing its value.
  - Detect duplicate field names within each JSON object during parsing,
    before a later value can replace an earlier one. This includes
    `match` and repeated fields with identical values. Report the unknown
    or duplicate field and its location, keep the JSON editable and
    leave the pending entry unchanged. Do not apply omission rules or
    prompt for key deletion on invalid input.
  - Validate both required top-level fields, `chatApiFormat` and
    `serviceAddress`, before creating or updating an entry. Report a
    missing field by name. Never substitute a default or a value from the
    selected configuration. Leave pending settings unchanged on failure.
  - Validate `chatApiFormat` as an exact, case-sensitive string on
    creation and update. Route `openai` to OpenAI-compatible Chat
    Completions, `gemini` to native Gemini and `ollama` to native Ollama
    through `AIChatModelFactory`. Neither the display name nor discovery
    settings select the chat client. Report other values as errors at
    `chatApiFormat` without changing the pending configuration.
  - Use the effective format for the header, chat client, discovery
    response format, authentication and cache identity. A format-only
    change must not reuse models cached for the previous format.
  - Never replace `provider` on Update from JSON…. Preserve menu
    placement, provider identifier lookup and predefined field defaults.
    Do not overwrite pasted values with those defaults. Apply the
    mapping from format to predefined configuration only on creation.
  - Do not merge UUIDs or reorder accounts.
  - For creation, map `openai` to `AIProvider.CUSTOM` (stored as
    `custom`), `gemini` to `AIProvider.GEMINI` and `ollama` to
    `AIProvider.OLLAMA`. Do not infer a built-in provider from the
    display name, chat service address or discovery URL.
  - Accept `apiKeyRequired` only as a JSON boolean. Apply a supplied
    value to the selected configuration on update or to the new one on
    creation. On creation, store `true` when the field is omitted for
    all three formats, including `openai` mapped to Custom and `ollama`.
    Only an explicit `false` makes the key optional on creation.
  - If an update omits `apiKeyRequired`, preserve the effective checkbox
    value before the update, including pending edits and the previous
    requirement of an upgraded configuration, even across a format
    change. Do not treat false as omission.
  - On creation and update, a supplied `modelDiscovery` must be an
    object with a nonblank string `url`.
    Never infer a missing URL from the chat service, provider defaults
    or saved settings. Validate even when a literal-only list would skip
    discovery. Report a missing or blank URL as an error at
    `modelDiscovery.url` before applying any field or prompting for key
    deletion. Keep the JSON available for correction.
  - Require at least one valid condition in the selected catalog's
    own filter. For `discovery` check `modelDiscovery.match`. For
    `supplementaryMetadata`, explicit or inferred, check
    `modelDiscovery.supplementaryMetadata.match`. Reject a missing,
    empty or non-object required filter. Neither the other catalog's
    filter nor pending or predefined conditions satisfy this requirement.
    Identify the full path of the invalid filter before applying any
    field or prompting for key deletion, even for a literal-only list.
  - On creation and update, validate `serviceAddress`, `modelDiscovery.url`
    and `modelDiscovery.supplementaryMetadata.url` independently when
    present. Require nonblank strings containing absolute URLs with
    a host.
    Allow HTTPS. Allow HTTP only for the host `localhost` (ignoring
    case), an IPv4 loopback address in `127.0.0.0/8` or the IPv6
    loopback address `::1`. Check the parsed host, not a string prefix
    or a DNS lookup. Reject all other schemes and non-loopback HTTP
    addresses, including private network addresses. Identify the invalid
    field before changing pending settings or asking to clear a key.
  - In Select provider, append a separator and Paste JSON…
    (`ai_paste_json`) after Ollama.
  - Select provider → Paste JSON… always
    creates a new entry, even with a configuration selected or a matching
    name. On acceptance append a fresh UUID, select the new entry and
    start with an empty API key. Use the supplied `name` as the initial
    display name.
  - Place Update from JSON… (`ai_update_from_json`) immediately
    before Copy UUID and Delete in the selected entry's
    header. With no selection, show none of these actions. Open the same
    paste dialog for both operations. For an update, target only the
    UUID selected at the time of the click.
    Do not write the `name` property, whether or not the JSON contains
    `name`. Preserve the pending value, including unsaved edits, an
    empty name or an unset property. Do not copy a display-only label
    into the property. Keep the list position and saved model references.
    Do not append an entry or select a different model.
    Cancelling the paste leaves the pending settings unchanged.
  - Apply a supported change of `chatApiFormat` to the same UUID even
    when the user declines key deletion and keeps the current address.
    After Preferences OK, use the new chat API format for requests.
    Preserve the saved UUID and model ID. If the resulting model list
    no longer offers the selected model, show it as unavailable without
    selecting a replacement.
  - Finish any manual service address edit before starting an update.
    Use the required JSON address on creation. A blank JSON
    `serviceAddress` remains invalid and never triggers key deletion.
    For validated updates, compare the proposed address against the
    selected pending entry using the manual origin check. Use exactly
    the same question and answers, including for a first address.
    If the origin is unchanged, retain the key without prompting, even
    if the chat API format, chat path or discovery URL changes. If no
    key is present, there is no key deletion to confirm.
    Declining key deletion is not cancelling the paste: apply the other
    settings eligible for update in either case.
    After refusal use only the retained address for chat. A supplied
    discovery URL still applies, but a different origin never receives
    the key. If the retained address is blank, make no requests.
    Only Configure providers OK followed by Preferences OK commits
    the update.
  - Keep the API key and Models fields editable after creation and
    updates. Never populate the API key from JSON. If `models` is
    absent, start with an empty list on creation or keep the current
    list, including pending edits, on update. If present, replace the
    list rather than appending to it.
  - On creation and update, validate `models` as a JSON array, without
    coercion. Each decoded element must be a nonblank string containing
    neither commas nor line breaks, including escaped CR and LF. Check
    before trimming or joining. Reject the entire paste on any invalid
    element. Identify `models` or the failing index, such as `models[1]`,
    before applying changes or prompting to delete a key.
  - Map each literal ID or wildcard pattern to one entry in Models.
    An empty array clears the field. Leave the existing comma and
    newline separators for manual entry unchanged.
    Use `modelDiscovery.url` for the discovery URL and
    `modelDiscovery.match` for the metadata filter. Do not read, store
    or display a second set of ID patterns.
  - As in manual discovery, the chat API format does not select or
    restrict the capability source. Accept an optional
    `modelDiscovery.supplementaryMetadata` object with its own required
    nonblank `url`, optional `headers` and required nonempty `match`.
    Reject `modelDiscovery.supplementaryMetadata.modelIdPrefix` as unknown.
  - Accept `modelDiscovery.capabilitySource` only as `openrouter`,
    `discovery`, `ollama`, `supplementaryMetadata` or `none`. Use the
    corresponding choice in Make model discovery configurable.
    Reject invalid values before changing the pending configuration or
    prompting for key deletion. Selecting `supplementaryMetadata` needs
    a valid `modelDiscovery.supplementaryMetadata` object.
    On creation and update, reject `modelDiscovery.supplementaryMetadata`
    together with an explicit `modelDiscovery.capabilitySource` of
    `openrouter`, `discovery`, `ollama` or `none`. With a supplied catalog,
    accept only omission of the source or explicit `supplementaryMetadata`.
    Check the supplied fields, not URL equality, inherited values or
    the current pending catalog. Identify both fields and keep the JSON
    editable. Validate even when a literal-only list skips discovery.
    Use an explicit `capabilitySource` as supplied.
    If omitted, the presence of `supplementaryMetadata` selects that
    catalog; only its absence selects `openrouter`. Validate the entire
    discovery object against the selected source before storing the
    choice. An invalid catalog never selects OpenRouter. Ignore the
    previous choice, pending catalog, predefined source and chat API
    format. Show the resolved choice in the editor.
    Do not apply either default if the whole discovery object is absent.
  - Accept `modelDiscovery.modelIdPrefix` as an optional string. Apply
    it to OpenRouter or supplementary metadata lookup, whether the
    source was explicit or inferred. An inferred catalog uses the same
    URL, filter, headers and prefix as the explicit choice. Omission
    means no prefix even for an entry with a predefined prefix. Reset
    restores the predefined prefix.
  - When a pasted `modelDiscovery` omits `supplementaryMetadata`, remove
    the previous supplementary URL, headers and filter. Do not restore
    those overrides on restart. Keep any `modelIdPrefix` supplied
    directly in the replacement discovery object. Resolve the source
    of capability information from the replacement.
  - Accept `"capabilitySource": "openrouter"` without a
    `supplementaryMetadata` object. As when both fields are omitted,
    show the default OpenRouter URL, headers and conditions for text
    output and tool calling in Configure providers. Use the same
    catalog and filter as for OpenAI's supplementary lookup. Do not
    inherit the previous catalog's headers or ID mapping. Include the
    source and effective conditions in discovery cache identity.
    Apply both filters and require matching IDs.
  - After validating the entire paste, replace discovery settings
    together in the pending entry, independently of `models`, even for
    a literal-only list. Do not merge either catalog's `headers` or
    `match` with old entries. Omitted settings, including
    `modelDiscovery.modelIdPrefix`, retain no previous, inactive or
    predefined values. A URL alone enables discovery there without additional
    discovery headers or a discovery filter. The default OpenRouter
    capability check applies separately. Omitting the whole
    `modelDiscovery` object disables discovery and removes all discovery
    settings. Do not retain disabled copies.
    Remove the corresponding saved values only after both OK actions.
    Keep patterns in `models` subject to the separate model list rule.
    Do not infer discovery from an empty list, wildcard patterns or a
    default model-list address when the paste has disabled it.
    On omission retain only `discovery_disabled=true` among discovery
    settings. Removing overrides does not erase the predefined
    configuration. Its defaults remain available for manual editing.
    On replacement clear the disabled flag, store the explicit URL and
    resolved source, and store `{}` for omitted discovery headers and
    filter and an empty string for an omitted prefix. Remove all three
    supplementary overrides when no catalog is supplied. For a supplied
    catalog store its URL, filter and headers (`{}` if omitted).
  - **Living documents:**
    - `freeplane_plugin_ai/README.md` — users configuring providers;
      update: explain creation, selecting the target for an update,
      correcting errors, entering a key and accepting or cancelling.
      Link to the publisher guide and schema rather than repeating
      the specification.
    - `freeplane_plugin_ai/provider-configuration.schema.json` — editors
      and publishing tools; create: describe the accepted object using
      JSON Schema Draft 2020-12. Constrain fields, types, required
      properties, enum values, model entries, conditions, headers and
      capability source combinations. Keep validation in the plugin
      independent of the schema file.
    - `freeplane_plugin_ai/provider-configuration.md` — publishers;
      create: link to the schema. Explain the accepted fields and types,
      chat and discovery request and response conventions, the three
      exact format strings and creation mapping, HTTPS and loopback
      rules, authentication and validation before applying changes.
      Distinguish parser checks from schema checks, including duplicate
      fields, case-insensitive header rules and parsed hosts. Provide
      complete fictional examples for different discovery strategies,
      without credentials or UUIDs.
      Explain API key required and discovery, including preservation
      of names, UUIDs, predefined configurations and keys. Explain that
      omitting `apiKeyRequired` requires a key on creation but preserves
      the requirement on update. Show `"apiKeyRequired": false` for a service
      that accepts requests without a key.
      Show one ID or pattern per `models` array element. Distinguish
      omitting the list from clearing it with an empty array.
      List the five `modelDiscovery.capabilitySource` values and each
      predefined configuration's choice. Show how omitting the field
      selects a supplied supplementary catalog or otherwise OpenRouter.
      For a supplied catalog, show both permitted forms: omit the
      source or select `supplementaryMetadata`. Explain why all other
      explicit choices conflict. Distinguish both omission cases from
      `none` and omitting discovery entirely.
      Show the nonempty `match` required in the discovery or
      supplementary catalog when it supplies capability information,
      including when a supplementary catalog is selected by omission.
      Show how to specify additional headers and `match` independently
      for each catalog.
      Show `modelDiscovery.modelIdPrefix` with
      OpenRouter and with a supplied supplementary catalog. Distinguish
      the lookup ID from the ID used in Models and chat.
      Show how to disable checks in JSON while retaining discovery.
      Explain key deletion confirmation and which values are updated
      on refusal. A JSON update replaces the entire discovery
      configuration or removes it if `modelDiscovery` is absent.

- **Test specification:**
  - **Automated tests:**
    - **+** `AIProviderJsonTest`
      - **+** `publisherExamplesAreAcceptedForCreationAndUpdate`:
        check the README and guide links. Parse each complete JSON
        example from the guide, create and update a configuration,
        and verify the resulting settings support the example.
      - **+** `schemaMatchesTheProviderParser`: read the published
        schema with Jackson. Compare its allowed and required fields,
        types, format and source choices, model and filter constraints
        and source combinations with valid and invalid parser cases.
        Distinguish checks that require the original input text.
      - **+** `requiresOneCompleteObject`: reject empty input, an array,
        a scalar, null, malformed JSON, a second object and trailing
        non-whitespace. Verify syntax errors include line and column.
      - **+** `unknownAndDuplicateFieldsIdentifyTheOffendingLocation`:
        reject unknown fields at the top level, in both catalog objects
        and beside `contains`. Check repeated fields at each level,
        including both header objects, metadata paths and `contains`.
        Use identical and different values. Verify the full path and
        location, without revealing header values. Permit the same
        header and metadata names once in each catalog.
      - **+** `onlySupportedFieldTypesAndFormatsAreAccepted`: vary
        each field independently. Reject nulls, non-string addresses
        and formats, quoted or numeric booleans, non-object discovery,
        supplementary metadata and headers, and non-string prefixes.
        Reject `OpenAI`, `custom`, `openrouter`, `requesty` and unknown
        formats. Check the offending path, including for literal Models.
      - **+** `proposalPreservesTheInputAndExcludesOtherConfigurations`:
        update one UUID in a map containing two. Verify the input stays
        unchanged, the proposal contains only the target's properties,
        and omitted Models and key requirement preserve pending values.
        With a missing or blank name and omitted Models, verify a new
        entry has an empty list, no key or local key UUIDs and the
        provider label for display only.
      - **+** `optionalNameMustBeAString`: reject null and non-string
        values on creation and update. Accept missing and blank names.
      - **+** `suppliedCatalogConflictsWithEveryOtherCapabilitySource`:
        use valid discovery and supplementary URLs and nonempty filters
        in both catalogs. Reject `openrouter`, `discovery`, `ollama` and
        `none` with that supplementary object. Check the error identifies
        both fields, including when its URL equals OpenRouter's. Omit
        the source and then select `supplementaryMetadata` explicitly.
        Verify both forms select the supplied catalog.
      - **+** `conditionsRequireSupportedComparisons`: reject non-object
        filters, empty path segments, unsupported comparisons and extra
        fields beside `contains` in either catalog. Verify the full error
        path. Accept string and boolean equality and membership without
        changing the operand type.
      - **+** `addressesAllowHttpOnlyForLocalhostAndLoopback`:
        vary the service and both catalog URLs separately. Reject
        missing required URLs and empty or whitespace-only text. Accept
        HTTPS for `api.example.org` and HTTP for `localhost`, `LOCALHOST`,
        `127.0.0.1`, `127.0.0.2` and `[::1]`. Reject HTTP for
        `api.example.org`, `localhost.example.org`, `127.0.0.1.example.org`,
        `192.168.1.1` and `[::2]`. Reject relative paths, absent hosts
        and non-HTTP(S) URLs. Check the offending field for each.
      - **+** `rejectsInvalidHeadersInEitherCatalog`: try mixed-case
        `Authorization`, `Proxy-Authorization`, `X-Goog-Api-Key`, `Cookie`,
        `Host`, `Content-Length`, `Transfer-Encoding` and `Connection`.
        Try a malformed name, a line break in a value, a non-string
        value and two spellings differing only in case. Check the
        error identifies the header without revealing its value.
      - **+** `modelsRequireOneIdOrPatternPerString`: reject a scalar,
        object and null instead of an array. Put a blank string,
        whitespace, number, boolean, null, object, array, comma or
        escaped CR or LF after a valid first element. Expect `models`
        or `models[1]`. Accept an empty list and separate literal and
        wildcard strings.
    - **±** `ProviderConfigurationPreferencesTest`
      - **±** `selectProviderGroupsOnlyTheOpenAiCompatibleChoices`:
        expect Paste JSON… after Ollama. Keep the four submenu choices
        and manual creation checks.
      - **+** `syntaxErrorKeepsThePasteEditable`: submit the missing
        comma from view 06. Verify the error reports line and column,
        the affected line is selected, the text remains editable and
        no entry is added. Correct the comma and accept in the same
        dialog. Verify exactly one new entry. Cancel Configure providers
        and verify no persisted change.
      - **+** `unknownFieldsPreventCreationAndUpdate`: paste JSON with
        `modelDiscovey`, `apiKey`, `uuid`, either local key UUID
        or `modelDiscovery.patterns`
        in separate attempts. Verify each error identifies the field,
        no entry is created and existing discovery settings and pending
        edits remain unchanged. Correct the JSON and verify a provider
        metadata name such as `endpoint_type` is accepted inside `match`.
      - **+** `providerDefinedHeadersApplyOnlyToDiscovery`: paste
        `X-Catalog-Version` with value `2`, edit it to `3`, accept both
        dialogs and restart. Check the discovery request carries `3`,
        chat does not, and Preferences Save and Load keep the value.
      - **+** `invalidDiscoveryHeadersPreventCreationAndUpdate`:
        paste a forbidden header on creation and, in the supplementary
        catalog, on update to another origin. Expect a field error
        without revealing values, changing pending entries, prompting
        to clear a key or making a request.
      - **+** `duplicateFieldsKeepThePasteEditable`: repeat
        `serviceAddress` on creation and a nested metadata name on
        update. Check the error identifies the repeated field and its
        location, the JSON remains editable and no change or key prompt
        occurs.
      - **+** `creationAndUpdatesRequireChatApiFormatAndServiceAddress`:
        try both operations with each required field omitted in turn
        and with only `models`. Check the error identifies the missing
        field, no entry is added and the selected entry, including
        pending edits and its key, is unchanged. Supply the missing
        fields and verify the same JSON works for both operations.
      - **+** `pastedConfigurationsRequireAKeyUnlessExplicitlyDisabled`:
        create entries for `openai`, `gemini` and `ollama` with
        `apiKeyRequired` omitted, true and false. Verify the effective
        requirement before and after restart. Only explicit false
        permits a literal model to be offered without a key.
      - **±** `apiKeyRequiredIsEditablePerConfiguration`: paste two
        `openai` configurations, one omitting `apiKeyRequired` and one
        specifying false. Verify only the first checkbox is selected.
        Verify both values survive restart. Apply an update
        with false to the first entry. Toggle and reset the checkbox,
        verifying the other configuration and both keys are unchanged.
        Check Cancel, OK, restart and Preferences Save and Load preserve
        the distinction between the exported requirement and the secret.
      - **+** `omittingApiKeyRequiredKeepsTheCurrentRequirement`: update
        a configuration with an unsaved checkbox change and omit
        `apiKeyRequired`. Check the pending value survives. Repeat for
        upgraded Gemini and Ollama entries without a stored requirement.
        Change Gemini to the Ollama format and vice versa. Accept both
        dialogs and restart.
        Verify the original requirement persists in each case. Supply
        the opposite boolean and verify it takes effect without changing
        the key at the same origin.
      - **+** `apiKeyRequiredRejectsNonBooleanValues`: try a quoted
        boolean, a number and null. Verify a field error, no new entry
        and no change to pending settings.
      - **+** `pastingOpenAiFormatAlwaysCreatesACustomConfiguration`:
        create configurations using `openai` with the names and service
        addresses of OpenAI, OpenRouter and Requesty, and with an
        unrelated name and address. Use literal IDs without discovery.
        Verify each is listed under Custom, keeps its supplied name
        and address, and has provider `custom` after restart.
      - **+** `pastedChatApiFormatSelectsTheChatClient`: create
        configurations using `openai`, `gemini` and `ollama` with the same
        display name and literal model ID. Enter keys and accept both
        dialogs. After restart select each entry and verify its loopback
        server receives the corresponding chat request path, model ID
        and authentication header. Repeat after changing the format
        of an existing entry.
      - **+** `unsupportedChatApiFormatsPreventCreationAndUpdate`:
        try `openrouter` on creation and `OpenAI` on update. Check
        the error identifies `chatApiFormat`, no entry is created and
        the selected entry keeps its pending settings.
      - **+** `modelDiscoveryRequiresANonblankUrlOnCreationAndUpdate`:
        paste an empty discovery object, one containing only `match`
        and one with an empty, whitespace-only, null or numeric `url`.
        Try creation and an update with an existing discovery URL, a
        literal-only list and a changed chat origin. Verify the error
        identifies `modelDiscovery.url`, no key prompt appears, no entry
        is created and all pending settings remain unchanged. Supply a
        valid URL in the same dialog and retry successfully with and
        without `match` when the capability source is OpenRouter.
      - **+** `discoveryCapabilitySourceRequiresANonemptyDiscoveryMatch`:
        paste a discovery URL and `"capabilitySource": "discovery"` on
        creation without `match` and on update with `"match": {}`.
        Include a pending filter, a literal-only list and a changed
        origin with a key on update. Verify the error identifies
        `modelDiscovery.match`, no key prompt appears and nothing is
        created or changed. Correct the filter in the same dialog and
        verify the supplied conditions replace the pending ones.
      - **+** `pastedAddressesAllowHttpOnlyForLocalhostAndLoopback`:
        on creation and update, paste a remote HTTP service address
        and then an invalid catalog URL. Verify the field error,
        unchanged pending settings, no key prompt and no request.
        Correct to HTTPS and to loopback HTTP in the same dialog.
      - **+** `updateFromJsonEditsOnlyTheSelectedConfiguration`:
        open Configure providers at a non-default display scale with no
        entries. Verify Select provider lists OpenAI-compatible,
        Gemini, Ollama, a separator and Paste JSON… in order and no
        update button is shown. Add two configurations and switch between them.
        Check Update from JSON…, Copy UUID and Delete appear together
        without clipping or overlap. Click Update from JSON… for each
        selection, paste distinct settings and verify only that entry
        changes. Cancel another update and verify no pending edits change.
      - **+** `acceptedUpdateReplacesOnlyTheSelectedCatalogDrafts`:
        edit rows for two UUIDs. Leave a cell focused with invalid
        text. Submit invalid JSON, cancel and repeat with window close.
        Check both drafts remain editable. Accept valid JSON replacing
        both catalogs on the selected UUID. Verify only its old rows
        disappear and cannot return on switching entries, either OK
        or restart. Repeat with discovery omitted. Verify creation
        from JSON leaves the original drafts untouched.
      - **+** `pastingANewConfigurationNeverReplacesTheSelectedOne`:
        select an existing configuration and create another from JSON
        with the same name and service address. Check the original is
        unchanged and the new entry has a different UUID and no key.
      - **+** `pastedNameSetsOnlyTheInitialDisplayName`: create Example
        from JSON. Rename it to Work and select it while another entry
        is named Example. Apply revised JSON naming Example. Verify only
        Work receives the new settings and keeps its pending name and
        UUID. Accept both dialogs and restart to check persistence.
        Repeat with a blank name and with the name property unset,
        supplying and omitting `name` on update. Check neither value is
        replaced by the pasted name or a display-only label.
      - **+** `pastedUpdateChangesOnlyTheSelectedConfiguration`: select
        the second of two entries with the same name. Edit its model
        list, then paste JSON with a different list for the same chat
        service. Check the pasted list replaces the edited list. Accept both
        dialogs and restart. Verify the replacement persists, the first
        entry is untouched and the order, UUIDs, API key and saved model
        reference are unchanged.
      - **+** `jsonUpdateKeepsThePredefinedConfigurationForResets`:
        update an OpenRouter entry without a key to another origin
        using `openai`, `apiKeyRequired: false` and no discovery. Save
        and restart. Verify the same UUID remains under OpenRouter,
        not Custom, with the supplied address, optional key and no
        discovery. Reset the address and check the OpenRouter default
        returns without changing the other fields. Reset the key
        requirement and verify API key required is checked.
      - **+** `sameOriginUpdateKeepsTheKeyWithoutConfirmation`: change
        the chat path and, separately, the discovery URL through JSON.
        Verify no key deletion prompt appears and the same chat key
        remains after both OK actions and restart.
      - **+** `sameOriginFormatChangeKeepsTheKeyAndSavedSelection`:
        update an OpenRouter entry to the Gemini format at the same
        origin. Check no key deletion prompt appears. Accept both
        dialogs and restart. Verify the UUID, provider identifier,
        menu placement and key are unchanged. Verify discovery and
        chat use Gemini rather than the old format or its cached models.
        Check Preferences Save and Load preserve the provider identifier
        and effective format separately. Repeat with a revised
        model list that omits the selected ID. Check the original UUID
        and ID remain selected but unavailable, with no replacement.
      - **+** `discoveryUrlResetUsesTheUpdatedChatApiFormat`: update
        a Custom configuration to Ollama and an Ollama configuration
        to OpenAI-compatible. Check the header, explicit pasted URL
        and reset to the current address plus `/api/tags` and `/models`
        respectively. Check the predefined configuration and other
        discovery settings stay unchanged after reset and restart.
      - **+** `loadingProviderSettingsValidatesTheChatApiFormat`: load
        an older UUID export without a format and check the predefined
        format applies. With unchanged provider and effective addresses,
        load a format change and check the key stays. Import a valid
        change followed by an invalid format on another UUID. Verify
        the error identifies that UUID and field, neither configuration
        nor local keys change and unrelated preferences still load.
      - **±** `manualAddressCheckWaitsUntilEditingEnds`: also check
        the pending edit finishes once before Update from JSON… opens.
      - **+** `changingChatOriginRequiresConfirmationToClearTheKey`:
        update a configuration with a key. Verify the prompt shows both
        origins and no key. Confirm and check the new address and empty
        key field. Verify the saved key is unchanged before Preferences
        OK and after Cancel in either dialog. Accept both dialogs and
        restart to verify the new address, removal of the old key and
        fresh matching key UUIDs. Simulate an interrupted save with the
        previous secrets file. The previous key must stay unavailable.
        Repeat with a blank previous address and an existing key.
        Verify both cases ask **Delete the API key?** as for manual edits.
        Repeat with no key and verify no deletion prompt appears.
      - **+** `decliningKeyDeletionKeepsTheAddressAndAppliesOtherSettings`:
        edit the chat address and key, then paste an update with a new
        chat origin, a discovery URL at that origin and a wildcard pattern.
        Decline key deletion. Check the pending address, key and both
        local key UUIDs remain intact and the new list and discovery
        URL appear. Accept both dialogs and restart. Verify the
        resulting settings and that the
        discovery server receives no key. Repeat with Preferences Cancel
        and verify no changes persist. Also decline an update's key
        deletion when both the chat origin and chat API format change.
        Verify the new format applies with the current address and key.
        Repeat with a key but no previous address. No keeps the blank
        address and key, applies the other eligible settings and makes
        no requests.
      - **+** `invalidModelsPreventCreationAndUpdate`: paste a scalar
        on creation and a comma inside the second entry on update.
        Verify the error identifies `models` or `models[1]`, keeps the
        JSON editable, creates nothing and changes no pending value.
        Include a changed origin and a key; expect no confirmation.
        Correct to separate literal and wildcard strings and retry.
      - **+** `emptyModelsArrayClearsThePendingList`: replace a pending
        list with `[]` and keep the discovery settings. Verify Models
        is blank and all eligible discovered IDs are offered after
        both OK actions and restart. Repeat without discovery and verify
        no models are offered. Check creation accepts `[]` as well.
      - **+** `pastedUpdateWithoutModelsKeepsPendingModelList`: create
        an entry from JSON, edit its model list and enter a key. Apply
        JSON for the same chat service without `models`. Check the
        edited list and key remain. Cancel another paste and check all
        pending fields. Edit both fields again, accept both dialogs and
        verify the user's latest values after restart.
      - **+** `pastedCapabilitySourceSelectsTheCorrespondingChoice`:
        paste each of the five values with its applicable settings and
        check the selected item. Change the selection manually and
        verify Cancel discards it. Keep the editor at a non-default
        scale and check that all choices are readable and selectable.
      - **+** `omittingCapabilitySourceSelectsTheSuppliedCatalog`:
        create a configuration with a supplementary URL and nonempty
        supplementary filter but no `capabilitySource`. Verify
        Supplementary metadata is selected.
        Update an entry set to None with the same JSON. Verify the
        same selection and supplied catalog after both OK actions,
        restart and Preferences Save and Load. Paste just a discovery
        URL inside `modelDiscovery` and verify OpenRouter replaces the
        previous choice and the old supplementary settings are gone.
      - **+** `omittingBothSourceAndCatalogSelectsOpenRouter`:
        edit an Ollama entry to select None. Paste an update with
        only a URL inside `modelDiscovery`. Verify OpenRouter is
        selected after both OK actions and restart. Reset the field and
        verify Ollama model details returns. On creation with the same
        JSON verify omission has the same effect as explicitly choosing
        `openrouter` without `supplementaryMetadata`. Verify the displayed
        OpenRouter URL, headers and conditions agree in both cases.
      - **+** `conflictingCatalogLeavesThePasteEditable`:
        paste a valid `supplementaryMetadata` object with an explicit
        `openrouter` on creation and `none` on update. Include
        a literal-only list and an update changing the chat origin
        with an existing key. Verify both fields are identified, the
        JSON remains editable and there is no creation, pending change,
        key prompt or request. Remove only the supplied catalog and
        verify the paste succeeds even if the entry previously used
        a supplementary catalog.
      - **+** `invalidCapabilitySourceLeavesPendingSettingsUnchanged`:
        try an unknown value on creation and a boolean on update with
        a new chat origin and an existing key. Verify the error names
        `modelDiscovery.capabilitySource`, with no creation, edits or
        key prompt. Also try `supplementaryMetadata` without its catalog.
      - **+** `disablingCapabilityChecksKeepsDiscoveryAndFiltersActive`:
        paste `"capabilitySource": "none"` with a discovery URL,
        a type filter and a pattern. Verify the editor shows checks
        disabled. Accept both dialogs, restart and round-trip Preferences
        Save and Load. Verify a matching private model without capability
        metadata is offered, the type and pattern still exclude other
        models and there is no OpenRouter request. Enable checks manually,
        cancel and verify checks remain disabled.
      - **+** `withoutDiscoveryOnlyLiteralIdsAreOffered`: create
        configurations without `modelDiscovery` using literal-only,
        mixed, wildcard-only and empty model lists. Accept both dialogs,
        refresh and restart. Verify only literal IDs are offered, none
        for the last two lists, with no discovery, capability checks
        or metadata requests, including for a predefined source.
        Reopen Models and verify the patterns remain. Apply an update
        adding discovery without `models` and verify the retained
        patterns filter the returned IDs.
      - **±** `geminiDiscoveryDefaultsCanBeEditedIndependently`: add
        Gemini, check the derived URL, generation method filter and
        OpenRouter settings. Select None manually and verify the
        discovery filter remains. Reset the source and verify OpenRouter
        returns. Paste a Gemini update with only a discovery URL.
        Verify the generation method filter is gone and the default
        capability check is visible after both OK actions and restart.
        Check the same behavior on creation from JSON.
      - **+** `supplementaryMetadataRequiresItsOwnUrl`: try creation
        and update with a valid discovery URL, a nonempty supplementary
        filter and a missing or blank supplementary URL. Omit
        `capabilitySource` and repeat with
        `supplementaryMetadata` selected explicitly. Check the error
        identifies the nested URL and leaves pending settings unchanged
        rather than selecting OpenRouter.
      - **+** `supplementaryCapabilitySourceRequiresItsOwnMatch`:
        paste a valid discovery filter and supplementary URL with no
        supplementary filter and no explicit source. Verify creation
        fails at `modelDiscovery.supplementaryMetadata.match`. On update,
        explicitly select `supplementaryMetadata`, supply an empty
        supplementary filter and change the chat origin with a key.
        Check the same error, unchanged pending values, no key prompt
        and no request. Supply valid supplementary conditions in the
        same dialog and verify the corrected paste is accepted.
      - **+** `pastedModelIdPrefixWorksWithEitherExternalCatalog`:
        paste Gemini discovery settings with `"modelIdPrefix": "google/"`
        beside `"capabilitySource": "openrouter"`. Verify the displayed
        prefix. Update to a supplied supplementary catalog with another
        prefix at the same level. Then switch back to OpenRouter with
        a new prefix and no supplementary object. Verify that prefix
        survives both OK actions, restart and Preferences Save and Load.
        Omit the prefix on the next paste and check it remains empty
        after restart until reset restores `google/`.
      - **+** `invalidModelIdPrefixPreventsCreationAndUpdate`: paste
        a non-string prefix at `modelDiscovery.modelIdPrefix` and,
        separately, a string at `modelDiscovery.supplementaryMetadata.modelIdPrefix`.
        Verify the offending field is identified, the JSON can be
        corrected and no pending settings change or key prompt appears.
      - **+** `pastedCatalogsKeepSeparateFilters`: paste two catalog
        URLs, distinct filters and a lookup prefix. Edit only the
        supplementary filter. Accept both dialogs and restart. Verify
        each URL retains its own filter and the prefix is preserved.
      - **+** `pastedDiscoveryUrlReplacesEditsAndShowsTheDefaultCapabilityCheck`:
        edit both catalogs' filters and headers and the lookup prefix.
        Paste an update with only `url` inside `modelDiscovery` and
        omit `models`. Check the URL and pending Models list remain
        but previous edits disappear. Check the default OpenRouter
        destination and conditions are visible. Verify Cancel restores
        the prior settings. Repeat with the same and changed URLs,
        accept both dialogs and restart. Verify the default check
        applies without reusing any previous edits.
      - **+** `pastedCatalogFiltersAndHeadersReplaceRatherThanMerge`:
        update both catalogs with fewer filter fields and headers,
        omitting the previous prefix. Check only the supplied conditions
        and headers apply and supplementary lookup uses unprefixed IDs.
      - **+** `discoveryCapabilityCheckReplacesTheSupplementaryCatalog`:
        update an entry with both catalogs by pasting a discovery URL,
        a nonempty discovery filter and `"capabilitySource": "discovery"`
        without `supplementaryMetadata`. Verify the previous
        supplementary settings disappear. Cancel and check both remain.
        Repeat, accept both dialogs and restart. Check the discovery
        filter still applies and no supplementary settings or requests
        return, even if the predefined configuration specifies them.
      - **+** `pastedMatchChecksNestedBooleanAndStringFields`: paste
        `"capabilitySource": "discovery"` with
        `"match": {"output": "text", "features.functions": true}`.
        Return matching metadata and entries with a different output,
        boolean false or the string `"true"` instead of boolean true.
        Save and restart. Without supplementary metadata, verify only
        a model satisfying both checks is offered. Edit the expected
        output in Configure providers and verify the offered IDs change.
      - **±** `discoveryOverridesApplyOnlyToTheEditedConfiguration`:
        repeat the two-configuration check using Update from JSON….
      - **+** `pastedLiteralIdsSkipDiscoveryButKeepItsSettings`:
        paste a discovery URL, metadata filter and two literal IDs.
        Accept both dialogs, refresh and restart. Verify both IDs are
        offered without discovery or metadata requests. Check the URL
        and filter remain editable. Clear Models and verify discovery
        uses the saved URL and filter. Paste the literal list and
        discovery settings again. Verify cached results do not replace
        the two IDs. Add a wildcard and verify discovery filters the
        mixed list using the retained settings.
      - **+** `omittingModelDiscoveryRemovesSettingsAndStopsDiscovery`:
        configure a discovery URL and metadata filter with an empty
        list. Discover one model. Paste JSON omitting both
        `modelDiscovery` and `models`. Check the editor clears the
        discovery settings. Cancel and verify the saved settings remain.
        Repeat and accept both dialogs. Verify the saved URL and filter
        are absent and no cached models or new discovery requests appear
        on refresh or restart. Configure a new discovery URL and verify
        discovery uses it without the old filter. Repeat after manually
        clearing Discovery URL with headers and supplementary settings
        still present. Verify the paste removes these too and that
        entering a URL does not restore them.
      - **+** `pastedModelPatternsFilterIdsFromTheDiscoveryUrl`: paste
        a discovery URL, a metadata filter and `"models": ["chat-*"]`.
        Verify Models shows `chat-*` and no separate pattern field
        appears. Change Models to `chat-?`, accept both dialogs and
        restart. Return tool-capable text models `chat-a`, `chat-ab`
        and `other` matching the metadata filter, and `chat-b` failing
        it. Verify only `chat-a` is offered for this configuration.
      - **+** `mixedModelListOffersLiteralAndWildcardMatches`: paste
        discovery settings requiring text output and
        `["chat-*", "special", "chat-small"]` as `models`. Accept both
        dialogs. Return eligible models
        `chat-large`, `special`, `chat-small` and `other`, plus `chat-image`
        without text support. Verify the selector offers exactly the first
        three, once each, including after restart.
    - **±** `ProviderConfigurationRequestTest`
      - **+** `providerLookupUsesTheUpdatedChatFormat`: give an
        OpenRouter configuration a distinct name and change its format
        to Gemini. Resolve `openrouter` from a script. Verify the same
        UUID and a Gemini request to the updated service, not an
        OpenAI-compatible request.
      - **±** `supplementaryLookupKeepsTheChatKeyAtTheChatService`:
        repeat with pasted supplementary settings, first selecting
        `supplementaryMetadata` explicitly and then omitting the source.
        Verify identical requests and offered IDs, and no additional
        OpenRouter lookup. Include Ollama discovery with a supplied
        catalog and check there is no request to `/api/show`.

- **Implementation notes:**
  - **Tradeoffs:**
    - Jackson trees do not retain field locations. For unknown fields,
      the parser reads the text again to locate the field instead of
      retaining a second structure for every valid paste.
    - The tests compare schema declarations and constraints with parser
      cases using Jackson. This avoids a new validator dependency but
      does not verify the schema with an independent Draft 2020-12
      validator.
