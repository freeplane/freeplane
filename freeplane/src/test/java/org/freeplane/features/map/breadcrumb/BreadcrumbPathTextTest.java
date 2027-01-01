package org.freeplane.features.map.breadcrumb;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class BreadcrumbPathTextTest {
	@Test
	public void joinsNamesWithSeparator() {
		assertThat(BreadcrumbPathText.of(Arrays.asList("Root", "Parent", "Child"))).isEqualTo("Root > Parent > Child");
	}

	@Test
	public void keepsSingleNameAsIs() {
		assertThat(BreadcrumbPathText.of(Collections.singletonList("Root"))).isEqualTo("Root");
	}

	@Test
	public void doesNotShortenLongNames() {
		final String longName = new String(new char[200]).replace('\0', 'x');
		assertThat(BreadcrumbPathText.of(Arrays.asList("Root", longName))).isEqualTo("Root > " + longName);
	}

	@Test
	public void replacesLineBreaksBySpace() {
		assertThat(BreadcrumbPathText.of(Arrays.asList("Root", "first\nsecond\r\nthird"))).isEqualTo("Root > first second third");
	}

	@Test
	public void trimsSurroundingWhitespace() {
		assertThat(BreadcrumbPathText.of(Arrays.asList(" Root\n", "\nA "))).isEqualTo("Root > A");
	}
}
