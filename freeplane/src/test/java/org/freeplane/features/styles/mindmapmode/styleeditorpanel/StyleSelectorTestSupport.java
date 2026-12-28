package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayer;

import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.features.map.NodeModel;

public class StyleSelectorTestSupport {
    private final UIScaler scaler;

    public StyleSelectorTestSupport(UIScaler scaler) {
        this.scaler = scaler;
    }

    public JLayer<JComponent> wrapStyleSelector(JComboBox<?> box, NodeModel node) {
        return new StyleBoxModificationLayer(() -> node, scaler).wrap(box);
    }
}
