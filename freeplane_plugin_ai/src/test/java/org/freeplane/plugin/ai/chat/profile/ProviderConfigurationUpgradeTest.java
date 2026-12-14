package org.freeplane.plugin.ai.chat.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.IDS;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.prefix;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.freeplane.api.ai.AiTemperature;
import org.freeplane.api.ai.AiThinkingEffort;
import org.freeplane.main.application.ProviderTestProperties;
import org.freeplane.plugin.ai.AIProviderConfigurationControl;
import org.freeplane.plugin.ai.chat.history.AssistantProfileTranscriptEntry;
import org.freeplane.plugin.ai.chat.history.ChatTranscriptId;
import org.freeplane.plugin.ai.chat.history.ChatTranscriptRecord;
import org.freeplane.plugin.ai.chat.history.ChatTranscriptStore;
import org.freeplane.plugin.ai.chat.request.AiRequestConfigurationResolver;
import org.freeplane.plugin.ai.chat.request.ProviderScriptRequests;
import org.freeplane.plugin.ai.model.AIModelConfiguration;
import org.freeplane.plugin.ai.model.AIProviderSettings;
import org.freeplane.plugin.ai.prompt.AiPrompt;
import org.freeplane.plugin.ai.prompt.AiPromptStore;
import org.junit.Rule;
import org.junit.Test;

public class ProviderConfigurationUpgradeTest {
    private static final String MIGRATION = "ai_provider_migration_id";
    private static final String OLD_KEY = "ai_openrouter_key";
    private static final String DEFAULT = "ai_selected_model";
    private static final String CONFIG = "{\"modelSelection\":{\"providerName\":\"openrouter\",\"modelName\":\"same\"}}";
    private final ObjectMapper json = new ObjectMapper();

    @Rule public ProviderTestProperties app = new ProviderTestProperties();

    @Test
    public void upgradeMapsAllSixProvidersInPreferencesOrder() throws Exception {
        List<String> providers = List.of("openai", "openrouter", "requesty", "custom", "gemini", "ollama");
        for (String provider : providers) {
            String prefix = "ai_" + provider + "_";
            app.resources.setProperty(prefix + "service_address", "https://" + provider + ".example");
            app.resources.setProperty(prefix + "models", provider + "-model");
            String key = prefix + (provider.equals("ollama") ? "api_key" : "key");
            if (!provider.equals("openai"))
                app.resources.persistPropertyInSecretsFile(key);
            app.resources.setProperty(key, provider + "-secret");
        }
        app.resources.setProperty("ai_custom_models_address", "https://custom.example/catalog");
        app.resources.setProperty("ai_provider_name", "openai");
        app.resources.setProperty("ai_model_name", "test");
        app.resources.setProperty("ai_mcp_token", "token");
        app.resources.setProperty("other", "value");
        app.save();

        app.restart();
        app.save();
        app.restart();

        Properties normal = app.read("auto.properties");
        Properties secrets = app.read("secrets.properties");
        List<AIProviderSettings> accounts = app.configuration.getConfigurations();
        assertThat(accounts).extracting(AIProviderSettings::getConfigurationId).hasSize(6).doesNotHaveDuplicates();
        assertThat(accounts).extracting(AIProviderSettings::getDisplayName)
            .containsExactly("OpenAI", "OpenRouter", "Requesty", "Custom", "Gemini", "Ollama");
        for (int i = 0; i < providers.size(); i++) {
            AIProviderSettings account = accounts.get(i);
            String provider = providers.get(i);
            assertThat(account.getProvider().getProviderName()).isEqualTo(provider);
            assertThat(account.getServiceAddress()).isEqualTo("https://" + provider + ".example");
            assertThat(account.getModelListConfiguration().getLiteralModelNames()).containsExactly(provider + "-model");
            assertThat(account.getApiKey()).isEqualTo(provider + "-secret");
            String property = prefix(account.getConfigurationId()) + "key";
            assertThat(normal).doesNotContainKey(property).doesNotContainValue(provider + "-secret");
            assertThat(secrets).containsEntry(property, provider + "-secret");
            for (Properties file : List.of(normal, secrets)) {
                assertThat(file.stringPropertyNames()).noneMatch(k -> k.startsWith("ai_" + provider + "_"));
                assertThat(file).doesNotContainKeys("ai_provider_name", "ai_model_name");
            }
        }
        assertThat(accounts.get(3).getModelsAddress()).isEqualTo("https://custom.example/catalog");
        assertThat(normal).containsEntry("other", "value");
        assertThat(app.resources.getUnsecuredProperties().stringPropertyNames())
            .noneMatch(key -> key.startsWith("ai_provider_"));
        assertThat(secrets).containsEntry("ai_mcp_token", "token").hasSize(7);
    }

