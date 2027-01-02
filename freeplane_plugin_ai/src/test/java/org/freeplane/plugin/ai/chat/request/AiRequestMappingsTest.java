package org.freeplane.plugin.ai.chat.request;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.freeplane.api.ai.AiModelConfiguration;
import org.freeplane.api.ai.AiModelSelection;
import org.freeplane.api.ai.AiToolAvailability;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.tools.availability.ToolAvailabilityLevel;
import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class AiRequestMappingsTest {

    private final AIProviderConfiguration providers = mock(AIProviderConfiguration.class);

    @Test
    public void mapsExplicitModelSelectionToInternalSelectionValue() {
        when(providers.resolveScriptConfiguration("openrouter")).thenReturn(accountId("openrouter"));
        AiModelConfiguration request = AiModelConfiguration.builder()
            .modelSelection(AiModelSelection.explicit("openrouter", "openai/gpt-4.1-mini")).build();

        assertThat(AiRequestMappings.toModelConfiguration(request, providers).getModelSelection().getSelectionValue())
            .isEqualTo(accountId("openrouter") + "|openai/gpt-4.1-mini");
    }

    @Test
    public void mapsDefaultModelSelectionToNullOverride() {
        AiModelConfiguration request = AiModelConfiguration.builder()
            .modelSelection(AiModelSelection.defaultModel()).build();

        assertThat(AiRequestMappings.toModelConfiguration(request, providers).getModelSelection()).isNull();
    }

    @Test
    public void mapsToolAvailabilityValuesToInternalEnum() {
        assertThat(AiRequestMappings.toToolAvailabilityLevel(AiToolAvailability.CURRENT)).isNull();
        assertThat(AiRequestMappings.toToolAvailabilityLevel(AiToolAvailability.DISABLED))
            .isEqualTo(ToolAvailabilityLevel.DISABLED);
        assertThat(AiRequestMappings.toToolAvailabilityLevel(AiToolAvailability.READING))
            .isEqualTo(ToolAvailabilityLevel.READING);
        assertThat(AiRequestMappings.toToolAvailabilityLevel(AiToolAvailability.EDITING))
            .isEqualTo(ToolAvailabilityLevel.EDITING);
    }
}
