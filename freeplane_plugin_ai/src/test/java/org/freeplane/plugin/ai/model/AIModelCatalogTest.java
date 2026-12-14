package org.freeplane.plugin.ai.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;
import static org.freeplane.plugin.ai.model.ProviderTestAccounts.settings;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;

public class AIModelCatalogTest {
    private static final String DIRECT = "{\"data\":[{\"id\":\"model\",\"tools\":true}]}";
    private static final String FILTER = "{\"tools\":true}";
    private static final String SUPPLEMENTARY = "https://extra.example/models";
    private final AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
    private final GeminiModelDiscovery gemini = mock(GeminiModelDiscovery.class);
    private final OllamaModelDiscovery ollama = mock(OllamaModelDiscovery.class);
    private final AtomicLong now = new AtomicLong();
    private final StubHttpURLConnection.Responses responses = new StubHttpURLConnection.Responses();
    private final AIModelCatalog catalog = new AIModelCatalog(configuration, new AIModelCatalogState(now::get, 100),
        new OpenAICompatibleModelDiscovery() {
            @Override protected HttpURLConnection openConnection(URL url) {
                var response = responses.open(url);
                if (responses.connections.size() == holdRequest) {
                    started.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS))
                            throw new AssertionError("Refresh not released");
                    }
                    catch (InterruptedException ex) {
                        throw new AssertionError(ex);
                    }
                }
                return response;
            }
        }, gemini, ollama);
    private int holdRequest;
    private CountDownLatch started = new CountDownLatch(1);
    private CountDownLatch release = new CountDownLatch(1);

    private void configure(AIProviderSettings... accounts) {
        when(configuration.getConfigurations()).thenReturn(List.of(accounts));
    }

    private List<String> refresh() {
        return catalog.getAvailableModels(true).stream().map(AIModelDescriptor::getModelName).toList();
    }

    private List<String> cached() {
        return catalog.getAvailableModels(false).stream().map(AIModelDescriptor::getModelName).toList();
    }

    private static String router(String id) {
        return """
            {"data":[{"id":"%s","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]}]}"""
            .formatted(id);
    }

    @Test
    public void combinesEveryConfiguredProvider() {
        configure(settings("openai", Map.of()), settings("openrouter", Map.of()),
            settings("requesty", Map.of()), settings("custom", Map.of("key", "")));
        responses.add(DIRECT);
        responses.add(router("openai/model"));
        responses.add(router("model"));
        responses.add("{\"data\":[{\"id\":\"model\",\"api\":\"chat\",\"supports_tool_calling\":true}]}");
        responses.add(DIRECT);
        responses.add(router("model"));

        var models = catalog.getAvailableModels(true);

        assertThat(models).extracting(AIModelDescriptor::getConfigurationId)
            .containsExactly(accountId("custom"), accountId("openai"), accountId("openrouter"), accountId("requesty"));
        assertThat(models).extracting(AIModelDescriptor::getDisplayName)
            .containsExactly("Custom: model", "OpenAI: model", "OpenRouter: model", "Requesty: model");
    }

    @Test
    public void explicitProviderSkipsDiscoveryAndMetadata() {
        configure(settings("openai", Map.of("models", "gpt-explicit, second")),
            settings("gemini", Map.of("models", "gemini-explicit")),
            settings("ollama", Map.of("models", "ollama-explicit")));

        assertThat(refresh()).containsExactly("gemini-explicit", "ollama-explicit", "gpt-explicit", "second");
        assertThat(responses.connections).isEmpty();
        verifyNoInteractions(gemini, ollama);
    }

    @Test
    public void clearingTheChatAddressBlocksCachedModelsAndDiscoveryAtAnExplicitUrl() {
        String url = "https://example.org/catalog";
        configure(settings("custom", Map.of("models_address", url)));
        responses.add(DIRECT);
        responses.add(router("model"));
        assertThat(refresh()).containsExactly("model");
        assertThat(cached()).containsExactly("model");

        configure(settings("custom", Map.of("models_address", url, "service_address", "")));

        assertThat(cached()).isEmpty();
        assertThat(refresh()).isEmpty();
        assertThat(responses.connections).hasSize(2);
    }

    @Test
    public void disabledDiscoveryOffersOnlyLiteralIds() {
        configure(settings("custom", Map.of()));
        responses.add(DIRECT);
        responses.add(router("model"));
        assertThat(refresh()).containsExactly("model");
        for (String list : List.of("", "m*", "special, special, m*", "special, special")) {
            configure(settings("custom", Map.of("models", list, "discovery_disabled", "true")));
            List<String> expected = list.contains("special") ? List.of("special") : List.of();
            assertThat(cached()).isEqualTo(expected);
            assertThat(refresh()).isEqualTo(expected);
        }
        assertThat(responses.connections).hasSize(2);
        verifyNoInteractions(gemini, ollama);
    }

    @Test
    public void automaticOpenAIUsesExactDirectAndMetadataIntersection() {
        configure(settings("openai", Map.of()));
        responses.add("{\"data\":[{\"id\":\"gpt-visible\"},{\"id\":\"gpt-without-metadata\"}]}");
        responses.add(router("openai/gpt-visible"));
        assertThat(refresh()).containsExactly("gpt-visible");
    }

    @Test
    public void automaticOpenRouterAndRequestyUseNativeMetadata() {
        configure(settings("openrouter", Map.of()), settings("requesty", Map.of()));
        responses.add("""
            {"data":[{"id":"tool","supported_parameters":["tools"],"architecture":{"output_modalities":["text"]}},
                     {"id":"no-tool","supported_parameters":[],"architecture":{"output_modalities":["text"]}}]}""");
        responses.add("""
            {"data":[{"id":"chat-tool","api":"chat","supports_tool_calling":true},
                     {"id":"image","api":"image","supports_tool_calling":true}]}""");
        assertThat(refresh()).containsExactly("tool", "chat-tool");
        assertThat(responses.connections).hasSize(2);
    }

    @Test
    public void customDiscoveryDefaultsToOpenRouter() {
        for (String filter : List.of("{}", "{\"type\":\"chat\"}", "{\"type\":\"chat\",\"supports_tool_calling\":true}")) {
            configure(settings("custom", Map.of("models_address", "https://catalog.example", "discovery_match", filter)));
            responses.add("""
                {"data":[{"id":"native","type":"chat","supports_tool_calling":true},
                         {"id":"eligible","type":"chat","supports_tool_calling":true},
                         {"id":"wrong-type","type":"image"},{"id":"no-tools","type":"chat"}]}""");
            responses.add("""
                {"data":[{"id":"eligible","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]},
                         {"id":"wrong-type","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]},
                         {"id":"no-tools","architecture":{"output_modalities":["text"]},"supported_parameters":[]}]}""");

            assertThat(refresh()).isEqualTo(filter.equals("{}") ? List.of("eligible", "wrong-type") : List.of("eligible"));
            assertThat(responses.connections.get(responses.connections.size() - 1).getURL().getHost()).isEqualTo("openrouter.ai");
        }
    }

    @Test
    public void providerFailureRemovesOnlyThatProvider() {
        configure(settings("openai", Map.of()), settings("requesty", Map.of()));
        responses.fail();
        responses.add("{\"data\":[{\"id\":\"working\",\"api\":\"chat\",\"supports_tool_calling\":true}]}");
        assertThat(catalog.getAvailableModels(true)).extracting(AIModelDescriptor::getConfigurationId)
            .containsExactly(accountId("requesty"));
    }

    @Test
    public void freshCacheAvoidsRequestsAndFailedRefreshClearsSource() {
        configure(settings("openrouter", Map.of()));
        responses.add(router("first"));
        assertThat(refresh()).containsExactly("first");
        assertThat(refresh()).containsExactly("first");
        configure(settings("openrouter", Map.of("service_address", "https://changed.example")));
        responses.add(router("second"));
        assertThat(refresh()).containsExactly("second");
        now.set(101);
        responses.fail();
        assertThat(refresh()).isEmpty();
        assertThat(cached()).isEmpty();
        assertThat(responses.connections).hasSize(3);
    }

    @Test
    public void failedSupplementaryRefreshDoesNotReuseExpiredResults() {
        configure(settings("custom", Map.of()), settings("requesty", Map.of("models", "other")));
        responses.add(DIRECT);
        responses.add(router("model"));
        assertThat(refresh()).containsExactly("model", "other");

        now.set(101);
        responses.add(DIRECT);
        responses.fail();

        assertThat(refresh()).containsExactly("other");
        assertThat(cached()).containsExactly("other");
        assertThat(responses.connections).hasSize(4);
    }

    @Test
    public void changingCapabilitySettingsRechecksCachedModels() {
        configure(settings("custom", Map.of("capability_source", "discovery", "discovery_match", FILTER)));
        responses.add(DIRECT);
        assertThat(refresh()).containsExactly("model");

        configure(settings("custom", Map.of("capability_source", "discovery", "discovery_match", "{\"functions\":true}")));
        responses.add(DIRECT);
        assertThat(refresh()).isEmpty();
        assertThat(responses.connections).hasSize(2);
    }

    @Test
    public void mixedModelListCannotBypassDiscoveryChecks() {
        configure(settings("custom", Map.of("capability_source", "discovery", "discovery_match", FILTER,
            "models", "chat-*, special, missing")));
        responses.add("{\"data\":[{\"id\":\"chat-image\"},{\"id\":\"special\",\"tools\":false}]}");
        assertThat(refresh()).isEmpty();
        assertThat(responses.connections).hasSize(1);
    }

    @Test
    public void failedCapabilityChecksDoNotTriggerOpenRouterLookup() {
        configure(settings("custom", Map.of("capability_source", "discovery", "discovery_match", FILTER)));
        responses.add("{\"data\":[{\"id\":\"missing\"},{\"id\":\"no\",\"tools\":false},{\"id\":\"yes\",\"tools\":true}]}");
        assertThat(refresh()).containsExactly("yes");
        now.set(101);
        responses.fail();
        assertThat(refresh()).isEmpty();
        assertThat(responses.connections).extracting(c -> c.getURL().getHost()).containsExactly("custom.example", "custom.example");
    }

    @Test
    public void configuredSupplementaryMetadataRequiresBothCatalogsToMatch() {
        String match = "{\"%s.text\":\"yes\",\"%s.tools\":{\"contains\":\"tools\"}}";
        Map<String, String> fields = new HashMap<>(Map.of("capability_source", "supplementaryMetadata",
            "supplementary_url", SUPPLEMENTARY, "supplementary_match", match.formatted("external", "external"),
            "discovery_match", match.formatted("direct", "direct")));
        String direct = entriesFor("direct", "external");
        String external = entriesFor("external", "direct");
        configure(settings("custom", fields));
        responses.add(direct);
        responses.add(external);
        assertThat(refresh()).containsExactly("both");

        fields.remove("discovery_match");
        configure(settings("custom", fields));
        responses.add(direct);
        responses.add(external);
        assertThat(refresh()).containsExactly("both", "direct-element", "direct-field", "direct-missing", "direct-value");
    }

    private String entriesFor(String own, String other) {
        return """
            {"data":[
                {"id":"both","OWN":{"text":"yes","tools":["tools"]}},
                {"id":"OWN-only","OWN":{"text":"yes","tools":["tools"]}},
                {"id":"OWN-missing","OWN":{"text":"yes"}},
                {"id":"OWN-field","OWN":{"Text":"yes","tools":["tools"]}},
                {"id":"OWN-value","OWN":{"text":"Yes","tools":["tools"]}},
                {"id":"OWN-element","OWN":{"text":"yes","tools":["Tools"]}},
                {"id":"OTHER-missing","OWN":{"text":"yes","tools":["tools"]}},
                {"id":"OTHER-field","OWN":{"text":"yes","tools":["tools"]}},
                {"id":"OTHER-value","OWN":{"text":"yes","tools":["tools"]}},
                {"id":"OTHER-element","OWN":{"text":"yes","tools":["tools"]}}
            ]}""".replace("OWN", own).replace("OTHER", other);
    }

    @Test
    public void metadataIdMappingLeavesTheDiscoveredIdUnchanged() {
        for (String source : List.of("openrouter", "supplementaryMetadata")) {
            Map<String, String> fields = new HashMap<>(Map.of("capability_source", source, "models", "model, mo*"));
            if (source.equals("supplementaryMetadata")) {
                fields.put("supplementary_url", SUPPLEMENTARY);
                fields.put("supplementary_match", FILTER);
            }
            for (String prefix : List.of("", "openai/", "open/", "openai/mod")) {
                if (!prefix.isEmpty())
                    fields.put("model_id_prefix", prefix);
                configure(settings("custom", fields));
                responses.add(DIRECT);
                String id = prefix.isEmpty() ? "model" : "openai/model";
                responses.add(source.equals("openrouter") ? router(id)
                    : "{\"data\":[{\"id\":\"" + id + "\",\"tools\":true}]}");

                List<String> expected = prefix.isEmpty() || prefix.equals("openai/") ? List.of("model") : List.of();
                assertThat(refresh()).isEqualTo(expected);
                assertThat(cached()).isEqualTo(expected);
            }
        }
        assertThat(responses.connections).hasSize(16);
    }

    @Test
    public void differentSupplementaryHeadersKeepCatalogResultsSeparate() {
        configure(settings("custom", Map.of("supplementary_headers", "{\"X-Version\":\"1\"}")),
            settings("openai", Map.of("supplementary_headers", "{\"X-Version\":\"2\"}", "model_id_prefix", "")));
        String direct = "{\"data\":[{\"id\":\"one\"},{\"id\":\"two\"}]}";
        responses.add(direct);
        responses.add(router("one"));
        responses.add(direct);
        responses.add(router("two"));
        assertThat(refresh()).containsExactly("one", "two");
        assertThat(cached()).containsExactly("one", "two");
        assertThat(responses.connections).extracting(c -> c.getRequestHeader("X-Version"))
            .containsExactly(null, "1", null, "2");
        configure(settings("custom", Map.of("supplementary_headers", "{\"X-Version\":\"2\"}")));
        responses.add(direct);
        responses.add(router("two"));
        assertThat(refresh()).containsExactly("two");
    }

    @Test
    public void disablingCapabilityChecksIgnoresCachedAndLateExclusions() throws Exception {
        checkSourceChange("openrouter", "none");
    }

    @Test
    public void changingOnlyTheCapabilitySourceRechecksModels() throws Exception {
        checkSourceChange("openrouter", "discovery");
    }

    @Test
    public void removingSupplementaryMetadataIgnoresCachedAndLateResults() throws Exception {
        checkSourceChange("supplementaryMetadata", "discovery");
    }

    private void checkSourceChange(String original, String replacement) throws Exception {
        var checked = settings("custom", original.equals("openrouter") ? Map.of("discovery_match", FILTER)
            : Map.of("discovery_match", FILTER, "capability_source", original,
                "supplementary_url", SUPPLEMENTARY, "supplementary_match", FILTER));
        configure(checked);
        responses.add(DIRECT);
        responses.add("{\"data\":[]}");
        assertThat(refresh()).isEmpty();
        assertThat(refresh()).isEmpty();
        now.set(101);
        responses.add(DIRECT);
        responses.add("{\"data\":[]}");
        var late = holdRefresh(4);
        try {
            configure(settings("custom", Map.of("discovery_match", FILTER, "capability_source", replacement)));
            responses.add(DIRECT);
            assertThat(refresh()).containsExactly("model");
        }
        finally {
            release.countDown();
        }
        late.get(5, TimeUnit.SECONDS);
        assertThat(cached()).containsExactly("model");
        assertThat(responses.connections).hasSize(5);

        configure(checked);
        responses.add(DIRECT);
        responses.add("{\"data\":[]}");
        assertThat(refresh()).isEmpty();
        assertThat(responses.connections).hasSize(7);
    }

    @Test
    public void changingBackToTheSameSettingsRejectsTheEarlierRefresh() throws Exception {
        var original = settings("openrouter", Map.of());
        for (String change : List.of("discovery_match", "discovery_disabled")) {
            for (String response : List.of(router("old"), "invalid")) {
                configure(original);
                now.addAndGet(101);
                responses.add(response);
                var late = holdRefresh(responses.connections.size() + 1);
                try {
                    if (change.equals("discovery_match")) {
                        configure(settings("openrouter", Map.of(change, FILTER)));
                        responses.add(DIRECT);
                        assertThat(refresh()).containsExactly("model");
                    }
                    else {
                        configure(settings("openrouter", Map.of(change, "true")));
                        assertThat(refresh()).isEmpty();
                    }
                    configure(original);
                    responses.add(router("latest"));
                    assertThat(refresh()).containsExactly("latest");
                }
                finally {
                    release.countDown();
                }
                assertThat(late.get(5, TimeUnit.SECONDS)).isEmpty();
                assertThat(cached()).containsExactly("latest");
                assertThat(refresh()).containsExactly("latest");
            }
        }
    }

    private CompletableFuture<List<String>> holdRefresh(int requestNumber) throws Exception {
        started = new CountDownLatch(1);
        release = new CountDownLatch(1);
        holdRequest = requestNumber;
        var late = CompletableFuture.supplyAsync(this::refresh);
        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
        return late;
    }

    @Test
    public void disablingDiscoveryWhileWaitingForTheListPreventsALateSupplementaryRequest() throws Exception {
        configure(settings("custom", Map.of()));
        responses.add(DIRECT);
        var late = holdRefresh(1);
        try {
            configure(settings("custom", Map.of("discovery_disabled", "true")));
            assertThat(refresh()).isEmpty();
        }
        finally {
            release.countDown();
        }

        assertThat(late.get(5, TimeUnit.SECONDS)).isEmpty();
        assertThat(responses.connections).hasSize(1);
        assertThat(cached()).isEmpty();
    }
}
