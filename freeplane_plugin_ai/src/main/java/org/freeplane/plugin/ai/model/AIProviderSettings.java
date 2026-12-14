package org.freeplane.plugin.ai.model;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class AIProviderSettings {
    private final UUID configurationId;
    private final String displayName;
    private final AIProvider provider;
    private final AIChatApiFormat chatApiFormat;
    private final String serviceAddress;
    private final AIModelDiscoverySettings discovery;
    private final boolean apiKeyRequired;
    private final String apiKey;
    private final AIModelListConfiguration modelListConfiguration;

    public AIProviderSettings(UUID configurationId, String displayName, AIProvider provider,
                              AIChatApiFormat chatApiFormat, String serviceAddress, AIModelDiscoverySettings discovery,
                              String apiKey, boolean apiKeyRequired,
                              AIModelListConfiguration modelListConfiguration) {
        this.configurationId = Objects.requireNonNull(configurationId);
        this.provider = Objects.requireNonNull(provider);
        this.chatApiFormat = Objects.requireNonNull(chatApiFormat);
        this.displayName = displayName.isBlank() ? provider.getDisplayName() : displayName.trim();
        this.serviceAddress = serviceAddress.strip();
        this.discovery = discovery;
        this.apiKeyRequired = apiKeyRequired;
        this.apiKey = apiKey.strip();
        this.modelListConfiguration = Objects.requireNonNull(modelListConfiguration);
    }

    public UUID getConfigurationId() {
        return configurationId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public AIProvider getProvider() {
        return provider;
    }

    public String getServiceAddress() {
        return serviceAddress;
    }

    public String getModelsAddress() {
        return discovery.discovery().url();
    }

    public AIChatApiFormat getChatApiFormat() {
        return chatApiFormat;
    }

    public boolean isApiKeyRequired() {
        return apiKeyRequired;
    }

    public AIModelDiscoverySettings getDiscovery() {
        return discovery;
    }

    public String getApiKey() {
        return apiKey;
    }

    public AIModelListConfiguration getModelListConfiguration() {
        return modelListConfiguration;
    }

    public boolean isConfigured() {
        return !serviceAddress.isEmpty() && (!apiKeyRequired || !apiKey.isEmpty());
    }

    public boolean sameService(AIProviderSettings other) {
        return provider == other.provider && serviceAddress.equals(other.serviceAddress)
            && getModelsAddress().equals(other.getModelsAddress());
    }

    String endpoint(String path) {
        return AIModelDiscoverySettings.endpoint(serviceAddress, path);
    }

    Map<String, String> getOllamaRequestHeaders() {
        return apiKey.isEmpty() ? Map.of() : Map.of("Authorization", "Bearer " + apiKey);
    }
}
