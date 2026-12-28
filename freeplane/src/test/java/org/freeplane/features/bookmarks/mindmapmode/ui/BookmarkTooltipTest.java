package org.freeplane.features.bookmarks.mindmapmode.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.*;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.Point;
import java.util.Comparator;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.freeplane.api.TextWritingDirection;
import org.freeplane.features.bookmarks.mindmapmode.NodeBookmark;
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
            JFrame frame = new JFrame();
            NodeTooltipManager manager = NodeTooltipManager.getSharedInstance();
            try {
                BookmarkButton button = new BookmarkButton(new NodeBookmark(node, null), mode);
                button.putClientProperty(NodeTooltipManager.TOOLTIP_LOCATION_PROPERTY, NodeTooltipManager.TOOLTIP_LOCATION_ABOVE);
                manager.registerComponent(button);
                frame.setUndecorated(true);
                frame.setContentPane(button);
                frame.setBounds(100, 380, 100, 32);
                show(frame, button);
                TooltipTestSupport tip = hover(button, new Point(20, 10));
                assertThat(tip.tooltip.getLocationOnScreen().y + tip.tooltip.getHeight()).isEqualTo(button.getLocationOnScreen().y);
                assertThat(tip.editor.getComponentOrientation()).isEqualTo(ComponentOrientation.RIGHT_TO_LEFT);
                assertThat(button.getToolTipText()).doesNotContain("data-wrap-width");
                assertThat(tip.lineStarts("Title " + TEXT).size()).isGreaterThan(1);
                String note = "Note " + TEXT;
                TooltipTestSupport reference = render("<html><p style='font-family:SansSerif;font-size:14pt;'>"
                        + note + "</p></html>");
                assertThat(tip.lineStarts(note))
                        .usingElementComparator(Comparator.comparingInt(start -> start.x))
                        .containsExactlyElementsOf(reference.lineStarts(note));
                tip.scrollRight();
                tip.scrollDown();
                assertThat(bounds(paint(tip.scroll.getViewport()), Color.MAGENTA).width).isEqualTo(1);
            }
            finally {
                manager.hideTipWindow();
                frame.dispose();
            }
        });
    }
}
