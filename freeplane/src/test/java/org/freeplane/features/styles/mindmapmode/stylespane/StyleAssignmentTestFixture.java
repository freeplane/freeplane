package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

import javax.swing.SwingUtilities;

import org.freeplane.core.io.ReadManager;
import org.freeplane.core.io.WriteManager;
import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.core.undo.IActor;
import org.freeplane.core.undo.IUndoHandler;
import org.freeplane.core.undo.UndoHandler;
import org.freeplane.features.edge.EdgeController;
import org.freeplane.features.edge.mindmapmode.MEdgeController;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.INodeChangeListener;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeChangeEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodelocation.mindmapmode.MLocationController;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.mindmapmode.MNodeStyleController;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.mindmapmode.MLogicalStyleController;
import org.freeplane.features.ui.ViewController;

public final class StyleAssignmentTestFixture extends StylePreviewTestFixture {
    final UndoHandler undo = new UndoHandler(map);
    private final MapController maps = mode.getMapController();

    private final UIScaler scaler;

    public StyleAssignmentTestFixture() {
        this(null);
    }

    StyleAssignmentTestFixture(UIScaler scaler) {
        this.scaler = scaler;
        final Controller controller = Controller.getCurrentController();
        final ViewController view = mock(ViewController.class);
        when(controller.getViewController()).thenReturn(view);
        when(view.isDispatchThread()).thenAnswer(call -> SwingUtilities.isEventDispatchThread());
        doAnswer(call -> {
            SwingUtilities.invokeLater(call.getArgument(0));
            return null;
        }).when(view).invokeLater(any(Runnable.class));
        final ReadManager readManager = mock(ReadManager.class);
        final WriteManager writeManager = mock(WriteManager.class);
        when(maps.getReadManager()).thenReturn(readManager);
        when(maps.getWriteManager()).thenReturn(writeManager);
        final ModeController copierMode = new ModeController(controller) {
            @Override
            public void execute(IActor actor, MapModel map) {
                if (!undo.isUndoActionRunning())
                    undo.addActor(actor);
                actor.act();
            }
        };
        copierMode.setMapController(maps);
        map.addExtension(IUndoHandler.class, undo);
        final List<INodeChangeListener> nodeListeners = new ArrayList<>();
        doAnswer(call -> {
            nodeListeners.add(call.getArgument(0));
            return null;
        }).when(maps).addNodeChangeListener(any());
        doAnswer(call -> {
            nodeListeners.add(call.getArgument(0));
            return null;
        }).when(maps).addUINodeChangeListener(any());
        doAnswer(call -> {
            final NodeChangeEvent event = new NodeChangeEvent(call.getArgument(0), call.getArgument(1),
                call.getArgument(2), call.getArgument(3), true, true);
            nodeListeners.forEach(listener -> listener.nodeChanged(event));
            return null;
        }).when(maps).nodeChanged(any(NodeModel.class), any(), any(), any());
        select(selected);
        when(mode.getModeName()).thenReturn("MindMap");
        doAnswer(call -> {
            copierMode.registerExtensionCopier(call.getArgument(0));
            return null;
        }).when(mode).registerExtensionCopier(any());
        doAnswer(call -> {
            copierMode.undoableRemoveExtensions(call.getArgument(0), call.getArgument(1), call.getArgument(2));
            return null;
        }).when(mode).undoableRemoveExtensions(any(), any(), any());
        doAnswer(call -> {
            copierMode.execute(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(mode).execute(any(), any());
        final MLogicalStyleController assignment = new MLogicalStyleController(mode);
        when(mode.getExtension(LogicalStyleController.class)).thenReturn(assignment);
        final LayoutController layout = new LayoutController();
        when(mode.getExtension(LayoutController.class)).thenReturn(layout);
        assignment.initM();
        final MEdgeController edgeController = new MEdgeController(mode);
        when(mode.getExtension(EdgeController.class)).thenReturn(edgeController);
        new MLocationController();
        final MNodeStyleController nodeStyles = new MNodeStyleController(mode);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(nodeStyles);
    }

    public void select(NodeModel... nodes) {
        final List<NodeModel> selection = Arrays.asList(nodes);
        when(this.selection.getSelected()).thenReturn(selection.isEmpty() ? null : selection.get(0));
        when(this.selection.getOrderedSelection()).thenReturn(selection);
        when(this.selection.getSelection()).thenReturn(new LinkedHashSet<>(selection));
        when(maps.getSelectedNodes()).thenReturn(selection);
    }

    public StylesPanel openStylesPanel() {
        final StylesPanel panel = scaler == null ? new StylesPanel(mode) : new StylesPanel(mode, scaler);
        panel.showingChanged(true);
        maps.addUINodeChangeListener(panel);
        return panel;
    }
}
