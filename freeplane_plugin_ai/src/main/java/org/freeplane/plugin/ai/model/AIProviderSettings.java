package org.freeplane.plugin.ai.model;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class AIProviderSettings {
    private final UUID configurationId;
    private final String displayName;
    private final AIProvider provider;
    private final String serviceAddress;
    private final String modelsAddress;
    private final String apiKey;
    private final AIModelListConfiguration modelListConfiguration;

    public AIProviderSettings(UUID configurationId, String displayName, AIProvider provider,
                              String serviceAddress, String modelsAddress, String apiKey,
                              AIModelListConfiguration modelListConfiguration) {
        this.configurationId = Objects.requireNonNull(configurationId);
        this.provider = Objects.requireNonNull(provider);
        this.displayName = displayName.isBlank() ? provider.getDisplayName() : displayName.trim();
        this.serviceAddress = serviceAddress.isBlank() ? provider.getDefaultAddress() : serviceAddress.trim();
        this.modelsAddress = provider == AIProvider.CUSTOM && !modelsAddress.isBlank()
            ? modelsAddress.trim() : endpoint(provider == AIProvider.OLLAMA ? "api/tags" : "models");
        this.apiKey = apiKey.trim();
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
        return modelsAddress;
    }

    public String getApiKey() {
        return apiKey;
    }

    public AIModelListConfiguration getModelListConfiguration() {
        return modelListConfiguration;
    }

    public boolean isConfigured() {
        return provider.requiresAddress() ? !serviceAddress.isEmpty() : !apiKey.isEmpty();
    }

    public boolean sameService(AIProviderSettings other) {
        return provider == other.provider && serviceAddress.equals(other.serviceAddress)
            && modelsAddress.equals(other.modelsAddress);
    }

    String endpoint(String path) {
        if (serviceAddress.isEmpty())
            return "";
        return serviceAddress + (serviceAddress.endsWith("/") ? "" : "/") + path;
    }

    Map<String, String> getOllamaRequestHeaders() {
        return apiKey.isEmpty() ? Map.of() : Map.of("Authorization", "Bearer " + apiKey);
    }
}
