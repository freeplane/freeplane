package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import org.junit.Test;

public class FoldedNodeCountBadgeTest {
    private static final Rectangle BOUNDS = new Rectangle(20, 20, 40, 40);
    private static final Font FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private static final int IMAGE_SIZE = 80;

    @Test
    public void staysInsideBounds() {
        for (String label : new String[] {"7", "999", "4.6k"}) {
            for (boolean isHighlighted : new boolean[] {false, true}) {
                BufferedImage image = paint(label, isHighlighted, BOUNDS);
                for (int x = 0; x < IMAGE_SIZE; x++)
                    for (int y = 0; y < IMAGE_SIZE; y++)
                        if (!BOUNDS.contains(x, y))
                            assertThat(image.getRGB(x, y)).as("%s at %d, %d", label, x, y).isZero();
            }
        }
    }

    @Test
    public void usesBandColor() {
        BufferedImage image = paint("7", false, BOUNDS);

        assertThat(count(image, FoldedNodeCountBand.YELLOW.getColor())).isGreaterThan(100);
        assertThat(count(image, Color.BLACK)).isGreaterThan(5);
    }

    @Test
    public void keepsLabelIfHighlighted() {
        int textPixels = count(paint("999", false, BOUNDS), Color.BLACK);

        assertThat(textPixels).isGreaterThan(5);
        assertThat(count(paint("999", true, BOUNDS), Color.BLACK)).isEqualTo(textPixels);
    }

    @Test
    public void paintsNoTextInTinyBounds() {
        BufferedImage image = paint("999", false, new Rectangle(20, 20, 6, 6));

        assertThat(count(image, FoldedNodeCountBand.YELLOW.getColor())).isGreaterThan(0);
        assertThat(count(image, Color.BLACK)).isZero();
    }

    private BufferedImage paint(String label, boolean isHighlighted, Rectangle bounds) {
        BufferedImage image = new BufferedImage(IMAGE_SIZE, IMAGE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        new FoldedNodeCountBadge(label, FoldedNodeCountBand.YELLOW, Color.BLUE, isHighlighted).paint(graphics, FONT, bounds);
        graphics.dispose();
        return image;
    }

    private int count(BufferedImage image, Color color) {
        int count = 0;
        for (int x = 0; x < IMAGE_SIZE; x++)
            for (int y = 0; y < IMAGE_SIZE; y++)
                if (image.getRGB(x, y) == color.getRGB())
                    count++;
        return count;
    }
}
