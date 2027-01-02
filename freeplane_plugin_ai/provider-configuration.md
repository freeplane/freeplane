# Publish a Freeplane AI provider configuration

Publish one JSON object as text. Use the [JSON Schema](provider-configuration.schema.json)
from the Freeplane release being targeted. Configure the editor or publishing
tool to use the schema **externally**: a `$schema` field in the pasted object
is not accepted. The [plugin README](README.md) explains where to paste it.

Freeplane does not need a bundled entry for the service. It must support one
of the chat API formats below. The examples use fictional HTTPS addresses;
replace them with the service's actual addresses and model IDs.

## What a paste changes

**Paste JSON…** always creates a configuration with a fresh UUID and no key.
**Update from JSON…** updates only the selected UUID, even if a different
configuration has the published name or address. Paste the entire object
for either operation, not a patch.

| Field | Type | Creation | Update |
|---|---|---|---|
| `name` | string | Initial editable name; absent or blank displays the predefined label | Ignored, even if supplied |
| `chatApiFormat` | string | Required; see below | Required; replaces format |
| `serviceAddress` | URL string | Required chat base URL | Required; subject to key confirmation |
| `apiKeyRequired` | boolean | Omitted means true | Omitted keeps the current requirement |
| `models` | array of strings | Omitted means empty | Supplied replaces Models; omitted preserves pending edits |
| `modelDiscovery` | object | Omitted disables discovery | Supplied replaces **all** discovery settings; omitted removes them and disables discovery |

Changing the format does not move an existing entry in Select provider,
change its predefined configuration for resets and script lookup, or
replace saved model references. A selected model no longer offered stays
selected but unavailable. The user can edit the result before accepting
Configure providers and Preferences. The paste itself sends no requests.

## Chat and model list formats

Use the exact lower-case value. Paths in the chat column are relative to
`serviceAddress`. Use a base address, not the complete chat endpoint.
Supply the complete discovery URL separately. All list requests are GETs.

| Format | Created under | Chat POST and reply | Discovery response |
|---|---|---|---|
| `openai` | Custom | `/chat/completions`, request `model` and `messages`, reply `choices[].message` | `data[].id` |
| `gemini` | Gemini | `/models/{id}:generateContent`, request `contents`, reply `candidates[].content` | `models[].name`, removing leading `models/` |
| `ollama` | Ollama | `/api/chat`, request `model` and `messages`, reply `message` | `models[].name` |

These are the native protocol conventions, not a complete chat API
specification. The service must support the requests Freeplane sends,
including tool calls. For Gemini use a base such as
`https://api.example.org/v1beta` without a trailing slash. Discovery
requests include `pageSize` and follow `nextPageToken` with `pageToken`.
OpenAI, OpenRouter and Requesty all use `openai`, not separate formats.

### Fixed list without discovery

```json
{
  "name": "Local service",
  "chatApiFormat": "ollama",
  "serviceAddress": "http://localhost:11434",
  "apiKeyRequired": false,
  "models": ["chat-local"]
}
```

With a literal-only list, Freeplane offers the listed IDs without discovery
or capability checks, even if discovery settings are supplied. Without
discovery only literal IDs are offered. Patterns remain stored but inactive.

## Discovery

`modelDiscovery.url` is required whenever the object is present. The URL
does not follow a changed chat address. An empty object is invalid.
Manual clearing of Discovery URL retains other settings; **omitting the
object in JSON does not**. No filter, header, prefix or catalog from a
previous paste or pending edit is merged into a replacement.

With discovery enabled, `"models": []` clears the list and allows every
eligible ID. With any wildcard, match any literal or pattern against the
whole discovered ID, case-sensitively. `*` matches zero or more characters;
`?` matches one. Use one nonblank ID or pattern per element, without
commas or line breaks. A literal in a mixed list must also pass discovery.

### Use the discovery response

```json
{
  "name": "Chat catalog",
  "chatApiFormat": "openai",
  "serviceAddress": "https://api.example.org/v1",
  "models": ["chat-*", "special"],
  "modelDiscovery": {
    "url": "https://api.example.org/v1/models",
    "headers": {"X-Catalog-Version": "2"},
    "match": {"output": "text", "features.tools": true},
    "capabilitySource": "discovery"
  }
}
```

Each `match` is an object. All conditions must hold on **one original
entry** before collecting IDs. Use dot-separated, nonblank field names.
For equality use a string or boolean. For array membership use an object
with only `contains` and a string or boolean operand. Comparisons are
case-sensitive: `true` is not `"true"`, and `"tools-extra"` is not
`"tools"`. Missing fields fail the condition. The example expects a
nested `features` object with a boolean `tools` field. A publisher using
`discovery` must specify conditions that establish text output and tool
calling. Freeplane does not infer them from field names.

