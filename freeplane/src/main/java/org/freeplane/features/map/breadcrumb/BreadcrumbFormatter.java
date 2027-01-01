package org.freeplane.features.map.breadcrumb;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

public class BreadcrumbFormatter {
	static final String SEPARATOR = " > ";
	static final String ELLIPSIS = "...";

	public static class Part {
		public static final int NO_NODE = -1;
		final String text;
		final int nodeIndex;

		Part(String text, int nodeIndex) {
			this.text = text;
			this.nodeIndex = nodeIndex;
		}

		public String text() {
			return text;
		}

		public int nodeIndex() {
			return nodeIndex;
		}
	}

	private final ToIntFunction<String> textWidth;

	public BreadcrumbFormatter(ToIntFunction<String> textWidth) {
		this.textWidth = textWidth;
	}

	public String format(List<String> names, int maximumWidth) {
		return join(parts(names, maximumWidth));
	}

	public static String join(List<Part> parts) {
		final StringBuilder text = new StringBuilder();
		for (Part part : parts) {
			if (text.length() > 0)
				text.append(SEPARATOR);
			text.append(part.text);
		}
		return text.toString();
	}

	public int indexAt(List<Part> parts, int x) {
		int start = 0;
		final int separatorWidth = textWidth.applyAsInt(SEPARATOR);
		for (Part part : parts) {
			final int end = start + textWidth.applyAsInt(part.text);
			if (x < end + separatorWidth / 2)
				return x >= start - separatorWidth / 2 ? part.nodeIndex : Part.NO_NODE;
			start = end + separatorWidth;
		}
		return Part.NO_NODE;
	}

	public List<Part> parts(List<String> names, int maximumWidth) {
		final int count = names.size();
		final List<Part> all = tail(names, 0);
		if (fits(join(all), maximumWidth))
			return all;
		if (count == 1)
			return shortened(names, 0, maximumWidth);
		final List<Part> result = new ArrayList<>();
		for (int keptTail = count - 2; keptTail >= 1; keptTail--) {
			result.clear();
			result.add(new Part(names.get(0), 0));
			result.add(new Part(ELLIPSIS, Part.NO_NODE));
			result.addAll(tail(names, count - keptTail));
			if (fits(join(result), maximumWidth))
				return result;
		}
		result.clear();
		result.add(new Part(ELLIPSIS, Part.NO_NODE));
		result.addAll(tail(names, count - 1));
		if (fits(join(result), maximumWidth))
			return result;
		result.clear();
		result.add(new Part(ELLIPSIS, Part.NO_NODE));
		result.addAll(shortened(names, count - 1, maximumWidth - textWidth.applyAsInt(ELLIPSIS + SEPARATOR)));
		return result;
	}

	private List<Part> tail(List<String> names, int fromIndex) {
		final List<Part> parts = new ArrayList<>();
		for (int i = fromIndex; i < names.size(); i++)
			parts.add(new Part(names.get(i), i));
		return parts;
	}

	private boolean fits(String text, int maximumWidth) {
		return textWidth.applyAsInt(text) <= maximumWidth;
	}

	private List<Part> shortened(List<String> names, int index, int maximumWidth) {
		final List<Part> parts = new ArrayList<>();
		final String text = names.get(index);
		for (int length = text.length() - 1; length > 0; length--) {
			final String candidate = text.substring(0, length) + ELLIPSIS;
			if (fits(candidate, maximumWidth)) {
				parts.add(new Part(candidate, index));
				return parts;
			}
		}
		parts.add(new Part(ELLIPSIS, index));
		return parts;
	}
}
