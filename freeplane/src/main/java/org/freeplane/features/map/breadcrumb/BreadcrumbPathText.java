package org.freeplane.features.map.breadcrumb;

import java.util.ArrayList;
import java.util.List;

public class BreadcrumbPathText {
	public static String of(List<String> names) {
		final List<String> singleLineNames = new ArrayList<>(names.size());
		for (String name : names)
			singleLineNames.add(singleLine(name));
		return String.join(BreadcrumbFormatter.SEPARATOR, singleLineNames);
	}

	private static String singleLine(String name) {
		return name.replaceAll("\\s*\\R\\s*", " ").trim();
	}
}
