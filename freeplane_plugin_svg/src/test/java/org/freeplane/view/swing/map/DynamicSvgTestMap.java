package org.freeplane.view.swing.map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.geom.Rectangle2D;
import java.beans.PropertyChangeListener;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.filechooser.FileFilter;

import org.freeplane.api.ChildNodesLayout;
import org.freeplane.api.HorizontalTextAlignment;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.io.ReadManager;
import org.freeplane.core.io.WriteManager;
import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.components.OptionPanelBuilder;
import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.core.ui.CaseSensitiveFileNameExtensionFilter;
import org.freeplane.core.ui.IMouseListener;
import org.freeplane.core.ui.IUserInputListenerFactory;
import org.freeplane.core.ui.components.MultipleImageIcon;
import org.freeplane.core.util.Compat;
import org.freeplane.core.util.ConstantObject;
import org.freeplane.core.util.Hyperlink;
import org.freeplane.core.util.ObjectRule;
import org.freeplane.core.util.RuleReference;
import org.freeplane.features.attribute.Attribute;
import org.freeplane.features.attribute.AttributeController;
import org.freeplane.features.attribute.AttributeRegistry;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.edge.EdgeController;
import org.freeplane.features.export.mindmapmode.ExportController;
import org.freeplane.features.export.mindmapmode.IExportEngine;
import org.freeplane.features.filter.Filter;
import org.freeplane.features.filter.FilterController;
import org.freeplane.features.highlight.HighlightController;
import org.freeplane.features.icon.IconController;
import org.freeplane.features.icon.IconRegistry;
import org.freeplane.features.icon.NamedIcon;
import org.freeplane.features.icon.Tag;
import org.freeplane.features.icon.TagCategories;
import org.freeplane.features.icon.TagReference;
import org.freeplane.features.icon.Tags;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.link.ConnectorArrows;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.link.NodeLinks;
import org.freeplane.features.map.FirstGroupNodeFlag;
import org.freeplane.features.map.MapChangeEvent;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.SummaryNodeFlag;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.mode.mindmapmode.MModeController;
import org.freeplane.features.nodestyle.NodeCss;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.MapViewLayout;
import org.freeplane.features.text.DetailModel;
import org.freeplane.features.text.TextController;
import org.freeplane.features.ui.IMapViewManager;
import org.freeplane.features.ui.ViewController;
import org.freeplane.main.osgi.IModeControllerExtensionProvider;
import org.freeplane.view.swing.map.attribute.AttributeView;
import org.mockito.ArgumentCaptor;
import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;

/** Native Swing content with the same controller fixture pattern as core map-view tests. */
public final class DynamicSvgTestMap implements AutoCloseable {
    private static final int DETAILS_AND_NOTES_MAX_WIDTH = 280;

    public final Controller controller = mock(Controller.class);
    public final ResourceController resources = mock(ResourceController.class);
    public final MModeController mode = mock(MModeController.class);
    public final LinkController links = mock(LinkController.class);
    public final ExportController exports = mock(ExportController.class);
    public final ViewController display = mock(ViewController.class);
    public final MapModel model;
    public final MapView view;
    private final Controller previous;
    private final List<PropertyChangeListener> previousFocusListeners;
    private final Map<NodeModel, NativeNodeView> views = new IdentityHashMap<>();
    private Font detailFont;
    private Font noteFont;

