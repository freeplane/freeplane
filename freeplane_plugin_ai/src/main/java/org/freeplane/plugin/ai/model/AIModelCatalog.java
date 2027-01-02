package org.freeplane.plugin.ai.model;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.swing.SwingUtilities;

public class AIModelCatalog {
    private final AIProviderConfiguration configuration;
    private final AIModelCatalogState state;
    private final OpenAICompatibleModelDiscovery openAICompatibleDiscovery;
    private final GeminiModelDiscovery geminiDiscovery;
    private final OllamaModelDiscovery ollamaDiscovery;

    public AIModelCatalog(AIProviderConfiguration configuration) {
        this(configuration, AIModelCatalogState.shared(), new OpenAICompatibleModelDiscovery(),
            new GeminiModelDiscovery(), new OllamaModelDiscovery());
    }

    AIModelCatalog(AIProviderConfiguration configuration, AIModelCatalogState state,
                   OpenAICompatibleModelDiscovery openAICompatibleDiscovery,
                   GeminiModelDiscovery geminiDiscovery, OllamaModelDiscovery ollamaDiscovery) {
        this.configuration = configuration;
        this.state = state;
        this.openAICompatibleDiscovery = openAICompatibleDiscovery;
        this.geminiDiscovery = geminiDiscovery;
        this.ollamaDiscovery = ollamaDiscovery;
    }

    public List<AIModelDescriptor> getAvailableModels(boolean allowsRefresh) {
        Map<AIProviderSettings, AIModelCatalogCacheKey> accounts = SwingUtilities.isEventDispatchThread()
            ? activateAccounts() : CompletableFuture.supplyAsync(this::activateAccounts, SwingUtilities::invokeLater).join();
        Map<UUID, String> labels = AIProviderConfiguration.labels(List.copyOf(accounts.keySet()));
        List<AIModelDescriptor> descriptors = new ArrayList<>();
        accounts.forEach((account, key) -> {
            if (!account.isConfigured())
                return;
            UUID id = account.getConfigurationId();
            String label = labels.get(id);
            AIModelListConfiguration list = account.getModelListConfiguration();
            if (key == null) {
                for (String model : list.getLiteralModelNames())
                    descriptors.add(createDescriptor(id, label, model, false));
                return;
            }
            AIModelDiscoveryResult result = state.getFresh(key);
            if (result == null && allowsRefresh && state.isActive(key)) {
                AIModelDiscoveryResult refreshed = discover(account, key);
                if (refreshed.isSuccessful())
                    state.recordSuccess(key, refreshed.getModels());
                else
                    state.recordFailure(key);
                result = state.getFresh(key);
            }
            if (result != null)
                for (DiscoveredAIModel model : result.getModels())
                    if (list.accepts(model.getModelName()))
                        descriptors.add(createDescriptor(id, label, model.getModelName(), model.isFreeModel()));
        });
        descriptors.sort(Comparator.comparing(AIModelDescriptor::getDisplayName));
        return descriptors;
    }

    // Activate all UUIDs in the same event-thread snapshot before any network call can block.
    private Map<AIProviderSettings, AIModelCatalogCacheKey> activateAccounts() {
        List<AIProviderSettings> accounts = configuration.getConfigurations();
        Map<AIProviderSettings, AIModelCatalogCacheKey> active = new LinkedHashMap<>();
        Set<UUID> ids = new HashSet<>();
        for (AIProviderSettings account : accounts) {
            ids.add(account.getConfigurationId());
            if (!account.isConfigured() || account.getModelListConfiguration().isExplicit()
                    || account.getModelsAddress().isEmpty()) {
                state.invalidate(account.getConfigurationId());
                active.put(account, null);
            }
            else
                active.put(account, state.activate(new AIModelCatalogCacheKey(account)));
        }
        state.retain(ids);
        return active;
    }

    private AIModelDiscoveryResult discover(AIProviderSettings account, AIModelCatalogCacheKey key) {
        AIModelDiscoveryResult result = switch (account.getChatApiFormat()) {
            case OPENAI -> openAICompatibleDiscovery.discover(account);
            case GEMINI -> geminiDiscovery.discover(account);
            case OLLAMA -> ollamaDiscovery.discover(account);
        };
        if (!result.isSuccessful() || result.getModels().isEmpty() || !state.isActive(key))
            return result;
        AIModelDiscoverySettings settings = account.getDiscovery();
        if (settings.capabilitySource().usesCatalog()) {
            if (settings.supplementaryMetadata().url().isEmpty())
                return AIModelDiscoveryResult.failed();
            try {
                Set<String> ids = openAICompatibleDiscovery.supplementaryIds(account);
                return AIModelDiscoveryResult.success(result.getModels().stream()
                    .filter(model -> ids.contains(settings.modelIdPrefix() + model.getModelName())).toList());
            }
            catch (IOException | RuntimeException ex) {
                return AIModelDiscoveryResult.failed();
            }
        }
        if (settings.capabilitySource() == AICapabilitySource.OLLAMA)
            return AIModelDiscoveryResult.success(result.getModels().stream()
                .takeWhile(model -> state.isActive(key))
                .filter(model -> ollamaDiscovery.supportsTextAndTools(account, model.getModelName())).toList());
        return result;
    }

    private AIModelDescriptor createDescriptor(UUID id, String label, String model, boolean free) {
        return new AIModelDescriptor(id, model, label + ": " + model + (free ? AIModelDescriptor.FREE_MODEL_SUFFIX : ""), free);
    }
}