    @Test
    public void restartBetweenPropertyWritesRecoversOnlyTheOriginalKey() throws Exception {
        app.resources.persistPropertyInSecretsFile(OLD_KEY);
        app.resources.setProperty(OLD_KEY, "original");
        app.resources.setProperty(DEFAULT, "openrouter|same");
        app.save();
        Path secretFile = app.directory.resolve("secrets.properties");
        byte[] before = Files.readAllBytes(secretFile);
        app.migrate();
        UUID first = original();
        UUID second = app.add("openrouter", "Second", "", null, "same");
        String migration = app.resources.getProperty(MIGRATION);
        app.save();
        Files.write(secretFile, before);

        app.restart();

        assertThat(app.configuration.getConfiguration(first).getApiKey()).isEqualTo("original");
        assertThat(app.configuration.getConfiguration(second).getApiKey()).isEmpty();
        app.save();
        app.restart();
        assertThat(app.resources.getProperty(IDS)).isEqualTo(first + "," + second);
        assertThat(app.resources.getProperty(MIGRATION)).isEqualTo(migration);
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(first + "|same");
        assertThat(app.read("secrets.properties")).hasSize(1).containsEntry(prefix(first) + "key", "original");
        assertThat(app.read("auto.properties")).doesNotContainValue("original");
    }

    @Test
    public void upgradeKeepsExistingKeysWithoutAssigningKeyUuids() throws Exception {
        UUID migrated = upgradeRouter();
        UUID existing = app.add("openrouter", "Existing", "https://service.example", "key", "same");
        for (UUID id : List.of(migrated, existing))
            app.resources.setProperty(prefix(id) + "name", "Renamed");
        for (int restart = 0; restart < 2; restart++) {
            app.save();
            app.restart();
            for (UUID id : List.of(migrated, existing)) {
                assertThat(app.configuration.getConfiguration(id).getApiKey()).isEqualTo("key");
                assertThat(app.resources.getProperty(prefix(id) + "key_uuid")).isNull();
                assertThat(app.resources.getProperty(prefix(id) + "secret_key_uuid")).isNull();
            }
        }
    }

    @Test
    public void matchingKeyUuidsAfterClearingPreventFixedKeyRecovery() throws Exception {
        UUID id = upgradeRouter();
        app.resources.removeUserProperty(prefix(id) + "key");
        String cleared = UUID.randomUUID().toString();
        storeKeyUuids(id, cleared, cleared);
        leaveObsoleteKey();
        app.save();

        app.restart();

        assertThat(app.configuration.getConfiguration(id).getApiKey()).isEmpty();
        assertThat(app.resources.isPropertySetByUser(OLD_KEY)).isFalse();
    }

    @Test
    public void inconsistentKeyUuidsPreventKeyRecovery() throws Exception {
        UUID id = upgradeRouter();
        UUID other = app.add("openrouter", "Other", "https://other.example", "other", "");
        String original = UUID.randomUUID().toString();
        String replacement = UUID.randomUUID().toString();
        storeKeyUuids(other, original, original);
        for (String oldFile : List.of("secrets.properties", "auto.properties")) {
            storeKeyUuids(id, original, original);
            app.resources.setProperty(prefix(id) + "key", "old");
            app.save();
            Path file = app.directory.resolve(oldFile);
            byte[] before = Files.readAllBytes(file);
            storeKeyUuids(id, replacement, replacement);
            app.resources.setProperty(prefix(id) + "key", "replacement");
            leaveObsoleteKey();
            app.save();
            Files.write(file, before);
            assertKeyUnavailable(id, other);
        }
        for (String invalid : List.of("", "not-a-uuid", "1-1-1-1-1")) {
            storeKeyUuids(id, invalid, invalid);
            leaveObsoleteKey();
            app.save();
            assertKeyUnavailable(id, other);
        }
        for (String missing : List.of("secret_key_uuid", "key_uuid")) {
            storeKeyUuids(id, original, original);
            app.resources.removeUserProperty(prefix(id) + missing);
            app.resources.removeUserProperty(prefix(id) + "key");
            leaveObsoleteKey();
            app.save();
            assertKeyUnavailable(id, other);
        }
        app.resources.setProperty(prefix(id) + "key", "new");
        storeKeyUuids(id, replacement, replacement);
        app.save();
        app.restart();
        assertThat(app.configuration.getConfiguration(id).getApiKey()).isEqualTo("new");
    }

