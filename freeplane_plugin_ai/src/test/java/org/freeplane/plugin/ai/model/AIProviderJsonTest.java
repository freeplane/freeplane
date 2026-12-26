package org.freeplane.plugin.ai.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.prefix;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.Test;

public class AIProviderJsonTest {
    private static final String SERVICE = "https://api.example.org";
    private static final String CATALOG = "\"url\":\"https://api.example.org/list\"";
    private static final String SUPPLEMENT = "\"supplementaryMetadata\":{\"url\":\"https://openrouter.ai/api/v1/models\","
        + "\"match\":{\"tools\":true}}";
    private final UUID id = UUID.randomUUID();

    private String document(String fields) {
        return "{\"chatApiFormat\":\"openai\",\"serviceAddress\":\"" + SERVICE + "\""
            + (fields.isEmpty() ? "" : "," + fields) + "}";
    }

    private String discovery(String fields) {
        return document("\"modelDiscovery\":{" + CATALOG + "," + fields + "}");
    }

    private AIProviderSettings create(String text) throws Exception {
        return AIProviderConfiguration.settings(AIProviderJson.parse(text).create(id), id);
    }

    private void invalid(String text, String path) {
        assertThatThrownBy(() -> AIProviderJson.parse(text)).hasMessageContaining(path)
            .hasMessageNotContaining("private-value");
    }

    @Test
    public void requiresOneCompleteObject() {
        for (String input : List.of("", "[]", "false", "null", "{", document("") + " {}", document("") + " trailing"))
            assertThatThrownBy(() -> AIProviderJson.parse(input)).isInstanceOfSatisfying(JsonParseException.class, ex -> {
                assertThat(ex.getLocation().getLineNr()).isPositive();
                assertThat(ex.getLocation().getColumnNr()).isPositive();
            });
    }

    @Test
    public void unknownAndDuplicateFieldsIdentifyTheOffendingLocation() {
        for (String name : List.of("bad", "apiKey", "uuid", "key_uuid", "secret_key_uuid", "serviceAddress"))
            located(document("\n\"" + name + "\":\"" + SERVICE + "\""), name);
        for (String parent : List.of("", "supplementaryMetadata.")) {
            for (String field : List.of("url", "unknown", "headers.X", "match.tools", "match.tools.contains", "match.tools.extra")) {
                String fields = switch (field) {
                    case "url", "unknown" -> CATALOG + ",\n\"" + field + "\":\"elsewhere\"";
                    case "headers.X" -> "\"headers\":{\"X\":\"1\",\n\"X\":\"private-value\"}";
                    case "match.tools" -> "\"match\":{\"tools\":true,\n\"tools\":false}";
                    default -> "\"match\":{\"tools\":{\"contains\":true,\n\"" + field.substring(12) + "\":true}}";
                };
                if (!parent.isEmpty())
                    fields = CATALOG + ",\"supplementaryMetadata\":{" + fields + "}";
                located(document("\"modelDiscovery\":{" + fields + "}"), "modelDiscovery." + parent + field);
            }
        }
    }

    private void located(String json, String field) {
        assertThatThrownBy(() -> AIProviderJson.parse(json)).as(field).isInstanceOfSatisfying(JsonParseException.class, ex -> {
            assertThat(ex.getOriginalMessage()).isEqualTo(field);
            assertThat(ex.getLocation().getLineNr()).isEqualTo(2);
            assertThat(ex.getLocation().getColumnNr()).isPositive();
            assertThat(ex.getMessage()).doesNotContain("private-value");
        });
    }

    @Test
    public void optionalNameMustBeAString() throws Exception {
        for (String name : List.of("null", "true", "1", "[]", "{}"))
            invalid(document("\"name\":" + name), "name");
        for (String fields : List.of("", "\"name\":\"  \""))
            assertThat(create(document(fields)).getDisplayName()).isEqualTo("Custom");
    }

    @Test
    public void onlySupportedFieldTypesAndFormatsAreAccepted() {
        for (String format : List.of("OpenAI", "custom", "requesty", "openrouter", "bad"))
            invalid(document("").replace("openai", format), "chatApiFormat");
        for (String value : List.of("null", "true", "3", "[]", "{}")) {
            invalid(document("").replace("\"openai\"", value), "chatApiFormat");
            invalid(document("").replace("\"" + SERVICE + "\"", value), "serviceAddress");
            invalid(discovery("\"modelIdPrefix\":" + value), "modelDiscovery.modelIdPrefix");
        }
        for (String value : List.of("null", "\"true\"", "0", "[]")) {
            invalid(document("\"apiKeyRequired\":" + value), "apiKeyRequired");
            invalid(document("\"models\":[\"id\"],\"modelDiscovery\":" + value), "modelDiscovery");
            invalid(discovery("\"supplementaryMetadata\":" + value), "modelDiscovery.supplementaryMetadata");
            invalid(discovery("\"headers\":" + value), "modelDiscovery.headers");
        }
    }

