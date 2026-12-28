package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.*;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.net.URI;
import java.util.Collections;

import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.components.html.ScaledHTML;
import org.freeplane.core.ui.components.html.SynchronousScaledEditorKit;
import org.freeplane.view.swing.features.filepreview.IViewerFactory;
import org.freeplane.view.swing.features.filepreview.ViewerController;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FreeplaneTooltipTest extends MapViewTitleTestSupport {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void keepsTextAlignedWhenAnImageOrTableNeedsMoreWidth() throws Exception {
        String image = image(folder, 670, 40);
        SwingUtilities.invokeAndWait(() -> {
            for (String alignment : new String[] {"left", "center", "right"}) {
                String paragraphs = "<div style='text-align:" + alignment
                        + "'><p style='margin-left:8pt'>" + TEXT + "<br>break</p></div>"
                        + "<div>second " + TEXT + "</div><p>third " + TEXT + "</p>";
                limits(360, 500);
                TooltipTestSupport reference = render("<html>" + paragraphs + "</html>");
                String markedParagraphs = paragraphs.replace("<div>", "<div data-wrap-width='40'>");
                TooltipTestSupport withAttribute = render("<html>" + markedParagraphs + "</html>");
                assertThat(withAttribute.lineStarts("second " + TEXT)).isEqualTo(reference.lineStarts("second " + TEXT));
                assertThat(reference.position(reference.text().indexOf("break")).y)
                        .isGreaterThan(reference.position(reference.text().indexOf(TEXT) + TEXT.length() - 1).y);
                for (String wide : new String[] {image, TABLE}) {
                    limits(360, 500);
                    TooltipTestSupport actual = render("<html>" + paragraphs + wide + "</html>");
                    limits(140, 500);
                    TooltipTestSupport narrow = render("<html>" + paragraphs + "</html>");
                    assertThat(narrow.lineStarts("third " + TEXT).size()).isGreaterThan(actual.lineStarts("third " + TEXT).size());
                    for (String words : new String[] {TEXT, "second " + TEXT, "third " + TEXT})
                        assertThat(actual.lineStarts(words)).as(alignment).isEqualTo(reference.lineStarts(words));
                }
            }

            String marked = "<html><div data-wrap-width='40'>" + TEXT + "</div></html>";
            JEditorPane preview = new JEditorPane();
            preview.setEditorKit(SynchronousScaledEditorKit.create());
            preview.setText(marked);
            assertThat(preview.getPreferredSize().width).isGreaterThan(300);
            JLabel node = new JLabel();
            node.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            node.setForeground(Color.BLACK);
            ScaledHTML.updateRenderer(node, marked);
            renderer(node).setWrappingWidth(220);
            assertThat(renderer(node).getPreferredWidth()).isEqualTo(220);
        });
    }

    @Test
    public void wrapsLongWordsWithoutHorizontalScrolling() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            limits(200, 180);
            for (String words : new String[] {TEXT, TEXT.replace(" ", "")}) {
                TooltipTestSupport tip = render("<html>" + words + "</html>");
                assertThat(tip.lineStarts(words).size()).isGreaterThan(1);
                assertThat(tip.scroll.getHorizontalScrollBar().isVisible()).isFalse();
                assertThat(tip.editor.getWidth()).isEqualTo(tip.scroll.getViewport().getWidth());
            }
            assertThat(render("<html>short</html>").tooltip.getWidth()).isLessThan(200);
        });
    }

    @Test
    public void scrollsToTheLastColumnAndTheLastLine() throws Exception {
        String table = "<table><tr><td>" + image(folder, 540, 30)
                + "</td><td bgcolor='#00ff00'>End</td></tr></table>";
        SwingUtilities.invokeAndWait(() -> {
            limits(240, 100);
            TooltipTestSupport tip = render("<html>" + table + "<p>" + TEXT
                    + "</p><p style='color:#ff0000'>last line</p></html>");
            processEvents(20);
            JViewport viewport = tip.scroll.getViewport();
            assertThat(bounds(paint(viewport), Color.GREEN).isEmpty()).isTrue();
            tip.scrollRight();
            assertThat(bounds(paint(viewport), Color.GREEN).width).isPositive();
            tip.scroll.getHorizontalScrollBar().setValue(0);
            tip.scrollDown();
            assertThat(bounds(paint(viewport), Color.RED).width).isPositive();
            assertThat(viewport.getViewRect().getMaxY()).isEqualTo(tip.editor.getHeight());

            limits(1000, 500);
            int exactWidth = render("<html>" + table + "</html>").tooltip.getWidth();
            limits(exactWidth, 500);
            TooltipTestSupport exact = render("<html>" + table + "</html>");
            assertThat(exact.scroll.getHorizontalScrollBar().isVisible()).isFalse();
            limits(exactWidth - 1, 500);
            TooltipTestSupport overflow = render("<html>" + table + "</html>");
            assertThat(overflow.scroll.getHorizontalScrollBar().isVisible()).isTrue();
            assertThat(overflow.scroll.getViewport().getHeight()).isEqualTo(exact.scroll.getViewport().getHeight());
        });
    }

    @Test
    public void usesTheSmallerOfConfiguredAndUsableScreenWidth() throws Exception {
        GraphicsConfiguration config = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        int width = UITools.getScreenBounds(config).width;
        int height = config.getBounds().height - 80;
        String html = "<html>" + image(folder, width + 50, 20)
                + String.join("", Collections.nCopies(100, "<p>" + TEXT + "</p>")) + "</html>";
        String words = String.join(" ", Collections.nCopies(10, TEXT));
        String textOnly = "<html><p>" + words + "</p></html>";
        SwingUtilities.invokeAndWait(() -> {
            limits(width, height);
            TooltipTestSupport screenWide = render(textOnly);
            for (int limit : new int[] {300, width + height}) {
                limits(limit, limit);
                TooltipTestSupport tip = render(html);
                assertThat(tip.tooltip.getSize()).isEqualTo(new Dimension(Math.min(limit, width), Math.min(limit, height)));
                assertThat(tip.scroll.getViewport().getViewPosition().y).isZero();
                assertThat(tip.scroll.getHorizontalScrollBar().isVisible()).isTrue();
                assertThat(tip.scroll.getVerticalScrollBar().isVisible()).isTrue();

                TooltipTestSupport text = render(textOnly);
                assertThat(text.tooltip.getWidth()).isEqualTo(Math.min(limit, width));
                assertThat(text.scroll.getHorizontalScrollBar().isVisible()).isFalse();
                if (limit < width)
                    assertThat(text.lineStarts(words).size()).isGreaterThan(screenWide.lineStarts(words).size());
                else
                    assertThat(text.lineStarts(words)).isEqualTo(screenWide.lineStarts(words));
            }
        });
    }

    @Test
    public void keepsImageUrisInTheImageViewer() throws Exception {
        URI uri = folder.newFile("example.png").toURI();
        ViewerController controller = mock(ViewerController.class);
        IViewerFactory factory = mock(IViewerFactory.class);
        when(mode.getExtension(ViewerController.class)).thenReturn(controller);
        when(controller.getViewerFactory()).thenReturn(factory);
        when(factory.accept(uri)).thenReturn(true);
        SwingUtilities.invokeAndWait(() -> {
            limits(Integer.MAX_VALUE, 160);
            GraphicsConfiguration config = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();
            FreeplaneTooltip tip = new FreeplaneTooltip(config, FreeplaneTooltip.TEXT_HTML, true);
            tip.setTipText(uri.toString());
            assertThat(tip.getPreferredSize()).isEqualTo(new Dimension(config.getBounds().width - 80, 160));
        });
        verify(factory).createViewer(eq(uri), any(Dimension.class));
    }
}
