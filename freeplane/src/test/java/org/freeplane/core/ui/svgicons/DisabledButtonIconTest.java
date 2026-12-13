package org.freeplane.core.ui.svgicons;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JToggleButton;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;

import org.freeplane.core.awt.GraphicsHints;
import org.junit.Test;

public class DisabledButtonIconTest {
    @Test
    public void reusesTheDisabledImageWhenReturningToAMonitorScale() throws Exception {
        RecordingLookAndFeel style = new RecordingLookAndFeel(Color.RED);
        withLookAndFeel(style, () -> {
            JButton button = disabledButton(solidIcon(16, 16, Color.BLUE));

            paint(button, 1);
            BufferedImage firstScaledPaint = paint(button, 1.25);
            BufferedImage retinaPaint = paint(button, 2);
            BufferedImage secondScaledPaint = paint(button, 1.25);

            assertThat(style.inputSizes).containsExactly(new Dimension(16, 16),
                    new Dimension(20, 20), new Dimension(32, 32));
            assertThat(button.getDisabledIcon().getIconWidth()).isEqualTo(16);
            assertThat(button.getDisabledIcon().getIconHeight()).isEqualTo(16);
            assertThat(pixels(secondScaledPaint)).containsExactly(pixels(firstScaledPaint));
            assertThat(secondScaledPaint.getRGB(14, 16)).isEqualTo(Color.RED.getRGB());
            assertThat(secondScaledPaint.getRGB(33, 35)).isEqualTo(Color.RED.getRGB());
            assertThat(secondScaledPaint.getRGB(34, 35)).isNotEqualTo(Color.RED.getRGB());
            assertThat(retinaPaint.getRGB(20, 22)).isEqualTo(Color.RED.getRGB());
        });
    }

    @Test
    public void repaintsDisabledArtworkAfterTheSourceOrLookAndFeelChanges() throws Exception {
        RecordingLookAndFeel firstStyle = new RecordingLookAndFeel(Color.RED);
        withLookAndFeel(firstStyle, () -> {
            JButton button = disabledButton(solidIcon(16, 16, Color.BLUE));
            assertThat(paint(button, 1.25).getRGB(24, 26)).isEqualTo(Color.RED.getRGB());

            button.setIcon(solidIcon(8, 8, Color.CYAN));
            BufferedImage replacement = paint(button, 1.25);

            assertThat(firstStyle.inputSizes).containsExactly(new Dimension(20, 20), new Dimension(10, 10));
            assertThat(firstStyle.inputIcons.get(1)).isNotSameAs(firstStyle.inputIcons.get(0));
            assertThat(((ImageIcon) firstStyle.inputIcons.get(1)).getImage()).isInstanceOf(BufferedImage.class);
            BufferedImage input = (BufferedImage) ((ImageIcon) firstStyle.inputIcons.get(1)).getImage();
            assertThat(input.getRGB(5, 5)).isEqualTo(Color.CYAN.getRGB());
            assertThat(button.getDisabledIcon().getIconWidth()).isEqualTo(8);
            assertThat(replacement.getRGB(24, 26)).isEqualTo(Color.RED.getRGB());

            RecordingLookAndFeel secondStyle = new RecordingLookAndFeel(Color.GREEN);
            setLookAndFeel(secondStyle);
            button.updateUI();
            assertThat(paint(button, 1.25).getRGB(24, 26)).isEqualTo(Color.GREEN.getRGB());
            assertThat(secondStyle.inputSizes).containsExactly(new Dimension(10, 10));
        });
    }

    @Test
    public void usesTheSelectedIconAndRespectsExplicitDisabledArtwork() throws Exception {
        RecordingLookAndFeel style = new RecordingLookAndFeel(Color.RED);
        withLookAndFeel(style, () -> {
            JToggleButton button = new JToggleButton(solidIcon(16, 16, Color.BLUE));
            DisabledButtonIcon.install(button);
            button.setEnabled(false);
            button.setSelected(true);

            assertThat(paint(button, 1.25).getRGB(24, 26)).isEqualTo(Color.RED.getRGB());
            assertThat(style.selectedInputSizes).isEmpty();
            button.setSelectedIcon(solidIcon(12, 12, Color.CYAN));
            assertThat(paint(button, 1.25).getRGB(24, 26)).isEqualTo(Color.RED.getRGB());
            assertThat(style.inputSizes).containsExactly(new Dimension(20, 20));
            assertThat(style.selectedInputSizes).containsExactly(new Dimension(15, 15));

            button.setDisabledIcon(solidIcon(16, 16, Color.GREEN));
            button.setSelectedIcon(null);
            assertThat(paint(button, 1.25).getRGB(24, 26)).isEqualTo(Color.GREEN.getRGB());
            button.setDisabledSelectedIcon(solidIcon(16, 16, Color.MAGENTA));
            assertThat(paint(button, 1.25).getRGB(24, 26)).isEqualTo(Color.MAGENTA.getRGB());
            button.setSelected(false);
            assertThat(paint(button, 1.25).getRGB(24, 26)).isEqualTo(Color.GREEN.getRGB());
        });
    }

