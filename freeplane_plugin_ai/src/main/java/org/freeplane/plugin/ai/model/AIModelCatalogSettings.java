package org.freeplane.plugin.ai.model;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

public record AIModelCatalogSettings(String url, Map<String, String> headers, JsonNode match) {
    private static final ObjectMapper JSON = new ObjectMapper()
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final Pattern FIELD_NAME = Pattern.compile("[!#$%&'*+.^_`|~0-9A-Za-z-]+");
    private static final Set<String> RESERVED = Set.of(
        "authorization", "proxy-authorization", "proxy-authenticate", "www-authenticate", "authentication-info",
        "api-key", "x-api-key", "x-goog-api-key", "cookie", "cookie2", "set-cookie", "set-cookie2",
        "host", "content-length", "transfer-encoding", "connection", "proxy-connection", "expect", "keep-alive",
        "te", "trailer", "upgrade", "via", "forwarded", "x-http-method-override");

    public AIModelCatalogSettings {
        headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        match = match.deepCopy();
    }

    @Override public JsonNode match() {
        return match.deepCopy();
    }

    static AIModelCatalogSettings parse(String prefix, String url, String headers, String conditions) {
        String headerField = prefix + "_headers";
        String filterField = prefix + "_match";
        Map<String, String> names = new LinkedHashMap<>();
        Set<String> seen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        object(headerField, headers).fields().forEachRemaining(entry -> {
            String name = entry.getKey();
            String lower = name.toLowerCase(Locale.ROOT);
            String value = entry.getValue().textValue();
            if (!FIELD_NAME.matcher(name).matches() || !seen.add(name) || RESERVED.contains(lower)
                    || lower.startsWith("x-forwarded-") || lower.startsWith("proxy-")
                    || value == null || value.contains("\r") || value.contains("\n"))
                throw invalid(headerField, name);
            names.put(name, value);
        });
        JsonNode match = object(filterField, conditions);
        match.fields().forEachRemaining(entry -> {
            String path = entry.getKey();
            for (String segment : path.split("\\.", -1))
                if (segment.isBlank())
                    throw invalid(filterField, path);
            JsonNode value = entry.getValue();
            if (value.isObject() && value.size() == 1 && value.has("contains"))
                value = value.get("contains");
            if (!value.isBoolean() && !value.isTextual())
                throw invalid(filterField, path);
        });
        return new AIModelCatalogSettings(url.strip(), names, match);
    }

    private static JsonNode object(String field, String json) {
        try (JsonParser parser = JSON.createParser(json)) {
            JsonNode result;
            try {
                result = JSON.readTree(parser);
            }
            catch (IOException ex) {
                String name = parser.getParsingContext().getCurrentName();
                if (name != null)
                    throw invalid(field, name);
                throw ex;
            }
            if (result == null || !result.isObject())
                throw new IllegalArgumentException(field);
            return result;
        }
        catch (IOException ex) {
            // Parser messages can include the original header value.
            throw new IllegalArgumentException(field);
        }
    }

    private static IllegalArgumentException invalid(String field, String name) {
        return new IllegalArgumentException(field + ": " + name);
    }

    boolean matches(JsonNode entry) {
        var conditions = match.fields();
        while (conditions.hasNext()) {
            var condition = conditions.next();
            JsonNode actual = entry;
            for (String segment : condition.getKey().split("\\."))
                actual = actual.path(segment);
            JsonNode expected = condition.getValue();
            if (expected.isObject() ? !contains(actual, expected.get("contains")) : !actual.equals(expected))
                return false;
        }
        return true;
    }

    static boolean contains(JsonNode values, JsonNode expected) {
        if (values.isArray())
            for (JsonNode value : values)
                if (value.equals(expected))
                    return true;
        return false;
    }
}
