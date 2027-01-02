package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.*;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.util.List;

import javax.swing.JEditorPane;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import org.freeplane.api.HorizontalTextAlignment;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.util.Hyperlink;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.map.ITooltipProvider.TooltipTrigger;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeSizeModel;
import org.freeplane.features.note.NoteController;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.note.NoteStyleAccessor;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.RichTextModel;
import org.freeplane.features.text.ShortenedTextModel;
import org.junit.Test;

public class NodeTooltipTest extends NodeTooltipTestSupport {
    private static final String TITLE = "Title " + TEXT;
    private static final String DETAILS = "Details " + TEXT;
    private static final String NOTE = "Note " + TEXT;

    @Test
    public void wrapsAllSectionsAtTheAvailableTooltipWidth() throws Exception {
        installProviders();
        SwingUtilities.invokeAndWait(this::checkSections);
    }

    private void checkSections() {
        limits(700, 500);
        createView();
        NodeModel linked = new NodeModel("linked", map);
        when(styles.getMaxWidth(eq(linked), any())).thenReturn(new Quantity<>(900, LengthUnit.px));
        when(styles.getHorizontalTextAlignment(eq(noteStyle), any())).thenReturn(HorizontalTextAlignment.RIGHT);
        ShortenedTextModel.createShortenedTextModel(node);
        for (NodeModel target : new NodeModel[] {node, linked}) {
            target.setText(TITLE);
            DetailModel detail = DetailModel.createDetailText(target);
            detail.setText(DETAILS);
            detail.setHidden(true);
            NoteModel.createNote(target).setText(NOTE);
        }
        map.setSaved(true);
        for (float fontScale : new float[] {1f, 1.5f})
            checkSectionsAtScale(linked, fontScale);
    }

    private void checkSectionsAtScale(NodeModel linked, float fontScale) {
        when(resources.getBooleanProperty("show_note_icon_in_tooltip")).thenReturn(false);
        NodeSizeModel.setMaxNodeWidth(noteStyle, new Quantity<>(230, LengthUnit.pt));
        NodeSizeModel.setMaxNodeWidth(detailsStyle, new Quantity<>(190, LengthUnit.px));
        for (float zoom : new float[] {0.75f, 1, 1.5f}) {
            when(mapView.getZoom()).thenReturn(zoom);
            checkSectionWrapping(node, TooltipTrigger.NODE, fontScale);
            checkSectionWrapping(linked, TooltipTrigger.LINK, fontScale);
        }
        NodeSizeModel.setMaxNodeWidth(detailsStyle, null);
        NodeSizeModel.setMaxNodeWidth(noteStyle, null);
        checkSectionWrapping(node, TooltipTrigger.NODE, fontScale);
        when(resources.getBooleanProperty("show_note_icon_in_tooltip")).thenReturn(true);
        assertThat(main.getToolTipText()).containsOnlyOnce(NoteController.bwNoteIconUrl);
        String css = new NoteStyleAccessor(mode, false).getNoteCSSStyle();
        assertThat(css).contains("font-family:", "color: #0000ff;", "text-align: right;").doesNotContain("width", "<div");
        assertThat(map.isSaved()).isTrue();
    }

    private void checkSectionWrapping(NodeModel target, TooltipTrigger trigger, float fontScale) {
        String html = mode.createToolTip(target, main, trigger);
        assertThat(html).containsSubsequence(TITLE, "<hr>", DETAILS, "<hr>", NOTE)
                .contains("color: #0000ff;", "text-align: right;")
                .doesNotContain(NoteController.bwNoteIconUrl, "width:", "data-wrap-width");
        TooltipTestSupport uut = renderSectionTooltip(html, fontScale);
        assertThat(uut.scroll.getHorizontalScrollBar().isVisible()).isFalse();
        checkLines(uut, TITLE, "left", fontScale);
        checkLines(uut, DETAILS, "left", fontScale);
        checkLines(uut, NOTE, "right", fontScale);
        assertThat(target.getText()).isEqualTo(TITLE);
        assertThat(DetailModel.getDetail(target).getText()).isEqualTo(DETAILS);
        assertThat(NoteModel.getNoteText(target)).isEqualTo(NOTE);
    }

