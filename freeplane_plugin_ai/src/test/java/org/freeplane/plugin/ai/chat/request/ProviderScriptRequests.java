package org.freeplane.plugin.ai.chat.request;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.freeplane.api.ai.AiModelConfiguration;
import org.freeplane.api.ai.AiModelSelection;
import org.freeplane.api.ai.AiRequestMode;
import org.freeplane.api.ai.AiRequestOptions;
import org.freeplane.plugin.ai.model.AIModelConfiguration;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.prompt.AiPrompt;

public class ProviderScriptRequests {
    private final AtomicReference<ResolvedAiRequest> request = new AtomicReference<>();
    private final AIProviderConfiguration providers;

    public ProviderScriptRequests(AIProviderConfiguration providers) {
        this.providers = providers;
    }

    private ScriptAiRequestService service(AiPrompt prompt) {
        return new ScriptAiRequestService((resolved, handle) -> request.set(resolved),
            name -> prompt, Runnable::run);
    }

    public AIModelConfiguration ask(String account, String model) {
        AiModelConfiguration choice = AiModelConfiguration.builder()
            .modelSelection(AiModelSelection.explicit(account, model)).build();
        service(null).askAi("Test", AiRequestOptions.builder().mode(AiRequestMode.HIDDEN)
            .timeout(Duration.ofSeconds(5)).modelConfiguration(choice).build(), result -> {});
        return AiRequestMappings.toModelConfiguration(request.get().getModelConfiguration(), providers);
    }

    public AIModelConfiguration run(AiPrompt prompt) {
        service(prompt).runAiPrompt(prompt.getName(), Duration.ofSeconds(5), result -> {});
        return AiRequestMappings.toModelConfiguration(request.get().getModelConfiguration(), providers);
    }
}
