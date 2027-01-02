package org.freeplane.features.bookmarks.mindmapmode.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.*;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.Rectangle;
import java.util.Comparator;

import javax.swing.SwingUtilities;

import org.freeplane.api.TextWritingDirection;
import org.freeplane.features.bookmarks.mindmapmode.NodeBookmark;
import org.freeplane.features.bookmarks.mindmapmode.NodeBookmarkDescriptor;
import org.freeplane.features.note.NoteModel;
import org.freeplane.view.swing.map.NodeTooltipManager;
import org.freeplane.view.swing.map.NodeTooltipTestSupport;
import org.freeplane.view.swing.map.TooltipTestSupport;
import org.junit.Test;

public class BookmarkTooltipTest extends NodeTooltipTestSupport {
    @Test
    public void scrollsAWideNoteAboveTheBookmark() throws Exception {
        installProviders();
        limits(340, 150);
        String image = relativeImage(650, 32);
        node.setText("Title " + TEXT);
        NoteModel.createNote(node).setText("<html><body><p>Note " + TEXT + "</p>" + image + "</body></html>");
        when(styles.getTextWritingDirection(node)).thenReturn(TextWritingDirection.RIGHT_TO_LEFT);
        SwingUtilities.invokeAndWait(() -> {
            NodeBookmark bookmark = new NodeBookmark(node, new NodeBookmarkDescriptor("Bookmark", false));
            BookmarkButton button = new BookmarkButton(bookmark, mode);
            new BookmarkButtonConfigurator(null, mode).configureButton(button, bookmark, mock(BookmarkToolbar.class), null);
            assertThat(button.getClientProperty(NodeTooltipManager.TOOLTIP_LOCATION_PROPERTY))
                    .isEqualTo(NodeTooltipManager.TOOLTIP_LOCATION_ABOVE);

            String html = button.getToolTipText();
            assertThat(html).doesNotContain("data-wrap-width");
            TooltipTestSupport tip = render(button, html, false, map.getURL(), button.createToolTip().getComponentOrientation());
            assertThat(tip.editor.getComponentOrientation()).isEqualTo(ComponentOrientation.RIGHT_TO_LEFT);
            assertThat(tip.lineStarts("Title " + TEXT).size()).isGreaterThan(1);
            String note = "Note " + TEXT;
            TooltipTestSupport reference = render("<html><p style='font-family:SansSerif;font-size:14pt;'>"
                    + note + "</p></html>", new Rectangle(1200, 900), 1100, 1f);
            assertThat(tip.lineStarts(note))
                    .usingElementComparator(Comparator.comparingInt(start -> start.x))
                    .containsExactlyElementsOf(reference.lineStarts(note));
            tip.scrollRight();
            tip.scrollDown();
            assertThat(bounds(paint(tip.scroll.getViewport()), Color.MAGENTA).width).isEqualTo(1);
        });
    }
}
