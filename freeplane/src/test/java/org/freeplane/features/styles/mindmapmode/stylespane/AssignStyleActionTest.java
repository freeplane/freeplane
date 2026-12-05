package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.io.ReadManager;
import org.freeplane.core.io.WriteManager;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.edge.mindmapmode.MEdgeController;
import org.freeplane.features.layout.LayoutController;
import org.freeplane.features.map.INodeChangeListener;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.NodeChangeEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodelocation.LocationModel;
import org.freeplane.features.nodelocation.mindmapmode.MLocationController;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.mindmapmode.AssignStyleAction;
import org.freeplane.features.styles.mindmapmode.MLogicalStyleController;
import org.junit.Test;

public class AssignStyleActionTest {
    @Test
    public void assigningThroughTheStyleMenuClearsOnlyDefinedEdgeValues() {
        try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
            initializeAssignment(fixture);
            final IStyle colorStyle = fixture.addStyle("Edge color");
            EdgeModel.createEdgeModel(fixture.definition(colorStyle)).setColor(Color.BLUE);
            final IStyle lineTypeStyle = fixture.addStyle("Edge line type");
            EdgeModel.createEdgeModel(fixture.definition(lineTypeStyle)).setDash(Dash.DASHES);
            final EdgeModel local = EdgeModel.createEdgeModel(fixture.selected);
            local.setColor(Color.RED);
            local.setDash(Dash.CLOSE_DOTS);

            assign(colorStyle);
            final EdgeModel remaining = EdgeModel.getModel(fixture.selected);
            assertThat(remaining).isNotNull();
            assertThat(remaining.getColor()).isNull();
            assertThat(remaining.getDash()).isEqualTo(Dash.CLOSE_DOTS);

            remaining.setColor(Color.GREEN);
            assign(lineTypeStyle);
            assertThat(EdgeModel.getModel(fixture.selected).getDash()).isNull();
            assertThat(EdgeModel.getModel(fixture.selected).getColor()).isEqualTo(Color.GREEN);
        }
    }

    @Test
    public void assigningThroughTheStyleMenuClearsEachDefinedChildGap() {
        try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
            initializeAssignment(fixture);
            final IStyle horizontal = fixture.addStyle("Horizontal child gap");
            LocationModel.createLocationModel(fixture.definition(horizontal)).setBaseHGap(pt(20));
            final IStyle vertical = fixture.addStyle("Vertical child gap");
            LocationModel.createLocationModel(fixture.definition(vertical)).setVGap(pt(25));
            final LocationModel local = LocationModel.createLocationModel(fixture.selected);
            final Quantity<LengthUnit> horizontalGap = pt(31);
            final Quantity<LengthUnit> verticalGap = pt(42);
            local.setBaseHGap(horizontalGap);
            local.setVGap(verticalGap);

            assign(horizontal);
            assertThat(local.getBaseHGap()).isSameAs(LocationModel.DEFAULT_HGAP);
            assertThat(local.getVGap()).isSameAs(verticalGap);

            local.setBaseHGap(horizontalGap);
            assign(vertical);
            assertThat(local.getVGap()).isSameAs(LocationModel.DEFAULT_VGAP);
            assertThat(local.getBaseHGap()).isSameAs(horizontalGap);
        }
    }

    private static void assign(IStyle style) {
        final AssignStyleAction action = new AssignStyleAction(style);
        action.actionPerformed(new ActionEvent(action, ActionEvent.ACTION_PERFORMED, ""));
    }

    private static Quantity<LengthUnit> pt(int value) {
        return new Quantity<>(value, LengthUnit.pt);
    }

    private static void initializeAssignment(StylePreviewTestFixture fixture) {
        final MapController maps = fixture.mode.getMapController();
        final ReadManager readManager = mock(ReadManager.class);
        final WriteManager writeManager = mock(WriteManager.class);
        when(maps.getReadManager()).thenReturn(readManager);
        when(maps.getWriteManager()).thenReturn(writeManager);
        final ModeController copierMode = new ModeController(Controller.getCurrentController());
        copierMode.setMapController(maps);
        final List<INodeChangeListener> uiListeners = new ArrayList<>();
        doAnswer(call -> {
            uiListeners.add(call.getArgument(0));
            return null;
        }).when(maps).addUINodeChangeListener(any());
        doAnswer(call -> {
            final NodeChangeEvent event = new NodeChangeEvent(call.getArgument(0), call.getArgument(1),
                call.getArgument(2), call.getArgument(3), true, true);
            uiListeners.forEach(listener -> listener.nodeChanged(event));
            return null;
        }).when(maps).nodeChanged(any(NodeModel.class), any(), any(), any());
        when(maps.getSelectedNodes()).thenReturn(Collections.singletonList(fixture.selected));
        when(fixture.mode.getModeName()).thenReturn("MindMap");
        doAnswer(call -> {
            copierMode.registerExtensionCopier(call.getArgument(0));
            return null;
        }).when(fixture.mode).registerExtensionCopier(any());
        doAnswer(call -> {
            copierMode.undoableRemoveExtensions(call.getArgument(0), call.getArgument(1), call.getArgument(2));
            return null;
        }).when(fixture.mode).undoableRemoveExtensions(any(), any(), any());
        doAnswer(call -> {
            copierMode.execute(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(fixture.mode).execute(any(), eq(fixture.map));
        final MLogicalStyleController logicalStyles = new MLogicalStyleController(fixture.mode);
        when(fixture.mode.getExtension(LogicalStyleController.class)).thenReturn(logicalStyles);
        final LayoutController layout = new LayoutController();
        when(fixture.mode.getExtension(LayoutController.class)).thenReturn(layout);
        logicalStyles.initM();
        new MEdgeController(fixture.mode);
        new MLocationController();
    }
}
