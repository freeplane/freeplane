package org.freeplane.plugin.ai.model;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.swing.SwingUtilities;
import org.freeplane.api.ai.AiTemperature;
import org.freeplane.api.ai.AiThinkingEffort;
import org.freeplane.core.resources.ResourceController;

public class AIProviderConfiguration {
    public static final String IDS = "ai_provider_configuration_ids";
    private static final String PREFIX = "ai_provider_";
    private static final String MIGRATION_ID = "ai_provider_migration_id";
    public static final String AI_SHOW_PROVIDER_NAME_IN_MODEL_SELECTOR = "ai_show_provider_name_in_model_selector";
    private static final String AI_SELECTED_MODEL_PROPERTY = "ai_selected_model";
    public static final String AI_THINKING_EFFORT_PROPERTY = "ai_thinking_effort";
    public static final String AI_TEMPERATURE_PROPERTY = "ai_temperature";
    public static final List<String> FIELDS = List.of("provider", "name", "service_address", "models_address", "models",
        "key", "key_uuid", "secret_key_uuid", "api_key_required", "discovery_disabled", "discovery_match",
        "discovery_headers", "model_id_prefix", "supplementary_url", "supplementary_match",
        "supplementary_headers", "capability_source", "chat_api_format");

    private final ResourceController resourceController;

    public AIProviderConfiguration() {
        this(ResourceController.getResourceController());
    }

    public AIProviderConfiguration(ResourceController resourceController) {
        this.resourceController = resourceController;
    }

    public static String prefix(UUID id) {
        return PREFIX + id + "_";
    }

    public static boolean isConfigurationProperty(String key) {
        if (key == null || !key.startsWith(PREFIX))
            return false;
        int separator = key.indexOf('_', PREFIX.length());
        return IDS.equals(key) || separator > 0 && parseUuid(key.substring(PREFIX.length(), separator)) != null;
    }