    public DynamicSvgTestMap() throws Exception {
        Compat.setIsApplet(false);
        previous = Controller.getCurrentController();
        previousFocusListeners = Arrays.asList(KeyboardFocusManager.getCurrentKeyboardFocusManager()
                .getPropertyChangeListeners("focusedWindow"));
        ResourceBundles bundles = mock(ResourceBundles.class);
        Properties english = new Properties();
        try (InputStream input = getClass().getResourceAsStream("/translations/Resources_en.properties")) {
            english.load(input);
        }
        when(bundles.getResourceString(anyString())).thenAnswer(call -> english.getProperty(call.getArgument(0), call.getArgument(0)));
        when(bundles.getResourceString(anyString(), nullable(String.class))).thenAnswer(call -> english.getProperty(call.getArgument(0), call.getArgument(1)));
        when(resources.getResources()).thenReturn(bundles);
        when(resources.getProperty(anyString())).thenReturn("");
        when(resources.getProperty("fit_map")).thenReturn("PAGE");
        when(resources.getProperty("icons.groups")).thenReturn("user");
        when(resources.getProperty("icons.state")).thenReturn("knotes.svg;note_black_and_transp.svg");
        when(resources.getIconResource(anyString())).thenAnswer(call -> getClass().getResource(call.getArgument(0)));
        when(resources.getProperty(anyString(), nullable(String.class))).thenAnswer(call -> call.getArgument(1));
        when(resources.getResourceStream(anyString())).thenAnswer(call -> getClass().getResourceAsStream(call.getArgument(0)));
        when(resources.getIntProperty(anyString(), anyInt())).thenAnswer(call -> call.getArgument(1));
        when(resources.getColorProperty(anyString())).thenReturn(Color.BLACK);
        when(resources.getLengthProperty(anyString())).thenReturn(10);
        when(resources.getLengthQuantityProperty("foldingsymbolsize")).thenReturn(new Quantity<>(6, LengthUnit.pt));
        when(resources.getLengthQuantityProperty("toolbar_icon_height")).thenReturn(new Quantity<>(16, LengthUnit.pt));
        when(resources.getLengthQuantityProperty("default_attribute_key_column_width")).thenReturn(new Quantity<>(60, LengthUnit.pt));
        when(resources.getLengthQuantityProperty("default_attribute_value_column_width")).thenReturn(new Quantity<>(60, LengthUnit.pt));
        when(resources.getAcceleratorManager()).thenReturn(mock(ActionAcceleratorManager.class));
        when(controller.getResourceController()).thenReturn(resources);
        when(controller.getModeController()).thenReturn(mode);
        FilterController filters = mock(FilterController.class);
        when(controller.getExtension(FilterController.class)).thenReturn(filters);
        when(controller.getExtension(HighlightController.class)).thenReturn(mock(HighlightController.class));
        when(controller.getViewController()).thenReturn(display);
        IMapViewManager manager = mock(IMapViewManager.class);
        when(controller.getMapViewManager()).thenReturn(manager);
        when(mode.getController()).thenReturn(controller);
        when(mode.getModeName()).thenReturn(MModeController.MODENAME);
        when(mode.getOptionPanelBuilder()).thenReturn(mock(OptionPanelBuilder.class));
        when(mode.getExtension(ExportController.class)).thenReturn(exports);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        MapController maps = mock(MapController.class);
        when(mode.getMapController()).thenReturn(maps);
        when(maps.isFolded(any(NodeModel.class))).thenAnswer(call -> ((NodeModel) call.getArgument(0)).isFolded());
        TextController text = mock(TextController.class);
        when(mode.getExtension(TextController.class)).thenReturn(text);
        when(text.getTransformedObject(any(), any(), any(), any())).thenAnswer(call -> call.getArgument(2));
        when(text.getIcon(any())).thenCallRealMethod();
        when(text.getPlainTransformedTextWithoutNodeNumber(any(NodeModel.class))).thenAnswer(call -> call.getArgument(0).toString());
        LayoutController layout = mock(LayoutController.class);
        when(mode.getExtension(LayoutController.class)).thenReturn(layout);
        when(layout.getEffectiveChildNodesLayout(any(NodeModel.class))).thenReturn(ChildNodesLayout.AUTO);
        when(layout.sidesOf(any(NodeModel.class), any(NodeModel.class))).thenCallRealMethod();
        IUserInputListenerFactory input = mock(IUserInputListenerFactory.class);
        when(mode.getUserInputListenerFactory()).thenReturn(input);
        when(input.getMapMouseListener()).thenReturn(mock(IMouseListener.class));
        when(input.getMapMouseWheelListener()).thenReturn(new MouseAdapter() {});
        Controller.setCurrentController(controller);
        model = new MapModel((source, target, children) -> null, null, null);
        model.setRoot(new NodeModel("root", model));
        model.getRootNode().createID();
        view = new MapView(model, mode) {
            @Override public void setMap(MapModel model) { }
            @Override boolean showNotes() { return noteFont != null; }
            @Override public Font getNoteFont() { return noteFont; }
            @Override public Font getDetailFont() { return detailFont; }
            @Override public NodeCss getDetailCss() { return NodeCss.EMPTY; }
            @Override public NodeCss getNoteCss() { return NodeCss.EMPTY; }
            @Override public Color getDetailForeground() { return Color.BLACK; }
            @Override public Color getNoteForeground() { return Color.BLACK; }
        };
        view.initializeForTest(MapViewLayout.MAP, -1);
        view.attachRootViewForTest(nativeView(model.getRootNode()));
        view.setBackground(Color.WHITE);
        view.replaceSelection(new NodeView[]{nativeView(model.getRootNode())});
        JViewport viewport = new MapViewScrollPane.MapViewPort();
        viewport.setView(view);
        viewport.setSize(800, 600);
        view.setSize(1600, 1200);
        when(manager.getMapViewComponent()).thenReturn(view);
        when(exports.checkCurrentMap(model)).thenReturn(true);
        when(links.getColor(any(ConnectorModel.class))).thenReturn(Color.BLUE);
        when(links.getOpacity(any(ConnectorModel.class))).thenReturn(200);
        when(links.getWidth(any(ConnectorModel.class))).thenReturn(2);
        when(links.getShape(any(ConnectorModel.class))).thenReturn(ConnectorShape.CUBIC_CURVE);
        ConnectorArrows arrows = ConnectorArrows.BOTH;
        when(links.getArrows(any(ConnectorModel.class))).thenReturn(arrows);
    }

