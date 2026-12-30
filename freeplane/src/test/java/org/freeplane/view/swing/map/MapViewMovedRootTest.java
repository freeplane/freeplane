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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.freeplane.api.ChildNodesLayout;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.INodeView;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeDeletionEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeMoveEvent;
import org.freeplane.features.styles.MapViewLayout;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class MapViewMovedRootTest extends MapViewTitleTestSupport {
    private MockedStatic<NodeViewFactory> factories;
    private MapModel map;
    private MapView view;
    private NodeModel oldParent;
    private NodeModel branch;
    private NodeModel viewRoot;
    private NodeModel newParent;
    private NodeView viewRootComponent;

    @Before
    public void jumpIntoNodeBelowBranch() throws Exception {
        NodeViewFactory factory = spy(NodeViewFactory.getInstance());
        doAnswer(call -> createNodeView(call.getArgument(0), call.getArgument(1), call.getArgument(2), call.getArgument(3)))
                .when(factory).newNodeView(any(), any(), any(), anyInt());
        factories = mockStatic(NodeViewFactory.class);
        factories.when(NodeViewFactory::getInstance).thenReturn(factory);

        map = newMap();
        oldParent = child(map.getRootNode(), "old parent");
        child(oldParent, "before");
        branch = child(oldParent, "branch");
        child(oldParent, "after");
        child(branch, "first");
        viewRoot = child(branch, "view root");
        child(branch, "last");
        child(viewRoot, "leaf");
        newParent = child(map.getRootNode(), "new parent");
        child(newParent, "existing");

        LayoutController layoutController = mock(LayoutController.class);
        when(layoutController.getEffectiveChildNodesLayout(any())).thenReturn(ChildNodesLayout.AUTO);
        when(mode.getExtension(LayoutController.class)).thenReturn(layoutController);

        view = newView(map, "view");
        installComponents();
        when(viewManager.getMapViewComponent()).thenReturn(view);
        changeViewRoot(view, viewRoot);
        viewRootComponent = view.getRoot();
    }

    @After
    public void closeFactory() {
        factories.close();
    }

    @Test
    public void keepsRootWhenItsAncestorIsMoved() {
        move(branch, newParent, 0);

        assertRootIsKeptBelow(branch);
        assertComponentsMatchModelAfterJumpOut();
    }

    @Test
    public void keepsRootWhenItIsMoved() {
        move(viewRoot, newParent, 1);

        assertRootIsKeptBelow(newParent);
        assertComponentsMatchModelAfterJumpOut();
    }

    @Test
    public void keepsRootWhenItIsReordered() {
        move(viewRoot, branch, 2);
        assertRootIsKeptBelow(branch);
        move(viewRoot, branch, 0);
        assertRootIsKeptBelow(branch);

        assertComponentsMatchModelAfterJumpOut();
    }

    @Test
    public void keepsRootWhenMovedBranchReturns() {
        move(branch, newParent, 1);
        move(branch, oldParent, 1);

        assertRootIsKeptBelow(branch);
        assertComponentsMatchModelAfterJumpOut();
    }

    @Test
    public void keepsRootWhenMovedBelowFoldedNode() throws Exception {
        NodeView newParentView = view.getNodeView(newParent);
        newParentView.getChildrenViews().forEach(NodeView::remove);
        field(newParentView, "isFolded", true);

        move(branch, newParent, 0);

        assertThat(view.getRoot()).isSameAs(viewRootComponent);
        assertThat(field(view, "currentRootParentView")).isNull();
        view.restoreRootNode();
        assertThat(view.getRoot().getNode()).isSameAs(map.getRootNode());
        assertThat(viewsOf(viewRoot)).isEmpty();
    }

    @Test
    public void updatesSiblingsAfterRootWasMoved() {
        move(viewRoot, newParent, 0);

        delete(branch.getChildAt(1));
        delete(newParent.getChildAt(1));

        assertRootIsKeptBelow(newParent);
        assertComponentsMatchModelAfterJumpOut();
    }

    @Test
    public void dropsJumpOutStepsThatNoLongerContainRoot() {
        view.restoreRootNode();
        changeViewRoot(view, oldParent);
        changeViewRoot(view, branch);
        changeViewRoot(view, viewRoot);
        assertThat(view.getRootsHistoryNodeIds()).containsExactly(oldParent.getID(), branch.getID());

        move(viewRoot, oldParent, 0);

        assertThat(view.getRootsHistoryNodeIds()).containsExactly(oldParent.getID());
    }

    @Test
    public void restoresMapRootWhenBranchOfRootIsDeleted() {
        delete(branch);

        assertThat(view.getRoot().getNode()).isSameAs(map.getRootNode());
        assertThat(viewsOf(viewRoot)).isEmpty();
        assertComponentsMatchModel(view.getRoot());
    }

    @Test
    public void restoresMapRootWhenRootIsDeleted() {
        delete(viewRoot);

        assertThat(view.getRoot().getNode()).isSameAs(map.getRootNode());
        assertThat(viewsOf(viewRoot)).isEmpty();
        assertComponentsMatchModel(view.getRoot());
    }

    private void installComponents() throws Exception {
        NodeView root = createNodeView(map.getRootNode(), view, view, 0);
        field(view, "mapRootView", root);
        field(view, "currentRootView", root);
        view.initializeForTest(MapViewLayout.MAP, -1);
    }

    private void assertRootIsKeptBelow(NodeModel parent) {
        assertThat(view.getRoot()).isSameAs(viewRootComponent);
        assertThat(viewRootComponent.getParent()).isSameAs(view);
        assertThat(viewsOf(viewRoot)).containsExactly(viewRootComponent);
        try {
            assertThat(field(view, "currentRootParentView")).isSameAs(view.getNodeView(parent));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private void assertComponentsMatchModelAfterJumpOut() {
        view.restoreRootNode();
        assertThat(view.getRoot().getNode()).isSameAs(map.getRootNode());
        assertComponentsMatchModel(view.getRoot());
    }

    private void assertComponentsMatchModel(NodeView nodeView) {
        assertThat(nodeView.getChildrenViews().stream().map(NodeView::getNode).collect(Collectors.toList()))
                .isEqualTo(nodeView.getNode().getChildren());
        nodeView.getChildrenViews().forEach(this::assertComponentsMatchModel);
    }

    private List<INodeView> viewsOf(NodeModel node) {
        return new ArrayList<>(node.getViewers());
    }

    private void move(NodeModel node, NodeModel target, int index) {
        NodeModel source = node.getParentNode();
        int oldIndex = source.getIndex(node);
        source.remove(oldIndex);
        target.insert(node, index);
        for (INodeView nodeView : viewsOf(source))
            nodeView.onNodeDeleted(new NodeDeletionEvent(source, node, oldIndex));
        for (INodeView nodeView : viewsOf(target))
            nodeView.onNodeInserted(target, node, index);
        view.onNodeMoved(new NodeMoveEvent(source, oldIndex, target, node, index));
    }

    private void delete(NodeModel node) {
        NodeModel parent = node.getParentNode();
        int index = parent.getIndex(node);
        parent.remove(index);
        for (INodeView nodeView : viewsOf(parent))
            nodeView.onNodeDeleted(new NodeDeletionEvent(parent, node, index));
    }

    private NodeModel child(NodeModel parent, String text) {
        NodeModel node = new NodeModel(text, map);
        parent.insert(node, parent.getChildCount());
        node.createID();
        return node;
    }

    private static NodeView createNodeView(NodeModel node, MapView mapView, Container parent, int index) {
        TestNodeView nodeView = new TestNodeView(node, mapView);
        if (parent != null)
            parent.add(nodeView, mapView.calculateComponentIndex(parent, index));
        node.addViewer(nodeView);
        for (int i = 0; i < node.getChildCount(); i++)
            createNodeView(node.getChildAt(i), mapView, nodeView, i);
        return nodeView;
    }
}
