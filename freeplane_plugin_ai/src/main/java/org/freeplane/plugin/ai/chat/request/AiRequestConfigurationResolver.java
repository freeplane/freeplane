package org.freeplane.plugin.ai.chat.request;

import org.freeplane.api.ai.AiRequestStatus;
import org.freeplane.core.util.TextUtils;
import org.freeplane.plugin.ai.model.AIModelSelection;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.model.AIProviderSettings;

public class AiRequestConfigurationResolver {
    private final AIProviderConfiguration configuration;

    public AiRequestConfigurationResolver(AIProviderConfiguration configuration) {
        this.configuration = configuration;
    }

    public Issue resolve(String selectedModelOverride) {
        String effectiveSelectionValue = selectedModelOverride == null || selectedModelOverride.trim().isEmpty()
            ? configuration.getSelectedModelValue()
            : selectedModelOverride;
        AIModelSelection selection = AIModelSelection.fromSelectionValue(effectiveSelectionValue);
        if (selection == null) {
            return new Issue(
                AiRequestStatus.CONFIGURATION_ERROR,
                TextUtils.getText("ai_model_selection_missing"));
        }
        AIProviderSettings settings = configuration.getConfiguration(selection.getConfigurationId());
        if (settings == null)
            return new Issue(AiRequestStatus.CONFIGURATION_ERROR,
                TextUtils.format("ai_unavailable_format", selection.getModelName()));
        if (settings.isConfigured())
            return null;
        String missingSetting = settings.getProvider().requiresAddress() ? "service address" : "key";
        return new Issue(AiRequestStatus.CONFIGURATION_ERROR,
            "Missing " + settings.getDisplayName() + " " + missingSetting + " setting.");
    }

    public static class Issue {
        private final AiRequestStatus status;
        private final String detail;

        public Issue(AiRequestStatus status, String detail) {
            this.status = status;
            this.detail = detail;
        }

        public AiRequestStatus getStatus() {
            return status;
        }

        public String getDetail() {
            return detail;
        }
    }
}
