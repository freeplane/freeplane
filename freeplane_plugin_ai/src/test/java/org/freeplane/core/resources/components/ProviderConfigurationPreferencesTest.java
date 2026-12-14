package org.freeplane.core.resources.components;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.IDS;
import static org.freeplane.plugin.ai.model.AIProviderConfiguration.prefix;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpServer;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.event.FocusEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JTable;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.freeplane.api.swing.JFileChooser;
import org.freeplane.features.map.clipboard.MapClipboardController;
import org.freeplane.main.application.ProviderTestProperties;
import org.freeplane.plugin.ai.AIProviderConfigurationControl;
import org.freeplane.plugin.ai.model.AICapabilitySource;
import org.freeplane.plugin.ai.model.AIChatModelFactory;
import org.freeplane.plugin.ai.model.AIModelCatalog;
import org.freeplane.plugin.ai.model.AIModelDescriptor;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.model.AIProviderSettings;
import org.freeplane.plugin.ai.chat.request.AiRequestConfigurationResolver;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

public class ProviderConfigurationPreferencesTest {
    private static final String SELECT_PROVIDER = "Select provider ▾";

    @Rule public ProviderTestProperties app = new ProviderTestProperties();
    private JDialog preferences;
    private JDialog editor;
    private OptionPanel panel;
    private File file;
    private Throwable error;

    @Before
    public void setup() throws Exception {
        app.migrate();
        file = app.newFile("test.freeplaneoptions");
    }

