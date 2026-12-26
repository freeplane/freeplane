# Freeplane AI Plugin

Overview
- Provides tool method stubs and configuration helpers for large language model integration using LangChain4j.
- Focuses on structured tool calls and a chat workflow that can be wired to Freeplane actions later.

Configure providers
- Open Preferences → Plugins → AI. On the AI providers row, click Configure.
- **Select provider ▾ → OpenAI-compatible** contains OpenAI, OpenRouter,
  Requesty and Custom. Gemini and Ollama are top-level choices. For
  OpenRouter, choose OpenAI-compatible → OpenRouter and enter the API key.
  Change the service address only if needed.
- The predefined configuration supplies the field reset defaults. The
  **Chat API format** in the header determines how requests are sent.
  OpenAI, OpenRouter, Requesty and Custom share the OpenAI-compatible
  format, not their addresses, keys or discovery settings.
- For Ollama, start Ollama, pull the model, then choose Ollama under
  **Select provider ▾**. Enter the service address. If the service accepts
  requests without a key, uncheck **API key required**.
- **API key required** starts checked for every new configuration, including
  Custom, Ollama and Add another. A configuration missing a required key
  can be saved but offers no models and sends no requests. Unchecking the
  box does not delete a key. A supplied key is still used. Reset checks
  the box. Upgrading keeps the previous requirement: existing Custom and
  Ollama configurations do not start requiring a key.
- To edit a configuration, click its name on the left or choose it under
  **Select provider ▾**. To use another account of the same provider,
  choose Add another under that provider.
  Each configuration has its own address, key, and models. The display
  name is optional. Renaming does not change model selections.
- Clearing the service address disables the configuration. Reset restores
  the predefined address, which is empty for Custom and Ollama.
- If a key is present, setting the first address, changing the service
  origin or clearing the address prompts **Delete the API key?** This also
  applies to reset. Yes accepts the change and clears the key. No keeps
  the previous address and key. Changing only the path keeps the key.
  Model discovery sends the key only to the same origin (scheme, host
  and effective port) as the chat service.
- Upgrading preserves existing keys. If saving a key change is interrupted
  and the settings and secrets files no longer match, Freeplane treats
  that key as absent. Check the service address before re-entering the key.
- Click OK in Configure providers to return to Preferences, then OK in
  Preferences to apply the changes.
- Show provider name in model selector is checked by default, immediately
  below AI providers. Clear it to hide the provider name in chat, assistant
  profile and prompt model selectors. The selected account does not change.
  If two accounts offer the same model ID, both entries remain in the list
  and can look identical.

Paste a provider configuration
- In **Configure providers**, choose **Select provider ▾ → Paste JSON…**
  to add a new configuration. To update one, select it and click
  **Update from JSON…**. The update keeps its name and saved model
  references. It replaces discovery settings, even if the new JSON
  omits discovery. Omission disables discovery.
- Paste one object without credentials or UUIDs. Click OK. Correct any
  reported error in the same dialog, or cancel to discard the paste.
  Check the service address, discovery destinations, format and models.
  If asked **Delete the API key?**, No keeps the old address and key
  but applies the other eligible settings.
- Enter a key if required. Click OK in Configure providers and then in
  Preferences. Cancelling either dialog discards the changes made in it.
- For publishers: [Provider configuration guide](provider-configuration.md)
  and [JSON Schema](provider-configuration.schema.json).

Models and discovery

Separate model IDs or patterns in **Models** with commas or newlines.
Matching is case-sensitive and applies to the complete ID. `*` matches zero
or more characters and `?` matches one.

- Literal IDs only: offer those IDs without discovery or capability checks.
- Empty: discover all eligible models.
- Any wildcard: discover eligible models matching any literal ID or pattern.
  This changes existing mixed lists: `chat-*, special` now matches both
  kinds of entry. Freeplane no longer ignores the pattern or offers
  `special` if it fails discovery.
- Blank **Discovery URL**: offer only literal IDs. Patterns remain saved
  but inactive. Empty and wildcard-only lists offer nothing. Without
  discovery there are no capability checks.

