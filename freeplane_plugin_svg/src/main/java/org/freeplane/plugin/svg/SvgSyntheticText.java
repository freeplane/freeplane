package org.freeplane.plugin.svg;

import java.awt.Color;
import java.awt.Font;
import java.awt.Paint;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.util.StringJoiner;

import org.w3c.dom.Element;

class SvgSyntheticText {
    private static final double SLANT = 0.2125;
    private final Font font;
    private final int style;
    private final Paint foreground;

    SvgSyntheticText(Font font, int style, Paint foreground) {
        this.font = font;
        this.style = style;
        this.foreground = foreground;
    }

    boolean canPosition(String text, FontRenderContext context) {
        if ((style & Font.BOLD) != 0 && !(foreground instanceof Color))
            return false;
        if (TextAttribute.LIGATURES_ON.equals(font.getAttributes().get(TextAttribute.LIGATURES))
                || font.canDisplayUpTo(text) != -1)
            return false;
        char[] chars = text.toCharArray();
        for (char c : chars) {
            int type = Character.getType(c);
            if (Character.isSurrogate(c) || type == Character.FORMAT || type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK || type == Character.ENCLOSING_MARK)
                return false;
        }
        GlyphVector shaped = font.layoutGlyphVector(context, chars, 0, chars.length, Font.LAYOUT_LEFT_TO_RIGHT);
        if (shaped.getNumGlyphs() != chars.length)
            return false;
        GlyphVector simple = font.createGlyphVector(context, chars);
        for (int i = 0; i < chars.length; i++) {
            if (shaped.getGlyphCharIndex(i) != i || shaped.getGlyphCode(i) != simple.getGlyphCode(i)
                    || shaped.getGlyphPosition(i).getY() != 0 || shaped.getGlyphTransform(i) != null)
                return false;
        }
        return true;
    }

    void apply(Element text, float[] positions, float baseline) {
        StringJoiner coordinates = new StringJoiner(" ");
        for (float position : positions)
            coordinates.add(Float.toString(position));
        text.setAttribute("x", coordinates.toString());
        if ((style & Font.BOLD) != 0) {
            Color color = (Color) foreground;
            text.setAttribute("stroke", "rgb(" + color.getRed() + "," + color.getGreen() + "," + color.getBlue() + ")");
            text.setAttribute("stroke-opacity", Float.toString(color.getAlpha() / 255f));
            text.setAttribute("stroke-linejoin", "round");
            text.setAttribute("stroke-width", Double.toString(font.getSize2D() / 35.0));
        }
        if ((style & Font.ITALIC) != 0) {
            String shear = "matrix(1 0 " + -SLANT + " 1 " + (baseline * SLANT) + " 0)";
            String transform = text.getAttribute("transform");
            text.setAttribute("transform", transform.isEmpty() ? shear : transform + " " + shear);
        }
    }
}