    public static UUID parseUuid(String value) {
        if (value == null || value.length() != 36)
            return null;
        try {
            UUID id = UUID.fromString(value);
            return id.toString().equalsIgnoreCase(value) ? id : null;
        }
        catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static List<UUID> ids(String list) {
        if (list == null || list.isEmpty())
            return List.of();
        return java.util.Arrays.stream(list.split(",")).map(String::trim)
            .map(AIProviderConfiguration::parseUuid).filter(java.util.Objects::nonNull).distinct().toList();
    }

    public void register(UUID id) {
        String prefix = prefix(id);
        for (String suffix : FIELDS)
            resourceController.securePropertyForReadingAndModification(prefix + suffix);
        resourceController.persistPropertyInSecretsFile(prefix + "key");
        resourceController.persistPropertyInSecretsFile(prefix + "secret_key_uuid");
    }

    public Map<String, String> savedProperties() {
        Map<String, String> values = new LinkedHashMap<>();
        String list = resourceController.getProperty(IDS);
        values.put(IDS, list == null ? "" : list);
        for (UUID id : ids(list)) {
            String prefix = prefix(id);
            for (String suffix : FIELDS) {
                String property = prefix + suffix;
                String value = resourceController.getProperty(property);
                if (value != null)
                    values.put(property, value);
            }
            if (!keyUuidsMatch(values.get(prefix + "key_uuid"), values.get(prefix + "secret_key_uuid")))
                values.remove(prefix + "key");
        }
        return values;
    }

    private static boolean keyUuidsMatch(String ordinary, String secret) {
        if (ordinary == null && secret == null)
            return true;
        UUID id = parseUuid(ordinary);
        return id != null && id.equals(parseUuid(secret));
    }

    public static AIProviderSettings settings(Map<String, String> values, UUID id) {
        String prefix = prefix(id);
        AIProvider provider = AIProvider.fromProviderName(values.get(prefix + "provider"));
        if (provider == null)
            return null;
        String address = values.getOrDefault(prefix + "service_address", provider.getDefaultAddress()).strip();
        boolean legacyRequirement = provider != AIProvider.CUSTOM && provider != AIProvider.OLLAMA;
        boolean required = booleanSetting(values, prefix, "api_key_required", legacyRequirement);
        boolean disabled = booleanSetting(values, prefix, "discovery_disabled", false);
        String format = values.get(prefix + "chat_api_format");
        AIChatApiFormat chatApiFormat = format == null ? provider.getDefaultChatApiFormat() : AIChatApiFormat.parse(format);
        AIModelDiscoverySettings discovery = AIModelDiscoverySettings.resolve(provider, chatApiFormat, address, disabled,
            field -> values.get(prefix + field));
        return new AIProviderSettings(id, values.getOrDefault(prefix + "name", ""), provider, chatApiFormat, address, discovery,
            values.getOrDefault(prefix + "key", ""), required, AIModelListConfiguration.parse(values.get(prefix + "models")));
    }

    private static boolean booleanSetting(Map<String, String> values, String prefix, String field, boolean fallback) {
        String value = values.get(prefix + field);
        if (value == null)
            return fallback;
        if (!"true".equals(value) && !"false".equals(value))
            throw new IllegalArgumentException(field);
        return Boolean.parseBoolean(value);
    }

    public static List<AIProviderSettings> configurations(Map<String, String> values) {
        return ids(values.get(IDS)).stream().map(id -> settings(values, id))
            .filter(java.util.Objects::nonNull).toList();
    }

    public List<AIProviderSettings> getConfigurations() {
        // Preferences applies addresses and key removals in separate steps on the event thread.
        // Read them together there, before a worker starts discovery or builds a chat client.
        Map<String, String> values = SwingUtilities.isEventDispatchThread() ? savedProperties()
            : CompletableFuture.supplyAsync(this::savedProperties, SwingUtilities::invokeLater).join();
        return configurations(values);
    }

    public AIProviderSettings getConfiguration(UUID configurationId) {
        return getConfigurations().stream().filter(c -> c.getConfigurationId().equals(configurationId))
            .findFirst().orElse(null);
    }

    public boolean hasConfiguredProvider() {
        return getConfigurations().stream().anyMatch(AIProviderSettings::isConfigured);
    }

    public UUID resolveScriptConfiguration(String name) {
        List<AIProviderSettings> accounts = getConfigurations();
        for (AIProviderSettings account : accounts)
            if (account.getDisplayName().equals(name))
                return account.getConfigurationId();
        AIProvider provider = AIProvider.fromProviderName(name);
        for (AIProviderSettings account : accounts)
            if (account.getProvider() == provider)
                return account.getConfigurationId();
        return null;
    }

    public static Map<UUID, String> labels(List<AIProviderSettings> accounts) {
        Map<UUID, String> labels = new LinkedHashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (AIProviderSettings account : accounts)
            counts.merge(account.getDisplayName(), 1, Integer::sum);
        Set<String> used = new HashSet<>(counts.keySet());
        for (AIProviderSettings account : accounts) {
            String name = account.getDisplayName();
            String label = name;
            if (counts.get(name) > 1) {
                int number = 1;
                do {
                    label = name + " " + number++;
                } while (!used.add(label));
            }
            labels.put(account.getConfigurationId(), label);
        }
        return labels;
    }

    public static boolean hasFixedFields(Properties values) {
        for (AIProvider provider : AIProvider.values())
            for (String field : provider.fields())
                if (!field.equals("name") && values.containsKey(provider.oldProperty(field)))
                    return true;
        return false;
    }

    public void migrate() {
        resourceController.securePropertyForReadingAndModification(MIGRATION_ID);
        resourceController.securePropertyForReadingAndModification(IDS);
        String migrationId = resourceController.getProperty(MIGRATION_ID);
        if (migrationId != null) {
            recoverFixedKeys(migrationId);
            return;
        }
        migrationId = UUID.randomUUID().toString();
        List<String> obsolete = migrateAccounts(migrationId);
        migrateDefault(migrationId);
        resourceController.setProperty(MIGRATION_ID, migrationId);
        obsolete.forEach(resourceController::removeUserProperty);
    }

    private void recoverFixedKeys(String migrationId) {
        List<UUID> ids = ids(resourceController.getProperty(IDS));
        ids.forEach(this::register);
        for (AIProvider provider : AIProvider.values()) {
            String oldKey = provider.oldProperty("key");
            if (!resourceController.isPropertySetByUser(oldKey))
                continue;
            UUID id = originalId(migrationId, provider.getProviderName());
            String prefix = prefix(id);
            if (ids.contains(id) && provider.getProviderName().equals(resourceController.getProperty(prefix + "provider"))
                && resourceController.getProperty(prefix + "key_uuid") == null
                && resourceController.getProperty(prefix + "secret_key_uuid") == null
                && !resourceController.isPropertySetByUser(prefix + "key"))
                resourceController.setProperty(prefix + "key", resourceController.getProperty(oldKey));
            resourceController.removeUserProperty(oldKey);
        }
    }

    private List<String> migrateAccounts(String migrationId) {
        List<String> obsolete = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (AIProvider provider : AIProvider.values()) {
            List<String> fields = provider.fields().stream().filter(field -> !field.equals("name"))
                .filter(field -> resourceController.isPropertySetByUser(provider.oldProperty(field))).toList();
            if (fields.isEmpty())
                continue;
            UUID id = originalId(migrationId, provider.getProviderName());
            register(id);
            ids.add(id.toString());
            String prefix = prefix(id);
            resourceController.setProperty(prefix + "provider", provider.getProviderName());
            for (String field : fields) {
                String source = provider.oldProperty(field);
                resourceController.setProperty(prefix + field, resourceController.getProperty(source));
                obsolete.add(source);
            }
        }
        resourceController.setProperty(IDS, String.join(",", ids));
        return obsolete;
    }

    private void migrateDefault(String migrationId) {
        String provider = resourceController.getProperty("ai_provider_name");
        String model = resourceController.getProperty("ai_model_name");
        String value = getStoredSelectedModelValue();
        AIModelSelection selection = AIModelSelection.parse(value, migrationId);
        if (selection == null && provider != null && !provider.isBlank() && model != null && !model.isBlank())
            selection = AIModelSelection.parse(provider + "|" + model, migrationId);
        if (selection != null)
            setSelectedModelValue(selection.getSelectionValue());
        for (String key : List.of("ai_provider_name", "ai_model_name"))
            if (resourceController.isPropertySetByUser(key))
                resourceController.removeUserProperty(key);
    }

    static UUID originalId(String migrationId, String providerName) {
        String source = migrationId + ":" + providerName.trim().toLowerCase(Locale.ROOT);
        return UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8));
    }

    static String migrationId() {
        return ResourceController.getResourceController().getProperty(MIGRATION_ID);
    }

    public String getSelectedModelValue() {
        AIModelSelection selection = getDefaultModelSelection();
        return selection == null ? null : selection.getSelectionValue();
    }

    private AIModelSelection getDefaultModelSelection() {
        return AIModelSelection.fromSelectionValue(getStoredSelectedModelValue());
    }

    public AIModelConfiguration getDefaultModelConfiguration() {
        return AIModelConfiguration.of(
            getDefaultModelSelection(),
            parseThinkingEffort(resourceController.getProperty(AI_THINKING_EFFORT_PROPERTY)),
            AIModelTemperatureStorage.fromGlobalPreferenceValue(
                resourceController.getProperty(AI_TEMPERATURE_PROPERTY)));
    }

    public boolean showsProviderNameInModelSelector() {
        return resourceController.getBooleanProperty(AI_SHOW_PROVIDER_NAME_IN_MODEL_SELECTOR);
    }

    public String getStoredSelectedModelValue() {
        return resourceController.getProperty(AI_SELECTED_MODEL_PROPERTY);
    }

    public void setSelectedModelValue(String selectionValue) {
        resourceController.setProperty(AI_SELECTED_MODEL_PROPERTY, selectionValue);
    }

    public void setThinkingEffortValue(AiThinkingEffort thinkingEffort) {
        AiThinkingEffort value = thinkingEffort == null ? AiThinkingEffort.MEDIUM : thinkingEffort;
        resourceController.setProperty(AI_THINKING_EFFORT_PROPERTY, value.name());
    }

    public void setTemperatureValue(AiTemperature temperature) {
        resourceController.setProperty(
            AI_TEMPERATURE_PROPERTY,
            AIModelTemperatureStorage.toPreferenceValue(temperature));
    }

    private AiThinkingEffort parseThinkingEffort(String value) {
        AiThinkingEffort thinkingEffort = AiThinkingEffort.fromPreferenceValue(value);
        return thinkingEffort == null ? AiThinkingEffort.MEDIUM : thinkingEffort;
    }

}
