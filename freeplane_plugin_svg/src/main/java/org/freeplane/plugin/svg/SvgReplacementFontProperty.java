// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.JComboBox;

import org.freeplane.core.resources.components.ComboProperty;
import org.freeplane.core.resources.components.IPropertyControl;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.core.util.LogUtils;
import org.freeplane.core.util.TextUtils;

final class SvgReplacementFontProperty extends ComboProperty {
    static void register(OptionPanelBuilder options) {
        CompletableFuture<List<String>> families = GraphicsEnvironment.isHeadless()
                ? CompletableFuture.completedFuture(Collections.emptyList())
                : discoverFamilies(() -> SvgExportFonts.discover().replacementFamilies());
        register(options, families);
    }

    static CompletableFuture<List<String>> discoverFamilies(Supplier<List<String>> discover) {
        return discoverFamilies(discover, failure -> LogUtils.warn("Could not discover replacement fonts for SVG and PDF", failure));
    }

    static CompletableFuture<List<String>> discoverFamilies(Supplier<List<String>> discover, Consumer<Throwable> onFailure) {
        return CompletableFuture.supplyAsync(() -> Collections.unmodifiableList(new ArrayList<>(discover.get())),
                task -> {
                    Thread worker = new Thread(task, "Export replacement font discovery");
                    worker.setDaemon(true);
                    worker.start();
                }).exceptionally(failure -> {
                    onFailure.accept(failure);
                    return Collections.emptyList();
                });
    }

    static void register(OptionPanelBuilder options, CompletableFuture<List<String>> families) {
        options.addCreator(SvgTextOutputProperty.PATH, creator(families), IndexedTree.AFTER);
    }

    static IPropertyControlCreator creator(CompletableFuture<List<String>> families) {
        return new IPropertyControlCreator() {
            @Override
            public String getPropertyName() {
                return SvgExportText.REPLACEMENT_FONT;
            }

            @Override
            public IPropertyControl createControl() {
                List<String> available = families.getNow(null);
                SvgReplacementFontProperty property = new SvgReplacementFontProperty(
                        available == null ? Collections.emptyList() : available);
                if (available == null) {
                    WeakReference<SvgReplacementFontProperty> control = new WeakReference<>(property);
                    families.thenAcceptAsync(names -> {
                        SvgReplacementFontProperty pending = control.get();
                        if (pending != null && !names.isEmpty())
                            pending.updateFamilies(names);
                    }, EventQueue::invokeLater);
                }
                return property;
            }
        };
    }

    SvgReplacementFontProperty(List<String> families) {
        super(SvgExportText.REPLACEMENT_FONT, values(families), displayValues(families));
    }

    private void updateFamilies(List<String> families) {
        String selected = getValue();
        JComboBox<?> choices = (JComboBox<?>) getValueComponent();
        choices.removeActionListener(this);
        try {
            updateComboBoxEntries(values(families), displayValues(families));
            setValue(selected);
        } finally {
            choices.addActionListener(this);
        }
    }

    private static List<String> values(List<String> families) {
        List<String> values = new ArrayList<>();
        values.add("");
        values.addAll(families);
        return values;
    }

    private static List<Object> displayValues(List<String> families) {
        List<Object> values = new ArrayList<>();
        values.add(new Object() {
            @Override
            public String toString() {
                return TextUtils.getText("svg_replacement_font_none");
            }
        });
        values.addAll(families);
        return values;
    }

    @Override
    public void setValue(String value) {
        if (value == null || getPossibleValues().contains(value))
            super.setValue(value == null ? "" : value);
        else
            ((JComboBox<?>) getValueComponent()).getModel().setSelectedItem(value);
    }
}
