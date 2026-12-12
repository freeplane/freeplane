package org.freeplane.plugin.ai.model;

import java.util.Objects;
import java.util.UUID;

public final class DiscoveredAIModel {
    private final UUID configurationId;
    private final String modelName;
    private final boolean freeModel;
    private final AIModelCapabilities capabilities;

    public DiscoveredAIModel(UUID configurationId,
                             String modelName,
                             boolean freeModel,
                             AIModelCapabilities capabilities) {
        this.configurationId = Objects.requireNonNull(configurationId);
        this.modelName = Objects.requireNonNull(modelName, "modelName");
        this.freeModel = freeModel;
        this.capabilities = Objects.requireNonNull(capabilities, "capabilities");
    }

    public UUID getConfigurationId() {
        return configurationId;
    }

    public String getModelName() {
        return modelName;
    }

    public boolean isFreeModel() {
        return freeModel;
    }

    public AIModelCapabilities getCapabilities() {
        return capabilities;
    }

    public DiscoveredAIModel withCapabilities(AIModelCapabilities replacementCapabilities) {
        return new DiscoveredAIModel(configurationId, modelName, freeModel, replacementCapabilities);
    }
}
