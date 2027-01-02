package org.freeplane.plugin.ai.model;

import java.util.Objects;
import java.util.UUID;
import org.freeplane.core.util.TextUtils;

public class AIModelDescriptor {
    public static final String FREE_MODEL_SUFFIX = " (free)";

    private final UUID configurationId;
    private final String modelName;
    private final String displayName;
    private final boolean freeModel;
    private final boolean unavailable;
    private final boolean useCurrentModel;

    public AIModelDescriptor(UUID configurationId, String modelName, String displayName, boolean freeModel) {
        this(configurationId, modelName, displayName, freeModel, false, false);
    }

    private AIModelDescriptor(UUID configurationId, String modelName, String displayName,
                              boolean freeModel, boolean unavailable, boolean useCurrentModel) {
        this.configurationId = useCurrentModel ? null : Objects.requireNonNull(configurationId);
        this.modelName = Objects.requireNonNull(modelName, "modelName");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.freeModel = freeModel;
        this.unavailable = unavailable;
        this.useCurrentModel = useCurrentModel;
    }

    public static AIModelDescriptor unavailable(UUID configurationId, String modelName) {
        return new AIModelDescriptor(
            configurationId,
            modelName,
            TextUtils.format("ai_unavailable_format", modelName),
            false,
            true,
            false);
    }

    public static AIModelDescriptor useCurrentModelOption(String displayName) {
        return new AIModelDescriptor(null, "", displayName, false, false, true);
    }

    public UUID getConfigurationId() {
        return configurationId;
    }

    public String getModelName() {
        return modelName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isFreeModel() {
        return freeModel;
    }

    public boolean isUnavailable() {
        return unavailable;
    }

    public boolean usesCurrentModel() {
        return useCurrentModel;
    }

    public String getSelectionValue() {
        if (useCurrentModel) {
            return "";
        }
        return new AIModelSelection(configurationId, modelName).getSelectionValue();
    }

    @Override
    public String toString() {
        return displayName;
    }

}
