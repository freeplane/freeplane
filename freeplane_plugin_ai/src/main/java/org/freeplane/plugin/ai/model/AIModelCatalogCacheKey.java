package org.freeplane.plugin.ai.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

public final class AIModelCatalogCacheKey {
    final UUID configurationId;
    private final String serviceAddress;
    private final AIChatApiFormat format;
    private final AIModelDiscoverySettings discovery;
    private final String authenticationFingerprint;

    public AIModelCatalogCacheKey(AIProviderSettings settings) {
        configurationId = settings.getConfigurationId();
        serviceAddress = settings.getServiceAddress();
        format = settings.getChatApiFormat();
        AIModelDiscoverySettings settingsSnapshot = settings.getDiscovery();
        discovery = settingsSnapshot.capabilitySource().usesCatalog() ? settingsSnapshot
            : new AIModelDiscoverySettings(settingsSnapshot.discovery(), settingsSnapshot.capabilitySource(), "", null);
        authenticationFingerprint = fingerprint(settings.getApiKey());
    }

    public String getAuthenticationFingerprint() {
        return authenticationFingerprint;
    }

    @Override public boolean equals(Object object) {
        return object instanceof AIModelCatalogCacheKey other && configurationId.equals(other.configurationId)
            && serviceAddress.equals(other.serviceAddress) && format == other.format
            && discovery.equals(other.discovery) && authenticationFingerprint.equals(other.authenticationFingerprint);
    }

    @Override public int hashCode() {
        return Objects.hash(configurationId, serviceAddress, format, discovery, authenticationFingerprint);
    }

    private static String fingerprint(String authentication) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(authentication.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        }
        catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
