package org.freeplane.view.swing.map;

import java.awt.Dimension;

import javax.swing.JEditorPane;
import javax.swing.text.html.HTMLDocument;

class TooltipContentLayout {
	static Dimension fit(JEditorPane tip, int maximumWidth, boolean html) {
		Dimension preferredSize = tip.getPreferredSize();
		if (preferredSize.width > maximumWidth && html) {
			restrictBodyWidth(tip, maximumWidth);
			preferredSize = tip.getPreferredSize();
		}
		tip.setSize(preferredSize);
		preferredSize = tip.getPreferredSize();
		final int contentRight = ViewExtent.rightEdge(tip, preferredSize);
		if (contentRight > preferredSize.width)
			preferredSize = new Dimension(contentRight, preferredSize.height);
		return preferredSize;
	}

	private static void restrictBodyWidth(JEditorPane tip, int width) {
		final HTMLDocument document = (HTMLDocument) tip.getDocument();
		document.getStyleSheet().addRule("body { width: " + width + "}");
		tip.setEditable(true);
		tip.setEditable(false);
	}
}
