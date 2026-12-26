package org.freeplane.plugin.ai.model;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class OllamaModelDiscovery {
    public AIModelDiscoveryResult discover(AIProviderSettings configuration) {
        if (configuration == null || !configuration.isConfigured() || configuration.getModelsAddress().isEmpty())
            return AIModelDiscoveryResult.failed();
        AIModelCatalogSettings catalog = configuration.getDiscovery().discovery();
        try {
            JsonNode root = AIDiscoveryRequest.response(openConnection(new URL(catalog.url())), configuration,
                catalog.headers(), null);
            Set<String> ids = new LinkedHashSet<>();
            for (JsonNode entry : AIDiscoveryRequest.entries(root, "models")) {
                if (!catalog.matches(entry))
                    continue;
                String name = entry.path("name").textValue();
                if (name != null && !name.isBlank())
                    ids.add(name.strip());
            }
            return AIModelDiscoveryResult.success(ids.stream()
                .map(id -> new DiscoveredAIModel(configuration.getConfigurationId(), id, false)).toList());
        }
        catch (IOException | RuntimeException ex) {
            return AIModelDiscoveryResult.failed();
        }
    }

    boolean supportsTextAndTools(AIProviderSettings configuration, String modelName) {
        try {
            URL url = new URL(configuration.endpoint("api/show"));
            JsonNode capabilities = AIDiscoveryRequest.response(openConnection(url), configuration, Map.of(), modelName)
                .path("capabilities");
            return AIModelCatalogSettings.contains(capabilities, TextNode.valueOf("completion"))
                && AIModelCatalogSettings.contains(capabilities, TextNode.valueOf("tools"));
        }
        catch (IOException | RuntimeException ex) {
            return false;
        }
    }

    protected HttpURLConnection openConnection(URL url) throws IOException {
        return (HttpURLConnection) url.openConnection();
    }
}
