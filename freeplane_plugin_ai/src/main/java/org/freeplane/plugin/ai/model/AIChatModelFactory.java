package org.freeplane.plugin.ai.model;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.googleai.GeminiThinkingConfig;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

import java.time.Duration;
import java.util.Map;
import org.freeplane.api.ai.AiTemperature;
import org.freeplane.api.ai.AiThinkingEffort;

public class AIChatModelFactory {

    public static final String DEFAULT_OPENAI_SERVICE_ADDRESS = "https://api.openai.com/v1";
    public static final String DEFAULT_OPENROUTER_SERVICE_ADDRESS = "https://openrouter.ai/api/v1";
    public static final String DEFAULT_REQUESTY_SERVICE_ADDRESS = "https://router.requesty.ai/v1";
    public static final String DEFAULT_GEMINI_SERVICE_ADDRESS =
        "https://generativelanguage.googleapis.com/v1beta";
    static final int CHAT_MODEL_MAX_RETRIES = 2;
    private static final Duration CHAT_MODEL_MAX_TIMEOUT = Duration.ofMinutes(60);

    private AIChatModelFactory() {
    }

    public static ChatModel createChatLanguageModel(AIProviderConfiguration configuration) {
        return createChatLanguageModel(configuration, null);
    }

    public static ChatModel createChatLanguageModel(AIProviderConfiguration configuration,
                                                    AIModelConfiguration requestConfiguration) {
        AIModelConfiguration modelConfiguration = effectiveModelConfiguration(configuration, requestConfiguration);
        AIModelSelection selection = modelConfiguration == null ? null : modelConfiguration.getModelSelection();
        if (selection == null) {
            throw new IllegalArgumentException("Missing model selection");
        }
        AIProviderSettings settings = configuration.getConfiguration(selection.getConfigurationId());
        if (settings == null || !settings.isConfigured())
            throw new IllegalArgumentException("Model unavailable: " + selection.getModelName());
        String modelName = selection.getModelName();
        if (settings.getChatApiFormat() == AIChatApiFormat.GEMINI) {
            GoogleAiGeminiChatModel.GoogleAiGeminiChatModelBuilder builder = GoogleAiGeminiChatModel.builder()
                .apiKey(settings.getApiKey().isEmpty() ? null : settings.getApiKey())
                .modelName(modelName)
                .maxRetries(CHAT_MODEL_MAX_RETRIES)
                .timeout(CHAT_MODEL_MAX_TIMEOUT);
            String serviceAddress = settings.getServiceAddress();
            if (serviceAddress != null && !serviceAddress.isEmpty()) {
                builder.baseUrl(serviceAddress);
            }
            applyTemperature(builder::temperature, modelConfiguration.getTemperature());
            applyGeminiThinking(builder, modelName, modelConfiguration.getThinkingEffort());
            return builder.build();
        }
        if (settings.getChatApiFormat() == AIChatApiFormat.OLLAMA) {
            OllamaChatModel.OllamaChatModelBuilder builder = OllamaChatModel.builder()
                .baseUrl(settings.getServiceAddress())
                .modelName(modelName)
                .maxRetries(CHAT_MODEL_MAX_RETRIES)
                .timeout(CHAT_MODEL_MAX_TIMEOUT);
            applyTemperature(builder::temperature, modelConfiguration.getTemperature());
            applyOllamaThinking(builder, modelConfiguration.getThinkingEffort());
            Map<String, String> requestHeaders = settings.getOllamaRequestHeaders();
            if (!requestHeaders.isEmpty()) {
                builder.customHeaders(requestHeaders);
            }
            return builder.build();
        }
        return createOpenAICompatibleChatModel(settings, modelName, modelConfiguration);
    }

    private static ChatModel createOpenAICompatibleChatModel(
        AIProviderSettings providerConfiguration,
        String modelName,
        AIModelConfiguration modelConfiguration) {
        OpenAiChatModel.OpenAiChatModelBuilder builder = OpenAiChatModel.builder()
            .baseUrl(providerConfiguration.getServiceAddress())
            .modelName(modelName)
            .maxRetries(CHAT_MODEL_MAX_RETRIES)
            .timeout(CHAT_MODEL_MAX_TIMEOUT)
            .parallelToolCalls(false);
        if (!providerConfiguration.getApiKey().isEmpty()) {
            builder.apiKey(providerConfiguration.getApiKey());
        }
        applyTemperature(builder::temperature, modelConfiguration.getTemperature());
        if (modelConfiguration.getThinkingEffort() != null) {
            builder.reasoningEffort(modelConfiguration.getThinkingEffort().toOpenAiValue());
        }
        return builder.build();
    }

    private static AIModelConfiguration effectiveModelConfiguration(AIProviderConfiguration configuration,
                                                                    AIModelConfiguration requestConfiguration) {
        AIModelConfiguration defaultConfiguration = configuration.getDefaultModelConfiguration();
        return requestConfiguration == null
            ? defaultConfiguration
            : requestConfiguration.withFallback(defaultConfiguration);
    }

    private static void applyTemperature(java.util.function.Consumer<Double> temperatureConsumer,
                                         AiTemperature temperature) {
        if (temperature != null && temperature.isNumeric()) {
            temperatureConsumer.accept(temperature.getValue());
        }
    }

    private static void applyOllamaThinking(OllamaChatModel.OllamaChatModelBuilder builder,
                                            AiThinkingEffort thinkingEffort) {
        if (thinkingEffort != null) {
            builder.think(thinkingEffort != AiThinkingEffort.NONE);
        }
    }

    private static void applyGeminiThinking(GoogleAiGeminiChatModel.GoogleAiGeminiChatModelBuilder builder,
                                            String modelName,
                                            AiThinkingEffort thinkingEffort) {
        if (thinkingEffort == AiThinkingEffort.NONE) {
            return;
        }
        if (thinkingEffort != null) {
            GeminiThinkingConfig.GeminiThinkingLevel thinkingLevel =
                GeminiThinkingEffortMapper.toThinkingLevel(thinkingEffort);
            if (thinkingLevel != null) {
                GeminiThinkingConfig thinkingConfig = GeminiThinkingConfig.builder()
                    .includeThoughts(true)
                    .thinkingLevel(thinkingLevel)
                    .build();
                builder.thinkingConfig(thinkingConfig)
                    .returnThinking(true)
                    .sendThinking(true);
            }
            return;
        }
        if (modelName != null && modelName.startsWith("gemini-3-")) {
            GeminiThinkingConfig thinkingConfig = GeminiThinkingConfig.builder()
                .includeThoughts(true)
                .build();
            builder.thinkingConfig(thinkingConfig)
                .returnThinking(true)
                .sendThinking(true);
        }
    }
}
