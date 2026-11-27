// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.font.TextAttribute;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.fontbox.ttf.OS2WindowsMetricsTable;
import org.apache.fontbox.ttf.OTFParser;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.fop.apps.io.InternalResourceResolver;
import org.apache.fop.apps.io.ResourceResolverFactory;
import org.apache.fop.fonts.EmbedFontInfo;
import org.apache.fop.fonts.FontAdder;
import org.apache.fop.fonts.FontCacheManagerFactory;
import org.apache.fop.fonts.FontDetectorFactory;
import org.apache.fop.fonts.FontManager;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.freeplane.core.util.LogUtils;

final class SvgExportFonts {
    static final class Face {
        final String family;
        final Font javaFont;
        final String style;
        final int weight;
        final String format;
        final byte[] bytes;

        private Face(Font font, boolean italic, int weight, boolean openType, byte[] bytes) {
            this.family = font.getFamily();
            this.javaFont = font;
            this.style = italic ? "italic" : "normal";
            this.weight = weight;
            this.format = openType ? "opentype" : "truetype";
            this.bytes = bytes;
        }

        Font derive(Font requested) {
            Map<TextAttribute, Object> attributes = new HashMap<>(requested.getAttributes());
            attributes.remove(TextAttribute.FAMILY);
            attributes.remove(TextAttribute.WEIGHT);
            attributes.remove(TextAttribute.POSTURE);
            return javaFont.deriveFont(attributes);
        }

        boolean matchesPosture(int awtStyle) {
            return style.equals((awtStyle & Font.ITALIC) != 0 ? "italic" : "normal");
        }
    }

    private static final Set<String> LOGICAL_FAMILIES = new HashSet<>(Arrays.asList("dialog", "dialoginput",
            "sansserif", "serif", "monospaced"));
    private final Map<String, Face> faces = new HashMap<>();

    static SvgExportFonts discover() {
        List<EmbedFontInfo> files = new ArrayList<>();
        try {
            InternalResourceResolver resolver = ResourceResolverFactory.createDefaultInternalResourceResolver(URI.create("file:/"));
            FontManager manager = new FontManager(resolver, FontDetectorFactory.createDefault(),
                    FontCacheManagerFactory.createDisabled());
            manager.autoDetectFonts(true, new FontAdder(manager, resolver, null), false, null, files);
        } catch (Exception failure) {
            LogUtils.warn(failure);
            files.clear();
        }
        List<URI> standaloneFiles = files.stream().filter(info -> info.getSubFontName() == null)
                .map(EmbedFontInfo::getEmbedURI).collect(Collectors.toList());
        return new SvgExportFonts(standaloneFiles);
    }

    SvgExportFonts(Collection<URI> files) {
        Map<String, byte[]> inspected = new HashMap<>();
        Set<String> ambiguous = new HashSet<>();
        for (URI uri : new HashSet<>(files)) {
            if (uri == null || !"file".equalsIgnoreCase(uri.getScheme()) || uri.getFragment() != null)
                continue;
            try {
                byte[] bytes = Files.readAllBytes(Paths.get(uri));
                if (bytes.length < 4)
                    continue;
                boolean openType = bytes[0] == 'O' && bytes[1] == 'T' && bytes[2] == 'T' && bytes[3] == 'O';
                boolean trueType = bytes[0] == 0 && bytes[1] == 1 && bytes[2] == 0 && bytes[3] == 0;
                if (!openType && !trueType)
                    continue;
                try (RandomAccessReadBuffer input = new RandomAccessReadBuffer(bytes);
                        TrueTypeFont physical = (openType ? new OTFParser() : new TTFParser()).parse(input)) {
                    if (physical.getNaming() == null)
                        continue;
                    String name = physical.getNaming().getPostScriptName();
                    if (name == null || name.isEmpty() || ambiguous.contains(name))
                        continue;
                    byte[] previous = inspected.putIfAbsent(name, bytes);
                    if (previous != null) {
                        if (!Arrays.equals(previous, bytes)) {
                            faces.remove(name);
                            ambiguous.add(name);
                        }
                        continue;
                    }
                    OS2WindowsMetricsTable metrics = physical.getOS2Windows();
                    if (metrics == null || (metrics.getFsType() & (OS2WindowsMetricsTable.FSTYPE_RESTRICTED
                            | OS2WindowsMetricsTable.FSTYPE_BITMAP_ONLY)) != 0)
                        continue;
                    int weight = metrics.getWeightClass();
                    if (weight < 1 || weight > 1000)
                        continue;
                    Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
                    if (name.equals(font.getPSName()))
                        faces.put(name, new Face(font, (metrics.getFsSelection() & (1 | 512)) != 0, weight, openType, bytes));
                }
            } catch (IOException | FontFormatException | IllegalArgumentException | SecurityException ignored) {
                // Inaccessible or unsupported files are not eligible.
            }
        }
    }

    Face findOriginal(Font requested) {
        if (LOGICAL_FAMILIES.contains(requested.getFamily(Locale.ROOT).toLowerCase(Locale.ROOT)))
            return null;
        Face face = faces.get(requested.getPSName());
        return face != null && face.matchesPosture(requested.getStyle()) && (face.weight >= 600) == requested.isBold()
                ? face : null;
    }

    List<String> replacementFamilies() {
        return faces.values().stream().filter(this::isRegular).map(face -> face.family).distinct().sorted()
                .collect(Collectors.toList());
    }

    Face findReplacement(String family, int style) {
        Comparator<Face> regularOrder = Comparator.comparing(face -> face.javaFont.getPSName());
        Face regular = faces.values().stream().filter(face -> face.family.equals(family) && isRegular(face))
                .min(regularOrder).orElse(null);
        if (regular == null || style == Font.PLAIN)
            return regular;
        boolean bold = (style & Font.BOLD) != 0;
        return faces.values().stream().filter(face -> face.family.equals(family) && face.matchesPosture(style))
                .filter(face -> bold ? face.weight >= 600 : face.weight == 400)
                .min(Comparator.comparingInt((Face face) -> Math.abs(face.weight - 700)).thenComparing(regularOrder))
                .orElse(regular);
    }

    private boolean isRegular(Face face) {
        return face.weight == 400 && face.matchesPosture(Font.PLAIN);
    }
}