    @Test
    public void proposalPreservesTheInputAndExcludesOtherConfigurations() throws Exception {
        String prefix = prefix(id);
        Map<String, String> original = Map.of(prefix + "provider", "gemini", prefix + "models", "edited",
            prefix + "api_key_required", "false", prefix + "key", "local", prefix + "discovery_headers", "{}",
            prefix(UUID.randomUUID()) + "key", "another");
        var pending = new HashMap<>(original);
        AIProviderJson json = AIProviderJson.parse(document(""));
        var proposal = json.update(id, pending);
        assertThat(pending).isEqualTo(original);
        assertThat(proposal).containsEntry(prefix + "models", "edited").containsEntry(prefix + "provider", "gemini")
            .containsEntry(prefix + "api_key_required", "false").containsEntry(prefix + "key", "local")
            .doesNotContainKey(prefix + "discovery_headers").doesNotContainValue("another");
        assertThat(proposal.keySet()).allMatch(key -> key.startsWith(prefix));
        assertThat(json.create(id)).containsOnlyKeys(prefix + "provider", prefix + "service_address",
            prefix + "chat_api_format", prefix + "api_key_required", prefix + "discovery_disabled");
    }

    @Test
    public void addressesAllowHttpOnlyForLocalhostAndLoopback() throws Exception {
        String all = discovery(SUPPLEMENT);
        for (String address : List.of(SERVICE + "/list", SERVICE, "https://openrouter.ai/api/v1/models")) {
            String path = address.equals(SERVICE) ? "serviceAddress" : address.endsWith("/list")
                ? "modelDiscovery.url" : "modelDiscovery.supplementaryMetadata.url";
            for (String host : List.of("localhost", "LOCALHOST", "127.0.0.1", "127.0.0.2", "[::1]", "[0:0:0:0:0:0:0:1]"))
                create(all.replace("\"" + address + "\"", "\"http://" + host + ":8080/test\""));
            for (String bad : List.of("", " ", "http://api.example.org", "http://localhost.example.org", "http://[::2]",
                    "http://127.0.0.1.example.org", "http://192.168.1.1", "http://localhost@api.example.org",
                    "/list", "https:///v1", "ftp://localhost", "https://bad host"))
                invalid(all.replace("\"" + address + "\"", "\"" + bad + "\""), path);
        }
        invalid("{}", "chatApiFormat");
        invalid("{\"chatApiFormat\":\"openai\"}", "serviceAddress");
        invalid(document("\"modelDiscovery\":{}"), "modelDiscovery.url");
        invalid(discovery("\"supplementaryMetadata\":{}"), "modelDiscovery.supplementaryMetadata.url");
    }

    @Test
    public void suppliedCatalogConflictsWithEveryOtherCapabilitySource() throws Exception {
        String fields = SUPPLEMENT + ",\"match\":{\"tools\":true}";
        for (String source : List.of("openrouter", "discovery", "none", "ollama")) {
            String json = discovery(fields + ",\"capabilitySource\":\"" + source + "\"");
            invalid(json, "modelDiscovery.capabilitySource, modelDiscovery.supplementaryMetadata");
        }
        var inferred = create(discovery(fields)).getDiscovery();
        assertThat(inferred.capabilitySource()).isEqualTo(AICapabilitySource.SUPPLEMENTARY_METADATA);
        assertThat(create(discovery(fields + ",\"capabilitySource\":\"supplementaryMetadata\"")).getDiscovery())
            .isEqualTo(inferred);
    }

    private String both(String field, String value) {
        String fields = CATALOG + ",\"" + field + "\":" + value;
        if (field.equals("headers"))
            fields += ",\"match\":{\"tools\":true}";
        return document("\"modelDiscovery\":{" + fields + ",\"supplementaryMetadata\":{" + fields + "}}");
    }

    private void invalidInEitherCatalog(String field, String value, String suffix) {
        String part = "\"" + field + "\":" + value;
        invalid(discovery(part), "modelDiscovery." + field + suffix);
        invalid(discovery("\"supplementaryMetadata\":{" + CATALOG + "," + part + "}"),
            "modelDiscovery.supplementaryMetadata." + field + suffix);
    }