    public NodeModel add(NodeModel parent, String text, boolean folded) {
        NodeModel child = new NodeModel(text, model);
        child.setFolded(folded);
        child.createID();
        parent.insert(child);
        return child;
    }

    public NodeModel addFirstGroupNode(NodeModel parent, String text) {
        NodeModel start = add(parent, text, false);
        start.addExtension(FirstGroupNodeFlag.FIRST_GROUP);
        return start;
    }

    public NodeModel addSummaryNode(NodeModel parent, String label) {
        NodeModel marker = add(parent, "", false);
        marker.addExtension(SummaryNodeFlag.SUMMARY);
        add(marker, label, false);
        return marker;
    }

    public void attach() { nativeView(model.getRootNode()).syncChildren(); }

    public void useOutlineView() throws Exception {
        onEdt(() -> { view.setLayoutType(MapViewLayout.OUTLINE); return null; });
    }

    public NodeView node(NodeModel model) { return nativeView(model); }

    public void setEdgeColor(NodeModel node, Color color) {
        nativeView(node).setEdgeColorRule(new ConstantObject<>(color));
    }

    public void setEdgeColorRule(NodeModel node, EdgeController.Rules rule) {
        nativeView(node).setEdgeColorRule(new RuleReference<>(rule));
    }

    public void configureLabel(NodeModel node, Font font, int maximumWidth) {
        NativeNodeView view = nativeView(node);
        view.labelFont = font;
        view.getMainView().setMaximumWidth(maximumWidth);
        view.update();
    }

    public JTable attributes(NodeModel node, Font font, boolean fitsContent, Attribute... attributes) throws Exception {
        prepareAttributes(node, font, fitsContent, attributes);
        NativeNodeView nativeView = nativeView(node);
        nativeView.update();
        return nativeView.attributes.getAttributeTable();
    }

