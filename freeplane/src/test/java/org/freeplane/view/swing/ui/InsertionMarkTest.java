package org.freeplane.view.swing.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import org.freeplane.api.LayoutOrientation;
import org.junit.Test;

public class InsertionMarkTest {
	private static final int SIZE = 60;

	@Test
	public void pointsToInsertionEnd() {
		double[] up = widthsAtStartAndEnd(ChildInsertion.FIRST, LayoutOrientation.TOP_TO_BOTTOM, false);
		double[] down = widthsAtStartAndEnd(ChildInsertion.LAST, LayoutOrientation.TOP_TO_BOTTOM, false);
		double[] left = widthsAtStartAndEnd(ChildInsertion.FIRST, LayoutOrientation.LEFT_TO_RIGHT, true);
		double[] right = widthsAtStartAndEnd(ChildInsertion.LAST, LayoutOrientation.LEFT_TO_RIGHT, true);
		assertThat(up[0]).isLessThan(up[1]);
		assertThat(down[0]).isGreaterThan(down[1]);
		assertThat(left[0]).isLessThan(left[1]);
		assertThat(right[0]).isGreaterThan(right[1]);
	}

	@Test
	public void staysInsideTarget() {
		Rectangle target = new Rectangle(20, 25, 12, 8);
		BufferedImage image = paint(target, ChildInsertion.FIRST, LayoutOrientation.TOP_TO_BOTTOM, 1);
		assertPaintedOnlyInside(image, target);
	}

	@Test
	public void staysInsideTargetOnScaledDisplay() {
		Rectangle target = new Rectangle(10, 12, 10, 8);
		BufferedImage image = paint(target, ChildInsertion.LAST, LayoutOrientation.LEFT_TO_RIGHT, 1.5);
		assertPaintedOnlyInside(image, new Rectangle(15, 18, 15, 12));
	}

	@Test
	public void paintsNothingWithoutInsertion() {
		Rectangle target = new Rectangle(0, 0, SIZE, SIZE);
		assertPaintedOnlyInside(paint(target, ChildInsertion.NONE, LayoutOrientation.TOP_TO_BOTTOM, 1), new Rectangle());
	}

	private void assertPaintedOnlyInside(BufferedImage image, Rectangle target) {
		boolean isPainted = false;
		for (int x = 0; x < SIZE; x++) {
			for (int y = 0; y < SIZE; y++) {
				if (image.getRGB(x, y) != 0) {
					isPainted = true;
					assertThat(target.contains(x, y)).as("%d, %d", x, y).isTrue();
				}
			}
		}
		assertThat(isPainted).isEqualTo(!target.isEmpty());
	}

	private double[] widthsAtStartAndEnd(ChildInsertion insertion, LayoutOrientation orientation, boolean isHorizontal) {
		BufferedImage image = paint(new Rectangle(0, 0, SIZE, SIZE), insertion, orientation, 1);
		int first = SIZE;
		int last = -1;
		int[] extents = new int[SIZE];
		for (int i = 0; i < SIZE; i++) {
			int min = SIZE;
			int max = -1;
			for (int j = 0; j < SIZE; j++) {
				Color color = new Color(isHorizontal ? image.getRGB(i, j) : image.getRGB(j, i), true);
				if (color.getAlpha() == 255 && color.getRed() < 100) {
					min = Math.min(min, j);
					max = Math.max(max, j);
				}
			}
			if (max >= 0) {
				extents[i] = max - min + 1;
				first = Math.min(first, i);
				last = i;
			}
		}
		assertThat(last).isGreaterThan(first);
		return new double[] { extents[first], extents[last] };
	}

	private BufferedImage paint(Rectangle area, ChildInsertion insertion, LayoutOrientation orientation, double scale) {
		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.scale(scale, scale);
		InsertionMark.paint(graphics, area, insertion, orientation, Color.BLACK, Color.WHITE);
		graphics.dispose();
		return image;
	}
}
