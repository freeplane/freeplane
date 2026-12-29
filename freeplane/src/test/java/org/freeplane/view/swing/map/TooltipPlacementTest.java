package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.Test;

public class TooltipPlacementTest extends MapViewTitleTestSupport {
    private final Rectangle screen = new Rectangle(100, 50, 800, 600);
    private final Dimension size = new Dimension(320, 200);

    @Test
    public void movesThePopupOnlyEnoughToFitTheScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MainView main = new MainView();
            Point anchor = new Point(0, 29);
            assertThat(TooltipPlacement.bounds(main, anchor, new Point(120, 60), size, screen))
                    .isEqualTo(new Rectangle(0, 29, 320, 200));
            assertThat(TooltipPlacement.bounds(main, anchor, new Point(800, 500), size, screen))
                    .isEqualTo(new Rectangle(-220, 29, 320, 121));
            assertThat(anchor).isEqualTo(new Point(0, 29));
            assertThat(size).isEqualTo(new Dimension(320, 200));
        });
    }

    @Test
    public void anchorsAboveOrBelowTheComponent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JLabel label = new JLabel();
            label.setSize(100, 30);
            Point origin = new Point(300, 450);
            assertThat(TooltipPlacement.bounds(label, null, origin, size, screen))
                    .isEqualTo(new Rectangle(0, 29, 320, 171));
            label.putClientProperty(NodeTooltipManager.TOOLTIP_LOCATION_PROPERTY, NodeTooltipManager.TOOLTIP_LOCATION_ABOVE);
            assertThat(TooltipPlacement.bounds(label, null, origin, size, screen))
                    .isEqualTo(new Rectangle(0, -200, 320, 200));
        });
    }
}
