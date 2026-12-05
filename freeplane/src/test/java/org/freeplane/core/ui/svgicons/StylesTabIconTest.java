package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.configureIconProperties;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.renderStylesTabIcon;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.withLookAndFeel;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.image.BufferedImage;

import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

public class StylesTabIconTest {
    private static final int TAB_SIZE = 16;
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
    public void rendersDiagonalPalettesWithTransparentBackground() throws Exception {
        withLookAndFeel(new FlatLightLaf(), () -> {
            final BufferedImage image = renderStylesTabIcon(TAB_SIZE);
            final Color accent = UIManager.getColor("TabbedPane.underlineColor");
            final Color foreground = UIManager.getColor("Label.foreground");

            assertPaintedPixel(image, 3, 3, accent, "rear palette dot");
            assertPaintedPixel(image, 8, 8, accent, "front palette dot");
            assertPaintedPixel(image, 1, 4, foreground, "rear palette contour");
            assertPaintedPixel(image, 9, 6, foreground, "front palette contour");
            assertPaintedPixel(image, 9, 15, accent, "bottom of the front selection outline");
            assertThat(new Color(image.getRGB(15, 15), true).getAlpha()).as("outside the rounded corner").isZero();
            assertThat(new Color(image.getRGB(6, 5), true).getAlpha()).as("between the front outline and palette").isZero();
        });
    }

    @Test
    public void usesLookAndFeelColorsForPaletteAndSelectionOutline() throws Exception {
        for (LookAndFeel lookAndFeel : new LookAndFeel[] {new FlatLightLaf(), new FlatDarkLaf()}) {
            withLookAndFeel(lookAndFeel, () -> {
                final BufferedImage image = renderStylesTabIcon(TAB_SIZE);
                assertPaintedPixel(image, 1, 4, UIManager.getColor("Label.foreground"), "rear palette contour");
                assertPaintedPixel(image, 8, 8, UIManager.getColor("TabbedPane.underlineColor"), "front palette dot");
                assertPaintedPixel(image, 9, 15, UIManager.getColor("TabbedPane.underlineColor"), "front selection outline");
            });
        }
    }

    private static void assertPaintedPixel(BufferedImage image, int x, int y, Color expected, String description) {
        final Color pixel = new Color(image.getRGB(x, y), true);
        assertThat(pixel.getAlpha()).as(description).isGreaterThan(32);
        assertThat(pixel.getRed()).as(description + " red").isCloseTo(expected.getRed(), within(5));
        assertThat(pixel.getGreen()).as(description + " green").isCloseTo(expected.getGreen(), within(5));
        assertThat(pixel.getBlue()).as(description + " blue").isCloseTo(expected.getBlue(), within(5));
    }
}
