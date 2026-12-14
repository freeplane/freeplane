package org.freeplane.plugin.ai.chat.request;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.settings;

import java.util.Map;
import org.freeplane.api.ai.AiRequestStatus;
import org.freeplane.core.util.TextUtils;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.junit.Test;
import org.mockito.MockedStatic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

public class AiRequestConfigurationResolverTest {

    @Test
    public void reportsMissingSelectedModelAsConfigurationError() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);

        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.getText("ai_model_selection_missing"))
                .thenReturn("Select an AI model before running a request.");

            AiRequestConfigurationResolver.Issue issue =
                new AiRequestConfigurationResolver(configuration).resolve(null);

            assertThat(issue).isNotNull();
            assertThat(issue.getStatus()).isEqualTo(AiRequestStatus.CONFIGURATION_ERROR);
            assertThat(issue.getDetail())
                .isEqualTo("Select an AI model before running a request.");
        }
    }

    @Test
    public void reportsMissingProviderCredentialAsConfigurationError() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenOpenRouterConfiguration(configuration, "");
        String modelSelection = accountId("openrouter") + "|openai/gpt-4.1-mini";

        AiRequestConfigurationResolver.Issue issue = new AiRequestConfigurationResolver(configuration).resolve(modelSelection);

        assertThat(issue).isNotNull();
        assertThat(issue.getStatus()).isEqualTo(AiRequestStatus.CONFIGURATION_ERROR);
        assertThat(issue.getDetail()).contains("OpenRouter");
    }

    @Test
    public void acceptsConfiguredExplicitModelSelection() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        whenOpenRouterConfiguration(configuration, "key");
        String modelSelection = accountId("openrouter") + "|openai/gpt-4.1-mini";

        AiRequestConfigurationResolver.Issue issue = new AiRequestConfigurationResolver(configuration).resolve(modelSelection);

        assertThat(issue).isNull();
    }

    @Test
    public void customConfigurationReportsMissingRequiredKey() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getConfiguration(accountId("custom"))).thenReturn(
            settings("custom", Map.of("key", " ", "api_key_required", "true")),
            settings("custom", Map.of("key", "", "api_key_required", "false")));
        var resolver = new AiRequestConfigurationResolver(configuration);
        String selection = accountId("custom") + "|model";

        var issue = resolver.resolve(selection);

        assertThat(issue.getStatus()).isEqualTo(AiRequestStatus.CONFIGURATION_ERROR);
        assertThat(issue.getDetail()).contains("key").doesNotContain("address");
        assertThat(resolver.resolve(selection)).isNull();
    }

    private void whenOpenRouterConfiguration(AIProviderConfiguration configuration, String key) {
        when(configuration.getConfiguration(accountId("openrouter")))
            .thenReturn(settings("openrouter", Map.of("key", key)));
    }
}