### Choose one capability source

| `modelDiscovery.capabilitySource` | Check during discovery | Manual predefined default for |
|---|---|---|
| `openrouter` | Intersect with OpenRouter's text and tools catalog | OpenAI, Custom, Gemini |
| `discovery` | Require nonempty `modelDiscovery.match` | OpenRouter, Requesty |
| `ollama` | POST `{"model":"…"}` to `/api/show` at the chat service; require `completion` and `tools` in `capabilities` | Ollama |
| `supplementaryMetadata` | Intersect with a supplied catalog using its own nonempty filter | — |
| `none` | No additional check; still apply the discovery filter and Models | — |

The defaults in the last column do **not** select the source for JSON.
If the field is omitted, a supplied `supplementaryMetadata` object
selects that catalog. Otherwise the source is `openrouter`, even if the
discovery object has only a URL. This can cause a request to
`https://openrouter.ai/api/v1/models`. The predefined OpenRouter filter
requires `text` in `architecture.output_modalities` and `tools` in
`supported_parameters`. See Filters and headers in the [plugin README](README.md)
for the public header values. No failed check causes a retry with a
different source.

### OpenRouter lookup with an ID prefix

```json
{
  "chatApiFormat": "gemini",
  "serviceAddress": "https://api.example.org/v1beta",
  "modelDiscovery": {
    "url": "https://api.example.org/v1beta/models",
    "match": {"supportedGenerationMethods": {"contains": "generateContent"}},
    "capabilitySource": "openrouter",
    "modelIdPrefix": "google/"
  }
}
```

A discovered `models/chat-small` becomes `chat-small`. Freeplane looks
up `google/chat-small` but uses `chat-small` for Models, selection,
scripts and chat. An omitted `modelIdPrefix` means no prefix, even for
Gemini. A lookup never adds IDs to the discovery result.

### Supply another catalog

```json
{
  "chatApiFormat": "openai",
  "serviceAddress": "https://api.example.org/v1",
  "modelDiscovery": {
    "url": "https://api.example.org/catalog",
    "match": {"type": "chat"},
    "headers": {"X-Version": "2"},
    "modelIdPrefix": "example/",
    "supplementaryMetadata": {
      "url": "https://catalog.example.org/models",
      "headers": {"X-Edition": "public"},
      "match": {"outputs": {"contains": "text"}, "tools": true}
    }
  }
}
```

The supplementary response must contain `data` entries with `id`.
For a discovered `chat-small` of type `chat`, the catalog must have
an entry with ID `example/chat-small` matching both conditions.
The supplementary URL and nonempty supplementary filter are required.
The prefix belongs directly in `modelDiscovery`. Adding
`"capabilitySource": "supplementaryMetadata"` beside it has the same
effect as omission. Every other explicit choice conflicts with the
supplied catalog because only one source is allowed.

### Discover without checking capabilities

```json
{
  "chatApiFormat": "openai",
  "serviceAddress": "https://api.example.org/v1",
  "modelDiscovery": {
    "url": "https://api.example.org/catalog",
    "match": {"type": "chat"},
    "capabilitySource": "none"
  }
}
```

This still excludes entries whose type is not `chat`. It makes no
supplementary request and does not request Ollama model details.

## Credentials, addresses and validation

- Never include an API key, UUID or other secret. A required key must be
  entered by the user before models or requests are available. An optional
  key, if present, is still used. OpenAI-compatible and Ollama requests
  use bearer authentication. Gemini uses its native API key; discovery
  uses `x-goog-api-key`.
- Freeplane sends a key to discovery or supplementary metadata only at
  the chat origin: same scheme, host and effective port. With an existing
  key, setting the first address or changing origin asks **Delete the API
  key?** Yes accepts the address and clears the key. No keeps the address
  and key but still applies other eligible fields. A path or format change
  alone does not clear the key.
- Each optional `headers` object supplies public literal strings only to
  its own list request, never to chat or Ollama model details. These values
  are stored and exported. Do not use authentication, cookie, routing or
  transport headers. Requests carrying a key or additional headers do not
  automatically follow redirects.
- Use absolute HTTPS URLs with a host. HTTP is allowed only for
  `localhost` (case-insensitive), IPv4 loopback `127.0.0.0/8` or IPv6
  loopback `::1`. Freeplane checks the parsed host, not DNS resolution.
- The schema checks the document structure. Freeplane also checks the
  original text for duplicate fields, header names for case-insensitive
  duplicates and reserved names, and URLs for valid hosts. Schema
  validation alone cannot detect duplicate fields lost during parsing.
  Unknown fields, nulls and type conversions are not accepted. Freeplane
  validates the entire object even when Models bypasses discovery.
  Errors leave the text editable without applying any fields or asking
  to delete the key.
