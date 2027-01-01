package org.freeplane.features.bookmarks.mindmapmode.ui;

import java.net.MalformedURLException;
import java.net.URL;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JToolTip;

import org.freeplane.api.TextWritingDirection;
import org.freeplane.features.bookmarks.mindmapmode.NodeBookmark;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.ITooltipProvider.TooltipTrigger;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.view.swing.map.FreeplaneTooltip;
import org.freeplane.view.swing.ui.ChildInsertion;
import org.freeplane.view.swing.ui.InsertionMark;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

@SuppressWarnings("serial")
class BookmarkButton extends JButton {
	private final NodeBookmark bookmark;
	private int bookmarkListIndex = -1;
	private ChildInsertion childInsertion = ChildInsertion.NONE;
	public NodeBookmark getBookmark() {
		return bookmark;
	}

	public int getBookmarkListIndex() {
		return bookmarkListIndex;
	}

	public void setBookmarkListIndex(int bookmarkListIndex) {
		this.bookmarkListIndex = bookmarkListIndex;
	}

	private final ModeController modeController;

	BookmarkButton(NodeBookmark bookmark, ModeController modeController) {
		this.bookmark = bookmark;
		this.modeController = modeController;
		setOpaque(false);
	}

	@Override
	public JToolTip createToolTip() {
		return createBookmarkTooltip();
	}

	@Override
	public String getToolTipText() {
		return modeController.createToolTip(bookmark.getNode(), this, TooltipTrigger.LINK);
	}

	private FreeplaneTooltip createBookmarkTooltip() {
		FreeplaneTooltip tip = new FreeplaneTooltip(getGraphicsConfiguration(), FreeplaneTooltip.TEXT_HTML, false);
		tip.setBorder(BorderFactory.createEmptyBorder());
		final NodeModel node = bookmark.getNode();
		final TextWritingDirection textDirection = NodeStyleController
		        .getController(modeController)
		        .getTextWritingDirection(node);
		tip.setComponentOrientation(textDirection.componentOrientation);

		final URL url = node.getMap().getURL();
		if (url != null) {
			tip.setBase(url);
		} else {
			try {
				tip.setBase(new URL("file: "));
			} catch (MalformedURLException e) {
			}
		}
		return tip;
	}

	NodeModel getNode() {
		return bookmark.getNode();
	}

	void showChildInsertion(ChildInsertion childInsertion) {
		if (this.childInsertion != childInsertion) {
			this.childInsertion = childInsertion;
			repaint();
		}
	}

	@Override
	protected void paintComponent(Graphics g) {
		super.paintComponent(g);
		if (childInsertion != ChildInsertion.NONE) {
			int edgeWidth = Math.min(getWidth(), getHeight());
			Rectangle area = new Rectangle(getWidth() - edgeWidth, 0, edgeWidth, getHeight());
			InsertionMark.paint((Graphics2D) g, area, childInsertion,
				LayoutController.getController(modeController).getEffectiveLayoutOrientation(getNode()),
				getForeground(), getBackground());
		}
	}

	public void clearVisualFeedback() {
		showChildInsertion(ChildInsertion.NONE);
		BookmarkToolbar toolbar = getBookmarkToolbar();
		if (toolbar != null) {
			toolbar.clearVisualFeedback();
		}
	}

	public void showFeedback(BookmarkToolbar.DropIndicatorType type) {
		BookmarkToolbar toolbar = getBookmarkToolbar();
		if (toolbar != null) {
			toolbar.showVisualFeedback(this, type);
		}
	}

	public void showDropZoneIndicator(boolean dropsAfter) {
		BookmarkToolbar.DropIndicatorType type = dropsAfter ?
			BookmarkToolbar.DropIndicatorType.DROP_AFTER :
			BookmarkToolbar.DropIndicatorType.DROP_BEFORE;
		showFeedback(type);
	}

	private BookmarkToolbar getBookmarkToolbar() {
		Component parent = getParent();
		return (parent instanceof BookmarkToolbar) ? (BookmarkToolbar) parent : null;
	}
}