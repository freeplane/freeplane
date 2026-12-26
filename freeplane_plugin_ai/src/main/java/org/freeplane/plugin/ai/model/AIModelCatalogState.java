package org.freeplane.plugin.ai.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

public class AIModelCatalogState {
    static final long REFRESH_INTERVAL_MILLISECONDS = 30L * 60L * 1000L;
    private static final AIModelCatalogState SHARED = new AIModelCatalogState();

    private record CacheEntry(AIModelCatalogCacheKey key, long timestamp, AIModelDiscoveryResult result) {}

    private final Map<UUID, CacheEntry> entries = new HashMap<>();
    private final LongSupplier currentTime;
    private final long refreshIntervalMilliseconds;

    public AIModelCatalogState() {
        this(System::currentTimeMillis, REFRESH_INTERVAL_MILLISECONDS);
    }

    AIModelCatalogState(LongSupplier currentTime, long refreshIntervalMilliseconds) {
        this.currentTime = currentTime;
        this.refreshIntervalMilliseconds = refreshIntervalMilliseconds;
    }

    public static AIModelCatalogState shared() {
        return SHARED;
    }

    synchronized AIModelCatalogCacheKey activate(AIModelCatalogCacheKey key) {
        CacheEntry entry = entries.get(key.configurationId);
        if (entry != null && entry.key.equals(key))
            return entry.key;
        entries.put(key.configurationId, new CacheEntry(key, 0, null));
        return key;
    }

    synchronized void invalidate(UUID id) {
        entries.remove(id);
    }

    synchronized void retain(Set<UUID> ids) {
        entries.keySet().retainAll(ids);
    }

    synchronized boolean isActive(AIModelCatalogCacheKey key) {
        CacheEntry entry = entries.get(key.configurationId);
        return entry != null && entry.key == key;
    }

    public synchronized AIModelDiscoveryResult getFresh(AIModelCatalogCacheKey key) {
        CacheEntry entry = entries.get(key.configurationId);
        if (entry == null || entry.key != key || currentTime.getAsLong() - entry.timestamp >= refreshIntervalMilliseconds)
            return null;
        return entry.result;
    }

    public synchronized void recordSuccess(AIModelCatalogCacheKey key, List<DiscoveredAIModel> models) {
        record(key, AIModelDiscoveryResult.success(models));
    }

    public synchronized void recordFailure(AIModelCatalogCacheKey key) {
        record(key, null);
    }

    private void record(AIModelCatalogCacheKey key, AIModelDiscoveryResult result) {
        // Identity, not equality: an older request may have used the same settings before a change.
        if (isActive(key))
            entries.put(key.configurationId, new CacheEntry(key, currentTime.getAsLong(), result));
    }
}