    private void assertKeyUnavailable(UUID id, UUID other) throws Exception {
        for (int restart = 0; restart < 2; restart++) {
            app.restart();
            assertThat(app.configuration.savedProperties()).doesNotContainKey(prefix(id) + "key");
            assertThat(app.configuration.getConfiguration(id).getApiKey()).isEmpty();
            assertThat(app.resources.isPropertySetByUser(OLD_KEY)).isFalse();
            assertThat(app.configuration.getConfiguration(other).getApiKey()).isEqualTo("other");
            app.save();
        }
    }

    private void leaveObsoleteKey() {
        app.resources.persistPropertyInSecretsFile(OLD_KEY);
        app.resources.setProperty(OLD_KEY, "obsolete");
    }

    private void storeKeyUuids(UUID id, String ordinary, String secret) {
        app.resources.setProperty(prefix(id) + "key_uuid", ordinary);
        app.resources.setProperty(prefix(id) + "secret_key_uuid", secret);
    }

    @Test
    public void retryPreservesAnExistingUuidKey() throws Exception {
        UUID id = upgradeRouter();
        for (String current : List.of("replacement", "")) {
            app.resources.setProperty(prefix(id) + "key", current);
            app.resources.persistPropertyInSecretsFile(OLD_KEY);
            app.resources.setProperty(OLD_KEY, "obsolete");
            app.save();
            app.restart();
            app.save();
            assertThat(app.read("secrets.properties")).containsEntry(prefix(id) + "key", current)
                .doesNotContainKey(OLD_KEY);
        }
    }

    @Test
    public void retrySkipsMissingOrMismatchedAccounts() throws Exception {
        UUID original = upgradeRouter();
        app.delete(original);
        retryWithObsoleteKey("");
        UUID replacement = app.add("openrouter", "OpenRouter", "", null, "same");
        retryWithObsoleteKey(replacement.toString());
        app.resources.setProperty(IDS, original.toString());
        app.resources.setProperty(prefix(original) + "provider", "custom");
        retryWithObsoleteKey(original.toString());
    }

    private void retryWithObsoleteKey(String expectedList) throws Exception {
        app.resources.persistPropertyInSecretsFile(OLD_KEY);
        app.resources.setProperty(OLD_KEY, "obsolete");
        app.save();
        app.restart();
        app.save();
        assertThat(app.resources.getProperty(IDS)).isEqualTo(expectedList);
        assertThat(app.read("secrets.properties")).isEmpty();
    }

    @Test
    public void independentUpgradesDoNotShareAccountUuids() throws Exception {
        UUID source = upgradeRouter();
        Properties export = new Properties();
        export.putAll(new AIProviderConfigurationControl().getProperties());
        export.keySet().removeIf(k -> app.resources.isPropertyPersistedInSecretsFile((String) k));
        assertThat(export).doesNotContainKey(MIGRATION);
        app.open(app.newFolder().toPath());
        UUID local = upgradeRouter();
        String migration = app.resources.getProperty(MIGRATION);

        AIProviderConfigurationControl control = new AIProviderConfigurationControl();
        control.loadProperties(export);
        control.getChangedProperties().forEach(app.resources::setProperty);

        assertThat(source).isNotEqualTo(local);
        assertThat(app.resources.getProperty(IDS)).isEqualTo(local + "," + source);
        assertThat(app.resources.getProperty(MIGRATION)).isEqualTo(migration);
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(local + "|same");
        assertThat(app.configuration.getConfiguration(source).getApiKey()).isEmpty();
    }

