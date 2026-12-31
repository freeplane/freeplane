package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.awt.Container;
import java.util.List;
import java.util.stream.Collectors;

import org.freeplane.api.ChildNodesLayout;
import org.freeplane.features.filter.Filter;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.MapViewLayout;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class MapViewFoldedRootParentTest extends MapViewTitleTestSupport {
    private MockedStatic<NodeViewFactory> factories;
    private MapView view;
    private NodeModel mapRoot;
    private NodeModel grandparent;
    private NodeModel parent;

    @Before
    public void showMap() throws Exception {
        NodeViewFactory factory = spy(NodeViewFactory.getInstance());
        doAnswer(call -> createNodeView(call.getArgument(0), call.getArgument(1), call.getArgument(2), call.getArgument(3)))
                .when(factory).newNodeView(any(), any(), any(), anyInt());
        factories = mockStatic(NodeViewFactory.class);
        factories.when(NodeViewFactory::getInstance).thenReturn(factory);

        NodeStyleController nodeStyles = mock(NodeStyleController.class);
        when(nodeStyles.getShape(any(), any())).thenReturn(NodeStyleShape.fork);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(nodeStyles);
        LayoutController layouts = mock(LayoutController.class);
        when(layouts.getEffectiveChildNodesLayout(any())).thenReturn(ChildNodesLayout.AUTO);
        when(mode.getExtension(LayoutController.class)).thenReturn(layouts);

        MapModel map = newMap();
        mapRoot = map.getRootNode();
        grandparent = child(mapRoot, "grandparent");
        parent = child(grandparent, "parent");
        child(parent, "first");
        child(parent, "second");
        child(parent, "third");

        view = newView(map, "view");
        field(view, "filter", mock(Filter.class));
        view.initializeForTest(MapViewLayout.MAP, -1);
        view.attachRootViewForTest(createNodeView(mapRoot, view, null, 0));
    }

    @After
    public void closeFactory() {
        factories.close();
    }

    @Test
    public void showsMapRootAfterParentOfViewRootWasFolded() {
        changeViewRoot(view, parent.getChildAt(2));

        view.getNodeView(parent).setFolded(true);
        view.restoreRootNode();

        assertMapRootIsShown();
        assertThat(childrenShownBelow(parent)).isEmpty();
        assertThat(parent.getChildAt(2).getViewers()).isEmpty();
    }

    @Test
    public void showsMapRootAfterAncestorOfViewRootWasFolded() {
        changeViewRoot(view, parent.getChildAt(2));

        view.getNodeView(grandparent).setFolded(true);
        view.restoreRootNode();

        assertMapRootIsShown();
        assertThat(childrenShownBelow(grandparent)).isEmpty();
        assertThat(parent.getChildAt(2).getViewers()).isEmpty();
    }

    @Test
    public void showsEachChildOnceWhenParentIsUnfoldedAfterLeavingViewRoot() {
        changeViewRoot(view, parent.getChildAt(1));

        view.getNodeView(parent).setFolded(true);
        view.restoreRootNode();
        view.getNodeView(parent).setFolded(false);

        assertThat(childrenShownBelow(parent)).isEqualTo(parent.getChildren());
    }

    @Test
    public void showsEachChildOnceWhenParentIsUnfoldedBeforeLeavingViewRoot() {
        changeViewRoot(view, parent.getChildAt(1));

        view.getNodeView(parent).setFolded(true);
        view.getNodeView(parent).setFolded(false);
        view.restoreRootNode();

        assertMapRootIsShown();
        assertThat(childrenShownBelow(parent)).isEqualTo(parent.getChildren());
    }

    @Test
    public void returnsViewRootToItsUnfoldedParent() {
        changeViewRoot(view, parent.getChildAt(1));

        view.restoreRootNode();

        assertMapRootIsShown();
        assertThat(childrenShownBelow(parent)).isEqualTo(parent.getChildren());
    }

    private void assertMapRootIsShown() {
        assertThat(view.getRoot().getNode()).isSameAs(mapRoot);
        assertThat(view.getComponents()).containsOnlyOnce(view.getRoot());
    }

    private List<NodeModel> childrenShownBelow(NodeModel node) {
        return view.getNodeView(node).getChildrenViews().stream().map(NodeView::getNode).collect(Collectors.toList());
    }

    private static NodeModel child(NodeModel parent, String text) {
        NodeModel node = new NodeModel(text, parent.getMap());
        parent.insert(node, parent.getChildCount());
        return node;
    }

    private static NodeView createNodeView(NodeModel node, MapView mapView, Container parent, int index) {
        NodeView nodeView = new FoldableNodeView(node, mapView);
        if (parent != null)
            parent.add(nodeView, mapView.calculateComponentIndex(parent, index));
        node.addViewer(nodeView);
        for (int i = 0; i < node.getChildCount(); i++)
            createNodeView(node.getChildAt(i), mapView, nodeView, i);
        return nodeView;
    }

    private static class FoldableNodeView extends NodeView {
        FoldableNodeView(NodeModel viewedNode, MapView map) {
            super(viewedNode, map);
            setMainView(new MainView());
        }

        @Override
        void updateIcons() {
        }

        @Override
        void resetLayoutPropertiesRecursively() {
        }
    }
}