    @Test
    public void conditionsRequireSupportedComparisons() throws Exception {
        for (String value : List.of("true", "[]", "null"))
            invalidInEitherCatalog("match", value, "");
        for (String value : List.of("null", "2", "[]", "{}", "{\"contains\":2}", "{\"contains\":true,\"extra\":false}"))
            invalidInEitherCatalog("match", "{\"x\":" + value + "}", ".x");
        invalidInEitherCatalog("match", "{\"a..b\":true}", ".a..b");
        String filter = """
            {"a":"true","b":true,"c":{"contains":"tools"},"d":{"contains":false}}""";
        var settings = create(both("match", filter)).getDiscovery();
        assertThat(settings.discovery().match()).isEqualTo(new ObjectMapper().readTree(filter))
            .isEqualTo(settings.supplementaryMetadata().match());
    }

    @Test
    public void rejectsInvalidHeadersInEitherCatalog() throws Exception {
        for (String name : List.of("aUthorization", "PROXY-Authorization", "X-Goog-Api-Key", "Cookie", "Host",
                "Content-Length", "Transfer-Encoding", "Connection", "Invalid name"))
            invalidInEitherCatalog("headers", "{\"" + name + "\":\"private-value\"}", "." + name);
        for (String value : List.of("1", "\"bad\\rvalue\"", "\"bad\\nvalue\"", "\"ok\",\"x\":\"private-value\""))
            invalidInEitherCatalog("headers", "{\"X\":" + value + "}", value.contains("\"x\"") ? ".x" : ".X");
        var settings = create(both("headers", "{\"X\":\"v\"}")).getDiscovery();
        assertThat(settings.discovery().headers()).isEqualTo(settings.supplementaryMetadata().headers())
            .containsEntry("X", "v");
    }

    @Test
    public void modelsRequireOneIdOrPatternPerString() throws Exception {
        for (String value : List.of("null", "\"id\"", "{}", "true", "1"))
            invalid(document("\"models\":" + value), "models");
        for (String item : List.of("\"\"", "\"  \"", "1", "true", "null", "{}", "[]", "\"a,b\"", "\"a\\n\"", "\"\\rb\""))
            invalid(document("\"models\":[\"id\"," + item + "]"), "models[1]");
        assertThat(create(document("\"models\":[]")).getModelListConfiguration().getLiteralModelNames()).isEmpty();
        var list = create(document("\"models\":[\"id\",\"chat-*\"]")).getModelListConfiguration();
        assertThat(list.accepts("chat-alpha")).isTrue();
        assertThat(list.accepts("id")).isTrue();
    }

    @Test
    public void publisherExamplesAreAcceptedForCreationAndUpdate() throws Exception {
        String guide = Files.readString(Path.of("provider-configuration.md"));
        String readme = Files.readString(Path.of("README.md"));
        assertThat(readme).contains("(provider-configuration.md)", "(provider-configuration.schema.json)");
        assertThat(guide).contains("(README.md)", "(provider-configuration.schema.json)");
        var examples = Pattern.compile("```json\\R(.*?)```", Pattern.DOTALL).matcher(guide);
        var sources = new ArrayList<String>();
        while (examples.find()) {
            var json = AIProviderJson.parse(examples.group(1));
            AIProviderSettings created = AIProviderConfiguration.settings(json.create(id), id);
            var prior = Map.of(prefix(id) + "provider", "openrouter", prefix(id) + "name", "Work",
                prefix(id) + "discovery_headers", "{\"Old\":\"value\"}");
            AIProviderSettings updated = AIProviderConfiguration.settings(json.update(id, prior), id);
            assertThat(updated.getDisplayName()).isEqualTo("Work");
            assertThat(updated.getChatApiFormat()).isEqualTo(created.getChatApiFormat());
            if (created.getModelsAddress().isEmpty()) {
                assertThat(created.isConfigured()).isTrue();
                assertThat(created.getModelListConfiguration().getLiteralModelNames()).containsExactly("chat-local");
                assertThat(updated.getModelsAddress()).isEmpty();
            }
            else {
                created.getDiscovery().validate();
                assertThat(updated.getDiscovery()).isEqualTo(created.getDiscovery());
                sources.add(created.getDiscovery().capabilitySource().value());
            }
        }
        assertThat(sources).contains("discovery", "openrouter", "supplementaryMetadata", "none");
    }

