package org.freeplane.main.application;

import static java.awt.RenderingHints.KEY_INTERPOLATION;
import static java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC;
import static java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.assertArrayEquals;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.Arrays;
import java.util.function.Consumer;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

import org.junit.Test;

public class FreeplaneSplashModernTest {
    @Test
    public void smoothsTheSplashArtworkWhenScaled() {
        ImageIcon splash = new ImageIcon(splashArtwork());

        for (double scale : new double[] {1.25, 1.5}) {
            BufferedImage actual = render(splash, scale, VALUE_INTERPOLATION_NEAREST_NEIGHBOR,
                    graphics -> FreeplaneSplashModern.paintSplashImage(null, graphics, splash));
            BufferedImage bicubic = render(splash, scale, VALUE_INTERPOLATION_BICUBIC,
                    graphics -> splash.paintIcon(null, graphics, 0, 0));
            BufferedImage nearest = render(splash, scale, VALUE_INTERPOLATION_NEAREST_NEIGHBOR,
                    graphics -> splash.paintIcon(null, graphics, 0, 0));

            int[] actualPixels = pixels(actual);
            assertArrayEquals(pixels(bicubic), actualPixels);
            assertThat(Arrays.equals(actualPixels, pixels(nearest))).isFalse();
        }
    }

    @Test
    public void preservesTheOriginalArtworkAtUnitScale() throws Exception {
        URL resource = splashArtwork();
        BufferedImage original = ImageIO.read(resource);
        ImageIcon splash = new ImageIcon(resource);

        BufferedImage actual = render(splash, 1, VALUE_INTERPOLATION_NEAREST_NEIGHBOR,
                graphics -> FreeplaneSplashModern.paintSplashImage(null, graphics, splash));

        assertArrayEquals(pixels(original), pixels(actual));
    }

    private static URL splashArtwork() {
        URL resource = FreeplaneSplashModern.class.getResource("/images/Freeplane_splash.png");
        assertThat(resource).isNotNull();
        return resource;
    }

    private static BufferedImage render(ImageIcon icon, double scale, Object interpolation, Consumer<Graphics2D> paint) {
        int width = (int) Math.ceil(icon.getIconWidth() * scale);
        int height = (int) Math.ceil(icon.getIconHeight() * scale);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.scale(scale, scale);
            graphics.setRenderingHint(KEY_INTERPOLATION, interpolation);
            paint.accept(graphics);
            assertThat(graphics.getRenderingHint(KEY_INTERPOLATION)).isSameAs(interpolation);
        } finally {
            graphics.dispose();
        }
        return result;
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
