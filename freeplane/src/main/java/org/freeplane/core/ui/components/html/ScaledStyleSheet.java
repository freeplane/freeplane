/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2012 Freeplane team and others
 *
 *  this file is created by Dimitry Polivaev in 2012.
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.freeplane.core.ui.components.html;

import java.awt.Font;
import java.util.function.UnaryOperator;

import javax.swing.text.AttributeSet;
import javax.swing.text.html.CSS;
import javax.swing.text.html.StyleSheet;

import org.freeplane.core.ui.components.UITools;


public class ScaledStyleSheet extends StyleSheet{
	
    /**
     * 
     */
    private static final long serialVersionUID = 1L;
    private final float fontScaleFactor;
    private final UnaryOperator<Font> fontResolver;
    private final boolean scaleFonts;

    public ScaledStyleSheet() {
        this(UITools.FONT_SCALE_FACTOR);
    }

    public ScaledStyleSheet(float fontScaleFactor) {
        this(fontScaleFactor, null, true);
    }

    ScaledStyleSheet(UnaryOperator<Font> fontResolver, boolean scaleFonts) {
        this(UITools.FONT_SCALE_FACTOR, fontResolver, scaleFonts);
    }

    private ScaledStyleSheet(float fontScaleFactor, UnaryOperator<Font> fontResolver, boolean scaleFonts) {
        this.fontScaleFactor = fontScaleFactor;
        this.fontResolver = fontResolver;
        this.scaleFonts = scaleFonts;
    }

    @Override
    public Font getFont(AttributeSet attributes) {
        Font font = super.getFont(attributes);
        if (scaleFonts) {
            int size = Math.round(font.getSize2D() * getFontScaleFactor(attributes));
            font = fontResolver == null ? super.getFont(font.getFamily(), font.getStyle(), size) : font.deriveFont((float) size);
        }
        return fontResolver == null ? font : fontResolver.apply(font);
    }

	private float getFontScaleFactor(AttributeSet a) {
		if(a == null)
			return fontScaleFactor;
		final Object attribute = a.getAttribute(CSS.Attribute.FONT_SIZE);
		if(attribute == null)
			return fontScaleFactor;
		final String fontSize = attribute.toString();
		final int fsLength = fontSize.length();
		if(fsLength <= 1 
				|| Character.isDigit(fontSize.charAt(fsLength-1))
				|| fontSize.endsWith("pt"))
			return fontScaleFactor;
		if(fontSize.endsWith("px"))
			return 1/1.3f;
		if(fontSize.endsWith("%") || fontSize.endsWith("em") || fontSize.endsWith("ex")
				|| fontSize.endsWith("er"))
			return getFontScaleFactor(a.getResolveParent());
		return fontScaleFactor;
    }


}
