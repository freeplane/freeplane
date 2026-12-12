package org.freeplane.plugin.ai.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Objects;
import java.util.UUID;

public final class AIModelSelection {
    private final UUID configurationId;
    private final String modelName;

    public AIModelSelection(UUID configurationId, String modelName) {
        this.configurationId = Objects.requireNonNull(configurationId);
        this.modelName = modelName.trim();
    }

    @JsonCreator
    private static AIModelSelection fromJson(@JsonProperty("configurationId") UUID id,
                                             @JsonProperty("providerName") String providerName,
                                             @JsonProperty("modelName") String modelName) {
        if (modelName == null || modelName.isBlank())
            return null;
        if (id != null)
            return new AIModelSelection(id, modelName);
        if (providerName == null || providerName.isBlank())
            return null;
        return new AIModelSelection(AIProviderConfiguration.originalId(
            AIProviderConfiguration.migrationId(), providerName), modelName);
    }

    public static AIModelSelection fromSelectionValue(String value) {
        return parse(value, null);
    }

    static AIModelSelection parse(String value, String migrationId) {
        int separator = value == null ? -1 : value.indexOf('|');
        if (separator <= 0)
            return null;
        String account = value.substring(0, separator).trim();
        String model = value.substring(separator + 1).trim();
        if (account.isEmpty() || model.isEmpty())
            return null;
        UUID id = AIProviderConfiguration.parseUuid(account);
        if (id == null)
            id = AIProviderConfiguration.originalId(
                migrationId == null ? AIProviderConfiguration.migrationId() : migrationId, account);
        return new AIModelSelection(id, model);
    }

    @JsonIgnore
    public String getSelectionValue() {
        return configurationId + "|" + modelName;
    }

    public UUID getConfigurationId() {
        return configurationId;
    }

    public String getModelName() {
        return modelName;
    }

    @Override
    public int hashCode() {
        return Objects.hash(configurationId, modelName);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof AIModelSelection other && configurationId.equals(other.configurationId)
            && modelName.equals(other.modelName);
    }
}
