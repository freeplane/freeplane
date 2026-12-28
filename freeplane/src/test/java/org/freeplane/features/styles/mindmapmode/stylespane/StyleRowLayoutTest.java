package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Point;

import org.freeplane.features.styles.mindmapmode.stylespane.StyleRowLayout.Target;
import org.junit.Test;

public class StyleRowLayoutTest {
	private final StyleRowMetrics metrics = new StyleRowMetrics();

	@Test
	public void placesMenuArrowAtRightEnd() {
		final StyleRowLayout uut = new StyleRowLayout(200, 24, 0, metrics);

		assertThat(uut.menu.x + uut.menu.width).isEqualTo(200 - metrics.rowInset);
	}

	@Test
	public void identifiesMenuArrowAndStyleByPosition() {
		final StyleRowLayout uut = new StyleRowLayout(200, 24, 0, metrics);

		assertThat(uut.targetAt(new Point(uut.menu.x + 2, 12))).isEqualTo(Target.MENU);
		assertThat(uut.targetAt(new Point(uut.style.x + 1, 12))).isEqualTo(Target.STYLE);
	}

	@Test
	public void identifiesAssignAndRemoveByPosition() {
		final int height = metrics.menuSize + metrics.rowVerticalPadding;
		final StyleRowLayout uut = new StyleRowLayout(200, height, 0, metrics);
		final int buttonLeft = uut.menu.x - metrics.menuSize;

		assertThat(uut.targetAt(new Point(buttonLeft, height / 2))).isEqualTo(Target.ASSIGN_AND_REMOVE);
		assertThat(uut.targetAt(new Point(buttonLeft - 1, height / 2))).isNull();
		assertThat(uut.targetAt(new Point(uut.menu.x, height / 2))).isEqualTo(Target.MENU);
		assertThat(uut.targetAt(new Point(buttonLeft, 0))).isNull();
	}

	@Test
	public void reservesRoomForAcceleratorBetweenStyleAndMenuArrow() {
		final StyleRowLayout uut = new StyleRowLayout(200, 24, 30, metrics);

		assertThat(uut.accelerator.width).isEqualTo(30);
		assertThat(uut.style.x + uut.style.width).isLessThan(uut.accelerator.x);
		assertThat(uut.accelerator.x + uut.accelerator.width + metrics.gap).isEqualTo(uut.assignAndRemove.x);
		assertThat(uut.assignAndRemove.x + uut.assignAndRemove.width).isEqualTo(uut.menu.x);
		assertThat(uut.targetAt(new Point(uut.accelerator.x + 2, 12))).isNull();
	}

	@Test
	public void styleFillsAllRoomWhenThereIsNoAccelerator() {
		final StyleRowLayout uut = new StyleRowLayout(200, 24, 0, metrics);

		assertThat(uut.style.x + uut.style.width).isEqualTo(uut.assignAndRemove.x - metrics.gap);
	}

	@Test
	public void clampsStyleWidthOnVeryNarrowRows() {
		final StyleRowLayout uut = new StyleRowLayout(20, 24, 40, metrics);

		assertThat(uut.style.width).isZero();
	}

	@Test
	public void reservesRoomForIncomingEdgeLeftOfStyle() {
		final StyleRowLayout uut = new StyleRowLayout(200, 24, 0, metrics);

		assertThat(uut.edge.x + uut.edge.width).isEqualTo(uut.style.x);
		assertThat(uut.edge.width).isEqualTo(metrics.edgeWidth);
	}
}
