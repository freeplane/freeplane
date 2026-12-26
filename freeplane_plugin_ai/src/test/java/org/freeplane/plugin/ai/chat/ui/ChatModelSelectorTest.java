package org.freeplane.plugin.ai.chat.ui;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;

import java.awt.Component;
import java.awt.Dimension;
import java.util.Arrays;
import java.util.Collections;
import java.util.function.Consumer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import org.freeplane.core.util.TextUtils;
import org.freeplane.plugin.ai.model.AIModelCatalog;
import org.freeplane.plugin.ai.model.AIModelDescriptor;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.model.ui.AIModelFilterState;
import org.junit.Test;
import org.mockito.MockedStatic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class ChatModelSelectorTest {
    @Test
    public void rendererShowsConfigurationAndModelForSelectedValue() {
        ChatModelSelector uut = newController();
        JComboBox<AIModelDescriptor> selector = uut.getModelSelectionComboBox();
        AIModelDescriptor descriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        JLabel label = renderLabel(selector, descriptor, -1);

        assertThat(label.getText()).isEqualTo("OpenRouter: openai/gpt-4.1-mini");
    }

    @Test
    public void selectedModelDisplayIncludesTheConfiguration() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.hasConfiguredProvider()).thenReturn(true);
        when(configuration.getStoredSelectedModelValue())
            .thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        when(configuration.getSelectedModelValue())
            .thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));
        AIModelDescriptor descriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        uut.applyModelSelectionList(Collections.singletonList(descriptor));

        JTextField editor = (JTextField) uut.getModelSelectionComboBox()
            .getEditor().getEditorComponent();
        assertThat(editor.getText()).isEqualTo("OpenRouter: openai/gpt-4.1-mini");
        assertThat(uut.getModelSelectionComboBox().getItemAt(0).getDisplayName())
            .isEqualTo("OpenRouter: openai/gpt-4.1-mini");
    }

    @Test
    public void hidingProviderNameKeepsTheCompleteSelectedModelId() throws Exception {
        String model = "openai/gpt-4.1-mini:free";
        AIModelDescriptor first = new AIModelDescriptor(accountId("first"), model, "First: " + model + " (free)", true);
        AIModelDescriptor second = new AIModelDescriptor(accountId("second"), model, "Second: " + model + " (free)", true);
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.hasConfiguredProvider()).thenReturn(true);
        when(configuration.getSelectedModelValue()).thenReturn(first.getSelectionValue());
        when(configuration.getStoredSelectedModelValue()).thenReturn(first.getSelectionValue());
        AIModelCatalog catalog = mock(AIModelCatalog.class);
        ChatModelSelector uut = newSelector(configuration, catalog);
        @SuppressWarnings("unchecked")
        Consumer<AIModelDescriptor> listener = mock(Consumer.class);
        SwingUtilities.invokeAndWait(() -> {
            uut.applyModelSelectionList(Arrays.asList(first, second));
            uut.setModelSelectionChangeListener(listener);
            uut.setExplicitUserModelSelectionChangeListener(listener);
            JComboBox<AIModelDescriptor> combo = uut.getModelSelectionComboBox();
            assertThat(combo.getEditor().getItem()).isEqualTo(first.getDisplayName());
            assertThat(renderLabel(combo, first, 0).getText()).isEqualTo(first.getDisplayName());

            when(configuration.showsProviderNameInModelSelector()).thenReturn(false);
            uut.refreshModelDisplay();

            assertThat(combo.getEditor().getItem()).isEqualTo(model + " (free)");
            assertThat(combo.getSelectedItem()).isSameAs(first);
            assertThat(combo.getItemCount()).isEqualTo(2);
            assertThat(renderLabel(combo, combo.getItemAt(0), 0).getText()).isEqualTo(model + " (free)");
            assertThat(renderLabel(combo, combo.getItemAt(1), 1).getText()).isEqualTo(model + " (free)");
            verifyNoInteractions(listener, catalog);
            verify(configuration, never()).setSelectedModelValue(org.mockito.ArgumentMatchers.anyString());

            combo.setSelectedIndex(1);
            verify(configuration).setSelectedModelValue(second.getSelectionValue());
            org.mockito.Mockito.clearInvocations(listener);
            when(configuration.showsProviderNameInModelSelector()).thenReturn(true);
            uut.refreshModelDisplay();

            assertThat(combo.getSelectedItem()).isSameAs(second);
            assertThat(combo.getEditor().getItem()).isEqualTo(second.getDisplayName());
            assertThat(renderLabel(combo, second, 1).getText()).isEqualTo(second.getDisplayName());
            verifyNoInteractions(listener, catalog);
        });
    }

    @Test
    public void hasAvailableSelectedModel_rejectsUnavailableSelection() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue()).thenReturn(accountId("openrouter") + "|missing/model");
        when(configuration.getSelectedModelValue()).thenReturn(accountId("openrouter") + "|missing/model");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));

        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.format(
                "ai_unavailable_format",
                "missing/model"
            )).thenReturn("missing/model unavailable");

            uut.applyModelSelectionList(Collections.emptyList());

            assertThat(uut.hasAvailableSelectedModel()).isFalse();
        }
    }

    @Test
    public void hasAvailableSelectedModel_acceptsCatalogSelection() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue())
            .thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        when(configuration.getSelectedModelValue())
            .thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));
        AIModelDescriptor descriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        uut.applyModelSelectionList(Collections.singletonList(descriptor));

        assertThat(uut.hasAvailableSelectedModel()).isTrue();
    }

    @Test
    public void hasAvailableModelSelection_resolvesCurrentAndExplicitValuesAgainstCatalog() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        when(configuration.getSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));
        AIModelDescriptor gemini = new AIModelDescriptor(
            accountId("gemini"), "gemini-2.5-flash", "Gemini: gemini-2.5-flash", false);
        AIModelDescriptor openRouter = new AIModelDescriptor(
            accountId("openrouter"), "openai/gpt-4.1-mini", "OpenRouter: openai/gpt-4.1-mini", false);
        uut.applyModelSelectionList(Arrays.asList(gemini, openRouter));

        assertThat(uut.hasAvailableModelSelection(null)).isTrue();
        assertThat(uut.hasAvailableModelSelection(openRouter.getSelectionValue())).isTrue();
        assertThat(uut.hasAvailableModelSelection(accountId("openrouter") + "|missing/model")).isFalse();
    }

    @Test
    public void renderer_showsDisplayName_forDropdownItems() {
        ChatModelSelector uut = newController();
        JComboBox<AIModelDescriptor> selector = uut.getModelSelectionComboBox();
        AIModelDescriptor descriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        JLabel label = renderLabel(selector, descriptor, 0);

        assertThat(label.getText()).isEqualTo("OpenRouter: openai/gpt-4.1-mini");
    }

    @Test
    public void rendererUsesDisplayNameForPreferredSize() {
        ChatModelSelector uut = newController();
        JComboBox<AIModelDescriptor> selector = uut.getModelSelectionComboBox();
        AIModelDescriptor descriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        JLabel selectedLabel = renderLabel(selector, descriptor, -1);
        String selectedText = selectedLabel.getText();
        Dimension selectedPreferredSize = selectedLabel.getPreferredSize();
        JLabel dropdownLabel = renderLabel(selector, descriptor, 0);
        Dimension dropdownPreferredSize = dropdownLabel.getPreferredSize();

        assertThat(selectedText).isEqualTo("OpenRouter: openai/gpt-4.1-mini");
        assertThat(selectedPreferredSize.width).isGreaterThanOrEqualTo(dropdownPreferredSize.width);
    }

    @Test
    public void setMinimumAndPreferredWidth_keepsModelSelectorAtLeastGivenMinimum() {
        ChatModelSelector uut = newController();

        uut.setMinimumAndPreferredWidth(150, 120);

        assertThat(uut.getModelSelectionComboBox().getMinimumSize().width).isEqualTo(150);
        assertThat(uut.getModelSelectionComboBox().getPreferredSize().width).isEqualTo(150);

        uut.setMinimumAndPreferredWidth(150, 280);

        assertThat(uut.getModelSelectionComboBox().getMinimumSize().width).isEqualTo(150);
        assertThat(uut.getModelSelectionComboBox().getPreferredSize().width).isEqualTo(280);
    }

    @Test
    public void rendererShowsUnavailableModelInSelectionAndDropdown() {
        ChatModelSelector uut = newController();
        JComboBox<AIModelDescriptor> selector = uut.getModelSelectionComboBox();
        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.format(
                "ai_unavailable_format",
                "openai/gpt-4.1-mini"
            )).thenReturn("openai/gpt-4.1-mini unavailable");
            AIModelDescriptor descriptor = AIModelDescriptor.unavailable(
                accountId("openrouter"), "openai/gpt-4.1-mini");

            String selectedValue = renderLabel(selector, descriptor, -1).getText();
            String dropdownValue = renderLabel(selector, descriptor, 0).getText();

            assertThat(selectedValue).isEqualTo("openai/gpt-4.1-mini unavailable");
            assertThat(dropdownValue)
                .isEqualTo("openai/gpt-4.1-mini unavailable");
        }
    }

    @Test
    public void constructor_usesRegularComboboxSizing() {
        ChatModelSelector uut = newController();
        JComboBox<AIModelDescriptor> selector = uut.getModelSelectionComboBox();

        assertThat(selector.getPrototypeDisplayValue()).isNull();
        assertThat(selector.getItemCount()).isZero();
    }

    @Test
    public void applyModelSelectionList_keepsUnavailableStoredSelectionSelected() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue()).thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        when(configuration.getSelectedModelValue()).thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));

        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.format(
                "ai_unavailable_format",
                "openai/gpt-4.1-mini"
            )).thenReturn("openai/gpt-4.1-mini unavailable");

            uut.applyModelSelectionList(Collections.singletonList(new AIModelDescriptor(
                accountId("gemini"),
                "gemini-2.5-flash",
                "Gemini: gemini-2.5-flash",
                false
            )));
        }

        AIModelDescriptor selectedItem = (AIModelDescriptor) uut.getModelSelectionComboBox().getSelectedItem();
        assertThat(selectedItem).isNotNull();
        assertThat(selectedItem.getSelectionValue()).isEqualTo(accountId("openrouter") + "|openai/gpt-4.1-mini");
        assertThat(selectedItem.isUnavailable()).isTrue();
        verify(configuration, never()).setSelectedModelValue("");
    }

    @Test
    public void applyModelSelectionList_persistsLegacySelectionWhenUnavailable() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue()).thenReturn(null);
        when(configuration.getSelectedModelValue()).thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));

        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.format(
                "ai_unavailable_format",
                "openai/gpt-4.1-mini"
            )).thenReturn("openai/gpt-4.1-mini unavailable");

            uut.applyModelSelectionList(Collections.singletonList(new AIModelDescriptor(
                accountId("gemini"),
                "gemini-2.5-flash",
                "Gemini: gemini-2.5-flash",
                false
            )));
        }

        verify(configuration).setSelectedModelValue(accountId("openrouter") + "|openai/gpt-4.1-mini");
    }

    @Test
    public void selectionChange_fromUnavailableToAvailable_persistsNewSelectionValue() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue()).thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        when(configuration.getSelectedModelValue()).thenReturn(accountId("openrouter") + "|openai/gpt-4.1-mini");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));
        AIModelDescriptor availableDescriptor = new AIModelDescriptor(
            accountId("gemini"),
            "gemini-2.5-flash",
            "Gemini: gemini-2.5-flash",
            false
        );

        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.format(
                "ai_unavailable_format",
                "openai/gpt-4.1-mini"
            )).thenReturn("openai/gpt-4.1-mini unavailable");

            uut.applyModelSelectionList(Collections.singletonList(availableDescriptor));
        }
        uut.getModelSelectionComboBox().setSelectedItem(availableDescriptor);

        verify(configuration, atLeastOnce()).setSelectedModelValue(accountId("gemini") + "|gemini-2.5-flash");
    }

    @Test
    public void setDisplayedSelectionValueOverride_showsOverrideWithoutPersistingConfiguration() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        when(configuration.getSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        ChatModelSelector uut = newSelector(configuration, mock(AIModelCatalog.class));
        AIModelDescriptor geminiDescriptor = new AIModelDescriptor(
            accountId("gemini"),
            "gemini-2.5-flash",
            "Gemini: gemini-2.5-flash",
            false
        );
        AIModelDescriptor openRouterDescriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        uut.applyModelSelectionList(java.util.Arrays.asList(geminiDescriptor, openRouterDescriptor));
        uut.setDisplayedSelectionValueOverride(accountId("openrouter") + "|openai/gpt-4.1-mini");

        AIModelDescriptor selectedItem = (AIModelDescriptor) uut.getModelSelectionComboBox().getSelectedItem();
        assertThat(selectedItem).isEqualTo(openRouterDescriptor);
        verify(configuration, never()).setSelectedModelValue(accountId("openrouter") + "|openai/gpt-4.1-mini");
    }

    @Test
    public void selectionChange_withDisplayedSelectionOverride_notifiesExplicitUserListener() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.getStoredSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        when(configuration.getSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        AIModelCatalog modelCatalog = mock(AIModelCatalog.class);
        ChatModelSelector uut = newSelector(configuration, modelCatalog);
        @SuppressWarnings("unchecked")
        Consumer<AIModelDescriptor> listener = mock(Consumer.class);
        uut.setExplicitUserModelSelectionChangeListener(listener);
        JComboBox<AIModelDescriptor> selector = uut.getModelSelectionComboBox();
        AIModelDescriptor geminiDescriptor = new AIModelDescriptor(
            accountId("gemini"),
            "gemini-2.5-flash",
            "Gemini: gemini-2.5-flash",
            false
        );
        AIModelDescriptor openRouterDescriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        uut.applyModelSelectionList(java.util.Arrays.asList(geminiDescriptor, openRouterDescriptor));
        uut.setDisplayedSelectionValueOverride(accountId("openrouter") + "|openai/gpt-4.1-mini");
        selector.setSelectedItem(geminiDescriptor);

        verify(configuration, atLeastOnce()).setSelectedModelValue(accountId("gemini") + "|gemini-2.5-flash");
        verify(listener).accept(geminiDescriptor);
    }

    @Test
    public void filteredSelection_persistsModelAndRetainsSessionOverrideContract() throws Exception {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        when(configuration.hasConfiguredProvider()).thenReturn(true);
        when(configuration.getStoredSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        when(configuration.getSelectedModelValue()).thenReturn(accountId("gemini") + "|gemini-2.5-flash");
        AIModelFilterState filterState = new AIModelFilterState();
        filterState.setFilterText("gpt");
        ChatModelSelector uut = newSelector(
            configuration, mock(AIModelCatalog.class), filterState);
        @SuppressWarnings("unchecked")
        Consumer<AIModelDescriptor> normalListener = mock(Consumer.class);
        @SuppressWarnings("unchecked")
        Consumer<AIModelDescriptor> explicitListener = mock(Consumer.class);
        uut.setModelSelectionChangeListener(normalListener);
        uut.setExplicitUserModelSelectionChangeListener(explicitListener);
        AIModelDescriptor geminiDescriptor = new AIModelDescriptor(
            accountId("gemini"), "gemini-2.5-flash", "Gemini: gemini-2.5-flash", false);
        AIModelDescriptor openRouterDescriptor = new AIModelDescriptor(
            accountId("openrouter"), "openai/gpt-4.1-mini", "OpenRouter: openai/gpt-4.1-mini", false);
        uut.applyModelSelectionList(Arrays.asList(geminiDescriptor, openRouterDescriptor));
        JComboBox<AIModelDescriptor> comboBox = uut.getModelSelectionComboBox();
        SwingUtilities.invokeAndWait(() -> {
            PopupMenuEvent event = new PopupMenuEvent(comboBox);
            for (PopupMenuListener listener : comboBox.getPopupMenuListeners()) {
                listener.popupMenuWillBecomeVisible(event);
            }
            comboBox.setSelectedItem(openRouterDescriptor);
        });

        verify(configuration).setSelectedModelValue(accountId("openrouter") + "|openai/gpt-4.1-mini");
        verify(normalListener).accept(openRouterDescriptor);
        verify(explicitListener).accept(openRouterDescriptor);
        assertThat(filterState.getFilterText()).isEqualTo("gpt");
    }

    @Test
    public void selectionChange_persistsProviderAndModelValue() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelCatalog modelCatalog = mock(AIModelCatalog.class);
        ChatModelSelector uut = newSelector(configuration, modelCatalog);
        JComboBox<AIModelDescriptor> selector = uut.getModelSelectionComboBox();
        AIModelDescriptor descriptor = new AIModelDescriptor(
            accountId("openrouter"),
            "openai/gpt-4.1-mini",
            "OpenRouter: openai/gpt-4.1-mini",
            false
        );

        selector.addItem(descriptor);
        selector.setSelectedItem(descriptor);

        verify(configuration, atLeastOnce()).setSelectedModelValue(accountId("openrouter") + "|openai/gpt-4.1-mini");
    }

    private ChatModelSelector newSelector(AIProviderConfiguration configuration,
                                          AIModelCatalog modelCatalog) {
        return newSelector(configuration, modelCatalog, new AIModelFilterState());
    }

    private ChatModelSelector newSelector(AIProviderConfiguration configuration,
                                          AIModelCatalog modelCatalog,
                                          AIModelFilterState filterState) {
        when(configuration.showsProviderNameInModelSelector()).thenReturn(true);
        return new ChatModelSelector(
            configuration,
            modelCatalog,
            filterState,
            () -> "No model selected");
    }

    private ChatModelSelector newController() {
        AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
        AIModelCatalog modelCatalog = mock(AIModelCatalog.class);
        return newSelector(configuration, modelCatalog);
    }

    private JLabel renderLabel(JComboBox<AIModelDescriptor> selector, AIModelDescriptor descriptor, int index) {
        ListCellRenderer<? super AIModelDescriptor> renderer = selector.getRenderer();
        JList<AIModelDescriptor> list = new JList<>();
        Component component = renderer.getListCellRendererComponent(list, descriptor, index, false, false);
        return (JLabel) component;
    }
}
