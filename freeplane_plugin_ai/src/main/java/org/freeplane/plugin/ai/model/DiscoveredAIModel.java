package org.freeplane.plugin.ai.model;

import java.util.Objects;
import java.util.UUID;

public final class DiscoveredAIModel {
    private final UUID configurationId;
    private final String modelName;
    private final boolean freeModel;

    public DiscoveredAIModel(UUID configurationId,
                             String modelName,
                             boolean freeModel) {
        this.configurationId = Objects.requireNonNull(configurationId);
        this.modelName = Objects.requireNonNull(modelName, "modelName");
        this.freeModel = freeModel;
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
}
