package org.freeplane.plugin.ai.model;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.junit.rules.ExternalResource;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ProviderTestAccounts extends ExternalResource {
    private static final String MIGRATION_ID = "c1ff3d77-2b12-4361-956f-c61c5326917d";
    private Controller previous;

    public static UUID accountId(String provider) {
        return UUID.nameUUIDFromBytes((MIGRATION_ID + ":" + provider).getBytes(StandardCharsets.UTF_8));
    }

    public static AIProviderSettings settings(String provider, Map<String, String> fields) {
        UUID id = accountId(provider);
        String prefix = AIProviderConfiguration.prefix(id);
        Map<String, String> values = new HashMap<>();
        values.put(prefix + "provider", provider);
        values.put(prefix + "service_address", "https://" + provider + ".example");
        values.put(prefix + "key", provider + "-key");
        fields.forEach((key, value) -> values.put(prefix + key, value));
        return AIProviderConfiguration.settings(values, id);
    }

    static AIProviderConfiguration configuration(AIProviderSettings... accounts) {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getConfigurations()).thenReturn(List.of(accounts));
        return configuration;
    }

    public static AIModelCatalog localCatalog(AIProviderConfiguration configuration) {
        return localCatalog(configuration, new java.util.ArrayList<>());
    }

    public static AIModelCatalog localCatalog(AIProviderConfiguration configuration, List<URL> external) {
        OpenAICompatibleModelDiscovery discovery = new OpenAICompatibleModelDiscovery() {
            @Override protected HttpURLConnection openConnection(URL url) throws IOException {
                if (url.getHost().equals("127.0.0.1"))
                    return super.openConnection(url);
                external.add(url);
                return new StubHttpURLConnection(url, 200, """
                    {"data":[
                      {"id":"google/same","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]},
                      {"id":"same","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]}
                    ]}""");
            }
        };
        return new AIModelCatalog(configuration, new AIModelCatalogState(), discovery,
            new GeminiModelDiscovery(), new OllamaModelDiscovery());
    }

    @Override
    protected void before() {
        previous = Controller.getCurrentController();
        ResourceController resources = mock(ResourceController.class);
        when(resources.getProperty("ai_provider_migration_id")).thenReturn(MIGRATION_ID);
        Controller controller = mock(Controller.class);
        when(controller.getResourceController()).thenReturn(resources);
        Controller.setCurrentController(controller);
    }

    @Override
    protected void after() {
        Controller.setCurrentController(previous);
    }
}
