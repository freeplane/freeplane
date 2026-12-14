# Freeplane AI Plugin

Overview
- Provides tool method stubs and configuration helpers for large language model integration using LangChain4j.
- Focuses on structured tool calls and a chat workflow that can be wired to Freeplane actions later.

Configure providers
- Open Preferences → Plugins → AI. On the AI providers row, click Configure.
- Under **Select provider ▾**, choose OpenRouter and enter the API key. Change
  the service address only if needed.
- For Ollama, start Ollama, pull the model, then choose Ollama under
  **Select provider ▾**. Enter the service address. An optional API key is sent
  as `Authorization: Bearer <token>` only when non-empty.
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

MCP server authentication
- Enable MCP server with `ai_mcp_server_enabled=true`.
- Configure token in `ai_mcp_token`.
- MCP clients can authenticate with either:
  - `Authorization: Bearer <token>` (recommended)
  - `X-Freeplane-MCP-Token: <token>` (legacy compatibility)
- If both headers are sent, token values must match.
