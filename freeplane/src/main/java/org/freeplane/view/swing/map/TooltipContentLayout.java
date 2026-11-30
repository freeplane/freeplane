package org.freeplane.view.swing.map;

import java.awt.Dimension;

import javax.swing.JEditorPane;
import javax.swing.text.html.HTMLDocument;

class TooltipContentLayout {
	static class Result {
		final int textWidth;
		final Dimension size;

		Result(int textWidth, Dimension size) {
			this.textWidth = textWidth;
			this.size = size;
		}
	}

	static Result fit(JEditorPane tip, int maximumWidth, boolean html) {
		Dimension preferredSize = tip.getPreferredSize();
		if (preferredSize.width > maximumWidth && html) {
			restrictBodyWidth(tip, maximumWidth);
			preferredSize = tip.getPreferredSize();
		}
		tip.setSize(preferredSize);
		preferredSize = tip.getPreferredSize();
		final int textWidth = preferredSize.width;
		int contentRight = ViewExtent.rightEdge(tip, preferredSize);
		if (contentRight > maximumWidth && html) {
			restrictBodyWidth(tip, contentRight);
			tip.setSize(0, 0);
			preferredSize = tip.getPreferredSize();
			tip.setSize(preferredSize);
			preferredSize = tip.getPreferredSize();
			contentRight = ViewExtent.rightEdge(tip, preferredSize);
		}
		if (contentRight > preferredSize.width)
			preferredSize = new Dimension(contentRight, preferredSize.height);
		return new Result(textWidth, preferredSize);
	}

	private static void restrictBodyWidth(JEditorPane tip, int width) {
		final HTMLDocument document = (HTMLDocument) tip.getDocument();
		document.getStyleSheet().addRule("body { width: " + width + "}");
		tip.setEditable(true);
		tip.setEditable(false);
	}
}
