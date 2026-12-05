package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.withLookAndFeel;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.choose;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.paintRow;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.renderer;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.concurrent.FutureTask;

import javax.swing.JList;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

public class StylesPanelCurrentStyleMarkerTest {
    @Test
    public void drawsCurrentStyleRectangleInTheResolvedAccentColor() throws Exception {
        final FutureTask<Void> verifyMarker = new FutureTask<>(() -> {
            withLookAndFeel(new FlatLightLaf(), () -> {
                try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
                    final IStyle current = fixture.addStyle("Current");
                    final IStyle chosen = fixture.addStyle("Chosen");
                    LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
                    final StylesPanel panel = new StylesPanel(fixture.mode);
                    choose(panel, chosen);
                    final JList<StyleListItem> list = styleList(panel);

                    final BufferedImage currentRow = paintStyleRow(list, current);
                    final BufferedImage chosenRow = paintStyleRow(list, chosen);
                    final int accent = FreeplaneIconFactory.resolveSVGAccentColor(new Color(0x0071bc)).getRGB();

                    assertThat(accent).isEqualTo(UIManager.getColor("TabbedPane.underlineColor").getRGB());
                    assertRectangle(currentRow, accent);
                    assertThat(chosenRow.getRGB(2, chosenRow.getHeight() / 2))
                        .isEqualTo(list.getSelectionBackground().getRGB());
                }
            });
            return null;
        });
        SwingUtilities.invokeAndWait(verifyMarker);
        verifyMarker.get();
    }

    private static BufferedImage paintStyleRow(JList<StyleListItem> list, IStyle style) {
        final int index = rowFor(list, style);
        final Rectangle bounds = list.getCellBounds(index, index);
        return paintRow(renderer(list, index), bounds);
    }

    private static void assertRectangle(BufferedImage row, int accent) {
        final int middleX = row.getWidth() / 2;
        final int middleY = row.getHeight() / 2;
        final int right = row.getWidth() - 3;
        final int bottom = row.getHeight() - 3;

        assertThat(row.getRGB(2, middleY)).as("left border").isEqualTo(accent);
        assertThat(row.getRGB(right, middleY)).as("right border").isEqualTo(accent);
        assertThat(row.getRGB(middleX, 2)).as("top border").isEqualTo(accent);
        assertThat(row.getRGB(middleX, bottom)).as("bottom border").isEqualTo(accent);
        assertThat(row.getRGB(0, middleY)).as("outside the rectangle").isNotEqualTo(accent);
        assertThat(row.getRGB(4, middleY)).as("inside the rectangle").isNotEqualTo(accent);
    }
}
