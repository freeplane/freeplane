package org.freeplane.plugin.ai.model;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;

import java.io.IOException;
import static org.freeplane.plugin.ai.model.ProviderTestAccounts.settings;

import java.util.Map;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class OpenAICompatibleModelDiscoveryTest {
    @Test
    public void parsesStandardModelResponseForEveryProviderIdentity() throws Exception {
        RecordingDiscovery discovery = new RecordingDiscovery(200, """
            {"data":[{"id":"model-a","unknown":true},null,{"id":null},{},
                     {"id":"free","pricing":{"prompt":"0","completion":0.0}},
                     {"id":"paid","pricing":{"prompt":0,"completion":"0.02"}},
                     {"id":"partial","pricing":{"prompt":0}}]}""");

        for (String provider : List.of("openai", "openrouter", "requesty", "custom")) {
            var account = settings(provider, Map.of("discovery_match", "{}"));
            var models = discovery.discover(account).getModels();

            assertThat(models).extracting(DiscoveredAIModel::getModelName)
                .containsExactly("model-a", "free", "paid", "partial");
            assertThat(models).extracting(DiscoveredAIModel::isFreeModel).containsExactly(false, true, false, false);
            assertThat(models).extracting(DiscoveredAIModel::getConfigurationId).containsOnly(accountId(provider));
        }
    }

    @Test
    public void matchRequiresAllConditionsOnTheSameEntry() {
        RecordingDiscovery discovery = new RecordingDiscovery(200, """
            {"data":[
              {"id":"same","architecture":{"output_modalities":["text"]}},
              {"id":"same","supported_parameters":["tools"]},
              {"id":"substring","architecture":{"output_modalities":["text"]},"supported_parameters":["tools-extra"]},
              {"id":"both","architecture":{"output_modalities":["image","text"]},"supported_parameters":["tools"]}
            ]}""");
        assertThat(discovery.discover(settings("openrouter", Map.of())).getModels())
            .extracting(DiscoveredAIModel::getModelName).containsExactly("both");
    }

    @Test
    public void configuredFieldsCanDescribeOpenRouterAndRequestyMetadata() {
        RecordingDiscovery discovery = new RecordingDiscovery(200, """
            {"data":[
              {"id":"router","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]},
              {"id":"image","architecture":{"output_modalities":["Text"]},"supported_parameters":["tools"]},
              {"id":"wrong","architecture":{"output_modalities":["text"]},"supported_parameters":["Tools"]},
              {"id":"requesty","api":"chat","supports_tool_calling":true},
              {"id":"string","api":"chat","supports_tool_calling":"true"},
              {"id":"disabled","api":"chat","supports_tool_calling":false},
              {"id":"case","api":"Chat","supports_tool_calling":true}
            ]}""");
        for (String provider : List.of("openrouter", "requesty")) {
            var predefined = settings(provider, Map.of());
            String match = predefined.getDiscovery().discovery().match().toString();
            for (var account : List.of(predefined, settings("custom", Map.of("discovery_match", match))))
                assertThat(discovery.discover(account).getModels()).extracting(DiscoveredAIModel::getModelName)
                    .containsExactly(provider.equals("openrouter") ? "router" : "requesty");
        }
    }

    @Test
    public void discoveryHeadersFollowTheConfiguration() {
        RecordingDiscovery discovery = new RecordingDiscovery(200, "{\"data\":[]}");
        discovery.discover(settings("openrouter", Map.of()));
        assertThat(discovery.connection.getRequestHeader("HTTP-Referer")).isEqualTo("https://github.com/freeplane/freeplane");
        assertThat(discovery.connection.getRequestHeader("X-Title")).isEqualTo("Freeplane");
        assertThat(discovery.connection.getRequestHeader("Authorization")).isEqualTo("Bearer openrouter-key");

        discovery.discover(settings("openrouter", Map.of("discovery_headers", "{}")));
        assertThat(discovery.connection.getRequestHeader("HTTP-Referer")).isNull();
        assertThat(discovery.connection.getRequestHeader("X-Title")).isNull();
        assertThat(discovery.connection.getRequestHeader("Authorization")).isEqualTo("Bearer openrouter-key");
    }

    @Test
    public void usesProviderEndpointAndBearerCredential() {
        for (AIProvider provider : java.util.List.of(AIProvider.OPENAI, AIProvider.OPENROUTER, AIProvider.REQUESTY, AIProvider.CUSTOM)) {
            String key = provider == AIProvider.CUSTOM ? "" : provider.name() + "-key";
            RecordingDiscovery discovery = new RecordingDiscovery(200, "{\"data\":[]}");
            AIProviderSettings configuration = configuration(provider, key);

            AIModelDiscoveryResult result = discovery.discover(configuration);

            assertThat(result.isSuccessful()).isTrue();
            assertThat(discovery.requestUrl.toString()).isEqualTo(configuration.getModelsAddress());
            if (key.isEmpty()) {
                assertThat(discovery.connection.getRequestHeader("Authorization")).isNull();
            }
            else {
                assertThat(discovery.connection.getRequestHeader("Authorization"))
                    .isEqualTo("Bearer " + key);
            }
        }
        RecordingDiscovery authenticatedCustom = new RecordingDiscovery(200, "{\"data\":[]}");

        authenticatedCustom.discover(configuration(AIProvider.CUSTOM, "custom-key"));

        assertThat(authenticatedCustom.connection.getRequestHeader("Authorization"))
            .isEqualTo("Bearer custom-key");
    }

    @Test
    public void discoverySendsTheKeyOnlyToTheChatServiceOrigin() {
        assertThat(authorization("HTTPS://API.example/v1", "https://api.example:443/models")).isEqualTo("Bearer key");
        for (String service : List.of("https://API.example/v1", "http://API.example/v1")) {
            boolean https = service.startsWith("https:");
            String scheme = https ? "https" : "http";
            String port = https ? "443" : "80";
            String catalog = scheme + "://api.example";
            assertThat(authorization(service, catalog + "/models")).isEqualTo("Bearer key");
            assertThat(authorization(service, catalog + ":" + port + "/models")).isEqualTo("Bearer key");
            assertThat(authorization(catalog + ":" + port, service)).isEqualTo("Bearer key");
            assertThat(authorization(service, catalog + ":8080/models")).isNull();
            assertThat(authorization(service, scheme + "://other.example/models")).isNull();
            assertThat(authorization(service, (https ? "http" : "https") + "://api.example:" + port)).isNull();
        }
    }

    private String authorization(String service, String catalog) {
        RecordingDiscovery discovery = new RecordingDiscovery(200, "{\"data\":[]}");
        AIProviderSettings settings = settings("custom",
            Map.of("service_address", service, "models_address", catalog, "key", "key"));
        assertThat(discovery.discover(settings).isSuccessful()).isTrue();
        return discovery.connection.getRequestHeader("Authorization");
    }

    @Test
    public void distinguishesSuccessfulEmptyResponseFromFailure() {
        AIProviderSettings configuration =
            configuration(AIProvider.OPENAI, "key");

        assertThat(new RecordingDiscovery(200, "{\"data\":[]}").discover(configuration).isSuccessful())
            .isTrue();
        assertThat(new RecordingDiscovery(500, "").discover(configuration).isSuccessful())
            .isFalse();
        assertThat(new RecordingDiscovery(200, "not-json").discover(configuration).isSuccessful())
            .isFalse();
        assertThat(new RecordingDiscovery(200, "{}").discover(configuration).isSuccessful())
            .isFalse();
    }

    private AIProviderSettings configuration(AIProvider provider, String key) {
        return settings(provider.getProviderName(), Map.of("key", key));
    }

    private static class RecordingDiscovery extends OpenAICompatibleModelDiscovery {
        private final int responseCode;
        private final String responseBody;
        private URL requestUrl;
        private StubHttpURLConnection connection;

        private RecordingDiscovery(int responseCode, String responseBody) {
            this.responseCode = responseCode;
            this.responseBody = responseBody;
        }

        @Override
        protected HttpURLConnection openConnection(URL url) throws IOException {
            requestUrl = url;
            connection = new StubHttpURLConnection(url, responseCode, responseBody);
            return connection;
        }
    }
}
