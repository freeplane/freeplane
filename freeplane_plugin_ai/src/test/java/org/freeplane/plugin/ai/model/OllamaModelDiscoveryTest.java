package org.freeplane.plugin.ai.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.plugin.ai.model.ProviderTestAccounts.configuration;
import static org.freeplane.plugin.ai.model.ProviderTestAccounts.settings;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class OllamaModelDiscoveryTest {
    private final OpenAICompatibleModelDiscovery metadata = mock(OpenAICompatibleModelDiscovery.class);
    private final StubHttpURLConnection.Responses responses = new StubHttpURLConnection.Responses();
    private final OllamaModelDiscovery discovery = new OllamaModelDiscovery() {
        @Override protected HttpURLConnection openConnection(URL url) {
            return responses.open(url);
        }
    };

    private List<String> models(Map<String, String> fields) {
        var config = configuration(settings("ollama", fields));
        var catalog = new AIModelCatalog(config, new AIModelCatalogState(), metadata,
            mock(GeminiModelDiscovery.class), discovery);
        return catalog.getAvailableModels(true).stream().map(AIModelDescriptor::getModelName).toList();
    }

    private static final String CAPABLE = "{\"capabilities\":[\"completion\",\"tools\"]}";
    private static final String TAGS = "{\"models\":[{\"name\":\"capable\"},{\"name\":\"other\"}]}";

    @Test
    public void retainsCompletionModelsWithTools() {
        responses.add("{\"models\":[{\"name\":\"capable\"},{\"name\":\"no-tools\"},{\"name\":\"no-text\"}]}");
        responses.add(CAPABLE);
        responses.add("{\"capabilities\":[\"completion\"]}");
        responses.add("{\"capabilities\":[\"tools\"]}");

        assertThat(models(Map.of())).containsExactly("capable");
        verifyNoInteractions(metadata);
    }

    @Test
    public void failedTagsRequestFailsDiscovery() {
        responses.fail();
        assertThat(discovery.discover(settings("ollama", Map.of())).isSuccessful()).isFalse();
        verifyNoInteractions(metadata);
    }

    @Test
    public void missingOllamaCapabilitiesExcludeOnlyThatModelWithoutOpenRouter() {
        responses.add("""
            {"models":[{"name":"failed"},{"name":"absent"},{"name":"empty"},{"name":"capable"}]}""");
        responses.fail();
        responses.add("{}");
        responses.add("{\"capabilities\":[]}");
        responses.add(CAPABLE);

        assertThat(models(Map.of())).containsExactly("capable");
        verifyNoInteractions(metadata);
    }

    @Test
    public void appliesConfiguredBearerKeyToTagsAndShow() {
        responses.add("{\"models\":[{\"name\":\"capable\"}]}");
        responses.add(CAPABLE);
        assertThat(models(Map.of())).containsExactly("capable");
        assertThat(responses.connections).hasSize(2).extracting(c -> c.getRequestHeader("Authorization"))
            .containsOnly("Bearer ollama-key");
        assertThat(responses.connections.get(1).getRequestBody()).contains("\"model\":\"capable\"");
    }

    @Test
    public void ollamaFiltersTagsBeforeRequestingModelDetails() {
        responses.add("""
            {"models":[{"name":"other","local":false},{"name":"capable","local":true}]}""");
        responses.add(CAPABLE);

        assertThat(models(Map.of("discovery_match", "{\"local\":true}", "discovery_headers", "{\"X-List\":\"1\"}")))
            .containsExactly("capable");
        assertThat(responses.connections).extracting(c -> c.getURL().getPath()).containsExactly("/api/tags", "/api/show");
        assertThat(responses.connections.get(0).getRequestHeader("X-List")).isEqualTo("1");
        var details = responses.connections.get(1);
        assertThat(details.getRequestHeader("X-List")).isNull();
        assertThat(details.getRequestHeader("Authorization")).isEqualTo("Bearer ollama-key");
        assertThat(details.getRequestBody()).contains("\"model\":\"capable\"");
    }

    @Test
    public void disabledCapabilityChecksRequestOnlyOllamaTags() {
        responses.add(TAGS);
        assertThat(models(Map.of("capability_source", "none"))).containsExactly("capable", "other");
        assertThat(responses.connections).extracting(c -> c.getURL().getPath()).containsExactly("/api/tags");
        verifyNoInteractions(metadata);
    }

    @Test
    public void openRouterSourceSkipsOllamaModelDetails() throws Exception {
        responses.add(TAGS);
        when(metadata.supplementaryIds(any())).thenReturn(Set.of("other"));
        assertThat(models(Map.of("capability_source", "openrouter"))).containsExactly("other");
        assertThat(responses.connections).extracting(c -> c.getURL().getPath()).containsExactly("/api/tags");
    }
}
