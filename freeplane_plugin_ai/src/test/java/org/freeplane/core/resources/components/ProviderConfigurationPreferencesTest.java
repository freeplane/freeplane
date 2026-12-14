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
import javax.swing.JDialog;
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
            assertThat(components(editor, JTextComponent.class)).hasSize(4);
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
        open();
        configure(() -> {
            choose("OpenRouter", "OpenRouter");
            assertThat(list().getModel().getSize()).isOne();
            assertThat(list().getSelectedValue()).isEqualTo(first);
            choose("OpenRouter", "Add another");
            assertThat(list().getSelectedIndex()).isOne();
            assertThat(field("name").getText()).isEqualTo("OpenRouter 2");
            edit("name", "Work");
            edit("key", "changed");
            list().setSelectedIndex(0);
            assertThat(field("key").getText()).isEqualTo("OpenRouter-key");
            list().setSelectedIndex(1);
            assertThat(field("name").getText()).isEqualTo("Work");
            assertThat(field("key").getText()).isEqualTo("changed");
        }, "OK");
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
            answerKeyDeletion("Yes", () -> changeAddress(""));
        }, "OK");
        click("OK");
        app.restart();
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
}