    private TooltipTestSupport renderSectionTooltip(String html, float fontScale) {
        return render(html, new Rectangle(1200, 900), 1100, fontScale);
    }

    private void checkLines(TooltipTestSupport uut, String words, String alignment, float fontScale) {
        String fragment = "<html><head><style>body {font-family:SansSerif; font-size:14pt;}</style></head>"
                + "<body><div><div style='text-align:" + alignment
                + "'><p>" + words + "</p></div></div></body></html>";
        TooltipTestSupport reference = renderSectionTooltip(fragment, fontScale);
        assertThat(uut.lineStarts(words)).as("%s at scale %s", words, fontScale).isEqualTo(reference.lineStarts(words));
    }

    @Test
    public void showsTheRightEdgeOfAWideNoteOrDetailsImage() throws Exception {
        installProviders();
        limits(320, 420);
        String image = relativeImage(650, 32);
        SwingUtilities.invokeAndWait(() -> {
            createView();
            for (RichTextModel section : hiddenSections()) {
                String start = "<html><body><p>" + TEXT + "</p>";
                section.setText(start + "</body></html>");
                TooltipTestSupport plain = renderNodeTooltip();
                List<Point> lines = plain.lineStarts(TEXT);
                assertThat(plain.scroll.getHorizontalScrollBar().isVisible()).isFalse();
                section.setText(start + image + "</body></html>");
                TooltipTestSupport uut = renderNodeTooltip();
                assertThat(uut.lineStarts(TEXT)).isEqualTo(lines);
                BufferedImage full = paint(uut.editor);
                Rectangle lastColumn = bounds(full, Color.MAGENTA);
                assertThat(lastColumn.height).isEqualTo(32);
                assertThat(full.getRGB(lastColumn.x - 649, lastColumn.y)).isEqualTo(Color.BLUE.getRGB());
                assertThat(bounds(paint(uut.scroll.getViewport()), Color.MAGENTA).isEmpty()).isTrue();
                uut.scrollRight();
                assertThat(bounds(paint(uut.scroll.getViewport()), Color.MAGENTA).getSize()).isEqualTo(lastColumn.getSize());
                assertThat(uut.scroll.getViewport().getViewRect().getMaxX()).isEqualTo(uut.editor.getWidth());
                section.setText(null);
            }
        });
    }

    private TooltipTestSupport renderNodeTooltip() {
        return render(main, main.getToolTipText(), false, map.getURL());
    }

    @Test
    public void opensTheLinkAtTheRenderedPosition() throws Exception {
        installProviders();
        limits(320, 420);
        String link = "https://example.org/";
        LinkController links = mock(LinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        SwingUtilities.invokeAndWait(() -> {
            createView();
            for (RichTextModel section : hiddenSections()) {
                section.setText("<html><body><p><a href='" + link + "'>open</a></p></body></html>");
                TooltipTestSupport uut = renderNodeTooltip();
                Rectangle hit = uut.position(uut.text().indexOf("open") + 1);
                uut.editor.dispatchEvent(new MouseEvent(uut.editor, MouseEvent.MOUSE_CLICKED, 0,
                        0, hit.x, hit.y + hit.height / 2, 1, false, MouseEvent.BUTTON1));
                section.setText(null);
            }
        });
        verify(links, times(2)).loadURI(eq(node), eq(new Hyperlink(URI.create(link))));
    }

    @Test
    public void copiesSelectedNoteText() throws Exception {
        installProviders();
        limits(320, 420);
        NoteModel.createNote(node).setText(NOTE);
        Clipboard clipboard = new Clipboard("tooltip");
        SwingUtilities.invokeAndWait(() -> {
            createView();
            TooltipTestSupport uut = renderNodeTooltip();
            JEditorPane editor = uut.editor;
            int start = uut.text().indexOf(NOTE);
            assertThat(start).isNotNegative();
            editor.select(start, start + "Note".length());
            editor.getTransferHandler().exportToClipboard(editor, clipboard, TransferHandler.COPY);
        });
        assertThat(clipboard.getData(DataFlavor.stringFlavor)).isEqualTo("Note");
    }

    private RichTextModel[] hiddenSections() {
        DetailModel details = DetailModel.createDetailText(node);
        details.setHidden(true);
        return new RichTextModel[] {details, NoteModel.createNote(node)};
    }
}
