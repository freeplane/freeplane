package org.freeplane.core.undo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;

import org.freeplane.features.filter.Filter;
import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.view.swing.map.MapViewTitleTestSupport;
import org.junit.Before;
import org.junit.Test;

public class SelectionActorTest extends MapViewTitleTestSupport {
    private MapModel map;
    private NodeModel viewRoot;
    private IMapSelection current;

    @Before
    public void openBranch() {
        map = newMap();
        viewRoot = child(map.getRootNode());
        current = mock(IMapSelection.class);
        when(current.getSelectionRoot()).thenReturn(viewRoot);
        when(controller.getMap()).thenReturn(map);
        when(controller.getSelection()).thenReturn(current);
    }

    @Test
    public void selectionInsideTheViewKeepsItsRoot() {
        NodeModel descendant = child(viewRoot);
        SelectionActor uut = savedSelection(viewRoot, descendant);

        uut.prepareViewForSelection();
        uut.undo();
        uut.act();

        verify(viewManager, never()).usePreviousViewRoot();
        verify(current, times(2)).replaceSelection(new NodeModel[] {viewRoot, descendant});
    }

    @Test
    public void unavailableTargetsDoNotTriggerEarlyNavigation() {
        NodeModel missing = child(map.getRootNode());
        NodeModel branch = child(map.getRootNode());
        NodeModel detached = child(branch);
        NodeModel filtered = child(map.getRootNode());
        SelectionActor uut = savedSelection(missing, detached, filtered);
        map.unregistryNodes(missing);
        map.getRootNode().remove(map.getRootNode().getIndex(branch));
        Filter filter = mock(Filter.class);
        when(filter.isVisible(any(NodeModel.class))).thenReturn(true);
        when(filter.isVisible(filtered)).thenReturn(false);
        when(current.getFilter()).thenReturn(filter);

        uut.prepareViewForSelection();

        verify(viewManager, never()).usePreviousViewRoot();
        verify(current, never()).replaceSelection(any());
    }

    @Test
    public void missingViewSkipsSelectionRestoration() {
        SelectionActor uut = savedSelection(map.getRootNode());
        when(controller.getSelection()).thenReturn(null);

        uut.prepareViewForSelection();
        uut.undo();
        uut.act();

        verify(viewManager, never()).usePreviousViewRoot();
    }

    @Test
    public void inactiveMapDoesNotChangeTheCurrentView() {
        SelectionActor uut = savedSelection(map.getRootNode());
        when(controller.getMap()).thenReturn(newMap());

        uut.prepareViewForSelection();
        uut.undo();
        uut.act();

        verify(viewManager, never()).usePreviousViewRoot();
        verify(controller, never()).getSelection();
    }

    private SelectionActor savedSelection(NodeModel... nodes) {
        IMapSelection saved = mock(IMapSelection.class);
        when(saved.getSelected()).thenReturn(nodes[0]);
        when(saved.getOrderedSelection()).thenReturn(Arrays.asList(nodes));
        return SelectionActor.create(saved);
    }

    private NodeModel child(NodeModel parent) {
        NodeModel node = new NodeModel("child", map);
        parent.insert(node);
        return node;
    }
}
