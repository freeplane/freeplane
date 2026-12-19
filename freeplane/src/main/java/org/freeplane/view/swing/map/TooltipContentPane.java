package org.freeplane.view.swing.map;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;

import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.Scrollable;

class TooltipContentPane extends JPanel implements Scrollable {
	private static final long serialVersionUID = 1L;
	private final JEditorPane tip;
	private Dimension contentSize;

	TooltipContentPane(JEditorPane tip) {
		super(new BorderLayout());
		this.tip = tip;
		add(tip, BorderLayout.CENTER);
	}

	void setContentSize(Dimension contentSize) {
		this.contentSize = contentSize;
		revalidate();
	}

	@Override
	public Dimension getPreferredSize() {
		return contentSize != null ? new Dimension(contentSize) : super.getPreferredSize();
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
		return tip.getScrollableUnitIncrement(visibleRect, orientation, direction);
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
		return tip.getScrollableBlockIncrement(visibleRect, orientation, direction);
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return getParent() instanceof JViewport && ((JViewport) getParent()).getWidth() >= getPreferredSize().width;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		return getParent() instanceof JViewport && ((JViewport) getParent()).getHeight() > getPreferredSize().height;
	}
}
