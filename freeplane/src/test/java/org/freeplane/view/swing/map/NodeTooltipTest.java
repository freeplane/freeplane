package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.*;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.Color;
import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import org.freeplane.api.HorizontalTextAlignment;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.Hyperlink;
import org.freeplane.core.util.ObjectRule;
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
import org.mockito.MockedStatic;

public class NodeTooltipTest extends NodeTooltipTestSupport {
    private static final String TITLE = "Title " + TEXT;
    private static final String DETAILS = "Details " + TEXT;
    private static final String NOTE = "Note " + TEXT;
    private static final Point HOVER = new Point(10, 10);
    private MapView mapView;
    private MainView main;

    private NodeView createView() {
        mapView = mock(MapView.class);
        when(mapView.getMap()).thenReturn(map);
        when(mapView.getModeController()).thenReturn(mode);
        when(mapView.getZoom()).thenReturn(1f);
        when(mapView.getPaintingMode()).thenReturn(PaintingMode.LINKS);
        NodeView view = new NodeView(node, mapView) {
            @Override public Color getTextBackground() { return Color.WHITE; }
        };
        main = new MainView();
        view.setMainView(main);
        main.setPainter(new ForkPainter(main));
        return view;
    }

    @Test
    public void wrapsEachSectionAtItsOwnWidth() throws Exception {
        List<String> classpath = new ArrayList<>();
        for (ClassLoader loader = getClass().getClassLoader(); loader != null; loader = loader.getParent())
            if (loader instanceof URLClassLoader)
                for (URL url : ((URLClassLoader) loader).getURLs())
                    if ("file".equals(url.getProtocol()))
                        classpath.add(Paths.get(url.toURI()).toString());
        classpath.add(System.getProperty("java.class.path"));
        String java = Paths.get(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString();
        for (String scale : new String[] {"1", "1.5"}) {
            File log = folder.newFile();
            Process process = new ProcessBuilder(java, "-cp", String.join(File.pathSeparator, classpath),
                    getClass().getName(), scale).redirectErrorStream(true).redirectOutput(log).start();
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor();
                throw new AssertionError("Timed out at scale " + scale);
            }
            assertThat(process.exitValue()).as("scale %s: %s", scale,
                    new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8)).isZero();
        }
    }

    public static void main(String[] args) throws Exception {
        float scale = Float.parseFloat(args[0]);
        UITools.Defaults.DEFAULT_FONT_SCALING_FACTOR = scale;
        assertThat(UITools.FONT_SCALE_FACTOR).isEqualTo(scale);
        LengthUnit.setScalingFactor(scale);
        NodeTooltipTest test = new NodeTooltipTest();
        test.folder.create();
        test.setUpTitleServices();
        try {
            test.installProviders();
            SwingUtilities.invokeAndWait(() -> test.checkSections(scale));
        }
        finally {
            test.restoreTitleServices();
            test.folder.delete();
        }
    }

    private void checkSections(float scale) {
        assertThat(LengthUnit.pt.factor()).isEqualTo((double) scale);
        limits(700, 500);
        createView();
        NodeModel linked = new NodeModel("linked", map);
        when(styles.getMaxWidth(eq(linked), any())).thenReturn(new Quantity<>(210, LengthUnit.px));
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
        Quantity<LengthUnit> noteWidth = new Quantity<>(230, LengthUnit.pt);
        NodeSizeModel.setMaxNodeWidth(noteStyle, noteWidth);
        NodeSizeModel.setMaxNodeWidth(detailsStyle, new Quantity<>(190, LengthUnit.px));
        for (float zoom : new float[] {0.75f, 1, 1.5f}) {
            when(mapView.getZoom()).thenReturn(zoom);
            checkSectionsAtZoom(node, TooltipTrigger.NODE, zoom, 160, 190, noteWidth.toBaseUnits());
            checkSectionsAtZoom(linked, TooltipTrigger.LINK, zoom, 210, 210, noteWidth.toBaseUnits());
        }
        NodeSizeModel.setMaxNodeWidth(detailsStyle, null);
        checkSectionsAtZoom(node, TooltipTrigger.NODE, 1.5f, 160, 160, noteWidth.toBaseUnits());
        when(resources.getBooleanProperty("show_note_icon_in_tooltip")).thenReturn(true);
        assertThat(main.getToolTipText()).containsOnlyOnce(NoteController.bwNoteIconUrl);
        String css = new NoteStyleAccessor(mode, node, 1, false).getNoteCSSStyle();
        assertThat(css).contains("font-family:", "color: #0000ff;", "text-align: right;").doesNotContain("width", "<div");
        assertThat(map.isSaved()).isTrue();
    }

    private void checkSectionsAtZoom(NodeModel target, TooltipTrigger trigger, float zoom,
            int titleWidth, int detailsWidth, double noteWidth) {
        String html = mode.createToolTip(target, main, trigger);
        assertThat(html).containsSubsequence(TITLE, "<hr>", DETAILS, "<hr>", NOTE)
                .contains("color: #0000ff;", "text-align: right;").doesNotContain(NoteController.bwNoteIconUrl, "width:");
        assertThat(html).contains("data-wrap-width=\"" + Math.round(zoom * titleWidth) + "\"");
        TooltipTestSupport combined = render(html);
        checkLines(combined, TITLE, "left", Math.round(zoom * titleWidth));
        checkLines(combined, DETAILS, "left", Math.round(zoom * detailsWidth));
        checkLines(combined, NOTE, "right", (int) Math.round(zoom * noteWidth));
        assertThat(target.getText()).isEqualTo(TITLE);
        assertThat(DetailModel.getDetail(target).getText()).isEqualTo(DETAILS);
        assertThat(NoteModel.getNoteText(target)).isEqualTo(NOTE);
    }

    private void checkLines(TooltipTestSupport combined, String words, String alignment, int width) {
        String fragment = "<html><head><style>body {font-family:SansSerif; font-size:14pt;}</style></head>"
                + "<body><div><div style='text-align:" + alignment
                + "' data-wrap-width='" + width + "'><p>" + words + "</p></div></div></body></html>";
        TooltipTestSupport reference = render(fragment);
        assertThat(combined.lineStarts(words)).as("%s at %s", words, width).isEqualTo(reference.lineStarts(words));
    }

    @Test
    public void showsTheRightEdgeOfAWideNoteOrDetailsImage() throws Exception {
        installProviders();
        limits(320, 420);
        String image = relativeImage(650, 32);
        String link = "https://example.org/";
        LinkController links = mock(LinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        withNodePopup(frame -> {
            for (RichTextModel section : hiddenSections()) {
                String start = "<html><body><p><a href='" + link + "'>open</a></p><p>" + TEXT + "</p>";
                section.setText(start + "</body></html>");
                TooltipTestSupport plain = hover(main, HOVER);
                List<Point> lines = plain.lineStarts(TEXT);
                assertThat(plain.scroll.getHorizontalScrollBar().isVisible()).isFalse();
                NodeTooltipManager.getSharedInstance().hideTipWindow();
                processEvents(40);
                section.setText(start + image + "</body></html>");
                TooltipTestSupport wide = hover(main, HOVER);
                assertThat(wide.lineStarts(TEXT)).isEqualTo(lines);
                Rectangle hit = wide.position(wide.text().indexOf("open") + 1);
                wide.editor.dispatchEvent(new MouseEvent(wide.editor, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
                        0, hit.x, hit.y + hit.height / 2, 1, false, MouseEvent.BUTTON1));
                BufferedImage full = paint(wide.editor);
                Rectangle lastColumn = bounds(full, Color.MAGENTA);
                assertThat(lastColumn.height).isEqualTo(32);
                assertThat(full.getRGB(lastColumn.x - 649, lastColumn.y)).isEqualTo(Color.BLUE.getRGB());
                assertThat(bounds(paint(wide.scroll.getViewport()), Color.MAGENTA).isEmpty()).isTrue();
                wide.scrollRight();
                BufferedImage visible = paint(wide.scroll.getViewport());
                assertThat(bounds(visible, Color.MAGENTA).getSize()).isEqualTo(lastColumn.getSize());
                assertThat(wide.scroll.getViewport().getViewRect().getMaxX()).isEqualTo(wide.editor.getWidth());
                NodeTooltipManager.getSharedInstance().hideTipWindow();
                processEvents(40);
                section.setText(null);
            }
            MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[] {new JMenu("menu")});
            NoteModel.createNote(node).setText(NOTE);
            enter(main, HOVER);
            processEvents(NodeTooltipManager.getSharedInstance().getInitialDelay() + 100);
            assertThat(currentTooltip()).isNull();
        });
        verify(links, times(2)).loadURI(eq(node), eq(new Hyperlink(URI.create(link))));
    }

    @Test
    public void keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick() throws Exception {
        installProviders();
        limits(320, 420);
        NoteModel.createNote(node).setText(NOTE);
        for (boolean separateWindow : new boolean[] {false, true}) {
            Clipboard clipboard = new Clipboard("tooltip");
            withNodePopup(frame -> {
                if (!separateWindow)
                    frame.setSize(520, 520);
                Component original = frame.getFocusOwner();
                boolean autoRequestFocus = frame.isAutoRequestFocus();
                FocusListener focus = mock(FocusListener.class);
                original.addFocusListener(focus);

                TooltipTestSupport popup = hover(main, HOVER);

                JEditorPane editor = popup.editor;
                assertThat(SwingUtilities.windowForComponent(editor) != frame).isEqualTo(separateWindow);
                verify(focus, never()).focusLost(any());
                assertThat(original.isFocusOwner()).isTrue();
                int start = popup.text().indexOf(NOTE);
                dragAcross(editor, popup.position(start), popup.position(start + "Note".length()));
                await(editor::isFocusOwner);
                assertThat(editor.isFocusOwner()).isTrue();
                assertThat(editor.getSelectedText()).isEqualTo("Note");
                editor.getTransferHandler().exportToClipboard(editor, clipboard, TransferHandler.COPY);

                NodeTooltipManager.getSharedInstance().hideTipWindow();
                await(original::isFocusOwner);
                assertThat(original.isFocusOwner()).isTrue();
                assertThat(frame.isAutoRequestFocus()).isEqualTo(autoRequestFocus);
            });
            assertThat(clipboard.getData(DataFlavor.stringFlavor)).isEqualTo("Note");
        }
    }

    private void dragAcross(JEditorPane editor, Rectangle start, Rectangle end) {
        long time = System.currentTimeMillis();
        int y = start.y + start.height / 2;
        editor.dispatchEvent(new MouseEvent(editor, MouseEvent.MOUSE_PRESSED, time,
                MouseEvent.BUTTON1_DOWN_MASK, start.x, y, 1, false, MouseEvent.BUTTON1));
        editor.dispatchEvent(new MouseEvent(editor, MouseEvent.MOUSE_DRAGGED, time,
                MouseEvent.BUTTON1_DOWN_MASK, end.x, y, 0, false, MouseEvent.NOBUTTON));
        editor.dispatchEvent(new MouseEvent(editor, MouseEvent.MOUSE_RELEASED, time,
                0, end.x, y, 1, false, MouseEvent.BUTTON1));
    }

    private RichTextModel[] hiddenSections() {
        DetailModel details = DetailModel.createDetailText(node);
        details.setHidden(true);
        return new RichTextModel[] {details, NoteModel.createNote(node)};
    }

    @Test
    public void movesThePopupOnlyEnoughToFitTheScreen() throws Exception {
        installProviders();
        limits(320, 350);
        String image = image(folder, 650, 80);
        NoteModel.createNote(node).setText("<html><body><p>" + NOTE + "</p>" + image + "</body></html>");
        withNodePopup(frame -> {
            TooltipTestSupport first = hover(main, HOVER);
            Point origin = main.getLocationOnScreen();
            assertThat(first.tooltip.getLocationOnScreen()).isEqualTo(new Point(origin.x, origin.y + main.getHeight() - 1));
            List<Point> lines = first.lineStarts(NOTE);
            int width = first.tooltip.getWidth();
            NodeTooltipManager.getSharedInstance().hideTipWindow();
            Rectangle screen = UITools.getAvailableScreenBounds(main);
            screen.grow(-35, -30);
            int right = screen.x + screen.width;
            int bottom = screen.y + screen.height;
            frame.setLocation(right - frame.getWidth(), bottom - 150);
            processEvents(20);
            try (MockedStatic<UITools> tools = mockStatic(UITools.class, CALLS_REAL_METHODS)) {
                tools.when(() -> UITools.getAvailableScreenBounds(main)).thenReturn(screen);
                TooltipTestSupport moved = hover(main, HOVER);
                assertThat(moved.tooltip.getWidth()).isEqualTo(width);
                assertThat(moved.lineStarts(NOTE)).isEqualTo(lines);
                assertThat(moved.tooltip.getLocationOnScreen().x).isEqualTo(right - width);
                assertThat(moved.tooltip.getLocationOnScreen().y + moved.tooltip.getHeight()).isEqualTo(bottom);
                NodeTooltipManager.getSharedInstance().hideTipWindow();
                screen.height = main.getLocationOnScreen().y + main.getHeight() - 1 - screen.y;
                enter(main, HOVER);
                processEvents(NodeTooltipManager.getSharedInstance().getInitialDelay() + 100);
                assertThat(currentTooltip()).isNull();
            }
        });
    }

    private void withNodePopup(Consumer<JFrame> check) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame();
            try {
                NodeView view = createView();
                try {
                    field(view, "edgeColor", mock(ObjectRule.class));
                }
                catch (Exception e) {
                    throw new AssertionError(e);
                }
                view.setLayout(null);
                main.setBounds(0, 0, 100, 30);
                view.setBounds(0, 0, 100, 30);
                NodeTooltipManager.getSharedInstance().registerComponent(main);
                frame.setUndecorated(true);
                frame.setLayout(null);
                frame.add(view);
                JButton focus = new JButton();
                focus.setBounds(0, 35, 100, 25);
                frame.add(focus);
                frame.setBounds(80, 80, 120, 70);
                show(frame, focus);
                check.accept(frame);
            }
            finally {
                MenuSelectionManager.defaultManager().clearSelectedPath();
                NodeTooltipManager.getSharedInstance().hideTipWindow();
                frame.dispose();
            }
        });
    }
}
