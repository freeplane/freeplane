package org.freeplane.plugin.ai.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Map;

public final class AIDiscoveryRequest {
    private AIDiscoveryRequest() {
    }

    public static String origin(String address) {
        try {
            URI uri = new URI(address);
            if (uri.getScheme() == null || uri.getHost() == null)
                return "";
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            int defaultPort = switch (scheme) {
                case "http" -> 80;
                case "https" -> 443;
                default -> -1;
            };
            if (defaultPort < 0)
                return "";
            int port = uri.getPort();
            return scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT)
                + (port == -1 || port == defaultPort ? "" : ":" + port);
        }
        catch (URISyntaxException ex) {
            return "";
        }
    }

    public static boolean sameOrigin(String first, String second) {
        String origin = origin(first);
        return !origin.isEmpty() && origin.equals(origin(second));
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    static JsonNode response(HttpURLConnection connection, AIProviderSettings settings,
                             Map<String, String> headers, String model) throws IOException {
        try {
            configure(connection, settings, headers);
            if (model != null) {
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setDoOutput(true);
                try (var output = connection.getOutputStream()) {
                    JSON.writeValue(output, Map.of("model", model));
                }
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK)
                throw new IOException("Catalog request failed");
            try (var input = connection.getInputStream()) {
                JsonNode root = JSON.readTree(input);
                if (root == null || !root.isObject())
                    throw new IOException("Expected a JSON object");
                return root;
            }
        }
        finally {
            connection.disconnect();
        }
    }

    static JsonNode entries(JsonNode root, String field) throws IOException {
        JsonNode entries = root.path(field);
        if (!entries.isArray())
            throw new IOException("Missing " + field + " array");
        return entries;
    }

    static void configure(HttpURLConnection connection, AIProviderSettings configuration, Map<String, String> headers) {
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        headers.forEach(connection::setRequestProperty);
        if (!headers.isEmpty())
            connection.setInstanceFollowRedirects(false);
        String key = configuration.getApiKey();
        if (key.isEmpty() || !sameOrigin(configuration.getServiceAddress(), connection.getURL().toString()))
            return;
        // Automatic redirects can forward provider-specific headers to another origin.
        connection.setInstanceFollowRedirects(false);
        if (configuration.getChatApiFormat() == AIChatApiFormat.GEMINI)
            connection.setRequestProperty("x-goog-api-key", key);
        else
            connection.setRequestProperty("Authorization", "Bearer " + key);
    }
}
