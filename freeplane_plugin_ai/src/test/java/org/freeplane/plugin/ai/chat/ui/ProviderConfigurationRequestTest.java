package org.freeplane.plugin.ai.chat.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.prefix;
import static org.freeplane.plugin.ai.model.ProviderTestAccounts.localCatalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.freeplane.main.application.ProviderTestProperties;
import org.freeplane.plugin.ai.chat.request.AiRequestConfigurationResolver;
import org.freeplane.plugin.ai.chat.request.ProviderScriptRequests;
import org.freeplane.plugin.ai.model.AIChatModelFactory;
import org.freeplane.plugin.ai.model.AIModelCatalog;
import org.freeplane.plugin.ai.model.AIModelConfiguration;
import org.freeplane.plugin.ai.model.AIModelDescriptor;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.model.AIProviderJson;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class ProviderConfigurationRequestTest {
    @Rule public ProviderTestProperties app = new ProviderTestProperties();
    private final List<Service> services = new ArrayList<>();
    private Service first;
    private Service second;
    private AIModelCatalog catalog;
    private ChatModelSelector selector;

    @Before
    public void setup() throws Exception {
        app.migrate();
        first = service();
        second = service();
        catalog = localCatalog(app.configuration);
        SwingUtilities.invokeAndWait(() -> selector = new ChatModelSelector(app.configuration, catalog));
    }

    @After
    public void stopServices() {
        for (Service service : services)
            service.server.stop(0);
    }

    @Test
    public void renamedAccountSendsTheRequestOnlyToItsOwnServiceAddress() throws Exception {
        addRouter(first, "First", "first-key", "same");
        UUID selected = addRouter(second, "Second", "second-key", "same");
        select(selected);
        app.resources.setProperty(prefix(selected) + "name", "Renamed");
        SwingUtilities.invokeAndWait(() -> selector.applyModelSelectionList(catalog.getAvailableModels(false)));

        send(null);

        assertThat(first.calls).isEmpty();
        second.assertChat("Bearer second-key");
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(selected + "|same");
        assertThat(selected().getDisplayName()).isEqualTo("Renamed: same");
    }

    @Test
    public void hiddenProviderNamesKeepRequestsOnTheSelectedAccount() throws Exception {
        addRouter(first, "First", "first-key", "same");
        UUID selected = addRouter(second, "Second", "second-key", "same");
        app.resources.setProperty("ai_show_provider_name_in_model_selector", "false");
        List<AIModelDescriptor> models = catalog.getAvailableModels(false);
        SwingUtilities.invokeAndWait(() -> {
            selector.applyModelSelectionList(models);
            var combo = selector.getModelSelectionComboBox();
            assertThat(combo.getItemCount()).isEqualTo(2);
            combo.setSelectedIndex(1);
            assertThat(combo.getEditor().getItem()).isEqualTo("same");
        });

        send(null);

        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(selected + "|same");
        assertThat(first.calls).isEmpty();
        second.assertChat("Bearer second-key");
    }

    @Test
    public void deletedAccountDoesNotSendThroughAnotherAccount() throws Exception {
        addRouter(first, "First", "first-key", "same");
        UUID original = addRouter(second, "Second", "second-key", "same");
        select(original);
        app.delete(original);
        app.save();
        app.restart();

        assertThat(new AiRequestConfigurationResolver(app.configuration).resolve(null).getDetail())
            .contains("same", "unavailable");
        assertThatThrownBy(() -> send(null)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("unavailable");
        assertThat(first.calls).isEmpty();
        assertThat(second.calls).isEmpty();
    }

    @Test
    public void discoveredModelsKeepTheirOriginatingAccount() throws Exception {
        UUID one = addRouter(first, "First", "first-key", "");
        UUID two = addRouter(second, "Second", "second-key", "");
        select(one);
        send(null);
        first.assertDiscovery("/models", "Bearer first-key");
        second.assertDiscovery("/models", "Bearer second-key");
        first.assertChat("Bearer first-key");
        assertThat(second.calls).hasSize(1);

        app.resources.setProperty(prefix(two) + "name", "Renamed");
        select(two);
        assertThat(selected().getDisplayName()).isEqualTo("Renamed: same");
        send(null);
        second.assertChat("Bearer second-key");
        assertThat(first.calls).hasSize(2);
        assertThat(second.calls).hasSize(2);
    }

    @Test
    public void discoveryOnAnotherPortOmitsTheChatKey() throws Exception {
        UUID id = app.add("custom", "Custom", first.url(), "chat-key", "");
        app.resources.setProperty(prefix(id) + "models_address", second.url() + "/models");

        select(id);
        send(null);

        assertThat(second.calls).containsExactly(new Call("/models", null, ""));
        first.assertChat("Bearer chat-key");
        assertThat(first.calls).hasSize(1);

        app.resources.setProperty(prefix(id) + "capability_source", "none");
        select(id);
        assertThat(second.calls).hasSize(2).allMatch(call -> call.key == null);
    }

    @Test
    public void discoveryRedirectCannotForwardTheChatKeyToAnotherOrigin() {
        first.redirect = second.url() + "/models";
        for (String provider : List.of("openrouter", "gemini")) {
            first.protocol = second.protocol = provider;
            UUID id = app.add(provider, "Redirect", first.url(), "chat-key", "");

            catalog.getAvailableModels(true);

            first.assertDiscovery("/models", provider.equals("gemini") ? "chat-key" : "Bearer chat-key");
            assertThat(second.calls).allMatch(call -> call.key() == null);
            app.delete(id);
            first.calls.clear();
            second.calls.clear();
        }
    }

    @Test
    public void interruptedOriginChangeNeverSendsThePreviousKey() throws Exception {
        for (String provider : List.of("openrouter", "custom")) {
            for (String previousUuid : List.of("", UUID.randomUUID().toString())) {
                for (String replacement : List.of("", "new-key")) {
                    app.open(app.newFolder().toPath());
                    app.migrate();
                    UUID id = app.add(provider, "Changed", first.url(), "previous", "");
                    app.configuration.setSelectedModelValue(id + "|same");
                    if (!previousUuid.isEmpty())
                        setKeyUuids(id, previousUuid);
                    app.save();
                    var secrets = app.directory.resolve("secrets.properties");
                    byte[] previous = Files.readAllBytes(secrets);
                    app.resources.setProperty(prefix(id) + "service_address", second.url());
                    setKeyUuids(id, UUID.randomUUID().toString());
                    if (replacement.isEmpty())
                        app.resources.removeUserProperty(prefix(id) + "key");
                    else
                        app.resources.setProperty(prefix(id) + "key", replacement);
                    app.save();
                    Files.write(secrets, previous);

                    app.restart();
                    var models = localCatalog(app.configuration).getAvailableModels(true);

                    if (provider.equals("openrouter")) {
                        assertThat(models).isEmpty();
                        assertThatThrownBy(() -> send(null)).isInstanceOf(IllegalArgumentException.class);
                        assertThat(second.calls).isEmpty();
                    }
                    else {
                        assertThat(models).extracting(AIModelDescriptor::getConfigurationId).containsExactly(id);
                        send(null);
                        second.assertDiscovery("/models", null);
                        second.assertChat(null);
                        assertThat(second.calls).hasSize(2);
                    }
                    assertThat(first.calls).isEmpty();
                    second.calls.clear();
                }
            }
        }
    }

    private void setKeyUuids(UUID id, String value) {
        app.resources.setProperty(prefix(id) + "key_uuid", value);
        app.resources.setProperty(prefix(id) + "secret_key_uuid", value);
    }

    @Test
    public void accountsWithIdenticalAddressesAndKeysKeepSeparateDiscoveryResults() throws Exception {
        UUID one = addRouter(first, "First", "shared-key", "");
        UUID two = addRouter(first, "Second", "shared-key", "");

        assertThat(catalog.getAvailableModels(true)).extracting(AIModelDescriptor::getConfigurationId)
            .containsExactly(one, two);
        assertThat(catalog.getAvailableModels(false)).extracting(AIModelDescriptor::getConfigurationId)
            .containsExactly(one, two);
    }

    @Test
    public void nativeProviderAccountsUseTheirOwnAddressesAndCredentials() throws Exception {
        for (String provider : List.of("gemini", "ollama")) {
            boolean gemini = provider.equals("gemini");
            first.protocol = second.protocol = provider;
            UUID one = app.add(provider, "One", first.url(), "first-key", "");
            UUID two = app.add(provider, "Two", second.url(), gemini ? "second-key" : "", "");
            String path = gemini ? "/models" : "/api/tags";
            String keyOne = gemini ? "first-key" : "Bearer first-key";
            String keyTwo = gemini ? "second-key" : null;

            select(one);
            first.assertDiscovery(path, keyOne);
            second.assertDiscovery(path, keyTwo);
            send(null);
            first.assertChat(keyOne);
            assertThat(second.calls).noneMatch(Call::isChat);
            select(two);
            send(null);
            second.assertChat(keyTwo);
            first.assertChat(keyOne);

            app.delete(one);
            app.delete(two);
            first.calls.clear();
            second.calls.clear();
        }
    }

    @Test
    public void pendingSelectorRefreshStopsTheSupersededCapabilityLookup() throws Exception {
        UUID id = app.add("custom", "First", first.url(), "key", "same, s*");
        supplementary(id, second);
        app.configuration.setSelectedModelValue(id + "|same");
        first.release = new CountDownLatch(1);
        CountDownLatch refreshed = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            selector.setModelSelectionChangeListener(model -> refreshed.countDown());
            selector.loadInitialModelSelectionList();
        });
        try {
            assertThat(first.started.await(5, TimeUnit.SECONDS)).isTrue();
            CountDownLatch pending = new CountDownLatch(1);
            SwingUtilities.invokeAndWait(() -> {
                app.resources.setProperty(prefix(id) + "discovery_disabled", "true");
                selector.scheduleRefresh(pending::countDown);
            });
            assertThat(pending.await(5, TimeUnit.SECONDS)).isTrue();
        }
        finally {
            first.release.countDown();
        }
        assertThat(refreshed.await(5, TimeUnit.SECONDS)).isTrue();
        SwingUtilities.invokeAndWait(() -> assertThat(selected().getSelectionValue()).isEqualTo(id + "|same"));
        assertThat(first.calls).containsExactly(new Call("/models", "Bearer key", ""));
        assertThat(second.calls).isEmpty();
    }

    @Test
    public void oldDiscoveryResultDoesNotRestoreADeletedAccount() throws Exception {
        UUID deleted = addRouter(first, "First", "first-key", "");
        app.configuration.setSelectedModelValue(deleted + "|same");
        first.release = new CountDownLatch(1);
        CountDownLatch refreshed = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            selector.setModelSelectionChangeListener(model -> refreshed.countDown());
            selector.loadInitialModelSelectionList();
        });
        try {
            assertThat(first.started.await(5, TimeUnit.SECONDS)).isTrue();
            SwingUtilities.invokeAndWait(() -> {
                app.delete(deleted);
                addRouter(second, "First", "second-key", "same");
                selector.scheduleRefresh(() -> {});
            });
            SwingUtilities.invokeAndWait(() -> {});
        }
        finally {
            first.release.countDown();
        }
        assertThat(refreshed.await(5, TimeUnit.SECONDS)).isTrue();
        SwingUtilities.invokeAndWait(() -> {
            assertThat(selected().isUnavailable()).isTrue();
            assertThat(selected().getDisplayName()).contains("same", "unavailable").doesNotContain(deleted.toString());
            assertThat(selector.hasAvailableModelSelection(deleted + "|same")).isFalse();
            assertThat(selector.getModelSelectionComboBox().getItemCount()).isEqualTo(2);
        });
    }

    @Test
    public void scriptSelectsByProviderNameOrConfigurationUuidString() {
        UUID one = addRouter(first, "First", "first-key", "same");
        script("openrouter");
        first.assertChat("Bearer first-key");
        first.calls.clear();
        script(one.toString());
        first.assertChat("Bearer first-key");
        assertThat(second.calls).isEmpty();
    }

    @Test
    public void scriptPrefersDisplayNameToBuiltInProviderIdentifier() {
        UUID one = addRouter(first, "First", "first-key", "same");
        app.add("custom", "openrouter", second.url(), "second-key", "same");
        script("openrouter");
        second.assertChat("Bearer second-key");
        assertThat(first.calls).isEmpty();
        script(one.toString());
        first.assertChat("Bearer first-key");
        assertThat(second.calls).hasSize(1);
    }

    @Test
    public void missingUuidDoesNotSelectAnAccountNamedAfterIt() {
        UUID missing = UUID.randomUUID();
        addRouter(first, missing.toString(), "first-key", "same");
        AIModelConfiguration request = new ProviderScriptRequests(app.configuration).ask(missing.toString(), "same");

        assertThatThrownBy(() -> send(request)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("unavailable");
        assertThat(first.calls).isEmpty();
    }

    @Test
    public void scriptUsesFirstMatchInPreferencesOrder() {
        UUID one = addRouter(first, "Shared", "first-key", "same");
        UUID two = addRouter(second, "Shared", "second-key", "same");
        script("Shared");
        first.assertChat("Bearer first-key");
        assertThat(second.calls).isEmpty();
        app.resources.setProperty(AIProviderConfiguration.IDS, two + "," + one);
        script("openrouter");
        second.assertChat("Bearer second-key");
        assertThat(first.calls).hasSize(1);
    }


    @Test
    public void sharedChatFormatPreservesProviderLookupAndRouting() throws Exception {
        for (String provider : List.of("openai", "openrouter", "requesty", "custom")) {
            Service service = service();
            UUID id = app.add(provider, "Name " + provider, service.url(), provider + "-key", "same");
            var request = new ProviderScriptRequests(app.configuration).ask(provider, "same");

            assertThat(request.getModelSelection().getConfigurationId()).isEqualTo(id);
            send(request);

            service.assertChat("Bearer " + provider + "-key");
            assertThat(services).filteredOn(other -> !other.calls.isEmpty()).containsExactly(service);
            service.calls.clear();
        }
    }

    @Test
    public void missingRequiredKeyBlocksModelsDiscoveryAndChat() throws Exception {
        for (String provider : List.of("openrouter", "gemini", "ollama")) {
            Service service = service();
            service.protocol = provider;
            UUID id = app.add(provider, "Test", service.url(), " ", "same");
            String prefix = prefix(id);
            app.resources.setProperty(prefix + "api_key_required", "true");
            app.configuration.setSelectedModelValue(id + "|same");

            assertThat(catalog.getAvailableModels(true)).isEmpty();
            app.resources.setProperty(prefix + "models", "");
            assertThat(catalog.getAvailableModels(true)).isEmpty();
            assertThatThrownBy(() -> send(null)).isInstanceOf(IllegalArgumentException.class);
            assertThat(service.calls).isEmpty();

            String key = provider.equals("gemini") ? "secret" : "Bearer secret";
            String path = provider.equals("ollama") ? "/api/tags" : "/models";
            app.resources.setProperty(prefix + "key", "secret");
            select(id);
            send(null);
            service.assertDiscovery(path, key);
            service.assertChat(key);

            service.calls.clear();
            app.resources.setProperty(prefix + "api_key_required", "false");
            app.resources.setProperty(prefix + "models_address", service.url() + path + "?optional=true");
            select(id);
            send(null);
            service.assertDiscovery(path, key);
            service.assertChat(key);

            service.calls.clear();
            service.headers.clear();
            service.queries.clear();
            app.resources.removeUserProperty(prefix + "key");
            select(id);
            send(null);
            service.assertDiscovery(path, null);
            service.assertChat(null);
            assertThat(service.headers).allSatisfy(headers -> {
                assertThat(headers.getFirst("Authorization")).isNull();
                assertThat(headers.getFirst("x-goog-api-key")).isNull();
            });
            assertThat(service.queries).noneMatch(query -> query.contains("key="));
            app.resources.setProperty(prefix + "api_key_required", "true");
            assertThat(catalog.getAvailableModels(false)).isEmpty();
            app.delete(id);
        }
    }

    @Test
    public void existingCustomConfigurationDiscoversOnlyForNonliteralOrEmptyLists() throws Exception {
        UUID id = app.add("custom", "Existing", first.url(), "", "literal");
        app.resources.setProperty(prefix(id) + "models_address", second.url() + "/models");
        second.models = """
            {"data":[{"id":"same","supported_parameters":[]},{"id":"extra","supports_tool_calling":false},
                     {"id":"missing"}]}""";
        app.save();
        app.restart();
        List<java.net.URL> external = new ArrayList<>();
        catalog = localCatalog(app.configuration, external);
        assertThat(modelIds()).containsExactly("literal");
        assertThat(second.calls).isEmpty();
        assertThat(external).isEmpty();
        for (String list : List.of("", "s*", "extra, s*", "missing, oth*")) {
            app.resources.setProperty(prefix(id) + "models", list);
            app.save();
            app.restart();
            catalog = localCatalog(app.configuration, external);
            assertThat(modelIds()).isEqualTo(list.startsWith("missing") ? List.of() : List.of("same"));
            assertThat(app.resources.getProperty(prefix(id) + "models")).isEqualTo(list);
        }
        assertThat(first.calls).isEmpty();
        assertThat(second.calls).hasSize(4);
        assertThat(external).hasSize(4).extracting(java.net.URL::getHost).containsOnly("openrouter.ai");
    }

    @Test
    public void editingOpenRouterSettingsUsesOnlyTheDisplayedCatalog() {
        List<java.net.URL> external = new ArrayList<>();
        catalog = localCatalog(app.configuration, external);
        UUID id = app.add("custom", "Custom", first.url(), "secret", "");
        app.resources.setProperty(prefix(id) + "supplementary_url", second.url() + "/lookup");
        app.resources.setProperty(prefix(id) + "supplementary_match", "{\"allowed\":true}");
        app.resources.setProperty(prefix(id) + "supplementary_headers", "{\"X-Catalog\":\"test\"}");
        second.lookup = "{\"data\":[{\"id\":\"same\",\"allowed\":true}]}";

        assertThat(modelIds()).containsExactly("same");
        assertThat(second.calls).containsExactly(new Call("/lookup", null, ""));
        assertThat(second.headers.get(0).getFirst("X-Catalog")).isEqualTo("test");
        assertThat(second.headers.get(0).getFirst("X-Title")).isNull();
        first.assertDiscovery("/models", "Bearer secret");

        app.resources.setProperty(prefix(id) + "supplementary_match", "{\"allowed\":false}");
        assertThat(modelIds()).isEmpty();
        app.resources.setProperty(prefix(id) + "supplementary_url", "");
        assertThat(modelIds()).isEmpty();
        assertThat(second.calls).hasSize(2);
        assertThat(external).isEmpty();
    }

    private List<String> modelIds() {
        return catalog.getAvailableModels(true).stream().map(AIModelDescriptor::getModelName).toList();
    }

    private void supplementary(UUID id, Service service) {
        app.resources.setProperty(prefix(id) + "capability_source", "supplementaryMetadata");
        app.resources.setProperty(prefix(id) + "supplementary_url", service.url() + "/lookup");
        app.resources.setProperty(prefix(id) + "supplementary_match", "{\"text\":true,\"tools\":true}");
    }

    @Test
    public void eachCatalogReceivesOnlyItsOwnHeaders() {
        UUID id = app.add("custom", "Custom", first.url(), "secret", "");
        for (Service lookup : List.of(first, second)) {
            supplementary(id, lookup);
            for (String omitted : List.of("neither", "discovery", "supplementary")) {
                first.headers.clear();
                second.headers.clear();
                boolean listHeaders = !omitted.equals("discovery");
                boolean extraHeaders = !omitted.equals("supplementary");
                app.resources.setProperty(prefix(id) + "discovery_headers",
                    listHeaders ? "{\"X-Version\":\"2\",\"X-List\":\"yes\"}" : "{}");
                app.resources.setProperty(prefix(id) + "supplementary_headers",
                    extraHeaders ? "{\"X-Version\":\"1\",\"X-Extra\":\"yes\"}" : "{}");

                assertThat(modelIds()).containsExactly("same");
                send(AIModelConfiguration.fromSelectionValue(id + "|same"));

                var list = first.headers.get(0);
                var extra = lookup.headers.get(lookup == first ? 1 : 0);
                var chat = first.headers.get(first.headers.size() - 1);
                assertThat(list.getFirst("X-Version")).isEqualTo(listHeaders ? "2" : null);
                assertThat(list.getFirst("X-List")).isEqualTo(listHeaders ? "yes" : null);
                assertThat(list.getFirst("X-Extra")).isNull();
                assertThat(extra.getFirst("X-Version")).isEqualTo(extraHeaders ? "1" : null);
                assertThat(extra.getFirst("X-Extra")).isEqualTo(extraHeaders ? "yes" : null);
                assertThat(extra.getFirst("X-List")).isNull();
                assertThat(extra.getFirst("Authorization")).isEqualTo(lookup == first ? "Bearer secret" : null);
                for (String name : List.of("X-Version", "X-List", "X-Extra"))
                    assertThat(chat.getFirst(name)).isNull();
            }
        }
    }

    private void updateFromJson(UUID id, String json) throws Exception {
        var settings = AIProviderJson.parse(json).update(id, app.configuration.savedProperties());
        for (String field : AIProviderConfiguration.FIELDS) {
            String name = prefix(id) + field;
            if (settings.containsKey(name))
                app.resources.setProperty(name, settings.get(name));
            else
                app.resources.removeUserProperty(name);
        }
    }

    @Test
    public void providerLookupUsesTheUpdatedChatFormat() throws Exception {
        UUID id = addRouter(first, "Work", "", "same");
        second.protocol = "gemini";
        updateFromJson(id, """
            {"chatApiFormat":"gemini","serviceAddress":"%s","apiKeyRequired":false}""".formatted(second.url()));
        app.resources.setProperty(prefix(id) + "key", "local");

        var request = new ProviderScriptRequests(app.configuration).ask("openrouter", "same");
        assertThat(request.getModelSelection().getSelectionValue()).isEqualTo(id + "|same");
        send(request);

        second.assertChat("local");
        assertThat(first.calls).isEmpty();
    }

    @Test
    public void supplementaryLookupKeepsTheChatKeyAtTheChatService() throws Exception {
        UUID id = app.add("custom", "Custom", first.url(), "secret", "gpt-*");
        supplementary(id, second);
        app.resources.setProperty(prefix(id) + "model_id_prefix", "openai/");
        first.models = "{\"data\":[{\"id\":\"gpt-example\"}]}";
        second.lookup = "{\"data\":[{\"id\":\"openai/gpt-example\",\"text\":true,\"tools\":true}]}";
        assertSupplementaryRequests(id);
        for (String choice : List.of("\"capabilitySource\":\"supplementaryMetadata\",", "")) {
            first.calls.clear();
            second.calls.clear();
            updateFromJson(id, """
                {"chatApiFormat":"openai","serviceAddress":"%s","modelDiscovery":{
                  "url":"%s/models","modelIdPrefix":"openai/",%s
                  "supplementaryMetadata":{"url":"%s/lookup","match":{"text":true,"tools":true}}
                }}""".formatted(first.url(), first.url(), choice, second.url()));
            assertSupplementaryRequests(id);
        }
        first.calls.clear();
        second.calls.clear();
        first.protocol = "ollama";
        second.lookup = """
            {"data":[{"id":"same","tools":true}]}""";
        updateFromJson(id, """
            {"chatApiFormat":"ollama","serviceAddress":"%s","models":[],"modelDiscovery":{
              "url":"%s/api/tags","supplementaryMetadata":{"url":"%s/lookup","match":{"tools":true}}
            }}""".formatted(first.url(), first.url(), second.url()));
        assertThat(modelIds()).containsExactly("same");
        assertThat(first.calls).containsExactly(new Call("/api/tags", "Bearer secret", ""));
        assertThat(second.calls).containsExactly(new Call("/lookup", null, ""));
    }

    private void assertSupplementaryRequests(UUID id) {
        List<java.net.URL> external = new ArrayList<>();
        catalog = localCatalog(app.configuration, external);

        assertThat(catalog.getAvailableModels(true)).extracting(AIModelDescriptor::getSelectionValue)
            .containsExactly(id + "|gpt-example");
        var request = new ProviderScriptRequests(app.configuration).ask("custom", "gpt-example");
        assertThat(request.getModelSelection().getSelectionValue()).isEqualTo(id + "|gpt-example");
        send(request);

        assertThat(first.calls).containsExactly(new Call("/models", "Bearer secret", ""),
            new Call("/chat/completions", "Bearer secret", "gpt-example"));
        assertThat(second.calls).containsExactly(new Call("/lookup", null, ""));
        assertThat(external).isEmpty();
    }

    @Test
    public void removingGeminiSupplementaryMetadataStopsCatalogRequests() throws Exception {
        first.protocol = "gemini";
        first.nextPage = """
            {"models":[{"name":"models/second","supportedGenerationMethods":["generateContent"]}]}""";
        first.models = """
            {"models":[{"name":"models/same","supportedGenerationMethods":["generateContent"]}],"nextPageToken":"two"}""";
        second.lookup = "{\"data\":[{\"id\":\"google/same\",\"text\":true,\"tools\":true}]}";
        UUID id = app.add("gemini", "Gemini", first.url(), "secret", "");
        supplementary(id, second);

        select(id);
        assertThat(modelIds()).containsExactly("same");
        assertThat(first.calls).containsExactly(new Call("/models", "secret", ""), new Call("/models", "secret", ""));
        assertThat(second.calls).containsExactly(new Call("/lookup", null, ""));
        assertThat(second.headers.get(0).getFirst("x-goog-api-key")).isNull();

        app.resources.setProperty(prefix(id) + "capability_source", "discovery");
        assertThat(modelIds()).containsExactly("same", "second");
        send(null);
        first.assertChat("secret");
        assertThat(first.calls).hasSize(5);
        assertThat(second.calls).hasSize(1);
    }

    private UUID addRouter(Service service, String name, String key, String models) {
        return app.add("openrouter", name, service.url(), key, models);
    }

    private void script(String input) {
        AIModelConfiguration configuration = new ProviderScriptRequests(app.configuration).ask(input, "same");
        assertThat(configuration).isNotNull();
        assertThat(new AiRequestConfigurationResolver(app.configuration)
            .resolve(configuration.getModelSelection().getSelectionValue())).isNull();
        send(configuration);
    }

    private void select(UUID id) throws Exception {
        List<AIModelDescriptor> models = catalog.getAvailableModels(true);
        assertThat(models).extracting(AIModelDescriptor::getConfigurationId).contains(id);
        SwingUtilities.invokeAndWait(() -> {
            selector.applyModelSelectionList(models);
            selector.getModelSelectionComboBox().setSelectedItem(models.stream()
                .filter(model -> model.getConfigurationId().equals(id)).findFirst().orElseThrow());
        });
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(id + "|same");
    }

    private AIModelDescriptor selected() {
        return (AIModelDescriptor) selector.getModelSelectionComboBox().getSelectedItem();
    }

    private void send(AIModelConfiguration request) {
        AIChatModelFactory.createChatLanguageModel(app.configuration, request).chat("Test");
    }

    private Service service() throws IOException {
        Service service = new Service();
        services.add(service);
        return service;
    }

    private record Call(String path, String key, String model) {
        boolean isChat() {
            return path.endsWith("/chat/completions") || path.endsWith("/api/chat") || path.endsWith(":generateContent");
        }
    }

    private static class Service {
        private final HttpServer server;
        private final List<Call> calls = new CopyOnWriteArrayList<>();
        private final CountDownLatch started = new CountDownLatch(1);
        private volatile CountDownLatch release = new CountDownLatch(0);
        private volatile String protocol = "openrouter";
        private volatile String redirect;
        private volatile String models;
        private volatile String nextPage;
        private volatile String lookup = "{\"data\":[{\"id\":\"same\",\"text\":true,\"tools\":true}]}";
        private final List<com.sun.net.httpserver.Headers> headers = new CopyOnWriteArrayList<>();
        private final List<String> queries = new CopyOnWriteArrayList<>();

        Service() throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", this::respond);
            server.start();
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        void assertDiscovery(String path, String key) {
            assertThat(calls.get(0)).isEqualTo(new Call(path, key, ""));
            if (protocol.equals("ollama"))
                assertThat(calls.get(1)).isEqualTo(new Call("/api/show", key, "same"));
        }

        void assertChat(String key) {
            String path = switch (protocol) {
                case "gemini" -> "/models/same:generateContent";
                case "ollama" -> "/api/chat";
                default -> "/chat/completions";
            };
            assertThat(calls).filteredOn(Call::isChat).containsExactly(new Call(path, key, "same"));
        }

        private void respond(HttpExchange exchange) throws IOException {
            try (exchange) {
                String path = exchange.getRequestURI().getPath();
                String key = exchange.getRequestHeaders().getFirst(protocol.equals("gemini")
                    ? "x-goog-api-key" : "Authorization");
                String query = exchange.getRequestURI().getQuery();
                if (protocol.equals("gemini") && key == null && query != null && query.startsWith("key="))
                    key = query.substring(4);
                String model = exchange.getRequestMethod().equals("GET") ? ""
                    : path.endsWith(":generateContent") ? path.substring(8, path.indexOf(':'))
                    : new ObjectMapper().readTree(exchange.getRequestBody()).path("model").asText();
                headers.add(exchange.getRequestHeaders());
                queries.add(query == null ? "" : query);
                calls.add(new Call(path, key, model));
                started.countDown();
                if (redirect != null) {
                    exchange.getResponseHeaders().set("Location", redirect);
                    exchange.sendResponseHeaders(302, -1);
                    return;
                }
                try {
                    release.await(8, TimeUnit.SECONDS);
                }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
                String response = switch (path) {
                    case "/lookup" -> lookup;
                    case "/models" -> nextPage != null && query != null && query.contains("pageToken=") ? nextPage
                        : models != null ? models : protocol.equals("gemini")
                        ? "{\"models\":[{\"name\":\"models/same\",\"supportedGenerationMethods\":[\"generateContent\"]}]}"
                        : "{\"data\":[{\"id\":\"same\",\"supported_parameters\":[\"tools\"],\"architecture\":{\"output_modalities\":[\"text\"]}}]}";
                    case "/api/tags" -> "{\"models\":[{\"name\":\"same\"}]}";
                    case "/api/show" -> "{\"capabilities\":[\"completion\",\"tools\"]}";
                    case "/api/chat" -> "{\"model\":\"same\",\"message\":{\"role\":\"assistant\",\"content\":\"ok\"},\"done\":true}";
                    case "/models/same:generateContent" -> "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"ok\"}]},\"finishReason\":\"STOP\"}],\"usageMetadata\":{\"promptTokenCount\":1,\"candidatesTokenCount\":1,\"totalTokenCount\":2}}";
                    default -> "{\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"ok\"},\"finish_reason\":\"stop\"}]}";
                };
                byte[] data = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, data.length);
                exchange.getResponseBody().write(data);
            }
        }
    }
}
