package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

import org.freeplane.core.awt.GraphicsHints;
import org.junit.Test;

public class DisabledButtonIconTest {
    @Test
    public void reusesTheDisabledImageWhenReturningToAMonitorScale() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingIcon source = new RecordingIcon(16);
            JButton button = disabledButton(source);

            paint(button, 1);
            BufferedImage firstScaledPaint = paint(button, 1.25);
            paint(button, 2);
            BufferedImage secondScaledPaint = paint(button, 1.25);

            assertThat(source.rasterScales).containsExactly(1.25, 2.0);
            assertThat(button.getDisabledIcon().getIconWidth()).isEqualTo(16);
            assertThat(button.getDisabledIcon().getIconHeight()).isEqualTo(16);
            assertThat(pixels(secondScaledPaint)).containsExactly(pixels(firstScaledPaint));
        });
    }

    @Test
    public void repaintsDisabledArtworkAfterTheSourceChanges() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingIcon original = new RecordingIcon(16);
            JButton button = disabledButton(original);
            paint(button, 1.25);

            RecordingIcon replacement = new RecordingIcon(16);
            button.setIcon(replacement);
            paint(button, 1.25);

            RecordingIcon smaller = new RecordingIcon(8);
            button.setIcon(smaller);
            paint(button, 1.25);

            assertThat(original.rasterScales).containsExactly(1.25);
            assertThat(replacement.rasterScales).containsExactly(1.25);
            assertThat(smaller.rasterScales).containsExactly(1.25);
            assertThat(button.getDisabledIcon().getIconWidth()).isEqualTo(8);
            assertThat(button.getDisabledIcon().getIconHeight()).isEqualTo(8);
        });
    }

    @Test
    public void usesTheSelectedIconAndRespectsExplicitDisabledArtwork() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingIcon ordinary = new RecordingIcon(16);
            JToggleButton button = new JToggleButton(ordinary);
            DisabledButtonIcon.install(button);
            button.setEnabled(false);
            button.setSelected(true);
            paint(button, 1.25);
            assertThat(ordinary.rasterScales).containsExactly(1.25);

            RecordingIcon selected = new RecordingIcon(12);
            button.setSelectedIcon(selected);
            paint(button, 1.25);
            assertThat(selected.rasterScales).containsExactly(1.25);
            assertThat(button.getDisabledSelectedIcon().getIconWidth()).isEqualTo(12);

            RecordingIcon disabled = new RecordingIcon(10);
            button.setDisabledIcon(disabled);
            button.setSelectedIcon(null);
            paint(button, 1.25);
            assertThat(disabled.directPaints).isEqualTo(1);

            RecordingIcon disabledSelected = new RecordingIcon(8);
            button.setDisabledSelectedIcon(disabledSelected);
            paint(button, 1.25);
            assertThat(disabledSelected.directPaints).isEqualTo(1);
            assertThat(disabled.directPaints).isEqualTo(1);

            button.setSelected(false);
            paint(button, 1.25);
            assertThat(disabled.directPaints).isEqualTo(2);
            assertThat(disabledSelected.directPaints).isEqualTo(1);
        });
    }

    @Test
    public void preservesTheExistingRenderingAtUnitScale() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Icon source = solidIcon(16, 16, Color.BLUE);
            assertSameUnitScaleOutput(new JButton(source), new JButton(source));
            assertSameUnitScaleOutput(new JMenuItem(source), new JMenuItem(source));
            assertSameUnitScaleOutput(new JMenuItem(), new JMenuItem());
        });
    }

    @Test
    public void reusesTheSourceRasterAtTheSameScale() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingIcon artwork = new RecordingIcon(16);
            CachingIcon source = new CachingIcon(() -> artwork);
            paintWithSourceCache(source, 1.25);
            assertThat(source.getCachedImage(1.25, 1.25).getWidth()).isEqualTo(20);

            paint(disabledButton(source), 1.25);

            assertThat(artwork.rasterScales).containsExactly(1.25);
        });
    }

    @Test
    public void rendersTheSourceWhenTheCachedRasterDoesNotMatch() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RecordingIcon artwork = new RecordingIcon(15);
            CachingIcon source = new CachingIcon(() -> artwork);
            paintWithSourceCache(source, 1.25);
            BufferedImage cachedRaster = source.getCachedImage(1.25, 1.25);
            JButton button = disabledButton(source);

            paint(button, 1.25);
            paint(button, 2);

            assertThat(cachedRaster.getWidth()).isEqualTo(18);
            assertThat(artwork.rasterScales).containsExactly(1.25, 1.25, 2.0);
            assertThat(source.getCachedImage(1.25, 1.25)).isSameAs(cachedRaster);
            assertThat(source.getCachedImage(2, 2)).isNull();
        });
    }

    private static void paintWithSourceCache(CachingIcon icon, double scale) {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            graphics.setRenderingHint(GraphicsHints.CACHE_ICONS, Boolean.TRUE);
            icon.paintIcon(null, graphics, 0, 0);
        } finally {
            graphics.dispose();
        }
        assertThat(image.getRGB(0, 0)).isEqualTo(Color.BLUE.getRGB());
    }

    private static void assertSameUnitScaleOutput(AbstractButton standard, AbstractButton installed) {
        standard.setEnabled(false);
        DisabledButtonIcon.install(installed);
        installed.setEnabled(false);

        assertThat(pixels(paint(installed, 1))).containsExactly(pixels(paint(standard, 1)));
    }

    private static JButton disabledButton(Icon icon) {
        JButton button = new JButton(icon);
        DisabledButtonIcon.install(button);
        button.setEnabled(false);
        return button;
    }

    public static void assertDisabledIconRendersAt125Percent(AbstractButton button, int size) {
        Icon icon = button.getIcon();
        assertThat(icon.getIconWidth()).isEqualTo(size);
        assertThat(icon.getIconHeight()).isEqualTo(size);
        RecordingIcon source = icon instanceof RecordingIcon ? (RecordingIcon) icon : new RecordingIcon(size);
        if (icon != source)
            button.setIcon(source);
        button.setEnabled(false);

        paint(button, 1.25);

        assertThat(button.getDisabledIcon().getIconWidth()).isEqualTo(size);
        assertThat(button.getDisabledIcon().getIconHeight()).isEqualTo(size);
        assertThat(source.rasterScales).containsExactly(1.25);
    }

    public static BufferedImage paint(AbstractButton button, double scale) {
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setSize(32, 32);
        BufferedImage image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.translate(4, 6);
            graphics.scale(scale, scale);
            button.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    public static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    public static ImageIcon solidIcon(int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(color);
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }
        return new ImageIcon(image);
    }

    public static final class RecordingIcon extends ImageIcon {
        private static final long serialVersionUID = 1L;
        private final List<Double> rasterScales = new ArrayList<>();
        private int directPaints;

        public RecordingIcon(int size) {
            super(solidIcon(size, size, Color.BLUE).getImage());
        }

        public void assertNotPainted() {
            assertThat(rasterScales).isEmpty();
            assertThat(directPaints).isZero();
        }

        @Override
        public synchronized void paintIcon(Component component, Graphics graphics, int x, int y) {
            AffineTransform transform = ((Graphics2D) graphics).getTransform();
            if (transform.getTranslateX() == 0 && transform.getTranslateY() == 0) {
                assertThat(transform.getScaleY()).isEqualTo(transform.getScaleX());
                rasterScales.add(transform.getScaleX());
                if (component instanceof AbstractButton)
                    assertDisabledRasterSize(graphics, (int) Math.ceil(getIconWidth() * transform.getScaleX()));
            }
            else
                directPaints++;
            super.paintIcon(component, graphics, x, y);
        }

        private void assertDisabledRasterSize(Graphics graphics, int size) {
            Graphics2D device = (Graphics2D) graphics.create();
            try {
                device.setTransform(new AffineTransform());
                assertThat(device.hitClip(size - 1, size - 1, 1, 1)).as("last pixel of %d px raster", size).isTrue();
                assertThat(device.hitClip(size, 0, 1, 1)).as("past right edge").isFalse();
                assertThat(device.hitClip(0, size, 1, 1)).as("past bottom edge").isFalse();
            }
            finally {
                device.dispose();
            }
        }
    }
}
