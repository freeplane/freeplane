package org.freeplane.view.swing.map;

import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.Color;
import java.awt.Font;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.TreeMap;
import java.util.function.Consumer;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPopupMenu;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;

import org.freeplane.api.HorizontalTextAlignment;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.api.TextWritingDirection;
import org.freeplane.core.io.ReadManager;
import org.freeplane.core.io.WriteManager;
import org.freeplane.core.util.ObjectRule;
import org.freeplane.features.icon.IconController;
import org.freeplane.features.map.ITooltipProvider;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.note.NoteController;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.text.TextController;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

public abstract class NodeTooltipTestSupport extends MapViewTitleTestSupport {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    protected MapModel map;
    protected NodeModel node;
    protected NodeModel detailsStyle;
    protected NodeModel noteStyle;
    protected NodeStyleController styles;

    protected static final Point HOVER = new Point(10, 10);
    protected MapView mapView;
    protected MainView main;

    protected NodeView createView() {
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

    protected void initializeEdgeColor(NodeView view) {
        try {
            field(view, "edgeColor", mock(ObjectRule.class));
        }
        catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    protected void withNodePopup(Consumer<JFrame> check) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NodeTooltipManager manager = NodeTooltipManager.getSharedInstance();
            int delay = manager.getInitialDelay();
            JFrame frame = new JFrame();
            try {
                NodeView view = createView();
                initializeEdgeColor(view);
                view.setLayout(null);
                main.setBounds(0, 0, 100, 30);
                view.setBounds(0, 0, 100, 30);
                manager.registerComponent(main);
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
                manager.hideTipWindow();
                manager.setInitialDelay(delay);
                frame.dispose();
            }
        });
    }

    protected void addBelowNodeText(JComponent component) {
        NodeView view = main.getNodeView();
        view.addContent(component, NodeView.DETAIL_VIEWER_POSITION);
        JComponent content = view.getContent();
        content.setLayout(null);
        content.setBounds(0, 0, 180, 90);
        view.setSize(content.getSize());
        main.setBounds(0, 0, 180, 30);
        component.setBounds(0, 30, 180, 60);
        JFrame frame = (JFrame) SwingUtilities.windowForComponent(view);
        frame.setSize(300, 180);
        frame.getFocusOwner().setLocation(190, 0);
        frame.validate();
    }

    protected String relativeImage(int width, int height) throws IOException {
        File file = folder.newFile("wide.png");
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            image.setRGB(0, y, Color.BLUE.getRGB());
            image.setRGB(width - 1, y, Color.MAGENTA.getRGB());
        }
        ImageIO.write(image, "png", file);
        return "<img src='" + file.getName() + "'>";
    }

    protected void installProviders() throws Exception {
        map = newMap();
        node = map.getRootNode();
        detailsStyle = new NodeModel("details", map);
        noteStyle = new NodeModel("note", map);
        map.setURL(folder.getRoot().toURI().toURL());
        when(controller.getMap()).thenReturn(map);
        MapStyleModel model = mock(MapStyleModel.class);
        map.addExtension(MapStyleModel.class, model);
        when(model.getDefaultStyleNode()).thenReturn(node);
        when(model.getStyleNodeSafe(MapStyleModel.DETAILS_STYLE)).thenReturn(detailsStyle);
        when(model.getStyleNodeSafe(MapStyleModel.NOTE_STYLE)).thenReturn(noteStyle);
        when(mode.getExtension(MapStyle.class).getBackground(map)).thenReturn(Color.WHITE);
        styles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(styles);
        when(styles.getFont(any(), any())).thenReturn(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        when(styles.getBackgroundColor(any(), any())).thenReturn(Color.WHITE);
        when(styles.getColor(any(), any())).thenReturn(Color.BLUE);
        when(styles.getHorizontalTextAlignment(any(), any())).thenReturn(HorizontalTextAlignment.LEFT);
        when(styles.getTextWritingDirection(any())).thenReturn(TextWritingDirection.LEFT_TO_RIGHT);
        when(styles.getMaxWidth(any(), any())).thenReturn(new Quantity<>(160, LengthUnit.px));
        when(input.getNodePopupMenu()).thenReturn(new JPopupMenu());
        when(resources.getBooleanProperty("show_node_tooltips")).thenReturn(true);
        when(resources.getIntProperty("max_shortened_text_length")).thenReturn(20);

        field(mode, "toolTipProviders", new TreeMap<Integer, ITooltipProvider>());
        doCallRealMethod().when(mode).addToolTipProvider(anyInt(), any());
        doCallRealMethod().when(mode).createToolTip(any(), any(), any());
        when(mapController.getReadManager()).thenReturn(mock(ReadManager.class));
        when(mapController.getWriteManager()).thenReturn(mock(WriteManager.class));
        when(mode.getExtension(IconController.class)).thenReturn(mock(IconController.class));
        when(text.getTransformedObjectNoFormattingNoThrow(any(), any(), any())).thenAnswer(call -> call.getArgument(2));
        new TextController(mode);
        new NoteController();
    }
}
