package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.UITools.DEFAULT_SCALER;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.paintRow;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.renderer;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import javax.swing.JList;
import javax.swing.SwingUtilities;

import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.junit.Test;

public class StylesPanelCurrentStyleMarkerTest {
    @Test
    public void outlinesOnlyTheCurrentStyle() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
                IStyle current = fixture.addStyle("Current");
                IStyle other = fixture.addStyle("Other");
                LogicalStyleModel assignment = LogicalStyleModel.createExtension(fixture.selected);
                assignment.setStyle(current);
                StylesPanel panel = new StylesPanel(fixture.mode);
                JList<StyleListItem> list = styleList(panel);
                list.setSelectionBackground(list.getBackground());
                BufferedImage marked = paintStyleRow(list, current);

                assignment.setStyle(other);
                panel.nodeChanged(null);
                BufferedImage unmarked = paintStyleRow(list, current);

                assertRectangle(marked, unmarked);
            }
        });
    }

    private static BufferedImage paintStyleRow(JList<StyleListItem> list, IStyle style) {
        final int index = rowFor(list, style);
        final Rectangle bounds = list.getCellBounds(index, index);
        return paintRow(renderer(list, index), bounds);
    }

    private static void assertRectangle(BufferedImage row, BufferedImage unmarked) {
        final int middleX = row.getWidth() / 2;
        final int middleY = row.getHeight() / 2;
        final int inset = DEFAULT_SCALER.scale(2);
        final int right = row.getWidth() - inset - 1;
        final int bottom = row.getHeight() - inset - 1;

        assertThat(row.getRGB(inset, middleY)).as("left border").isNotEqualTo(unmarked.getRGB(inset, middleY));
        assertThat(row.getRGB(right, middleY)).as("right border").isNotEqualTo(unmarked.getRGB(right, middleY));
        assertThat(row.getRGB(middleX, inset)).as("top border").isNotEqualTo(unmarked.getRGB(middleX, inset));
        assertThat(row.getRGB(middleX, bottom)).as("bottom border").isNotEqualTo(unmarked.getRGB(middleX, bottom));
        assertThat(row.getRGB(0, middleY)).as("outside the rectangle").isEqualTo(unmarked.getRGB(0, middleY));
        assertThat(row.getRGB(inset + DEFAULT_SCALER.scale(3), middleY)).as("inside the rectangle").isEqualTo(unmarked.getRGB(inset + DEFAULT_SCALER.scale(3), middleY));
    }
}
