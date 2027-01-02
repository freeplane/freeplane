package org.freeplane.plugin.ai.model;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.settings;

import java.util.Map;

import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class AIModelCatalogCacheKeyTest {
    @Test
    public void authenticationFingerprintIsNonReversibleCacheIdentity() {
        AIModelCatalogCacheKey first = new AIModelCatalogCacheKey(settings("openai", Map.of("key", "secret-one")));
        AIModelCatalogCacheKey equivalent = new AIModelCatalogCacheKey(settings("openai", Map.of("key", "secret-one")));
        AIModelCatalogCacheKey changed = new AIModelCatalogCacheKey(settings("openai", Map.of("key", "secret-two")));

        assertThat(first).isEqualTo(equivalent);
        assertThat(first).isNotEqualTo(changed);
        assertThat(first.getAuthenticationFingerprint())
            .doesNotContain("secret-one")
            .matches("[0-9a-f]{64}");
    }
}
