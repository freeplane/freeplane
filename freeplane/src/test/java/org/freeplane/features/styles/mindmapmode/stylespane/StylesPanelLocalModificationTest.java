package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.util.Collections;

import javax.swing.SwingUtilities;

import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.LocalModificationTracker;
import org.junit.Test;

public class StylesPanelLocalModificationTest {
    @Test
    public void appliesStyleAndClearsEachSelectedNodesOwnLocalValues() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final IStyle style = fixture.addStyle("Chosen style");
            final NodeModel primary = fixture.selected;
            final NodeModel secondary = new NodeModel(fixture.map);
            final NodeModel unselected = new NodeModel(fixture.map);
            secondary.setParent(fixture.root);
            unselected.setParent(fixture.root);
            primary.setText("Primary node");
            secondary.setText("Secondary node");
            NodeStyleModel.createNodeStyleModel(primary).setFontSize(24);
            EdgeModel.createEdgeModel(secondary).setColor(Color.BLUE);
            EdgeModel.createEdgeModel(unselected).setColor(Color.RED);
            fixture.select(primary, secondary);

            SwingUtilities.invokeAndWait(() -> {
                try {
                    LocalModificationTracker.publish(primary, 1, Collections.singletonList(
                        new LocalModificationTracker.Item("Font size", () -> {}, () -> {
                            throw new AssertionError("This command must not use the badge's Revert action");
                        })));
                    final StylesPanel panel = fixture.openStylesPanel();
                    StylesPanelAssignmentTest.menuItem(panel, style, "styles_panel.apply_style_and_reset").doClick(0);

                    assertThat(LogicalStyleModel.getStyle(primary)).isEqualTo(style);
                    assertThat(LogicalStyleModel.getStyle(secondary)).isEqualTo(style);
                    assertThat(NodeStyleModel.getFontSize(primary)).isNull();
                    assertThat(EdgeModel.getModel(secondary)).isNull();
                    assertThat(LogicalStyleModel.getStyle(unselected)).isNull();
                    assertThat(EdgeModel.getModel(unselected).getColor()).isEqualTo(Color.RED);
                    assertThat(primary.getText()).isEqualTo("Primary node");
                    assertThat(secondary.getText()).isEqualTo("Secondary node");

                    fixture.undo.undo();
                    assertThat(LogicalStyleModel.getStyle(primary)).isNull();
                    assertThat(LogicalStyleModel.getStyle(secondary)).isNull();
                    assertThat(NodeStyleModel.getFontSize(primary)).isEqualTo(24);
                    assertThat(EdgeModel.getModel(secondary).getColor()).isEqualTo(Color.BLUE);
                }
                finally {
                    LocalModificationTracker.publish(null, 0, Collections.emptyList());
                }
            });
            SwingUtilities.invokeAndWait(() -> {});
        }
    }
}
