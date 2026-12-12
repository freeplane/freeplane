package org.freeplane.main.application;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Before;
import org.junit.Test;

public class MapViewRecencyTest {
	private MapViewRecency<String> recency;

	@Before
	public void setUp() {
		recency = new MapViewRecency<>();
		recency.activate("a");
		recency.activate("b");
		recency.activate("c");
	}

	private String press(int direction) {
		final String target = recency.cycle(direction);
		recency.activate(target);
		return target;
	}

	@Test
	public void singlePressGoesToThePreviouslyUsedView() {
		assertEquals("b", press(1));
		recency.endCycle();
	}

	@Test
	public void secondSeparatePressComesBackToTheStartingView() {
		press(1);
		recency.endCycle();
		assertEquals("c", press(1));
		recency.endCycle();
	}

	@Test
	public void repeatedPressesWalkThroughViewsInRecencyOrder() {
		assertEquals("b", press(1));
		assertEquals("a", press(1));
		assertEquals("c", press(1));
	}

	@Test
	public void releasedCycleMakesTheReachedViewTheMostRecent() {
		press(1);
		press(1);
		recency.endCycle();
		assertEquals("c", press(1));
	}

	@Test
	public void reverseDirectionStartsFromTheLeastRecentlyUsedView() {
		assertEquals("a", press(-1));
	}

	@Test
	public void nothingToCycleWithLessThanTwoViews() {
		MapViewRecency<String> single = new MapViewRecency<>();
		single.activate("a");
		assertNull(single.cycle(1));
		assertNull(new MapViewRecency<String>().cycle(1));
	}

	@Test
	public void selectingAnotherViewEndsTheCycle() {
		press(1);
		recency.activate("a");
		assertEquals("c", press(1));
	}

	@Test
	public void removedViewIsNotCycledAnymore() {
		recency.remove("b");
		assertEquals("a", press(1));
		assertEquals("c", press(1));
	}

	@Test
	public void removingViewDuringCycleKeepsPositionConsistent() {
		press(1);
		press(1);
		recency.remove("c");
		assertEquals("b", press(1));
	}
}
