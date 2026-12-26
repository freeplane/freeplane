package org.freeplane.plugin.ai.model;

import java.util.Objects;
import java.util.function.Function;

public record AIModelDiscoverySettings(AIModelCatalogSettings discovery, AICapabilitySource capabilitySource,
                                       String modelIdPrefix, AIModelCatalogSettings supplementaryMetadata) {
    private static final String OPENROUTER_URL = "https://openrouter.ai/api/v1/models";
    private static final String OPENROUTER_HEADERS = """
        {"HTTP-Referer":"https://github.com/freeplane/freeplane","X-Title":"Freeplane"}""";
    private static final String OPENROUTER_FILTER = """
        {"architecture.output_modalities":{"contains":"text"},"supported_parameters":{"contains":"tools"}}""";

    static AIModelDiscoverySettings resolve(AIProvider provider, AIChatApiFormat chatApiFormat,
                                            String address, boolean disabled,
                                            Function<String, String> value) {
        AICapabilitySource source = value.apply("capability_source") == null
            ? defaultSource(provider) : AICapabilitySource.parse(value.apply("capability_source"));
        String url = value.apply("models_address");
        if (url == null || url.isBlank())
            url = endpoint(address, chatApiFormat == AIChatApiFormat.OLLAMA ? "api/tags" : "models");
        AIModelCatalogSettings discovery = AIModelCatalogSettings.parse("discovery", disabled ? "" : url,
            Objects.requireNonNullElse(value.apply("discovery_headers"), provider == AIProvider.OPENROUTER ? OPENROUTER_HEADERS : "{}"),
            Objects.requireNonNullElse(value.apply("discovery_match"), defaultFilter(provider)));
        boolean router = source == AICapabilitySource.OPENROUTER;
        AIModelCatalogSettings supplementary = AIModelCatalogSettings.parse("supplementary",
            Objects.requireNonNullElse(value.apply("supplementary_url"), router ? OPENROUTER_URL : ""),
            Objects.requireNonNullElse(value.apply("supplementary_headers"), router ? OPENROUTER_HEADERS : "{}"),
            Objects.requireNonNullElse(value.apply("supplementary_match"), router ? OPENROUTER_FILTER : "{}"));
        String prefix = Objects.requireNonNullElse(value.apply("model_id_prefix"), switch (provider) {
            case OPENAI -> "openai/";
            case GEMINI -> "google/";
            default -> "";
        });
        return new AIModelDiscoverySettings(discovery, source, prefix, supplementary);
    }

    public void validate() {
        if (capabilitySource == AICapabilitySource.DISCOVERY && discovery.match().isEmpty())
            throw new IllegalArgumentException("discovery_match");
        if (capabilitySource == AICapabilitySource.SUPPLEMENTARY_METADATA) {
            if (supplementaryMetadata.url().isEmpty())
                throw new IllegalArgumentException("supplementary_url");
            if (supplementaryMetadata.match().isEmpty())
                throw new IllegalArgumentException("supplementary_match");
        }
    }

    static String endpoint(String address, String path) {
        if (address.isEmpty())
            return "";
        int end = address.length();
        while (end > 0 && address.charAt(end - 1) == '/')
            end--;
        return address.substring(0, end) + "/" + path;
    }

    private static AICapabilitySource defaultSource(AIProvider provider) {
        return switch (provider) {
            case OPENROUTER, REQUESTY -> AICapabilitySource.DISCOVERY;
            case OLLAMA -> AICapabilitySource.OLLAMA;
            default -> AICapabilitySource.OPENROUTER;
        };
    }

    private static String defaultFilter(AIProvider provider) {
        return switch (provider) {
            case OPENROUTER -> OPENROUTER_FILTER;
            case REQUESTY -> """
                {"api":"chat","supports_tool_calling":true}""";
            case GEMINI -> """
                {"supportedGenerationMethods":{"contains":"generateContent"}}""";
            default -> "{}";
        };
    }
}
