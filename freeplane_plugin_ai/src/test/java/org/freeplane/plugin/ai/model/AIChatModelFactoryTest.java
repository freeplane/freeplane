package org.freeplane.plugin.ai.model;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.googleai.GeminiThinkingConfig;
import dev.langchain4j.model.ollama.OllamaChatRequestParameters;
import dev.langchain4j.model.openai.OpenAiChatRequestParameters;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Map;
import java.util.function.Supplier;
import org.freeplane.api.ai.AiTemperature;
import org.freeplane.api.ai.AiThinkingEffort;
import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class AIChatModelFactoryTest {

    @Test
    public void createChatLanguageModel_setsMaxRetriesForOpenRouter() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenDefaultModelConfiguration(configuration, "openrouter", "openai/gpt-5");
        whenProvider(
            configuration,
            AIProvider.OPENROUTER,
            "https://openrouter.ai/api/v1",
            "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(fieldValue(chatModel, "maxRetries")).isEqualTo(AIChatModelFactory.CHAT_MODEL_MAX_RETRIES);
        assertThat(openAiRequestParameters(chatModel).parallelToolCalls()).isFalse();
    }

    @Test
    public void createChatLanguageModel_appliesOpenRouterTemperatureAndThinkingEffort() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("openrouter") + "|openai/gpt-5"),
            AiThinkingEffort.XHIGH,
            AiTemperature.of(0.2));
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(
            configuration,
            AIProvider.OPENROUTER,
            "https://openrouter.ai/api/v1",
            "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);
        OpenAiChatRequestParameters parameters = openAiRequestParameters(chatModel);

        assertThat(parameters.temperature()).isEqualTo(0.2);
        assertThat(parameters.reasoningEffort()).isEqualTo("xhigh");
        assertThat(parameters.parallelToolCalls()).isFalse();
    }

    @Test
    public void createChatLanguageModel_omitsOpenRouterTemperatureForModelDefault() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("openrouter") + "|openai/gpt-5"),
            AiThinkingEffort.XHIGH,
            AiTemperature.modelDefault());
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(
            configuration,
            AIProvider.OPENROUTER,
            "https://openrouter.ai/api/v1",
            "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(openAiRequestParameters(chatModel).temperature()).isNull();
    }

    @Test
    public void createChatLanguageModel_resolvesRequestConfigurationOverDefaultsByField() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration defaultConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("openrouter") + "|openai/gpt-5"),
            AiThinkingEffort.HIGH,
            AiTemperature.of(0.9));
        AIModelConfiguration requestConfiguration = AIModelConfiguration.of(
            null,
            AiThinkingEffort.NONE,
            null);
        when(configuration.getDefaultModelConfiguration()).thenReturn(defaultConfiguration);
        whenProvider(
            configuration,
            AIProvider.OPENROUTER,
            "https://openrouter.ai/api/v1",
            "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration, requestConfiguration);
        OpenAiChatRequestParameters parameters = openAiRequestParameters(chatModel);

        assertThat(parameters.temperature()).isEqualTo(0.9);
        assertThat(parameters.reasoningEffort()).isEqualTo("none");
    }

    @Test
    public void createChatLanguageModel_usesRequestModelDefaultInsteadOfFallbackTemperature() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration defaultConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("openrouter") + "|openai/gpt-5"),
            AiThinkingEffort.HIGH,
            AiTemperature.of(0.9));
        AIModelConfiguration requestConfiguration = AIModelConfiguration.of(
            null,
            null,
            AiTemperature.modelDefault());
        when(configuration.getDefaultModelConfiguration()).thenReturn(defaultConfiguration);
        whenProvider(
            configuration,
            AIProvider.OPENROUTER,
            "https://openrouter.ai/api/v1",
            "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration, requestConfiguration);

        assertThat(openAiRequestParameters(chatModel).temperature()).isNull();
    }


    @Test
    public void createsEachOpenAICompatibleProviderWithOwnConfiguration() throws Exception {
        for (AIProvider provider : java.util.List.of(AIProvider.OPENAI, AIProvider.OPENROUTER, AIProvider.REQUESTY, AIProvider.CUSTOM)) {
            AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
            String modelName = provider.getProviderName() + "-model";
            whenDefaultModelConfiguration(configuration, provider.getProviderName(), modelName);
            whenProvider(
                configuration,
                provider,
                "https://" + provider.getProviderName() + ".example/v1",
                provider == AIProvider.CUSTOM ? "" : provider.getProviderName() + "-key");

            ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

            assertThat(openAiRequestParameters(chatModel).modelName()).isEqualTo(modelName);
            assertThat(openAiRequestParameters(chatModel).parallelToolCalls()).isFalse();
            Object openAiClient = fieldValue(chatModel, "client");
            assertThat(fieldValue(openAiClient, "baseUrl"))
                .isEqualTo("https://" + provider.getProviderName() + ".example/v1");
            @SuppressWarnings("unchecked")
            Map<String, String> headers = (Map<String, String>) fieldValue(openAiClient, "defaultHeaders");
            if (provider == AIProvider.CUSTOM) {
                assertThat(headers).doesNotContainKey("Authorization");
            }
            else {
                assertThat(headers).containsEntry(
                    "Authorization",
                    "Bearer " + provider.getProviderName() + "-key");
            }
        }
    }

    @Test
    public void rejectsMissingConfiguration() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenDefaultModelConfiguration(configuration, "unknown", "model");

        org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> AIChatModelFactory.createChatLanguageModel(configuration))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Model unavailable");
    }

    @Test
    public void createChatLanguageModel_setsMaxRetriesForGemini() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenDefaultModelConfiguration(configuration, "gemini", "gemini-2.0-flash");
        whenProvider(configuration, AIProvider.GEMINI, AIChatModelFactory.DEFAULT_GEMINI_SERVICE_ADDRESS, "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(fieldValue(chatModel, "maximumRetries")).isEqualTo(AIChatModelFactory.CHAT_MODEL_MAX_RETRIES);
    }

    @Test
    public void createChatLanguageModel_appliesGeminiTemperatureAndMappedThinkingLevel() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("gemini") + "|gemini-2.5-flash"),
            AiThinkingEffort.MAX,
            AiTemperature.of(0.3));
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(configuration, AIProvider.GEMINI, AIChatModelFactory.DEFAULT_GEMINI_SERVICE_ADDRESS, "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(defaultRequestParameters(chatModel).temperature()).isEqualTo(0.3);
        GeminiThinkingConfig thinkingConfig = (GeminiThinkingConfig) fieldValue(chatModel, "thinkingConfig");
        assertThat(thinkingConfig.thinkingLevel()).isEqualTo("high");
        assertThat(thinkingConfig.includeThoughts()).isTrue();
        assertThat(fieldValue(chatModel, "returnThinking")).isEqualTo(Boolean.TRUE);
        assertThat(fieldValue(chatModel, "sendThinking")).isEqualTo(Boolean.TRUE);
    }

    @Test
    public void createChatLanguageModel_omitsGeminiTemperatureForModelDefault() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("gemini") + "|gemini-2.5-flash"),
            AiThinkingEffort.MAX,
            AiTemperature.modelDefault());
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(configuration, AIProvider.GEMINI, AIChatModelFactory.DEFAULT_GEMINI_SERVICE_ADDRESS, "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(defaultRequestParameters(chatModel).temperature()).isNull();
    }

    @Test
    public void createChatLanguageModel_omitsGeminiThinkingForExplicitNone() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("gemini") + "|gemini-3-pro-preview"),
            AiThinkingEffort.NONE,
            null);
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(configuration, AIProvider.GEMINI, AIChatModelFactory.DEFAULT_GEMINI_SERVICE_ADDRESS, "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(fieldValue(chatModel, "thinkingConfig")).isNull();
    }

    @Test
    public void createChatLanguageModel_keepsGemini3AutomaticThinkingWhenThinkingIsInherited() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenDefaultModelConfiguration(configuration, "gemini", "gemini-3-pro-preview");
        whenProvider(configuration, AIProvider.GEMINI, AIChatModelFactory.DEFAULT_GEMINI_SERVICE_ADDRESS, "test-key");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        GeminiThinkingConfig thinkingConfig = (GeminiThinkingConfig) fieldValue(chatModel, "thinkingConfig");
        assertThat(thinkingConfig).isNotNull();
        assertThat(thinkingConfig.includeThoughts()).isTrue();
    }

    @Test
    public void createChatLanguageModel_setsMaxRetriesForOllama() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenDefaultModelConfiguration(configuration, "ollama", "llama3.2");
        whenProvider(configuration, AIProvider.OLLAMA, "https://example.ollama.test", "");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(fieldValue(chatModel, "maxRetries")).isEqualTo(AIChatModelFactory.CHAT_MODEL_MAX_RETRIES);
        OllamaChatRequestParameters parameters =
            (OllamaChatRequestParameters) fieldValue(chatModel, "defaultRequestParameters");
        assertThat(parameters.think()).isNull();
    }

    @Test
    public void createChatLanguageModel_appliesOllamaTemperatureAndThinkingEnabledForExplicitThinking() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("ollama") + "|llama3.2"),
            AiThinkingEffort.HIGH,
            AiTemperature.of(0.4));
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(configuration, AIProvider.OLLAMA, "https://example.ollama.test", "");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);
        OllamaChatRequestParameters parameters =
            (OllamaChatRequestParameters) fieldValue(chatModel, "defaultRequestParameters");

        assertThat(parameters.temperature()).isEqualTo(0.4);
        assertThat(parameters.think()).isEqualTo(Boolean.TRUE);
    }

    @Test
    public void createChatLanguageModel_omitsOllamaTemperatureForModelDefault() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("ollama") + "|llama3.2"),
            AiThinkingEffort.HIGH,
            AiTemperature.modelDefault());
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(configuration, AIProvider.OLLAMA, "https://example.ollama.test", "");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);
        OllamaChatRequestParameters parameters =
            (OllamaChatRequestParameters) fieldValue(chatModel, "defaultRequestParameters");

        assertThat(parameters.temperature()).isNull();
    }

    @Test
    public void createChatLanguageModel_disablesOllamaThinkingForExplicitNone() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelConfiguration modelConfiguration = AIModelConfiguration.of(
            AIModelSelection.fromSelectionValue(accountId("ollama") + "|llama3.2"),
            AiThinkingEffort.NONE,
            null);
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
        whenProvider(configuration, AIProvider.OLLAMA, "https://example.ollama.test", "");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);
        OllamaChatRequestParameters parameters =
            (OllamaChatRequestParameters) fieldValue(chatModel, "defaultRequestParameters");

        assertThat(parameters.think()).isEqualTo(Boolean.FALSE);
    }

    @Test
    public void createChatLanguageModel_setsAuthorizationHeaderForOllamaWhenConfigured() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenDefaultModelConfiguration(configuration, "ollama", "llama3.2");
        whenProvider(configuration, AIProvider.OLLAMA, "https://example.ollama.test", "token-123");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(ollamaRequestHeaders(chatModel))
            .isEqualTo(Collections.singletonMap("Authorization", "Bearer token-123"));
    }

    @Test
    public void createChatLanguageModel_omitsAuthorizationHeaderForOllamaWhenNotConfigured() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenDefaultModelConfiguration(configuration, "ollama", "llama3.2");
        whenProvider(configuration, AIProvider.OLLAMA, "https://example.ollama.test", "");

        ChatModel chatModel = AIChatModelFactory.createChatLanguageModel(configuration);

        assertThat(ollamaRequestHeaders(chatModel)).isEqualTo(Collections.emptyMap());
    }


    private void whenProvider(AIProviderConfiguration configuration,
                                              AIProvider provider,
                                              String serviceAddress,
                                              String apiKey) {
        AIProviderSettings providerConfiguration =
            new AIProviderSettings(accountId(provider.getProviderName()), "", provider,
                serviceAddress,
                serviceAddress + "/models",
                apiKey,
                AIModelListConfiguration.parse(""));
        when(configuration.getConfiguration(accountId(provider.getProviderName())))
            .thenReturn(providerConfiguration);
    }

    private void whenDefaultModelConfiguration(AIProviderConfiguration configuration,
                                               String providerName,
                                               String modelName) {
        AIModelConfiguration modelConfiguration = AIModelConfiguration.fromSelectionValue(
            accountId(providerName) + "|" + modelName);
        when(configuration.getDefaultModelConfiguration()).thenReturn(modelConfiguration);
    }

    private OpenAiChatRequestParameters openAiRequestParameters(ChatModel chatModel) throws Exception {
        return (OpenAiChatRequestParameters) fieldValue(chatModel, "defaultRequestParameters");
    }

    private ChatRequestParameters defaultRequestParameters(ChatModel chatModel) throws Exception {
        return (ChatRequestParameters) fieldValue(chatModel, "defaultRequestParameters");
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> ollamaRequestHeaders(ChatModel chatModel) throws Exception {
        Object ollamaClient = fieldValue(chatModel, "client");
        Supplier<Map<String, String>> customHeadersSupplier =
            (Supplier<Map<String, String>>) fieldValue(ollamaClient, "customHeadersSupplier");
        return customHeadersSupplier.get();
    }

    private Object fieldValue(Object target, String fieldName) throws Exception {
        Class<?> currentClass = target.getClass();
        while (currentClass != null) {
            for (Field field : currentClass.getDeclaredFields()) {
                if (field.getName().equals(fieldName)) {
                    field.setAccessible(true);
                    return field.get(target);
                }
            }
            currentClass = currentClass.getSuperclass();
        }
        throw new NoSuchFieldException(fieldName);
    }
}
