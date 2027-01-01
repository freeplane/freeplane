package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;

import org.freeplane.view.swing.map.MainView.DragOverRelation;
import org.junit.Test;

public class DragOverRelationTest {
    @Test
    public void usesSameColorForChildrenOnBothSides() {
        assertThat(DragOverRelation.CHILD_BEFORE.getColor()).isEqualTo(DragOverRelation.CHILD_AFTER.getColor());
    }

    @Test
    public void usesDifferentColorsForChildAndSiblingPositions() {
        assertThat(new Object[] {
                DragOverRelation.CHILD_AFTER.getColor(),
                DragOverRelation.SIBLING_BEFORE.getColor(),
                DragOverRelation.SIBLING_AFTER.getColor(),
                DragOverRelation.TAG.getColor()
        }).doesNotHaveDuplicates();
    }
}
