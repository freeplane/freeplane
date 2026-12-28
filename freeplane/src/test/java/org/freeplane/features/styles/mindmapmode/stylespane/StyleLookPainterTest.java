package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import org.freeplane.api.Dash;
import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.junit.Test;

public class StyleLookPainterTest {
	private static StyleLook look(NodeStyleShape shape, Color background, Color border) {
		return new StyleLook(background, Color.BLACK, border, new Font(Font.SERIF, Font.BOLD, 24), shape, null,
		    1.5f, Dash.SOLID, null, null);
	}

	private final StyleLookPainter uut = new StyleLookPainter(new UIScaler(1f));

	private BufferedImage paint(StyleLook look) {
		final BufferedImage image = new BufferedImage(100, 30, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		uut.paintBackground(g, look, 0, 0, 100, 30);
		g.dispose();
		return image;
	}

	@Test
	public void fillsShapeWithBackgroundColor() {
		final BufferedImage image = paint(look(NodeStyleShape.bubble, Color.YELLOW, null));

		assertThat(image.getRGB(50, 15)).isEqualTo(Color.YELLOW.getRGB());
	}

	@Test
	public void leavesRoundedCornersTransparent() {
		final BufferedImage image = paint(look(NodeStyleShape.bubble, Color.YELLOW, null));

		assertThat(image.getRGB(0, 0) >>> 24).isZero();
		assertThat(image.getRGB(99, 29) >>> 24).isZero();
	}

	@Test
	public void rectangleFillsCorners() {
		final BufferedImage image = paint(look(NodeStyleShape.rectangle, Color.YELLOW, null));

		assertThat(image.getRGB(2, 2)).isEqualTo(Color.YELLOW.getRGB());
	}

	@Test
	public void drawsBorderAroundShape() {
		final BufferedImage image = paint(look(NodeStyleShape.rectangle, Color.YELLOW, Color.RED));

		assertThat(image.getRGB(50, 0) >>> 24).isPositive();
		assertThat(image.getRGB(50, 15)).isEqualTo(Color.YELLOW.getRGB());
	}

	@Test
	public void forkOnlyUnderlinesWithBorderColor() {
		final BufferedImage image = paint(look(NodeStyleShape.fork, null, Color.BLUE));

		assertThat(image.getRGB(50, 15) >>> 24).isZero();
		assertThat(image.getRGB(50, 28)).isEqualTo(Color.BLUE.getRGB());
	}

	@Test
	public void paintsGapsInDashedForkUnderline() {
		final StyleLook fork = new StyleLook(null, Color.BLACK, Color.BLUE, new Font(Font.SERIF, Font.PLAIN, 12),
		    NodeStyleShape.fork, null, 5f, Dash.DASHES, null, null);

		final BufferedImage image = paint(fork);

		assertThat(image.getRGB(10, 26, 80, 1, null, 0, 80)).contains(Color.BLUE.getRGB(), 0);
	}

	@Test
	public void unfilledShapeWithoutBorderPaintsNothing() {
		final BufferedImage image = paint(look(NodeStyleShape.bubble, null, null));

		assertThat(image.getRGB(50, 15) >>> 24).isZero();
	}

	@Test
	public void insetsTextMoreForShapesThatCutCorners() {
		assertThat(uut.textInset(NodeStyleShape.oval, 24))
		    .isGreaterThan(uut.textInset(NodeStyleShape.bubble, 24));
		assertThat(uut.textInset(NodeStyleShape.rectangle, 24))
		    .isEqualTo(uut.textInset(NodeStyleShape.fork, 24));
	}

	@Test
	public void forkUnderlineFollowsBorderWidth() {
		final StyleLook thick = new StyleLook(null, Color.BLACK, Color.BLUE, new Font(Font.SERIF, Font.PLAIN, 12), NodeStyleShape.fork,
		    null, 5f, Dash.SOLID, null, null);
		final BufferedImage image = paint(thick);

		assertThat(image.getRGB(50, 26)).isEqualTo(Color.BLUE.getRGB());
		assertThat(image.getRGB(50, 24)).isEqualTo(Color.BLUE.getRGB());
		assertThat(image.getRGB(50, 22) >>> 24).isZero();
	}

	@Test
	public void limitsPaintedBorderWidth() {
		final StyleLook huge = new StyleLook(null, Color.BLACK, Color.BLUE, new Font(Font.SERIF, Font.PLAIN, 12), NodeStyleShape.fork,
		    null, 50f, Dash.SOLID, null, null);
		final StyleLook thin = new StyleLook(null, Color.BLACK, Color.BLUE, new Font(Font.SERIF, Font.PLAIN, 12), NodeStyleShape.fork,
		    null, 0f, Dash.SOLID, null, null);

		assertThat(uut.paintedBorderWidth(huge)).isEqualTo(8f);
		assertThat(uut.paintedBorderWidth(thin)).isEqualTo(1f);
	}
}