    public void prepareAttributes(NodeModel node, Font font, boolean fitsContent, Attribute... attributes) throws Exception {
        NodeAttributeTableModel attributeModel = NodeAttributeTableModel.getModel(node);
        for (Attribute attribute : attributes)
            attributeModel.silentlyAddRowNoUndo(node, attribute);
        model.putExtension(AttributeRegistry.class, new AttributeRegistry(model, mock(AttributeController.class)));
        MapStyleModel styles = mock(MapStyleModel.class);
        when(styles.getStyleNodeSafe(MapStyleModel.ATTRIBUTE_STYLE)).thenReturn(node);
        when(styles.getBooleanProperty(AttributeController.ATTRIBUTE_TABLE_WIDTH_FITS_CONTENT_PROPERTY)).thenReturn(fitsContent);
        model.putExtension(MapStyleModel.class, styles);
        NodeStyleController nodeStyles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(nodeStyles);
        when(nodeStyles.getFont(node, StyleOption.FOR_UNSELECTED_NODE)).thenReturn(font);
        when(nodeStyles.getColor(node, StyleOption.FOR_UNSELECTED_NODE)).thenReturn(Color.BLACK);
        when(nodeStyles.getHorizontalTextAlignment(node, StyleOption.FOR_UNSELECTED_NODE)).thenReturn(HorizontalTextAlignment.DEFAULT);
        when(nodeStyles.getMaxWidth(any(), any())).thenReturn(new Quantity<>(500, LengthUnit.px));
        TextController text = mode.getExtension(TextController.class);
        when(text.getTransformedObject(any(), any(), any(), any())).thenAnswer(call -> call.getArgument(2));
    }

    public void tags(NodeModel node, TagLocation location, Font font, Tag tag) {
        if (model.getIconRegistry() == null)
            model.setIconRegistry(new IconRegistry(new TagCategories()));
        MapController maps = mode.getMapController();
        when(maps.getReadManager()).thenReturn(mock(ReadManager.class));
        when(maps.getWriteManager()).thenReturn(mock(WriteManager.class));
        IconController icons = spy(new IconController(mode));
        doReturn(new Quantity<>(12, LengthUnit.pt)).when(icons).getIconSize(any(), any());
        when(mode.getExtension(IconController.class)).thenReturn(icons);
        MapStyle mapStyle = mock(MapStyle.class);
        when(mode.getExtension(MapStyle.class)).thenReturn(mapStyle);
        when(mapStyle.iconLocation(model)).thenReturn(IconLocation.HIDE);
        when(mapStyle.tagLocation(model)).thenReturn(location);
        when(mapStyle.showsTagCategories(model)).thenReturn(true);
        MapStyleModel styles = mock(MapStyleModel.class);
        when(styles.getStyleNodeSafe(MapStyleModel.TAG_STYLE)).thenReturn(node);
        model.putExtension(MapStyleModel.class, styles);
        NodeStyleController nodeStyles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(nodeStyles);
        when(nodeStyles.getFont(node, StyleOption.FOR_UNSELECTED_NODE)).thenReturn(font);
        when(nodeStyles.getHorizontalTextAlignment(node, StyleOption.FOR_UNSELECTED_NODE)).thenReturn(HorizontalTextAlignment.DEFAULT);
        Tags.setTagReferences(node, Collections.singletonList(new TagReference(tag)));
        nativeView(node).showsTags = true;
        view.mapChanged(new MapChangeEvent(mapStyle, model, MapStyle.SHOW_ICONS_PROPERTY, null, IconLocation.HIDE));
        view.mapChanged(new MapChangeEvent(mapStyle, model, MapStyle.SHOW_TAGS_PROPERTY, null, location));
    }

    public void placeNode(NodeModel node, int x, int y, int width, int height) {
        nativeView(node).setBounds(x, y, width, height);
    }

    public void narrowRoot(NodeModel root) { view.setRootNode(root); }

    public void filter(Filter filter) {
        filter.calculateFilterResults(model);
        view.getMapSelection().setFilter(filter);
    }

    public void hyperlink(NodeModel node, String href) {
        NodeLinks extension = node.getExtension(NodeLinks.class);
        if (extension == null) { extension = new NodeLinks(); node.addExtension(extension); }
        extension.setHyperLink(new Hyperlink(URI.create(href)));
    }

    public ConnectorModel connect(NodeModel source, NodeModel target) {
        ConnectorModel connector = new ConnectorModel(source, target.getID());
        connector.setStartInclination(new Point(60, 20));
        connector.setEndInclination(new Point(60, -20));
        NodeLinks extension = source.getExtension(NodeLinks.class);
        if (extension == null) { extension = new NodeLinks(); source.addExtension(extension); }
        extension.addArrowlink(connector);
        return connector;
    }

