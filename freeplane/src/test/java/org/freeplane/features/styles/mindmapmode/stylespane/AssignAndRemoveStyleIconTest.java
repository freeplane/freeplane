package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.net.URL;

import javax.swing.Icon;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.svgicons.FreeplaneIconFactory;
import org.junit.Test;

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
                SVGCache.getSVGUniverse().removeDocument(document);
                BufferedImage image = render(resource);

                assertThat(image.getRGB(6, 1) >>> 24).as("rounded outline").isGreaterThan(32);
                assertThat(image.getRGB(5, 4) >>> 24).as("palette dot").isGreaterThan(32);
                assertThat(image.getRGB(15, 12) >>> 24).as("Revert curve").isGreaterThan(32);
                assertThat(image.getRGB(8, 14) >>> 24).as("clearance by Revert").isZero();
                assertThat(image.getRGB(13, 12) >>> 24).as("inside Revert").isZero();
            }
            finally {
                SVGCache.getSVGUniverse().removeDocument(document);
            }
        }
    }

    private static BufferedImage render(URL resource) {
        final int size = 17;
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
}
