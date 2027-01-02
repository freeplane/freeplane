package org.freeplane.plugin.ai.prompt.ui;

import static org.freeplane.plugin.ai.model.ProviderTestAccounts.accountId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.function.Consumer;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;

import org.freeplane.core.util.TextUtils;
import org.freeplane.plugin.ai.model.AIModelCatalog;
import org.freeplane.plugin.ai.model.AIModelDescriptor;
import org.freeplane.plugin.ai.model.AIProviderConfiguration;
import org.freeplane.plugin.ai.model.ui.AIModelFilterState;
import org.junit.Test;
import org.mockito.MockedStatic;

public class AIModelOverrideSelectorTest {

    @Test
    public void construction_suppliesUseCurrentModelAsAlwaysVisibleOption() {
        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.getText("ai_prompt_use_current_model")).thenReturn("Use current model");
            AIModelOverrideSelector uut = newSelector();

            uut.applyModelSelectionList(Collections.singletonList(descriptor()), "");

            assertThat(uut.getModelSelectionComboBox().getItemAt(0).getDisplayName())
                .isEqualTo("Use current model");
            assertThat(uut.getSelectedModelSelectionValue()).isEmpty();
        }
    }

    @Test
    public void applyModelSelectionList_keepsUnavailableRestoredSelectionVisible() {
        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.getText("ai_prompt_use_current_model")).thenReturn("Use current model");
            textUtils.when(() -> TextUtils.format(
                "ai_unavailable_format",
                "openai/gpt-4.1-mini"
            )).thenReturn("openai/gpt-4.1-mini unavailable");
            AIModelOverrideSelector uut = newSelector();

            uut.applyModelSelectionList(Collections.singletonList(descriptor()),
                accountId("openrouter") + "|openai/gpt-4.1-mini");

            AIModelDescriptor selectedItem =
                (AIModelDescriptor) uut.getModelSelectionComboBox().getSelectedItem();
            assertThat(selectedItem).isNotNull();
            assertThat(selectedItem.isUnavailable()).isTrue();
            assertThat(selectedItem.getSelectionValue()).isEqualTo(accountId("openrouter") + "|openai/gpt-4.1-mini");
            assertThat(selectedItem.getDisplayName())
                .isEqualTo("openai/gpt-4.1-mini unavailable");
        }
    }

    @Test
    public void promptAndProfileSelectorsRespectProviderNameVisibility() {
        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.getText("ai_prompt_use_current_model")).thenReturn("Use current model");
            textUtils.when(() -> TextUtils.format("ai_unavailable_format", "missing")).thenReturn("missing unavailable");
            AIModelDescriptor model = descriptor();
            for (boolean showProvider : new boolean[] {true, false}) {
                AIProviderConfiguration configuration = mock(AIProviderConfiguration.class);
                when(configuration.showsProviderNameInModelSelector()).thenReturn(showProvider);
                AIModelOverrideSelector uut = new AIModelOverrideSelector(
                    configuration, mock(AIModelCatalog.class), new AIModelFilterState());
                uut.applyModelSelectionList(Collections.singletonList(model), model.getSelectionValue());
                JComboBox<AIModelDescriptor> combo = uut.getModelSelectionComboBox();

                assertSelectionText(combo, 1, showProvider ? "Gemini: gemini-2.5-flash" : "gemini-2.5-flash");
                assertThat(uut.getSelectedModelSelectionValue()).isEqualTo(model.getSelectionValue());

                uut.setSelectedModelSelectionValue("");
                assertSelectionText(combo, 0, "Use current model");
                assertThat(uut.getSelectedModelSelectionValue()).isEmpty();

                String missing = accountId("openrouter") + "|missing";
                uut.setSelectedModelSelectionValue(missing);
                assertSelectionText(combo, 2, "missing unavailable");
                assertThat(uut.getSelectedModelSelectionValue()).isEqualTo(missing);
            }
        }
    }

    private void assertSelectionText(JComboBox<AIModelDescriptor> combo, int index, String expected) {
        assertThat(combo.getEditor().getItem()).isEqualTo(expected);
        JLabel label = (JLabel) combo.getRenderer().getListCellRendererComponent(
            new JList<>(), combo.getItemAt(index), index, false, false);
        assertThat(label.getText()).isEqualTo(expected);
    }

    @Test
    public void explicitSelection_notifiesPromptOrProfileWithSelectionValue() {
        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.getText("ai_prompt_use_current_model")).thenReturn("Use current model");
            AIModelOverrideSelector uut = newSelector();
            @SuppressWarnings("unchecked")
            Consumer<String> listener = mock(Consumer.class);
            uut.setModelSelectionChangeListener(listener);
            AIModelDescriptor descriptor = descriptor();
            uut.applyModelSelectionList(Collections.singletonList(descriptor), "");

            uut.getModelSelectionComboBox().setSelectedItem(descriptor);
            uut.getModelSelectionComboBox().setSelectedIndex(0);

            verify(listener).accept(accountId("gemini") + "|gemini-2.5-flash");
            verify(listener).accept("");
        }
    }

    @Test
    public void programmaticSelection_doesNotNotifyOwner() {
        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.getText("ai_prompt_use_current_model")).thenReturn("Use current model");
            AIModelOverrideSelector uut = newSelector();
            @SuppressWarnings("unchecked")
            Consumer<String> listener = mock(Consumer.class);
            uut.setModelSelectionChangeListener(listener);
            AIModelDescriptor descriptor = descriptor();
            uut.applyModelSelectionList(Collections.singletonList(descriptor), "");

            uut.setSelectedModelSelectionValue(descriptor.getSelectionValue());
            uut.setSelectedModelSelectionValue("");

            verify(listener, never()).accept(org.mockito.ArgumentMatchers.anyString());
        }
    }

    @Test
    public void applyModelSelectionList_sortsAvailableModelsAfterCurrentOption() {
        try (MockedStatic<TextUtils> textUtils = mockStatic(TextUtils.class)) {
            textUtils.when(() -> TextUtils.getText("ai_prompt_use_current_model")).thenReturn("Use current model");
            AIModelOverrideSelector uut = newSelector();
            AIModelDescriptor openRouter = new AIModelDescriptor(
                accountId("openrouter"), "openai/gpt-4.1-mini", "OpenRouter: openai/gpt-4.1-mini", false);

            uut.applyModelSelectionList(Arrays.asList(openRouter, descriptor()), "");

            assertThat(uut.getModelSelectionComboBox().getItemAt(1).getDisplayName())
                .isEqualTo("Gemini: gemini-2.5-flash");
            assertThat(uut.getModelSelectionComboBox().getItemAt(2)).isEqualTo(openRouter);
        }
    }

    private AIModelOverrideSelector newSelector() {
        return new AIModelOverrideSelector(
            mock(AIProviderConfiguration.class),
            mock(AIModelCatalog.class),
            new AIModelFilterState());
    }

    private AIModelDescriptor descriptor() {
        return new AIModelDescriptor(
            accountId("gemini"), "gemini-2.5-flash", "Gemini: gemini-2.5-flash", false);
    }
}