    public ConnectorModel connect(NodeModel source, NodeModel target, ConnectorShape shape) {
        ConnectorModel connector = connect(source, target);
        connector.setShape(Optional.of(shape));
        when(links.getShape(connector)).thenAnswer(call -> connector.getShape().get());
        return connector;
    }

    public void details(NodeModel node, String details) {
        node.addExtension(new DetailModel("plain", details, details, false));
        ZoomableLabel label = new ZoomableLabel();
        label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        label.setForeground(Color.BLACK);
        label.setText(details);
        NativeNodeView nodeView = nativeView(node);
        int width = nodeView.getContent().getWidth();
        nodeView.addContent(label, NodeView.DETAIL_VIEWER_POSITION);
        JComponent content = nodeView.getContent();
        content.setSize(width, content.getPreferredSize().height);
        content.doLayout();
    }

    public void detailsAndNotes(NodeModel node, Font detailFont, String details, Font noteFont, String note) throws Exception {
        NodeStyleController nodeStyles = mode.getExtension(NodeStyleController.class);
        if (nodeStyles == null) {
            nodeStyles = mock(NodeStyleController.class);
            when(mode.getExtension(NodeStyleController.class)).thenReturn(nodeStyles);
        }
        when(nodeStyles.getMaxWidth(eq(node), any())).thenReturn(new Quantity<>(DETAILS_AND_NOTES_MAX_WIDTH, LengthUnit.px));
        this.detailFont = detailFont;
        this.noteFont = noteFont;
        node.putExtension(new DetailModel("html", details, details, false));
        node.putExtension(new NoteModel("html", note, note));
        nativeView(node).showsDetailsAndNotes = true;
        nativeView(node).update();
    }

    public void icon(NodeModel node, Icon icon) { nativeView(node).getMainView().setIcon(icon); }

    public Rectangle2D linkIcon(NodeModel node) {
        Rectangle2D paintedBounds = new Rectangle2D.Double();
        MultipleImageIcon icons = new MultipleImageIcon();
        icons.addIcon(solidIcon(Color.ORANGE, 16, null));
        NamedIcon linkIcon = mock(NamedIcon.class);
        when(linkIcon.getIcon(any())).thenReturn(solidIcon(Color.BLUE, 12, paintedBounds));
        icons.addLinkIcon(linkIcon, new Quantity<>(12, LengthUnit.pt));
        icon(node, icons);
        return paintedBounds;
    }

