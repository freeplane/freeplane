package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.JPopupMenu;

import org.freeplane.core.io.ReadManager;
import org.freeplane.core.io.WriteManager;
import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.undo.IUndoHandler;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.core.ui.IUserInputListenerFactory;
import org.freeplane.core.ui.svgicons.SVGIconTestSupport;
import org.freeplane.features.cloud.CloudController;
import org.freeplane.features.edge.EdgeController;
import org.freeplane.features.icon.IconRegistry;
import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleNode;
import org.freeplane.features.styles.StyleString;
import org.freeplane.features.ui.IMapViewManager;

public class StylePreviewTestFixture implements AutoCloseable {
    private final Controller previousController = Controller.getCurrentController();
    public final ModeController mode = mock(ModeController.class);
    private final MapController mapController = mock(MapController.class);
    final MapModel map = new MapModel(null, null, mapController) {
        @Override
        public boolean isUndoActionRunning() {
            final IUndoHandler undo = getExtension(IUndoHandler.class);
            return undo != null && undo.isUndoActionRunning();
        }
    };
    final NodeModel root = new NodeModel(map);
    final NodeModel selected = new NodeModel(map);
    final IMapSelection selection = mock(IMapSelection.class);
    final MapStyleModel mapStyles;
    final LogicalStyleController logicalStyles;
    final EdgeController edges;
    private final Map<IStyle, NodeModel> styleNodes = new LinkedHashMap<>();

    public StylePreviewTestFixture() {
        final Controller controller = mock(Controller.class);
        Controller.setCurrentController(controller);
        try {
            final ResourceController resources = mock(ResourceController.class);
            SVGIconTestSupport.configureIconProperties(resources);
            final ResourceBundles bundles = mock(ResourceBundles.class);
            final IMapViewManager mapViews = mock(IMapViewManager.class);
            when(controller.getMapViewManager()).thenReturn(mapViews);
            when(controller.getModeController()).thenReturn(mode);
            when(controller.getMap()).thenReturn(map);
            when(controller.getSelection()).thenReturn(selection);
            when(controller.getResourceController()).thenReturn(resources);
            when(resources.getResources()).thenReturn(bundles);
            when(resources.getResource("/fonts/icons.ttf")).thenReturn(getClass().getResource("/fonts/icons.ttf"));
            when(resources.getResource(startsWith("/images/styleAssignment"))).thenAnswer(
                call -> getClass().getResource(call.getArgument(0)));
            for (String file : new String[] {"edit_details.svg", "showAttributes.svg", "knotes.svg"}) {
                final String path = "/images/" + file;
                when(resources.getResource(path)).thenReturn(getClass().getResource(path));
            }
            when(resources.getBooleanProperty("minimizeOtherStylesWhenExpanding")).thenReturn(true);
            final String assignAndRemoveIcon = "/images/stylePaneAssignAndRemove.svg";
            when(resources.getResource(assignAndRemoveIcon)).thenReturn(getClass().getResource(assignAndRemoveIcon));
            when(resources.getIconResource(assignAndRemoveIcon + ResourceController.USE_ACCENT_COLOR_QUERY)).thenCallRealMethod();
            when(resources.getAcceleratorManager()).thenReturn(mock(ActionAcceleratorManager.class));
            when(bundles.getResourceString(anyString())).thenAnswer(call -> call.getArgument(0));
            when(resources.getProperty("defaultfont")).thenReturn(Font.SANS_SERIF);
            when(resources.getProperty(CloudController.RESOURCES_CLOUD_COLOR)).thenReturn("#ffffff");
            when(resources.getIntProperty("defaultfontsize", 10)).thenReturn(12);
            when(mode.getMapController()).thenReturn(mapController);
            final IUserInputListenerFactory inputListeners = mock(IUserInputListenerFactory.class);
            when(mode.getUserInputListenerFactory()).thenReturn(inputListeners);
            when(inputListeners.getNodePopupMenu()).thenReturn(new JPopupMenu());
            when(mapController.getReadManager()).thenReturn(new ReadManager());
            when(mapController.getWriteManager()).thenReturn(new WriteManager());
            map.setRoot(root);
            map.setIconRegistry(mock(IconRegistry.class));
            selected.setParent(root);
            mapStyles = mock(MapStyleModel.class);
            map.addExtension(MapStyleModel.class, mapStyles);
            when(selection.getSelected()).thenReturn(selected);
            when(mapStyles.getConditionalStyleModel()).thenReturn(new ConditionalStyleModel());
            when(mapStyles.getStyleNode(any(IStyle.class))).thenAnswer(call -> {
                final IStyle style = call.getArgument(0);
                return style instanceof StyleNode ? ((StyleNode) style).getNode() : styleNodes.get(style);
            });
            when(mapStyles.getStyleNodeSafe(any(IStyle.class))).thenAnswer(call -> styleNodes.get(call.getArgument(0)));
            when(mapStyles.getNodeStyles()).thenAnswer(call -> new ArrayList<>(styleNodes.keySet()));
            when(mapStyles.getStyleMap()).thenReturn(map);
            when(mapStyles.getStyleNodeGroup(map, MapStyleModel.STYLES_USER_DEFINED)).thenReturn(root);
            when(mapStyles.getStyleNodeGroup(map, MapStyleModel.STYLES_AUTOMATIC_LAYOUT)).thenReturn(root);
            final MapStyle mapStyle = mock(MapStyle.class);
            when(mode.getExtension(MapStyle.class)).thenReturn(mapStyle);
            when(mapStyle.getBackground(map)).thenReturn(Color.WHITE);
            logicalStyles = new LogicalStyleController(mode);
            when(mode.getExtension(LogicalStyleController.class)).thenReturn(logicalStyles);
            final NodeStyleController nodeStyles = new NodeStyleController(mode);
            when(mode.getExtension(NodeStyleController.class)).thenReturn(nodeStyles);
            final CloudController clouds = new CloudController(mode);
            when(mode.getExtension(CloudController.class)).thenReturn(clouds);
            edges = new EdgeController(mode);
            when(mode.getExtension(EdgeController.class)).thenReturn(edges);
        }
        catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    public IStyle addStyle(String name) {
        final IStyle style = new StyleString(name);
        addStyle(style);
        return style;
    }

    NodeModel addStyle(IStyle style) {
        final NodeModel definition = new NodeModel(map);
        styleNodes.put(style, definition);
        return definition;
    }

    public NodeModel definition(IStyle style) {
        return styleNodes.get(style);
    }

    @Override
    public void close() {
        Controller.setCurrentController(previousController);
    }
}
