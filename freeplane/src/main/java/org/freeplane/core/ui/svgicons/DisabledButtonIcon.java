package org.freeplane.core.ui.svgicons;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

/** Supplies disabled artwork at the resolution of the graphics painting the button. */
public final class DisabledButtonIcon implements Icon {
    private static final int CACHED_SCALE_COUNT = 4;
    private static final Point2D.Double UNIT_SCALE = new Point2D.Double(1, 1);

    private final AbstractButton button;
    private final boolean selected;
    private Icon cachedSource;
    private LookAndFeel cachedLookAndFeel;
    private int cachedWidth;
    private int cachedHeight;
    private Map<Point2D.Double, Optional<Icon>> cachedIcons;

    private DisabledButtonIcon(AbstractButton button, boolean selected) {
        this.button = button;
        this.selected = selected;
    }

    /** Installs the disabled icon slots on a newly created factory control. */
    public static void install(AbstractButton button) {
        button.setDisabledIcon(new DisabledButtonIcon(button, false));
        button.setDisabledSelectedIcon(new DisabledButtonIcon(button, true));
    }

    @Override
    public int getIconWidth() {
        Icon icon = sourceIcon();
        return icon == null ? 0 : icon.getIconWidth();
    }

    @Override
    public int getIconHeight() {
        Icon icon = sourceIcon();
        return icon == null ? 0 : icon.getIconHeight();
    }

    private Icon sourceIcon() {
        if (!selected)
            return button.getIcon();
        Icon selectedIcon = button.getSelectedIcon();
        return selectedIcon != null ? selectedIcon : button.getDisabledIcon();
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Icon source = sourceIcon();
        if (source == null || source.getIconWidth() <= 0 || source.getIconHeight() <= 0)
            return;
        if (selected && button.getSelectedIcon() == null) {
            // The ordinary disabled slot may have been replaced with explicit artwork.
            source.paintIcon(button, graphics, x, y);
            return;
        }

        AffineTransform transform = graphics instanceof Graphics2D
                ? ((Graphics2D) graphics).getTransform() : null;
        Point2D.Double scale = paintScale(transform);
        Icon disabled = disabledIcon(source, scale);
        if (disabled == null) {
            if (!(button instanceof JMenuItem))
                source.paintIcon(button, graphics, x, y);
        } else if (UNIT_SCALE.equals(scale)) {
            disabled.paintIcon(button, graphics, x, y);
        } else {
            Graphics2D deviceGraphics = (Graphics2D) graphics.create();
            try {
                deviceGraphics.clipRect(x, y, source.getIconWidth(), source.getIconHeight());
                IconRaster.setDeviceOrigin(deviceGraphics, x, y, true);
                disabled.paintIcon(button, deviceGraphics, 0, 0);
            } finally {
                deviceGraphics.dispose();
            }
        }
    }

    private static Point2D.Double paintScale(AffineTransform transform) {
        if (transform == null || transform.getShearX() != 0 || transform.getShearY() != 0)
            return UNIT_SCALE;
        double scaleX = transform.getScaleX();
        double scaleY = transform.getScaleY();
        if (scaleX <= 0 || scaleY <= 0 || !Double.isFinite(scaleX) || !Double.isFinite(scaleY))
            return UNIT_SCALE;
        return new Point2D.Double(scaleX, scaleY);
    }

    private Icon disabledIcon(Icon source, Point2D.Double scale) {
        LookAndFeel lookAndFeel = UIManager.getLookAndFeel();
        int width = source.getIconWidth();
        int height = source.getIconHeight();
        if (cachedIcons == null) {
            cachedIcons = new LinkedHashMap<Point2D.Double, Optional<Icon>>(CACHED_SCALE_COUNT, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Point2D.Double, Optional<Icon>> eldest) {
                    return size() > CACHED_SCALE_COUNT;
                }
            };
        }
        if (cachedSource != source || cachedWidth != width || cachedHeight != height
                || cachedLookAndFeel != lookAndFeel) {
            cachedIcons.clear();
            cachedSource = source;
            cachedWidth = width;
            cachedHeight = height;
            cachedLookAndFeel = lookAndFeel;
        }
        return cachedIcons.computeIfAbsent(scale,
                key -> Optional.ofNullable(createDisabledIcon(source, lookAndFeel, key))).orElse(null);
    }

    private Icon createDisabledIcon(Icon source, LookAndFeel lookAndFeel, Point2D.Double scale) {
        Icon artwork = source;
        if (!UNIT_SCALE.equals(scale)) {
            int width = (int) Math.ceil(source.getIconWidth() * scale.x);
            int height = (int) Math.ceil(source.getIconHeight() * scale.y);
            BufferedImage image = source instanceof CachingIcon
                    ? ((CachingIcon) source).getCachedImage(scale.x, scale.y) : null;
            if (image == null || image.getWidth() != width || image.getHeight() != height)
                image = IconRaster.render(source, button, scale.x, scale.y, width, height);
            artwork = new ImageIcon(image);
        }
        return selected ? lookAndFeel.getDisabledSelectedIcon(button, artwork)
                : lookAndFeel.getDisabledIcon(button, artwork);
    }
}
