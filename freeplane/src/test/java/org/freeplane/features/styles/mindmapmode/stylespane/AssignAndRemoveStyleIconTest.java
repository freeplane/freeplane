package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.freeplane.core.ui.svgicons.SVGIconTestSupport.withLookAndFeel;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.net.URL;

import javax.swing.Icon;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.kitfox.svg.SVGCache;

public class AssignAndRemoveStyleIconTest {
    @Test
    public void rendersFrontPaletteAndRevertAtRowIconSize() throws Exception {
        try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
            final URL resource = ResourceController.getResourceController().getIconResource(
                "/images/stylePaneAssignAndRemove.svg" + ResourceController.USE_ACCENT_COLOR_QUERY);
            assertThat(resource).isNotNull();
            final URI document = SVGCache.getSVGUniverse().getStreamBuiltURI(resource.getPath() + "?" + resource.getQuery());
            try {
                for (LookAndFeel lookAndFeel : new LookAndFeel[] {new FlatLightLaf(), new FlatDarkLaf()}) {
                    SVGCache.getSVGUniverse().removeDocument(document);
                    withLookAndFeel(lookAndFeel, () -> {
                        final BufferedImage image = render(resource);
                        final Color foreground = UIManager.getColor("Label.foreground");
                        assertPixel(image, 6, 1, UIManager.getColor("TabbedPane.underlineColor"), "rounded outline");
                        assertPixel(image, 5, 4, foreground, "palette dot");
                        assertPixel(image, 15, 12, foreground, "Revert curve");
                        assertThat(new Color(image.getRGB(8, 14), true).getAlpha()).as("clearance by Revert").isZero();
                        assertThat(new Color(image.getRGB(13, 12), true).getAlpha()).as("inside Revert").isZero();
                    });
                }
            }
            finally {
                SVGCache.getSVGUniverse().removeDocument(document);
            }
        }
    }

    private static BufferedImage render(URL resource) {
        final int size = StyleRowLayout.ASSIGN_AND_REMOVE_ICON_SIZE;
        final Icon icon = FreeplaneIconFactory.createSVGIcon(resource, size);
        assertThat(icon.getIconWidth()).isEqualTo(size);
        assertThat(icon.getIconHeight()).isEqualTo(size);
        final BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            icon.paintIcon(null, graphics, 0, 0);
        }
        finally {
            graphics.dispose();
        }
        return image;
    }

    private static void assertPixel(BufferedImage image, int x, int y, Color expected, String description) {
        final Color pixel = new Color(image.getRGB(x, y), true);
        assertThat(pixel.getAlpha()).as(description).isGreaterThan(32);
        assertThat(pixel.getRed()).as(description + " red").isCloseTo(expected.getRed(), within(5));
        assertThat(pixel.getGreen()).as(description + " green").isCloseTo(expected.getGreen(), within(5));
        assertThat(pixel.getBlue()).as(description + " blue").isCloseTo(expected.getBlue(), within(5));
    }
}
