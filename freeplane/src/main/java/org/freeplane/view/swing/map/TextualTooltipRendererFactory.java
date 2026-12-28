package org.freeplane.view.swing.map;

import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.Insets;
import java.net.URL;
import java.security.AccessControlException;

import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.text.View;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.StyleSheet;

import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.components.html.SynchronousScaledEditorKit;
import org.freeplane.core.util.HtmlUtils;
import org.freeplane.core.util.LogUtils;
import org.freeplane.features.map.NodeModel;

class TextualTooltipRendererFactory {
    private final JEditorPane tip = new JEditorPane();
    private final JScrollPane scrollPane = new JScrollPane(tip, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
            JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);

    TextualTooltipRendererFactory(String contentType, URL baseUrl, String tipText, JComponent component,
            ComponentOrientation orientation, Dimension limit, boolean honorDisplayProperties, float fontScale) {
        tip.setContentType(contentType);
        tip.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, honorDisplayProperties);
        tip.setComponentOrientation(orientation);
        tip.setEditable(false);
        tip.setMargin(new Insets(0, 0, 0, 0));
        tip.setOpaque(true);
        LinkOpener linkOpener = new LinkOpener(() -> getNode(component));
        tip.addMouseListener(linkOpener);
        tip.addMouseMotionListener(linkOpener);
        UITools.setScrollbarIncrement(scrollPane);

        int emptyEditorWidth = tip.getPreferredSize().width;
        int bordersAndScrollbar = scrollPane.getPreferredSize().width - emptyEditorWidth;
        int viewportWidth = Math.max(1, limit.width - bordersAndScrollbar);
        if (FreeplaneTooltip.TEXT_HTML.equals(contentType)) {
            View root = tip.getUI().getRootView(tip);
            int editorInsetsAndCaret = emptyEditorWidth - (int) root.getPreferredSpan(View.X_AXIS);
            configureHtml(baseUrl, Math.max(1, viewportWidth - editorInsetsAndCaret), fontScale);
        }
        try {
            layoutText(tipText, limit, viewportWidth);
        }
        catch (RuntimeException e) {
            if (e instanceof AccessControlException)
                LogUtils.warn(e.getMessage());
            else
                LogUtils.severe(e);
            layoutText(HtmlUtils.plainToHTML(e.getLocalizedMessage() + '\n' + tipText), limit, viewportWidth);
        }
    }

    private void configureHtml(URL baseUrl, int availableWidth, float fontScale) {
        tip.setEditorKit(SynchronousScaledEditorKit.createForTooltip(availableWidth, fontScale));
        HTMLDocument document = (HTMLDocument) tip.getDocument();
        document.setBase(baseUrl);
        document.setPreservesUnknownTags(false);
        StyleSheet styleSheet = document.getStyleSheet();
        styleSheet.addRule("p {margin-top:0;}");
        styleSheet.addRule("table {border: 0; border-spacing: 0;}");
        styleSheet.addRule("th, td {border: 1px solid;}");
    }

    private void layoutText(String text, Dimension limit, int viewportWidth) {
        tip.setText(text);
        tip.setCaretPosition(0);
        int width = Math.max(tip.getMinimumSize().width, Math.min(tip.getPreferredSize().width, viewportWidth));
        tip.setSize(width, Integer.MAX_VALUE);
        int height = tip.getPreferredSize().height;
        scrollPane.getViewport().setPreferredSize(new Dimension(Math.min(width, viewportWidth), height));
        Dimension size = scrollPane.getPreferredSize();
        scrollPane.setPreferredSize(new Dimension(Math.min(limit.width, size.width), Math.min(limit.height, size.height)));
    }

    private static NodeModel getNode(JComponent component) {
        NodeView nodeView = (NodeView) SwingUtilities.getAncestorOfClass(NodeView.class, component);
        return nodeView != null ? nodeView.getNode() : null;
    }

    JComponent getTooltipRenderer() {
        return scrollPane;
    }
}
