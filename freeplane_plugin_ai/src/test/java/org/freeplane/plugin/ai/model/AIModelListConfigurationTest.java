package org.freeplane.plugin.ai.model;

import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class AIModelListConfigurationTest {
    @Test
    public void emptyAndWildcardOnlyValuesUseAutomaticMode() {
        AIModelListConfiguration empty = AIModelListConfiguration.parse(" \n ");
        AIModelListConfiguration wildcard = AIModelListConfiguration.parse("openai/*, *-tool?");

        assertThat(empty.getMode()).isEqualTo(AIModelListMode.AUTOMATIC);
        assertThat(empty.accepts("anything")).isTrue();
        assertThat(wildcard.getMode()).isEqualTo(AIModelListMode.AUTOMATIC);
        assertThat(wildcard.accepts("openai/gpt-5")).isTrue();
        assertThat(wildcard.accepts("other-tool1")).isTrue();
        assertThat(wildcard.accepts("other-model")).isFalse();
    }

    @Test
    public void mixedListUsesDiscoveryAndMatchesLiteralIdsAndPatterns() {
        AIModelListConfiguration configuration = AIModelListConfiguration.parse(
            "openai/*, exact-model, exact-model, other?model");

        assertThat(configuration.getMode()).isEqualTo(AIModelListMode.AUTOMATIC);
        assertThat(configuration.getLiteralModelNames()).containsExactly("exact-model");
        assertThat(configuration.getWildcardPatterns()).hasSize(2);
        assertThat(configuration.accepts("exact-model")).isTrue();
        assertThat(configuration.accepts("openai/gpt-5")).isTrue();
        assertThat(configuration.accepts("other-model")).isTrue();
        assertThat(configuration.accepts("unknown")).isFalse();
        assertThat(configuration.accepts("Exact-model")).isFalse();
        assertThat(configuration.accepts("OpenAI/gpt-5")).isFalse();
    }
}
