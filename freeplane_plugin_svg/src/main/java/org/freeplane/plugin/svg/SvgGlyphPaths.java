// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Shape;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.batik.svggen.SVGGeneratorContext;
import org.apache.batik.svggen.SVGPath;

final class SvgGlyphPaths {
    static final class Path {
        final String d;
        final String fillRule;

        Path(String d, String fillRule) {
            this.d = d;
            this.fillRule = fillRule;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Path))
                return false;
            Path path = (Path) other;
            return d.equals(path.d) && fillRule.equals(path.fillRule);
        }

        @Override
        public int hashCode() {
            return Objects.hash(d, fillRule);
        }
    }

    private static final Pattern COORDINATE = Pattern.compile("-?(?:\\d+(?:\\.\\d+)?|\\.\\d+)");
    private final Map<Path, String> ids = new LinkedHashMap<>();

    String define(Shape outline, SVGGeneratorContext context) {
        String rule = outline.getPathIterator(null).getWindingRule() == PathIterator.WIND_EVEN_ODD ? "evenodd" : "nonzero";
        Path path = new Path(SVGPath.toSVGPathData(outline, context), rule);
        return ids.computeIfAbsent(path, ignored -> id(ids.size()));
    }

    List<Path> paths() {
        return new ArrayList<>(ids.keySet());
    }

    static String id(int index) {
        return "export-glyph-" + index;
    }

    static boolean validPathData(String data) {
        if (data.isEmpty() || data.charAt(0) != 'M')
            return false;
        Matcher coordinate = COORDINATE.matcher(data);
        int index = 0;
        while (index < data.length()) {
            char command = data.charAt(index++);
            int count;
            switch (command) {
                case 'M': case 'L': count = 2; break;
                case 'Q': count = 4; break;
                case 'C': count = 6; break;
                case 'Z': count = 0; break;
                default: return false;
            }
            for (int i = 0; i < count; i++) {
                int start = index;
                while (index < data.length() && data.charAt(index) == ' ')
                    index++;
                if (i > 0 && index == start)
                    return false;
                if (!coordinate.region(index, data.length()).lookingAt() || !Double.isFinite(Double.parseDouble(coordinate.group())))
                    return false;
                index = coordinate.end();
            }
            while (index < data.length() && data.charAt(index) == ' ')
                index++;
        }
        return true;
    }
}