    private Icon solidIcon(Color color, int size, Rectangle2D paintedBounds) {
        return new Icon() {
            public int getIconWidth() { return size; }
            public int getIconHeight() { return size; }
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                if (paintedBounds != null)
                    paintedBounds.setRect(((Graphics2D) graphics).getTransform()
                            .createTransformedShape(new Rectangle2D.Double(x, y, size, size)).getBounds2D());
                Color previous = graphics.getColor();
                graphics.setColor(color);
                graphics.fillRect(x, y, size, size);
                graphics.setColor(previous);
            }
        };
    }

    public <T> T onEdt(Callable<T> action) throws Exception {
        FutureTask<T> result = new FutureTask<>(action);
        if (EventQueue.isDispatchThread()) result.run();
        else EventQueue.invokeAndWait(result);
        return result.get();
    }

    public Map<FileFilter, IExportEngine> installExports(BundleActivator activator) throws Exception {
        return installExports(activator, mode);
    }

    public Map<FileFilter, IExportEngine> installExports(BundleActivator activator, ModeController targetMode) throws Exception {
        Map<FileFilter, IExportEngine> engines = new LinkedHashMap<>();
        engines.put(new CaseSensitiveFileNameExtensionFilter("html", "existing HTML"), mock(IExportEngine.class));
        doAnswer(call -> { engines.put(call.getArgument(0), call.getArgument(1)); return null; })
                .when(exports).addMapExportEngine(any(), any());
        BundleContext context = mock(BundleContext.class);
        activator.start(context);
        ArgumentCaptor<Object> provider = ArgumentCaptor.forClass(Object.class);
        String modeName = targetMode.getModeName();
        verify(context).registerService(eq(IModeControllerExtensionProvider.class.getName()),
                provider.capture(), argThat(properties -> Arrays.asList((String[]) properties.get("mode")).contains(modeName)));
        ((IModeControllerExtensionProvider) provider.getValue()).installExtension(targetMode, null);
        return engines;
    }

    public static byte[] gentiumBytes() throws IOException {
        return bundledFontBytes("gentium-subset.ttf");
    }

    public static byte[] bundledFontBytes(String name) throws IOException {
        try (InputStream input = DynamicSvgTestMap.class.getResourceAsStream("/fonts/" + name)) {
            if (input == null) throw new IOException("Missing bundled font: " + name);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int count; (count = input.read(buffer)) >= 0;) bytes.write(buffer, 0, count);
            return bytes.toByteArray();
        }
    }

    public void flush() throws Exception { EventQueue.invokeAndWait(() -> {}); }

    @Override
    public void close() throws Exception {
        flush();
        KeyboardFocusManager focus = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        for (PropertyChangeListener listener : focus.getPropertyChangeListeners("focusedWindow"))
            if (!previousFocusListeners.contains(listener)) focus.removePropertyChangeListener("focusedWindow", listener);
        Controller.setCurrentController(previous);
    }

    private NativeNodeView nativeView(NodeModel node) { return views.computeIfAbsent(node, NativeNodeView::new); }

    private void layoutContentTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents())
            if (child instanceof Container)
                layoutContentTree((Container) child);
    }

    private final class NativeNodeView extends NodeView {
        private Font labelFont;
        private AttributeView attributes;
        private boolean showsTags;
        private boolean showsDetailsAndNotes;

        NativeNodeView(NodeModel node) {
            super(node, view);
            MainView main = new MainView();
            main.setPainter(new ForkPainter(main));
            setMainView(main);
            main.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            main.setForeground(Color.BLACK);
            main.setText(node.getText());
            main.setBounds(0, 0, 280, 35);
            getContent().setBounds(0, 0, 280, 60);
            setEdgeColorRule(new ConstantObject<>(EdgeController.STANDARD_EDGE_COLOR));
            node.addViewer(this);
        }

        void setEdgeColorRule(ObjectRule<Color, EdgeController.Rules> rule) {
            try {
                Field edgeColor = NodeView.class.getDeclaredField("edgeColor");
                edgeColor.setAccessible(true);
                edgeColor.set(this, rule);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError(failure);
            }
        }

        void syncChildren() {
            getMainView().setText(getNode().getText());
            for (NodeView child : getChildrenViews()) { remove(child); child.getNode().removeViewer(child); }
            if (!isFolded())
                for (NodeModel child : getNode().getChildren()) {
                    NativeNodeView childView = nativeView(child);
                    if (!child.getViewers().contains(childView))
                        child.addViewer(childView);
                    add(childView);
                    childView.syncChildren();
                }
        }

        @Override
        void update(UpdateCause cause) {
            super.update(cause);
            if (labelFont != null) {
                MainView label = getMainView();
                label.setViewFont(labelFont);
                Dimension size = label.getPreferredSize();
                label.setSize(size);
                getContent().setSize(size);
                setSize(size);
            }
            if (attributes == null && NodeAttributeTableModel.getModel(getNode()) != NodeAttributeTableModel.EMTPY_ATTRIBUTES) {
                createAttributeView();
                attributes = getAttributeView();
            }
            if (attributes != null)
                attributes.update();
            if (showsTags)
                updateIcons();
            if (showsDetailsAndNotes) {
                NodeViewFactory.getInstance().updateDetails(this, 0, DETAILS_AND_NOTES_MAX_WIDTH, cause);
                NodeViewFactory.getInstance().updateNoteViewer(this, 0, DETAILS_AND_NOTES_MAX_WIDTH, cause);
            }
            if (attributes != null || showsTags || showsDetailsAndNotes) {
                Dimension size = getContent().getPreferredSize();
                setSize(size);
                getContent().setSize(size);
                layoutContentTree(getContent());
            }
        }

        @Override void fireFoldingChanged() { syncChildren(); }
        @Override void updateIcons() {
            if (showsTags)
                super.updateIcons();
        }
        @Override void repaintEdge() { }
        @Override void resetLayoutPropertiesRecursively() { }
    }
}