    @Test
    public void preservesTheExistingRenderingAtUnitScale() throws Exception {
        for (LookAndFeel style : new LookAndFeel[] {new MetalLookAndFeel(), new RecordingLookAndFeel(null)}) {
            withLookAndFeel(style, () -> {
                Icon source = solidIcon(16, 16, Color.BLUE);
                assertSameUnitScaleOutput(new JButton(source), new JButton(source));
                JMenuItem item = new JMenuItem(source);
                assertSameUnitScaleOutput(item, new JMenuItem(source));
                assertSameUnitScaleOutput(new JMenuItem(), new JMenuItem());
            });
        }
    }

    @Test
    public void reusesTheSourceRasterAtTheSameScale() throws Exception {
        RecordingLookAndFeel style = new RecordingLookAndFeel(Color.RED);
        withLookAndFeel(style, () -> {
            AtomicInteger sourcePaints = new AtomicInteger();
            CachingIcon source = countingSourceIcon(16, sourcePaints);
            paintWithSourceCache(source, 1.25);
            BufferedImage cachedRaster = source.getCachedImage(1.25, 1.25);
            JButton button = disabledButton(source);

            BufferedImage disabled = paint(button, 1.25);

            assertThat(style.inputSizes).containsExactly(new Dimension(20, 20));
            assertThat(((ImageIcon) style.inputIcons.get(0)).getImage()).isSameAs(cachedRaster);
            assertThat(sourcePaints.get()).isEqualTo(1);
            assertThat(disabled.getRGB(24, 26)).isEqualTo(Color.RED.getRGB());
        });
    }

    @Test
    public void rendersTheSourceWhenTheCachedRasterDoesNotMatch() throws Exception {
        RecordingLookAndFeel style = new RecordingLookAndFeel(Color.RED);
        withLookAndFeel(style, () -> {
            AtomicInteger sourcePaints = new AtomicInteger();
            CachingIcon source = countingSourceIcon(15, sourcePaints);
            paintWithSourceCache(source, 1.25);
            BufferedImage cachedRaster = source.getCachedImage(1.25, 1.25);
            JButton button = disabledButton(source);

            paint(button, 1.25);
            paint(button, 2);

            assertThat(cachedRaster.getWidth()).isEqualTo(18);
            assertThat(style.inputSizes).containsExactly(new Dimension(19, 19), new Dimension(30, 30));
            assertThat(sourcePaints.get()).isEqualTo(3);
            assertThat(source.getCachedImage(1.25, 1.25)).isSameAs(cachedRaster);
            assertThat(source.getCachedImage(2, 2)).isNull();
        });
    }

    private static CachingIcon countingSourceIcon(int size, AtomicInteger sourcePaints) {
        ImageIcon source = (ImageIcon) solidIcon(size, size, Color.BLUE);
        return new CachingIcon(() -> new ImageIcon(source.getImage()) {
            @Override
            public synchronized void paintIcon(Component component, Graphics graphics, int x, int y) {
                sourcePaints.incrementAndGet();
                super.paintIcon(component, graphics, x, y);
            }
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

    public static void withLookAndFeel(LookAndFeel style, Runnable test) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LookAndFeel previous = UIManager.getLookAndFeel();
            try {
                setLookAndFeel(style);
                test.run();
            } finally {
                setLookAndFeel(previous);
            }
        });
    }

    private static void setLookAndFeel(LookAndFeel style) {
        try {
            UIManager.setLookAndFeel(style);
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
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

    public static Icon solidIcon(int width, int height, Color color) {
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

    public static final class RecordingLookAndFeel extends MetalLookAndFeel {
        private final Color color;
        public final List<Dimension> inputSizes = new ArrayList<>();
        private final List<Icon> inputIcons = new ArrayList<>();
        private final List<Dimension> selectedInputSizes = new ArrayList<>();

        public RecordingLookAndFeel(Color color) {
            this.color = color;
        }

        @Override
        public Icon getDisabledIcon(javax.swing.JComponent component, Icon icon) {
            if (icon == null)
                return null;
            inputSizes.add(new Dimension(icon.getIconWidth(), icon.getIconHeight()));
            inputIcons.add(icon);
            return color == null ? null : solidIcon(icon.getIconWidth(), icon.getIconHeight(), color);
        }

        @Override
        public Icon getDisabledSelectedIcon(javax.swing.JComponent component, Icon icon) {
            selectedInputSizes.add(new Dimension(icon.getIconWidth(), icon.getIconHeight()));
            return solidIcon(icon.getIconWidth(), icon.getIconHeight(), color);
        }
    }
}
