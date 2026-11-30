package org.freeplane.view.swing.map;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

class TooltipTextWidth {
	private static final Pattern WIDTH = Pattern.compile("(?<![\\w-])width\\s*:\\s*([0-9.]+)\\s*(pt|px)\\s*;");
	private static final double PIXELS_PER_POINT = 96.0 / 72.0;
	static final int NO_WIDTH = -1;
	private static final int CONTENT_MARGIN = 8;

	static int pixelWidth(String html) {
		final Matcher matcher = WIDTH.matcher(html);
		if (!matcher.find())
			return NO_WIDTH;
		final double value = Double.parseDouble(matcher.group(1));
		return (int) Math.round("pt".equals(matcher.group(2)) ? value * PIXELS_PER_POINT : value);
	}

	static String withWidth(String html, int widthInPixels) {
		final Matcher matcher = WIDTH.matcher(html);
		return matcher.find() ? matcher.replaceFirst("width: " + widthInPixels + "px;") : html;
	}

	static int wrapperWidth(int currentWidth, int contentWidth, int availableWidth) {
		if (currentWidth > availableWidth)
			return availableWidth;
		if (contentWidth <= currentWidth + CONTENT_MARGIN)
			return currentWidth;
		return Math.min(contentWidth, availableWidth);
	}
}
