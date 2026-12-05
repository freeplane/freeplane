package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.font.TextAttribute;
import java.util.Collections;
import java.awt.image.BufferedImage;

import org.freeplane.features.nodestyle.NodeStyleShape;
import org.junit.Test;

public class StyleLookPainterTest {
	private static StyleLook look(NodeStyleShape shape, Color background, Color border) {
		return new StyleLook(background, Color.BLACK, border, new Font(Font.SERIF, Font.BOLD, 24), shape, null, 1.5f);
	}

	private static BufferedImage paint(StyleLook look) {
		final BufferedImage image = new BufferedImage(100, 30, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		StyleLookPainter.paintBackground(g, look, 0, 0, 100, 30, 1f);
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
	public void unfilledShapeWithoutBorderPaintsNothing() {
		final BufferedImage image = paint(look(NodeStyleShape.bubble, null, null));

		assertThat(image.getRGB(50, 15) >>> 24).isZero();
	}

	@Test
	public void derivesFontFromStyleKeepingBaseSize() {
		final Font styled = new Font(Font.SERIF, Font.BOLD, 24)
		    .deriveFont(Collections.singletonMap(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON))
		    .deriveFont(Collections.singletonMap(TextAttribute.STRIKETHROUGH, TextAttribute.STRIKETHROUGH_ON));
		final StyleLook look = new StyleLook(null, Color.BLACK, null, styled, NodeStyleShape.bubble, null, 1.5f);
		final Font font = StyleLookPainter.fontFor(look, new Font(Font.SANS_SERIF, Font.PLAIN, 13));

		assertThat(font.isBold()).isTrue();
		assertThat(font.isItalic()).isFalse();
		assertThat(font.getSize()).isEqualTo(13);
		assertThat(font.getFamily()).isEqualTo(Font.SERIF);
		assertThat(font.getAttributes().get(TextAttribute.UNDERLINE)).isNull();
		assertThat(font.getAttributes().get(TextAttribute.STRIKETHROUGH)).isNull();
	}

	@Test
	public void insetsTextMoreForShapesThatCutCorners() {
		assertThat(StyleLookPainter.textInset(NodeStyleShape.oval, 24, 1f))
		    .isGreaterThan(StyleLookPainter.textInset(NodeStyleShape.bubble, 24, 1f));
		assertThat(StyleLookPainter.textInset(NodeStyleShape.rectangle, 24, 1f))
		    .isEqualTo(StyleLookPainter.textInset(NodeStyleShape.fork, 24, 1f));
	}

	@Test
	public void forkUnderlineFollowsBorderWidth() {
		final StyleLook thick = new StyleLook(null, Color.BLACK, Color.BLUE, new Font(Font.SERIF, Font.PLAIN, 12), NodeStyleShape.fork,
		    null, 5f);
		final BufferedImage image = paint(thick);

		assertThat(image.getRGB(50, 26)).isEqualTo(Color.BLUE.getRGB());
		assertThat(image.getRGB(50, 24)).isEqualTo(Color.BLUE.getRGB());
		assertThat(image.getRGB(50, 22) >>> 24).isZero();
	}

	@Test
	public void limitsPaintedBorderWidth() {
		final StyleLook huge = new StyleLook(null, Color.BLACK, Color.BLUE, new Font(Font.SERIF, Font.PLAIN, 12), NodeStyleShape.fork,
		    null, 50f);
		final StyleLook thin = new StyleLook(null, Color.BLACK, Color.BLUE, new Font(Font.SERIF, Font.PLAIN, 12), NodeStyleShape.fork,
		    null, 0f);

		assertThat(StyleLookPainter.paintedBorderWidth(huge, 1f)).isEqualTo(8f);
		assertThat(StyleLookPainter.paintedBorderWidth(thin, 1f)).isEqualTo(1f);
	}
}
