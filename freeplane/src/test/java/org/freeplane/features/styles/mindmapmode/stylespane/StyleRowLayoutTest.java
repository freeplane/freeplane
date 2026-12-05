package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Point;

import org.freeplane.features.styles.mindmapmode.stylespane.StyleRowLayout.Target;
import org.junit.Test;

public class StyleRowLayoutTest {
	@Test
	public void placesMenuArrowAtRightEnd() {
		final StyleRowLayout layout = new StyleRowLayout(200, 24, 0);

		assertThat(layout.menu.x + layout.menu.width).isEqualTo(200 - StyleRowLayout.ROW_INSET);
	}

	@Test
	public void identifiesMenuArrowAndStyleByPosition() {
		final StyleRowLayout layout = new StyleRowLayout(200, 24, 0);

		assertThat(layout.targetAt(new Point(layout.menu.x + 2, 12))).isEqualTo(Target.MENU);
		assertThat(layout.targetAt(new Point(32, 12))).isEqualTo(Target.STYLE);
	}

	@Test
	public void identifiesAssignAndRemoveByPosition() {
		final StyleRowLayout layout = new StyleRowLayout(200, 30, 0);
		final int buttonLeft = layout.menu.x - StyleRowLayout.MENU_SIZE;

		assertThat(layout.targetAt(new Point(buttonLeft, 15))).isEqualTo(Target.ASSIGN_AND_REMOVE);
		assertThat(layout.targetAt(new Point(buttonLeft - 1, 15))).isNull();
		assertThat(layout.targetAt(new Point(layout.menu.x, 15))).isEqualTo(Target.MENU);
		assertThat(layout.targetAt(new Point(buttonLeft, 0))).isNull();
	}

	@Test
	public void reservesRoomForAcceleratorBetweenStyleAndMenuArrow() {
		final StyleRowLayout layout = new StyleRowLayout(200, 24, 30);

		assertThat(layout.accelerator.width).isEqualTo(30);
		assertThat(layout.style.x + layout.style.width).isLessThan(layout.accelerator.x);
		assertThat(layout.accelerator.x + layout.accelerator.width + StyleRowLayout.GAP).isEqualTo(layout.assignAndRemove.x);
		assertThat(layout.assignAndRemove.x + layout.assignAndRemove.width).isEqualTo(layout.menu.x);
		assertThat(layout.targetAt(new Point(layout.accelerator.x + 2, 12))).isNull();
	}

	@Test
	public void styleFillsAllRoomWhenThereIsNoAccelerator() {
		final StyleRowLayout layout = new StyleRowLayout(200, 24, 0);

		assertThat(layout.style.x + layout.style.width).isEqualTo(layout.assignAndRemove.x - StyleRowLayout.GAP);
	}

	@Test
	public void clampsStyleWidthOnVeryNarrowRows() {
		final StyleRowLayout layout = new StyleRowLayout(20, 24, 40);

		assertThat(layout.style.width).isZero();
	}

	@Test
	public void reservesRoomForIncomingEdgeLeftOfStyle() {
		final StyleRowLayout layout = new StyleRowLayout(200, 24, 0);

		assertThat(layout.edge.x + layout.edge.width).isEqualTo(layout.style.x);
		assertThat(layout.edge.width).isEqualTo(StyleRowLayout.EDGE_WIDTH);
	}
}
