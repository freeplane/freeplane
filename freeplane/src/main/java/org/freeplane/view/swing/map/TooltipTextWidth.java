package org.freeplane.view.swing.map;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

class TooltipTextWidth {
	private static final Pattern WIDTH = Pattern.compile("(?<![\\w-])width\\s*:\\s*([0-9.]+)\\s*(pt|px)\\s*;");
	private static final double SWING_UNITS_PER_CSS_PIXEL = 1.3;
	static final int NO_WIDTH = -1;
	private static final int CONTENT_MARGIN = 8;

	static int pixelWidth(String html) {
		final Matcher matcher = WIDTH.matcher(html);
		if (!matcher.find())
			return NO_WIDTH;
		final double value = Double.parseDouble(matcher.group(1));
		return (int) Math.round("px".equals(matcher.group(2)) ? value * SWING_UNITS_PER_CSS_PIXEL : value);
	}

	static String withWidth(String html, int widthInPixels) {
		final Matcher matcher = WIDTH.matcher(html);
		return matcher.find() ? matcher.replaceFirst("width: " + widthInPixels + "pt;") : html;
	}

	static int wrapperWidth(int currentWidth, int contentWidth, int availableWidth) {
		if (currentWidth > availableWidth)
			return availableWidth;
		if (contentWidth <= currentWidth + CONTENT_MARGIN)
			return currentWidth;
		return Math.min(contentWidth, availableWidth);
	}
}
