// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JComboBox;

import org.freeplane.core.resources.components.ComboProperty;
import org.freeplane.core.resources.components.IPropertyControl;
import org.freeplane.core.resources.components.IPropertyControlCreator;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.core.ui.IndexedTree;
import org.freeplane.core.util.TextUtils;

final class SvgReplacementFontProperty extends ComboProperty {
    static void register(OptionPanelBuilder options) {
        options.addCreator("Environment/export/" + ExportVectorGraphic.SVG_EMBED_FONTS, new IPropertyControlCreator() {
            @Override
            public String getPropertyName() {
                return SvgExportText.REPLACEMENT_FONT;
            }

            @Override
            public IPropertyControl createControl() {
                return new SvgReplacementFontProperty(SvgExportFonts.discover().replacementFamilies());
            }
        }, IndexedTree.AFTER);
    }

    SvgReplacementFontProperty(List<String> families) {
        super(SvgExportText.REPLACEMENT_FONT, values(families), displayValues(families));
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
