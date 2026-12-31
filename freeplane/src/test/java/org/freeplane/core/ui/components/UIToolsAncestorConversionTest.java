package org.freeplane.core.ui.components;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;

import org.junit.Before;
import org.junit.Test;

public class UIToolsAncestorConversionTest {
    private final Container ancestor = new Container();
    private final Container child = new Container();

    @Before
    public void nestChildBelowAncestor() {
        Container parent = new Container();
        ancestor.add(parent);
        parent.add(child);
        ancestor.setLocation(100, 200);
        parent.setLocation(20, -8);
        child.setLocation(-3, 10);
    }

    @Test
    public void convertsNestedPointToAncestor() {
        Point point = new Point(2, 4);

        assertThat(UITools.convertPointToAncestor(child, point, ancestor)).isTrue();
        assertThat(point).isEqualTo(new Point(19, 6));
    }

    @Test
    public void convertsRectangleWithoutChangingItsSize() {
        Rectangle bounds = new Rectangle(2, 4, 30, 40);

        assertThat(UITools.convertRectangleToAncestor(child, bounds, ancestor)).isTrue();
        assertThat(bounds).isEqualTo(new Rectangle(19, 6, 30, 40));
    }

    @Test
    public void leavesPointUnchangedWhenAncestorIsMissing() {
        Point point = new Point(2, 4);

        assertThat(UITools.convertPointToAncestor(child, point, new Container())).isFalse();
        assertThat(point).isEqualTo(new Point(2, 4));
    }

    @Test
    public void leavesRectangleUnchangedWhenAncestorIsMissing() {
        Rectangle bounds = new Rectangle(2, 4, 30, 40);

        assertThat(UITools.convertRectangleToAncestor(child, bounds, new Container())).isFalse();
        assertThat(bounds).isEqualTo(new Rectangle(2, 4, 30, 40));
    }

    @Test
    public void acceptsTheSourceAsItsOwnDestination() {
        Point point = new Point(2, 4);

        assertThat(UITools.convertPointToAncestor(child, point, child)).isTrue();
        assertThat(point).isEqualTo(new Point(2, 4));
    }
}
