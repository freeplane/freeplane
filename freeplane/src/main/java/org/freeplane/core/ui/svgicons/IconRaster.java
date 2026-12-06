package org.freeplane.core.ui.svgicons;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

import javax.swing.Icon;

final class IconRaster {
    private IconRaster() {
    }

    static BufferedImage render(Icon icon, Component component, double scaleX, double scaleY, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scaleX, scaleY);
            icon.paintIcon(component, graphics, 0, 0);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    static void setDeviceOrigin(Graphics2D graphics, int x, int y, boolean alignToPixels) {
        AffineTransform transform = graphics.getTransform();
        double deviceX = transform.getTranslateX() + x * transform.getScaleX();
        double deviceY = transform.getTranslateY() + y * transform.getScaleY();
        if (alignToPixels) {
            deviceX = Math.round(deviceX);
            deviceY = Math.round(deviceY);
        }
        graphics.setTransform(AffineTransform.getTranslateInstance(deviceX, deviceY));
    }
}
