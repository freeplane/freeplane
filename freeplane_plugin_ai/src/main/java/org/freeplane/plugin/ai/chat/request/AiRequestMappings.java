package org.freeplane.plugin.ai.chat.request;

import org.freeplane.api.ai.AiModelConfiguration;
import org.freeplane.api.ai.AiModelSelection;
import org.freeplane.api.ai.AiToolAvailability;
import org.freeplane.plugin.ai.model.AIModelSelection;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import java.util.UUID;
import org.freeplane.plugin.ai.tools.availability.ToolAvailabilityLevel;

public class AiRequestMappings {
    private AiRequestMappings() {
    }

    public static org.freeplane.plugin.ai.model.AIModelConfiguration toModelConfiguration(
        AiModelConfiguration configuration, AIProviderConfiguration providers) {
        if (configuration == null) {
            return null;
        }
        AiModelSelection selection = configuration.getModelSelection();
        AIModelSelection internal = null;
        if (selection != null && !selection.isDefaultModel()) {
            UUID id = AIProviderConfiguration.parseUuid(selection.getProviderName());
            if (id == null)
                id = providers.resolveScriptConfiguration(selection.getProviderName());
            if (id == null)
                return null;
            internal = new AIModelSelection(id, selection.getModelName());
        }
        return org.freeplane.plugin.ai.model.AIModelConfiguration.of(
            internal, configuration.getThinkingEffort(), configuration.getTemperature());
    }

    public static ToolAvailabilityLevel toToolAvailabilityLevel(AiToolAvailability toolAvailability) {
        if (toolAvailability == null) {
            return null;
        }
        switch (toolAvailability) {
            case DISABLED:
                return ToolAvailabilityLevel.DISABLED;
            case READING:
                return ToolAvailabilityLevel.READING;
            case EDITING:
                return ToolAvailabilityLevel.EDITING;
            case SCRIPT_EXECUTION:
                return ToolAvailabilityLevel.SCRIPT_EXECUTION;
            case CURRENT:
            default:
                return null;
        }
    }
}
