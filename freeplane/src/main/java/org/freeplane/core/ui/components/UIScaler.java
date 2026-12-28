package org.freeplane.core.ui.components;

import java.awt.BasicStroke;
import java.awt.Font;

public class UIScaler {
    private final float scaleFactor;

    public UIScaler(float scaleFactor) {
        this.scaleFactor = scaleFactor;
    }

    public int scale(int size) {
        return Math.round(scale((float) size));
    }

    public float scale(float size) {
        return size * scaleFactor;
    }

    public Font scale(Font font) {
        return font.deriveFont(scale(font.getSize2D()));
    }

    public BasicStroke createStroke(float width, int[] dash, int join) {
        float[] scaledDash = null;
        if (dash != null && dash.length > 0) {
            scaledDash = new float[dash.length];
            for (int i = 0; i < dash.length; i++)
                scaledDash[i] = scale((float) dash[i]);
        }
        return new BasicStroke(width, BasicStroke.CAP_BUTT, join, 1f, scaledDash, 0f);
    }
}
