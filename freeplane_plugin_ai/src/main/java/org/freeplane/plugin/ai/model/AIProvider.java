package org.freeplane.plugin.ai.model;

import java.util.List;
import java.util.Locale;

public enum AIProvider {
    OPENAI("OpenAI", AIChatModelFactory.DEFAULT_OPENAI_SERVICE_ADDRESS),
    OPENROUTER("OpenRouter", AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS),
    REQUESTY("Requesty", AIChatModelFactory.DEFAULT_REQUESTY_SERVICE_ADDRESS),
    CUSTOM("Custom", ""),
    GEMINI("Gemini", AIChatModelFactory.DEFAULT_GEMINI_SERVICE_ADDRESS),
    OLLAMA("Ollama", "");

    private final String displayName;
    private final String defaultAddress;

    AIProvider(String displayName, String defaultAddress) {
        this.displayName = displayName;
        this.defaultAddress = defaultAddress;
    }

    public String getProviderName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDefaultAddress() {
        return defaultAddress;
    }

    public AIChatApiFormat getDefaultChatApiFormat() {
        return switch (this) {
            case GEMINI -> AIChatApiFormat.GEMINI;
            case OLLAMA -> AIChatApiFormat.OLLAMA;
            default -> AIChatApiFormat.OPENAI;
        };
    }

    public List<String> fields() {
        return this == CUSTOM ? List.of("name", "service_address", "key", "models_address", "models")
            : List.of("name", "service_address", "key", "models");
    }

    String oldProperty(String field) {
        String suffix = this == OLLAMA && field.equals("key") ? "api_key" : field;
        return "ai_" + getProviderName() + "_" + suffix;
    }

    public static AIProvider fromProviderName(String name) {
        for (AIProvider provider : values()) {
            if (provider.getProviderName().equalsIgnoreCase(name))
                return provider;
        }
        return null;
    }
}
