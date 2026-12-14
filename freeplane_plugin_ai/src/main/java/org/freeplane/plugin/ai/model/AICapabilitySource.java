package org.freeplane.plugin.ai.model;

public enum AICapabilitySource {
    OPENROUTER("openrouter"), DISCOVERY("discovery"), OLLAMA("ollama"),
    SUPPLEMENTARY_METADATA("supplementaryMetadata"), NONE("none");

    private final String value;

    AICapabilitySource(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public boolean usesCatalog() {
        return this == OPENROUTER || this == SUPPLEMENTARY_METADATA;
    }

    static AICapabilitySource parse(String value) {
        for (AICapabilitySource source : values())
            if (source.value.equals(value))
                return source;
        throw new IllegalArgumentException("capability_source");
    }
}
