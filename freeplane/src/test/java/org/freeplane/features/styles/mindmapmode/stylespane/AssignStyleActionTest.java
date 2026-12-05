package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.event.ActionEvent;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.nodelocation.LocationModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.mindmapmode.AssignStyleAction;
import org.junit.Test;

public class AssignStyleActionTest {
    @Test
    public void assigningThroughTheStyleMenuClearsOnlyDefinedEdgeValues() {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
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
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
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

}
