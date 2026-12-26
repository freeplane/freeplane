package org.freeplane.plugin.ai.model;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;

import java.util.List;
import java.util.Map;
import org.freeplane.api.ai.AiTemperature;
import org.freeplane.api.ai.AiThinkingEffort;
import org.freeplane.core.resources.ResourceController;
import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class AIProviderConfigurationTest {
    @Test
    public void returnsIndependentConfiguredProviders() {
        ResourceController resources = mock(ResourceController.class);
        configureIds(resources, "openai", "openrouter", "requesty", "custom");
        configureProvider(resources, "openai", "https://openai.example/v1", "openai-key", "openai-model");
        configureProvider(resources, "openrouter", "https://openrouter.example/v1", "router-key", "router/model");
        configureProvider(resources, "requesty", "https://requesty.example/v1", "requesty-key", "requesty/model");
        configureProvider(resources, "custom", "https://custom.example/v1", "custom-key", "custom-model");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("custom")) + "models_address"))
            .thenReturn("https://catalog.custom.example/models");
        AIProviderConfiguration configuration = configurationWith(resources);

        List<AIProviderSettings> providers =
            configuration.getConfigurations();

        assertThat(providers).extracting(provider -> provider.getProvider().getProviderName())
            .containsExactly("openai", "openrouter", "requesty", "custom");
        assertThat(providers).extracting(AIProviderSettings::getApiKey)
            .containsExactly("openai-key", "router-key", "requesty-key", "custom-key");
        assertThat(providers).extracting(AIProviderSettings::getModelsAddress)
            .containsExactly(
                "https://openai.example/v1/models",
                "https://openrouter.example/v1/models",
                "https://requesty.example/v1/models",
                "https://catalog.custom.example/models");
        assertThat(providers).extracting(provider ->
            provider.getModelListConfiguration().getLiteralModelNames().get(0))
            .containsExactly("openai-model", "router/model", "requesty/model", "custom-model");
        assertThat(providers).allMatch(AIProviderSettings::isConfigured);
    }

    @Test
    public void onlyAnAbsentServiceAddressUsesThePredefinedDefault() {
        ResourceController resources = mock(ResourceController.class);
        configureIds(resources, "openrouter");
        var id = accountId("openrouter");
        String prefix = AIProviderConfiguration.prefix(id);
        when(resources.getProperty(prefix + "key")).thenReturn("key");
        when(resources.getProperty(prefix + "service_address")).thenReturn(null, "", "   ");
        AIProviderConfiguration configuration = configurationWith(resources);

        AIProviderSettings inherited = configuration.getConfiguration(id);
        assertThat(inherited.getServiceAddress()).isEqualTo(AIProvider.OPENROUTER.getDefaultAddress());
        assertThat(inherited.isConfigured()).isTrue();
        for (AIProviderSettings cleared : List.of(configuration.getConfiguration(id), configuration.getConfiguration(id))) {
            assertThat(cleared.getServiceAddress()).isEmpty();
            assertThat(cleared.getModelsAddress()).isEmpty();
            assertThat(cleared.isConfigured()).isFalse();
        }
    }

    @Test
    public void providerActivationUsesItsOwnRequiredField() {
        ResourceController resources = mock(ResourceController.class);
        configureIds(resources, "openai", "openrouter", "requesty", "custom", "gemini", "ollama");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("openai")) + "key")).thenReturn(" ");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("openrouter")) + "key")).thenReturn("router-key");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("requesty")) + "key")).thenReturn(null);
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("custom")) + "service_address")).thenReturn("https://custom.example/v1");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("custom")) + "key")).thenReturn("");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("gemini")) + "key")).thenReturn("gemini-key");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("ollama")) + "service_address")).thenReturn("https://ollama.example");
        AIProviderConfiguration configuration = configurationWith(resources);

        List<AIProviderSettings> providers =
            configuration.getConfigurations();

        assertThat(providers.get(0).isConfigured()).isFalse();
        assertThat(providers.get(1).isConfigured()).isTrue();
        assertThat(providers.get(2).isConfigured()).isFalse();
        assertThat(providers.get(3).isConfigured()).isTrue();
        assertThat(providers.get(4).isConfigured()).isTrue();
        assertThat(providers.get(5).isConfigured()).isTrue();
        assertThat(configuration.hasConfiguredProvider()).isTrue();
    }

    @Test
    public void getOllamaRequestHeadersReturnsAuthorizationHeaderOnlyForConfiguredApiKey() {
        ResourceController resources = mock(ResourceController.class);
        configureIds(resources, "ollama");
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId("ollama")) + "key")).thenReturn("  token-123  ", "  ");
        AIProviderConfiguration configuration = configurationWith(resources);

        Map<String, String> configuredHeaders = configuration.getConfiguration(accountId("ollama")).getOllamaRequestHeaders();
        Map<String, String> blankHeaders = configuration.getConfiguration(accountId("ollama")).getOllamaRequestHeaders();

        assertThat(configuredHeaders).containsEntry("Authorization", "Bearer token-123");
        assertThat(blankHeaders).isEmpty();
    }

    @Test
    public void getSelectedModelValueReturnsStoredSelectedModel() {
        ResourceController resources = mock(ResourceController.class);
        when(resources.getProperty("ai_selected_model")).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        AIProviderConfiguration configuration = configurationWith(resources);

        assertThat(configuration.getSelectedModelValue()).isEqualTo(accountId("gemini") + "|gemini-2.5-flash");
    }

    @Test
    public void getDefaultModelConfigurationParsesStoredModelThinkingAndTemperature() {
        ResourceController resources = mock(ResourceController.class);
        when(resources.getProperty("ai_selected_model")).thenReturn(accountId("openrouter") + "|openai/gpt-5");
        when(resources.getProperty("ai_thinking_effort")).thenReturn(" XHIGH ");
        when(resources.getProperty("ai_temperature")).thenReturn(" 0.25 ");
        AIProviderConfiguration configuration = configurationWith(resources);

        AIModelConfiguration modelConfiguration = configuration.getDefaultModelConfiguration();

        assertThat(modelConfiguration.getModelSelection())
            .isEqualTo(AIModelSelection.fromSelectionValue(accountId("openrouter") + "|openai/gpt-5"));
        assertThat(modelConfiguration.getThinkingEffort()).isEqualTo(AiThinkingEffort.XHIGH);
        assertThat(modelConfiguration.getTemperature()).isEqualTo(AiTemperature.of(0.25));
    }

    @Test
    public void writesThinkingEffortAndTemperaturePreferences() {
        ResourceController resources = mock(ResourceController.class);
        AIProviderConfiguration configuration = configurationWith(resources);

        configuration.setThinkingEffortValue(AiThinkingEffort.LOW);
        configuration.setThinkingEffortValue(null);
        configuration.setTemperatureValue(AiTemperature.of(0.2));
        configuration.setTemperatureValue(AiTemperature.modelDefault());

        verify(resources).setProperty("ai_thinking_effort", "LOW");
        verify(resources).setProperty("ai_thinking_effort", "MEDIUM");
        verify(resources).setProperty("ai_temperature", "0.2");
        verify(resources).setProperty("ai_temperature", "model_default");
    }

    private void configureIds(ResourceController resources, String... providers) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String provider : providers) {
            ids.add(accountId(provider).toString());
            when(resources.getProperty(AIProviderConfiguration.prefix(accountId(provider)) + "provider"))
                .thenReturn(provider);
        }
        when(resources.getProperty(AIProviderConfiguration.IDS)).thenReturn(String.join(",", ids));
    }

    private void configureProvider(ResourceController resources,
                                   String provider,
                                   String serviceAddress,
                                   String key,
                                   String models) {
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId(provider)) + "service_address")).thenReturn(serviceAddress);
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId(provider)) + "key")).thenReturn(key);
        when(resources.getProperty(AIProviderConfiguration.prefix(accountId(provider)) + "models")).thenReturn(models);
    }

    private AIProviderConfiguration configurationWith(ResourceController resourceController) {
        return new AIProviderConfiguration(resourceController);
    }

    @Test
    public void missingApiKeyRequiredKeepsLegacyProviderDefaults() {
        for (AIProvider provider : AIProvider.values()) {
            String name = provider.getProviderName();
            boolean optional = List.of("custom", "ollama").contains(name);
            var upgraded = ProviderTestAccounts.settings(name, Map.of("key", ""));
            assertThat(upgraded.isConfigured()).as(name).isEqualTo(optional);
            var changed = ProviderTestAccounts.settings(name, Map.of("key", "", "api_key_required", Boolean.toString(optional)));
            assertThat(changed.isConfigured()).as(name).isEqualTo(!optional);
            assertThat(ProviderTestAccounts.settings(name, Map.of("service_address", " ", "api_key_required", "false"))
                .isConfigured()).isFalse();
        }
    }

    @Test
    public void predefinedConfigurationsChooseTheirCapabilitySources() {
        Map.of("openai", "openrouter", "gemini", "openrouter", "custom", "openrouter",
            "openrouter", "discovery", "requesty", "discovery", "ollama", "ollama").forEach((provider, source) -> {
                var defaults = ProviderTestAccounts.settings(provider, Map.of());
                var edited = ProviderTestAccounts.settings(provider, Map.of("discovery_match", "{\"tools\":true}"));
                assertThat(defaults.getDiscovery().capabilitySource().value()).as(provider).isEqualTo(source);
                assertThat(edited.getDiscovery().capabilitySource().value()).as(provider).isEqualTo(source);
            });
    }

    @Test
    public void catalogSettingsRejectInvalidConditionsAndHeaders() {
        for (String catalog : List.of("discovery", "supplementary")) {
            String match = catalog + "_match";
            for (String path : List.of(".x", "x.", "a..b", "a. .b"))
                reject(match, "{\"" + path + "\":true}", path);
            for (String comparison : List.of("null", "1", "[]", "{}", "{\"contains\":5}",
                    "{\"contains\":true,\"extra\":false}", "true,\"x\":false"))
                reject(match, "{\"x\":" + comparison + "}", "x");
            String headers = catalog + "_headers";
            for (String name : List.of("Bad Name", "X:Name", "AUTHORIZATION", "Proxy-Authorization",
                    "x-Goog-API-key", "Cookie", "HOST", "Content-length", "Transfer-Encoding", "Connection"))
                reject(headers, "{\"" + name + "\":\"private-value\"}", name);
            for (String value : List.of("2", "false", "null", "\"private-value\\r\"", "\"private-value\\n2\"",
                    "\"private-value\",\"X\": \"2\"", "\"private-value\",\"x\": \"2\""))
                reject(headers, "{\"X\":" + value + "}", value.contains("\"x\"") ? "x" : "X");
        }
        var settings = ProviderTestAccounts.settings("custom", Map.of(
            "discovery_headers", "{\"X\":\"2\"}", "supplementary_headers", "{\"X\":\"1\"}")).getDiscovery();
        assertThat(settings.discovery().headers()).containsEntry("X", "2");
        assertThat(settings.supplementaryMetadata().headers()).containsEntry("X", "1");
    }

    private void reject(String field, String json, String name) {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> ProviderTestAccounts.settings("custom", Map.of(field, json)))
            .isInstanceOf(IllegalArgumentException.class).hasMessage(field + ": " + name)
            .hasMessageNotContaining("private-value");
    }
}
