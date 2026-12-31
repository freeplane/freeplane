package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.freeplane.api.ChildNodesLayout;
import org.freeplane.core.undo.IActor;
import org.freeplane.core.undo.UndoHandler;
import org.freeplane.features.filter.Filter;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeDeletionEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.MapViewLayout;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class MapViewAncestorFoldingTest extends MapViewTitleTestSupport {
    private MapModel map;
    private MapView view;
    private UndoHandler uut;
    private NodeModel branchA;
    private NodeModel branchB;
    private NodeModel parent;
    private NodeModel third;
    private NodeModel descendant;
    private NodeModel sibling;

    @Before
    public void showMap() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NodeStyleController styles = mock(NodeStyleController.class);
            when(mode.getExtension(NodeStyleController.class)).thenReturn(styles);
            when(styles.getShape(any(), any())).thenReturn(NodeStyleShape.fork);
            LayoutController layout = mock(LayoutController.class);
            when(mode.getExtension(LayoutController.class)).thenReturn(layout);
            when(layout.getEffectiveChildNodesLayout(any())).thenReturn(ChildNodesLayout.AUTO);
            when(mapController.isFolded(any(NodeModel.class)))
                    .thenAnswer(call -> call.<NodeModel>getArgument(0).isFolded());

            map = newMap();
            branchA = child(map.getRootNode(), "A");
            branchB = child(branchA, "B");
            sibling = child(branchA, "sibling of B");
            child(sibling, "child");
            parent = child(branchB, "P");
            child(parent, "c1");
            child(parent, "c2");
            third = child(parent, "c3");
            child(parent, "c4");
            descendant = child(third, "descendant");
            child(descendant, "leaf");

            view = openView();
            when(viewManager.getMapViewComponent()).thenReturn(view);
            when(controller.getMap()).thenReturn(map);
            when(controller.getSelection()).thenReturn(view.getMapSelection());
            doAnswer(call -> {
                view.usePreviousViewRoot();
                return null;
            }).when(viewManager).usePreviousViewRoot();
            uut = new UndoHandler(map);
        });
    }

    @After
    public void finishSelectionChanges() throws Exception {
        if (view != null)
            SwingUtilities.invokeAndWait(view::fireSelectionChanged);
    }

    @Test
    public void undoUnfoldingRestoresTheParentSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            unfoldParent(map.getRootNode());
            jumpIn(third);

            uut.undo();

            assertParentFoldedUnder(map.getRootNode());
            uut.redo();
            assertThat(parent.isFolded()).isFalse();
            assertChildrenInOrder();
        });
    }

    @Test
    public void rollbackRestoresTheParentSelectionLikeUndo() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            jumpIn(branchB);
            uut.startTransaction();
            unfoldParent(branchB);
            jumpIn(third);

            uut.rollback();

            assertParentFoldedUnder(branchB);
            assertThat(uut.canUndo()).isFalse();
        });
    }

    @Test
    public void undoCanSelectThePreviousViewRoot() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            unfoldParent(parent);
            jumpIn(parent);
            jumpIn(third);

            uut.undo();

            assertThat(view.getRoot().getNode()).isSameAs(parent);
            assertThat(view.getSelected()).isSameAs(view.getRoot());
            assertThat(parent.isFolded()).isTrue();
            assertChildrenInOrder();
            view.usePreviousViewRoot();
            assertParentFoldedUnder(map.getRootNode());
            assertThat(view.getNodeView(branchB).getChildrenViews()).containsExactly(view.getNodeView(parent));
        });
    }

    @Test
    public void jumpOutShowsTheFormerRootOnceUnderItsParent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (NodeModel child : parent.getChildren()) {
                jumpIn(child);
                NodeView formerRoot = view.getRoot();
                parent.setFolded(true);

                assertThat(view.getNodeView(parent).isFolded()).isFalse();
                view.usePreviousViewRoot();

                assertThat(view.getRoot().getNode()).isSameAs(map.getRootNode());
                assertThat(formerRoot.getParentView()).isSameAs(view.getNodeView(parent));
                assertChildrenInOrder();
                parent.setFolded(false);
            }
        });
    }

    @Test
    public void nestedJumpOutPreservesThePathThroughAHigherAncestor() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            jumpIn(branchA);
            jumpIn(third);
            branchB.setFolded(true);

            view.usePreviousViewRoot();

            assertThat(view.getRoot().getNode()).isSameAs(branchA);
            assertThat(view.getNodeView(branchB).isFolded()).isFalse();
            assertChildrenInOrder();
            view.usePreviousViewRoot();
            assertThat(view.getRoot().getNode()).isSameAs(map.getRootNode());
            assertChildrenInOrder();
        });
    }

    @Test
    public void foldingProtectionIsLocalToTheView() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MapView other = openView();
            jumpIn(third);

            parent.setFolded(true);
            other.getNodeView(parent).setFolded(true);
            view.getNodeView(sibling).setFolded(true);

            assertThat(parent.isFolded()).isTrue();
            assertThat(view.getNodeView(parent).isFolded()).isFalse();
            assertThat(other.getNodeView(parent).isFolded()).isTrue();
            assertThat(other.getNodeView(parent).getChildrenViews()).isEmpty();
            assertThat(view.getNodeView(sibling).isFolded()).isTrue();
        });
    }

    @Test
    public void jumpOutWorksAfterUndoAndRedoOfAnAncestorFold() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            jumpIn(third);
            edit(() -> parent.setFolded(true), () -> parent.setFolded(false));
            assertAncestorOpen(true);

            uut.undo();
            assertAncestorOpen(false);
            uut.redo();
            assertAncestorOpen(true);

            view.usePreviousViewRoot();
            assertChildrenInOrder();
            assertThat(parent.isFolded()).isTrue();
        });
    }

    @Test
    public void onlyAncestorsOfTheViewRootResistFolding() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            jumpIn(third);
            edit(() -> {
                parent.setFolded(true);
                descendant.setFolded(true);
            }, () -> {
                descendant.setFolded(false);
                parent.setFolded(false);
            });
            assertMixedFolding(true);

            uut.undo();
            assertMixedFolding(false);
            uut.redo();
            assertMixedFolding(true);
        });
    }

    @Test
    public void undoAndRedoAfterJumpOutKeepTheBroaderView() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            jumpIn(branchB);
            select(third);
            edit(() -> third.setText("edited"), () -> third.setText("c3"));
            view.usePreviousViewRoot();
            select(sibling);

            uut.undo();
            assertBroaderView();
            select(sibling);
            uut.redo();
            assertBroaderView();
        });
    }

    @Test
    public void undoDeletionFindsTheNearestViewAfterRestoringTheNode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NodeModel deleted = child(branchB, "deleted");
            int index = deleted.getIndex();
            NodeView branch = view.getNodeView(branchB);
            branch.onNodeInserted(branchB, deleted, index);
            jumpIn(branchA);
            select(deleted);
            List<NodeModel> rootsAtDeletion = new ArrayList<>();
            edit(() -> {
                rootsAtDeletion.add(view.getRoot().getNode());
                assertThat(view.getSelected().getNode()).isSameAs(deleted);
                select(parent);
                branchB.remove(index);
                branch.onNodeDeleted(new NodeDeletionEvent(branchB, deleted, index));
            }, () -> {
                assertThat(view.getRoot().getNode()).isSameAs(parent);
                branchB.insert(deleted, index);
                branch.onNodeInserted(branchB, deleted, index);
            });
            jumpIn(branchB);
            jumpIn(parent);

            uut.undo();

            assertThat(view.getRoot().getNode()).isSameAs(branchB);
            assertThat(view.getSelected().getNode()).isSameAs(deleted);
            assertThat(view.getRootsHistoryNodeIds()).containsExactly(branchA.getID());
            jumpIn(parent);
            uut.redo();
            assertThat(rootsAtDeletion).containsExactly(branchA, branchB);
            assertThat(deleted.getParentNode()).isNull();
            assertThat(view.getRootsHistoryNodeIds()).containsExactly(branchA.getID());
        });
    }

    @Test
    public void redoStopsAtTheNearestViewBeforeReplayingTheEdit() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            jumpIn(branchA);
            jumpIn(branchB);
            select(parent);
            edit(() -> {
                assertThat(view.getRoot().getNode()).isSameAs(branchB);
                assertThat(view.getSelected().getNode()).isSameAs(parent);
                parent.setText("edited");
            }, () -> parent.setText("P"));
            uut.undo();
            jumpIn(third);

            uut.redo();

            assertThat(parent.getText()).isEqualTo("edited");
            assertThat(view.getRootsHistoryNodeIds()).containsExactly(branchA.getID());
        });
    }

    @Test
    public void undoStopsAtTheNearestViewContainingTheSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<NodeModel> rootsDuringUndo = new ArrayList<>();
            jumpIn(branchA);
            view.replaceSelection(new NodeView[] {view.getNodeView(parent), view.getNodeView(sibling)});
            edit(() -> parent.setText("first"), () -> {
                rootsDuringUndo.add(view.getRoot().getNode());
                parent.setText("P");
            });
            jumpIn(branchB);
            select(parent);
            edit(() -> parent.setText("second"), () -> {
                rootsDuringUndo.add(view.getRoot().getNode());
                parent.setText("first");
            });
            jumpIn(third);

            uut.undo();
            assertThat(view.getRoot().getNode()).isSameAs(branchB);
            assertThat(view.getSelected().getNode()).isSameAs(parent);
            assertThat(view.getRootsHistoryNodeIds()).containsExactly(branchA.getID());
            jumpIn(third);
            uut.undo();

            assertThat(rootsDuringUndo).containsExactly(branchB, branchA);
            assertThat(view.getRoot().getNode()).isSameAs(branchA);
            assertThat(view.getOrderedSelectedNodes()).containsExactly(parent, sibling);
        });
    }

    private void unfoldParent(NodeModel expectedRootBeforeFold) {
        select(parent);
        parent.setFolded(true);
        edit(() -> parent.setFolded(false), () -> {
            assertThat(view.getRoot().getNode()).isSameAs(expectedRootBeforeFold);
            parent.setFolded(true);
        });
    }

    private void assertParentFoldedUnder(NodeModel root) {
        assertThat(view.getRoot().getNode()).isSameAs(root);
        assertThat(view.getSelected().getNode()).isSameAs(parent);
        assertThat(parent.isFolded()).isTrue();
        assertThat(view.getNodeView(parent).isFolded()).isTrue();
        assertThat(view.getNodeView(parent).getChildrenViews()).isEmpty();
    }

    private void assertAncestorOpen(boolean isFoldedInModel) {
        assertThat(parent.isFolded()).isEqualTo(isFoldedInModel);
        assertThat(view.getRoot().getNode()).isSameAs(third);
        assertThat(view.getNodeView(parent).isFolded()).isFalse();
    }

    private void assertMixedFolding(boolean isFoldedInModel) {
        assertAncestorOpen(isFoldedInModel);
        assertThat(descendant.isFolded()).isEqualTo(isFoldedInModel);
        assertThat(view.getNodeView(descendant).isFolded()).isEqualTo(isFoldedInModel);
    }

    private void assertChildrenInOrder() {
        NodeView parentView = view.getNodeView(parent);
        assertThat(SwingUtilities.isDescendingFrom(parentView, view.getRoot())).isTrue();
        assertThat(parentView.isFolded()).isFalse();
        assertThat(parentView.getChildrenViews()).extracting(NodeView::getNode)
                .containsExactlyElementsOf(parent.getChildren());
        assertThat(view.getNodeView(third).getChildrenViews()).extracting(NodeView::getNode)
                .containsExactly(descendant);
    }

    private void assertBroaderView() {
        assertThat(view.getRoot().getNode()).isSameAs(map.getRootNode());
        assertThat(view.getSelected().getNode()).isSameAs(third);
        assertThat(view.getRootsHistoryNodeIds()).isEmpty();
    }

    private void edit(Runnable apply, Runnable reverse) {
        IActor actor = new IActor() {
            public String getDescription() {
                return "Edit";
            }

            public void act() {
                apply.run();
            }

            public void undo() {
                reverse.run();
            }
        };
        uut.forceNewTransaction();
        uut.addActor(actor);
        actor.act();
    }

    private void jumpIn(NodeModel node) {
        select(node);
        view.setRootNode(node);
    }

    private void select(NodeModel node) {
        view.selectAsTheOnlyOneSelected(view.getNodeView(node), false);
    }

    private NodeModel child(NodeModel parent, String name) {
        NodeModel child = new NodeModel(name, map);
        parent.insert(child);
        child.createID();
        return child;
    }

    private MapView openView() {
        MapView result = new MapView(map, mode) {
            @Override
            public void setMap(MapModel ignored) {
            }
        };
        result.initializeForTest(MapViewLayout.MAP, -1);
        result.getMapSelection().setFilter(Filter.createTransparentFilter());
        NodeView root = new FoldingNodeView(map.getRootNode(), result);
        result.attachRootViewForTest(root);
        root.addChildViews();
        new JViewport().setView(result);
        result.selectAsTheOnlyOneSelected(root, false);
        return result;
    }

    private static class FoldingNodeView extends NodeView {
        FoldingNodeView(NodeModel node, MapView view) {
            super(node, view);
            setMainView(new MainView());
            node.addViewer(this);
        }

        @Override
        NodeView addChildView(NodeModel node, int index) {
            NodeView child = new FoldingNodeView(node, getMap());
            add(child, getMap().calculateComponentIndex(this, index));
            child.addChildViews();
            return child;
        }

        @Override
        void updateIcons() {
        }
    }
}
