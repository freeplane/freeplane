package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.configureIconProperties;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.renderTabIcon;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.image.BufferedImage;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesTabIconTest {
    private static final String STYLES_TAB = "stylesTab.svg";
    private static final Color MAGENTA = new Color(0xb25abf);
    private static final Color BLUE = new Color(0x6193e1);
    private Controller previousController;

    @Before
    public void configureResources() {
        previousController = Controller.getCurrentController();
        final Controller controller = mock(Controller.class);
        final ResourceController resources = mock(ResourceController.class);
        configureIconProperties(resources);
        when(controller.getResourceController()).thenReturn(resources);
        Controller.setCurrentController(controller);
    }

    @After
    public void restoreController() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void rendersBlueEllipseOverMagentaRoundedRectangleOnTransparentBackground() {
        final BufferedImage image = renderTabIcon(STYLES_TAB, 16);

        assertThat(image.getRGB(5, 4)).as("upper-left rectangle").isEqualTo(MAGENTA.getRGB());
        assertThat(image.getRGB(10, 11)).as("lower-right ellipse").isEqualTo(BLUE.getRGB());
        assertThat(image.getRGB(9, 8)).as("ellipse over rectangle").isEqualTo(BLUE.getRGB());
        assertTransparent(image, 15, 0, "above the ellipse");
        assertTransparent(image, 0, 15, "below the rectangle");
        assertTransparent(image, 15, 15, "outside the ellipse");
    }

    @Test
    public void keepsBothNodeFillsAndTheRoundedCorner() {
        BufferedImage image = renderTabIcon(STYLES_TAB, 72);

        assertThat(image.getRGB(2, 20) >>> 24).as("rectangle border").isPositive();
        assertThat(image.getRGB(45, 69) >>> 24).as("ellipse border").isPositive();
        assertThat(image.getRGB(27, 22)).as("rectangle fill").isEqualTo(MAGENTA.getRGB());
        assertThat(image.getRGB(45, 50)).as("ellipse fill").isEqualTo(BLUE.getRGB());
        assertTransparent(image, 1, 3, "outside the rounded corner");
    }

    private static void assertTransparent(BufferedImage image, int x, int y, String description) {
        assertThat(new Color(image.getRGB(x, y), true).getAlpha()).as(description).isZero();
    }
}
