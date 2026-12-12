package org.freeplane.plugin.ai.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AIModelCatalog {
    private final AIProviderConfiguration configuration;
    private final AIModelCatalogState state;
    private final OpenAICompatibleModelDiscovery openAICompatibleDiscovery;
    private final OpenRouterModelMetadataCatalog metadataCatalog;
    private final OpenRouterModelMetadataInterpreter metadataInterpreter;
    private final GeminiModelDiscovery geminiDiscovery;
    private final OllamaModelDiscovery ollamaDiscovery;

    public AIModelCatalog(AIProviderConfiguration configuration) {
        this(configuration, AIModelCatalogState.shared());
    }

    AIModelCatalog(AIProviderConfiguration configuration, AIModelCatalogState state) {
        this(
            configuration,
            state,
            new OpenAICompatibleModelDiscovery(),
            new OpenRouterModelMetadataCatalog(state, OpenRouterModelMetadataCatalog.MODELS_ADDRESS));
    }

    AIModelCatalog(AIProviderConfiguration configuration,
                   AIModelCatalogState state,
                   OpenAICompatibleModelDiscovery openAICompatibleDiscovery,
                   OpenRouterModelMetadataCatalog metadataCatalog) {
        this(
            configuration,
            state,
            openAICompatibleDiscovery,
            metadataCatalog,
            new GeminiModelDiscovery(metadataCatalog),
            new OllamaModelDiscovery(metadataCatalog));
    }

    AIModelCatalog(AIProviderConfiguration configuration,
                   AIModelCatalogState state,
                   OpenAICompatibleModelDiscovery openAICompatibleDiscovery,
                   OpenRouterModelMetadataCatalog metadataCatalog,
                   GeminiModelDiscovery geminiDiscovery,
                   OllamaModelDiscovery ollamaDiscovery) {
        this.configuration = configuration;
        this.state = state;
        this.openAICompatibleDiscovery = openAICompatibleDiscovery;
        this.metadataCatalog = metadataCatalog;
        this.metadataInterpreter = new OpenRouterModelMetadataInterpreter();
        this.geminiDiscovery = geminiDiscovery;
        this.ollamaDiscovery = ollamaDiscovery;
    }

    public List<AIModelDescriptor> getAvailableModels(boolean allowsRefresh) {
        List<AIModelDescriptor> descriptors = new ArrayList<>();
        List<AIProviderSettings> accounts = configuration.getConfigurations();
        Map<UUID, String> labels = AIProviderConfiguration.labels(accounts);
        for (AIProviderSettings account : accounts) {
            if (account.isConfigured())
                addModels(descriptors, account, labels.get(account.getConfigurationId()), allowsRefresh);
        }
        descriptors.sort(Comparator.comparing(AIModelDescriptor::getDisplayName));
        return descriptors;
    }

    private void addModels(List<AIModelDescriptor> descriptors, AIProviderSettings account, String label,
                           boolean allowsRefresh) {
        AIModelListConfiguration list = account.getModelListConfiguration();
        if (list.isExplicit()) {
            for (String model : list.getLiteralModelNames())
                descriptors.add(createDescriptor(account.getConfigurationId(), label, model, false));
            return;
        }
        AIModelCatalogCacheKey key = new AIModelCatalogCacheKey(account.getConfigurationId(),
            account.getProvider().getProviderName(), account.getServiceAddress(), account.getModelsAddress(),
            OpenRouterModelMetadataCatalog.MODELS_ADDRESS, account.getApiKey());
        AIModelDiscoveryResult result = state.getFresh(key);
        if (result == null && allowsRefresh) {
            result = switch (account.getProvider()) {
                case GEMINI -> geminiDiscovery.discover(account);
                case OLLAMA -> ollamaDiscovery.discover(account);
                default -> discoverOpenAICompatibleModels(account);
            };
            record(key, result);
        }
        if (result == null || !result.isSuccessful())
            return;
        for (DiscoveredAIModel model : result.getModels()) {
            if (model.getCapabilities().isToolCapableTextModel() && list.accepts(model.getModelName()))
                descriptors.add(createDescriptor(model.getConfigurationId(), label, model.getModelName(), model.isFreeModel()));
        }
    }

    private AIModelDiscoveryResult discoverOpenAICompatibleModels(
        AIProviderSettings providerConfiguration) {
        AIModelDiscoveryResult directResult = openAICompatibleDiscovery.discover(providerConfiguration);
        if (!directResult.isSuccessful()) {
            return directResult;
        }
        List<DiscoveredAIModel> suitableModels = new ArrayList<>();
        for (DiscoveredAIModel model : directResult.getModels()) {
            AIModelCapabilities capabilities = model.getCapabilities();
            if (!capabilities.isToolCapableTextModel()
                && capabilities.hasUnknownCapability()
                && !capabilities.hasUnsupportedCapability()) {
                String metadataId = metadataId(providerConfiguration.getProvider(), model.getModelName());
                capabilities = metadataInterpreter.interpret(metadataCatalog.find(metadataId));
            }
            if (capabilities.isToolCapableTextModel()) {
                suitableModels.add(model.withCapabilities(capabilities));
            }
        }
        return AIModelDiscoveryResult.success(suitableModels);
    }

    private void record(AIModelCatalogCacheKey cacheKey, AIModelDiscoveryResult result) {
        if (result.isSuccessful()) {
            state.recordSuccess(cacheKey, result.getModels());
        }
        else {
            state.recordFailure(cacheKey);
        }
    }

    private String metadataId(AIProvider provider, String modelName) {
        if (provider == AIProvider.OPENAI) {
            return "openai/" + modelName;
        }
        return modelName;
    }

    private AIModelDescriptor createDescriptor(UUID id, String label, String model, boolean free) {
        return new AIModelDescriptor(id, model, label + ": " + model + (free ? AIModelDescriptor.FREE_MODEL_SUFFIX : ""), free);
    }
}
