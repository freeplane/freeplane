package org.freeplane.plugin.ai.model;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class OpenAICompatibleModelDiscovery {
    public AIModelDiscoveryResult discover(AIProviderSettings configuration) {
        if (configuration == null || !configuration.isConfigured() || configuration.getModelsAddress().isEmpty())
            return AIModelDiscoveryResult.failed();
        try {
            Map<String, JsonNode> entries = read(configuration, configuration.getDiscovery().discovery());
            List<DiscoveredAIModel> models = entries.entrySet().stream().map(entry -> {
                JsonNode pricing = entry.getValue().path("pricing");
                boolean free = zero(pricing.path("prompt")) && zero(pricing.path("completion"));
                return new DiscoveredAIModel(configuration.getConfigurationId(), entry.getKey(), free);
            }).toList();
            return AIModelDiscoveryResult.success(models);
        }
        catch (IOException | RuntimeException ex) {
            return AIModelDiscoveryResult.failed();
        }
    }

    Set<String> supplementaryIds(AIProviderSettings configuration) throws IOException {
        return read(configuration, configuration.getDiscovery().supplementaryMetadata()).keySet();
    }

    private Map<String, JsonNode> read(AIProviderSettings settings, AIModelCatalogSettings catalog) throws IOException {
        HttpURLConnection connection = openConnection(new URL(catalog.url()));
        JsonNode root = AIDiscoveryRequest.response(connection, settings, catalog.headers(), null);
        Map<String, JsonNode> entries = new LinkedHashMap<>();
        for (JsonNode entry : AIDiscoveryRequest.entries(root, "data")) {
            if (!catalog.matches(entry))
                continue;
            String id = entry.path("id").textValue();
            if (id != null && !id.isBlank())
                entries.putIfAbsent(id.strip(), entry);
        }
        return entries;
    }

    private boolean zero(JsonNode price) {
        if (!price.isNumber() && !price.isTextual())
            return false;
        try {
            return new BigDecimal(price.asText().strip()).signum() == 0;
        }
        catch (NumberFormatException ex) {
            return false;
        }
    }

    protected HttpURLConnection openConnection(URL url) throws IOException {
        return (HttpURLConnection) url.openConnection();
    }
}
