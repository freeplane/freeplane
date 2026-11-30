package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class TooltipTextWidthTest {
	@Test
	public void widthInPointsOfTheWrapperIsReplacedByPixels() {
		assertThat(TooltipTextWidth.withWidth("<body><div style=\"font-size: 10pt; width: 284pt;\">x</div></body>", 200))
		    .isEqualTo("<body><div style=\"font-size: 10pt; width: 200px;\">x</div></body>");
	}

	@Test
	public void onlyTheFirstWidthIsChanged() {
		assertThat(TooltipTextWidth.withWidth("<div style=\"width: 10pt;\"><p style=\"width: 5pt;\">", 50))
		    .isEqualTo("<div style=\"width: 50px;\"><p style=\"width: 5pt;\">");
	}

	@Test
	public void otherWidthLikePropertiesAndMissingWidthAreLeftAlone() {
		final String html = "<div style=\"max-width: 10pt; border-width: 1pt;\">";
		assertThat(TooltipTextWidth.withWidth(html, 50)).isEqualTo(html);
		assertThat(TooltipTextWidth.withWidth("<p>plain</p>", 50)).isEqualTo("<p>plain</p>");
		assertThat(TooltipTextWidth.pixelWidth(html)).isEqualTo(TooltipTextWidth.NO_WIDTH);
	}

	@Test
	public void pixelWidthConvertsPointsAndKeepsPixels() {
		assertThat(TooltipTextWidth.pixelWidth("<div style=\"width: 284pt;\">")).isEqualTo(379);
		assertThat(TooltipTextWidth.pixelWidth("<div style=\"width: 300px;\">")).isEqualTo(300);
	}

	@Test
	public void wrapperIsNarrowedToTheAvailableWidth() {
		assertThat(TooltipTextWidth.wrapperWidth(900, 900, 700)).isEqualTo(700);
	}

	@Test
	public void wrapperGrowsToTheWidthOfTheTooltipWhenTheContentIsWider() {
		assertThat(TooltipTextWidth.wrapperWidth(379, 2400, 700)).isEqualTo(700);
		assertThat(TooltipTextWidth.wrapperWidth(379, 500, 700)).isEqualTo(500);
	}

	@Test
	public void wrapperKeepsItsWidthWhenTheContentIsNotWider() {
		assertThat(TooltipTextWidth.wrapperWidth(379, 379, 700)).isEqualTo(379);
		assertThat(TooltipTextWidth.wrapperWidth(379, 386, 700)).isEqualTo(379);
		assertThat(TooltipTextWidth.wrapperWidth(379, 100, 700)).isEqualTo(379);
	}
}