By default, **Discovery URL** follows the service address, appending
`/models` or, for Ollama, `/api/tags`. An entered URL stays fixed.
Unlike clearing the service address, clearing Discovery URL disables only
discovery. Enter a URL or reset the field to restore discovery with the
retained filters, headers, capability source and prefix. Reset restores
the URL derived from the current service address.

Capability source

Choose one source under **Model discovery**. Only changing or resetting
**Capability source** changes the choice during manual editing. A failed check never causes
Freeplane to try another source.

- **OpenRouter** (OpenAI, Gemini and Custom): when discovery returns
  candidates, Freeplane requests the supplementary catalog at
  `https://openrouter.ai/api/v1/models` by default. Only IDs passing
  both catalogs' filters are offered. Editing the supplementary URL,
  filter or headers changes that lookup without switching the source.
  Upgraded Custom configurations retain their URL and Models but now
  use this check even if their own catalog reports capabilities.
- **Discovery response** (OpenRouter and Requesty): use the discovery
  filter alone. At least one condition is required.
- **Ollama model details** (Ollama): request `/api/show` for each candidate
  and require both `completion` and `tools`. A failed request or missing
  capabilities exclude that model. Freeplane no longer contacts OpenRouter
  on failure because only the selected source is used.
- **Supplementary metadata**: enter a supplementary URL and at least one
  supplementary filter condition. The second catalog can exclude models
  but cannot add them.
- **None**: skip capability checks, not discovery or its filter. For
  example, on OpenRouter, select None and delete the `supported_parameters`
  condition to include text models without tool support. Until deleted,
  that condition still excludes them.

To replace Ollama model details or Gemini's OpenRouter check, select the
new source explicitly. For example, choose Discovery response and specify
conditions that the service reports for text output and tool calling.
Gemini's initial discovery filter requires `generateContent` in
`supportedGenerationMethods`. It remains active until edited or removed.

For OpenRouter or Supplementary metadata, **Model ID prefix** changes
only the lookup ID. With `openai/`, a discovered `gpt-example` must match
`openai/gpt-example`. Models, selection, scripts and chat use `gpt-example`.
OpenAI starts with `openai/`; Gemini uses `google/` after removing the
leading `models/` from the returned name. Clear the prefix to compare IDs
unchanged.

Filters and headers

Use **Add** in the appropriate table, edit a cell, or select a row and
click **Delete**. Deleting the last row clears that filter or header list.
The reset button beside a table restores its defaults, not the other
table's defaults. Resetting the prefix restores its predefined value.

Each filter (`match`) requires all its conditions on the same entry.
Paths, strings and array elements are case-sensitive, including the
OpenRouter and Requesty defaults. Choose the comparison explicitly:
boolean `true` is not the string `"true"`. Contains requires an exact
array element, not part of a string.

| Match field | Comparison | Value |
|---|---|---|
| architecture.output_modalities | Contains string | text |
| supported_parameters | Contains string | tools |

These OpenRouter conditions require text output and tool calling. The
Requesty defaults use `api` Equals string `chat` and `supports_tool_calling`
Equals boolean `true`. For nested fields, separate names with dots, for
example `features.functions` Equals boolean `true`.

**Discovery headers** and **Supplementary headers** are independent,
public, saved and exported. Never enter keys or other credentials here.
Use literal values and valid HTTP field names. Duplicate names (ignoring
case), line breaks and authentication, cookie, transport and routing
headers such as `Authorization`, `Cookie`, `Content-Length` and `Host`
are rejected. For OpenRouter, the defaults are `HTTP-Referer` =
`https://github.com/freeplane/freeplane` and `X-Title` = `Freeplane`.
Set these in Discovery headers for an OpenRouter list and separately in
Supplementary headers for an OpenRouter lookup. Neither table supplies
headers to chat or Ollama model details. Only Freeplane supplies the chat
key, and only to requests at the chat service origin.

MCP server authentication
- Enable MCP server with `ai_mcp_server_enabled=true`.
- Configure token in `ai_mcp_token`.
- MCP clients can authenticate with either:
  - `Authorization: Bearer <token>` (recommended)
  - `X-Freeplane-MCP-Token: <token>` (legacy compatibility)
- If both headers are sent, token values must match.