    @After
    public void close() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            if (preferences != null)
                preferences.dispose();
        });
    }

    @Test
    public void addProviderShowsOnlyTheChosenConfiguration() throws Exception {
        open();
        onEdt(() -> {
            JButton configure = button(preferences, "Configure");
            JLabel providers = label("AI providers");
            assertThat(components(preferences, JLabel.class)).extracting(JLabel::getText).doesNotContain("AI models");
            assertThat(providers.getParent()).isSameAs(configure.getParent());
            assertThat(providers.getX() + providers.getWidth()).isLessThanOrEqualTo(configure.getX());
            assertThat(providers.getBounds().getCenterY())
                .isBetween(configure.getBounds().getMinY(), configure.getBounds().getMaxY());
            JLabel ai = label("AI");
            clickSection(ai);
            assertThat(providers.isShowing()).isFalse();
            assertThat(configure.isShowing()).isFalse();
            clickSection(ai);
            assertThat(providers.isShowing()).isTrue();
            assertThat(configure.isShowing()).isTrue();
        });
        configure(() -> {
            assertThat(editor.getTitle()).isEqualTo("Configure providers");
            assertThat(list().getModel().getSize()).isZero();
            assertThat(components(editor, JTextComponent.class)).isEmpty();
            choose("OpenRouter");
            assertThat(list().getModel().getSize()).isOne();
            assertThat(list().getSelectedIndex()).isZero();
            assertThat(field("name").getText()).isEqualTo("OpenRouter");
            assertThat(field("key").getText()).isEmpty();
            assertThat(field("service_address").getText()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
            assertThat(components(editor, JTextComponent.class)).hasSize(5);
            assertThat(field("models").isShowing()).isTrue();
        }, "OK");
        click("OK");
        assertThat(app.configuration.getConfigurations()).hasSize(1);
    }

    @Test
    public void providerNameCheckboxFollowsConfigureAndDefaultsToChecked() throws Exception {
        add("First");
        var configurations = app.configuration.savedProperties();
        open();
        onEdt(() -> {
            JButton configure = button(preferences, "Configure");
            JLabel visibility = label("Show provider name in model selector");
            assertThat(visibility.getParent()).isSameAs(configure.getParent());
            int belowButton = configure.getY() + configure.getHeight();
            assertThat(visibility.getY()).isGreaterThanOrEqualTo(belowButton);
            assertThat(configure.getParent().getComponents()).noneMatch(component ->
                component.isShowing() && component.getY() >= belowButton
                    && component.getBounds().getCenterY() < visibility.getY());
            assertThat(providerNameCheckbox().isSelected()).isTrue();
            providerNameCheckbox().doClick(0);
        });
        click("Cancel");

        open();
        onEdt(() -> {
            assertThat(providerNameCheckbox().isSelected()).isTrue();
            providerNameCheckbox().doClick(0);
        });
        click("OK");
        app.restart();
        open();
        onEdt(() -> assertThat(providerNameCheckbox().isSelected()).isFalse());
        click("Save");
        assertThat(app.read(file.getName())).containsEntry("ai_show_provider_name_in_model_selector", "false");
        click("Defaults");
        onEdt(() -> assertThat(providerNameCheckbox().isSelected()).isTrue());
        click("Load");
        onEdt(() -> assertThat(providerNameCheckbox().isSelected()).isFalse());
        click("Defaults");
        click("OK");
        assertThat(app.configuration.savedProperties()).isEqualTo(configurations);
        assertThat(app.resources.getBooleanProperty("ai_show_provider_name_in_model_selector")).isTrue();
    }

    private JCheckBox providerNameCheckbox() {
        JLabel visibility = label("Show provider name in model selector");
        return components(visibility.getParent(), JCheckBox.class).stream().filter(box -> {
            var bounds = SwingUtilities.convertRectangle(box.getParent(), box.getBounds(), visibility.getParent());
            return bounds.contains(bounds.getCenterX(), visibility.getBounds().getCenterY()) && box.isShowing();
        }).findFirst().orElseThrow();
    }

    @Test
    public void customConfigurationsKeepSeparateNamesAndModelListAddresses() throws Exception {
        open();
        configure(() -> {
            for (String name : List.of("First", "Second")) {
                if (list().getModel().getSize() == 0)
                    choose("Custom");
                else
                    choose("Custom", "Add another");
                keyRequired().doClick(0);
                edit("name", name);
                edit("service_address", "https://" + name + ".example");
                edit("models_address", "https://" + name + ".example/catalog");
                edit("models", "same");
            }
            editor.validate();
            for (String text : List.of(SELECT_PROVIDER, "Copy UUID", "Delete")) {
                JButton button = button(editor, text);
                assertThat(button.isShowing()).isTrue();
                assertThat(button.getWidth()).isGreaterThanOrEqualTo(button.getPreferredSize().width);
                assertThat(button.getVisibleRect().getSize()).isEqualTo(button.getSize());
            }
            list().setSelectedIndex(0);
            assertThat(field("models_address").getText()).isEqualTo("https://First.example/catalog");
        }, "OK");
        click("OK");
        app.restart();
        assertThat(app.configuration.getConfigurations()).extracting(AIProviderSettings::getModelsAddress)
            .containsExactly("https://First.example/catalog", "https://Second.example/catalog");
        assertThat(new AIModelCatalog(app.configuration).getAvailableModels(false))
            .extracting(AIModelDescriptor::getDisplayName).containsExactly("First: same", "Second: same");
    }

    @Test
    public void choosingAnExistingConfigurationDoesNotAddAnother() throws Exception {
        UUID first = add("OpenRouter");
        app.add("requesty", "Other", "https://requesty.example", "other", "model");
        app.configuration.setSelectedModelValue(first + "|model");
        open();
        configure(() -> {
            button(editor, SELECT_PROVIDER).doClick(0);
            MenuSelectionManager menus = MenuSelectionManager.defaultManager();
            JPopupMenu menu = (JPopupMenu) menus.getSelectedPath()[0];
            menus.clearSelectedPath();
            var group = ((JMenu) item(menu, "OpenAI-compatible")).getPopupMenu();
            var choices = ((JMenu) item(group, "OpenRouter")).getPopupMenu();
            assertThat(components(choices, JMenuItem.class)).extracting(JMenuItem::getText)
                .containsExactly("OpenRouter", "Add another");
            choose("OpenRouter", "OpenRouter");
            assertThat(list().getModel().getSize()).isEqualTo(2);
            assertThat(list().getSelectedValue()).isEqualTo(first);
            choose("OpenRouter", "Add another");
            assertThat(list().getSelectedIndex()).isEqualTo(2);
            assertThat(field("name").getText()).isEqualTo("OpenRouter 2");
            edit("name", "Work");
            edit("key", "changed");
            list().setSelectedIndex(0);
            assertThat(field("key").getText()).isEqualTo("OpenRouter-key");
            list().setSelectedIndex(2);
            assertThat(field("name").getText()).isEqualTo("Work");
            assertThat(field("key").getText()).isEqualTo("changed");
        }, "OK");
        click("OK");
        app.restart();
        var accounts = app.configuration.getConfigurations();
        assertThat(accounts).extracting(a -> a.getProvider().getProviderName()).containsExactly("openrouter", "requesty", "openrouter");
        assertThat(accounts).extracting(AIProviderSettings::getConfigurationId).doesNotHaveDuplicates();
        assertThat(account(first).getApiKey()).isEqualTo("OpenRouter-key");
        assertThat(accounts.get(2).getApiKey()).isEqualTo("changed");
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(first + "|model");
    }

    @Test
    public void copyUuidCopiesOnlyTheChosenConfigurationUuid() throws Exception {
        add("Same");
        UUID second = add("Same");
        MapClipboardController clipboard = mock(MapClipboardController.class);
        when(app.mode.getExtension(MapClipboardController.class)).thenReturn(clipboard);
        open();
        configure(() -> {
            list().setSelectedIndex(1);
            button(editor, "Copy UUID").doClick(0);
            edit("name", "Changed");
            button(editor, "Copy UUID").doClick(0);
        }, "Cancel");
        ArgumentCaptor<Transferable> copied = ArgumentCaptor.forClass(Transferable.class);
        verify(clipboard, org.mockito.Mockito.times(2)).setClipboardContents(copied.capture());
        for (Transferable value : copied.getAllValues())
            assertThat(value.getTransferData(DataFlavor.stringFlavor)).isEqualTo(second.toString());
        assertThat(app.configuration.getSelectedModelValue()).isNull();
    }

    @Test
    public void providerDialogCancelKeepsPreviouslyAcceptedEdits() throws Exception {
        UUID id = add("First");
        app.configuration.setSelectedModelValue(id + "|model");
        open();
        configure(() -> {
            edit("name", "Accepted");
            edit("key", "new-key");
        }, "OK");
        assertThat(account(id).getApiKey()).isEqualTo("First-key");
        assertThat(account(id).getDisplayName()).isEqualTo("First");
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(id + "|model");
        configure(() -> {
            assertThat(field("name").getText()).isEqualTo("Accepted");
            assertThat(field("key").getText()).isEqualTo("new-key");
            edit("name", "Discarded");
            delete("Yes");
        }, "Cancel");
        configure(() -> {
            assertThat(field("name").getText()).isEqualTo("Accepted");
            assertThat(field("key").getText()).isEqualTo("new-key");
        }, "OK");
        click("OK");
        assertThat(account(id).getApiKey()).isEqualTo("new-key");
        assertThat(account(id).getDisplayName()).isEqualTo("Accepted");
    }

    @Test
    public void emptyAndDuplicateNamesRemainDistinctAfterReopening() throws Exception {
        UUID one = add("One");
        UUID two = add("Two");
        for (String name : List.of("Shared", "")) {
            String label = name.isEmpty() ? "OpenRouter" : name;
            open();
            configure(() -> {
                edit("name", name);
                list().setSelectedIndex(1);
                edit("name", name);
            }, "OK");
            click("OK");
            app.restart();
            open();
            configure(() -> {
                choose("OpenRouter", label + " 2");
                assertThat(list().getSelectedValue()).isEqualTo(two);
                assertThat(field("name").getText()).isEqualTo(name);
                choose("OpenRouter", label + " 1");
                assertThat(list().getSelectedValue()).isEqualTo(one);
                assertThat(field("name").getText()).isEqualTo(name);
            }, "Cancel");
            click("Cancel");
            assertThat(new AIModelCatalog(app.configuration).getAvailableModels(false))
                .extracting(AIModelDescriptor::getDisplayName).containsExactly(label + " 1: model", label + " 2: model");
        }
    }

    @Test
    public void dialogDefaultsLeaveProviderConfigurationsUnchanged() throws Exception {
        UUID first = add("First");
        add("Second");
        var expected = app.configuration.savedProperties();
        expected.put(prefix(first) + "name", "Edited");
        open();
        configure(() -> edit("name", "Edited"), "OK");
        onEdt(() -> unrelated().setText("edited"));
        click("Defaults");
        assertThat(unrelated().getText()).isEqualTo("default");
        configure(() -> assertThat(field("name").getText()).isEqualTo("Edited"), "OK");
        click("OK");
        app.restart();
        assertThat(app.configuration.savedProperties()).isEqualTo(expected);
    }

    @Test
    public void fieldResetAffectsOnlyTheChosenAccountField() throws Exception {
        UUID first = app.add("openrouter", "A", "https://openrouter.ai/other", "A-key", "model");
        add("B");
        var expected = app.configuration.savedProperties();
        for (String action : List.of("Cancel", "OK")) {
            open();
            configure(() -> {
                resetAddress();
                assertThat(field("service_address").getText()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
            }, "OK");
            click(action);
            if (action.equals("OK"))
                expected.remove(prefix(first) + "service_address");
            assertThat(app.configuration.savedProperties()).isEqualTo(expected);
        }
    }

    @Test
    public void replacingOrClearingAKeyChangesBothLocalUuids() throws Exception {
        UUID id = app.add("openrouter", "A", "https://one.example", null, "model");
        UUID previous = null;
        for (String key : List.of("first", "replacement", "", "replacement")) {
            open();
            configure(() -> edit("key", key), "OK");
            click("OK");
            app.restart();
            UUID current = savedKeyUuid(id);
            assertThat(current).isNotEqualTo(previous);
            assertThat(account(id).getApiKey()).isEqualTo(key);
            previous = current;
        }

        open();
        configure(() -> edit("key", "discarded"), "OK");
        click("Cancel");
        assertThat(savedKeyUuid(id)).isEqualTo(previous);
        open();
        configure(() -> {
            changeAddress("https://one.example/path");
            edit("service_address", "https://two.example");
            answerKeyDeletion("No", this::leaveAddress);
        }, "OK");
        click("OK");
        assertThat(savedKeyUuid(id)).isEqualTo(previous);
        open();
        configure(() -> {
            edit("service_address", "https://two.example");
            answerKeyDeletion("Yes", this::leaveAddress);
            edit("key", "replacement");
        }, "OK");
        click("OK");
        assertThat(savedKeyUuid(id)).isNotEqualTo(previous);
        open();
        configure(() -> delete("Yes"), "OK");
        click("OK");
        assertThat(app.read("auto.properties")).doesNotContainKey(prefix(id) + "key_uuid");
        assertThat(app.read("secrets.properties")).doesNotContainKey(prefix(id) + "secret_key_uuid");

        UUID upgraded = add("Existing");
        open();
        configure(() -> edit("key", ""), "OK");
        click("OK");
        savedKeyUuid(upgraded);
        assertThat(app.read("secrets.properties")).doesNotContainKey(prefix(upgraded) + "key");
    }

    private UUID savedKeyUuid(UUID id) throws Exception {
        String ordinary = prefix(id) + "key_uuid";
        String secret = prefix(id) + "secret_key_uuid";
        Properties settings = app.read("auto.properties");
        UUID value = UUID.fromString(settings.getProperty(ordinary));
        assertThat(value).isNotEqualTo(id);
        assertThat(settings).doesNotContainKey(secret);
        assertThat(app.read("secrets.properties")).containsEntry(secret, value.toString()).doesNotContainKey(ordinary);
        return value;
    }

    @Test
    public void clearingAReplacementCannotRestoreAMismatchedKey() throws Exception {
        UUID id = add("Changed");
        String prefix = prefix(id);
        app.resources.setProperty(prefix + "key_uuid", UUID.randomUUID().toString());
        app.save();
        app.restart();

        open();
        configure(() -> {
            assertThat(field("key").getText()).isEmpty();
            edit("key", "replacement");
            edit("key", "");
        }, "OK");
        click("OK");
        app.restart();

        savedKeyUuid(id);
        assertThat(account(id).getApiKey()).isEmpty();
        assertThat(app.read("secrets.properties")).doesNotContainKey(prefix + "key");
    }

    @Test
    public void preferencesFilesCannotSupplyKeyUuids() throws Exception {
        UUID id = add("A");
        open();
        configure(() -> edit("key", "local"), "OK");
        click("OK");
        UUID local = savedKeyUuid(id);

        open();
        click("Save");
        Properties incoming = app.read(file.getName());
        String prefix = prefix(id);
        assertThat(incoming).doesNotContainKeys(prefix + "key", prefix + "key_uuid", prefix + "secret_key_uuid");
        String injected = UUID.randomUUID().toString();
        incoming.setProperty(prefix + "key_uuid", injected);
        incoming.setProperty(prefix + "secret_key_uuid", injected);
        incoming.setProperty(prefix + "key", "injected");
        write(incoming);
        click("Load");
        click("OK");
        assertThat(savedKeyUuid(id)).isEqualTo(local);
        assertThat(account(id).getApiKey()).isEqualTo("local");

        incoming.setProperty(prefix + "service_address", "https://other.example");
        write(incoming);
        open();
        click("Load");
        click("OK");
        app.restart();
        assertThat(savedKeyUuid(id)).isNotIn(local, UUID.fromString(injected));
        assertThat(account(id).getApiKey()).isEmpty();
    }

    @Test
    public void loadingADeletedConfigurationCannotRestoreItsOldKey() throws Exception {
        UUID id = add("Original");
        Properties imported = exportAccount(id);
        imported.setProperty(prefix(id) + "service_address", "https://other.example");
        write(imported);
        app.save();
        var secrets = app.directory.resolve("secrets.properties");
        byte[] beforeDeletion = Files.readAllBytes(secrets);

        open();
        configure(() -> delete("Yes"), "OK");
        click("OK");
        Files.write(secrets, beforeDeletion);
        app.restart();
        assertThat(account(id)).isNull();

        open();
        click("Load");
        configure(() -> assertThat(field("key").getText()).isEmpty(), "OK");
        click("OK");
        app.restart();
        assertThat(account(id).getServiceAddress()).isEqualTo("https://other.example");
        assertThat(account(id).getApiKey()).isEmpty();
        assertThat(app.read("secrets.properties")).doesNotContainKey(prefix(id) + "key");
        savedKeyUuid(id);

        Files.write(secrets, beforeDeletion);
        app.restart();
        assertThat(account(id).getApiKey()).isEmpty();
    }

    @Test
    public void firstServiceAddressRequiresConfirmationToClearTheKey() throws Exception {
        app.open(app.newFolder().toPath());
        app.resources.setProperty("ai_custom_key", "private-key");
        app.migrate();
        UUID migrated = app.configuration.getConfigurations().get(0).getConfigurationId();
        UUID custom = app.add("custom", "New", "", null, "");
        UUID router = app.add("openrouter", "Reset", "", "private-key", "");

        open();
        configure(() -> {
            String address = "https://first.example";
            checkFirstAddress(() -> changeAddress(address), address, address);
            list().setSelectedValue(custom, true);
            edit("key", "private-key");
            checkFirstAddress(() -> changeAddress(address), address, address);
            list().setSelectedValue(router, true);
            checkFirstAddress(this::resetAddress, AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS, "https://openrouter.ai");
        }, "OK");
        click("OK");
        app.restart();
        for (UUID id : List.of(migrated, custom, router)) {
            assertThat(account(id).getServiceAddress()).isNotEmpty();
            assertThat(account(id).getApiKey()).isEmpty();
            savedKeyUuid(id);
        }
    }

    private void checkFirstAddress(Runnable apply, String address, String origin) {
        answerKeyDeletion("No", apply, "Empty address", origin);
        assertThat(field("service_address").getText()).isEmpty();
        assertThat(field("key").getText()).isEqualTo("private-key");
        answerKeyDeletion("Yes", apply);
        assertThat(field("service_address").getText()).isEqualTo(address);
        assertThat(field("key").getText()).isEmpty();
    }

    @Test
    public void resetToAnotherOriginRequiresConfirmationToClearTheKey() throws Exception {
        UUID id = app.add("openrouter", "A", "https://other.example/path", "private-key", "model");
        UUID other = add("B");
        for (String action : List.of("Cancel", "OK")) {
            open();
            configure(() -> {
                answerKeyDeletion("No", this::resetAddress, "https://other.example", "https://openrouter.ai");
                assertThat(field("service_address").getText()).isEqualTo("https://other.example/path");
                assertThat(field("key").getText()).isEqualTo("private-key");
                answerKeyDeletion("Yes", this::resetAddress);
                assertThat(field("service_address").getText()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
                assertThat(field("key").getText()).isEmpty();
                assertThat(field("models").getText()).isEqualTo("model");
            }, "OK");
            click(action);
            if (action.equals("Cancel"))
                assertThat(account(id).getApiKey()).isEqualTo("private-key");
        }
        app.restart();
        assertThat(account(id).getServiceAddress()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
        assertThat(account(id).getApiKey()).isEmpty();
        assertThat(account(other).getApiKey()).isEqualTo("B-key");
    }

    @Test
    public void clearingTheEffectiveAddressRequiresConfirmationWithAKey() throws Exception {
        List<String> providers = List.of("openai", "openrouter", "requesty", "gemini", "custom", "ollama");
        for (String provider : providers)
            app.add(provider, provider, "https://other.example", "private-key", "");
        open();
        configure(() -> {
            for (int index = 0; index < providers.size(); index++) {
                list().setSelectedIndex(index);
                answerKeyDeletion("No", () -> changeAddress(""), "https://other.example", "Empty address");
                assertThat(field("key").getText()).isEqualTo("private-key");
                assertThat(field("service_address").getText()).isEqualTo("https://other.example");
                answerKeyDeletion("Yes", () -> changeAddress("   "));
                assertThat(field("key").getText()).isEmpty();
                assertThat(field("service_address").getText()).isEmpty();
                changeAddress("https://other.example");
                if (List.of("custom", "ollama").contains(providers.get(index))) {
                    edit("key", "private-key");
                    answerKeyDeletion("Yes", this::resetAddress);
                }
                else
                    changeAddress("");
            }
        }, "OK");
        click("OK");
        app.restart();
        assertThat(app.configuration.getConfigurations()).hasSize(6).allSatisfy(account -> {
            assertThat(account.getServiceAddress()).isEmpty();
            assertThat(account.getApiKey()).isEmpty();
        });
    }

    @Test
    public void clearingAnAddressKeepsItBlankUntilReset() throws Exception {
        open();
        configure(() -> {
            choose("OpenRouter");
            assertThat(field("service_address").getText()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
            keyRequired().doClick(0);
            edit("service_address", "");
            choose("Custom");
            list().setSelectedIndex(0);
            assertThat(field("service_address").getText()).isEmpty();
        }, "OK");
        click("Save");
        click("OK");
        app.restart();
        UUID id = app.configuration.getConfigurations().get(0).getConfigurationId();
        String address = prefix(id) + "service_address";
        assertThat(app.read("auto.properties")).containsEntry(address, "");
        assertThat(app.read(file.getName())).containsEntry(address, "");
        app.resources.removeUserProperty(address);
        open();
        click("Load");
        configure(() -> {
            assertThat(field("service_address").getText()).isEmpty();
            assertThat(keyRequired().isSelected()).isFalse();
            resetAddress();
            assertThat(field("service_address").getText()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
        }, "OK");
        click("OK");
        app.restart();
        assertThat(app.read("auto.properties")).doesNotContainKey(address);
        assertThat(account(id).getServiceAddress()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
    }

    @Test
    public void blankServiceAddressBlocksModelsAndRequests() throws Exception {
        UUID id = add("First");
        app.resources.removeUserProperty(prefix(id) + "service_address");
        app.configuration.setSelectedModelValue(id + "|model");
        open();
        configure(() -> {
            assertThat(field("service_address").getText()).isEqualTo(AIChatModelFactory.DEFAULT_OPENROUTER_SERVICE_ADDRESS);
            keyRequired().doClick(0);
            answerKeyDeletion("Yes", () -> changeAddress(""));
        }, "OK");
        click("OK");
        app.restart();
        assertThat(account(id).isApiKeyRequired()).isFalse();
        AIModelCatalog catalog = new AIModelCatalog(app.configuration);
        assertThat(catalog.getAvailableModels(false)).isEmpty();
        assertThat(catalog.getAvailableModels(true)).isEmpty();
        assertThat(new AiRequestConfigurationResolver(app.configuration).resolve(null).getDetail())
            .contains("service address");
        assertThatThrownBy(() -> AIChatModelFactory.createChatLanguageModel(app.configuration))
            .isInstanceOf(IllegalArgumentException.class);
        app.resources.setProperty(prefix(id) + "key", "private-key");
        assertThat(catalog.getAvailableModels(true)).isEmpty();
        assertThatThrownBy(() -> AIChatModelFactory.createChatLanguageModel(app.configuration))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void manualAddressCheckWaitsUntilEditingEnds() throws Exception {
        add("First");
        add("Second");
        open();
        configure(() -> {
            edit("service_address", "https://new");
            edit("service_address", "");
            changeAddress("https://first.example/path");
            assertThat(field("key").getText()).isEqualTo("First-key");
            edit("service_address", "https://new.example");
            answerKeyDeletion("Yes", this::leaveAddress);
            assertThat(field("key").getText()).isEmpty();
            edit("key", "private-key");
            edit("service_address", "https://third.example");
            answerKeyDeletion("No", () -> list().setSelectedIndex(1));
            assertThat(field("key").getText()).isEqualTo("Second-key");
            list().setSelectedIndex(0);
            assertThat(field("service_address").getText()).isEqualTo("https://new.example");
            edit("service_address", "https://unfinished.example");
            answerKeyDeletion("No", this::resetAddress, "https://new.example", "https://openrouter.ai");
        }, "OK");
        onEdt(() -> modal(preferences, "Configure", dialog -> {
            editor = dialog;
            edit("service_address", "https://third.example");
            answerKeyDeletion("Yes", () -> editor.getRootPane().getDefaultButton().doClick(0));
        }));
        configure(() -> {
            assertThat(field("service_address").getText()).isEqualTo("https://third.example");
            assertThat(field("key").getText()).isEmpty();
        }, "Cancel");
        click("Cancel");
    }

    @Test
    public void discardingAnAddressEditDoesNotPromptForKeyDeletion() throws Exception {
        add("First");
        open();
        configure(() -> edit("service_address", "https://new.example"), "Cancel");
        onEdt(() -> modal(preferences, "Configure", dialog -> {
            editor = dialog;
            edit("service_address", "https://new.example");
            editor.dispatchEvent(new WindowEvent(editor, WindowEvent.WINDOW_CLOSING));
        }));
        configure(() -> {
            assertThat(field("service_address").getText()).isEqualTo("https://First.example");
            assertThat(field("key").getText()).isEqualTo("First-key");
        }, "Cancel");
        click("Cancel");
    }

    @Test
    public void manualOriginChangeRequiresConfirmationToClearTheKey() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        List<String> keys = new CopyOnWriteArrayList<>();
        server.createContext("/", exchange -> {
            try (exchange) {
                keys.add(exchange.getRequestHeaders().getFirst("Authorization"));
                exchange.sendResponseHeaders(404, -1);
            }
        });
        server.start();
        try {
            String address = "http://127.0.0.1:" + server.getAddress().getPort();
            String previous = "http://127.0.0.1:1234";
            UUID id = app.add("custom", "A", previous, "private-key", "");
            open();
            configure(() -> {
                changeAddress(previous + "/path");
                edit("service_address", address + "/path");
                answerKeyDeletion("No", this::leaveAddress, previous, address);
                assertThat(field("service_address").getText()).isEqualTo(previous + "/path");
                assertThat(field("key").getText()).isEqualTo("private-key");
                answerKeyDeletion("Yes", () -> changeAddress(address + "/path"));
                assertThat(field("service_address").getText()).isEqualTo(address + "/path");
                assertThat(field("key").getText()).isEmpty();
                changeAddress(previous);
                changeAddress(address + "/v1");
                edit("key", "replacement");
            }, "OK");
            assertThat(account(id).getApiKey()).isEqualTo("private-key");
            assertThat(keys).isEmpty();
            click("OK");
            new AIModelCatalog(app.configuration).getAvailableModels(true);
            assertThat(keys).containsExactly("Bearer replacement");
        }
        finally {
            server.stop(0);
        }
    }

    private void resetAddress() {
        components(field("service_address").getParent(), JButton.class).get(0).doClick(0);
    }

    private void changeAddress(String address) {
        edit("service_address", address);
        leaveAddress();
    }

    private void leaveAddress() {
        JTextComponent address = field("service_address");
        KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(address,
            new FocusEvent(address, FocusEvent.FOCUS_LOST, false, field("key")));
    }

    private void answerKeyDeletion(String answer, Runnable change, String... expected) {
        modal(editor, change, dialog -> {
            List<String> labels = components(dialog, JLabel.class).stream().map(JLabel::getText)
                .filter(java.util.Objects::nonNull).toList();
            assertThat(labels).contains("Delete the API key?");
            String message = String.join(" ", labels);
            assertThat(message).doesNotContain("private-key");
            for (String value : expected)
                assertThat(message).contains(value);
            button(dialog, answer).doClick(0);
        });
    }

    @Test
    public void preferencesExportContainsConfigurationsButNotApiKeys() throws Exception {
        UUID original = add("First");
        open();
        configure(() -> {
            choose("OpenRouter", "Add another");
            edit("key", "pending-key");
        }, "OK");
        onEdt(() -> {
            components(preferences, javax.swing.JPasswordField.class).get(0).setText("mcp-secret");
            unrelated().setText("included");
        });
        click("Save");
        click("Cancel");
        Properties exported = app.read(file.getName());
        List<UUID> ids = AIProviderConfiguration.ids(exported.getProperty(IDS));
        assertThat(ids).hasSize(2).startsWith(original);
        assertThat(Files.readString(file.toPath(), java.nio.charset.StandardCharsets.ISO_8859_1))
            .doesNotContain("First-key", "pending-key", "mcp-secret", "ai_mcp_token", "_key=");
        assertThat(exported).doesNotContainKey("ai_provider_migration_id");
        assertThat(exported).containsEntry("other", "included").containsEntry(prefix(ids.get(1)) + "provider", "openrouter");
        app.open(app.newFolder().toPath());
        app.migrate();
        open();
        click("Load");
        click("OK");
        assertThat(app.configuration.getConfigurations()).extracting(AIProviderSettings::getConfigurationId)
            .containsExactlyElementsOf(ids);
        assertThat(app.configuration.getConfigurations()).extracting(AIProviderSettings::getApiKey).containsOnly("");
        assertThat(account(original).getDisplayName()).isEqualTo("First");
    }

    @Test
    public void loadingOlderPreferencesSkipsProviderSettingsAndTellsTheUser() throws Exception {
        UUID id = add("First");
        Properties old = new Properties();
        old.setProperty("ai_openrouter_key", "different");
        old.setProperty("ai_openrouter_service_address", "https://other.example");
        old.setProperty("other", "loaded");
        write(old);
        open();
        configure(() -> edit("name", "Edited"), "OK");
        onEdt(() -> modal(preferences, "Load", notice -> {
            assertThat(components(notice, JLabel.class)).extracting(JLabel::getText)
                .anyMatch(text -> text != null && text.contains("Provider settings were not loaded"));
            button(notice, "OK").doClick(0);
        }));
        assertThat(unrelated().getText()).isEqualTo("loaded");
        configure(() -> assertThat(field("name").getText()).isEqualTo("Edited"), "OK");
        click("OK");
        app.restart();
        assertThat(app.resources.getProperty("other")).isEqualTo("loaded");
        assertThat(app.configuration.getConfigurations()).hasSize(1);
        assertThat(account(id).getDisplayName()).isEqualTo("Edited");
        assertThat(account(id).getApiKey()).isEqualTo("First-key");
        assertThat(account(id).getServiceAddress()).isEqualTo("https://First.example");
    }

    @Test
    public void loadUpdatesMatchingUuidsAndAppendsNewOnesInFileOrder() throws Exception {
        UUID a = add("A"), b = add("B"), c = add("C"), d = UUID.randomUUID(), e = UUID.randomUUID();
        var original = app.configuration.savedProperties();
        Properties incoming = new Properties();
        incoming.setProperty(IDS, d + "," + c + "," + e + "," + a);
        for (UUID id : List.of(d, c, e, a)) {
            incoming.setProperty(prefix(id) + "provider", "openrouter");
            incoming.setProperty(prefix(id) + "name", "new-" + id);
        }
        write(incoming);
        open();
        click("Load");
        click("Cancel");
        assertThat(app.configuration.savedProperties()).isEqualTo(original);
        open();
        click("Load");
        click("OK");
        app.restart();
        assertThat(app.configuration.getConfigurations()).extracting(AIProviderSettings::getConfigurationId)
            .containsExactly(a, b, c, d, e);
        assertThat(account(a).getDisplayName()).isEqualTo("new-" + a);
        assertThat(account(c).getDisplayName()).isEqualTo("new-" + c);
        assertThat(account(b).getApiKey()).isEqualTo("B-key");
        assertThat(account(b).getDisplayName()).isEqualTo("B");
    }

    @Test
    public void loadKeepsTheKeyWhenOnlyNameAndModelsChange() throws Exception {
        UUID id = add("First");
        Properties incoming = exportAccount(id);
        incoming.setProperty(prefix(id) + "name", "Second");
        incoming.setProperty(prefix(id) + "models", "new");
        write(incoming);
        open();
        click("Load");
        click("OK");
        app.restart();
        assertThat(account(id).getDisplayName()).isEqualTo("Second");
        assertThat(account(id).getModelListConfiguration().getLiteralModelNames()).containsExactly("new");
        assertThat(account(id).getApiKey()).isEqualTo("First-key");
    }

    @Test
    public void loadClearsTheKeyWhenProviderOrAddressChanges() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        List<String> requests = new CopyOnWriteArrayList<>();
        server.createContext("/", exchange -> {
            try (exchange) {
                requests.add(exchange.getRequestURI() + ":" + exchange.getRequestHeaders().getFirst("Authorization"));
                exchange.sendResponseHeaders(404, -1);
            }
        });
        server.start();
        try {
            String address = "http://127.0.0.1:" + server.getAddress().getPort();
            for (String field : List.of("service_address", "models_address", "provider")) {
                requests.clear();
                checkImportedChange(field, address, requests);
            }
        }
        finally {
            server.stop(0);
        }
    }

    private void checkImportedChange(String field, String address, List<String> requests) throws Exception {
        app.open(app.newFolder().toPath());
        app.migrate();
        UUID id = app.add("custom", "First", address + "/original", "original", "");
        Properties incoming = exportAccount(id);
        String replacement = field.equals("provider") ? "openrouter" : address + "/imported";
        incoming.setProperty(prefix(id) + field, replacement);
        incoming.setProperty(prefix(id) + "key", "injected");
        write(incoming);
        for (String action : List.of("Cancel", "OK")) {
            open();
            click("Load");
            configure(() -> assertThat(field("key").getText()).isEmpty(), "Cancel");
            assertThat(account(id).getApiKey()).isEqualTo("original");
            assertThat(requests).isEmpty();
            click(action);
            assertThat(account(id).getApiKey()).isEqualTo(action.equals("OK") ? "" : "original");
        }
        app.restart();
        assertThat(app.resources.getProperty(prefix(id) + field)).isEqualTo(replacement);
        assertThat(app.read("secrets.properties")).doesNotContainKey(prefix(id) + "key");
        new AIModelCatalog(app.configuration).getAvailableModels(true);
        if (field.equals("provider"))
            assertThat(requests).isEmpty();
        else
            assertThat(requests).containsExactly(field.equals("service_address") ? "/imported/models:null" : "/imported:null");
    }

    @Test
    public void newAccountKeyIsStoredOnlyInSecretsFile() throws Exception {
        open();
        configure(() -> {
            choose("OpenRouter");
            edit("key", "first-key");
            choose("OpenRouter", "Add another");
            edit("key", "second-key");
        }, "OK");
        click("OK");
        app.restart();
        List<UUID> ids = AIProviderConfiguration.ids(app.resources.getProperty(IDS));
        String first = prefix(ids.get(0)) + "key";
        String second = prefix(ids.get(1)) + "key";
        assertThat(app.read("auto.properties")).doesNotContainKeys(first, second)
            .doesNotContainValue("first-key").doesNotContainValue("second-key");
        assertThat(app.read("secrets.properties")).containsEntry(first, "first-key").containsEntry(second, "second-key");
        open();
        configure(() -> delete("Yes"), "OK");
        click("OK");
        assertThat(app.read("secrets.properties")).doesNotContainKey(first).containsEntry(second, "second-key");
    }

    @Test
    public void cancelKeepsSavedConfigurationsAndKeys() throws Exception {
        UUID first = add("First");
        add("Second");
        app.configuration.setSelectedModelValue(first + "|model");
        var original = app.configuration.savedProperties();
        open();
        configure(() -> {
            edit("name", "changed");
            edit("key", "changed");
            list().setSelectedIndex(1);
            delete("Yes");
            choose("Custom");
        }, "OK");
        click("Cancel");
        open();
        configure(() -> assertThat(list().getModel().getSize()).isEqualTo(2), "Cancel");
        assertThat(app.configuration.savedProperties()).isEqualTo(original);
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(first + "|model");
    }

    @Test
    public void onlyConfirmedDeletionAppliedWithOkRemovesTheConfiguration() throws Exception {
        UUID first = add("First");
        UUID second = add("Second");
        app.configuration.setSelectedModelValue(first + "|model");
        open();
        configure(() -> {
            delete("No");
            assertThat(list().getSelectedValue()).isEqualTo(first);
            delete("Yes");
            assertThat(list().getModel().getSize()).isOne();
        }, "OK");
        click("OK");
        app.restart();
        assertThat(account(first)).isNull();
        assertThat(account(second).getApiKey()).isEqualTo("Second-key");
        assertThat(app.configuration.getSelectedModelValue()).isEqualTo(first + "|model");
        assertThat(new AiRequestConfigurationResolver(app.configuration).resolve(null).getDetail()).contains("unavailable");
        open();
        configure(() -> choose("OpenRouter", "Second"), "Cancel");
    }

    private UUID add(String name) {
        return app.add("openrouter", name, "https://" + name + ".example", name + "-key", "model");
    }

    private AIProviderSettings account(UUID id) {
        return app.configuration.getConfiguration(id);
    }

    private Properties exportAccount(UUID id) {
        Properties data = new Properties();
        data.putAll(app.configuration.savedProperties());
        data.remove(prefix(id) + "key");
        return data;
    }

    private void write(Properties data) throws Exception {
        try (var output = Files.newOutputStream(file.toPath())) {
            data.store(output, "");
        }
    }

    private void open() throws Exception {
        onEdt(() -> {
            try {
                app.resources.setDefaultProperty("other", "default");
                preferences = new JDialog();
                OptionPanelBuilder builder = new OptionPanelBuilder();
                builder.load(new StringReader("<preferences_structure><tabbed_pane><tab name='plugins'>"
                    + "<string name='other'/></tab></tabbed_pane></preferences_structure>"));
                builder.load(AIProviderConfigurationControl.class.getResource("preferences.xml"));
                AIProviderConfigurationControl.register(builder);
                panel = new OptionPanel(preferences, (values, removals) -> {
                    PreferencesDialogLauncher.applyPreferenceChanges(app.resources, values, removals);
                    app.save();
                });
                panel.buildPanel(builder.getRoot());
                panel.setProperties();
                JFileChooser chooser = mock(JFileChooser.class);
                when(chooser.getSelectedFile()).thenReturn(file);
                when(chooser.showSaveDialog(preferences)).thenReturn(JFileChooser.APPROVE_OPTION);
                when(chooser.showOpenDialog(preferences)).thenReturn(JFileChooser.APPROVE_OPTION);
                Field field = OptionPanel.class.getDeclaredField("fileChooser");
                field.setAccessible(true);
                field.set(panel, chooser);
                preferences.pack();
                preferences.setVisible(true);
            }
            catch (Exception ex) {
                throw new AssertionError(ex);
            }
        });
    }

    private void configure(Runnable edits, String action) throws Exception {
        onEdt(() -> modal(preferences, "Configure", dialog -> {
            editor = dialog;
            edits.run();
            button(editor, action).doClick(0);
        }));
    }

    private void delete(String answer) {
        modal(editor, "Delete", dialog -> button(dialog, answer).doClick(0));
    }

    private void modal(JDialog owner, String trigger, Consumer<JDialog> action) {
        modal(owner, () -> button(owner, trigger).doClick(0), action);
    }

    private void modal(JDialog owner, Runnable trigger, Consumer<JDialog> action) {
        SwingUtilities.invokeLater(() -> {
            try {
                JDialog dialog = Arrays.stream(owner.getOwnedWindows()).filter(Window::isShowing)
                    .filter(JDialog.class::isInstance).map(JDialog.class::cast).findFirst().orElseThrow();
                action.accept(dialog);
            }
            catch (Throwable ex) {
                error = ex;
                for (Window child : owner.getOwnedWindows())
                    child.dispose();
            }
        });
        trigger.run();
    }

    private void click(String action) throws Exception {
        onEdt(() -> button(preferences, action).doClick(0));
    }

    private void onEdt(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
        if (error != null)
            throw new AssertionError(error);
    }

    private JTextComponent unrelated() {
        return components(preferences, JTextComponent.class).stream()
            .filter(text -> !(text instanceof javax.swing.JPasswordField)).findFirst().orElseThrow();
    }

    private JList<?> list() {
        return components(editor, JList.class).get(0);
    }

    private JTextComponent field(String name) {
        return components(editor, JTextComponent.class).stream()
            .filter(text -> name.equals(text.getName())).findFirst().orElseThrow();
    }

    private void edit(String name, String value) {
        field(name).setText(value);
    }

    private void choose(String provider, String... account) {
        button(editor, SELECT_PROVIDER).doClick(0);
        MenuSelectionManager menus = MenuSelectionManager.defaultManager();
        JPopupMenu menu = (JPopupMenu) menus.getSelectedPath()[0];
        if (List.of("OpenAI", "OpenRouter", "Requesty", "Custom").contains(provider))
            menu = ((JMenu) item(menu, "OpenAI-compatible")).getPopupMenu();
        JMenuItem choice = item(menu, provider);
        if (account.length > 0)
            choice = item(((JMenu) choice).getPopupMenu(), account[0]);
        menus.clearSelectedPath();
        choice.doClick(0);
    }

    private JMenuItem item(JPopupMenu menu, String name) {
        return components(menu, JMenuItem.class).stream()
            .filter(item -> name.equals(item.getText())).findFirst().orElseThrow();
    }

    private JLabel label(String text) {
        List<JLabel> labels = components(preferences, JLabel.class).stream()
            .filter(label -> text.equals(label.getText())).toList();
        assertThat(labels).as(text).hasSize(1);
        return labels.get(0);
    }

    private void clickSection(JLabel label) {
        label.dispatchEvent(new MouseEvent(label, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
            0, label.getWidth() / 2, label.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    private JButton button(Container parent, String text) {
        return components(parent, JButton.class).stream().filter(button -> text.equals(button.getText()))
            .findFirst().orElseThrow(() -> new AssertionError("Missing button " + text));
    }

    private <T> List<T> components(Container root, Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child))
                result.add(type.cast(child));
            if (child instanceof Container container)
                result.addAll(components(container, type));
        }
        return result;
    }

    @Test
    public void selectProviderGroupsOnlyTheOpenAiCompatibleChoices() throws Exception {
        open();
        configure(() -> {
            button(editor, SELECT_PROVIDER).doClick(0);
            MenuSelectionManager menus = MenuSelectionManager.defaultManager();
            JPopupMenu menu = (JPopupMenu) menus.getSelectedPath()[0];
            menus.clearSelectedPath();
            assertThat(components(menu, JMenuItem.class)).extracting(JMenuItem::getText)
                .containsExactly("OpenAI-compatible", "Gemini", "Ollama");
            JMenu group = (JMenu) item(menu, "OpenAI-compatible");
            assertThat(components(group.getPopupMenu(), JMenuItem.class)).extracting(JMenuItem::getText)
                .containsExactly("OpenAI", "OpenRouter", "Requesty", "Custom");
            for (var provider : org.freeplane.plugin.ai.model.AIProvider.values()) {
                choose(provider.getDisplayName());
                assertThat(field("service_address").getText()).isEqualTo(provider.getDefaultAddress());
                assertThat(keyRequired().isSelected()).isTrue();
            }
        }, "OK");
    }


    private void reset(String field) {
        JButton reset = components(editor, JButton.class).stream()
            .filter(b -> ("reset_" + field).equals(b.getName())).findFirst().orElseThrow();
        assertThat(reset.isEnabled()).as(field).isTrue();
        reset.doClick(0);
    }

    private JComboBox<?> source() {
        return components(editor, JComboBox.class).stream()
            .filter(box -> "capability_source".equals(box.getName())).findFirst().orElseThrow();
    }

    private JTable table(String field) {
        return components(editor, JTable.class).stream().filter(t -> field.equals(t.getName())).findFirst().orElseThrow();
    }

    private void tableButton(String field, String action) {
        var panel = components(editor, javax.swing.JPanel.class).stream()
            .filter(p -> field.equals(p.getName())).findFirst().orElseThrow();
        button(panel, action).doClick(0);
    }

    private void removeRow(String field, int row) {
        table(field).setRowSelectionInterval(row, row);
        tableButton(field, "Delete");
    }

    private void clearRows(String field) {
        while (table(field).getRowCount() > 0)
            removeRow(field, 0);
    }

    private void addRow(String field, String... values) {
        tableButton(field, "Add");
        JTable table = table(field);
        int row = table.getRowCount() - 1;
        for (int column = 0; column < values.length; column++)
            editCell(table, row, column, values[column]);
    }

    private void editCell(JTable table, int row, int column, String value) {
        if (!table.isEditing() || table.getEditingColumn() != column || table.getEditingRow() != row)
            assertThat(table.editCellAt(row, column)).isTrue();
        if (table.getEditorComponent() instanceof JComboBox<?> box) {
            for (int item = 0; item < box.getItemCount(); item++)
                if (box.getItemAt(item).toString().equals(value)) {
                    box.setSelectedIndex(item);
                    return;
                }
            throw new AssertionError("Missing comparison " + value);
        }
        ((JTextComponent) table.getEditorComponent()).setText(value);
        table.getCellEditor().stopCellEditing();
    }

    private void checkError(JDialog owner, Runnable trigger, String... expected) {
        modal(owner, trigger, dialog -> {
            String message = String.join(" ", components(dialog, JLabel.class).stream().map(JLabel::getText).toList());
            assertThat(message).contains(expected).doesNotContain("private-value");
            button(dialog, "OK").doClick(0);
        });
    }

    @Test
    public void apiKeyRequiredIsEditablePerConfiguration() throws Exception {
        open();
        configure(() -> {
            choose("Custom");
            edit("key", "first-key");
            keyRequired().doClick(0);
            assertThat(field("key").getText()).isEqualTo("first-key");
            choose("Custom", "Add another");
            assertThat(keyRequired().isSelected()).isTrue();
            edit("key", "second-key");
            keyRequired().doClick(0);
            list().setSelectedIndex(0);
            assertThat(keyRequired().isSelected()).isFalse();
            reset("api_key_required");
            assertThat(keyRequired().isSelected()).isTrue();
            assertThat(field("key").getText()).isEqualTo("first-key");
            list().setSelectedIndex(1);
            assertThat(keyRequired().isSelected()).isFalse();
            assertThat(field("key").getText()).isEqualTo("second-key");
        }, "OK");
        configure(() -> keyRequired().doClick(0), "Cancel");
        click("Save");
        click("OK");
        app.restart();
        var accounts = app.configuration.getConfigurations();
        UUID first = accounts.get(0).getConfigurationId();
        UUID second = accounts.get(1).getConfigurationId();
        assertThat(accounts).extracting(AIProviderSettings::isApiKeyRequired).containsExactly(true, false);
        assertThat(app.read(file.getName())).containsEntry(prefix(first) + "api_key_required", "true")
            .containsEntry(prefix(second) + "api_key_required", "false")
            .doesNotContainValue("first-key").doesNotContainValue("second-key");
        open();
        configure(() -> keyRequired().doClick(0), "OK");
        click("Load");
        click("OK");
        assertThat(account(first).isApiKeyRequired()).isTrue();
        assertThat(account(first).getApiKey()).isEqualTo("first-key");
        assertThat(account(second).getApiKey()).isEqualTo("second-key");

        Properties old = new Properties();
        UUID custom = UUID.randomUUID();
        UUID ollama = UUID.randomUUID();
        old.setProperty(IDS, custom + "," + ollama);
        for (UUID id : List.of(custom, ollama)) {
            old.setProperty(prefix(id) + "provider", id.equals(custom) ? "custom" : "ollama");
            old.setProperty(prefix(id) + "service_address", "https://local.example");
        }
        write(old);
        open();
        click("Load");
        click("OK");
        app.restart();
        assertThat(account(custom).isConfigured()).isTrue();
        assertThat(account(ollama).isConfigured()).isTrue();
    }

    @Test
    public void discoveryLabelsDescribeMixedListsAndDisabledDiscovery() throws Exception {
        open();
        configure(() -> {
            choose("Custom");
            editor.validate();
            var labels = components(editor, JLabel.class);
            assertThat(labels).extracting(JLabel::getText)
                .contains("Discovery URL", "Custom - Chat API format: OpenAI-compatible", "Model discovery");
            JLabel models = labels.stream().filter(label -> "Models".equals(label.getText())).findFirst().orElseThrow();
            assertThat(models.getToolTipText()).contains("Literal IDs only", "any wildcard", "any literal ID or pattern",
                "blank Discovery URL disables discovery", "Only literal IDs", "commas or newlines", "*", "?");
        }, "Cancel");
    }

    @Test
    public void editingCatalogRowsPreservesTypesAndOtherConfigurations() throws Exception {
        UUID first = app.add("custom", "First", "https://first.example", "first-key", "");
        UUID other = add("Other");
        open();
        configure(() -> {
            editor.validate();
            assertThat(org.freeplane.core.ui.components.UITools.FONT_SCALE_FACTOR).isNotEqualTo(1f);
            source().setSelectedItem(AICapabilitySource.SUPPLEMENTARY_METADATA);
            editor.validate();
            JTable table = table("supplementary_match");
            table.scrollRectToVisible(new java.awt.Rectangle(table.getSize()));
            assertThat(table.getVisibleRect().width).isPositive();
            for (String action : List.of("Copy UUID", "Delete", "OK", "Cancel", SELECT_PROVIDER)) {
                JButton button = button(editor, action);
                assertThat(button.getVisibleRect().getSize()).as(action).isEqualTo(button.getSize());
            }
            assertThat(components(editor, JLabel.class)).extracting(JLabel::getText)
                .contains("Supplementary URL", "Supplementary filter", "Supplementary headers", "Model ID prefix");
            edit("supplementary_url", "https://other.example/lookup");
            addRow("supplementary_match", "boolean", "Equals boolean", "true");
            addRow("supplementary_match", "string", "Equals string", "true");
            addRow("supplementary_match", "array", "Contains string", "tools");
            addRow("supplementary_match", "flags", "Contains boolean", "false");
            addRow("supplementary_headers", "X-Version", "1");
            JTable headers = table("supplementary_headers");
            assertThat(headers.editCellAt(0, 1)).isTrue();
            ((JTextComponent) headers.getEditorComponent()).setText("2");
            list().setSelectedIndex(1);
            assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.DISCOVERY);
            list().setSelectedIndex(0);
            assertThat(table("supplementary_headers").getValueAt(0, 1)).isEqualTo("2");
            addRow("discovery_headers", "X-Version", "1");
            removeRow("discovery_headers", 0);
            edit("model_id_prefix", "test/");
            reset("model_id_prefix");
            assertThat(field("model_id_prefix").getText()).isEmpty();
            assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.SUPPLEMENTARY_METADATA);
        }, "OK");
        click("Save");
        click("OK");
        app.restart();
        var settings = account(first).getDiscovery();
        assertThat(settings.supplementaryMetadata().headers()).containsEntry("X-Version", "2");
        assertThat(settings.supplementaryMetadata().match()).isEqualTo(new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree("""
                {"boolean":true,"string":"true","array":{"contains":"tools"},"flags":{"contains":false}}"""));
        assertThat(app.read(file.getName())).containsEntry(prefix(first) + "discovery_headers", "{}");
        assertThat(account(other).getDiscovery().discovery().headers()).containsEntry("X-Title", "Freeplane");
        open();
        configure(() -> source().setSelectedItem(AICapabilitySource.NONE), "OK");
        click("Load");
        configure(() -> {
            assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.SUPPLEMENTARY_METADATA);
            assertThat(table("supplementary_match").getValueAt(3, 1).toString()).isEqualTo("Contains boolean");
        }, "OK");
        click("OK");
        assertThat(account(first).getDiscovery()).isEqualTo(settings);
    }

    @Test
    public void invalidCatalogEditsStayWithTheirConfiguration() throws Exception {
        UUID first = add("First");
        UUID second = add("Second");
        open();
        configure(() -> {
            addRow("discovery_match", "bad..field", "Equals boolean", "true");
            list().setSelectedIndex(1);
            edit("name", "Other");
            checkError(editor, () -> editor.getRootPane().getDefaultButton().doClick(0), "First", "Discovery filter", "bad..field");
            assertThat(editor.isShowing()).isTrue();
            assertThat(list().getSelectedValue()).isEqualTo(first);
            JTable match = table("discovery_match");
            assertThat(match.getVisibleRect().height).isPositive();
            assertThat(match.getValueAt(2, 0)).isEqualTo("bad..field");
            editCell(match, 2, 0, "supported_parameters");
            checkError(editor, () -> button(editor, "OK").doClick(0), "supported_parameters");
            editCell(match, 2, 0, "valid");
            list().setSelectedIndex(1);
            assertThat(field("name").getText()).isEqualTo("Other");
        }, "OK");
        configure(() -> clearRows("discovery_match"), "Cancel");
        onEdt(() -> modal(preferences, "Configure", dialog -> {
            editor = dialog;
            clearRows("discovery_match");
            editor.dispatchEvent(new WindowEvent(editor, WindowEvent.WINDOW_CLOSING));
        }));
        click("OK");
        assertThat(account(first).getDiscovery().discovery().match().path("valid").booleanValue()).isTrue();
        assertThat(account(second).getDisplayName()).isEqualTo("Other");
    }

    @Test
    public void invalidImportedCatalogLeavesPendingProvidersUnchanged() throws Exception {
        UUID first = add("First");
        UUID second = add("Second");
        var before = app.configuration.savedProperties();
        open();
        configure(() -> edit("name", "Pending"), "OK");
        for (String catalog : List.of("discovery", "supplementary")) {
            for (String field : List.of("match", "headers")) {
                Properties incoming = exportAccount(first);
                incoming.setProperty("other", "loaded");
                incoming.setProperty(prefix(first) + "service_address", "https://other.example");
                incoming.setProperty(prefix(second) + catalog + "_" + field, field.equals("match")
                    ? "{\"bad..field\":true}" : "{\"CoOkIe\":\"private-value\"}");
                write(incoming);
                onEdt(() -> checkError(preferences, () -> button(preferences, "Load").doClick(0),
                    second.toString(), field.equals("match") ? "bad..field" : "CoOkIe"));
                assertThat(unrelated().getText()).isEqualTo("loaded");
            }
        }
        click("OK");
        before.put(prefix(first) + "name", "Pending");
        assertThat(app.configuration.savedProperties()).isEqualTo(before);
    }

    @Test
    public void discoveryResponseRequiresAFilterInConfigureProviders() throws Exception {
        UUID id = add("First");
        open();
        configure(() -> {
            clearRows("discovery_match");
            checkError(editor, () -> button(editor, "OK").doClick(0), "Discovery filter");
            addRow("discovery_match", "tools", "Equals boolean", "true");
        }, "OK");
        click("OK");
        assertThat(account(id).getDiscovery().discovery().match().path("tools").booleanValue()).isTrue();
    }

    @Test
    public void supplementaryMetadataRequiresAFilterInConfigureProviders() throws Exception {
        UUID id = add("First");
        open();
        configure(() -> {
            source().setSelectedItem(AICapabilitySource.SUPPLEMENTARY_METADATA);
            checkError(editor, () -> button(editor, "OK").doClick(0), "Supplementary URL");
            edit("supplementary_url", "https://other.example/catalog");
            addRow("supplementary_match", "ok", "Equals boolean", "true");
            clearRows("supplementary_match");
            checkError(editor, () -> button(editor, "OK").doClick(0), "Supplementary filter");
            addRow("supplementary_match", "tools", "Equals boolean", "true");
        }, "OK");
        click("OK");
        assertThat(account(id).getDiscovery().supplementaryMetadata().match().path("tools").booleanValue()).isTrue();
    }

    @Test
    public void geminiDiscoveryDefaultsCanBeEditedIndependently() throws Exception {
        open();
        configure(() -> {
            choose("Gemini");
            assertThat(field("models_address").getText()).isEqualTo("https://generativelanguage.googleapis.com/v1beta/models");
            assertThat(table("discovery_match").getValueAt(0, 0)).isEqualTo("supportedGenerationMethods");
            assertThat(table("discovery_match").getValueAt(0, 2)).isEqualTo("generateContent");
            assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.OPENROUTER);
            for (String field : List.of("supplementary_url", "model_id_prefix", "supplementary_headers", "supplementary_match")) {
                if (field.equals("supplementary_url") || field.equals("model_id_prefix"))
                    edit(field, "");
                else
                    clearRows(field);
                assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.OPENROUTER);
                reset(field);
                assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.OPENROUTER);
                assertThat(field("supplementary_url").getText()).isEqualTo("https://openrouter.ai/api/v1/models");
                assertThat(field("model_id_prefix").getText()).isEqualTo("google/");
                assertThat(table("supplementary_headers").getRowCount()).isEqualTo(2);
                assertThat(table("supplementary_match").getRowCount()).isEqualTo(2);
            }
            source().setSelectedItem(AICapabilitySource.NONE);
            assertThat(table("discovery_match").getValueAt(0, 2)).isEqualTo("generateContent");
            reset("capability_source");
            assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.OPENROUTER);
        }, "OK");
    }

    @Test
    public void discoveryOverridesApplyOnlyToTheEditedConfiguration() throws Exception {
        UUID one = add("First");
        UUID two = add("Second");
        var defaults = account(two).getDiscovery();
        open();
        for (String action : List.of("Cancel", "OK")) {
            configure(() -> {
                assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.DISCOVERY);
                source().setSelectedItem(AICapabilitySource.OPENROUTER);
                edit("supplementary_url", "https://other.example/lookup");
                edit("model_id_prefix", "test/");
                for (String field : List.of("discovery_headers", "supplementary_headers")) {
                    clearRows(field);
                    addRow(field, "Authorization", "private-value");
                    checkError(editor, () -> button(editor, "OK").doClick(0), "Authorization");
                    clearRows(field);
                    addRow(field, "X-Catalog", field);
                    addRow(field, "x-catalog", "private-value");
                    checkError(editor, () -> button(editor, "OK").doClick(0), "x-catalog");
                    removeRow(field, 1);
                }
                list().setSelectedIndex(1);
                assertThat(source().getSelectedItem()).isEqualTo(AICapabilitySource.DISCOVERY);
                assertThat(table("discovery_headers").getRowCount()).isEqualTo(2);
            }, action);
        }
        click("OK");
        app.restart();
        assertThat(account(two).getDiscovery()).isEqualTo(defaults);
        var changed = account(one).getDiscovery();
        assertThat(changed.discovery().headers()).containsEntry("X-Catalog", "discovery_headers");
        assertThat(changed.supplementaryMetadata().headers()).containsEntry("X-Catalog", "supplementary_headers");
        assertThat(changed.supplementaryMetadata().url()).isEqualTo("https://other.example/lookup");
        assertThat(changed.capabilitySource()).isEqualTo(AICapabilitySource.OPENROUTER);
        assertThat(changed.modelIdPrefix()).isEqualTo("test/");
    }

    private static class CatalogServer implements AutoCloseable {
        private final HttpServer server;
        private final List<String> requests = new CopyOnWriteArrayList<>();
        private final List<String> versions = new CopyOnWriteArrayList<>();

        CatalogServer(String discovery, String supplementary) throws Exception {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                try (exchange) {
                    String path = exchange.getRequestURI().getPath();
                    requests.add(path);
                    versions.add(exchange.getRequestHeaders().getFirst("X-Version"));
                    String response = path.equals("/lookup") ? supplementary : discovery;
                    byte[] data = response.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, data.length);
                    exchange.getResponseBody().write(data);
                }
            });
            server.start();
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        @Override public void close() {
            server.stop(0);
        }
    }

    private List<String> offered() {
        return new AIModelCatalog(app.configuration).getAvailableModels(true).stream()
            .map(AIModelDescriptor::getModelName).toList();
    }

    @Test
    public void selectingNoneKeepsTheDiscoveryFilterUntilEdited() throws Exception {
        try (var server = new CatalogServer("""
                {"data":[{"id":"both","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]},
                         {"id":"text","architecture":{"output_modalities":["text"]}},
                         {"id":"image","architecture":{"output_modalities":["image"]}}]}""", "{}")) {
            app.add("openrouter", "Router", server.url(), "key", "");
            open();
            configure(() -> {
                source().setSelectedItem(AICapabilitySource.NONE);
                assertThat(table("discovery_match").getRowCount()).isEqualTo(2);
                assertThat(table("discovery_match").isCellEditable(1, 0)).isTrue();
            }, "OK");
            click("OK");
            app.restart();
            assertThat(offered()).containsExactly("both");
            open();
            configure(() -> {
                removeRow("discovery_match", 1);
                source().setSelectedItem(AICapabilitySource.DISCOVERY);
                source().setSelectedItem(AICapabilitySource.NONE);
                assertThat(table("discovery_match").getRowCount()).isOne();
                assertThat(table("discovery_match").getValueAt(0, 2)).isEqualTo("text");
            }, "OK");
            click("OK");
            assertThat(offered()).containsExactly("both", "text");
            open();
            configure(() -> clearRows("discovery_match"), "OK");
            click("OK");
            app.restart();
            assertThat(offered()).containsExactly("both", "image", "text");
            assertThat(server.requests).containsExactly("/models", "/models", "/models");
        }
    }

    @Test
    public void discoveryUrlShowsTheDerivedAddressUntilOverridden() throws Exception {
        try (var server = new CatalogServer("{\"data\":[],\"models\":[]}", "{}")) {
            open();
            configure(() -> {
                for (String provider : List.of("OpenAI", "Gemini", "Ollama")) {
                    choose(provider);
                    String suffix = provider.equals("Ollama") ? "/api/tags" : "/models";
                    String base = server.url() + "/" + provider;
                    changeAddress(base);
                    assertThat(field("models_address").getText()).isEqualTo(base + suffix);
                    changeAddress(base + "/v1/");
                    assertThat(field("models_address").getText()).isEqualTo(base + "/v1" + suffix);
                    edit("models_address", server.url() + "/explicit");
                    changeAddress(base + "/v2/");
                    assertThat(field("models_address").getText()).isEqualTo(server.url() + "/explicit");
                    reset("models_address");
                    assertThat(field("models_address").getText()).isEqualTo(base + "/v2" + suffix);
                    edit("key", "secret");
                }
            }, "OK");
            click("OK");
            assertThat(server.requests).isEmpty();
            assertThat(offered()).isEmpty();
            assertThat(server.requests).containsExactly("/OpenAI/v2/models", "/Gemini/v2/models", "/Ollama/v2/api/tags");
        }
    }

    @Test
    public void clearingDiscoveryUrlKeepsOtherDiscoverySettingsInactive() throws Exception {
        try (var server = new CatalogServer("""
                {"data":[{"id":"chat-one","architecture":{"output_modalities":["text"]},"supported_parameters":["tools"]}]}""", "{}")) {
            UUID id = app.add("openrouter", "Test", server.url(), "key", "chat-*, special");
            open();
            configure(() -> edit("models_address", ""), "Cancel");
            configure(() -> {
                assertThat(field("models_address").getText()).isEqualTo(server.url() + "/models");
                edit("models_address", "");
            }, "OK");
            click("OK");
            app.restart();
            open();
            configure(() -> {
                changeAddress(server.url() + "/v1");
                assertThat(field("models_address").getText()).isEmpty();
                assertThat(field("key").getText()).isEqualTo("key");
            }, "OK");
            click("Save");
            configure(() -> edit("models", "temporary"), "OK");
            click("Load");
            click("OK");
            app.restart();
            assertThat(account(id).getModelsAddress()).isEmpty();
            assertThat(account(id).getApiKey()).isEqualTo("key");
            assertThat(app.resources.getProperty(prefix(id) + "models")).isEqualTo("chat-*, special");
            assertThat(offered()).containsExactly("special");
            open();
            configure(() -> {
                reset("models_address");
                assertThat(field("models_address").getText()).isEqualTo(server.url() + "/v1/models");
            }, "OK");
            assertThat(offered()).containsExactly("special");
            assertThat(server.requests).isEmpty();
            click("OK");
            assertThat(offered()).containsExactly("chat-one");
            assertThat(server.requests).containsExactly("/v1/models");
        }
    }

    @Test
    public void restoringDiscoveryUrlReusesTheRetainedSettings() throws Exception {
        try (var server = new CatalogServer("""
                {"data":[{"id":"chat-visible","listed":true},{"id":"chat-hidden","listed":false},
                         {"id":"chat-rejected","listed":true}]}""", """
                {"data":[{"id":"prefix/chat-visible","tools":true},{"id":"prefix/chat-hidden","tools":true},
                         {"id":"prefix/chat-rejected","tools":false}]}""")) {
            UUID id = app.add("custom", "Custom", server.url(), "secret", "chat-*");
            open();
            configure(() -> {
                source().setSelectedItem(AICapabilitySource.SUPPLEMENTARY_METADATA);
                addRow("discovery_match", "listed", "Equals boolean", "true");
                addRow("discovery_headers", "X-Version", "2");
                edit("supplementary_url", server.url() + "/lookup");
                edit("model_id_prefix", "prefix/");
                addRow("supplementary_match", "tools", "Equals boolean", "true");
                addRow("supplementary_headers", "X-Version", "1");
                edit("models_address", "");
            }, "OK");
            click("Save");
            click("OK");
            for (String action : List.of("reset", "enter")) {
                app.restart();
                open();
                click("Load");
                click("OK");
                assertThat(account(id).getModelsAddress()).isEmpty();
                assertThat(offered()).isEmpty();
                assertThat(server.requests).isEmpty();
                open();
                configure(() -> {
                    if (action.equals("reset"))
                        reset("models_address");
                    else
                        edit("models_address", server.url() + "/explicit");
                }, "OK");
                click("OK");
                assertThat(offered()).containsExactly("chat-visible");
                assertThat(server.requests).containsExactly(action.equals("reset") ? "/models" : "/explicit", "/lookup");
                assertThat(server.versions).containsExactly("2", "1");
                server.requests.clear();
                server.versions.clear();
            }
        }
    }

    private JCheckBox keyRequired() {
        return components(editor, JCheckBox.class).stream()
            .filter(box -> "API key required".equals(box.getText())).findFirst().orElseThrow();
    }
}
