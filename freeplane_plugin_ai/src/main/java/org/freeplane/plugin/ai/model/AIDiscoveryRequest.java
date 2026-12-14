package org.freeplane.plugin.ai.model;

import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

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

    static void configure(HttpURLConnection connection, AIProviderSettings configuration) {
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        String key = configuration.getApiKey();
        if (key.isEmpty() || !sameOrigin(configuration.getServiceAddress(), connection.getURL().toString()))
            return;
        // Automatic redirects can forward provider-specific headers to another origin.
        connection.setInstanceFollowRedirects(false);
        if (configuration.getProvider() == AIProvider.GEMINI)
            connection.setRequestProperty("x-goog-api-key", key);
        else
            connection.setRequestProperty("Authorization", "Bearer " + key);
    }
}
