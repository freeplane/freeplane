package org.freeplane.plugin.ai.model;

public enum AIChatApiFormat {
    OPENAI("OpenAI-compatible"), GEMINI("Gemini"), OLLAMA("Ollama");

    private final String label;

    AIChatApiFormat(String label) {
        this.label = label;
    }

    static AIChatApiFormat parse(String value) {
        return switch (value) {
            case "openai" -> OPENAI;
            case "gemini" -> GEMINI;
            case "ollama" -> OLLAMA;
            default -> throw new IllegalArgumentException("chat_api_format");
        };
    }

    @Override public String toString() {
        return label;
    }
}
