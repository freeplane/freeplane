package org.freeplane.plugin.ai.model;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

public class GeminiModelDiscovery {
    public AIModelDiscoveryResult discover(AIProviderSettings configuration) {
        if (configuration == null || !configuration.isConfigured() || configuration.getModelsAddress().isEmpty())
            return AIModelDiscoveryResult.failed();
        AIModelCatalogSettings catalog = configuration.getDiscovery().discovery();
        String url = catalog.url() + (catalog.url().contains("?") ? "&" : "?") + "pageSize=1000";
        Set<String> ids = new LinkedHashSet<>();
        Set<String> tokens = new HashSet<>();
        String token = "";
        try {
            do {
                if (!tokens.add(token))
                    return AIModelDiscoveryResult.failed();
                String page = token.isEmpty() ? url : url + "&pageToken=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
                JsonNode root = AIDiscoveryRequest.response(openConnection(new URL(page)), configuration, catalog.headers(), null);
                for (JsonNode entry : AIDiscoveryRequest.entries(root, "models")) {
                    if (!catalog.matches(entry))
                        continue;
                    String name = entry.path("name").textValue();
                    if (name == null)
                        continue;
                    String id = name.strip().replaceFirst("^models/", "").strip();
                    if (!id.isEmpty())
                        ids.add(id);
                }
                token = root.path("nextPageToken").asText("").strip();
            } while (!token.isEmpty());
            return AIModelDiscoveryResult.success(ids.stream()
                .map(id -> new DiscoveredAIModel(configuration.getConfigurationId(), id, false)).toList());
        }
        catch (IOException | RuntimeException ex) {
            return AIModelDiscoveryResult.failed();
        }
    }

    protected HttpURLConnection openConnection(URL url) throws IOException {
        return (HttpURLConnection) url.openConnection();
    }
}
