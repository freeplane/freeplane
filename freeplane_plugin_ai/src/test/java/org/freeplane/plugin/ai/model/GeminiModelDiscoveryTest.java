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

public class GeminiModelDiscoveryTest {
    private final OpenAICompatibleModelDiscovery metadata = mock(OpenAICompatibleModelDiscovery.class);
    private final StubHttpURLConnection.Responses responses = new StubHttpURLConnection.Responses();
    private final GeminiModelDiscovery discovery = new GeminiModelDiscovery() {
        @Override protected HttpURLConnection openConnection(URL url) {
            return responses.open(url);
        }
    };

    private List<String> models(Map<String, String> fields) {
        var config = configuration(settings("gemini", fields));
        var catalog = new AIModelCatalog(config, new AIModelCatalogState(), metadata,
            discovery, mock(OllamaModelDiscovery.class));
        return catalog.getAvailableModels(true).stream().map(AIModelDescriptor::getModelName).toList();
    }

    @Test
    public void discoversAllPagesAndUsesExactGoogleMetadata() throws Exception {
        when(metadata.supplementaryIds(any())).thenReturn(Set.of("google/gemini-first", "google/gemini-second",
            "google/not-generation", "no-metadata"));
        responses.add("""
            {"models":[{"name":"models/gemini-first","supportedGenerationMethods":["generateContent"]},
                       {"name":"models/not-generation","supportedGenerationMethods":["embedContent"]}],
             "nextPageToken":"next token"}""");
        responses.add("""
            {"models":[{"name":"gemini-second","supportedGenerationMethods":["generateContent"]},
                       {"name":"models/no-metadata","supportedGenerationMethods":["generateContent"]}]}""");

        assertThat(models(Map.of())).containsExactly("gemini-first", "gemini-second");
        assertThat(responses.connections).hasSize(2).extracting(c -> c.getRequestHeader("x-goog-api-key"))
            .containsOnly("gemini-key");
        assertThat(responses.connections.get(1).getURL().getQuery()).contains("pageToken=next+token");
    }

    @Test
    public void failedListRequestFailsDiscovery() {
        responses.fail();
        assertThat(discovery.discover(settings("gemini", Map.of())).isSuccessful()).isFalse();
        responses.add("{\"models\":{}}");
        assertThat(models(Map.of())).isEmpty();
        verifyNoInteractions(metadata);
    }

    @Test
    public void geminiUsesOnlyTheConfiguredDiscoveryFilter() throws Exception {
        when(metadata.supplementaryIds(any())).thenReturn(Set.of("google/a", "google/b", "google/"));
        String page = """
            {"models":[{"name":"models/a","custom":{"ok":true}},{"name":"b","custom":{"ok":false}},
                       {"custom":{"ok":true}},{"name":" "},{"name":"models/"}]}""";
        responses.add(page);
        responses.add(page);

        assertThat(models(Map.of("discovery_match", "{\"custom.ok\":true}"))).containsExactly("a");
        assertThat(models(Map.of("discovery_match", "{}"))).containsExactly("a", "b");
    }

    @Test
    public void crossOriginGeminiPagesReceiveHeadersWithoutTheKey() {
        responses.add("{\"models\":[],\"nextPageToken\":\"next\"}");
        responses.add("{\"models\":[]}");
        var result = discovery.discover(settings("gemini", Map.of("models_address", "https://other.example/list",
            "discovery_headers", "{\"X-List\":\"yes\"}", "supplementary_headers", "{\"X-Extra\":\"no\"}")));

        assertThat(result.isSuccessful()).isTrue();
        assertThat(responses.connections).hasSize(2).allSatisfy(connection -> {
            assertThat(connection.getRequestHeader("X-List")).isEqualTo("yes");
            assertThat(connection.getRequestHeader("x-goog-api-key")).isNull();
            assertThat(connection.getRequestHeader("X-Extra")).isNull();
        });
    }
}
