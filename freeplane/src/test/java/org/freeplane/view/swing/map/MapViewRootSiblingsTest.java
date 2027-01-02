package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;

import java.awt.Container;
import java.util.List;
import java.util.stream.Collectors;

import org.freeplane.features.filter.Filter;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.MapViewLayout;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class MapViewRootSiblingsTest extends MapViewTitleTestSupport {
    private MockedStatic<NodeViewFactory> factories;
    private MapView view;
    private NodeModel parent;
    private NodeView parentView;

    @Before
    public void showMap() throws Exception {
        NodeViewFactory factory = spy(NodeViewFactory.getInstance());
        doAnswer(call -> createNodeView(call.getArgument(0), call.getArgument(1), call.getArgument(2), call.getArgument(3)))
                .when(factory).newNodeView(any(), any(), any(), anyInt());
        factories = mockStatic(NodeViewFactory.class);
        factories.when(NodeViewFactory::getInstance).thenReturn(factory);

        MapModel map = newMap();
        parent = child(map.getRootNode(), "parent");
        child(parent, "first");
        child(parent, "second");
        child(parent, "third");

        view = newView(map, "view");
        field(view, "filter", mock(Filter.class));
        view.initializeForTest(MapViewLayout.MAP, -1);
        view.attachRootViewForTest(createNodeView(map.getRootNode(), view, null, 0));
        parentView = view.getNodeView(parent);
    }

    @After
    public void closeFactory() {
        factories.close();
    }

    @Test
    public void keepsOneViewForEachChildWhenFirstChildIsViewRoot() {
        assertChildrenAreShownOnceAfterUpdateInside(0);
    }

    @Test
    public void keepsOneViewForEachChildWhenMiddleChildIsViewRoot() {
        assertChildrenAreShownOnceAfterUpdateInside(1);
    }

    @Test
    public void keepsOneViewForEachChildWhenLastChildIsViewRoot() {
        assertChildrenAreShownOnceAfterUpdateInside(2);
    }

    @Test
    public void addsMissingSiblingOfViewRoot() {
        view.getNodeView(parent.getChildAt(2)).remove();

        assertChildrenAreShownOnceAfterUpdateInside(1);
    }

    private void assertChildrenAreShownOnceAfterUpdateInside(int rootIndex) {
        changeViewRoot(view, parent.getChildAt(rootIndex));

        parentView.addChildViews();
        view.restoreRootNode();

        assertThat(childrenShownBelowParent()).isEqualTo(parent.getChildren());
    }

    private List<NodeModel> childrenShownBelowParent() {
        return parentView.getChildrenViews().stream().map(NodeView::getNode).collect(Collectors.toList());
    }

    private static NodeModel child(NodeModel parent, String text) {
        NodeModel node = new NodeModel(text, parent.getMap());
        parent.insert(node, parent.getChildCount());
        return node;
    }

    private static NodeView createNodeView(NodeModel node, MapView mapView, Container parent, int index) {
        NodeView nodeView = new TestNodeView(node, mapView);
        if (parent != null)
            parent.add(nodeView, mapView.calculateComponentIndex(parent, index));
        node.addViewer(nodeView);
        for (int i = 0; i < node.getChildCount(); i++)
            createNodeView(node.getChildAt(i), mapView, nodeView, i);
        return nodeView;
    }
}
