# Task: Add named providers in AI models preferences

- **Ticket:** [#3084](https://github.com/freeplane/freeplane/issues/3084)
- **Scope:** Let users add a provider with settings supplied by Freeplane
  or add their own named OpenAI-compatible provider. Let users show or
  hide provider names in model selectors. In Preferences → Plugins → AI,
  the **Configure** button on the **AI providers** row opens the
  Configure providers dialog.
  Under Select provider in that dialog, accept one pasted JSON object for a
  configuration that uses a chat API format Freeplane already supports.
  The publisher need not be listed in Freeplane. Store a display name for
  each configuration in the new properties.
- **Motivation:** AI models repeats the service address, key, and models
  fields even for providers the user has never used. Issue #3084 shows
  why a provider name is useful in the model selector without requiring
  another settings block to be visible to everyone.
- **Constraints:** Each provider configuration has a stable UUID. Use the
  UUID, not the editable display name, to reference the configuration,
  including when selecting one of its models. The display name may be empty.
  Do not integrate AI/ML API into Freeplane, list it under Select provider,
  or promote it in bundled examples or user documentation.
- **Design:**

  **Configure providers — UI mockups**

  Views 01–04 show manual configuration. Views 05–08 show the JSON-paste
  subtask: Select provider → Paste JSON…, a validation error, the corrected
  JSON, and the editable configuration. The example uses a fictional
  service. Its JSON illustrates the UI, not a finalized file format.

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

## Subtask: Add a provider configuration by pasting its settings

- **Status:** backlog
- **Scope:** A provider publishes one JSON object outside Freeplane. In
  Configure providers, the user pastes it under Select provider. The JSON
  specifies the chat API format used at the supplied service address.
  The `name` field is the editable display name; it does not select the
  chat API format. Let users edit the model list and discovery settings
  on the right for both manually added and pasted configurations. Start
  with the provider defaults or pasted values. Allow the user to add a
  discovery URL, model-ID patterns, or a supported metadata filter even
  when the configuration did not originally specify them.

  - `models` alone: offer exactly the listed IDs without discovery or
    capability checks.
  - `modelDiscovery` alone: offer the models returned by discovery that
    pass its filters and the existing capability checks.
  - Both: run discovery as above, then offer only IDs in `models` that
    survived discovery. A listed ID that was not returned or did not
    pass the checks is not offered, even if no IDs remain.
  - Neither: use standard discovery for the selected chat API format.

  `modelDiscovery` accepts a discovery URL, optional `match`, and optional
  `*` or `?` model-ID patterns. For an OpenAI-format `data` array, apply
  `match` to each entry before reading its `id`. Every specified field
  must exist at the top level of the entry and equal the supplied string
  exactly. Keep only matching entries, then apply the existing capability
  checks and model-ID patterns. Without `match`, skip only the field
  comparisons. Changing the discovery URL must not silently send an
  existing API key to another service.
  Pasting adds and selects a new entry in the list and shows its settings
  on the right. The user enters their own API key if needed. Use the same
  Configure providers and Preferences OK and Cancel rules as for manual
  additions. Pasting does not change existing configurations or unrelated
  preferences.
- **Motivation:** A provider can give its users working settings without
  requiring Freeplane to distribute or advertise the provider.
- **Constraints:** Use JSON, not Java properties, for pasting. Services
  that use the same chat API format use the same value. Differences in
  model discovery do not create separate chat API formats. The JSON has neither
  a UUID nor an API key; each paste creates a configuration with a new
  UUID. Do not ship the publisher's configuration or merge provider-specific
  code from issue #3084.
- **Analysis:**
  - Make discovery settings editable in Configure providers because the
    source of a configuration does not determine how the user can edit it.
  - When discovery and a model list are both configured, use the list to
    narrow the discovery results, not to add models or bypass checks.
  - Match metadata before extracting model IDs because entries for
    different APIs can share the same ID. A match such as
    `{"type":"openai/chat-completions"}` identifies a chat entry;
    it does not establish tool-calling support.
