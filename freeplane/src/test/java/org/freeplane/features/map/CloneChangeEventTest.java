package org.freeplane.features.map;

import static org.freeplane.features.map.NodeModel.CloneType.CONTENT;
import static org.freeplane.features.map.NodeModel.CloneType.TREE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.Before;
import org.junit.Test;

public class CloneChangeEventTest {
    private final NodeModel root = new NodeModel("root", null);
    private final NodeModel node = new NodeModel("node", null);
    private final INodeView view = mock(INodeView.class);

    @Before
    public void insertNode() {
        root.setClones(new SingleNodeList(root, TREE));
        root.setClones(new SingleNodeList(root, CONTENT));
        root.insert(node);
    }

    @Test
    public void movingNodeWithoutClonesDoesNotNotifyItsViews() {
        node.addViewer(view);

        root.remove(root.getIndex(node));
        root.insert(node);

        verify(view, never()).nodeChanged(any());
    }

    @Test
    public void removingOnlyCloneNotifiesViewsOfOriginal() {
        final NodeModel clone = node.cloneTree();
        root.insert(clone);
        node.addViewer(view);

        root.remove(root.getIndex(clone));

        verify(view, atLeastOnce()).nodeChanged(any());
    }
}
