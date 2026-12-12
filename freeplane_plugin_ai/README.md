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
