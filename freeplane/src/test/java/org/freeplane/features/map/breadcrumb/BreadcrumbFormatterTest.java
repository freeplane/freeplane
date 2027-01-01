package org.freeplane.features.map.breadcrumb;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.Test;

public class BreadcrumbFormatterTest {
	private final BreadcrumbFormatter formatter = new BreadcrumbFormatter(String::length);

	@Test
	public void joinsNamesWithSeparatorWhenTheyFit() {
		assertThat(formatter.format(Arrays.asList("Root", "A", "B"), 100)).isEqualTo("Root > A > B");
	}

	@Test
	public void returnsSingleNameWhenItFits() {
		assertThat(formatter.format(Arrays.asList("Root"), 100)).isEqualTo("Root");
	}

	@Test
	public void replacesMiddleNodesByEllipsis() {
		assertThat(formatter.format(Arrays.asList("Root", "A", "B", "C", "D"), 18)).isEqualTo("Root > ... > C > D");
	}

	@Test
	public void keepsAsManyNodesNextToCurrentAsPossible() {
		assertThat(formatter.format(Arrays.asList("Root", "A", "B", "C", "D", "E"), 22)).isEqualTo("Root > ... > C > D > E");
	}

	@Test
	public void dropsRootWhenRootEllipsisAndCurrentDoNotFit() {
		assertThat(formatter.format(Arrays.asList("Root", "A", "B", "Current"), 14)).isEqualTo("... > Current");
	}

	@Test
	public void shortensCurrentNodeWhenItAloneDoesNotFit() {
		assertThat(formatter.format(Arrays.asList("Root", "A", "VeryLongCurrentName"), 14)).isEqualTo("... > VeryL...");
	}

	@Test
	public void shortensSingleNameWhenItDoesNotFit() {
		assertThat(formatter.format(Arrays.asList("VeryLongRootName"), 8)).isEqualTo("VeryL...");
	}

	@Test
	public void twoNodesTooLongFallBackToEllipsisAndShortenedCurrent() {
		assertThat(formatter.format(Arrays.asList("Root", "Current"), 12)).isEqualTo("... > Cur...");
	}

	@Test
	public void mapsClickPositionToNodeIndex() {
		final java.util.List<BreadcrumbFormatter.Part> parts = formatter.parts(Arrays.asList("Root", "A", "B"), 100);
		assertThat(formatter.indexAt(parts, 2)).isEqualTo(0);
		assertThat(formatter.indexAt(parts, 8)).isEqualTo(1);
		assertThat(formatter.indexAt(parts, 12)).isEqualTo(2);
		assertThat(formatter.indexAt(parts, 50)).isEqualTo(-1);
	}

	@Test
	public void ellipsisPartHasNoNode() {
		final java.util.List<BreadcrumbFormatter.Part> parts = formatter.parts(Arrays.asList("Root", "A", "B", "C", "D"), 18);
		assertThat(formatter.indexAt(parts, 8)).isEqualTo(-1);
		assertThat(formatter.indexAt(parts, 14)).isEqualTo(3);
		assertThat(formatter.indexAt(parts, 17)).isEqualTo(4);
	}
}
