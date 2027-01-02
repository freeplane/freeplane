// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import org.freeplane.core.resources.components.ComboProperty;
import org.freeplane.core.resources.components.IPropertyControl;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.core.util.TextUtils;

final class SvgTextOutputProperty extends ComboProperty {
    static final String AFTER = "Environment/export/org.freeplane.plugin.svg.export.pdf.convert_text_to_shapes";
    static final String PATH = AFTER + "/" + SvgTextOutput.PROPERTY;

    static void register(OptionPanelBuilder options) {
        options.addCreator(AFTER,
                new IPropertyControlCreator() {
                    @Override
                    public IPropertyControl createControl() {
                        return create();
                    }

                    @Override
                    public String getPropertyName() {
                        return SvgTextOutput.PROPERTY;
                    }
                }, SvgTextOutput.PROPERTY, IndexedTree.AFTER);
    }

    static SvgTextOutputProperty create() {
        List<String> values = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (SvgTextOutput choice : SvgTextOutput.values()) {
            values.add(choice.name());
            labels.add(TextUtils.getText("OptionPanel.svg_text_" + choice.name().toLowerCase(Locale.ROOT)));
        }
        return new SvgTextOutputProperty(values, labels);
    }

    private SvgTextOutputProperty(List<String> values, List<String> labels) {
        super(SvgTextOutput.PROPERTY, values, labels);
    }

    @Override
    public void setValue(String value) {
        super.setValue(SvgTextOutput.fromValue(value).name());
    }

    @Override
    protected String readValueFromPreferencesFile(Properties properties) {
        String value = super.readValueFromPreferencesFile(properties);
        if (value != null)
            return value;
        String legacy = properties.getProperty(SvgTextOutput.LEGACY_PROPERTY);
        return legacy == null ? null : SvgTextOutput.fromLegacyValue(legacy).name();
    }
}
