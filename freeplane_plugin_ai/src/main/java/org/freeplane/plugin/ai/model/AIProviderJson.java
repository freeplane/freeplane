package org.freeplane.plugin.ai.model;

import static org.freeplane.plugin.ai.model.AIProviderConfiguration.prefix;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonStreamContext;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class AIProviderJson {
    private static final ObjectMapper JSON = new ObjectMapper()
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final String DISCOVERY = "modelDiscovery";
    private static final String SUPPLEMENTARY = DISCOVERY + ".supplementaryMetadata";
    private static final Set<String> ROOT_FIELDS = Set.of("name", "chatApiFormat", "serviceAddress",
        "apiKeyRequired", "models", DISCOVERY);
    private static final Set<String> DISCOVERY_FIELDS = Set.of("url", "headers", "match", "capabilitySource",
        "modelIdPrefix", "supplementaryMetadata");
    private static final Set<String> SUPPLEMENTARY_FIELDS = Set.of("url", "headers", "match");
    private static final List<String> DISCOVERY_PROPERTIES = List.of("models_address", "discovery_disabled",
        "discovery_headers", "discovery_match", "capability_source", "model_id_prefix",
        "supplementary_url", "supplementary_headers", "supplementary_match");

    private final Map<String, String> settings;
    private final AIProvider provider;
    private final String name;

    private AIProviderJson(JsonNode root) {
        name = optionalString(root, "name", "");
        String format = string(root.get("chatApiFormat"), "chatApiFormat");
        try {
            provider = switch (AIChatApiFormat.parse(format)) {
                case OPENAI -> AIProvider.CUSTOM;
                case GEMINI -> AIProvider.GEMINI;
                case OLLAMA -> AIProvider.OLLAMA;
            };
        }
        catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("chatApiFormat");
        }
        settings = new LinkedHashMap<>();
        settings.put("chat_api_format", format);
        settings.put("service_address", address(root.get("serviceAddress"), "serviceAddress"));
        if (root.has("apiKeyRequired")) {
            if (!root.get("apiKeyRequired").isBoolean())
                throw new IllegalArgumentException("apiKeyRequired");
            settings.put("api_key_required", root.get("apiKeyRequired").asText());
        }
        if (root.has("models"))
            settings.put("models", models(root.get("models")));
        if (root.has(DISCOVERY))
            readDiscovery(root.get(DISCOVERY));
        else
            settings.put("discovery_disabled", "true");
    }

    public static AIProviderJson parse(String json) throws JsonParseException {
        try (JsonParser parser = JSON.createParser(json)) {
            JsonNode root;
            try {
                root = JSON.readTree(parser);
            }
            catch (JsonProcessingException ex) {
                // A Jackson message can contain the supplied header value. Report names only.
                throw problem(path(parser.getParsingContext()), ex.getLocation());
            }
            if (root == null || !root.isObject())
                throw problem("", parser.currentLocation());
            checkFields(json, root, "", ROOT_FIELDS);
            JsonNode discovery = root.path(DISCOVERY);
            checkFields(json, discovery, DISCOVERY, DISCOVERY_FIELDS);
            JsonNode supplementary = discovery.path("supplementaryMetadata");
            checkFields(json, supplementary, SUPPLEMENTARY, SUPPLEMENTARY_FIELDS);
            checkComparisons(json, discovery, DISCOVERY);
            checkComparisons(json, supplementary, SUPPLEMENTARY);
            return new AIProviderJson(root);
        }
        catch (JsonParseException ex) {
            throw ex;
        }
        catch (IOException ex) {
            throw problem("", JsonLocation.NA);
        }
    }

    private static JsonParseException problem(String field, JsonLocation location) {
        return new JsonParseException(null, field, location);
    }

    private static String path(JsonStreamContext context) {
        List<String> names = new ArrayList<>();
        for (; context != null; context = context.getParent())
            if (context.getCurrentName() != null)
                names.add(0, context.getCurrentName());
        return String.join(".", names);
    }

    private static void checkComparisons(String json, JsonNode catalog, String path) throws IOException {
        var conditions = catalog.path("match").fields();
        while (conditions.hasNext()) {
            var entry = conditions.next();
            checkFields(json, entry.getValue(), path + ".match." + entry.getKey(), Set.of("contains"));
        }
    }

    private static void checkFields(String json, JsonNode node, String parent, Set<String> allowed) throws IOException {
        var fields = node.fieldNames();
        while (fields.hasNext()) {
            String name = fields.next();
            if (allowed.contains(name))
                continue;
            // Trees do not keep token locations. Locate the offending field only on error.
            String field = parent.isEmpty() ? name : parent + "." + name;
            try (JsonParser parser = JSON.createParser(json)) {
                while (parser.nextToken() != null)
                    if (parser.currentToken() == JsonToken.FIELD_NAME && path(parser.getParsingContext()).equals(field))
                        throw problem(field, parser.currentTokenLocation());
            }
            throw new IllegalArgumentException(field);
        }
    }

    private void readDiscovery(JsonNode discovery) {
        if (!discovery.isObject())
            throw new IllegalArgumentException(DISCOVERY);
        boolean supplied = discovery.has("supplementaryMetadata");
        String choice = discovery.has("capabilitySource")
            ? string(discovery.get("capabilitySource"), DISCOVERY + ".capabilitySource")
            : supplied ? "supplementaryMetadata" : "openrouter";
        AICapabilitySource source;
        try {
            source = AICapabilitySource.parse(choice);
        }
        catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(DISCOVERY + ".capabilitySource");
        }
        if (supplied != (source == AICapabilitySource.SUPPLEMENTARY_METADATA))
            throw new IllegalArgumentException(DISCOVERY + ".capabilitySource, " + SUPPLEMENTARY);
        settings.put("capability_source", choice);
        settings.put("model_id_prefix", optionalString(discovery, "modelIdPrefix", DISCOVERY + "."));
        readCatalog(discovery, DISCOVERY, "discovery", "models_address", source == AICapabilitySource.DISCOVERY);
        if (supplied)
            readCatalog(discovery.get("supplementaryMetadata"), SUPPLEMENTARY, "supplementary", "supplementary_url", true);
    }

    private void readCatalog(JsonNode node, String path, String prefix, String urlField, boolean requiresFilter) {
        if (!node.isObject())
            throw new IllegalArgumentException(path);
        String url = address(node.get("url"), path + ".url");
        String headers = node.has("headers") ? node.get("headers").toString() : "{}";
        String match = node.has("match") ? node.get("match").toString() : "{}";
        AIModelCatalogSettings catalog;
        try {
            catalog = AIModelCatalogSettings.parse(prefix, url, headers, match);
        }
        catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(path + "." + ex.getMessage().substring(prefix.length() + 1).replaceFirst(": ", "."));
        }
        if (requiresFilter && catalog.match().isEmpty())
            throw new IllegalArgumentException(path + ".match");
        settings.put(urlField, url);
        settings.put(prefix + "_headers", headers);
        settings.put(prefix + "_match", match);
    }

    private static String optionalString(JsonNode node, String field, String prefix) {
        return node.has(field) ? string(node.get(field), prefix + field) : "";
    }

    private static String string(JsonNode value, String path) {
        if (value == null || !value.isTextual())
            throw new IllegalArgumentException(path);
        return value.textValue();
    }

    private static String address(JsonNode value, String path) {
        String address = string(value, path);
        URI uri;
        try {
            uri = URI.create(address);
        }
        catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(path);
        }
        String host = uri.getHost();
        if (host != null && ("https".equalsIgnoreCase(uri.getScheme())
                || "http".equalsIgnoreCase(uri.getScheme()) && isLoopback(host)))
            return address;
        throw new IllegalArgumentException(path);
    }

    private static boolean isLoopback(String host) {
        if (host.equalsIgnoreCase("localhost"))
            return true;
        // Only pass a bracketed IPv6 literal to InetAddress, never a DNS name.
        if (host.startsWith("[") && !host.contains("%")) {
            try {
                InetAddress address = InetAddress.getByName(host);
                return address instanceof Inet6Address && address.isLoopbackAddress();
            }
            catch (UnknownHostException ex) {
                return false;
            }
        }
        // URI.getHost() has already checked the four IPv4 octets.
        return host.matches("127(\\.[0-9]{1,3}){3}");
    }

    private static String models(JsonNode models) {
        if (!models.isArray())
            throw new IllegalArgumentException("models");
        List<String> entries = new ArrayList<>();
        for (int index = 0; index < models.size(); index++) {
            String path = "models[" + index + "]";
            String value = string(models.get(index), path);
            if (value.isBlank() || value.contains(",") || value.contains("\r") || value.contains("\n"))
                throw new IllegalArgumentException(path);
            entries.add(value.strip());
        }
        return String.join(", ", entries);
    }

    public Map<String, String> create(UUID id) {
        String prefix = prefix(id);
        Map<String, String> result = update(id, Map.of());
        result.put(prefix + "provider", provider.getProviderName());
        result.putIfAbsent(prefix + "api_key_required", "true");
        if (!name.isBlank())
            result.put(prefix + "name", name);
        return result;
    }

    public Map<String, String> update(UUID id, Map<String, String> pending) {
        String prefix = prefix(id);
        Map<String, String> result = new LinkedHashMap<>();
        for (String field : AIProviderConfiguration.FIELDS) {
            String key = prefix + field;
            if (!DISCOVERY_PROPERTIES.contains(field) && pending.containsKey(key))
                result.put(key, pending.get(key));
        }
        settings.forEach((field, value) -> result.put(prefix + field, value));
        return result;
    }
}
