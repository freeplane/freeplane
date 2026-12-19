package org.freeplane.view.swing.map;

import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.net.URL;
import java.security.AccessControlException;

import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

import org.freeplane.core.ui.components.JRestrictedSizeScrollPane;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.components.html.SynchronousScaledEditorKit;
import org.freeplane.core.util.HtmlUtils;
import org.freeplane.core.util.LogUtils;
import org.freeplane.features.map.NodeModel;

class TextualTooltipRendererFactory {
	final private JEditorPane tip;
	final private TooltipContentPane content;
	private int maximumWidth;
	private final String contentType;
	private final JRestrictedSizeScrollPane scrollPane;
	private final JComponent component;
	private final URL baseUrl;
	private static final int TEXT_MARGIN = 4;
	private static final int TOOLTIP_FRAME_WIDTH = 8;
	private final String originalTipText;
	private Dimension contentSize;
	TextualTooltipRendererFactory(
	        String contentType, URL baseUrl, String tipText, JComponent component,
	        ComponentOrientation componentOrientation, Dimension tooltipSize, boolean honorDisplayProperties){
		this.contentType = contentType;
		this.baseUrl = baseUrl;
		this.component = component;
		this.originalTipText = tipText;
		tip  = new TooltipEditorPane();
		content = new TooltipContentPane(tip);
		tip.setContentType(contentType);
		tip.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, honorDisplayProperties);
		if(contentType.equals(FreeplaneTooltip.TEXT_HTML)) {
			final HTMLEditorKit kit = SynchronousScaledEditorKit.create();
			tip.setEditorKit(kit);
			final HTMLDocument document = (HTMLDocument) tip.getDocument();
			document.setPreservesUnknownTags(false);
			final StyleSheet styleSheet = document.getStyleSheet();
			styleSheet.addRule("p {margin-top:0;}");
			styleSheet.addRule("table {border: 0; border-spacing: 0;}");
			styleSheet.addRule("th, td {border: 1px solid;}");
		}
		tip.setComponentOrientation(componentOrientation);
		tip.setEditable(false);
		tip.setMargin(new Insets(0, 0, 0, 0));
		final LinkOpener linkOpener = new LinkOpener(this::getNode);
		tip.addMouseListener(linkOpener);
		tip.addMouseMotionListener(linkOpener);

		scrollPane = new JRestrictedSizeScrollPane(content, false);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
		final int scrollBarWidth = scrollPane.getVerticalScrollBar().getPreferredSize().width;
		tooltipSize.width -= scrollBarWidth;
		scrollPane.setMaximumSize(tooltipSize);
		maximumWidth = tooltipSize.width;
		UITools.setScrollbarIncrement(scrollPane);
		scrollPane.addMouseWheelListener(new TooltipAltWheelScroll(scrollPane));
		tip.setOpaque(true);
		scrollPane.addComponentListener(new ComponentAdapter() {

			@Override
            public void componentResized(ComponentEvent e) {
				scrollUp();
				scrollPane.removeComponentListener(this);
            }

		});
		layoutText();

	}

	private NodeModel getNode() {
		NodeView nodeView = (NodeView) SwingUtilities.getAncestorOfClass(NodeView.class, component);
		return nodeView != null ? nodeView.getNode() : null;
	}

	void restrictWidth(int width) {
		final int scrollBarWidth = scrollPane.getVerticalScrollBar().getPreferredSize().width;
		maximumWidth = Math.max(1, width - scrollBarWidth - TOOLTIP_FRAME_WIDTH);
		scrollPane.setMaximumSize(new Dimension(width, scrollPane.getMaximumSize().height));
		layoutText();
	}

	private void layoutText() {
		final int targetWidth = maximumWidth - TEXT_MARGIN;
		setTipText(originalTipText);
		final int currentWidth = TooltipTextWidth.pixelWidth(originalTipText);
		if (currentWidth == TooltipTextWidth.NO_WIDTH)
			return;
		final int wrapperWidth = TooltipTextWidth.wrapperWidth(currentWidth, contentSize.width, targetWidth);
		if (wrapperWidth != currentWidth)
			setTipText(TooltipTextWidth.withWidth(originalTipText, wrapperWidth));
	}

    private void setTipText(String tipText) {
		try{
        	setTipTextUnsafe(tipText);
        }
        catch (Exception e1) {
        	if(e1 instanceof AccessControlException)
        		LogUtils.warn(e1.getMessage());
        	else
        		LogUtils.severe(e1);
            final String localizedMessage = e1.getLocalizedMessage();
        	final String htmlEscapedText = HtmlUtils.plainToHTML(localizedMessage + '\n' + tipText);
        	try{
        		setTipTextUnsafe(htmlEscapedText);
        	}
        	catch (Exception e2){
        	}
        }
    }

	private void setTipTextUnsafe(String tipText) throws Exception{
		tip.setSize(0, 0);
		tip.setPreferredSize(null);
		tip.setText(tipText);
		((HTMLDocument)tip.getDocument()).setBase(baseUrl);
		contentSize = TooltipContentLayout.fit(tip, maximumWidth, contentType.equals(FreeplaneTooltip.TEXT_HTML));
		tip.setPreferredSize(contentSize);
		content.setContentSize(contentSize);
	}

	JComponent getTooltipRenderer() {
		return scrollPane;
	}
	private void scrollUp() {
		tip.scrollRectToVisible(new Rectangle(1, 1));
    }

}
