package org.freeplane.main.application;

import java.util.ArrayList;
import java.util.List;

class MapViewRecency<T> {
	private final List<T> mostRecentFirst = new ArrayList<>();
	private boolean cycling;
	private int position;

	void activate(T view) {
		if (cycling) {
			if (position < mostRecentFirst.size() && mostRecentFirst.get(position) == view)
				return;
			cycling = false;
		}
		moveToFront(view);
	}

	void remove(T view) {
		final int index = mostRecentFirst.indexOf(view);
		if (index < 0)
			return;
		mostRecentFirst.remove(index);
		if (index < position)
			position--;
		if (position >= mostRecentFirst.size())
			position = Math.max(0, mostRecentFirst.size() - 1);
	}

	T cycle(int direction) {
		if (mostRecentFirst.size() < 2)
			return null;
		if (!cycling) {
			cycling = true;
			position = 0;
		}
		position = Math.floorMod(position + direction, mostRecentFirst.size());
		return mostRecentFirst.get(position);
	}

	void endCycle() {
		if (!cycling)
			return;
		cycling = false;
		if (position < mostRecentFirst.size())
			moveToFront(mostRecentFirst.get(position));
	}

	private void moveToFront(T view) {
		mostRecentFirst.remove(view);
		mostRecentFirst.add(0, view);
	}
}