    @Test
    public void schemaMatchesTheProviderParser() throws Exception {
        var schema = new ObjectMapper().readTree(Files.readString(Path.of("provider-configuration.schema.json")));
        var fields = schema.path("properties");
        var list = fields.path("modelDiscovery");
        var catalog = list.path("properties").path("supplementaryMetadata");
        assertObject(schema, List.of("chatApiFormat", "serviceAddress"),
            "chatApiFormat", "serviceAddress", "apiKeyRequired", "models", "name", "modelDiscovery");
        assertObject(list, List.of("url"), "url", "headers", "match", "capabilitySource", "modelIdPrefix", "supplementaryMetadata");
        assertObject(catalog, List.of("url", "match"), "url", "headers", "match");
        assertThat(fields.at("/apiKeyRequired/type").asText()).isEqualTo("boolean");
        assertThat(fields.at("/name/type").asText()).isEqualTo("string");
        assertThat(fields.at("/models/type").asText()).isEqualTo("array");
        assertThat(fields.at("/models/items/type").asText()).isEqualTo("string");
        assertThat(list.at("/properties/modelIdPrefix/type").asText()).isEqualTo("string");
        for (var object : List.of(list, catalog)) {
            assertThat(object.at("/properties/match/$ref").asText()).isEqualTo("#/$defs/match");
            assertThat(object.at("/properties/headers/$ref").asText()).isEqualTo("#/$defs/headers");
            assertThat(object.at("/properties/url/$ref").asText()).isEqualTo("#/$defs/address");
        }
        assertThat(schema.at("/$defs/headers/additionalProperties/type").asText()).isEqualTo("string");
        assertThat(strings(schema.at("/$defs/operand/type"))).containsExactlyInAnyOrder("boolean", "string");
        assertThat(catalog.at("/properties/match/minProperties").asInt()).isOne();
        var choices = strings(fields.at("/chatApiFormat/enum"));
        assertThat(choices).containsExactlyInAnyOrder("openai", "gemini", "ollama");
        for (String value : choices)
            assertThat(create(document("").replace("openai", value)).getChatApiFormat()).isEqualTo(AIChatApiFormat.parse(value));
        String withCatalog = list.at("/allOf/0/then/properties/capabilitySource/const").asText();
        assertThat(withCatalog).isEqualTo(list.at("/allOf/0/else/properties/capabilitySource/not/const").asText())
            .isEqualTo("supplementaryMetadata");
        String needsFilter = list.at("/allOf/1/if/properties/capabilitySource/const").asText();
        assertThat(needsFilter).isEqualTo("discovery");
        assertThat(list.at("/allOf/1/then/properties/match/minProperties").asInt()).isOne();
        var sources = strings(list.at("/properties/capabilitySource/enum"));
        assertThat(sources).containsExactlyInAnyOrderElementsOf(java.util.Arrays.stream(AICapabilitySource.values())
            .map(AICapabilitySource::value).toList());
        for (String source : sources) {
            String field = "\"capabilitySource\":\"" + source + "\"";
            if (source.equals(withCatalog)) {
                invalid(discovery(field), "supplementaryMetadata");
                field += "," + SUPPLEMENT;
            }
            if (source.equals(needsFilter)) {
                invalid(discovery(field), "match");
                field += ",\"match\":{\"chat\":true}";
            }
            assertThat(create(discovery(field)).getDiscovery().capabilitySource().value()).isEqualTo(source);
        }
        var modelPattern = Pattern.compile(fields.at("/models/items/pattern").asText());
        var pathPattern = Pattern.compile(schema.at("/$defs/match/propertyNames/pattern").asText());
        for (String item : List.of("id", "chat-*", "", "a,b", " ", "id\n")) {
            String json = document("\"models\":[" + new ObjectMapper().writeValueAsString(item) + "]");
            if (modelPattern.matcher(item).find())
                create(json);
            else
                invalid(json, "models[0]");
        }
        for (String path : List.of("tools", "a.b", "", "a.", ".x", "a. .b", "a..b")) {
            String json = discovery("\"match\":{\"" + path + "\":true}");
            if (pathPattern.matcher(path).find())
                create(json);
            else
                invalid(json, "modelDiscovery.match");
        }
    }

    private void assertObject(JsonNode definition, List<String> required, String... names) {
        assertThat(definition.path("type").asText()).isEqualTo("object");
        assertThat(definition.path("additionalProperties").asBoolean(true)).isFalse();
        assertThat(strings(definition.path("required"))).containsExactlyInAnyOrderElementsOf(required);
        List<String> fields = new ArrayList<>();
        definition.path("properties").fieldNames().forEachRemaining(fields::add);
        assertThat(fields).containsExactlyInAnyOrder(names);
    }

    private List<String> strings(JsonNode array) {
        List<String> result = new ArrayList<>();
        array.forEach(value -> result.add(value.asText()));
        return result;
    }
}