    @Test
    public void oldChatFirstOpenedAfterRestartUsesTheOriginalAccount() throws Exception {
        for (boolean deleteOriginal : List.of(false, true)) {
            app.open(app.newFolder().toPath());
            Path chats = Files.createDirectory(app.directory.resolve("ai-chats"));
            Path old = chats.resolve("old.json.gz");
            String record = "{\"timestamp\":17,\"modelConfigurationOverride\":" + CONFIG
                + ",\"entries\":[{\"role\":\"ASSISTANT_PROFILE_SYSTEM\",\"modelConfiguration\":" + CONFIG + "}]}";
            try (GZIPOutputStream out = new GZIPOutputStream(Files.newOutputStream(old))) {
                out.write(record.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            byte[] bytes = Files.readAllBytes(old);
            java.nio.file.attribute.FileTime time = Files.getLastModifiedTime(old);
            UUID id = upgradeRouter();
            app.resources.setProperty(prefix(id) + "name", "Renamed");
            app.add("openrouter", "OpenRouter", "", "replacement", "same");
            if (deleteOriginal)
                app.delete(id);
            app.save();
            app.restart();

            ChatTranscriptStore store = new ChatTranscriptStore();
            ChatTranscriptId chat = store.list().get(0).getId();
            ChatTranscriptRecord loaded = store.load(chat);

            assertThat(chat.getFileName()).isEqualTo("old.json.gz");
            assertThat(loaded.getTimestamp()).isEqualTo(17);
            assertThat(loaded.getSelectedModelOverride()).isEqualTo(id + "|same");
            AssistantProfileTranscriptEntry entry = (AssistantProfileTranscriptEntry) loaded.getEntries().get(0);
            assertThat(entry.getModelConfiguration().getModelSelection().getConfigurationId()).isEqualTo(id);
            assertThat(Files.readAllBytes(old)).isEqualTo(bytes);
            assertThat(Files.getLastModifiedTime(old)).isEqualTo(time);
            assertThat(app.configuration.getConfiguration(id) == null).isEqualTo(deleteOriginal);
            Path saved = chats.resolve(store.save(loaded, chat).getFileName());
            try (GZIPInputStream input = new GZIPInputStream(Files.newInputStream(saved))) {
                String stored = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertThat(stored).doesNotContain("providerName").contains("configurationId");
                assertThat(stored.split(id.toString(), -1)).hasSize(3);
            }
        }
    }

    @Test
    public void olderStringSelectionsBecomeUuidReferencesOnSave() throws Exception {
        UUID id = upgradeRouter();
        app.add("custom", "openrouter", "https://other.example", "other", "same");
        String prompt = "{\"name\":\"Test\",\"prompt\":\"Text\",\"modelSelectionValue\":\"openrouter|same\"}";
        AiPromptStore.PersistedState state = json.readValue("{\"savedPrompts\":[" + prompt
            + "],\"dialogState\":{\"draft\":" + prompt + "}}", AiPromptStore.PersistedState.class);
        ChatTranscriptRecord record = json.readValue("{\"selectedModelOverride\":\"openrouter|same\"}",
            ChatTranscriptRecord.class);
        AiPrompt saved = state.getSavedPrompts().get(0);
        assertThat(saved.getModelSelectionValue()).isEqualTo(id + "|same");
        assertThat(state.getDialogState().getDraft().getModelSelectionValue()).isEqualTo(id + "|same");
        assertThat(record.getSelectedModelOverride()).isEqualTo(id + "|same");
        assertThat(json.writeValueAsString(state)).doesNotContain("modelSelectionValue").contains(id.toString());
        assertThat(json.writeValueAsString(record)).doesNotContain("selectedModelOverride").contains(id.toString());

        AIModelConfiguration resolved = new ProviderScriptRequests(app.configuration).run(saved);
        assertThat(resolved.getModelSelection().getConfigurationId()).isEqualTo(id);
    }

    @Test
    public void keyAloneCreatesAnAccountButHistoricalDefaultsDoNot() {
        app.resources.setProperty(OLD_KEY, "key");
        app.resources.setProperty("ai_gemini_model_list", "edited");
        app.resources.setProperty("ai_ollama_model_allowlist", "");
        app.migrate();
        assertThat(app.configuration.getConfigurations()).extracting(AIProviderSettings::getDisplayName)
            .containsExactly("OpenRouter", "Gemini");
        for (AIProviderSettings account : app.configuration.getConfigurations()) {
            assertThat(account.getServiceAddress()).isEqualTo(account.getProvider().getDefaultAddress());
            assertThat(app.resources.isPropertySetByUser(prefix(account.getConfigurationId()) + "service_address")).isFalse();
        }
    }

    @Test
    public void defaultSelectionUsesStoredValueBeforeTheOlderPair() throws Exception {
        UUID existing = UUID.randomUUID();
        for (String value : List.of("openrouter|a|b", "", existing + "|model")) {
            app.open(app.newFolder().toPath());
            app.resources.setProperty(DEFAULT, value);
            app.resources.setProperty("ai_provider_name", "openrouter");
            app.resources.setProperty("ai_model_name", "older");
            app.resources.setProperty(OLD_KEY, "key");
            app.migrate();
            String expected = value.isEmpty() ? original() + "|older"
                : value.startsWith("openrouter") ? original() + "|a|b" : value;
            assertThat(app.configuration.getSelectedModelValue()).isEqualTo(expected);
        }
        app.open(app.newFolder().toPath());
        app.migrate();
        assertThat(app.configuration.getSelectedModelValue()).isNull();
    }

    @Test
    public void upgradePreservesIncompleteSettingsButNotDefaultsAlone() throws Exception {
        app.resources.setProperty("ai_requesty_models", "custom-model");
        app.migrate();
        app.save();
        app.restart();
        assertThat(app.configuration.getConfigurations()).hasSize(1);
        AIProviderSettings account = app.configuration.getConfigurations().get(0);
        assertThat(account.getModelListConfiguration().getLiteralModelNames()).containsExactly("custom-model");
        assertThat(account.isConfigured()).isFalse();
    }

    @Test
    public void savedSelectionsKeepTheirAccountAfterAnotherIsAdded() throws Exception {
        Files.writeString(app.directory.resolve("ai-assistant-profiles.json"),
            "[{\"id\":\"one\",\"modelConfiguration\":" + CONFIG + "}]");
        UUID id = upgradeRouter();
        app.add("openrouter", "Second", "", "key2", "same");
        app.save();
        app.restart();

        String expected = id + "|same";
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(expected);
        assertThat(new AssistantProfileStore().loadProfiles().get(0).getModelSelectionValue()).isEqualTo(expected);
        assertThat(json.readValue("{\"modelConfiguration\":" + CONFIG + "}", AiPrompt.class)
            .getModelSelectionValue()).isEqualTo(expected);
        assertThat(json.readValue("{\"modelConfigurationOverride\":" + CONFIG + "}", ChatTranscriptRecord.class)
            .getSelectedModelOverride()).isEqualTo(expected);
    }

    @Test
    public void upgradedAccountIsNotRecreatedAfterDeletion() throws Exception {
        UUID id = upgradeRouter();
        String migration = app.resources.getProperty(MIGRATION);
        app.save();
        app.restart();
        assertThat(original()).isEqualTo(id);
        app.delete(id);
        app.save();
        app.restart();
        assertThat(app.configuration.getConfigurations()).isEmpty();
        assertThat(app.resources.getProperty(MIGRATION)).isEqualTo(migration);
        assertThat(app.read("secrets.properties")).isEmpty();
    }

    @Test
    public void upgradingOnlyChangesExplicitModelReferences() throws Exception {
        UUID id = upgradeRouter();
        for (String config : List.of(CONFIG, "{}")) {
            String input = config.substring(0, config.length() - 1) + (config.equals("{}") ? "" : ",")
                + "\"thinkingEffort\":\"LOW\",\"temperature\":0.25}";
            AIModelConfiguration converted = json.readValue(input, AIModelConfiguration.class);
            String output = json.writeValueAsString(converted);
            AIModelConfiguration reopened = json.readValue(output, AIModelConfiguration.class);
            assertThat(reopened.getThinkingEffort()).isEqualTo(AiThinkingEffort.LOW);
            assertThat(reopened.getTemperature()).isEqualTo(AiTemperature.of(0.25));
            if (config.equals("{}"))
                assertThat(output).doesNotContain("modelSelection");
            else
                assertThat(reopened.getModelSelection().getSelectionValue()).isEqualTo(id + "|same");
        }
    }

    @Test
    public void missingConfigurationStaysUnavailableAfterAddingSameProvider() {
        app.resources.setProperty(DEFAULT, "openrouter|same");
        app.migrate();
        assertThat(app.configuration.getConfigurations()).isEmpty();
        app.add("openrouter", "openrouter", "", "other", "same");
        assertThat(new AiRequestConfigurationResolver(app.configuration).resolve(null).getDetail())
            .contains("same", "unavailable");
    }

    private UUID upgradeRouter() {
        app.resources.setProperty(OLD_KEY, "key");
        app.resources.setProperty(DEFAULT, "openrouter|same");
        app.migrate();
        return original();
    }

    private UUID original() {
        return app.configuration.getConfigurations().get(0).getConfigurationId();
    }

    @Test
    public void upgradePreservesTheExistingApiKeyRequirement() throws Exception {
        for (String source : List.of("fixed", "uuid", "uuid-with-override")) {
            app.open(app.newFolder().toPath());
            for (String provider : List.of("openai", "openrouter", "requesty", "custom", "gemini", "ollama")) {
                String base = existingSettings(source, provider, "");
                if (source.equals("uuid-with-override"))
                    app.resources.setProperty(base + "api_key_required",
                        Boolean.toString(List.of("custom", "ollama").contains(provider)));
            }
            for (int restart = 0; restart < 2; restart++) {
                app.save();
                app.restart();
                var accounts = app.configuration.getConfigurations();
                assertThat(accounts).hasSize(6);
                for (var account : accounts) {
                    String provider = account.getProvider().getProviderName();
                    boolean legacyOptional = List.of("custom", "ollama").contains(provider);
                    boolean optional = source.equals("uuid-with-override") ? !legacyOptional : legacyOptional;
                    assertThat(account.getApiKey()).isEmpty();
                    assertThat(account.isConfigured()).as(source + " " + provider).isEqualTo(optional);
                    assertThat(account.isApiKeyRequired()).isEqualTo(!optional);
                }
            }
        }
    }

    private String existingSettings(String source, String provider, String models) {
        String address = "https://" + provider + ".example/api";
        if (!source.equals("fixed")) {
            app.migrate();
            return prefix(app.add(provider, provider, address, null, models));
        }
        String base = "ai_" + provider + "_";
        app.resources.setProperty(base + "service_address", address);
        app.resources.setProperty(base + "models", models);
        return base;
    }

    @Test
    public void geminiUpgradeKeepsBothDiscoveryChecks() throws Exception {
        for (String source : List.of("fixed", "uuid")) {
            app.open(app.newFolder().toPath());
            existingSettings(source, "gemini", "");
            app.save();
            app.restart();

            var account = app.configuration.getConfigurations().get(0);
            var discovery = account.getDiscovery();
            assertThat(account.getModelsAddress()).isEqualTo("https://gemini.example/api/models");
            assertThat(discovery.discovery().match()).isEqualTo(json.readTree(
                "{\"supportedGenerationMethods\":{\"contains\":\"generateContent\"}}"));
            assertThat(discovery.modelIdPrefix()).isEqualTo("google/");
            assertThat(discovery.capabilitySource().value()).isEqualTo("openrouter");
            var supplementary = discovery.supplementaryMetadata();
            assertThat(supplementary.url()).isEqualTo("https://openrouter.ai/api/v1/models");
            assertThat(supplementary.headers()).containsEntry("HTTP-Referer", "https://github.com/freeplane/freeplane")
                .containsEntry("X-Title", "Freeplane");
            assertThat(supplementary.match()).isEqualTo(json.readTree("""
                {"architecture.output_modalities":{"contains":"text"},"supported_parameters":{"contains":"tools"}}"""));

            UUID id = account.getConfigurationId();
            app.resources.setProperty(prefix(id) + "capability_source", "discovery");
            app.save();
            app.restart();
            var changed = app.configuration.getConfiguration(id).getDiscovery();
            assertThat(changed.capabilitySource().value()).isEqualTo("discovery");
            assertThat(changed.supplementaryMetadata().url()).isEmpty();
        }
    }

    @Test
    public void customUpgradePreservesDiscoveryAndUsesTheDefaultCapabilityCheck() throws Exception {
        for (String source : List.of("fixed", "uuid")) {
            for (String url : List.of("absent", "", "https://other.example/catalog")) {
                app.open(app.newFolder().toPath());
                String models = "chat-*, special";
                String base = existingSettings(source, "custom", models);
                if (!url.equals("absent"))
                    app.resources.setProperty(base + "models_address", url);
                app.migrate();
                UUID id = app.configuration.getConfigurations().get(0).getConfigurationId();
                for (int restart = 0; restart < 2; restart++) {
                    app.save();
                    app.restart();
                    var account = app.configuration.getConfiguration(id);
                    assertThat(account.getModelsAddress()).isEqualTo(url.startsWith("https:")
                        ? url : "https://custom.example/api/models");
                    assertThat(app.resources.getProperty(prefix(id) + "models")).isEqualTo(models);
                    assertThat(account.getDiscovery().capabilitySource().value()).isEqualTo("openrouter");
                    assertThat(account.getDiscovery().discovery().match().isEmpty()).isTrue();
                }
                app.resources.setProperty(prefix(id) + "service_address", "https://new.example");
                assertThat(app.configuration.getConfiguration(id).getModelsAddress())
                    .isEqualTo(url.startsWith("https:") ? url : "https://new.example/models");
            }
        }
    }
}
