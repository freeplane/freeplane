package org.freeplane.plugin.ai.model;

public enum AIChatApiFormat {
    OPENAI("OpenAI-compatible"), GEMINI("Gemini"), OLLAMA("Ollama");

    private final String label;

    AIChatApiFormat(String label) {
        this.label = label;
    }

    @Override public String toString() {
        return label;
    }
}
