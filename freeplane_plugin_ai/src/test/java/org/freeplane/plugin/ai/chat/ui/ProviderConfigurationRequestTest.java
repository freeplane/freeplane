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
                    case "/models" -> protocol.equals("gemini")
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
